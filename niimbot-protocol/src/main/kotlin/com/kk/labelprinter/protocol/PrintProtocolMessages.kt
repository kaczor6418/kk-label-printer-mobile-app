package com.kk.labelprinter.protocol

/** Factory builders for Niimbot CP-03 print-task request packets. */
object PrintProtocolCommands {
    const val MIN_DENSITY: Int = 1
    const val MAX_DENSITY: Int = 5
    const val MIN_UNSIGNED_COUNT: Int = 1
    const val MAX_UNSIGNED_SHORT: Int = 65_535

    private const val PRINT_START_B1_PAYLOAD_BYTES: Int = 7
    private const val PRINT_START_B1_PRO_PAYLOAD_BYTES: Int = 9
    private const val PRINT_START_COLOR_INDEX: Int = 6
    private const val PRINT_START_QUALITY_INDEX: Int = 7
    private const val PRINT_START_FLAG_INDEX: Int = 8
    private const val SET_PAGE_SIZE_PAYLOAD_BYTES: Int = 6
    private const val SET_QUANTITY_PAYLOAD_BYTES: Int = 2

    fun setDensityPacket(density: Int): NiimbotPacket {
        require(density in MIN_DENSITY..MAX_DENSITY) {
            "Density must be in $MIN_DENSITY..$MAX_DENSITY, got $density."
        }
        return NiimbotPacket(RequestCode.SET_DENSITY, byteArrayOf(density.toByte()))
    }

    fun setLabelTypePacket(paperType: LabelPaperType): NiimbotPacket =
        NiimbotPacket(RequestCode.SET_LABEL_TYPE, byteArrayOf(paperType.code.toByte()))

    /** Builds the 7-byte `PrintStart (0x01)` payload used by Niimbot B1 (and B1 Pro legacy fallback). */
    fun printStartB1Packet(totalPages: Int): NiimbotPacket {
        require(totalPages in MIN_UNSIGNED_COUNT..MAX_UNSIGNED_SHORT) {
            "totalPages must be in $MIN_UNSIGNED_COUNT..$MAX_UNSIGNED_SHORT, got $totalPages."
        }
        val payload = ByteArray(PRINT_START_B1_PAYLOAD_BYTES)
        writeUnsignedShortBigEndian(payload, offset = 0, value = totalPages)
        return NiimbotPacket(RequestCode.PRINT_START, payload)
    }

    /** Builds the 9-byte v5 `PrintStart (0x01)` payload used by Niimbot B1 Pro. */
    fun printStartB1ProPacket(
        totalPages: Int,
        pageColor: Byte = 0x00,
        quality: Byte = 0x00,
        flag: Byte = 0x00
    ): NiimbotPacket {
        require(totalPages in MIN_UNSIGNED_COUNT..MAX_UNSIGNED_SHORT) {
            "totalPages must be in $MIN_UNSIGNED_COUNT..$MAX_UNSIGNED_SHORT, got $totalPages."
        }
        val payload = ByteArray(PRINT_START_B1_PRO_PAYLOAD_BYTES)
        writeUnsignedShortBigEndian(payload, offset = 0, value = totalPages)
        payload[PRINT_START_COLOR_INDEX] = pageColor
        payload[PRINT_START_QUALITY_INDEX] = quality
        payload[PRINT_START_FLAG_INDEX] = flag
        return NiimbotPacket(RequestCode.PRINT_START, payload)
    }

    fun setPageSizePacket(rows: Int, cols: Int, copies: Int): NiimbotPacket {
        require(rows in MIN_UNSIGNED_COUNT..MAX_UNSIGNED_SHORT) {
            "rows must be in $MIN_UNSIGNED_COUNT..$MAX_UNSIGNED_SHORT, got $rows."
        }
        require(cols in MIN_UNSIGNED_COUNT..MAX_UNSIGNED_SHORT) {
            "cols must be in $MIN_UNSIGNED_COUNT..$MAX_UNSIGNED_SHORT, got $cols."
        }
        require(copies in MIN_UNSIGNED_COUNT..MAX_UNSIGNED_SHORT) {
            "copies must be in $MIN_UNSIGNED_COUNT..$MAX_UNSIGNED_SHORT, got $copies."
        }
        val payload = ByteArray(SET_PAGE_SIZE_PAYLOAD_BYTES)
        writeUnsignedShortBigEndian(payload, offset = 0, value = rows)
        writeUnsignedShortBigEndian(payload, offset = 2, value = cols)
        writeUnsignedShortBigEndian(payload, offset = 4, value = copies)
        return NiimbotPacket(RequestCode.SET_DIMENSION, payload)
    }

