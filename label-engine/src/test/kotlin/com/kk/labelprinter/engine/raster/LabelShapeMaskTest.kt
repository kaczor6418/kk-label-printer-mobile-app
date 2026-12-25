package com.kk.labelprinter.engine.raster

import com.kk.labelprinter.protocol.LabelShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelShapeMaskTest {
    @Test
    fun `given round shape when checking points then center and edges inside and corners outside`() {
        val spec = LabelMaskSpec(widthPx = 100, heightPx = 100, shape = LabelShape.ROUND, cornerRadiusPx = 50f)

        assertTrue(LabelShapeMask.isInsideMask(50, 50, spec))
        assertTrue(LabelShapeMask.isInsideMask(0, 50, spec))
        assertTrue(LabelShapeMask.isInsideMask(99, 50, spec))
        assertTrue(LabelShapeMask.isInsideMask(50, 0, spec))
        assertTrue(LabelShapeMask.isInsideMask(50, 99, spec))

        assertFalse(LabelShapeMask.isInsideMask(0, 0, spec))
        assertFalse(LabelShapeMask.isInsideMask(99, 0, spec))
        assertFalse(LabelShapeMask.isInsideMask(0, 99, spec))
        assertFalse(LabelShapeMask.isInsideMask(99, 99, spec))
    }

    @Test
    fun `given round shape with negative false when masking then clears outside bits and preserves inside`() {
        val sizePx = 21
        val spec = LabelMaskSpec(sizePx, sizePx, LabelShape.ROUND, cornerRadiusPx = sizePx / 2f)
        val bits = ByteArray(sizePx * sizePx) { 1 }

        LabelShapeMask.applyMaskAndNegativeInPlace(bits, spec, isNegative = false)

        assertEquals(0, bits[0].toInt())
        assertEquals(0, bits[sizePx - 1].toInt())
        assertEquals(0, bits[(sizePx - 1) * sizePx].toInt())
        assertEquals(0, bits[sizePx * sizePx - 1].toInt())
        assertEquals(1, bits[(sizePx / 2) * sizePx + sizePx / 2].toInt())
    }

    @Test
    fun `given round shape with negative true when masking then inverts inside and forces corners white`() {
        val sizePx = 41
        val spec = LabelMaskSpec(sizePx, sizePx, LabelShape.ROUND, cornerRadiusPx = sizePx / 2f)
        val bits = ByteArray(sizePx * sizePx) { 0 }
        val centerIndex = (sizePx / 2) * sizePx + sizePx / 2
        bits[centerIndex] = 1
        bits[0] = 1

        LabelShapeMask.applyMaskAndNegativeInPlace(bits, spec, isNegative = true)

        assertEquals(0, bits[centerIndex].toInt())
        assertEquals(1, bits[(sizePx / 2) * sizePx + sizePx / 2 - 2].toInt())
        assertEquals(0, bits[0].toInt())
        assertEquals(0, bits[sizePx - 1].toInt())
        assertEquals(0, bits[(sizePx - 1) * sizePx].toInt())
        assertEquals(0, bits[sizePx * sizePx - 1].toInt())
    }

    @Test
    fun `given rectangular shape with rounded corners and negative true then corners stay white`() {
        val widthPx = 60
        val heightPx = 40
        val spec = LabelMaskSpec(widthPx, heightPx, LabelShape.RECTANGULAR, cornerRadiusPx = 12f)
        val bits = ByteArray(widthPx * heightPx) { 0 }
        bits[20 * widthPx + 30] = 1

        LabelShapeMask.applyMaskAndNegativeInPlace(bits, spec, isNegative = true)

        assertEquals(0, bits[20 * widthPx + 30].toInt())
        assertEquals(1, bits[20 * widthPx + 10].toInt())
        assertEquals(1, bits[0 * widthPx + 30].toInt())
        assertEquals(0, bits[0].toInt())
        assertEquals(0, bits[widthPx - 1].toInt())
        assertEquals(0, bits[(heightPx - 1) * widthPx].toInt())
        assertEquals(0, bits[heightPx * widthPx - 1].toInt())
    }

    @Test
    fun `given square shape with zero corner radius when negative true then all corners invert`() {
        val sizePx = 10
        val spec = LabelMaskSpec(sizePx, sizePx, LabelShape.SQUARE, cornerRadiusPx = 0f)
        val bits = ByteArray(sizePx * sizePx) { 0 }

        LabelShapeMask.applyMaskAndNegativeInPlace(bits, spec, isNegative = true)

        assertEquals(1, bits[0].toInt())
        assertEquals(1, bits[sizePx - 1].toInt())
        assertEquals(1, bits[(sizePx - 1) * sizePx].toInt())
        assertEquals(1, bits[sizePx * sizePx - 1].toInt())
    }

    @Test
    fun `given round shape with odd size when checking symmetry then opposite corners match`() {
        val sizePx = 31
        val spec = LabelMaskSpec(sizePx, sizePx, LabelShape.ROUND, cornerRadiusPx = sizePx / 2f)
        for (y in 0 until sizePx) {
            for (x in 0 until sizePx) {
                val topLeft = LabelShapeMask.isInsideMask(x, y, spec)
                val bottomRight = LabelShapeMask.isInsideMask(sizePx - 1 - x, sizePx - 1 - y, spec)
                assertEquals("Asymmetry at ($x, $y)", topLeft, bottomRight)
            }
        }
    }

    @Test
    fun `given print bitmap when applyMaskAndNegative called then returns new bitmap without mutating input`() {
        val bits = ByteArray(100) { 0 }
        bits[55] = 1
        val original = PrintBitmapPacker.packToBitmap(bits, widthPx = 10, heightPx = 10)

        val inverted = LabelShapeMask.applyMaskAndNegative(
            bitmap = original,
            shape = LabelShape.ROUND,
            cornerRadiusPx = 5f,
            isNegative = true
        )

        assertTrue(original.isBlackPixel(5, 5))
        assertFalse(original.isBlackPixel(4, 5))
        assertFalse(inverted.isBlackPixel(5, 5))
        assertTrue(inverted.isBlackPixel(4, 5))
        assertFalse(inverted.isBlackPixel(0, 0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `given mismatched buffer length when masking then throws`() {
        val spec = LabelMaskSpec(widthPx = 3, heightPx = 3, shape = LabelShape.ROUND, cornerRadiusPx = 1.5f)
        LabelShapeMask.applyMaskAndNegativeInPlace(ByteArray(4), spec, isNegative = false)
    }
}
