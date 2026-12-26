package com.kk.labelprinter.protocol

/** Parsed acknowledgement for `Connect (0xC1 -> 0xC2)` with protocol version code (`0x01`/`0x02`/`0x03`). */
data class ConnectResponse(
    val connected: Boolean,
    val protocolVersionCode: Int = 0
)

/**
 * Parsed telemetry from `Heartbeat (0xDC -> 0xDD)`.
 * Fields are nullable because payload length varies across Niimbot firmware generations (10, 13, 19, 20 B).
 */
data class HeartbeatInfo(
    val closingState: Int?,
    val powerLevel: Int?,
    val paperState: Int?,
    val rfidReadState: Int?,
    val rawPayload: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is HeartbeatInfo) return false
        return closingState == other.closingState &&
            powerLevel == other.powerLevel &&
            paperState == other.paperState &&
            rfidReadState == other.rfidReadState &&
            rawPayload.contentEquals(other.rawPayload)
    }

    override fun hashCode(): Int {
        var result = closingState ?: 0
        result = 31 * result + (powerLevel ?: 0)
        result = 31 * result + (paperState ?: 0)
        result = 31 * result + (rfidReadState ?: 0)
        result = 31 * result + rawPayload.contentHashCode()
        return result
    }
}

/** Parsed response payload for `GetPrinterInfo (0x40 -> 0x40 + infoType)`. */
data class PrinterInfoResponse(
    val type: PrinterInfoType,
    val rawValue: ByteArray
) {
    /** Interprets the payload bytes as a big-endian unsigned integer (device type, firmware version, battery). */
    fun asUnsignedInt(): Int {
        var value = 0
        for (byte in rawValue) {
            value = (value shl ProtocolConstants.BYTE_SHIFT_BITS) or
                (byte.toInt() and ProtocolConstants.UNSIGNED_BYTE_MASK)
        }
        return value
    }

    fun asAsciiString(): String = String(rawValue, Charsets.US_ASCII)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PrinterInfoResponse) return false
        return type == other.type && rawValue.contentEquals(other.rawValue)
    }

    override fun hashCode(): Int = 31 * type.hashCode() + rawValue.contentHashCode()
}

/** Parsed RFID tag data returned by `RfidInfo (0x1A -> 0x1B)`. */
data class RfidTagInfo(
    val uuidHex: String,
    val barCode: String,
    val serialNumber: String,
    val totalLen: Int,
    val usedLen: Int,
    val paperTypeCode: Int
) {
    val remainingLabels: Int
        get() = (totalLen - usedLen).coerceAtLeast(0)

    val paperType: LabelPaperType?
        get() = LabelPaperType.fromCode(paperTypeCode)
}

/** Parsers for CP-02 Niimbot printer response packets. */
object ProtocolResponses {
    private const val CONNECT_REJECTED_CODE: Int = 0
    private const val RFID_UUID_LENGTH_BYTES: Int = 8
    private const val RFID_COUNT_FIELD_BYTES: Int = 2
    private const val RFID_PAPER_TYPE_BYTES: Int = 1

    private const val HEARTBEAT_LEN_10: Int = 10
    private const val HEARTBEAT_LEN_10_CLOSING_INDEX: Int = 8
    private const val HEARTBEAT_LEN_10_POWER_INDEX: Int = 9

    private const val HEARTBEAT_LEN_13: Int = 13
    private const val HEARTBEAT_LEN_13_CLOSING_INDEX: Int = 9
    private const val HEARTBEAT_LEN_13_POWER_INDEX: Int = 10
    private const val HEARTBEAT_LEN_13_PAPER_INDEX: Int = 11
    private const val HEARTBEAT_LEN_13_RFID_INDEX: Int = 12

