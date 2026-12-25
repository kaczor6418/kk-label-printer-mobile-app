package com.kk.labelprinter.ui.print

import com.kk.labelprinter.data.settings.AppSettingsRepository
import com.kk.labelprinter.data.templates.GalleryTemplateItem
import com.kk.labelprinter.data.templates.SavedTemplate
import com.kk.labelprinter.data.templates.SavedTemplateRepository
import com.kk.labelprinter.engine.model.AppLanguage
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.DateOrder
import com.kk.labelprinter.engine.model.DateSeparator
import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.protocol.NiimbotPacket
import com.kk.labelprinter.protocol.NiimbotPrintTask
import com.kk.labelprinter.protocol.PrintBitmap1Bit
import com.kk.labelprinter.protocol.PrintJobConfig
import com.kk.labelprinter.protocol.PrintProgress
import com.kk.labelprinter.protocol.PrintTaskException
import com.kk.labelprinter.protocol.PrinterInfoType
import com.kk.labelprinter.protocol.PrinterModel
import com.kk.labelprinter.protocol.PrinterModelDetector
import com.kk.labelprinter.protocol.PrinterTransport
import com.kk.labelprinter.protocol.RequestCode
import com.kk.labelprinter.protocol.ResponseCode
import com.kk.labelprinter.protocol.TransportState
import com.kk.labelprinter.render.LabelBitmapRenderer
import com.kk.labelprinter.transport.BluetoothPrinterDevice
import com.kk.labelprinter.transport.ConnectablePrinterTransport
import com.kk.labelprinter.transport.PrinterConnectionManager
import com.kk.labelprinter.transport.PrinterDeviceDiscovery
import com.kk.labelprinter.transport.PrinterHandshakeTiming
import com.kk.labelprinter.transport.PrinterTransportFactory
import com.kk.labelprinter.transport.UsbPrinterDevice
import com.kk.labelprinter.ui.editor.EditorUiState
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PrintViewModelExecutionTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `given connected printer when execute print clicked then sends printhead bitmap with density and copies`() =
        runTest(testDispatcher) {
            val settingsRepo = ExecFakeSettingsRepository(AppSettings(printDensity = 5))
            val fakeTask = ExecFakePrintTask(
                model = PrinterModel.NIIMBOT_B1,
                emittedProgress = listOf(
                    PrintProgress.Preparing,
                    PrintProgress.Printing(printedPages = 1, totalPages = 3, 50, 0),
                    PrintProgress.Completed(totalPages = 3)
                )
            )
            val connectionManager = createConnectedManager(PrinterModel.NIIMBOT_B1)
            val viewModel = createViewModel(settingsRepo, connectionManager) { fakeTask }
            advanceUntilIdle()

            viewModel.onAction(PrintAction.UpdateCopiesInput("3"))
            viewModel.onAction(PrintAction.ExecutePrint)
            advanceUntilIdle()

            assertEquals(1, fakeTask.printCalls.size)
            val call = fakeTask.printCalls.single()
            assertEquals(3, call.config.copies)
            assertEquals(5, call.config.density)
            assertEquals(PrinterModel.NIIMBOT_B1.printheadPixels, call.bitmap.widthPx)
            assertNull(viewModel.uiState.value.progress)
            assertNull(viewModel.uiState.value.error)
            assertTrue(viewModel.uiState.value.showPrintSuccess)
        }

    @Test
    fun `given active print job when cancel clicked then cancels job invokes cancelPrint and clears modal`() =
        runTest(testDispatcher) {
            val gate = CompletableDeferred<Unit>()
            val startedLatch = CountDownLatch(1)
            val fakeTask = ExecFakePrintTask(
                model = PrinterModel.NIIMBOT_B1,
                awaitGate = gate,
                onStart = { startedLatch.countDown() }
            )
            val connectionManager = createConnectedManager(PrinterModel.NIIMBOT_B1)
            val viewModel = createViewModel(connectionManager = connectionManager) { fakeTask }
            advanceUntilIdle()

            viewModel.onAction(PrintAction.ExecutePrint)
            runCurrent()
            assertTrue(startedLatch.await(2, TimeUnit.SECONDS))
            assertNotNull(viewModel.uiState.value.progress)

            viewModel.onAction(PrintAction.CancelPrint)
            advanceUntilIdle()

            assertTrue(fakeTask.cancelCalled)
            assertNull(viewModel.uiState.value.progress)
            assertNull(viewModel.uiState.value.error)
        }

    @Test
    fun `given cancel in flight when execute print clicked then blocks re-print until cancel finishes`() =
        runTest(testDispatcher) {
            val printGate = CompletableDeferred<Unit>()
            val cancelGate = CompletableDeferred<Unit>()
            val fakeTask = ExecFakePrintTask(
                model = PrinterModel.NIIMBOT_B1,
                awaitGate = printGate,
                cancelGate = cancelGate
            )
            val connectionManager = createConnectedManager(PrinterModel.NIIMBOT_B1)
            val viewModel = createViewModel(connectionManager = connectionManager) { fakeTask }
            advanceUntilIdle()

            viewModel.onAction(PrintAction.ExecutePrint)
            runCurrent()
            assertNotNull(viewModel.uiState.value.progress)

            viewModel.onAction(PrintAction.CancelPrint)
            runCurrent()
            assertTrue(viewModel.uiState.value.isCancelling)
            assertFalse(viewModel.uiState.value.canPrint)

            viewModel.onAction(PrintAction.ExecutePrint)
            runCurrent()
            assertEquals(1, fakeTask.printCalls.size)

            cancelGate.complete(Unit)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.isCancelling)
            assertTrue(viewModel.uiState.value.canPrint)
        }

    @Test
    fun `given print failure when execute print clicked then exposes typed error and retry recovers`() =
        runTest(testDispatcher) {
            val fakeTask = ExecFakePrintTask(
                model = PrinterModel.NIIMBOT_B1,
                failureOnFirstCall = PrintTaskException.CommandRejected("PageStart")
            )
            val connectionManager = createConnectedManager(PrinterModel.NIIMBOT_B1)
            val viewModel = createViewModel(connectionManager = connectionManager) { fakeTask }
            advanceUntilIdle()

            viewModel.onAction(PrintAction.ExecutePrint)
            advanceUntilIdle()

            assertEquals(PrintError.CommandRejected, viewModel.uiState.value.error)
            assertNull(viewModel.uiState.value.progress)

            viewModel.onAction(PrintAction.RetryPrint)
            advanceUntilIdle()

            assertNull(viewModel.uiState.value.error)
            assertTrue(viewModel.uiState.value.showPrintSuccess)
            assertEquals(2, fakeTask.printCalls.size)
        }

    @Test
    fun `given disconnected printer when execute print clicked then shows disconnected error`() =
        runTest(testDispatcher) {
            val connectionManager = PrinterConnectionManager(
                transportFactory = ExecFakeTransportFactory(),
                deviceDiscovery = ExecFakeDeviceDiscovery(),
                ioDispatcher = testDispatcher
            )
            val viewModel = createViewModel(connectionManager = connectionManager)
            advanceUntilIdle()

            viewModel.onAction(PrintAction.ExecutePrint)
            advanceUntilIdle()

            assertEquals(PrintError.PrinterDisconnected, viewModel.uiState.value.error)
        }

    @Test
    fun `given zero totalPages in print progress then clamps safely without throwing`() = runTest(testDispatcher) {
        val fakeTask = ExecFakePrintTask(
            model = PrinterModel.NIIMBOT_B1,
            emittedProgress = listOf(
                PrintProgress.Printing(printedPages = 0, totalPages = 0, 10, 0),
                PrintProgress.Completed(totalPages = 1)
            )
        )
        val connectionManager = createConnectedManager(PrinterModel.NIIMBOT_B1)
        val viewModel = createViewModel(connectionManager = connectionManager) { fakeTask }
        advanceUntilIdle()

        viewModel.onAction(PrintAction.ExecutePrint)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.error)
        assertTrue(viewModel.uiState.value.showPrintSuccess)
    }

    private suspend fun createConnectedManager(model: PrinterModel): PrinterConnectionManager {
        val manager = PrinterConnectionManager(
            transportFactory = ExecFakeTransportFactory(model),
            deviceDiscovery = ExecFakeDeviceDiscovery(),
            ioDispatcher = testDispatcher,
            timing = PrinterHandshakeTiming(
                connectTimeoutMs = 200L,
                infoTimeoutMs = 200L,
                rfidTimeoutMs = 200L,
                rfidRetryDelayMs = 0L,
                rfidMaxRetries = 0
            )
        )
        manager.connect(
            BluetoothPrinterDevice("00:11:22:33:44:55", "Niimbot B1", isBonded = true),
            advancedMode = true
        )
        return manager
    }

    private fun createViewModel(
        settingsRepository: AppSettingsRepository = ExecFakeSettingsRepository(AppSettings()),
        connectionManager: PrinterConnectionManager,
        printTaskFactory: (PrinterModel) -> NiimbotPrintTask = { ExecFakePrintTask(it) }
    ): PrintViewModel {
        val session = MutableStateFlow(
            EditorUiState(
                draft = LabelDraft.fromSettings(LabelSpec.RECT_50X30.id, AppSettings()).copy(text = "Test")
            )
        )
        return PrintViewModel(
            settingsRepository = settingsRepository,
            connectionManager = connectionManager,
            templateRepository = ExecFakeTemplateRepository(),
            renderer = LabelBitmapRenderer(),
            session = PrintSessionBridge(session) {},
            config = PrintViewModelConfig(
                ioDispatcher = testDispatcher,
                computeDispatcher = testDispatcher,
                printTaskFactory = printTaskFactory
            )
        )
    }
}

