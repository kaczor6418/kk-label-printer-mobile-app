package com.kk.labelprinter.ui.gallery

import android.graphics.Bitmap
import android.graphics.Color
import com.kk.labelprinter.data.templates.GalleryTemplateItem
import com.kk.labelprinter.data.templates.SavedTemplate
import com.kk.labelprinter.data.templates.SavedTemplateRepository
import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.engine.model.ImageAttachment
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.engine.model.OffsetPx
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.render.LabelBitmapRenderer
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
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
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GalleryViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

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
    fun `given matching and mismatched templates when observed then matching appear first and thumbnails render`() =
        runTest(testDispatcher) {
            val repo = FakeGalleryTemplateRepository(
                initial = listOf(
                    sampleTemplate("old_match", LabelSpec.RECT_50X30.id, "Dżem", createdAt = 100L),
                    sampleTemplate("mismatch", LabelSpec.ROUND_50.id, "Miód", createdAt = 500L),
                    sampleTemplate("new_match", LabelSpec.RECT_50X30.id, "Kompot", createdAt = 300L)
                )
            )
            val viewModel = createViewModel(activeLabelSpecId = LabelSpec.RECT_50X30.id, repository = repo)

            advanceUntilIdle()

            val items = viewModel.uiState.value.items
            assertEquals(listOf("new_match", "old_match", "mismatch"), items.map { it.template.id })
            assertTrue(items[0].isMatching)
            assertTrue(items[1].isMatching)
            assertFalse(items[2].isMatching)
            assertNotNull(items[0].preview)
            assertNotNull(items[2].preview)
        }

    @Test
    fun `given delete requested and confirmed when executed then removes template and closes dialog`() =
        runTest(testDispatcher) {
            val repo = FakeGalleryTemplateRepository(
                initial = listOf(sampleTemplate("tpl_1", LabelSpec.ROUND_50.id, "Grzyby", createdAt = 100L))
            )
            val viewModel = createViewModel(activeLabelSpecId = LabelSpec.RECT_50X30.id, repository = repo)
            advanceUntilIdle()

            viewModel.onAction(GalleryAction.RequestDelete("tpl_1"))
            assertEquals("tpl_1", viewModel.uiState.value.pendingDeleteTemplateId)

            viewModel.onAction(GalleryAction.ConfirmDelete)
            advanceUntilIdle()

            assertNull(viewModel.uiState.value.pendingDeleteTemplateId)
            assertTrue(viewModel.uiState.value.items.isEmpty())
            assertEquals(listOf("tpl_1"), repo.deletedIds)
        }

    @Test
    fun `given matching template when edit or print clicked then emits editable draft or print draft`() =
        runTest(testDispatcher) {
            val repo = FakeGalleryTemplateRepository(
                initial = listOf(sampleTemplate("tpl_edit", LabelSpec.RECT_50X30.id, "Kapusta", createdAt = 200L))
            )
            val loadedDrafts = mutableListOf<LabelDraft>()
            var navigatedToEditor: String? = null
            var navigatedToPrint = false
            val viewModel = createViewModel(
                activeLabelSpecId = LabelSpec.RECT_50X30.id,
                repository = repo,
                onLoadDraft = { loadedDrafts += it }
            )
            advanceUntilIdle()

            viewModel.onAction(GalleryAction.EditTemplate("tpl_edit") { specId -> navigatedToEditor = specId })
            advanceUntilIdle()

            assertEquals(LabelSpec.RECT_50X30.id, navigatedToEditor)
            assertEquals("Kapusta", loadedDrafts.last().text)
            assertEquals(listOf("tpl_edit"), repo.editableCopyCalls)

            viewModel.onAction(GalleryAction.PrintTemplate("tpl_edit") { navigatedToPrint = true })
            advanceUntilIdle()

            assertTrue(navigatedToPrint)
            assertEquals(2, loadedDrafts.size)
        }

    @Test
    fun `given template with image file when observed then renders thumbnail preview`() = runTest(testDispatcher) {
        val imageFile = File(tempFolder.root, "sample.png")
        val bmp = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLACK) }
        imageFile.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()

        val withImage = sampleTemplate("tpl_img", LabelSpec.RECT_50X30.id, "Foto", createdAt = 300L)
            .copy(imageAttachment = ImageAttachment(localImagePath = imageFile.absolutePath))
        val repo = FakeGalleryTemplateRepository(initial = listOf(withImage))
        val viewModel = createViewModel(activeLabelSpecId = LabelSpec.RECT_50X30.id, repository = repo)

        advanceUntilIdle()

        val preview = viewModel.uiState.value.items.single().preview
        assertNotNull(preview)
        assertTrue(preview!!.widthPx > 0)
    }

    @Test
    fun `given double click on edit template while loading then navigates only once`() = runTest(testDispatcher) {
        val gate = CompletableDeferred<Unit>()
        val repo = FakeGalleryTemplateRepository(
            initial = listOf(sampleTemplate("tpl_1", LabelSpec.RECT_50X30.id, "Test", createdAt = 100L)),
            editGate = gate
        )
        var navigationCount = 0
        val viewModel = createViewModel(activeLabelSpecId = LabelSpec.RECT_50X30.id, repository = repo)
        advanceUntilIdle()

        viewModel.onAction(GalleryAction.EditTemplate("tpl_1") { navigationCount++ })
        runCurrent()
        viewModel.onAction(GalleryAction.EditTemplate("tpl_1") { navigationCount++ })
        runCurrent()
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, navigationCount)
    }

    private fun createViewModel(
        activeLabelSpecId: String,
        repository: SavedTemplateRepository,
        onLoadDraft: (LabelDraft) -> Unit = {}
    ): GalleryViewModel = GalleryViewModel(
        activeLabelSpecId = activeLabelSpecId,
        templateRepository = repository,
        renderer = LabelBitmapRenderer(),
        connectionState = MutableStateFlow(com.kk.labelprinter.transport.PrinterConnectionState.Disconnected),
        onLoadDraft = onLoadDraft,
        config = GalleryViewModelConfig(
            ioDispatcher = testDispatcher,
            computeDispatcher = testDispatcher
        )
    )
}

