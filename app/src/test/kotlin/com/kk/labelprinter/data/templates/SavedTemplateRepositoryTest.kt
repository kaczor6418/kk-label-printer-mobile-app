package com.kk.labelprinter.data.templates

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kk.labelprinter.data.settings.DataStoreAppSettingsRepository
import com.kk.labelprinter.engine.model.AppLanguage
import com.kk.labelprinter.engine.model.DateOrder
import com.kk.labelprinter.engine.model.DateSeparator
import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.engine.model.ImageAttachment
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.engine.model.OffsetPx
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SavedTemplateRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var database: LabelPrinterDatabase
    private lateinit var filesRootDir: File
    private var currentTimeMs: Long = 1_700_000_000_000L
    private var idCounter: Int = 0
    private lateinit var repository: RoomSavedTemplateRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, LabelPrinterDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        filesRootDir = tempFolder.newFolder("app_files")
        repository = RoomSavedTemplateRepository(
            dao = database.savedTemplateDao(),
            filesRootDir = filesRootDir,
            ioDispatcher = Dispatchers.Unconfined,
            computeDispatcher = Dispatchers.Unconfined,
            clockMs = { currentTimeMs },
            idGenerator = { "id-${++idCounter}" }
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `given draft when saved then freezes all scalar and style fields`() = runTest {
        val draft = createFullDraft(imagePath = null)

        val saved = repository.saveFromDraft(draft)
        val loaded = repository.getById(saved.id)

        assertNotNull(loaded)
        assertEquals("50x30", loaded?.labelSpecId)
        assertEquals("Bigos domowy", loaded?.text)
        assertEquals(FontFamilyId.MERRIWEATHER, loaded?.fontFamily)
        assertEquals(26, loaded?.fontSizePt)
        assertTrue(loaded?.isBold == true)
        assertTrue(loaded?.isItalic == true)
        assertTrue(loaded?.isUnderline == true)
        assertEquals(OffsetPx(12.5f, -8.0f), loaded?.textOffsetPx)
        assertTrue(loaded?.isTextManuallyMoved == true)
        assertEquals("food_soup", loaded?.iconId)
        assertEquals("25-12-2026", loaded?.formattedDate)
        assertTrue(loaded?.isNegative == true)
        assertEquals(currentTimeMs, loaded?.createdAt)
    }

    @Test
    fun `given draft with image when saved then copies isolated image to templates dir`() = runTest {
        val draftImageDir = File(filesRootDir, "images").apply { mkdirs() }
        val draftImageFile = File(draftImageDir, "draft_photo.png").apply {
            writeBytes(byteArrayOf(1, 2, 3, 4, 5))
        }
        val draft = createFullDraft(imagePath = draftImageFile.absolutePath)

        val saved = repository.saveFromDraft(draft)
        val frozenAttachment = repository.getById(saved.id)?.imageAttachment

        assertNotNull(frozenAttachment)
        val frozenImagePath = frozenAttachment?.localImagePath.orEmpty()
        assertNotEquals(draftImageFile.absolutePath, frozenImagePath)
        assertTrue(frozenImagePath.contains("${File.separator}templates${File.separator}"))
        assertTrue(File(frozenImagePath).exists())
        assertEquals(1.75f, frozenAttachment?.scale ?: 0f, 0.001f)
        assertEquals(14f, frozenAttachment?.offsetX ?: 0f, 0.001f)
        assertEquals(-6f, frozenAttachment?.offsetY ?: 0f, 0.001f)

        // Deleting original draft image must NOT affect the frozen template copy
        assertTrue(draftImageFile.delete())
        assertTrue(File(frozenImagePath).exists())
    }

    private fun createFullDraft(imagePath: String?): LabelDraft = LabelDraft(
        labelSpecId = "50x30",
        text = "Bigos domowy",
        fontFamily = FontFamilyId.MERRIWEATHER,
        fontSizePt = 26,
        isBold = true,
        isItalic = true,
        isUnderline = true,
        textOffsetPx = OffsetPx(12.5f, -8.0f),
        isTextManuallyMoved = true,
        iconId = "food_soup",
        formattedDate = "25-12-2026",
        imageAttachment = imagePath?.let { path ->
            ImageAttachment(
                localImagePath = path,
                scale = 1.75f,
                offsetX = 14f,
                offsetY = -6f
            )
        },
        isNegative = true
    )

    @Test
    fun `given saved template when global settings change then template remains frozen and unchanged`() = runTest {
        val scope = CoroutineScope(UnconfinedTestDispatcher() + Job())
        val settingsStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(tempFolder.root, "settings_freeze.preferences_pb") }
        )
        val settingsRepo = DataStoreAppSettingsRepository(settingsStore)
        try {
            val initialSettings = settingsRepo.settings.first()
            val draft = LabelDraft.fromSettings(labelSpecId = "40x30", settings = initialSettings).copy(
                text = "Pierogi",
                formattedDate = "25-12-2026",
                isNegative = false
            )
            val saved = repository.saveFromDraft(draft)

            // Mutate every global setting afterwards
            settingsRepo.setLanguage(AppLanguage.ENGLISH)
            settingsRepo.setDefaultFontFamily(FontFamilyId.PATRICK_HAND)
            settingsRepo.setDefaultFontSizePt(44)
            settingsRepo.setDateOrder(DateOrder.YYYY_MM_DD)
            settingsRepo.setDateSeparator(DateSeparator.SLASH)
            settingsRepo.setAdvancedMode(true)
            settingsRepo.setImageNudgeStepPx(50)
            settingsRepo.setPrintDensity(5)

            val afterSettingsChange = repository.getById(saved.id)
            assertNotNull(afterSettingsChange)
            assertEquals(FontFamilyId.ATKINSON_HYPERLEGIBLE, afterSettingsChange?.fontFamily)
            assertEquals(20, afterSettingsChange?.fontSizePt)
            assertEquals("25-12-2026", afterSettingsChange?.formattedDate)

            val restoredDraft = repository.createEditableDraft(saved.id)
            assertNotNull(restoredDraft)
            assertEquals(FontFamilyId.ATKINSON_HYPERLEGIBLE, restoredDraft?.fontFamily)
            assertEquals(20, restoredDraft?.fontSizePt)
            assertEquals("25-12-2026", restoredDraft?.formattedDate)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `given saved template with image when deleted then removes room record and template file`() = runTest {
        val draftImageDir = File(filesRootDir, "images").apply { mkdirs() }
        val draftImageFile = File(draftImageDir, "img.png").apply { writeBytes(byteArrayOf(7, 8, 9)) }
        val saved = repository.saveFromDraft(
            LabelDraft(
                labelSpecId = "50x30",
                fontFamily = FontFamilyId.ROBOTO,
                fontSizePt = 20,
                imageAttachment = ImageAttachment(localImagePath = draftImageFile.absolutePath)
            )
        )
        val templateFile = File(saved.imageAttachment?.localImagePath.orEmpty())
        assertTrue(templateFile.exists())

        // Also create editable draft copy before deleting template to verify draft isolation
        val copiedDraft = repository.createEditableDraft(saved.id)
        val copiedDraftFile = File(copiedDraft?.imageAttachment?.localImagePath.orEmpty())
        assertTrue(copiedDraftFile.exists())
        assertNotEquals(templateFile.absolutePath, copiedDraftFile.absolutePath)

        repository.deleteTemplate(saved.id)

        assertNull(repository.getById(saved.id))
        assertFalse(templateFile.exists())
        assertTrue(copiedDraftFile.exists())
    }

    @Test
    fun `given mixed templates when observing gallery then matching come first newest to oldest and mismatched last`() =
        runTest {
            currentTimeMs = 100L
            val mismatchOld = repository.saveFromDraft(
                LabelDraft("30x20", text = "Mismatch Old", fontFamily = FontFamilyId.ROBOTO, fontSizePt = 20)
            )
            currentTimeMs = 200L
            val matchOld = repository.saveFromDraft(
                LabelDraft("50x30", text = "Match Old", fontFamily = FontFamilyId.ROBOTO, fontSizePt = 20)
            )
            currentTimeMs = 300L
            val mismatchNew = repository.saveFromDraft(
                LabelDraft("40x40_round", text = "Mismatch New", fontFamily = FontFamilyId.ROBOTO, fontSizePt = 20)
            )
            currentTimeMs = 400L
            val matchNew = repository.saveFromDraft(
                LabelDraft("50x30", text = "Match New", fontFamily = FontFamilyId.ROBOTO, fontSizePt = 20)
            )

            val galleryItems = repository.observeForGallery(activeLabelSpecId = "50x30").first()

            assertEquals(
                listOf(matchNew.id, matchOld.id, mismatchNew.id, mismatchOld.id),
                galleryItems.map { it.template.id }
            )
            assertEquals(
                listOf(true, true, false, false),
                galleryItems.map { it.isMatching }
            )
        }

    @Test
    fun `given null active label or missing template id when queried or deleted then handles safely`() = runTest {
        val saved = repository.saveFromDraft(
            LabelDraft(labelSpecId = "50x30", fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE, fontSizePt = 20)
        )

        val noActiveSpecGallery = repository.observeForGallery(activeLabelSpecId = null).first()
        assertEquals(1, noActiveSpecGallery.size)
        assertFalse(noActiveSpecGallery.first().isMatching)
        assertNull(saved.imageAttachment)

        assertNull(repository.createEditableDraft("missing-id"))
        repository.deleteTemplate("missing-id")
        assertNotNull(repository.getById(saved.id))
    }
}
