package com.kk.labelprinter.data.templates

import com.kk.labelprinter.engine.model.LabelDraft
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Repository managing frozen label templates and their isolated image files. */
interface SavedTemplateRepository {
    /** Observes all saved templates ordered newest to oldest. */
    fun observeAll(): Flow<List<SavedTemplate>>

    /** Observes templates ordered for Gallery: matching [activeLabelSpecId] first, mismatched last. */
    fun observeForGallery(activeLabelSpecId: String?): Flow<List<GalleryTemplateItem>>

    /** Returns the template with [id], or `null` if not found. */
    suspend fun getById(id: String): SavedTemplate?

    /** Freezes [draft] into a new [SavedTemplate] with its own isolated image file copy. */
    suspend fun saveFromDraft(draft: LabelDraft): SavedTemplate

    /** Loads a deep editable copy of template [templateId] with an isolated draft image copy. */
    suspend fun createEditableDraft(templateId: String): LabelDraft?

    /** Permanently deletes template [templateId] from Room and removes its frozen image file. */
    suspend fun deleteTemplate(templateId: String)
}

/** Room + internal-storage implementation of [SavedTemplateRepository]. */
class RoomSavedTemplateRepository(
    private val dao: SavedTemplateDao,
    private val filesRootDir: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val clockMs: () -> Long = System::currentTimeMillis,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : SavedTemplateRepository {

    override fun observeAll(): Flow<List<SavedTemplate>> {
        return dao.observeAll()
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(computeDispatcher)
    }

    override fun observeForGallery(activeLabelSpecId: String?): Flow<List<GalleryTemplateItem>> {
        return observeAll()
            .map { templates ->
                val (matching, mismatched) = templates.partition { it.labelSpecId == activeLabelSpecId }
                matching.sortedByDescending { it.createdAt }.map { GalleryTemplateItem(it, isMatching = true) } +
                    mismatched.sortedByDescending { it.createdAt }.map { GalleryTemplateItem(it, isMatching = false) }
            }
            .flowOn(computeDispatcher)
    }

    override suspend fun getById(id: String): SavedTemplate? = withContext(ioDispatcher) {
        dao.getById(id)?.toDomain()
    }

    override suspend fun saveFromDraft(draft: LabelDraft): SavedTemplate = withContext(ioDispatcher) {
        val templateId = idGenerator()
        val copiedImagePath = draft.imageAttachment?.let { attachment ->
            copyImageFile(
                sourcePath = attachment.localImagePath,
                targetSubDir = TEMPLATES_IMAGE_DIR,
                fileName = "$templateId.png"
            )
        }
        val frozenTemplate = SavedTemplate(
            id = templateId,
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
            imageAttachment = draft.imageAttachment?.let { attachment ->
                copiedImagePath?.let { path -> attachment.copy(localImagePath = path) }
            },
            isNegative = draft.isNegative,
            createdAt = clockMs()
        )
        var inserted = false
        try {
            dao.insert(SavedTemplateEntity.fromDomain(frozenTemplate))
            inserted = true
        } finally {
            if (!inserted) {
                deleteFileIfExists(copiedImagePath)
            }
        }
        frozenTemplate
    }

    override suspend fun createEditableDraft(templateId: String): LabelDraft? = withContext(ioDispatcher) {
        val template = dao.getById(templateId)?.toDomain() ?: return@withContext null
        val copiedDraftImagePath = template.imageAttachment?.let { attachment ->
            copyImageFile(
                sourcePath = attachment.localImagePath,
                targetSubDir = DRAFT_IMAGE_DIR,
                fileName = "${idGenerator()}.png"
            )
        }
        template.toLabelDraft(copiedImagePath = copiedDraftImagePath)
    }

    override suspend fun deleteTemplate(templateId: String) {
        withContext(ioDispatcher) {
            val existing = dao.getById(templateId)
            dao.deleteById(templateId)
            deleteFileIfExists(existing?.imagePath)
        }
    }

    private fun copyImageFile(sourcePath: String, targetSubDir: String, fileName: String): String? {
        val sourceFile = File(sourcePath)
        if (!sourceFile.isFile) {
            return null
        }
        val targetDir = File(filesRootDir, targetSubDir).apply { mkdirs() }
        val targetFile = File(targetDir, fileName)
        sourceFile.inputStream().use { input ->
            targetFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        return targetFile.absolutePath
    }

    private fun deleteFileIfExists(path: String?) {
        if (path != null) {
            val file = File(path)
            if (file.exists()) {
                file.delete()
            }
        }
    }

    companion object {
        const val TEMPLATES_IMAGE_DIR = "templates"
        const val DRAFT_IMAGE_DIR = "images"
    }
}