private fun sampleTemplate(id: String, specId: String, text: String, createdAt: Long): SavedTemplate = SavedTemplate(
    id = id,
    labelSpecId = specId,
    text = text,
    fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
    fontSizePt = 20,
    isBold = false,
    isItalic = false,
    isUnderline = false,
    textOffsetPx = OffsetPx(),
    isTextManuallyMoved = false,
    iconId = null,
    formattedDate = null,
    imageAttachment = null,
    isNegative = false,
    createdAt = createdAt
)

private class FakeGalleryTemplateRepository(
    initial: List<SavedTemplate>,
    private val editGate: CompletableDeferred<Unit>? = null
) : SavedTemplateRepository {
    private val templates = MutableStateFlow(initial)
    val deletedIds = mutableListOf<String>()
    val editableCopyCalls = mutableListOf<String>()

    override fun observeAll(): Flow<List<SavedTemplate>> = templates

    override fun observeForGallery(activeLabelSpecId: String?): Flow<List<GalleryTemplateItem>> =
        templates.map { list ->
            val (matching, mismatched) = list.partition { it.labelSpecId == activeLabelSpecId }
            matching.sortedByDescending { it.createdAt }.map { GalleryTemplateItem(it, isMatching = true) } +
                mismatched.sortedByDescending { it.createdAt }.map { GalleryTemplateItem(it, isMatching = false) }
        }

    override suspend fun getById(id: String): SavedTemplate? = templates.value.firstOrNull { it.id == id }

    override suspend fun saveFromDraft(draft: LabelDraft): SavedTemplate {
        val created = sampleTemplate("new", draft.labelSpecId, draft.text, 999L)
        templates.update { it + created }
        return created
    }

    override suspend fun createEditableDraft(templateId: String): LabelDraft? {
        editGate?.await()
        editableCopyCalls += templateId
        return getById(templateId)?.toLabelDraft()
    }

    override suspend fun deleteTemplate(templateId: String) {
        deletedIds += templateId
        templates.update { list -> list.filterNot { it.id == templateId } }
    }
}