private data class ExecRecordedCall(val bitmap: PrintBitmap1Bit, val config: PrintJobConfig)

private class ExecFakePrintTask(
    override val model: PrinterModel,
    private val emittedProgress: List<PrintProgress> = listOf(PrintProgress.Completed(1)),
    private val awaitGate: CompletableDeferred<Unit>? = null,
    private val cancelGate: CompletableDeferred<Unit>? = null,
    private val failureOnFirstCall: Throwable? = null,
    private val onStart: () -> Unit = {}
) : NiimbotPrintTask {
    val printCalls = mutableListOf<ExecRecordedCall>()
    var cancelCalled: Boolean = false
    private var callCount = 0

    override suspend fun print(
        transport: PrinterTransport,
        bitmap: PrintBitmap1Bit,
        config: PrintJobConfig,
        onProgress: suspend (PrintProgress) -> Unit
    ) {
        callCount++
        printCalls += ExecRecordedCall(bitmap, config)
        onStart()
        if (callCount == 1 && failureOnFirstCall != null) {
            throw failureOnFirstCall
        }
        onProgress(PrintProgress.Preparing)
        awaitGate?.await()
        for (progress in emittedProgress) {
            onProgress(progress)
        }
    }

    override suspend fun cancelPrint(transport: PrinterTransport): Boolean {
        cancelGate?.await()
        cancelCalled = true
        return true
    }
}

