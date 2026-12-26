package com.kk.labelprinter.ui.gallery

import android.database.sqlite.SQLiteException
import android.graphics.Bitmap
import android.util.Log
import android.util.LruCache
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kk.labelprinter.data.settings.AppSettingsRepository
import com.kk.labelprinter.data.templates.GalleryTemplateItem
import com.kk.labelprinter.data.templates.SavedTemplate
import com.kk.labelprinter.data.templates.SavedTemplateRepository
import com.kk.labelprinter.engine.date.DateFormatter
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.protocol.PrinterModel
import com.kk.labelprinter.render.DownsampledImageDecoder
import com.kk.labelprinter.render.LabelBitmapRenderer
import com.kk.labelprinter.render.PrintBitmapConverter
import com.kk.labelprinter.transport.PrinterConnectionState
import com.kk.labelprinter.ui.editor.RenderedLabelPreview
import java.io.IOException
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Execution configuration for [GalleryViewModel], injectable for deterministic unit tests. */
data class GalleryViewModelConfig(
    val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    val settingsRepository: AppSettingsRepository? = null,
    val currentDateProvider: () -> LocalDate = LocalDate::now
)

/** Manages saved template list ordering (matching first, mismatched greyed last), previews, and delete/edit/print. */
class GalleryViewModel(
    private val activeLabelSpecId: String?,
    private val templateRepository: SavedTemplateRepository,
    private val renderer: LabelBitmapRenderer,
    connectionState: StateFlow<PrinterConnectionState>,
    private val onLoadDraft: (LabelDraft) -> Unit,
    private val config: GalleryViewModelConfig = GalleryViewModelConfig()
) : ViewModel() {

    private val _uiState = MutableStateFlow(GalleryUiState(activeLabelSpecId = activeLabelSpecId))
    val uiState: StateFlow<GalleryUiState> = _uiState.asStateFlow()

    private val previewCache = object : LruCache<String, CachedTemplatePreview>(MAX_PREVIEW_CACHE_BYTES) {
        override fun sizeOf(key: String, value: CachedTemplatePreview): Int = value.byteSize
    }
    private var navigationJob: Job? = null

    init {
        observeGalleryItems(connectionState)
    }

    fun onAction(action: GalleryAction) {
        when (action) {
            is GalleryAction.RequestDelete -> _uiState.update { it.copy(pendingDeleteTemplateId = action.templateId) }
            GalleryAction.DismissDelete -> _uiState.update { it.copy(pendingDeleteTemplateId = null) }
            GalleryAction.ConfirmDelete -> confirmDelete()
            is GalleryAction.EditTemplate -> loadEditableTemplate(action.templateId, action.onReady)
            is GalleryAction.PrintTemplate -> loadTemplateForPrint(action.templateId, action.onReady)
        }
    }

    private fun observeGalleryItems(connectionState: StateFlow<PrinterConnectionState>) {
        viewModelScope.launch {
            combine(
                templateRepository.observeForGallery(activeLabelSpecId),
                connectionState
            ) { orderedItems, connection ->
                val model = (connection as? PrinterConnectionState.Connected)?.info?.model ?: PrinterModel.NIIMBOT_B1
                orderedItems to model
            }.collectLatest { (orderedItems, model) ->
                pruneDeletedCacheEntries(orderedItems)
                publishItems(orderedItems, model)
                renderMissingThumbnails(orderedItems, model)
            }
        }
    }

    private fun pruneDeletedCacheEntries(orderedItems: List<GalleryTemplateItem>) {
        val liveIds = orderedItems.mapTo(HashSet(orderedItems.size)) { it.template.id }
        for (cachedKey in previewCache.snapshot().keys) {
            if (cachedKey !in liveIds) {
                previewCache.remove(cachedKey)
            }
        }
    }

    private fun publishItems(orderedItems: List<GalleryTemplateItem>, model: PrinterModel) {
        val uiItems = orderedItems.map { item ->
            val cached = previewCache.get(item.template.id)?.takeIf { it.matches(item.template, model) }
            GalleryItemUi(
                template = item.template,
                isMatching = item.isMatching,
                preview = cached?.preview
            )
        }
        _uiState.update { it.copy(items = uiItems, isLoading = false) }
    }

    private suspend fun renderMissingThumbnails(orderedItems: List<GalleryTemplateItem>, model: PrinterModel) {
        for (item in orderedItems) {
            val existing = previewCache.get(item.template.id)
            if (existing != null && existing.matches(item.template, model)) {
                continue
            }
            val rendered = renderThumbnail(item.template, model)
            if (rendered != null) {
                previewCache.put(
                    item.template.id,
                    CachedTemplatePreview(
                        model = model,
                        createdAt = item.template.createdAt,
                        preview = rendered.preview,
                        byteSize = rendered.byteSize
                    )
                )
                publishItems(orderedItems, model)
            }
        }
    }

    private suspend fun renderThumbnail(template: SavedTemplate, model: PrinterModel): RenderedThumbnail? {
        val sourceBitmap = template.imageAttachment?.localImagePath?.let { path ->
            decodeSourceBitmapSafely(path, model.printheadPixels)
        }
        return try {
            withContext(config.computeDispatcher) {
                val rendered = renderer.render(
                    draft = template.toLabelDraft(),
                    printerModel = model,
                    advancedMode = true,
                    preloadedImage = sourceBitmap,
                    includeText = true
                )
                val fullArgb = PrintBitmapConverter.toArgbBitmap(rendered.labelBitmap)
                val thumbnailBitmap = downscaleThumbnailIfNeeded(fullArgb)
                val preview = RenderedLabelPreview(
                    bitmap = thumbnailBitmap.asImageBitmap(),
                    widthPx = rendered.labelBitmap.widthPx,
                    heightPx = rendered.labelBitmap.heightPx,
                    layout = rendered.layout
                )
                val bytes = max(1, thumbnailBitmap.width * thumbnailBitmap.height * ARGB_BYTES_PER_PIXEL)
                RenderedThumbnail(preview = preview, byteSize = bytes)
            }
        } finally {
            sourceBitmap?.takeUnless(Bitmap::isRecycled)?.recycle()
        }
    }

    private suspend fun decodeSourceBitmapSafely(path: String, maxHeadPx: Int): Bitmap? =
        withContext(config.ioDispatcher) {
            try {
                DownsampledImageDecoder.decodeFile(path, maxHeadPx, maxHeadPx)
            } catch (error: IOException) {
                Log.w(TAG, "Failed to decode template image at $path", error)
                null
            }
        }

    private fun confirmDelete() {
        val targetId = _uiState.value.pendingDeleteTemplateId ?: return
        _uiState.update { it.copy(pendingDeleteTemplateId = null) }
        viewModelScope.launch {
            try {
                templateRepository.deleteTemplate(targetId)
                previewCache.remove(targetId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: IOException) {
                Log.w(TAG, "Failed to delete template files for $targetId", error)
            } catch (error: SQLiteException) {
                Log.w(TAG, "Failed to delete template DB row for $targetId", error)
            }
        }
    }

    private fun loadEditableTemplate(templateId: String, onReady: (String) -> Unit) {
        if (navigationJob?.isActive == true) return
        navigationJob = viewModelScope.launch {
            val draft = templateRepository.createEditableDraft(templateId) ?: return@launch
            onLoadDraft(refreshDraftDateIfEnabled(draft, config))
            onReady(draft.labelSpecId)
        }
    }

    private fun loadTemplateForPrint(templateId: String, onReady: () -> Unit) {
        if (navigationJob?.isActive == true) return
        navigationJob = viewModelScope.launch {
            val template = templateRepository.getById(templateId) ?: return@launch
            onLoadDraft(refreshDraftDateIfEnabled(template.toLabelDraft(), config))
            onReady()
        }
    }

    private data class RenderedThumbnail(
        val preview: RenderedLabelPreview,
        val byteSize: Int
    )

    private data class CachedTemplatePreview(
        val model: PrinterModel,
        val createdAt: Long,
        val preview: RenderedLabelPreview,
        val byteSize: Int
    ) {
        fun matches(template: SavedTemplate, targetModel: PrinterModel): Boolean =
            model == targetModel && createdAt == template.createdAt
    }

    /** Factory creating [GalleryViewModel] with explicit dependencies. */
    class Factory(
        private val activeLabelSpecId: String?,
        private val templateRepository: SavedTemplateRepository,
        private val renderer: LabelBitmapRenderer,
        private val connectionState: StateFlow<PrinterConnectionState>,
        private val onLoadDraft: (LabelDraft) -> Unit,
        private val settingsRepository: AppSettingsRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = GalleryViewModel(
            activeLabelSpecId = activeLabelSpecId,
            templateRepository = templateRepository,
            renderer = renderer,
            connectionState = connectionState,
            onLoadDraft = onLoadDraft,
            config = GalleryViewModelConfig(settingsRepository = settingsRepository)
        ) as T
    }

    private companion object {
        const val TAG: String = "GalleryViewModel"
        const val MAX_PREVIEW_CACHE_BYTES: Int = 8 * 1024 * 1024
        const val ARGB_BYTES_PER_PIXEL: Int = 4
    }
}

private const val MAX_GALLERY_THUMBNAIL_EDGE_PX: Int = 320

private suspend fun refreshDraftDateIfEnabled(draft: LabelDraft, config: GalleryViewModelConfig): LabelDraft {
    if (draft.formattedDate == null) return draft
    val settings = config.settingsRepository?.settings?.first() ?: AppSettings()
    val today = DateFormatter.format(
        date = config.currentDateProvider(),
        order = settings.dateOrder,
        separator = settings.dateSeparator
    )
    return draft.copy(formattedDate = today)
}

private fun downscaleThumbnailIfNeeded(fullBitmap: Bitmap): Bitmap {
    val maxEdge = max(fullBitmap.width, fullBitmap.height)
    if (maxEdge <= MAX_GALLERY_THUMBNAIL_EDGE_PX) {
        return fullBitmap
    }
    val scale = MAX_GALLERY_THUMBNAIL_EDGE_PX.toFloat() / maxEdge.toFloat()
    val targetWidth = max(1, (fullBitmap.width * scale).roundToInt())
    val targetHeight = max(1, (fullBitmap.height * scale).roundToInt())
    val scaled = Bitmap.createScaledBitmap(fullBitmap, targetWidth, targetHeight, true)
    if (scaled !== fullBitmap && !fullBitmap.isRecycled) {
        fullBitmap.recycle()
    }
    return scaled
}
