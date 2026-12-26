package com.kk.labelprinter.ui.editor

import android.graphics.Bitmap
import android.graphics.Color
import com.kk.labelprinter.engine.layout.NudgeDirection
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.DateOrder
import com.kk.labelprinter.engine.model.DateSeparator
import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.engine.model.OffsetPx
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.protocol.PrinterModel
import com.kk.labelprinter.protocol.RfidDetectionResult
import com.kk.labelprinter.render.LabelBitmapRenderer
import com.kk.labelprinter.render.PrintBitmapConverter
import com.kk.labelprinter.transport.BluetoothPrinterDevice
import com.kk.labelprinter.transport.ConnectedPrinterInfo
import com.kk.labelprinter.transport.PrinterConnectionKind
import com.kk.labelprinter.transport.PrinterConnectionState
import com.kk.labelprinter.ui.start.FakeAppSettingsRepository
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LabelSessionViewModelTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()
    private val fixedDate = LocalDate.of(2026, 12, 25)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `given open draft when settings default font and size change then draft stays unchanged`() = runTest {
        val repo = FakeAppSettingsRepository(
            AppSettings(
                defaultFontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
                defaultFontSizePt = 20,
                advancedMode = true
            )
        )
        val viewModel = createViewModel(repo)
        advanceUntilIdle()

        viewModel.startNewDraft(LabelSpec.RECT_50X30.id)
        viewModel.onAction(EditorAction.UpdateText("Ogórki kiszone"))
        viewModel.onAction(EditorAction.ToggleBold)
        viewModel.onAction(EditorAction.ToggleDate)
        advanceUntilIdle()

        repo.setDefaultFontFamily(FontFamilyId.MERRIWEATHER)
        repo.setDefaultFontSizePt(32)
        advanceUntilIdle()

        val draft = requireNotNull(viewModel.uiState.value.draft)
        assertEquals("Ogórki kiszone", draft.text)
        assertEquals(FontFamilyId.ATKINSON_HYPERLEGIBLE, draft.fontFamily)
        assertEquals(20, draft.fontSizePt)
        assertTrue(draft.isBold)
        assertEquals("25-12-2026", draft.formattedDate)
        assertEquals(FontFamilyId.MERRIWEATHER, viewModel.uiState.value.settings.defaultFontFamily)
        assertEquals(32, viewModel.uiState.value.settings.defaultFontSizePt)
    }

    @Test
    fun `given settings updated when new draft started then uses latest global defaults`() = runTest {
        val repo = FakeAppSettingsRepository(
            AppSettings(defaultFontFamily = FontFamilyId.ROBOTO, defaultFontSizePt = 26)
        )
        val viewModel = createViewModel(repo)
        advanceUntilIdle()

        viewModel.startNewDraft(LabelSpec.SQUARE_40X40.id)
        advanceUntilIdle()

        val draft = requireNotNull(viewModel.uiState.value.draft)
        assertEquals(LabelSpec.SQUARE_40X40.id, draft.labelSpecId)
        assertEquals(FontFamilyId.ROBOTO, draft.fontFamily)
        assertEquals(26, draft.fontSizePt)
    }

    @Test
    fun `given icon present and text manually moved when text edit finishes then group recenters`() = runTest {
        val repo = FakeAppSettingsRepository(AppSettings(advancedMode = true))
        val viewModel = createViewModel(repo)
        advanceUntilIdle()

        viewModel.startNewDraft(LabelSpec.RECT_50X30.id)
        viewModel.onAction(EditorAction.UpdateText("Powidła"))
        viewModel.onAction(EditorAction.SelectIcon("fruit_apple"))
        viewModel.onAction(EditorAction.DragText(OffsetPx(20f, -15f)))
        assertTrue(requireNotNull(viewModel.uiState.value.draft).isTextManuallyMoved)

        viewModel.onAction(EditorAction.UpdateText("Powidła śliwkowe"))
        viewModel.onAction(EditorAction.FinishTextEdit)
        advanceUntilIdle()

        val draft = requireNotNull(viewModel.uiState.value.draft)
        assertFalse(draft.isTextManuallyMoved)
        assertEquals(OffsetPx(), draft.textOffsetPx)
        assertFalse(viewModel.uiState.value.isEditingText)
    }

    @Test
    fun `given selected icon tapped again when toggling then removes icon and recenters text`() = runTest {
        val repo = FakeAppSettingsRepository(AppSettings(advancedMode = true))
        val viewModel = createViewModel(repo)
        advanceUntilIdle()

        viewModel.startNewDraft(LabelSpec.RECT_50X30.id)
        viewModel.onAction(EditorAction.UpdateText("Dżem"))
        viewModel.onAction(EditorAction.SelectIcon("fruit_apple"))
        assertEquals("fruit_apple", viewModel.uiState.value.draft?.iconId)

        viewModel.onAction(EditorAction.SelectIcon("fruit_apple"))
        assertNull(viewModel.uiState.value.draft?.iconId)
        assertFalse(requireNotNull(viewModel.uiState.value.draft).isTextManuallyMoved)
    }

    @Test
    fun `given custom date format settings when date toggled on and off then updates formatted date`() = runTest {
        val repo = FakeAppSettingsRepository(
            AppSettings(dateOrder = DateOrder.YYYY_MM_DD, dateSeparator = DateSeparator.DOT)
        )
        val viewModel = createViewModel(repo)
        advanceUntilIdle()

        viewModel.startNewDraft(LabelSpec.ROUND_50.id)
        viewModel.onAction(EditorAction.ToggleDate)
        assertEquals("2026.12.25", viewModel.uiState.value.draft?.formattedDate)

        viewModel.onAction(EditorAction.ToggleDate)
        assertNull(viewModel.uiState.value.draft?.formattedDate)
    }

    @Test
    fun `given simple mode when advanced text or image actions dispatched then ignored`() = runTest {
        val repo = FakeAppSettingsRepository(AppSettings(advancedMode = false))
        val viewModel = createViewModel(repo)
        advanceUntilIdle()

        viewModel.startNewDraft(LabelSpec.RECT_50X30.id)
        viewModel.onAction(EditorAction.TogglePanel(EditorPanel.TEXT_STYLE))
        assertEquals(EditorPanel.NONE, viewModel.uiState.value.activePanel)

        viewModel.onAction(EditorAction.ToggleBold)
        assertFalse(requireNotNull(viewModel.uiState.value.draft).isBold)

        viewModel.onAction(EditorAction.ImageImported("/tmp/fake.png"))
        assertNull(viewModel.uiState.value.draft?.imageAttachment)
    }

    @Test
    fun `given advanced mode when image nudged centered fitted and removed then applies configured step`() = runTest {
        val repo = FakeAppSettingsRepository(AppSettings(advancedMode = true, imageNudgeStepPx = 15))
        val viewModel = createViewModel(repo)
        advanceUntilIdle()

        viewModel.startNewDraft(LabelSpec.RECT_50X30.id)
        val imageFile = createSampleImageFile("sample.png")
        viewModel.onAction(EditorAction.ImageImported(imageFile.absolutePath))
        assertEquals(EditorPanel.IMAGE_CONTROLS, viewModel.uiState.value.activePanel)

        viewModel.onAction(EditorAction.NudgeImage(NudgeDirection.RIGHT))
        viewModel.onAction(EditorAction.NudgeImage(NudgeDirection.DOWN))
        assertEquals(15f, viewModel.uiState.value.draft?.imageAttachment?.offsetX)
        assertEquals(15f, viewModel.uiState.value.draft?.imageAttachment?.offsetY)

        viewModel.onAction(EditorAction.NudgeImage(NudgeDirection.LEFT))
        viewModel.onAction(EditorAction.NudgeImage(NudgeDirection.UP))
        assertEquals(0f, viewModel.uiState.value.draft?.imageAttachment?.offsetX)
        assertEquals(0f, viewModel.uiState.value.draft?.imageAttachment?.offsetY)

        viewModel.onAction(EditorAction.TransformImage(scaleFactor = 1.5f, panDeltaCanvasPx = OffsetPx(12f, -8f)))
        viewModel.onAction(EditorAction.CenterImageHorizontally)
        assertEquals(0f, viewModel.uiState.value.draft?.imageAttachment?.offsetX)
        assertEquals(-8f, viewModel.uiState.value.draft?.imageAttachment?.offsetY)

        viewModel.onAction(EditorAction.CenterImageVertically)
        assertEquals(0f, viewModel.uiState.value.draft?.imageAttachment?.offsetY)

        viewModel.onAction(EditorAction.FitImageToLabel)
        assertEquals(1.0f, viewModel.uiState.value.draft?.imageAttachment?.scale)

        viewModel.onAction(EditorAction.RemoveImage)
        assertNull(viewModel.uiState.value.draft?.imageAttachment)
        assertEquals(EditorPanel.NONE, viewModel.uiState.value.activePanel)
    }

    @Test
    fun `given advanced mode when text styles updated then clamps font size within 8 to 72`() = runTest {
        val repo = FakeAppSettingsRepository(AppSettings(advancedMode = true, defaultFontSizePt = 20))
        val viewModel = createViewModel(repo)
        advanceUntilIdle()

        viewModel.startNewDraft(LabelSpec.RECT_50X30.id)
        viewModel.onAction(EditorAction.SelectFontFamily(FontFamilyId.NUNITO))
        viewModel.onAction(EditorAction.ToggleBold)
        viewModel.onAction(EditorAction.ToggleItalic)
        viewModel.onAction(EditorAction.ToggleUnderline)
        viewModel.onAction(EditorAction.UpdateFontSizeInput("99"))
        assertTrue(viewModel.uiState.value.fontSizeInput.isInvalid)
        assertEquals(20, viewModel.uiState.value.draft?.fontSizePt)

        viewModel.onAction(EditorAction.UpdateFontSizeInput("72"))
        assertFalse(viewModel.uiState.value.fontSizeInput.isInvalid)
        assertEquals(72, viewModel.uiState.value.draft?.fontSizePt)

        viewModel.onAction(EditorAction.StepFontSize(deltaPt = 1))
        assertEquals(72, viewModel.uiState.value.draft?.fontSizePt)

        viewModel.onAction(EditorAction.UpdateFontSizeInput("8"))
        viewModel.onAction(EditorAction.StepFontSize(deltaPt = -1))
        val draft = requireNotNull(viewModel.uiState.value.draft)
        assertEquals(8, draft.fontSizePt)
        assertEquals(FontFamilyId.NUNITO, draft.fontFamily)
        assertTrue(draft.isBold)
        assertTrue(draft.isItalic)
        assertTrue(draft.isUnderline)
    }

    @Test
    fun `given advanced mode disabled while text panel open then closes panel immediately`() = runTest {
        val repo = FakeAppSettingsRepository(AppSettings(advancedMode = true))
        val viewModel = createViewModel(repo)
        advanceUntilIdle()

        viewModel.startNewDraft(LabelSpec.RECT_50X30.id)
        viewModel.onAction(EditorAction.TogglePanel(EditorPanel.TEXT_STYLE))
        assertEquals(EditorPanel.TEXT_STYLE, viewModel.uiState.value.activePanel)

        repo.setAdvancedMode(false)
        advanceUntilIdle()

        assertEquals(EditorPanel.NONE, viewModel.uiState.value.activePanel)
    }

    @Test
    fun `given b1 pro connected when draft updated then preview renders at 300 dpi after debounce`() = runTest {
        val repo = FakeAppSettingsRepository()
        val connectionFlow = MutableStateFlow<PrinterConnectionState>(
            PrinterConnectionState.Connected(
                ConnectedPrinterInfo(
                    device = BluetoothPrinterDevice("AA:BB:CC:DD:EE:FF", "Niimbot B1 Pro", true),
                    model = PrinterModel.NIIMBOT_B1_PRO,
                    transportKind = PrinterConnectionKind.BLE,
                    rfidResult = RfidDetectionResult.NotDetected
                )
            )
        )
        val viewModel = createViewModel(repo, connectionFlow)
        advanceUntilIdle()

        viewModel.startNewDraft(LabelSpec.RECT_50X30.id)
        viewModel.onAction(EditorAction.UpdateText("Miód lipowy"))
        advanceTimeBy(150L)
        advanceUntilIdle()

        val preview = viewModel.uiState.value.preview
        assertNotNull(preview)
        assertEquals(PrinterModel.NIIMBOT_B1_PRO, viewModel.uiState.value.printerModel)
        assertEquals(591, preview?.widthPx)
        assertEquals(354, preview?.heightPx)
    }

    @Test
    fun `given print bitmap 1 bit when converted to argb then maps black and white accurately`() {
        val row = byteArrayOf(0b10100000.toByte())
        val printBitmap = com.kk.labelprinter.protocol.PrintBitmap1Bit(
            widthPx = 4,
            heightPx = 1,
            packedRows = arrayOf(row)
        )

        val bitmap = PrintBitmapConverter.toArgbBitmap(printBitmap)
        try {
            assertEquals(Color.BLACK, bitmap.getPixel(0, 0))
            assertEquals(Color.WHITE, bitmap.getPixel(1, 0))
            assertEquals(Color.BLACK, bitmap.getPixel(2, 0))
            assertEquals(Color.WHITE, bitmap.getPixel(3, 0))
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun `given identical draft reloaded from gallery when loadDraft called then still renders preview immediately`() =
        runTest(testDispatcher) {
            val viewModel = createViewModel(FakeAppSettingsRepository())
            val templateDraft = LabelDraft.fromSettings(LabelSpec.RECT_50X30.id, AppSettings()).copy(text = "Dżem")

            viewModel.loadDraft(templateDraft)
            advanceUntilIdle()
            assertNotNull(viewModel.uiState.value.preview)

            // Reloading the exact same draft (e.g., saving to Gallery then clicking Edit) must not stay blank.
            viewModel.loadDraft(templateDraft)
            advanceUntilIdle()
            assertNotNull(viewModel.uiState.value.preview)
        }

    private fun createViewModel(
        repo: FakeAppSettingsRepository,
        connectionState: MutableStateFlow<PrinterConnectionState> =
            MutableStateFlow(PrinterConnectionState.Disconnected)
    ): LabelSessionViewModel = LabelSessionViewModel(
        settingsRepository = repo,
        connectionState = connectionState,
        renderer = LabelBitmapRenderer(),
        config = LabelSessionConfig(
            ioDispatcher = testDispatcher,
            computeDispatcher = testDispatcher,
            currentDateProvider = { fixedDate },
            previewDebounceMs = 100L
        )
    )

    private fun createSampleImageFile(name: String): File {
        val file = tempFolder.newFile(name)
        val bitmap = Bitmap.createBitmap(100, 80, Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(Color.DKGRAY)
            file.outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        } finally {
            bitmap.recycle()
        }
        return file
    }
}
