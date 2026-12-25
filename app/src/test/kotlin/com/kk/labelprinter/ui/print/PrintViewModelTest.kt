package com.kk.labelprinter.ui.print

import android.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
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
import com.kk.labelprinter.protocol.PrinterModel
import com.kk.labelprinter.render.LabelBitmapRenderer
import com.kk.labelprinter.transport.BluetoothPrinterDevice
import com.kk.labelprinter.transport.ConnectablePrinterTransport
import com.kk.labelprinter.transport.PrinterConnectionManager
import com.kk.labelprinter.transport.PrinterDeviceDiscovery
import com.kk.labelprinter.transport.PrinterTransportFactory
import com.kk.labelprinter.transport.UsbPrinterDevice
import com.kk.labelprinter.ui.editor.EditorUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PrintViewModelTest {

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
    fun `given active draft when initialized then renders 1-bit WYSIWYG preview for printer dpi`() =
        runTest(testDispatcher) {
            val draft = LabelDraft.fromSettings(LabelSpec.RECT_50X30.id, AppSettings()).copy(text = "Maliny")
            val sessionState = MutableStateFlow(
                EditorUiState(
                    settings = AppSettings(),
                    printerModel = PrinterModel.NIIMBOT_B1_PRO,
                    draft = draft
                )
            )
            val viewModel = createViewModel(sessionState = sessionState)

            advanceUntilIdle()

            val preview = viewModel.uiState.value.preview
            assertNotNull(preview)
            assertEquals(PrinterModel.NIIMBOT_B1_PRO, viewModel.uiState.value.printerModel)
            assertEquals(591, preview!!.widthPx)
            assertEquals(354, preview.heightPx)
        }

    @Test
    fun `given copies bounds 1 to 99 when stepped or typed then clamps and validates input`() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()
            advanceUntilIdle()

            assertEquals(1, viewModel.uiState.value.copies)
            viewModel.onAction(PrintAction.StepCopies(-1))
            assertEquals(1, viewModel.uiState.value.copies)

            viewModel.onAction(PrintAction.UpdateCopiesInput("12"))
            assertEquals(12, viewModel.uiState.value.copies)
            assertFalse(viewModel.uiState.value.copiesInput.isInvalid)

            viewModel.onAction(PrintAction.UpdateCopiesInput("0"))
            assertEquals(12, viewModel.uiState.value.copies)
            assertTrue(viewModel.uiState.value.copiesInput.isInvalid)

            viewModel.onAction(PrintAction.UpdateCopiesInput("99"))
            assertEquals(99, viewModel.uiState.value.copies)
            assertFalse(viewModel.uiState.value.copiesInput.isInvalid)

            viewModel.onAction(PrintAction.StepCopies(1))
            assertEquals(99, viewModel.uiState.value.copies)
        }

    @Test
    fun `given draft when negative toggled then updates session negative flag and rerenders preview`() =
        runTest(testDispatcher) {
            var updatedNegative: Boolean? = null
            val sessionState = MutableStateFlow(
                EditorUiState(
                    draft = LabelDraft.fromSettings(LabelSpec.ROUND_50.id, AppSettings()).copy(text = "Ogórki")
                )
            )
            val viewModel = createViewModel(
                sessionState = sessionState,
                onSetNegative = { negative ->
                    updatedNegative = negative
                    sessionState.update { state -> state.copy(draft = state.draft?.copy(isNegative = negative)) }
                }
            )
            advanceUntilIdle()
            val normalPreview = viewModel.uiState.value.preview
            assertNotNull(normalPreview)

            viewModel.onAction(PrintAction.ToggleNegative(true))
            advanceUntilIdle()

            assertEquals(true, updatedNegative)
            assertTrue(viewModel.uiState.value.isNegative)
            assertNotNull(viewModel.uiState.value.preview)
            assertFalse(normalPreview!!.bitmap === viewModel.uiState.value.preview!!.bitmap)
        }

    @Test
    fun `given advanced mode when save template clicked then persists frozen draft and shows saved banner`() =
        runTest(testDispatcher) {
            val templateRepo = FakePrintTemplateRepository()
            val settingsRepo = FakePrintSettingsRepository(AppSettings(advancedMode = true))
            val draft = LabelDraft.fromSettings(LabelSpec.RECT_50X30.id, AppSettings(advancedMode = true))
                .copy(text = "Dżem truskawkowy", isNegative = true)
            val viewModel = createViewModel(
                settingsRepository = settingsRepo,
                templateRepository = templateRepo,
                sessionState = MutableStateFlow(
                    EditorUiState(settings = AppSettings(advancedMode = true), draft = draft)
                )
            )
            advanceUntilIdle()

            viewModel.onAction(PrintAction.SaveTemplate)
            advanceUntilIdle()

            assertEquals(1, templateRepo.savedDrafts.size)
            assertEquals("Dżem truskawkowy", templateRepo.savedDrafts.single().text)
            assertTrue(templateRepo.savedDrafts.single().isNegative)
            assertTrue(viewModel.uiState.value.showTemplateSaved)
        }

    @Test
    fun `given simple mode when save template clicked then does not save`() = runTest(testDispatcher) {
        val templateRepo = FakePrintTemplateRepository()
        val settingsRepo = FakePrintSettingsRepository(AppSettings(advancedMode = false))
        val viewModel = createViewModel(
            settingsRepository = settingsRepo,
            templateRepository = templateRepo
        )
        advanceUntilIdle()

        viewModel.onAction(PrintAction.SaveTemplate)
        advanceUntilIdle()

        assertTrue(templateRepo.savedDrafts.isEmpty())
        assertFalse(viewModel.uiState.value.showTemplateSaved)
    }

    @Test
    fun `given 50mm negative label on B1 Pro 300 dpi then preview clips outer 12px margins`() =
        runTest(testDispatcher) {
            val draft = LabelDraft.fromSettings(LabelSpec.RECT_50X30.id, AppSettings())
                .copy(text = "Dżem", isNegative = true)
            val sessionState = MutableStateFlow(
                EditorUiState(
                    settings = AppSettings(),
                    printerModel = PrinterModel.NIIMBOT_B1_PRO,
                    draft = draft
                )
            )
            val viewModel = createViewModel(sessionState = sessionState)
            advanceUntilIdle()

            val preview = viewModel.uiState.value.preview!!
            assertEquals(591, preview.widthPx)
            assertEquals(354, preview.heightPx)
            val bitmap = preview.bitmap.asAndroidBitmap()
            val midY = preview.heightPx / 2
            // 50 mm at 300 DPI = 591 px; B1 Pro printhead = 567 px -> 12 px unprintable on each side.
            for (x in 0 until 12) {
                assertEquals("Left unprintable margin x=$x should be white", Color.WHITE, bitmap.getPixel(x, midY))
            }
            for (x in 579 until 591) {
                assertEquals("Right unprintable margin x=$x should be white", Color.WHITE, bitmap.getPixel(x, midY))
            }
            assertEquals(Color.BLACK, bitmap.getPixel(12, midY))
            assertEquals(Color.BLACK, bitmap.getPixel(578, midY))
        }

    @Test
    fun `given 50mm round negative label on B1 Pro 300 dpi then preview keeps circle and clips edges`() =
        runTest(testDispatcher) {
            val draft = LabelDraft.fromSettings(LabelSpec.ROUND_50.id, AppSettings())
                .copy(text = "", isNegative = true)
            val sessionState = MutableStateFlow(
                EditorUiState(
                    settings = AppSettings(),
                    printerModel = PrinterModel.NIIMBOT_B1_PRO,
                    draft = draft
                )
            )
            val viewModel = createViewModel(sessionState = sessionState)
            advanceUntilIdle()

            val preview = viewModel.uiState.value.preview!!
            assertEquals(591, preview.widthPx)
            assertEquals(591, preview.heightPx)
            val bitmap = preview.bitmap.asAndroidBitmap()
            val midY = preview.heightPx / 2
            assertEquals(Color.WHITE, bitmap.getPixel(11, midY))
            assertEquals(Color.BLACK, bitmap.getPixel(12, midY))
            assertEquals(Color.BLACK, bitmap.getPixel(578, midY))
            assertEquals(Color.WHITE, bitmap.getPixel(579, midY))
        }

    private fun createViewModel(
        settingsRepository: AppSettingsRepository = FakePrintSettingsRepository(AppSettings()),
        templateRepository: SavedTemplateRepository = FakePrintTemplateRepository(),
        sessionState: MutableStateFlow<EditorUiState> = MutableStateFlow(
            EditorUiState(
                draft = LabelDraft.fromSettings(LabelSpec.RECT_50X30.id, AppSettings()).copy(text = "Test")
            )
        ),
        onSetNegative: ((Boolean) -> Unit)? = null
    ): PrintViewModel {
        val manager = PrinterConnectionManager(
            transportFactory = UnusedTransportFactory(),
            deviceDiscovery = UnusedDeviceDiscovery(),
            ioDispatcher = testDispatcher
        )
        val negativeHandler = onSetNegative ?: { negative ->
            sessionState.update { state -> state.copy(draft = state.draft?.copy(isNegative = negative)) }
        }
        return PrintViewModel(
            settingsRepository = settingsRepository,
            connectionManager = manager,
            templateRepository = templateRepository,
            renderer = LabelBitmapRenderer(),
            session = PrintSessionBridge(sessionState, negativeHandler),
            config = PrintViewModelConfig(
                ioDispatcher = testDispatcher,
                computeDispatcher = testDispatcher
            )
        )
    }
}