    private const val HEARTBEAT_LEN_19: Int = 19
    private const val HEARTBEAT_LEN_19_CLOSING_INDEX: Int = 15
    private const val HEARTBEAT_LEN_19_POWER_INDEX: Int = 16
    private const val HEARTBEAT_LEN_19_PAPER_INDEX: Int = 17
    private const val HEARTBEAT_LEN_19_RFID_INDEX: Int = 18

    private const val HEARTBEAT_LEN_20: Int = 20
    private const val HEARTBEAT_LEN_20_CLOSING_INDEX: Int = 15
    private const val HEARTBEAT_LEN_20_POWER_INDEX: Int = 16
    private const val HEARTBEAT_LEN_20_PAPER_INDEX: Int = 18
    private const val HEARTBEAT_LEN_20_RFID_INDEX: Int = 19

    private val HEX_CHARS: CharArray = "0123456789ABCDEF".toCharArray()
    private const val HIGH_NIBBLE_SHIFT: Int = 4
    private const val LOW_NIBBLE_MASK: Int = 0x0F

    fun parseConnect(packet: NiimbotPacket): ConnectResponse? {
        if (packet.command != ResponseCode.CONNECT_ACK) return null
        val statusCode = packet.data.firstOrNull()?.let { it.toInt() and ProtocolConstants.UNSIGNED_BYTE_MASK }
            ?: CONNECT_REJECTED_CODE
        // Niimbot B1 / B1 Pro return 0x01 (v0), 0x02 (ConnectedNew), or 0x03 (ConnectedV3); 0x00 means rejected.
        return ConnectResponse(connected = statusCode != CONNECT_REJECTED_CODE, protocolVersionCode = statusCode)
    }

    fun parseHeartbeat(packet: NiimbotPacket): HeartbeatInfo? {
        if (packet.command != ResponseCode.HEARTBEAT) return null
        val data = packet.data
        return when (data.size) {
            HEARTBEAT_LEN_10 -> HeartbeatInfo(
                closingState = data.unsignedByteAt(HEARTBEAT_LEN_10_CLOSING_INDEX),
                powerLevel = data.unsignedByteAt(HEARTBEAT_LEN_10_POWER_INDEX),
                paperState = null,
                rfidReadState = null,
                rawPayload = data.copyOf()
            )
            HEARTBEAT_LEN_13 -> HeartbeatInfo(
                closingState = data.unsignedByteAt(HEARTBEAT_LEN_13_CLOSING_INDEX),
                powerLevel = data.unsignedByteAt(HEARTBEAT_LEN_13_POWER_INDEX),
                paperState = data.unsignedByteAt(HEARTBEAT_LEN_13_PAPER_INDEX),
                rfidReadState = data.unsignedByteAt(HEARTBEAT_LEN_13_RFID_INDEX),
                rawPayload = data.copyOf()
            )
            HEARTBEAT_LEN_19 -> HeartbeatInfo(
                closingState = data.unsignedByteAt(HEARTBEAT_LEN_19_CLOSING_INDEX),
                powerLevel = data.unsignedByteAt(HEARTBEAT_LEN_19_POWER_INDEX),
                paperState = data.unsignedByteAt(HEARTBEAT_LEN_19_PAPER_INDEX),
                rfidReadState = data.unsignedByteAt(HEARTBEAT_LEN_19_RFID_INDEX),
                rawPayload = data.copyOf()
            )
            HEARTBEAT_LEN_20 -> HeartbeatInfo(
                closingState = data.unsignedByteAt(HEARTBEAT_LEN_20_CLOSING_INDEX),
                powerLevel = data.unsignedByteAt(HEARTBEAT_LEN_20_POWER_INDEX),
                paperState = data.unsignedByteAt(HEARTBEAT_LEN_20_PAPER_INDEX),
                rfidReadState = data.unsignedByteAt(HEARTBEAT_LEN_20_RFID_INDEX),
                rawPayload = data.copyOf()
            )
            else -> HeartbeatInfo(
                closingState = null,
                powerLevel = null,
                paperState = null,
                rfidReadState = null,
                rawPayload = data.copyOf()
            )
        }
    }