    fun setQuantityPacket(copies: Int): NiimbotPacket {
        require(copies in MIN_UNSIGNED_COUNT..MAX_UNSIGNED_SHORT) {
            "copies must be in $MIN_UNSIGNED_COUNT..$MAX_UNSIGNED_SHORT, got $copies."
        }
        val payload = ByteArray(SET_QUANTITY_PAYLOAD_BYTES)
        writeUnsignedShortBigEndian(payload, offset = 0, value = copies)
        return NiimbotPacket(RequestCode.SET_QUANTITY, payload)
    }
}

/** Factory builders for single-byte Niimbot print lifecycle and control commands. */
object PrintControlCommands {
    private const val SINGLE_ACTION_PAYLOAD_BYTE: Byte = 0x01

    fun pageStartPacket(): NiimbotPacket =
        NiimbotPacket(RequestCode.PAGE_START, byteArrayOf(SINGLE_ACTION_PAYLOAD_BYTE))

    fun pageEndPacket(): NiimbotPacket = NiimbotPacket(RequestCode.PAGE_END, byteArrayOf(SINGLE_ACTION_PAYLOAD_BYTE))

    fun printStatusPacket(): NiimbotPacket =
        NiimbotPacket(RequestCode.PRINT_STATUS, byteArrayOf(SINGLE_ACTION_PAYLOAD_BYTE))

    fun printEndPacket(): NiimbotPacket = NiimbotPacket(RequestCode.PRINT_END, byteArrayOf(SINGLE_ACTION_PAYLOAD_BYTE))

    fun printClearPacket(): NiimbotPacket =
        NiimbotPacket(RequestCode.PRINT_CLEAR, byteArrayOf(SINGLE_ACTION_PAYLOAD_BYTE))
}

/** Parsed progress payload returned by `PrintStatus (0xDB -> 0xDB / 0xAA)`. */
data class PrintStatusResponse(
    val printedPages: Int,
    val pagePrintProgressPercent: Int,
    val pageFeedProgressPercent: Int
)

/** Parsers for Niimbot CP-03 print-task response packets. */
object PrintProtocolResponses {
    private const val PRINT_STATUS_MIN_BYTES: Int = 4
    private const val PRINT_STATUS_PRINT_PROGRESS_INDEX: Int = 2
    private const val PRINT_STATUS_FEED_PROGRESS_INDEX: Int = 3

    /**
     * Parses a standard printer ACK packet matching [expectedCommand].
     * Returns `null` when the command does not match, `true` when `data[0] != 0`, otherwise `false`.
     */
    fun parseAck(packet: NiimbotPacket, expectedCommand: Byte): Boolean? {
        if (packet.command != expectedCommand) return null
        return packet.data.isNotEmpty() && packet.data[0] != 0.toByte()
    }

    /** Parses `PrintStatus (0xDB / 0xAA)` payload `[page_hi, page_lo, printProgress, feedProgress]`. */
    fun parsePrintStatus(packet: NiimbotPacket): PrintStatusResponse? {
        val isStatusResponse = packet.command == ResponseCode.PRINT_STATUS ||
            packet.command == ResponseCode.PRINT_STATUS_ALT
        return if (isStatusResponse && packet.data.size >= PRINT_STATUS_MIN_BYTES) {
            PrintStatusResponse(
                printedPages = readUnsignedShortBigEndian(packet.data, offset = 0),
                pagePrintProgressPercent = packet.data[PRINT_STATUS_PRINT_PROGRESS_INDEX].toInt() and
                    ProtocolConstants.UNSIGNED_BYTE_MASK,
                pageFeedProgressPercent = packet.data[PRINT_STATUS_FEED_PROGRESS_INDEX].toInt() and
                    ProtocolConstants.UNSIGNED_BYTE_MASK
            )
        } else {
            null
        }
    }
}