private class ExecFakeSettingsRepository(initial: AppSettings) : AppSettingsRepository {
    private val state = MutableStateFlow(initial)
    override val settings: Flow<AppSettings> = state
    override suspend fun setLanguage(language: AppLanguage) = updateSettings { it.copy(language = language) }
    override suspend fun setDefaultFontSizePt(fontSizePt: Int) =
        updateSettings { it.copy(defaultFontSizePt = fontSizePt) }

    override suspend fun setDefaultFontFamily(fontFamily: FontFamilyId) =
        updateSettings { it.copy(defaultFontFamily = fontFamily) }

    override suspend fun setAdvancedMode(enabled: Boolean) = updateSettings { it.copy(advancedMode = enabled) }
    override suspend fun setImageNudgeStepPx(stepPx: Int) = updateSettings {
        it.copy(imageNudgeStepPx = stepPx)
    }

    override suspend fun setDateOrder(dateOrder: DateOrder) = updateSettings { it.copy(dateOrder = dateOrder) }
    override suspend fun setDateSeparator(dateSeparator: DateSeparator) =
        updateSettings { it.copy(dateSeparator = dateSeparator) }

    override suspend fun setPrintDensity(density: Int) = updateSettings { it.copy(printDensity = density) }
    override suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        state.update(transform)
    }
}