private class FakePrintSettingsRepository(initial: AppSettings) : AppSettingsRepository {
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

private class FakePrintTemplateRepository : SavedTemplateRepository {
    val savedDrafts = mutableListOf<LabelDraft>()
    override fun observeAll(): Flow<List<SavedTemplate>> = flowOf(emptyList())
    override fun observeForGallery(activeLabelSpecId: String?): Flow<List<GalleryTemplateItem>> = flowOf(emptyList())
    override suspend fun getById(id: String): SavedTemplate? = null
    override suspend fun saveFromDraft(draft: LabelDraft): SavedTemplate {
        savedDrafts += draft
        return SavedTemplate(
            id = "tpl_${savedDrafts.size}",
            labelSpecId = draft.labelSpecId,
            text = draft.text,
            fontFamily = draft.fontFamily,
            fontSizePt = draft.fontSizePt,
            isBold = draft.isBold,
            isItalic = draft.isItalic,
            isUnderline = draft.isUnderline,
            textOffsetPx = draft.textOffsetPx,
            isTextManuallyMoved = draft.isTextManuallyMoved,
            iconId = draft.iconId,
            formattedDate = draft.formattedDate,
            imageAttachment = draft.imageAttachment,
            isNegative = draft.isNegative,
            createdAt = 1_000L
        )
    }

    override suspend fun createEditableDraft(templateId: String): LabelDraft? = null
    override suspend fun deleteTemplate(templateId: String) = Unit
}

private class UnusedDeviceDiscovery : PrinterDeviceDiscovery {
    override fun listBluetoothDevices(): List<BluetoothPrinterDevice> = emptyList()
    override fun listUsbDevices(): List<UsbPrinterDevice> = emptyList()
}

private class UnusedTransportFactory : PrinterTransportFactory {
    override fun createBleTransport(device: BluetoothPrinterDevice): ConnectablePrinterTransport = UnusedTransport()
    override fun createClassicSppTransport(device: BluetoothPrinterDevice): ConnectablePrinterTransport =
        UnusedTransport()

    override fun createUsbTransport(device: UsbPrinterDevice): ConnectablePrinterTransport = UnusedTransport()
}

private class UnusedTransport : ConnectablePrinterTransport {
    override val connectionState = MutableStateFlow(com.kk.labelprinter.protocol.TransportState.DISCONNECTED)
    override val incomingBytes: Flow<ByteArray> = emptyFlow()
    override suspend fun connect() = Unit
    override suspend fun write(packet: ByteArray, withResponse: Boolean) = Unit
    override suspend fun disconnect() = Unit
}
