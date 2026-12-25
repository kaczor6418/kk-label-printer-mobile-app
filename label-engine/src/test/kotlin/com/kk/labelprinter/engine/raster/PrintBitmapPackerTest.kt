package com.kk.labelprinter.engine.raster

import com.kk.labelprinter.engine.layout.LabelLayoutEngine
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.protocol.PrinterModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrintBitmapPackerTest {
    @Test
    fun `given binary row when packed then uses msb first order`() {
        val row = byteArrayOf(1, 0, 0, 0, 0, 0, 0, 1)

        val bitmap = PrintBitmapPacker.packToBitmap(row, widthPx = 8, heightPx = 1)

        assertEquals(0x81.toByte(), bitmap.packedRows[0][0])
        assertTrue(bitmap.isBlackPixel(0, 0))
        assertFalse(bitmap.isBlackPixel(1, 0))
        assertTrue(bitmap.isBlackPixel(7, 0))
    }

    @Test
    fun `given width not divisible by 8 when packed then trailing bits remain zero`() {
        val row = byteArrayOf(1, 1, 1, 1, 1, 1, 1, 1, 1, 1)

        val bitmap = PrintBitmapPacker.packToBitmap(row, widthPx = 10, heightPx = 1)

        assertEquals(2, bitmap.rowStrideBytes)
        assertEquals(0xFF.toByte(), bitmap.packedRows[0][0])
        assertEquals(0xC0.toByte(), bitmap.packedRows[0][1])
    }

    @Test
    fun `given narrow label on b1 printhead when fitted then centers with white padding`() {
        val spec = LabelSpec.SQUARE_30X30
        val placement = LabelLayoutEngine.computePrintheadPlacement(spec, PrinterModel.NIIMBOT_B1)
        val bits = ByteArray(placement.labelWidthPx) { 1 }
        val labelBitmap = PrintBitmapPacker.packToBitmap(bits, placement.labelWidthPx, heightPx = 1)

        val fitted = PrintBitmapPacker.fitToPrinthead(labelBitmap, placement)

        assertEquals(PrinterModel.NIIMBOT_B1.printheadPixels, fitted.widthPx)
        assertFalse(fitted.isBlackPixel(placement.leftPaddingPx - 1, 0))
        assertTrue(fitted.isBlackPixel(placement.leftPaddingPx, 0))
        assertTrue(fitted.isBlackPixel(placement.leftPaddingPx + placement.labelWidthPx - 1, 0))
        assertFalse(fitted.isBlackPixel(placement.leftPaddingPx + placement.labelWidthPx, 0))
    }

    @Test
    fun `given non byte aligned padding on b1 pro printhead when fitted then preserves bit exact pixels`() {
        val spec = LabelSpec.SQUARE_30X30
        val placement = LabelLayoutEngine.computePrintheadPlacement(spec, PrinterModel.NIIMBOT_B1_PRO)
        assertTrue("Expected non-byte-aligned padding for test", placement.leftPaddingPx % 8 != 0)
        val bits = ByteArray(placement.labelWidthPx) { 0 }
        bits[0] = 1
        bits[3] = 1
        bits[placement.labelWidthPx - 1] = 1
        val labelBitmap = PrintBitmapPacker.packToBitmap(bits, placement.labelWidthPx, heightPx = 1)

        val fitted = PrintBitmapPacker.fitToPrinthead(labelBitmap, placement)

        assertEquals(PrinterModel.NIIMBOT_B1_PRO.printheadPixels, fitted.widthPx)
        assertTrue(fitted.isBlackPixel(placement.leftPaddingPx, 0))
        assertFalse(fitted.isBlackPixel(placement.leftPaddingPx + 1, 0))
        assertTrue(fitted.isBlackPixel(placement.leftPaddingPx + 3, 0))
        assertTrue(fitted.isBlackPixel(placement.leftPaddingPx + placement.labelWidthPx - 1, 0))
    }

    @Test
    fun `given wide 50mm label on b1 pro printhead when fitted then crops symmetrically`() {
        val spec = LabelSpec.RECT_50X30
        val placement = LabelLayoutEngine.computePrintheadPlacement(spec, PrinterModel.NIIMBOT_B1_PRO)
        assertTrue("Expected non-byte-aligned crop for test", placement.cropLeftPx % 8 != 0)
        val bits = ByteArray(placement.labelWidthPx) { 0 }
        bits[placement.cropLeftPx - 1] = 1
        bits[placement.cropLeftPx] = 1
        bits[placement.cropLeftPx + placement.visibleWidthPx - 1] = 1
        val labelBitmap = PrintBitmapPacker.packToBitmap(bits, placement.labelWidthPx, heightPx = 1)

        val fitted = PrintBitmapPacker.fitToPrinthead(labelBitmap, placement)

        assertEquals(PrinterModel.NIIMBOT_B1_PRO.printheadPixels, fitted.widthPx)
        assertTrue(fitted.isBlackPixel(0, 0))
        assertFalse(fitted.isBlackPixel(1, 0))
        assertTrue(fitted.isBlackPixel(fitted.widthPx - 1, 0))
    }
}
