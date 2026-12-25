package com.kk.labelprinter.engine.raster

import com.kk.labelprinter.protocol.LabelShape
import com.kk.labelprinter.protocol.PrintBitmap1Bit
import kotlin.math.min

/** Geometric parameters describing a label's printable shape mask. */
data class LabelMaskSpec(
    val widthPx: Int,
    val heightPx: Int,
    val shape: LabelShape,
    val cornerRadiusPx: Float
) {
    init {
        require(widthPx > 0) { "widthPx must be positive, got $widthPx." }
        require(heightPx > 0) { "heightPx must be positive, got $heightPx." }
    }
}

/**
 * Pure-Kotlin label shape mask and Negative inversion helper (Section 5.3).
 *
 * Pixels outside the label shape are always forced to `0` (white / unheated), even when
 * `isNegative == true`. Uses primitive byte buffers with zero per-pixel allocations.
 */
object LabelShapeMask {
    private const val PIXEL_CENTER_OFFSET: Float = 0.5f

    /** Returns `true` when pixel `(xPx, yPx)` falls inside the physical label boundary. */
    fun isInsideMask(xPx: Int, yPx: Int, spec: LabelMaskSpec): Boolean {
        if (xPx !in 0 until spec.widthPx || yPx !in 0 until spec.heightPx) {
            return false
        }
        return when (spec.shape) {
            LabelShape.ROUND -> isInsideCircle(xPx, yPx, spec.widthPx, spec.heightPx)
            LabelShape.RECTANGULAR,
            LabelShape.SQUARE -> isInsideRoundedRect(xPx, yPx, spec)
        }
    }

    /**
     * Masks [binaryPixels] (`0` white, `1` black) to [spec] in place and optionally
     * inverts pixels strictly inside the shape mask.
     */
    fun applyMaskAndNegativeInPlace(binaryPixels: ByteArray, spec: LabelMaskSpec, isNegative: Boolean) {
        val expected = spec.widthPx.toLong() * spec.heightPx.toLong()
        require(binaryPixels.size.toLong() == expected) {
            "Expected $expected pixels for ${spec.widthPx}x${spec.heightPx}, got ${binaryPixels.size}."
        }
        for (y in 0 until spec.heightPx) {
            val rowOffset = y * spec.widthPx
            for (x in 0 until spec.widthPx) {
                binaryPixels[rowOffset + x] = resolveMaskedPixel(
                    current = binaryPixels[rowOffset + x],
                    isInside = isInsideMask(x, y, spec),
                    isNegative = isNegative
                )
            }
        }
    }

    /** Returns a new [PrintBitmap1Bit] masked to [spec] and optionally inverted inside the mask. */
    fun applyMaskAndNegative(
        bitmap: PrintBitmap1Bit,
        shape: LabelShape,
        cornerRadiusPx: Float,
        isNegative: Boolean
    ): PrintBitmap1Bit {
        val spec = LabelMaskSpec(
            widthPx = bitmap.widthPx,
            heightPx = bitmap.heightPx,
            shape = shape,
            cornerRadiusPx = cornerRadiusPx
        )
        val resultRows = Array(spec.heightPx) { ByteArray(bitmap.rowStrideBytes) }
        for (y in 0 until spec.heightPx) {
            maskRow(bitmap.packedRows[y], resultRows[y], y, spec, isNegative)
        }
        return PrintBitmap1Bit(widthPx = spec.widthPx, heightPx = spec.heightPx, packedRows = resultRows)
    }

    private fun maskRow(srcRow: ByteArray, dstRow: ByteArray, yPx: Int, spec: LabelMaskSpec, isNegative: Boolean) {
        for (x in 0 until spec.widthPx) {
            if (!isInsideMask(x, yPx, spec)) {
                continue
            }
            val isBlack = PrintBitmapPacker.isBitSet(srcRow, x)
            if (if (isNegative) !isBlack else isBlack) {
                PrintBitmapPacker.setBit(dstRow, x)
            }
        }
    }

    private fun resolveMaskedPixel(current: Byte, isInside: Boolean, isNegative: Boolean): Byte = when {
        !isInside -> FloydSteinbergDitherer.WHITE_BIT
        !isNegative -> current
        current == FloydSteinbergDitherer.WHITE_BIT -> FloydSteinbergDitherer.BLACK_BIT
        else -> FloydSteinbergDitherer.WHITE_BIT
    }

    private fun isInsideCircle(xPx: Int, yPx: Int, widthPx: Int, heightPx: Int): Boolean {
        val centerX = widthPx / 2f
        val centerY = heightPx / 2f
        val radius = min(widthPx, heightPx) / 2f
        val dx = xPx + PIXEL_CENTER_OFFSET - centerX
        val dy = yPx + PIXEL_CENTER_OFFSET - centerY
        return dx * dx + dy * dy <= radius * radius
    }

    private fun isInsideRoundedRect(xPx: Int, yPx: Int, spec: LabelMaskSpec): Boolean {
        val maxRadius = min(spec.widthPx, spec.heightPx) / 2f
        val radius = spec.cornerRadiusPx.coerceIn(0f, maxRadius)
        if (radius <= 0f) {
            return true
        }
        val px = xPx + PIXEL_CENTER_OFFSET
        val py = yPx + PIXEL_CENTER_OFFSET
        val innerX = px.coerceIn(radius, spec.widthPx - radius)
        val innerY = py.coerceIn(radius, spec.heightPx - radius)
        val dx = px - innerX
        val dy = py - innerY
        return dx * dx + dy * dy <= radius * radius
    }
}