    fun parsePrinterInfo(packet: NiimbotPacket): PrinterInfoResponse? {
        val infoType = PrinterInfoType.fromResponseCode(packet.command) ?: return null
        return PrinterInfoResponse(type = infoType, rawValue = packet.data.copyOf())
    }

    /**
     * Parses `RfidInfo (0x1B)` payload:
     * `UUID (8 B), barCode (len + ASCII), serial (len + ASCII), totalLen (2 B), usedLen (2 B), paperType (1 B)`.
     * Returns `null` when no tag is present (`data[0] == 0` / all-zero UUID) or payload is truncated.
     */
    fun parseRfidTag(packet: NiimbotPacket): RfidTagInfo? {
        val data = packet.data
        val isValidTagHeader = packet.command == ResponseCode.RFID_INFO &&
            data.size >= RFID_UUID_LENGTH_BYTES &&
            !hasEmptyUuid(data)
        return if (isValidTagHeader) {
            decodeRfidTagFields(data)
        } else {
            null
        }
    }

    private fun decodeRfidTagFields(data: ByteArray): RfidTagInfo? =
        readLengthPrefixedAscii(data, RFID_UUID_LENGTH_BYTES)?.let { barCode ->
            val serialOffset = RFID_UUID_LENGTH_BYTES + 1 + barCode.length
            readLengthPrefixedAscii(data, serialOffset)?.let { serial ->
                val footerOffset = serialOffset + 1 + serial.length
                val remainingRequiredBytes = RFID_COUNT_FIELD_BYTES + RFID_COUNT_FIELD_BYTES + RFID_PAPER_TYPE_BYTES
                if (footerOffset + remainingRequiredBytes <= data.size) {
                    RfidTagInfo(
                        uuidHex = toHexString(data, RFID_UUID_LENGTH_BYTES),
                        barCode = barCode,
                        serialNumber = serial,
                        totalLen = data.unsignedShortBigEndianAt(footerOffset),
                        usedLen = data.unsignedShortBigEndianAt(footerOffset + RFID_COUNT_FIELD_BYTES),
                        paperTypeCode = data.unsignedByteAt(footerOffset + RFID_COUNT_FIELD_BYTES * 2)
                    )
                } else {
                    null
                }
            }
        }

    private fun hasEmptyUuid(data: ByteArray): Boolean {
        for (index in 0 until RFID_UUID_LENGTH_BYTES) {
            if (data[index] != 0.toByte()) return false
        }
        return true
    }

    private fun readLengthPrefixedAscii(data: ByteArray, lengthOffset: Int): String? {
        val hasLengthByte = lengthOffset < data.size
        val length = if (hasLengthByte) data.unsignedByteAt(lengthOffset) else 0
        val contentStart = lengthOffset + 1
        return if (hasLengthByte && contentStart + length <= data.size) {
            String(data, contentStart, length, Charsets.US_ASCII)
        } else {
            null
        }
    }

    private fun ByteArray.unsignedByteAt(index: Int): Int = this[index].toInt() and ProtocolConstants.UNSIGNED_BYTE_MASK

    private fun ByteArray.unsignedShortBigEndianAt(index: Int): Int =
        (unsignedByteAt(index) shl ProtocolConstants.BYTE_SHIFT_BITS) or unsignedByteAt(index + 1)

    private fun toHexString(bytes: ByteArray, length: Int): String {
        val chars = CharArray(length * 2)
        for (index in 0 until length) {
            val unsigned = bytes[index].toInt() and ProtocolConstants.UNSIGNED_BYTE_MASK
            chars[index * 2] = HEX_CHARS[unsigned ushr HIGH_NIBBLE_SHIFT]
            chars[index * 2 + 1] = HEX_CHARS[unsigned and LOW_NIBBLE_MASK]
        }
        return String(chars)
    }
}
