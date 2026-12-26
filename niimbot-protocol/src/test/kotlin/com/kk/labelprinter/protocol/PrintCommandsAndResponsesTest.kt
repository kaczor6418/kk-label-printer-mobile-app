package com.kk.labelprinter.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrintCommandsAndResponsesTest {

    @Test
    fun `given print commands when built then match niimbluelib byte layouts`() {
        assertEquals(NiimbotPacket(RequestCode.SET_DENSITY, byteArrayOf(3)), PrintProtocolCommands.setDensityPacket(3))
        assertEquals(
            NiimbotPacket(RequestCode.SET_LABEL_TYPE, byteArrayOf(5)),
            PrintProtocolCommands.setLabelTypePacket(LabelPaperType.TRANSPARENT)
        )
        assertArrayEquals(
            byteArrayOf(0x01, 0x02, 0x00, 0x00, 0x00, 0x00, 0x00),
            PrintProtocolCommands.printStartB1Packet(totalPages = 0x0102).data
        )
        assertArrayEquals(
            byteArrayOf(0x00, 0x03, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00),
            PrintProtocolCommands.printStartB1ProPacket(totalPages = 3).data
        )
        assertEquals(NiimbotPacket(RequestCode.PAGE_START, byteArrayOf(0x01)), PrintControlCommands.pageStartPacket())
        assertArrayEquals(
            byteArrayOf(0x01, 0x2C, 0x02, 0x38, 0x00, 0x05),
            PrintProtocolCommands.setPageSizePacket(rows = 300, cols = 568, copies = 5).data
        )
        assertArrayEquals(
            byteArrayOf(0x00, 0x0C),
            PrintProtocolCommands.setQuantityPacket(copies = 12).data
        )
        assertEquals(NiimbotPacket(RequestCode.PAGE_END, byteArrayOf(0x01)), PrintControlCommands.pageEndPacket())
        assertEquals(
            NiimbotPacket(RequestCode.PRINT_STATUS, byteArrayOf(0x01)),
            PrintControlCommands.printStatusPacket()
        )
        assertEquals(NiimbotPacket(RequestCode.PRINT_END, byteArrayOf(0x01)), PrintControlCommands.printEndPacket())
        assertEquals(
            NiimbotPacket(RequestCode.PRINT_CLEAR, byteArrayOf(0x01)),
            PrintControlCommands.printClearPacket()
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `given density above 5 when building setDensityPacket then throws IllegalArgumentException`() {
        PrintProtocolCommands.setDensityPacket(6)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `given zero copies when building setPageSizePacket then throws IllegalArgumentException`() {
        PrintProtocolCommands.setPageSizePacket(rows = 240, cols = 384, copies = 0)
    }

    @Test
    fun `given print status request and 0xB3 or 0xAA response when parsed then matches niimbluelib`() {
        assertEquals(0xA3.toByte(), RequestCode.PRINT_STATUS)
        assertEquals(0xB3.toByte(), ResponseCode.PRINT_STATUS)
        assertEquals(0xDB.toByte(), ResponseCode.PRINT_ERROR)

        val statusB3 = PrintProtocolResponses.parsePrintStatus(
            NiimbotPacket(ResponseCode.PRINT_STATUS, byteArrayOf(0x00, 0x02, 80, 100))
        )
        val statusAlt = PrintProtocolResponses.parsePrintStatus(
            NiimbotPacket(ResponseCode.PRINT_STATUS_ALT, byteArrayOf(0x01, 0x01, 50, 25))
        )
        val truncated = PrintProtocolResponses.parsePrintStatus(
            NiimbotPacket(ResponseCode.PRINT_STATUS, byteArrayOf(0x00, 0x01, 50))
        )

        assertEquals(PrintStatusResponse(printedPages = 2, 80, 100), statusB3)
        assertEquals(PrintStatusResponse(printedPages = 257, 50, 25), statusAlt)
        assertNull(truncated)
    }

    @Test
    fun `given ack packet when parsed then validates expected code and non-zero payload`() {
        assertTrue(
            PrintProtocolResponses.parseAck(
                NiimbotPacket(ResponseCode.SET_DENSITY_ACK, byteArrayOf(0x01)),
                ResponseCode.SET_DENSITY_ACK
            ) == true
        )
        assertFalse(
            PrintProtocolResponses.parseAck(
                NiimbotPacket(ResponseCode.SET_DENSITY_ACK, byteArrayOf(0x00)),
                ResponseCode.SET_DENSITY_ACK
            ) == true
        )
        assertNull(
            PrintProtocolResponses.parseAck(
                NiimbotPacket(ResponseCode.PAGE_START_ACK, byteArrayOf(0x01)),
                ResponseCode.SET_DENSITY_ACK
            )
        )
    }
}
