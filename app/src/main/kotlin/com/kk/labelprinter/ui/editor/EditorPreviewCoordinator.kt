package com.kk.labelprinter.ui.editor

import android.graphics.Bitmap
import android.util.Log
import androidx.compose.ui.graphics.asImageBitmap
import com.kk.labelprinter.engine.layout.LabelLayoutEngine
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.protocol.PrinterModel
import com.kk.labelprinter.render.DownsampledImageDecoder
import com.kk.labelprinter.render.LabelBitmapRenderer
import com.kk.labelprinter.render.PrintBitmapConverter
import com.kk.labelprinter.render.RenderedLabelResult
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Immutable parameters identifying a single debounced 1-bit label preview render. */
data class PreviewRequest(
    val draft: LabelDraft,
    val printerModel: PrinterModel,
    val advancedMode: Boolean,
    val includeText: Boolean,
    val clipToPrinthead: Boolean = false,
    val generation: Long = 0L
)

/** Combines the Compose [RenderedLabelPreview] with the raw [RenderedLabelResult] for printing. */
data class RenderedLabelWithPreview(
    val preview: RenderedLabelPreview,
    val renderedResult: RenderedLabelResult
)

/**
 * Coordinates downsampled source-image caching on [ioDispatcher], serialized obsolete-file
 * deletion, and 1-bit preview rendering on [computeDispatcher] so bitmap decoding never
 * races against file deletion or recycling.
 */
class EditorPreviewCoordinator(
    private val renderer: LabelBitmapRenderer,
    private val ioDispatcher: CoroutineDispatcher,
    private val computeDispatcher: CoroutineDispatcher
) {
    private val cacheMutex = Mutex()
    private val released = AtomicBoolean(false)
    private var cachedImagePath: String? = null
    private var cachedImageBitmap: Bitmap? = null

    suspend fun renderPreview(request: PreviewRequest): RenderedLabelPreview? =
        renderPreviewWithResult(request)?.preview

    suspend fun renderPreviewWithResult(request: PreviewRequest): RenderedLabelWithPreview? = if (released.get()) {
        null
    } else {
        cacheMutex.withLock {
            if (released.get()) {
                null
            } else {
                val sourceImage = loadOrReuseSourceImageLocked(request.draft.imageAttachment?.localImagePath)
                renderBitmapOnCompute(request, sourceImage)
            }
        }
    }

    /** Deletes an obsolete draft file under [cacheMutex] so it never races with an active decode pass. */
    suspend fun deleteDraftImage(path: String, storage: DraftImageStorage) {
        cacheMutex.withLock {
            if (cachedImagePath == path) {
                releaseCachedImageLocked()
            }
            storage.deleteIfOwned(path)
        }
    }

    /** Releases the cached source bitmap safely after all active [renderJobs] finish. */
    fun releaseAfter(vararg renderJobs: Job?) {
        released.set(true)
        val pending = renderJobs.filterNotNull().filter { !it.isCompleted }
        if (pending.isEmpty()) {
            recycleIfUnlocked()
        } else {
            val remaining = AtomicInteger(pending.size)
            for (job in pending) {
                job.invokeOnCompletion {
                    if (remaining.decrementAndGet() == 0) {
                        recycleIfUnlocked()
                    }
                }
            }
        }
    }

    private suspend fun renderBitmapOnCompute(request: PreviewRequest, sourceImage: Bitmap?): RenderedLabelWithPreview =
        withContext(computeDispatcher) {
            val rendered = renderer.render(
                draft = request.draft,
                printerModel = request.printerModel,
                advancedMode = request.advancedMode,
                preloadedImage = sourceImage,
                includeText = request.includeText
            )
            val argbBitmap = if (
                request.clipToPrinthead &&
                rendered.labelBitmap.widthPx > request.printerModel.printheadPixels
            ) {
                val placement = LabelLayoutEngine.computePrintheadPlacement(
                    labelSpec = rendered.layout.metrics.labelSpec,
                    printerModel = request.printerModel
                )
                val printheadBitmap = rendered.toPrintheadBitmap(request.printerModel)
                PrintBitmapConverter.toPrintheadSheetArgbBitmap(printheadBitmap, placement)
            } else {
                PrintBitmapConverter.toArgbBitmap(rendered.labelBitmap)
            }
            RenderedLabelWithPreview(
                preview = RenderedLabelPreview(
                    bitmap = argbBitmap.asImageBitmap(),
                    widthPx = rendered.labelBitmap.widthPx,
                    heightPx = rendered.labelBitmap.heightPx,
                    layout = rendered.layout
                ),
                renderedResult = rendered
            )
        }

    private suspend fun loadOrReuseSourceImageLocked(localPath: String?): Bitmap? {
        if (localPath == null) {
            releaseCachedImageLocked()
            return null
        }
        val existing = cachedImageBitmap
        val result = if (cachedImagePath == localPath && existing != null && !existing.isRecycled) {
            existing
        } else {
            releaseCachedImageLocked()
            val maxHeadPx = PrinterModel.NIIMBOT_B1_PRO.printheadPixels
            val decoded = decodeSourceImageSafely(localPath, maxHeadPx)
            cachedImagePath = if (decoded != null) localPath else null
            cachedImageBitmap = decoded
            decoded
        }
        return result
    }

    private suspend fun decodeSourceImageSafely(localPath: String, maxHeadPx: Int): Bitmap? =
        withContext(ioDispatcher) {
            try {
                DownsampledImageDecoder.decodeFile(localPath, maxHeadPx, maxHeadPx)
            } catch (error: IOException) {
                Log.w(TAG, "Failed to decode draft image at $localPath", error)
                null
            }
        }

    private fun recycleIfUnlocked() {
        if (cacheMutex.tryLock()) {
            try {
                releaseCachedImageLocked()
            } finally {
                cacheMutex.unlock()
            }
        }
    }

    private fun releaseCachedImageLocked() {
        cachedImageBitmap?.takeUnless(Bitmap::isRecycled)?.recycle()
        cachedImageBitmap = null
        cachedImagePath = null
    }

    private companion object {
        const val TAG: String = "EditorPreviewCoord"
    }
}
