package com.kk.labelprinter.ui.print

import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kk.labelprinter.data.settings.AppSettingsRepository
import com.kk.labelprinter.data.templates.SavedTemplateRepository
import com.kk.labelprinter.engine.catalog.LabelSpecCatalog
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.protocol.B1PrintTask
import com.kk.labelprinter.protocol.B1ProPrintTask
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.protocol.NiimbotPrintTask
import com.kk.labelprinter.protocol.PrintJobConfig
import com.kk.labelprinter.protocol.PrintProgress
import com.kk.labelprinter.protocol.PrintTaskException
import com.kk.labelprinter.protocol.PrinterModel
import com.kk.labelprinter.protocol.PrinterTransport
import com.kk.labelprinter.render.LabelBitmapRenderer
import com.kk.labelprinter.render.RenderedLabelResult
import com.kk.labelprinter.transport.PrinterConnectionManager
import com.kk.labelprinter.transport.PrinterConnectionState
import com.kk.labelprinter.transport.PrinterTransportException
import com.kk.labelprinter.ui.editor.EditorPreviewCoordinator
import com.kk.labelprinter.ui.editor.PreviewRequest
import com.kk.labelprinter.ui.settings.NumericInputState
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Execution configuration for [PrintViewModel], injectable for deterministic unit tests. */
data class PrintViewModelConfig(
    val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    val printTaskFactory: (PrinterModel) -> NiimbotPrintTask = ::defaultPrintTaskFactory
)

