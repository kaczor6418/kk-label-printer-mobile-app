package com.kk.labelprinter.render

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.io.FileInputStream
import java.io.InputStream

/**
 * Two-stage downsampling image decoder (`inJustDecodeBounds = true` -> power-of-two `inSampleSize`).
 *
 * Prevents `OutOfMemoryError` on older Android devices when users pick 12-50 MP gallery photos
 * for small thermal labels (max `567 px` printhead width). Call from `Dispatchers.IO`.
 */
object DownsampledImageDecoder {
    private const val MAX_OVERSAMPLE_FACTOR: Int = 2

    /**
     * Computes a power-of-two `inSampleSize` so the decoded bitmap stays at most roughly
     * `2x` the requested target dimensions without needlessly under-sampling small images.
     */
    fun calculateInSampleSize(
        sourceWidthPx: Int,
        sourceHeightPx: Int,
        maxTargetWidthPx: Int,
        maxTargetHeightPx: Int
    ): Int {
        require(sourceWidthPx > 0) { "sourceWidthPx must be positive, got $sourceWidthPx." }
        require(sourceHeightPx > 0) { "sourceHeightPx must be positive, got $sourceHeightPx." }
        require(maxTargetWidthPx > 0) { "maxTargetWidthPx must be positive, got $maxTargetWidthPx." }
        require(maxTargetHeightPx > 0) { "maxTargetHeightPx must be positive, got $maxTargetHeightPx." }

        val maxDecodedWidthPx = maxTargetWidthPx * MAX_OVERSAMPLE_FACTOR
        val maxDecodedHeightPx = maxTargetHeightPx * MAX_OVERSAMPLE_FACTOR
        var sampleSize = 1
        while (
            sourceWidthPx / sampleSize > maxDecodedWidthPx ||
            sourceHeightPx / sampleSize > maxDecodedHeightPx
        ) {
            sampleSize *= 2
        }
        return sampleSize
    }

    /** Decodes a local image file downsampled for the target label dimensions, or `null` if unreadable. */
    fun decodeFile(filePath: String, maxTargetWidthPx: Int, maxTargetHeightPx: Int): Bitmap? {
        val file = File(filePath)
        if (!file.isFile || !file.canRead()) {
            return null
        }
        return decodeStream(
            openStream = { FileInputStream(file) },
            maxTargetWidthPx = maxTargetWidthPx,
            maxTargetHeightPx = maxTargetHeightPx
        )
    }

    /** Decodes an image from two freshly opened streams, closing each deterministically with `.use`. */
    fun decodeStream(openStream: () -> InputStream?, maxTargetWidthPx: Int, maxTargetHeightPx: Int): Bitmap? {
        val bounds = readImageBounds(openStream)
        return if (bounds == null) {
            null
        } else {
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(
                    sourceWidthPx = bounds.outWidth,
                    sourceHeightPx = bounds.outHeight,
                    maxTargetWidthPx = maxTargetWidthPx,
                    maxTargetHeightPx = maxTargetHeightPx
                )
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            openStream()?.use { stream -> BitmapFactory.decodeStream(stream, null, decodeOptions) }
        }
    }

    private fun readImageBounds(openStream: () -> InputStream?): BitmapFactory.Options? {
        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        val stream = openStream() ?: return null
        stream.use { input -> BitmapFactory.decodeStream(input, null, boundsOptions) }
        return boundsOptions.takeIf { it.outWidth > 0 && it.outHeight > 0 }
    }
}
