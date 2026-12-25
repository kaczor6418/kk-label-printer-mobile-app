package com.kk.labelprinter.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PacketStreamParserTest {
    @Test
    fun `given frame split across single byte chunks when fed then emits packet on final byte`() {
        val parser = PacketStreamParser()
        val expected = NiimbotPacket(ResponseCode.CONNECT_ACK, byteArrayOf(0x01))
        val raw = expected.toBytes()
        val emitted = mutableListOf<NiimbotPacket>()

        for (index in raw.indices) {
            val result = parser.feed(byteArrayOf(raw[index]))
            if (index < raw.lastIndex) {
                assertTrue(result.isEmpty())
            }
            emitted.addAll(result)
        }

        assertEquals(listOf(expected), emitted)
    }

    @Test
    fun `given split header bytes across chunks when fed then reassembles valid packet`() {
        val parser = PacketStreamParser()
        val expected = NiimbotPacket(ResponseCode.SET_DENSITY_ACK, byteArrayOf(0x01))
        val raw = expected.toBytes()

        assertTrue(parser.feed(byteArrayOf(0x03, 0x55)).isEmpty())
        val emitted = parser.feed(raw.copyOfRange(1, raw.size))

        assertEquals(listOf(expected), emitted)
    }

    @Test
    fun `given multiple back to back frames in single chunk when fed then returns all in order`() {
        val parser = PacketStreamParser()
        val first = NiimbotPacket(ResponseCode.CONNECT_ACK, byteArrayOf(0x01))
        val second = NiimbotPacket(ResponseCode.SET_LABEL_TYPE_ACK, byteArrayOf(0x01))
        val combined = first.toBytes() + second.toBytes()

        assertEquals(listOf(first, second), parser.feed(combined))
    }

    @Test
    fun `given corrupted xor frame followed by valid frame when fed then drops corrupt and emits valid`() {
        val parser = PacketStreamParser()
        val valid = NiimbotPacket(ResponseCode.CONNECT_ACK, byteArrayOf(0x01))
        val corrupt = NiimbotPacket(ResponseCode.HEARTBEAT, byteArrayOf(0x01, 0x02)).toBytes()
        corrupt[corrupt.size - 3] = (corrupt[corrupt.size - 3].toInt() xor 0x01).toByte()

        val stream = byteArrayOf(0x00, 0xFF.toByte()) + corrupt + valid.toBytes()

        assertEquals(listOf(valid), parser.feed(stream))
    }

    @Test
    fun `given false header bytes inside corrupted frame when fed then resyncs to embedded valid frame`() {
        val parser = PacketStreamParser()
        val embedded = NiimbotPacket(ResponseCode.CONNECT_ACK, byteArrayOf(0x01))
        val stream = byteArrayOf(0x55, 0x55, 0x10, 0x02) + embedded.toBytes()

        assertEquals(listOf(embedded), parser.feed(stream))
    }

    @Test
    fun `given buffered partial frame when reset called then subsequent valid frame parses cleanly`() {
        val parser = PacketStreamParser()
        val valid = NiimbotPacket(ResponseCode.CONNECT_ACK, byteArrayOf(0x01))
        val partial = NiimbotPacket(ResponseCode.HEARTBEAT, byteArrayOf(0x01, 0x02)).toBytes().copyOfRange(0, 5)

        assertTrue(parser.feed(partial).isEmpty())
        parser.reset()

        assertEquals(listOf(valid), parser.feed(valid.toBytes()))
    }

    @Test
    fun `given oversized garbage stream followed by valid frame when fed then stays bounded and parses valid`() {
        val parser = PacketStreamParser()
        val garbage = ByteArray(5_000) { 0x12 }
        val valid = NiimbotPacket(ResponseCode.CONNECT_ACK, byteArrayOf(0x01))

        assertTrue(parser.feed(garbage).isEmpty())
        assertEquals(listOf(valid), parser.feed(valid.toBytes()))
    }
}
