package com.kk.labelprinter.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NiimbotPacketTest {
    @Test
    fun `given connect command when encoded then produces expected framed bytes with xor checksum`() {
        val packet = NiimbotPacket(
            command = RequestCode.CONNECT,
            data = byteArrayOf(0x01)
        )

        val expected = byteArrayOf(
            0x55,
            0x55,
            0xC1.toByte(),
            0x01,
            0x01,
            0xC1.toByte(),
            0xAA.toByte(),
            0xAA.toByte()
        )
        assertArrayEquals(expected, packet.toBytes())
    }

    @Test
    fun `given empty payload when encoded then xor checksum equals command byte`() {
        val packet = NiimbotPacket(command = RequestCode.PAGE_START)

        val expected = byteArrayOf(
            0x55,
            0x55,
            0x03,
            0x00,
            0x03,
            0xAA.toByte(),
            0xAA.toByte()
        )
        assertArrayEquals(expected, packet.toBytes())
        assertEquals(0x03.toByte(), NiimbotPacket.computeXorChecksum(0x03, ByteArray(0)))
    }

    @Test
    fun `given multi byte payload when encoded and decoded then round trips identically`() {
        val payload = byteArrayOf(0x01, 0x02, 0x7F, 0x80.toByte(), 0xFF.toByte())
        val original = NiimbotPacket(command = RequestCode.SET_DIMENSION, data = payload)

        val encoded = original.toBytes()
        val decoded = NiimbotPacket.fromBytes(encoded)

        assertEquals(original, decoded)
        assertEquals(original.hashCode(), decoded.hashCode())
    }

    @Test
    fun `given max payload length 255 bytes when encoded and decoded then succeeds`() {
        val payload = ByteArray(255) { index -> index.toByte() }
        val packet = NiimbotPacket(command = RequestCode.PRINT_BITMAP_ROW, data = payload)

        val encoded = packet.toBytes()
        assertEquals(262, encoded.size)
        assertEquals(0xFF.toByte(), encoded[3])
        assertEquals(packet, NiimbotPacket.fromBytes(encoded))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `given payload exceeding 255 bytes when constructed then throws illegal argument exception`() {
        NiimbotPacket(command = RequestCode.PRINT_BITMAP_ROW, data = ByteArray(256))
    }

    @Test
    fun `given mutated checksum byte when decoded then returns null`() {
        val bytes = NiimbotPacket(RequestCode.HEARTBEAT, byteArrayOf(0x01)).toBytes()
        bytes[bytes.size - 3] = (bytes[bytes.size - 3].toInt() xor 0xFF).toByte()

        assertNull(NiimbotPacket.fromBytes(bytes))
    }

    @Test
    fun `given invalid header footer or length when decoded then returns null`() {
        val valid = NiimbotPacket(RequestCode.CONNECT, byteArrayOf(0x01)).toBytes()

        val badHeader = valid.copyOf().also { it[0] = 0x54 }
        val badFooter = valid.copyOf().also { it[it.lastIndex] = 0xAB.toByte() }
        val badLength = valid.copyOf().also { it[3] = 0x02 }
        val tooShort = byteArrayOf(0x55, 0x55, 0x01, 0x00, 0xAA.toByte(), 0xAA.toByte())

        assertNull(NiimbotPacket.fromBytes(badHeader))
        assertNull(NiimbotPacket.fromBytes(badFooter))
        assertNull(NiimbotPacket.fromBytes(badLength))
        assertNull(NiimbotPacket.fromBytes(tooShort))
    }

    @Test
    fun `given two packets with different payloads when compared then equals and toString behave correctly`() {
        val first = NiimbotPacket(RequestCode.CONNECT, byteArrayOf(0x01))
        val second = NiimbotPacket(RequestCode.CONNECT, byteArrayOf(0x02))

        assertNotEquals(first, second)
        assertTrue(first.toString().contains("C1"))
    }
}
