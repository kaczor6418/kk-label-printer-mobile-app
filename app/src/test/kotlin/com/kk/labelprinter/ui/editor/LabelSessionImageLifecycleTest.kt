package com.kk.labelprinter.ui.editor

import android.graphics.Bitmap
import android.graphics.Color
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.OffsetPx
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.render.LabelBitmapRenderer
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
class LabelSessionImageLifecycleTest {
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
    fun `given image replaced rapidly with storage when preview rendered then deletes old file safely`() = runTest {
        val repo = FakeAppSettingsRepository(AppSettings(advancedMode = true))
        val draftDir = File(tempFolder.root, "draft_images")
        val storage = FileDraftImageStorage(draftImagesDir = draftDir, ioDispatcher = testDispatcher)
        val firstPath = requireNotNull(
            storage.importStream { createSampleImageFile("first.png").inputStream() }.getOrNull()
        )
        val secondPath = requireNotNull(
            storage.importStream { createSampleImageFile("second.png").inputStream() }.getOrNull()
        )
        val viewModel = createViewModel(repo, draftImageStorage = storage)
        advanceUntilIdle()

        viewModel.startNewDraft(LabelSpec.RECT_50X30.id)
        viewModel.onAction(EditorAction.ImageImported(firstPath))
        viewModel.onAction(EditorAction.ImageImported(secondPath))
        advanceTimeBy(200L)
        advanceUntilIdle()

        assertFalse(File(firstPath).exists())
        assertTrue(File(secondPath).exists())
        assertEquals(secondPath, viewModel.uiState.value.draft?.imageAttachment?.localImagePath)
        assertNotNull(viewModel.uiState.value.preview)
    }

    @Test
    fun `given invalid image transform values when dispatched then leaves attachment unchanged`() = runTest {
        val repo = FakeAppSettingsRepository(AppSettings(advancedMode = true))
        val viewModel = createViewModel(repo)
        advanceUntilIdle()

        viewModel.startNewDraft(LabelSpec.RECT_50X30.id)
        val imageFile = createSampleImageFile("transform.png")
        viewModel.onAction(EditorAction.ImageImported(imageFile.absolutePath))
        val before = viewModel.uiState.value.draft?.imageAttachment

        viewModel.onAction(EditorAction.TransformImage(Float.NaN, OffsetPx(0f, 0f)))
        viewModel.onAction(EditorAction.TransformImage(0f, OffsetPx(10f, 10f)))
        viewModel.onAction(EditorAction.TransformImage(-1f, OffsetPx(5f, 5f)))
        viewModel.onAction(EditorAction.TransformImage(1.2f, OffsetPx(Float.POSITIVE_INFINITY, 0f)))

        assertEquals(before, viewModel.uiState.value.draft?.imageAttachment)
    }

    @Test
    fun `given missing draft image path when preview rendered then succeeds without crashing`() = runTest {
        val repo = FakeAppSettingsRepository(AppSettings(advancedMode = true))
        val viewModel = createViewModel(repo)
        advanceUntilIdle()

        viewModel.startNewDraft(LabelSpec.RECT_50X30.id)
        viewModel.onAction(EditorAction.UpdateText("Bez zdjęcia"))
        viewModel.onAction(EditorAction.ImageImported(File(tempFolder.root, "missing.png").absolutePath))
        advanceTimeBy(200L)
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.preview)
    }

    private fun createViewModel(
        repo: FakeAppSettingsRepository,
        draftImageStorage: DraftImageStorage? = null
    ): LabelSessionViewModel = LabelSessionViewModel(
        settingsRepository = repo,
        connectionState = MutableStateFlow(PrinterConnectionState.Disconnected),
        renderer = LabelBitmapRenderer(),
        draftImageStorage = draftImageStorage,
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
