package com.kk.labelprinter.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BitmapRowEncoderTest {

    @Test
    fun `given all white rows when encoded then emits 0x84 empty row packets with max repeat 255`() {
        val rowCount = 300
        val bitmap = PrintBitmap1Bit(
            widthPx = 384,
            heightPx = rowCount,
            packedRows = Array(rowCount) { ByteArray(48) }
        )

        val packets = BitmapRowEncoder.encode(bitmap)

        assertEquals(2, packets.size)
        assertEquals(RequestCode.PRINT_EMPTY_ROW, packets[0].command)
        assertArrayEquals(byteArrayOf(0x00, 0x00, 255.toByte()), packets[0].data)
        assertEquals(RequestCode.PRINT_EMPTY_ROW, packets[1].command)
        assertArrayEquals(byteArrayOf(0x00, 255.toByte(), 45.toByte()), packets[1].data)
    }

    @Test
    fun `given row with 1 to 6 black pixels when encoded then emits 0x83 indexed packet with zone counts`() {
        // B1 width 384 px => 48 bytes => 16 bytes/zone (0..127, 128..255, 256..383)
        val bitmap = bitmapFromBlackPixels(
            widthPx = 384,
            rowsPixels = listOf(
                listOf(0, 127, 128, 255, 256, 383),
                listOf(0, 127, 128, 255, 256, 383)
            )
        )

        val packets = BitmapRowEncoder.encode(bitmap)

        assertEquals(1, packets.size)
        val packet = packets[0]
        assertEquals(RequestCode.PRINT_BITMAP_ROW_INDEXED, packet.command)
        assertArrayEquals(
            // row = 0; countL/M/R = 2, 2, 2; repeatCount = 2; x = 0, 127, 128, 255, 256, 383
            byteArrayOf(
                0x00, 0x00,
                2, 2, 2,
                2,
                0x00, 0x00,
                0x00, 0x7F,
                0x00, 0x80.toByte(),
                0x00, 0xFF.toByte(),
                0x01, 0x00,
                0x01, 0x7F
            ),
            packet.data
        )
    }

    @Test
    fun `given row with 7 black pixels when encoded then switches to 0x85 raster row packet`() {
        val bitmap = bitmapFromBlackPixels(
            widthPx = 384,
            rowsPixels = listOf(listOf(0, 1, 2, 3, 4, 5, 6))
        )

        val packets = BitmapRowEncoder.encode(bitmap)

        assertEquals(1, packets.size)
        val packet = packets[0]
        assertEquals(RequestCode.PRINT_BITMAP_ROW, packet.command)
        assertEquals(6 + 48, packet.data.size)
        assertEquals(0, packet.data[0].toInt())
        assertEquals(0, packet.data[1].toInt())
        assertEquals(7, packet.data[2].toInt())
        assertEquals(0, packet.data[3].toInt())
        assertEquals(0, packet.data[4].toInt())
        assertEquals(1, packet.data[5].toInt())
        assertEquals(0xFE.toByte(), packet.data[6])
    }

    @Test
    fun `given full black B1 row when encoded then zone counts are 128 128 128`() {
        val fullBlackRow = ByteArray(48) { 0xFF.toByte() }
        val bitmap = PrintBitmap1Bit(
            widthPx = 384,
            heightPx = 1,
            packedRows = arrayOf(fullBlackRow)
        )

        val packets = BitmapRowEncoder.encode(bitmap)

        assertEquals(1, packets.size)
        assertEquals(RequestCode.PRINT_BITMAP_ROW, packets[0].command)
        assertEquals(128, packets[0].data[2].toInt() and 0xFF)
        assertEquals(128, packets[0].data[3].toInt() and 0xFF)
        assertEquals(128, packets[0].data[4].toInt() and 0xFF)
    }

    @Test
    fun `given full black B1 Pro 568px row masked to 567px then bit 567 is cleared and zone counts fit u8`() {
        // 568 px => 71 bytes => chunkSize = 23 => L: 0..22 (184b), M: 23..45 (184b), R: 46..70 (200b -> 199 active)
        val fullBlackRow = ByteArray(71) { 0xFF.toByte() }
        val bitmap = PrintBitmap1Bit(
            widthPx = 568,
            heightPx = 1,
            packedRows = arrayOf(fullBlackRow)
        )

        val packets = BitmapRowEncoder.encode(
            bitmap = bitmap,
            maxActiveWidthPx = PrinterModel.NIIMBOT_B1_PRO.printheadPixels
        )

        assertEquals(1, packets.size)
        val data = packets[0].data
        assertEquals(RequestCode.PRINT_BITMAP_ROW, packets[0].command)
        assertEquals(6 + 71, data.size)
        assertEquals(184, data[2].toInt() and 0xFF)
        assertEquals(184, data[3].toInt() and 0xFF)
        assertEquals(199, data[4].toInt() and 0xFF)
        assertEquals(0xFE.toByte(), data[data.lastIndex])
        // Original caller buffer must not be mutated.
        assertEquals(0xFF.toByte(), fullBlackRow[fullBlackRow.lastIndex])
    }

    @Test
    fun `given rows differing only past maxActiveWidthPx when encoded then merges them into one repeat packet`() {
        val rowA = ByteArray(71)
        val rowB = ByteArray(71).apply { this[70] = 0x01 }
        val bitmap = PrintBitmap1Bit(widthPx = 568, heightPx = 2, packedRows = arrayOf(rowA, rowB))

        val packets = BitmapRowEncoder.encode(bitmap, maxActiveWidthPx = 567)

        assertEquals(1, packets.size)
        assertEquals(RequestCode.PRINT_EMPTY_ROW, packets[0].command)
        assertArrayEquals(byteArrayOf(0x00, 0x00, 0x02), packets[0].data)
    }

    @Test
    fun `given 258 identical 0x85 rows when encoded then splits repeat counts as 255 and 3`() {
        val blackRow = ByteArray(48) { 0xFF.toByte() }
        val bitmap = PrintBitmap1Bit(
            widthPx = 384,
            heightPx = 258,
            packedRows = Array(258) { blackRow.copyOf() }
        )

        val packets = BitmapRowEncoder.encode(bitmap)

        assertEquals(2, packets.size)
        assertEquals(0, ((packets[0].data[0].toInt() and 0xFF) shl 8) or (packets[0].data[1].toInt() and 0xFF))
        assertEquals(255, packets[0].data[5].toInt() and 0xFF)
        assertEquals(255, ((packets[1].data[0].toInt() and 0xFF) shl 8) or (packets[1].data[1].toInt() and 0xFF))
        assertEquals(3, packets[1].data[5].toInt() and 0xFF)
    }

    @Test
    fun `given mixed empty indexed and raster rows when encoded then tracks exact row indices`() {
        val fullRow = ByteArray(48) { 0xAA.toByte() }
        val sparse = bitmapFromBlackPixels(384, listOf(listOf(10, 200)))
        val bitmap = PrintBitmap1Bit(
            widthPx = 384,
            heightPx = 5,
            packedRows = arrayOf(
                ByteArray(48),
                ByteArray(48),
                sparse.packedRows[0],
                fullRow,
                ByteArray(48)
            )
        )

        val packets = BitmapRowEncoder.encode(bitmap)

        assertEquals(4, packets.size)
        assertEquals(RequestCode.PRINT_EMPTY_ROW, packets[0].command)
        assertArrayEquals(byteArrayOf(0x00, 0x00, 0x02), packets[0].data)
        assertEquals(RequestCode.PRINT_BITMAP_ROW_INDEXED, packets[1].command)
        assertEquals(2, packets[1].data[1].toInt() and 0xFF)
        assertEquals(RequestCode.PRINT_BITMAP_ROW, packets[2].command)
        assertEquals(3, packets[2].data[1].toInt() and 0xFF)
        assertEquals(RequestCode.PRINT_EMPTY_ROW, packets[3].command)
        assertArrayEquals(byteArrayOf(0x00, 0x04, 0x01), packets[3].data)
    }

    @Test
    fun `given narrow 1-byte and 2-byte rows when encoded then handles zone counts without dividing by zero`() {
        val oneByte = PrintBitmap1Bit(widthPx = 8, heightPx = 1, packedRows = arrayOf(byteArrayOf(0xFF.toByte())))
        val twoByte = PrintBitmap1Bit(
            widthPx = 16,
            heightPx = 1,
            packedRows = arrayOf(byteArrayOf(0xFF.toByte(), 0x0F.toByte()))
        )

        val p1 = BitmapRowEncoder.encode(oneByte)
        val p2 = BitmapRowEncoder.encode(twoByte)

        assertEquals(RequestCode.PRINT_BITMAP_ROW, p1[0].command)
        assertEquals(8, p1[0].data[2].toInt() and 0xFF)
        assertEquals(0, p1[0].data[3].toInt() and 0xFF)
        assertEquals(0, p1[0].data[4].toInt() and 0xFF)
        assertEquals(8, p2[0].data[2].toInt() and 0xFF)
        assertEquals(4, p2[0].data[3].toInt() and 0xFF)
        assertEquals(0, p2[0].data[4].toInt() and 0xFF)
    }

    @Test
    fun `given bitmap with MSB-first packed pixels when querying isBlackPixel then returns exact pixel values`() {
        val bitmap = PrintBitmap1Bit(
            widthPx = 10,
            heightPx = 1,
            packedRows = arrayOf(byteArrayOf(0x81.toByte(), 0x40.toByte()))
        )

        assertTrue(bitmap.isBlackPixel(0, 0))
        assertFalse(bitmap.isBlackPixel(1, 0))
        assertTrue(bitmap.isBlackPixel(7, 0))
        assertFalse(bitmap.isBlackPixel(8, 0))
        assertTrue(bitmap.isBlackPixel(9, 0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `given bitmap with mismatched row stride when constructed then throws IllegalArgumentException`() {
        PrintBitmap1Bit(widthPx = 384, heightPx = 1, packedRows = arrayOf(ByteArray(47)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `given non-positive maxActiveWidthPx when encoded then throws IllegalArgumentException`() {
        val bitmap = PrintBitmap1Bit(widthPx = 8, heightPx = 1, packedRows = arrayOf(ByteArray(1)))
        BitmapRowEncoder.encode(bitmap, maxActiveWidthPx = 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `given height exceeding protocol limit when encoded then throws IllegalArgumentException`() {
        val singleRow = ByteArray(1)
        val bitmap = PrintBitmap1Bit(
            widthPx = 8,
            heightPx = BitmapRowEncoder.MAX_ROW_COUNT + 1,
            packedRows = Array(BitmapRowEncoder.MAX_ROW_COUNT + 1) { singleRow }
        )
        BitmapRowEncoder.encode(bitmap)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `given stride risking zone popcount overflow when encoded then throws IllegalArgumentException`() {
        // 94 bytes => zones 31 / 31 / 32 bytes => right zone holds 256 bits (> UByte max 255).
        val bitmap = PrintBitmap1Bit(widthPx = 94 * 8, heightPx = 1, packedRows = arrayOf(ByteArray(94)))
        BitmapRowEncoder.encode(bitmap)
    }

    private fun bitmapFromBlackPixels(widthPx: Int, rowsPixels: List<List<Int>>): PrintBitmap1Bit {
        val strideBytes = (widthPx + 7) / 8
        val rows = Array(rowsPixels.size) { rowIndex ->
            val row = ByteArray(strideBytes)
            for (x in rowsPixels[rowIndex]) {
                val byteIndex = x / 8
                val bitMask = 0x80 ushr (x % 8)
                row[byteIndex] = (row[byteIndex].toInt() or bitMask).toByte()
            }
            row
        }
        return PrintBitmap1Bit(widthPx = widthPx, heightPx = rowsPixels.size, packedRows = rows)
    }
}