private class ExecFakeTemplateRepository : SavedTemplateRepository {
    override fun observeAll(): Flow<List<SavedTemplate>> = flowOf(emptyList())
    override fun observeForGallery(activeLabelSpecId: String?): Flow<List<GalleryTemplateItem>> = flowOf(emptyList())
    override suspend fun getById(id: String): SavedTemplate? = null
    override suspend fun saveFromDraft(draft: LabelDraft): SavedTemplate = error("Unused")
    override suspend fun createEditableDraft(templateId: String): LabelDraft? = null
    override suspend fun deleteTemplate(templateId: String) = Unit
}

private class ExecFakeDeviceDiscovery : PrinterDeviceDiscovery {
    override fun listBluetoothDevices(): List<BluetoothPrinterDevice> = emptyList()
    override fun listUsbDevices(): List<UsbPrinterDevice> = emptyList()
}

private class ExecFakeTransportFactory(
    private val model: PrinterModel = PrinterModel.NIIMBOT_B1
) : PrinterTransportFactory {
    override fun createBleTransport(device: BluetoothPrinterDevice): ConnectablePrinterTransport =
        ExecFakeConnectTransport(model)

    override fun createClassicSppTransport(device: BluetoothPrinterDevice): ConnectablePrinterTransport =
        ExecFakeConnectTransport(model)

    override fun createUsbTransport(device: UsbPrinterDevice): ConnectablePrinterTransport =
        ExecFakeConnectTransport(model)
}

private class ExecFakeConnectTransport(private val model: PrinterModel) : ConnectablePrinterTransport {
    private val mutableState = MutableStateFlow(TransportState.DISCONNECTED)
    private val incomingFlow = MutableSharedFlow<ByteArray>(extraBufferCapacity = 16)
    override val connectionState = mutableState
    override val incomingBytes: Flow<ByteArray> = incomingFlow

    override suspend fun connect() {
        mutableState.value = TransportState.CONNECTED
    }

    override suspend fun write(packet: ByteArray, withResponse: Boolean) {
        val cmdOffset = if (packet.firstOrNull() == 0x03.toByte()) 3 else 2
        when (packet.getOrNull(cmdOffset)) {
            RequestCode.CONNECT ->
                incomingFlow.emit(NiimbotPacket(ResponseCode.CONNECT_ACK, byteArrayOf(0x01)).toBytes())
            RequestCode.GET_INFO -> {
                val code = if (model == PrinterModel.NIIMBOT_B1_PRO) {
                    PrinterModelDetector.B1_PRO_DEVICE_TYPE_CODE
                } else {
                    PrinterModelDetector.B1_DEVICE_TYPE_CODE
                }
                val payload = byteArrayOf(((code shr 8) and 0xFF).toByte(), (code and 0xFF).toByte())
                incomingFlow.emit(NiimbotPacket(PrinterInfoType.DEVICE_TYPE.expectedResponseCode, payload).toBytes())
            }
            RequestCode.RFID_INFO ->
                incomingFlow.emit(NiimbotPacket(ResponseCode.RFID_INFO, byteArrayOf(0x00)).toBytes())
        }
    }

    override suspend fun disconnect() {
        mutableState.value = TransportState.DISCONNECTED
    }
}
