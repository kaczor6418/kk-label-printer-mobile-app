package com.kk.labelprinter.engine.raster

/**
 * Pure-Kotlin grayscale conversion and 1-bit Floyd-Steinberg error-diffusion dithering.
 *
 * Uses flat primitive arrays (`IntArray`, `FloatArray`, `ByteArray`) and a two-row rolling
 * error buffer (`O(width)`) to avoid GC pressure on older Android devices.
 * Bit convention matches `PrintBitmap1Bit`: `1` = black (heated dot), `0` = white.
 */
object FloydSteinbergDitherer {
    const val WHITE_BIT: Byte = 0
    const val BLACK_BIT: Byte = 1

    const val DITHER_THRESHOLD: Float = 128f
    const val DEFAULT_TEXT_LUMINANCE_THRESHOLD: Float = 160f

    private const val LUMA_RED_WEIGHT: Float = 0.299f
    private const val LUMA_GREEN_WEIGHT: Float = 0.587f
    private const val LUMA_BLUE_WEIGHT: Float = 0.114f

    private const val MAX_CHANNEL_VALUE: Float = 255f
    private const val MAX_CHANNEL_INT: Int = 255
    private const val CHANNEL_MASK: Int = 0xFF
    private const val ALPHA_SHIFT: Int = 24
    private const val RED_SHIFT: Int = 16
    private const val GREEN_SHIFT: Int = 8

    private const val DIFFUSE_RIGHT_WEIGHT: Float = 7f / 16f
    private const val DIFFUSE_BOTTOM_LEFT_WEIGHT: Float = 3f / 16f
    private const val DIFFUSE_BOTTOM_WEIGHT: Float = 5f / 16f
    private const val DIFFUSE_BOTTOM_RIGHT_WEIGHT: Float = 1f / 16f

    /** Converts ARGB pixels (composited over white) to 1-bit pixels using Floyd-Steinberg dithering. */
    fun ditherArgbTo1Bit(
        argbPixels: IntArray,
        widthPx: Int,
        heightPx: Int,
        threshold: Float = DITHER_THRESHOLD
    ): ByteArray {
        requireValidDimensions(argbPixels.size, widthPx, heightPx)
        val context = DitherContext(
            output = ByteArray(argbPixels.size),
            widthPx = widthPx,
            threshold = threshold
        )
        var currentRow = FloatArray(widthPx)
        var nextRow = FloatArray(widthPx)
        loadRowLuminance(argbPixels, rowOffset = 0, widthPx = widthPx, target = currentRow)

        for (y in 0 until heightPx) {
            val rowOffset = y * widthPx
            val hasNextRow = y + 1 < heightPx
            if (hasNextRow) {
                loadRowLuminance(argbPixels, rowOffset = rowOffset + widthPx, widthPx = widthPx, target = nextRow)
            }
            ditherRow(
                currentRow = currentRow,
                nextRow = if (hasNextRow) nextRow else null,
                rowOffset = rowOffset,
                context = context
            )
            val swap = currentRow
            currentRow = nextRow
            nextRow = swap
        }
        return context.output
    }

    /** Converts ARGB pixels (composited over white) to sharp 1-bit pixels via hard luminance thresholding. */
    fun thresholdArgbTo1Bit(
        argbPixels: IntArray,
        widthPx: Int,
        heightPx: Int,
        luminanceThreshold: Float = DEFAULT_TEXT_LUMINANCE_THRESHOLD
    ): ByteArray {
        requireValidDimensions(argbPixels.size, widthPx, heightPx)
        val output = ByteArray(argbPixels.size)
        for (i in argbPixels.indices) {
            output[i] = if (luminanceOfArgb(argbPixels[i]) < luminanceThreshold) BLACK_BIT else WHITE_BIT
        }
        return output
    }

    /** Computes BT.601 luminance (`0..255`) for an ARGB pixel composited over a white background. */
    fun luminanceOfArgb(argb: Int): Float {
        val alpha = (argb ushr ALPHA_SHIFT) and CHANNEL_MASK
        val rawRed = (argb ushr RED_SHIFT) and CHANNEL_MASK
        val rawGreen = (argb ushr GREEN_SHIFT) and CHANNEL_MASK
        val rawBlue = argb and CHANNEL_MASK
        val red: Float
        val green: Float
        val blue: Float
        if (alpha == MAX_CHANNEL_INT) {
            red = rawRed.toFloat()
            green = rawGreen.toFloat()
            blue = rawBlue.toFloat()
        } else {
            val invAlpha = MAX_CHANNEL_INT - alpha
            val whiteContribution = MAX_CHANNEL_INT * invAlpha
            red = (rawRed * alpha + whiteContribution) / MAX_CHANNEL_VALUE
            green = (rawGreen * alpha + whiteContribution) / MAX_CHANNEL_VALUE
            blue = (rawBlue * alpha + whiteContribution) / MAX_CHANNEL_VALUE
        }
        return LUMA_RED_WEIGHT * red + LUMA_GREEN_WEIGHT * green + LUMA_BLUE_WEIGHT * blue
    }

    private fun loadRowLuminance(argbPixels: IntArray, rowOffset: Int, widthPx: Int, target: FloatArray) {
        for (x in 0 until widthPx) {
            target[x] = luminanceOfArgb(argbPixels[rowOffset + x])
        }
    }

    private fun ditherRow(currentRow: FloatArray, nextRow: FloatArray?, rowOffset: Int, context: DitherContext) {
        val widthPx = context.widthPx
        val output = context.output
        for (x in 0 until widthPx) {
            val oldLuminance = currentRow[x].coerceIn(0f, MAX_CHANNEL_VALUE)
            val isBlack = oldLuminance < context.threshold
            output[rowOffset + x] = if (isBlack) BLACK_BIT else WHITE_BIT
            val quantized = if (isBlack) 0f else MAX_CHANNEL_VALUE
            val error = oldLuminance - quantized
            if (x + 1 < widthPx) {
                currentRow[x + 1] += error * DIFFUSE_RIGHT_WEIGHT
            }
            if (nextRow != null) {
                if (x > 0) {
                    nextRow[x - 1] += error * DIFFUSE_BOTTOM_LEFT_WEIGHT
                }
                nextRow[x] += error * DIFFUSE_BOTTOM_WEIGHT
                if (x + 1 < widthPx) {
                    nextRow[x + 1] += error * DIFFUSE_BOTTOM_RIGHT_WEIGHT
                }
            }
        }
    }

    private fun requireValidDimensions(pixelCount: Int, widthPx: Int, heightPx: Int) {
        require(widthPx > 0) { "widthPx must be positive, got $widthPx." }
        require(heightPx > 0) { "heightPx must be positive, got $heightPx." }
        val expected = widthPx.toLong() * heightPx.toLong()
        require(pixelCount.toLong() == expected) {
            "Expected $expected pixels for ${widthPx}x$heightPx, got $pixelCount."
        }
    }

    private class DitherContext(
        val output: ByteArray,
        val widthPx: Int,
        val threshold: Float
    )
}