/** Manages 1:1 WYSIWYG 1-bit preview rendering, copy count, negative inversion, printing, and template saving. */
class PrintViewModel(
    private val settingsRepository: AppSettingsRepository,
    private val connectionManager: PrinterConnectionManager,
    private val templateRepository: SavedTemplateRepository,
    renderer: LabelBitmapRenderer,
    private val session: PrintSessionBridge,
    private val config: PrintViewModelConfig = PrintViewModelConfig()
) : ViewModel() {

    private val _uiState = MutableStateFlow(PrintUiState())
    val uiState: StateFlow<PrintUiState> = _uiState.asStateFlow()

    private val previewCoordinator = EditorPreviewCoordinator(
        renderer = renderer,
        ioDispatcher = config.ioDispatcher,
        computeDispatcher = config.computeDispatcher
    )
    private var previewJob: Job? = null
    private var printJob: Job? = null
    private var cancelJob: Job? = null
    private var activePrintTask: NiimbotPrintTask? = null
    private var currentPrintDensity: Int = AppSettings.DEFAULT_PRINT_DENSITY
    private var latestRenderedResult: RenderedLabelResult? = null
    private var latestRenderRequest: PreviewRequest? = null

    init {
        observeSettings()
        observeSessionAndPrinter()
    }

    fun onAction(action: PrintAction) {
        when (action) {
            is PrintAction.StepCopies -> _uiState.update { reduceCopyStep(it, action.delta) }
            is PrintAction.UpdateCopiesInput -> _uiState.update { reduceCopyInput(it, action.rawText) }
            is PrintAction.ToggleNegative -> session.setNegative(action.isNegative)
            PrintAction.ExecutePrint -> executePrint()
            PrintAction.CancelPrint -> cancelPrint()
            PrintAction.RetryPrint -> {
                _uiState.update { it.copy(error = null) }
                executePrint()
            }
            PrintAction.DismissError -> _uiState.update { it.copy(error = null) }
            PrintAction.SaveTemplate -> saveCurrentDraftAsTemplate()
            PrintAction.DismissPrintSuccess -> _uiState.update { it.copy(showPrintSuccess = false) }
            PrintAction.DismissTemplateSaved -> _uiState.update { it.copy(showTemplateSaved = false) }
        }
    }

    override fun onCleared() {
        val activePreview = previewJob
        val activePrint = printJob
        activePrint?.cancel()
        super.onCleared()
        previewCoordinator.releaseAfter(activePreview, activePrint)
    }

    private fun observeSettings() {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                currentPrintDensity = settings.printDensity
                _uiState.update { it.copy(advancedMode = settings.advancedMode) }
            }
        }
    }

    private fun observeSessionAndPrinter() {
        previewJob = viewModelScope.launch {
            combine(
                session.sessionState.mapNotNull { it.draft },
                connectionManager.connectionState,
                settingsRepository.settings
            ) { draft, connection, settings ->
                val model = (connection as? PrinterConnectionState.Connected)?.info?.model
                    ?: session.sessionState.value.printerModel
                PreviewRequest(
                    draft = draft,
                    printerModel = model,
                    advancedMode = settings.advancedMode,
                    includeText = true,
                    clipToPrinthead = true
                )
            }
                .distinctUntilChanged()
                .collectLatest { request ->
                    val spec = LabelSpecCatalog.findById(request.draft.labelSpecId) ?: LabelSpec.RECT_50X30
                    _uiState.update {
                        it.copy(
                            labelSpec = spec,
                            printerModel = request.printerModel,
                            isNegative = request.draft.isNegative,
                            isEmptyLabel = request.draft.isEmpty
                        )
                    }
                    val rendered = previewCoordinator.renderPreviewWithResult(request) ?: return@collectLatest
                    latestRenderedResult = rendered.renderedResult
                    latestRenderRequest = request
                    _uiState.update { state ->
                        state.copy(
                            labelSpec = rendered.preview.layout.metrics.labelSpec,
                            printerModel = request.printerModel,
                            isNegative = request.draft.isNegative,
                            isEmptyLabel = request.draft.isEmpty,
                            preview = rendered.preview
                        )
                    }
                }
        }
    }

    private fun executePrint() {
        val current = _uiState.value
        val draft = session.sessionState.value.draft
        val hasPrintableDraft = draft != null && !draft.isEmpty
        if (current.canPrint && hasPrintableDraft && cancelJob?.isActive != true) {
            val connected = connectionManager.connectionState.value as? PrinterConnectionState.Connected
            val transport = connectionManager.activeTransport
            if (connected == null || transport == null) {
                _uiState.update { it.copy(error = PrintError.PrinterDisconnected) }
            } else {
                val request = PrintExecutionRequest(
                    transport = transport,
                    draft = draft,
                    model = connected.info.model,
                    copies = current.copies,
                    density = currentPrintDensity,
                    advancedMode = current.advancedMode
                )
                val previousPrint = printJob
                val previousCancel = cancelJob
                printJob = viewModelScope.launch {
                    previousCancel?.join()
                    previousPrint?.cancelAndJoin()
                    runPrintJob(request)
                }
            }
        }
    }

    private suspend fun runPrintJob(request: PrintExecutionRequest) {
        val task = config.printTaskFactory(request.model)
        activePrintTask = task
        _uiState.update {
            it.copy(
                progress = PrintJobProgressUi(currentCopy = 1, totalCopies = request.copies),
                error = null,
                showPrintSuccess = false
            )
        }
        try {
            executeTask(task, request)
            _uiState.update { it.copy(progress = null, showPrintSuccess = true) }
        } catch (cancelled: CancellationException) {
            if (activePrintTask === task) {
                _uiState.update { it.copy(progress = null) }
            }
            throw cancelled
        } catch (error: PrintTaskException) {
            _uiState.update { it.copy(progress = null, error = mapPrintTaskException(error)) }
        } catch (error: PrinterTransportException) {
            Log.w(TAG, "Transport failure during print", error)
            _uiState.update { it.copy(progress = null, error = PrintError.PrinterDisconnected) }
        } catch (error: IOException) {
            Log.w(TAG, "I/O failure during print", error)
            _uiState.update { it.copy(progress = null, error = PrintError.GenericFailure) }
        } finally {
            if (activePrintTask === task) {
                activePrintTask = null
            }
        }
    }

    private suspend fun executeTask(task: NiimbotPrintTask, request: PrintExecutionRequest) {
        val previewRequest = PreviewRequest(
            draft = request.draft,
            printerModel = request.model,
            advancedMode = request.advancedMode,
            includeText = true,
            clipToPrinthead = true
        )
        val rendered = resolveRenderedForPrint(previewRequest) ?: throw IOException("Render aborted")
        val printheadBitmap = withContext(config.computeDispatcher) { rendered.toPrintheadBitmap(request.model) }
        task.print(
            transport = request.transport,
            bitmap = printheadBitmap,
            config = PrintJobConfig(copies = request.copies, density = request.density)
        ) { progress ->
            val uiProgress = computeCopyProgress(progress, request.copies)
            _uiState.update { state -> if (state.progress != null) state.copy(progress = uiProgress) else state }
        }
    }

    private suspend fun resolveRenderedForPrint(request: PreviewRequest): RenderedLabelResult? {
        val cached = latestRenderedResult
        val resolved = if (cached != null && latestRenderRequest == request) {
            cached
        } else {
            previewCoordinator.renderPreviewWithResult(request)?.also { fresh ->
                latestRenderedResult = fresh.renderedResult
                latestRenderRequest = request
            }?.renderedResult
        }
        return resolved
    }

    private fun cancelPrint() {
        if (cancelJob?.isActive != true) {
            val runningJob = printJob
            val task = activePrintTask
            val transport = connectionManager.activeTransport
            _uiState.update { it.copy(progress = null, isCancelling = true) }
            cancelJob = viewModelScope.launch {
                try {
                    runningJob?.cancelAndJoin()
                    if (task != null && transport != null) {
                        withContext(config.ioDispatcher + NonCancellable) {
                            sendBestEffortCancel(task, transport)
                        }
                    }
                } finally {
                    _uiState.update { it.copy(isCancelling = false) }
                }
            }
        }
    }

    private fun saveCurrentDraftAsTemplate() {
        val current = _uiState.value
        val draft = session.sessionState.value.draft
        if (current.advancedMode && !current.isSavingTemplate && draft != null) {
            viewModelScope.launch {
                _uiState.update { it.copy(isSavingTemplate = true) }
                try {
                    templateRepository.saveFromDraft(draft)
                    _uiState.update { it.copy(isSavingTemplate = false, showTemplateSaved = true) }
                } catch (cancelled: CancellationException) {
                    _uiState.update { it.copy(isSavingTemplate = false) }
                    throw cancelled
                } catch (error: IOException) {
                    Log.w(TAG, "Failed to save template image", error)
                    _uiState.update { it.copy(isSavingTemplate = false, error = PrintError.GenericFailure) }
                } catch (error: SQLiteException) {
                    Log.w(TAG, "Failed to insert template into Room", error)
                    _uiState.update { it.copy(isSavingTemplate = false, error = PrintError.GenericFailure) }
                }
            }
        }
    }

    /** Factory creating [PrintViewModel] with explicit dependencies. */
    class Factory(
        private val settingsRepository: AppSettingsRepository,
        private val connectionManager: PrinterConnectionManager,
        private val templateRepository: SavedTemplateRepository,
        private val renderer: LabelBitmapRenderer,
        private val session: PrintSessionBridge
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = PrintViewModel(
            settingsRepository = settingsRepository,
            connectionManager = connectionManager,
            templateRepository = templateRepository,
            renderer = renderer,
            session = session
        ) as T
    }

    private companion object {
        const val TAG: String = "PrintViewModel"
    }
}

