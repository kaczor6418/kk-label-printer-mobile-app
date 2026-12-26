package com.kk.labelprinter.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ProtocolCommandsAndResponsesTest {
    @Test
    fun `given connect request when encoded with wake prefix then prepends 0x03 byte`() {
        val expected = byteArrayOf(
            0x03,
            0x55,
            0x55,
            0xC1.toByte(),
            0x01,
            0x01,
            0xC1.toByte(),
            0xAA.toByte(),
            0xAA.toByte()
        )

        assertArrayEquals(expected, ProtocolCommands.connectFrameWithWakePrefix())
        assertEquals(
            NiimbotPacket(RequestCode.CONNECT, byteArrayOf(0x01)),
            ProtocolCommands.connectPacket()
        )
    }

    @Test
    fun `given connect response packet when parsed then accepts v0 v1 and v3 status codes and rejects zero`() {
        val connectedV0 = NiimbotPacket(ResponseCode.CONNECT_ACK, byteArrayOf(0x01))
        val connectedNew = NiimbotPacket(ResponseCode.CONNECT_ACK, byteArrayOf(0x02))
        val connectedV3 = NiimbotPacket(ResponseCode.CONNECT_ACK, byteArrayOf(0x03))
        val rejectedPacket = NiimbotPacket(ResponseCode.CONNECT_ACK, byteArrayOf(0x00))
        val emptyPacket = NiimbotPacket(ResponseCode.CONNECT_ACK, ByteArray(0))
        val wrongCommand = NiimbotPacket(ResponseCode.HEARTBEAT, byteArrayOf(0x01))

        assertEquals(
            ConnectResponse(connected = true, protocolVersionCode = 1),
            ProtocolResponses.parseConnect(connectedV0)
        )
        assertEquals(
            ConnectResponse(connected = true, protocolVersionCode = 2),
            ProtocolResponses.parseConnect(connectedNew)
        )
        assertEquals(
            ConnectResponse(connected = true, protocolVersionCode = 3),
            ProtocolResponses.parseConnect(connectedV3)
        )
        assertFalse(ProtocolResponses.parseConnect(rejectedPacket)?.connected == true)
        assertFalse(ProtocolResponses.parseConnect(emptyPacket)?.connected == true)
        assertNull(ProtocolResponses.parseConnect(wrongCommand))
    }

    @Test
    fun `given heartbeat request when built then uses command 0xDC and payload 0x01`() {
        val packet = ProtocolCommands.heartbeatPacket()
        assertEquals(RequestCode.HEARTBEAT, packet.command)
        assertArrayEquals(byteArrayOf(0x01), packet.data)
    }

    @Test
    fun `given heartbeat 10 13 19 and 20 byte responses when parsed then extracts status fields`() {
        val payload10 = ByteArray(10).also {
            it[8] = 0x01
            it[9] = 0x04
        }
        val info10 = ProtocolResponses.parseHeartbeat(NiimbotPacket(ResponseCode.HEARTBEAT, payload10))
        assertEquals(1, info10?.closingState)
        assertEquals(4, info10?.powerLevel)
        assertNull(info10?.paperState)
        assertNull(info10?.rfidReadState)

        val payload13 = ByteArray(13).also {
            it[9] = 0x00
            it[10] = 0x03
            it[11] = 0x01
            it[12] = 0x02
        }
        val info13 = ProtocolResponses.parseHeartbeat(NiimbotPacket(ResponseCode.HEARTBEAT, payload13))
        assertEquals(0, info13?.closingState)
        assertEquals(3, info13?.powerLevel)
        assertEquals(1, info13?.paperState)
        assertEquals(2, info13?.rfidReadState)

        val payload19 = ByteArray(19).also {
            it[15] = 0x01
            it[16] = 0x02
            it[17] = 0x00
            it[18] = 0x01
        }
        val info19 = ProtocolResponses.parseHeartbeat(NiimbotPacket(ResponseCode.HEARTBEAT, payload19))
        assertEquals(1, info19?.closingState)
        assertEquals(2, info19?.powerLevel)
        assertEquals(0, info19?.paperState)
        assertEquals(1, info19?.rfidReadState)

        val payload20 = ByteArray(20).also {
            it[15] = 0x00
            it[16] = 0x04
            it[18] = 0x00
            it[19] = 0x01
        }
        val info20 = ProtocolResponses.parseHeartbeat(NiimbotPacket(ResponseCode.HEARTBEAT, payload20))
        assertEquals(0, info20?.closingState)
        assertEquals(4, info20?.powerLevel)
        assertEquals(0, info20?.paperState)
        assertEquals(1, info20?.rfidReadState)
    }

    @Test
    fun `given wrong command or short heartbeat payload when parsed then returns expected result`() {
        val wrongCmd = NiimbotPacket(ResponseCode.CONNECT_ACK, ByteArray(10))
        val shortPayload = NiimbotPacket(ResponseCode.HEARTBEAT, ByteArray(5))

        assertNull(ProtocolResponses.parseHeartbeat(wrongCmd))
        val parsedShort = ProtocolResponses.parseHeartbeat(shortPayload)
        assertNotNull(parsedShort)
        assertNull(parsedShort?.closingState)
        assertNull(parsedShort?.paperState)
    }

    @Test
    fun `given printer info commands and responses when parsed then handles all four info types`() {
        assertEquals(
            NiimbotPacket(RequestCode.GET_INFO, byteArrayOf(0x08)),
            ProtocolCommands.getPrinterInfoPacket(PrinterInfoType.DEVICE_TYPE)
        )
        assertEquals(0x48.toByte(), PrinterInfoType.DEVICE_TYPE.expectedResponseCode)
        assertEquals(0x49.toByte(), PrinterInfoType.SOFTWARE_VERSION.expectedResponseCode)
        assertEquals(0x4A.toByte(), PrinterInfoType.BATTERY_LEVEL.expectedResponseCode)
        assertEquals(0x4B.toByte(), PrinterInfoType.SERIAL_NUMBER.expectedResponseCode)

        val deviceTypePacket = NiimbotPacket(0x48.toByte(), byteArrayOf(0x10, 0x01))
        val softVerPacket = NiimbotPacket(0x49.toByte(), byteArrayOf(0x05, 0x02))
        val batteryPacket = NiimbotPacket(0x4A.toByte(), byteArrayOf(0x04))
        val serialPacket = NiimbotPacket(0x4B.toByte(), "B1PRO12345".encodeToByteArray())

        val deviceType = ProtocolResponses.parsePrinterInfo(deviceTypePacket)
        assertEquals(PrinterInfoType.DEVICE_TYPE, deviceType?.type)
        assertEquals(4097, deviceType?.asUnsignedInt())

        val softVer = ProtocolResponses.parsePrinterInfo(softVerPacket)
        assertEquals(PrinterInfoType.SOFTWARE_VERSION, softVer?.type)
        assertEquals(0x0502, softVer?.asUnsignedInt())

        val battery = ProtocolResponses.parsePrinterInfo(batteryPacket)
        assertEquals(PrinterInfoType.BATTERY_LEVEL, battery?.type)
        assertEquals(4, battery?.asUnsignedInt())

        val serial = ProtocolResponses.parsePrinterInfo(serialPacket)
        assertEquals(PrinterInfoType.SERIAL_NUMBER, serial?.type)
        assertEquals("B1PRO12345", serial?.asAsciiString())
    }

    @Test
    fun `given device name or device type code when identified then distinguishes B1 and B1 Pro`() {
        assertEquals(PrinterModel.NIIMBOT_B1_PRO, PrinterModelDetector.identify("NIIMBOT B1 Pro-1234"))
        assertEquals(PrinterModel.NIIMBOT_B1_PRO, PrinterModelDetector.identify("B1_PRO_AB12"))
        assertEquals(PrinterModel.NIIMBOT_B1_PRO, PrinterModelDetector.identify("b1pro-xyz"))
        assertEquals(PrinterModel.NIIMBOT_B1_PRO, PrinterModelDetector.identify("Unknown", deviceTypeCode = 4097))

        assertEquals(PrinterModel.NIIMBOT_B1, PrinterModelDetector.identify("B1-J123456"))
        assertEquals(PrinterModel.NIIMBOT_B1, PrinterModelDetector.identify("B1-J123456", deviceTypeCode = 4096))
        assertEquals(PrinterModel.NIIMBOT_B1, PrinterModelDetector.identify(null, deviceTypeCode = null))
        assertEquals(203, PrinterModel.NIIMBOT_B1.dpi)
        assertEquals(384, PrinterModel.NIIMBOT_B1.printheadPixels)
        assertEquals(300, PrinterModel.NIIMBOT_B1_PRO.dpi)
        assertEquals(567, PrinterModel.NIIMBOT_B1_PRO.printheadPixels)
        assertEquals(72, PrinterModel.NIIMBOT_B1_PRO.bufferWidthBytes)
    }

    @Test
    fun `given valid rfid info packet when parsed then decodes all fields and remaining labels`() {
        val barCode = "T50*30-230".encodeToByteArray()
        val serial = "SN001234".encodeToByteArray()
        val uuid = byteArrayOf(0x01, 0x23, 0x45, 0x67, 0x89.toByte(), 0xAB.toByte(), 0xCD.toByte(), 0xEF.toByte())
        val payload = uuid +
            byteArrayOf(barCode.size.toByte()) + barCode +
            byteArrayOf(serial.size.toByte()) + serial +
            byteArrayOf(0x00, 0xE6.toByte()) + // totalLen = 230
            byteArrayOf(0x00, 0x1E) + // usedLen = 30
            byteArrayOf(0x01) // paperType = GAP

        val packet = NiimbotPacket(ResponseCode.RFID_INFO, payload)
        val tag = ProtocolResponses.parseRfidTag(packet)

        assertNotNull(tag)
        assertEquals("0123456789ABCDEF", tag?.uuidHex)
        assertEquals("T50*30-230", tag?.barCode)
        assertEquals("SN001234", tag?.serialNumber)
        assertEquals(230, tag?.totalLen)
        assertEquals(30, tag?.usedLen)
        assertEquals(200, tag?.remainingLabels)
        assertEquals(1, tag?.paperTypeCode)
        assertEquals(LabelPaperType.GAP, tag?.paperType)
    }

    @Test
    fun `given rfid usedLen exceeding totalLen when parsed then remainingLabels is clamped to zero`() {
        val barCode = "T50*30-10".encodeToByteArray()
        val serial = "S1".encodeToByteArray()
        val payload = byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08) +
            byteArrayOf(barCode.size.toByte()) + barCode +
            byteArrayOf(serial.size.toByte()) + serial +
            byteArrayOf(0x00, 0x0A, 0x00, 0x14, 0x05)

        val tag = ProtocolResponses.parseRfidTag(NiimbotPacket(ResponseCode.RFID_INFO, payload))

        assertEquals(0, tag?.remainingLabels)
        assertEquals(LabelPaperType.TRANSPARENT, tag?.paperType)
    }

    @Test
    fun `given missing zero uuid or truncated rfid packet when parsed then returns null`() {
        val noTag = NiimbotPacket(ResponseCode.RFID_INFO, byteArrayOf(0x00))
        val emptyPayload = NiimbotPacket(ResponseCode.RFID_INFO, ByteArray(0))
        val zeroUuid = NiimbotPacket(ResponseCode.RFID_INFO, ByteArray(8))
        val truncated = NiimbotPacket(
            ResponseCode.RFID_INFO,
            byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08, 0x0A)
        )
        val wrongCmd = NiimbotPacket(ResponseCode.HEARTBEAT, byteArrayOf(0x01))

        assertNull(ProtocolResponses.parseRfidTag(noTag))
        assertNull(ProtocolResponses.parseRfidTag(emptyPayload))
        assertNull(ProtocolResponses.parseRfidTag(zeroUuid))
        assertNull(ProtocolResponses.parseRfidTag(truncated))
        assertNull(ProtocolResponses.parseRfidTag(wrongCmd))
    }
}
