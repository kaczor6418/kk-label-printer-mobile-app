package com.kk.labelprinter.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RfidLabelCatalogTest {
    @Test
    fun `given label spec catalog when inspected then contains all 11 specification sizes`() {
        assertEquals(11, LabelSpec.entries.size)
        assertEquals(LabelShape.RECTANGULAR, LabelSpec.RECT_50X30.shape)
        assertEquals(50, LabelSpec.RECT_50X30.widthMm)
        assertEquals(30, LabelSpec.RECT_50X30.heightMm)
        assertEquals(LabelShape.SQUARE, LabelSpec.SQUARE_40X40.shape)
        assertEquals(LabelShape.ROUND, LabelSpec.ROUND_41.shape)
        assertEquals(41, LabelSpec.ROUND_41.widthMm)
        assertEquals(41, LabelSpec.ROUND_41.heightMm)
        assertEquals(LabelSpec.ROUND_31, LabelSpec.byId("ROUND_31"))
        assertNull(LabelSpec.byId("UNKNOWN_SPEC"))
    }

    @Test
    fun `given known niimbot barcodes when resolved then maps unambiguously to all 11 label specs`() {
        val cases = mapOf(
            "T50*30-230" to LabelSpec.RECT_50X30,
            "40x30" to LabelSpec.RECT_40X30,
            "T50×80-95" to LabelSpec.RECT_50X80,
            "M50*20-320" to LabelSpec.RECT_50X20,
            "40*20" to LabelSpec.RECT_40X20,
            "T50*50-150" to LabelSpec.SQUARE_50X50,
            "40x40" to LabelSpec.SQUARE_40X40,
            "T30*30-230" to LabelSpec.SQUARE_30X30,
            "T50*50R-140" to LabelSpec.ROUND_50,
            "50x50R" to LabelSpec.ROUND_50,
            "R50" to LabelSpec.ROUND_50,
            "T-R41-160" to LabelSpec.ROUND_41,
            "T41*41R160" to LabelSpec.ROUND_41,
            "R31" to LabelSpec.ROUND_31,
            "31×31R" to LabelSpec.ROUND_31,
            "rect_50x30" to LabelSpec.RECT_50X30
        )

        cases.forEach { (barCode, expected) ->
            assertEquals("Failed for barCode='$barCode'", expected, RfidLabelCatalog.resolveByBarCode(barCode))
        }
    }

    @Test
    fun `given unknown empty ambiguous or unsupported barcodes when resolved then returns null`() {
        val unknownCases = listOf(
            null,
            "",
            "   ",
            "CUSTOM-ROLL",
            "T40*60-120",
            "T30*50-200",
            "T50*100-50",
            "COLOR50",
            "50*30 / 40*20",
            "R500",
            "40*40R",
            "R50 / 40*30"
        )

        unknownCases.forEach { barCode ->
            assertNull("Expected null for barCode='$barCode'", RfidLabelCatalog.resolveByBarCode(barCode))
        }
    }

    @Test
    fun `given rfid packets with known and unknown barcodes when detected then returns detected or not detected`() {
        val knownPacket = buildRfidPacket(barCode = "T50*30-230")
        val unknownPacket = buildRfidPacket(barCode = "T99*99-10")
        val absentPacket = NiimbotPacket(ResponseCode.RFID_INFO, byteArrayOf(0x00))

        val detected = RfidLabelCatalog.detectFromPacket(knownPacket)
        assertTrue(detected is RfidDetectionResult.Detected)
        val detectedResult = detected as RfidDetectionResult.Detected
        assertEquals(LabelSpec.RECT_50X30, detectedResult.labelSpec)
        assertEquals("T50*30-230", detectedResult.tagInfo.barCode)

        assertEquals(RfidDetectionResult.NotDetected, RfidLabelCatalog.detectFromPacket(unknownPacket))
        assertEquals(RfidDetectionResult.NotDetected, RfidLabelCatalog.detectFromPacket(absentPacket))
    }

    private fun buildRfidPacket(barCode: String): NiimbotPacket {
        val barCodeBytes = barCode.encodeToByteArray()
        val serialBytes = "SN1234".encodeToByteArray()
        val uuid = byteArrayOf(0x11, 0x22, 0x33, 0x44, 0x55, 0x66, 0x77, 0x88.toByte())
        val payload = uuid +
            byteArrayOf(barCodeBytes.size.toByte()) + barCodeBytes +
            byteArrayOf(serialBytes.size.toByte()) + serialBytes +
            byteArrayOf(0x00, 0xE6.toByte(), 0x00, 0x0A, 0x01)
        return NiimbotPacket(ResponseCode.RFID_INFO, payload)
    }
}
