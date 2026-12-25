package com.kk.labelprinter.engine.raster

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FloydSteinbergDithererTest {
    @Test
    fun `given pure black argb image when dithered then all pixels are black bits`() {
        val widthPx = 8
        val heightPx = 6
        val pixels = IntArray(widthPx * heightPx) { argb(255, 0, 0, 0) }

        val result = FloydSteinbergDitherer.ditherArgbTo1Bit(pixels, widthPx, heightPx)

        assertArrayEquals(ByteArray(widthPx * heightPx) { 1 }, result)
    }

    @Test
    fun `given pure white argb image when dithered then all pixels are white bits`() {
        val widthPx = 8
        val heightPx = 6
        val pixels = IntArray(widthPx * heightPx) { argb(255, 255, 255, 255) }

        val result = FloydSteinbergDitherer.ditherArgbTo1Bit(pixels, widthPx, heightPx)

        assertArrayEquals(ByteArray(widthPx * heightPx) { 0 }, result)
    }

    @Test
    fun `given transparent argb image when dithered then composited over white as zero bits`() {
        val pixels = IntArray(16) { argb(0, 0, 0, 0) }

        val result = FloydSteinbergDitherer.ditherArgbTo1Bit(pixels, widthPx = 4, heightPx = 4)

        assertArrayEquals(ByteArray(16) { 0 }, result)
    }

    @Test
    fun `given uniform mid gray image when dithered then produces balanced black and white stipple`() {
        val widthPx = 40
        val heightPx = 40
        val pixels = IntArray(widthPx * heightPx) { argb(255, 128, 128, 128) }

        val result = FloydSteinbergDitherer.ditherArgbTo1Bit(pixels, widthPx, heightPx)
        val blackRatio = result.count { it == 1.toByte() }.toDouble() / result.size

        assertTrue("Expected balanced mid-gray stipple, got blackRatio=$blackRatio", blackRatio in 0.40..0.60)
    }

    @Test
    fun `given dark mid and light gray images when dithered then black pixel count decreases monotonically`() {
        val widthPx = 32
        val heightPx = 32
        val darkBlack = FloydSteinbergDitherer.ditherArgbTo1Bit(
            IntArray(widthPx * heightPx) { argb(255, 64, 64, 64) },
            widthPx,
            heightPx
        ).count { it == 1.toByte() }
        val midBlack = FloydSteinbergDitherer.ditherArgbTo1Bit(
            IntArray(widthPx * heightPx) { argb(255, 128, 128, 128) },
            widthPx,
            heightPx
        ).count { it == 1.toByte() }
        val lightBlack = FloydSteinbergDitherer.ditherArgbTo1Bit(
            IntArray(widthPx * heightPx) { argb(255, 192, 192, 192) },
            widthPx,
            heightPx
        ).count { it == 1.toByte() }

        assertTrue("Expected dark ($darkBlack) > mid ($midBlack)", darkBlack > midBlack)
        assertTrue("Expected mid ($midBlack) > light ($lightBlack)", midBlack > lightBlack)
    }

    @Test
    fun `given horizontal gradient when dithered then left half is darker than right half`() {
        val widthPx = 64
        val heightPx = 24
        val pixels = IntArray(widthPx * heightPx) { index ->
            val x = index % widthPx
            val level = (x * 255) / (widthPx - 1)
            argb(255, level, level, level)
        }

        val result = FloydSteinbergDitherer.ditherArgbTo1Bit(pixels, widthPx, heightPx)
        var leftBlack = 0
        var rightBlack = 0
        for (y in 0 until heightPx) {
            for (x in 0 until widthPx) {
                val bit = result[y * widthPx + x].toInt()
                if (x < widthPx / 2) leftBlack += bit else rightBlack += bit
            }
        }

        assertTrue("Expected leftBlack ($leftBlack) > rightBlack ($rightBlack)", leftBlack > rightBlack)
    }

    @Test
    fun `given single row single column and 1x1 images when dithered then handles boundaries safely`() {
        val oneByOne = FloydSteinbergDitherer.ditherArgbTo1Bit(
            intArrayOf(argb(255, 127, 127, 127)),
            widthPx = 1,
            heightPx = 1
        )
        assertEquals(1, oneByOne[0].toInt())

        val singleRow = FloydSteinbergDitherer.ditherArgbTo1Bit(
            IntArray(5) { argb(255, 128, 128, 128) },
            widthPx = 5,
            heightPx = 1
        )
        assertEquals(5, singleRow.size)

        val singleColumn = FloydSteinbergDitherer.ditherArgbTo1Bit(
            IntArray(5) { argb(255, 128, 128, 128) },
            widthPx = 1,
            heightPx = 5
        )
        assertEquals(5, singleColumn.size)
    }

    @Test
    fun `given pure rgb primaries when computing luminance then matches bt601 weights`() {
        val red = FloydSteinbergDitherer.luminanceOfArgb(argb(255, 255, 0, 0))
        val green = FloydSteinbergDitherer.luminanceOfArgb(argb(255, 0, 255, 0))
        val blue = FloydSteinbergDitherer.luminanceOfArgb(argb(255, 0, 0, 255))

        assertEquals(0.299f * 255f, red, 0.01f)
        assertEquals(0.587f * 255f, green, 0.01f)
        assertEquals(0.114f * 255f, blue, 0.01f)
    }

    @Test
    fun `given argb pixels around threshold 160 when thresholded then maps below 160 to black`() {
        val pixels = intArrayOf(
            argb(255, 159, 159, 159),
            argb(255, 160, 160, 160),
            argb(0, 0, 0, 0)
        )

        val bits = FloydSteinbergDitherer.thresholdArgbTo1Bit(pixels, widthPx = 3, heightPx = 1)

        assertArrayEquals(byteArrayOf(1, 0, 0), bits)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `given mismatched pixel array size when dithered then throws`() {
        FloydSteinbergDitherer.ditherArgbTo1Bit(IntArray(5), widthPx = 2, heightPx = 3)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `given non positive width when dithered then throws`() {
        FloydSteinbergDitherer.ditherArgbTo1Bit(IntArray(0), widthPx = 0, heightPx = 2)
    }

    private fun argb(alpha: Int, red: Int, green: Int, blue: Int): Int = ((alpha and 0xFF) shl 24) or
        ((red and 0xFF) shl 16) or
        ((green and 0xFF) shl 8) or
        (blue and 0xFF)
}