private data class PrintExecutionRequest(
    val transport: PrinterTransport,
    val draft: LabelDraft,
    val model: PrinterModel,
    val copies: Int,
    val density: Int,
    val advancedMode: Boolean
)

private fun reduceCopyStep(state: PrintUiState, delta: Int): PrintUiState {
    val nextCopies = (state.copies + delta).coerceIn(PrintUiState.MIN_COPIES, PrintUiState.MAX_COPIES)
    return state.copy(
        copies = nextCopies,
        copiesInput = NumericInputState(nextCopies.toString(), isInvalid = false)
    )
}

private fun reduceCopyInput(state: PrintUiState, rawText: String): PrintUiState {
    val digits = rawText.filter(Char::isDigit).take(MAX_COPIES_INPUT_DIGITS)
    val parsed = digits.toIntOrNull()
    val isInRange = parsed != null && parsed in PrintUiState.MIN_COPIES..PrintUiState.MAX_COPIES
    return state.copy(
        copies = if (isInRange) requireNotNull(parsed) else state.copies,
        copiesInput = NumericInputState(text = digits, isInvalid = !isInRange)
    )
}

private const val MAX_COPIES_INPUT_DIGITS: Int = 2

private fun defaultPrintTaskFactory(model: PrinterModel): NiimbotPrintTask = when (model) {
    PrinterModel.NIIMBOT_B1 -> B1PrintTask()
    PrinterModel.NIIMBOT_B1_PRO -> B1ProPrintTask()
}

private fun computeCopyProgress(progress: PrintProgress, requestedCopies: Int): PrintJobProgressUi {
    val safeRequested = requestedCopies.coerceAtLeast(1)
    val currentCopy = when (progress) {
        PrintProgress.Preparing,
        is PrintProgress.SendingRows -> 1
        is PrintProgress.Printing -> {
            val safeTotal = progress.totalPages.coerceAtLeast(1)
            (progress.printedPages + 1).coerceIn(1, safeTotal)
        }
        PrintProgress.Finishing,
        is PrintProgress.Completed -> safeRequested
    }
    val total = ((progress as? PrintProgress.Printing)?.totalPages ?: safeRequested).coerceAtLeast(1)
    return PrintJobProgressUi(currentCopy = currentCopy, totalCopies = total)
}

private fun mapPrintTaskException(error: PrintTaskException): PrintError = when (error) {
    is PrintTaskException.Disconnected -> PrintError.PrinterDisconnected
    is PrintTaskException.CommandTimeout -> PrintError.CommandTimeout
    is PrintTaskException.CommandRejected -> PrintError.CommandRejected
    is PrintTaskException.PrintTimeout -> PrintError.PrintStalled(error.printedPages, error.totalPages)
}

private suspend fun sendBestEffortCancel(task: NiimbotPrintTask, transport: PrinterTransport) {
    try {
        task.cancelPrint(transport)
    } catch (error: IOException) {
        Log.w("PrintViewModel", "Failed to send PrintClear(0xDA) during cancel", error)
    } catch (error: PrintTaskException) {
        Log.w("PrintViewModel", "PrintClear(0xDA) rejected or timed out", error)
    }
}
