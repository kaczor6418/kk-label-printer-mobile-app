package com.kk.labelprinter.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kk.labelprinter.data.settings.AppSettingsRepository
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.render.LabelBitmapRenderer
import com.kk.labelprinter.transport.PrinterConnectionState
import com.kk.labelprinter.ui.settings.NumericInputState
import java.time.LocalDate
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Execution configuration for [LabelSessionViewModel], injectable for deterministic unit tests. */
data class LabelSessionConfig(
    val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    val currentDateProvider: () -> LocalDate = LocalDate::now,
    val previewDebounceMs: Long = DEFAULT_PREVIEW_DEBOUNCE_MS
) {
    companion object {
        const val DEFAULT_PREVIEW_DEBOUNCE_MS: Long = 120L
    }
}

/**
 * Graph-scoped ViewModel holding the active [LabelDraft] so navigating to `SettingsScreen`
 * and closing it never discards or overwrites the user's open label project (Section 5.2).
 */
@OptIn(FlowPreview::class)
class LabelSessionViewModel(
    private val settingsRepository: AppSettingsRepository,
    connectionState: StateFlow<PrinterConnectionState>,
    private val renderer: LabelBitmapRenderer,
    private val draftImageStorage: DraftImageStorage? = null,
    private val config: LabelSessionConfig = LabelSessionConfig()
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private val previewCoordinator = EditorPreviewCoordinator(
        renderer = renderer,
        ioDispatcher = config.ioDispatcher,
        computeDispatcher = config.computeDispatcher
    )
    private var previewJob: Job? = null

    init {
        observeSettings()
        observePrinterModel(connectionState)
        observePreviewRequests()
    }

    /** Creates a brand-new empty draft initialized from the latest persisted [AppSettings]. */
    fun startNewDraft(labelSpecId: String) {
        val freshDraft = LabelDraft.fromSettings(labelSpecId = labelSpecId, settings = _uiState.value.settings)
        replaceDraft(freshDraft)
    }

    /** Loads an existing [draft] (for example from Gallery Edit/Print) into the active session. */
    fun loadDraft(draft: LabelDraft) {
        replaceDraft(draft)
    }

    /** Toggles the `Negatyw` inversion flag on the active [LabelDraft]. */
    fun setNegative(isNegative: Boolean) {
        _uiState.update { state ->
            val current = state.draft ?: return@update state
            if (current.isNegative == isNegative) state else state.copy(draft = current.copy(isNegative = isNegative))
        }
    }

    private fun replaceDraft(nextDraft: LabelDraft) {
        val previousImagePath = _uiState.value.draft?.imageAttachment?.localImagePath
        _uiState.update { state ->
            state.copy(
                draft = nextDraft,
                isEditingText = false,
                activePanel = EditorPanel.NONE,
                fontSizeInput = NumericInputState(nextDraft.fontSizePt.toString()),
                preview = null,
                previewGeneration = state.previewGeneration + 1L,
                showImageLoadError = false
            )
        }
        if (previousImagePath != null && previousImagePath != nextDraft.imageAttachment?.localImagePath) {
            scheduleDraftImageDelete(viewModelScope, previewCoordinator, draftImageStorage, previousImagePath)
        }
    }

    /** Initializes a draft only when none exists for [labelSpecId], preserving open edits across navigation. */
    fun ensureDraftForSpec(labelSpecId: String) {
        if (_uiState.value.draft?.labelSpecId != labelSpecId) {
            startNewDraft(labelSpecId)
        }
    }

    fun onAction(action: EditorAction) {
        var obsoletePath: String? = null
        _uiState.update { state ->
            val result = EditorActionReducer.reduce(state, action, renderer, config.currentDateProvider)
            obsoletePath = result.obsoleteDraftImagePath
            result.nextState
        }
        obsoletePath?.let { path ->
            scheduleDraftImageDelete(viewModelScope, previewCoordinator, draftImageStorage, path)
        }
    }

    override fun onCleared() {
        val activeJob = previewJob
        super.onCleared()
        previewCoordinator.releaseAfter(activeJob)
    }

    private fun observeSettings() {
        viewModelScope.launch {
            settingsRepository.settings.collect { persisted ->
                _uiState.update { state ->
                    val shouldClose = !persisted.advancedMode && EditorActionReducer.isAdvancedOnly(state.activePanel)
                    state.copy(
                        settings = persisted,
                        activePanel = if (shouldClose) EditorPanel.NONE else state.activePanel
                    )
                }
            }
        }
    }

    private fun observePrinterModel(connectionState: StateFlow<PrinterConnectionState>) {
        viewModelScope.launch {
            connectionState.collect { state ->
                if (state is PrinterConnectionState.Connected) {
                    _uiState.update { current -> current.copy(printerModel = state.info.model) }
                }
            }
        }
    }

    private fun observePreviewRequests() {
        previewJob = viewModelScope.launch {
            _uiState
                .mapNotNull { state ->
                    state.draft?.let { draft ->
                        PreviewRequest(
                            draft = draft,
                            printerModel = state.printerModel,
                            advancedMode = state.settings.advancedMode,
                            includeText = !state.isEditingText,
                            generation = state.previewGeneration
                        )
                    }
                }
                .distinctUntilChanged()
                .debounce(config.previewDebounceMs)
                .collectLatest { request ->
                    val preview = previewCoordinator.renderPreview(request) ?: return@collectLatest
                    _uiState.update { state ->
                        if (matchesPreviewRequest(state, request)) state.copy(preview = preview) else state
                    }
                }
        }
    }

    /** Factory creating [LabelSessionViewModel] with explicit dependencies. */
    class Factory(
        private val settingsRepository: AppSettingsRepository,
        private val connectionState: StateFlow<PrinterConnectionState>,
        private val renderer: LabelBitmapRenderer,
        private val draftImageStorage: DraftImageStorage
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = LabelSessionViewModel(
            settingsRepository = settingsRepository,
            connectionState = connectionState,
            renderer = renderer,
            draftImageStorage = draftImageStorage
        ) as T
    }
}

private fun scheduleDraftImageDelete(
    scope: kotlinx.coroutines.CoroutineScope,
    coordinator: EditorPreviewCoordinator,
    storage: DraftImageStorage?,
    path: String
) {
    if (storage != null) {
        scope.launch { coordinator.deleteDraftImage(path, storage) }
    }
}

private fun matchesPreviewRequest(state: EditorUiState, request: PreviewRequest): Boolean =
    state.draft == request.draft &&
        state.printerModel == request.printerModel &&
        state.settings.advancedMode == request.advancedMode &&
        state.isEditingText == !request.includeText &&
        state.previewGeneration == request.generation
