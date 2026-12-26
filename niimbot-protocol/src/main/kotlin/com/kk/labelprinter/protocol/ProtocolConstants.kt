package com.kk.labelprinter.protocol

/** Framing constants and byte-level defaults for the Niimbot binary protocol. */
object ProtocolConstants {
    const val FRAME_HEADER_BYTE: Byte = 0x55
    const val FRAME_FOOTER_BYTE: Byte = 0xAA.toByte()
    const val CONNECT_PREFIX_BYTE: Byte = 0x03

    const val HEADER_LENGTH_BYTES: Int = 2
    const val COMMAND_INDEX: Int = 2
    const val LENGTH_INDEX: Int = 3
    const val DATA_START_INDEX: Int = 4
    const val FOOTER_LENGTH_BYTES: Int = 2
    const val CHECKSUM_LENGTH_BYTES: Int = 1

    /** Total non-payload bytes: header (2) + cmd (1) + len (1) + checksum (1) + footer (2). */
    const val FRAME_OVERHEAD_BYTES: Int =
        HEADER_LENGTH_BYTES + 1 + 1 + CHECKSUM_LENGTH_BYTES + FOOTER_LENGTH_BYTES

    const val MAX_PAYLOAD_LENGTH_BYTES: Int = 255
    const val UNSIGNED_BYTE_MASK: Int = 0xFF
    const val BYTE_SHIFT_BITS: Int = 8
    const val DEFAULT_STREAM_BUFFER_BYTES: Int = 4_096

    const val RFID_TIMEOUT_MS: Long = 2_500L
    const val RFID_RETRY_DELAY_MS: Long = 400L

    const val CONNECT_PAYLOAD_BYTE: Byte = 0x01
    const val HEARTBEAT_PAYLOAD_BYTE: Byte = 0x01
    const val HEARTBEAT_V3_PAYLOAD_BYTE: Byte = 0x04
    const val PRINTER_STATUS_PAYLOAD_BYTE: Byte = 0x01
    const val RFID_REQUEST_PAYLOAD_BYTE: Byte = 0x01
    const val CONNECT_EXTENDED_PROTOCOL_MIN_CODE: Int = 2
    const val POST_CONNECT_INIT_TIMEOUT_MS: Long = 500L
}

/** Command codes sent from host to Niimbot printer (`niimbluelib`). */
object RequestCode {
    const val PRINT_START: Byte = 0x01
    const val PAGE_START: Byte = 0x03
    const val SET_DIMENSION: Byte = 0x13
    const val SET_QUANTITY: Byte = 0x15
    const val RFID_INFO: Byte = 0x1A
    const val SET_DENSITY: Byte = 0x21
    const val SET_LABEL_TYPE: Byte = 0x23
    const val GET_INFO: Byte = 0x40
    const val PRINT_BITMAP_ROW_INDEXED: Byte = 0x83.toByte()
    const val PRINT_EMPTY_ROW: Byte = 0x84.toByte()
    const val PRINT_BITMAP_ROW: Byte = 0x85.toByte()
    const val PRINT_STATUS: Byte = 0xA3.toByte()
    const val PRINTER_STATUS_DATA: Byte = 0xA5.toByte()
    const val CONNECT: Byte = 0xC1.toByte()
    const val PRINT_CLEAR: Byte = 0xDA.toByte()
    const val HEARTBEAT: Byte = 0xDC.toByte()
    const val PAGE_END: Byte = 0xE3.toByte()
    const val PRINT_END: Byte = 0xF3.toByte()
}

/** Response codes returned from Niimbot printer to host (`niimbluelib`). */
object ResponseCode {
    const val PRINT_START_ACK: Byte = 0x02
    const val PAGE_START_ACK: Byte = 0x04
    const val SET_DIMENSION_ACK: Byte = 0x14
    const val RFID_INFO: Byte = 0x1B
    const val SET_DENSITY_ACK: Byte = 0x31
    const val SET_LABEL_TYPE_ACK: Byte = 0x33
    const val GET_INFO_BASE: Byte = 0x40
    const val PRINT_STATUS_ALT: Byte = 0xAA.toByte()
    const val PRINT_STATUS: Byte = 0xB3.toByte()
    const val PRINTER_STATUS_DATA_ACK: Byte = 0xB5.toByte()
    const val CONNECT_ACK: Byte = 0xC2.toByte()
    const val PRINT_CLEAR_ACK: Byte = 0xD0.toByte()
    const val HEARTBEAT_V3_ACK: Byte = 0xD9.toByte()
    const val PRINT_ERROR: Byte = 0xDB.toByte()
    const val HEARTBEAT: Byte = 0xDD.toByte()
    const val PAGE_END_ACK: Byte = 0xE4.toByte()
    const val PRINT_END_ACK: Byte = 0xF4.toByte()
}

/** Subcommand identifiers for `RequestCode.GET_INFO` (`0x40`). */
enum class PrinterInfoType(val code: Byte) {
    DEVICE_TYPE(0x08),
    SOFTWARE_VERSION(0x09),
    BATTERY_LEVEL(0x0A),
    SERIAL_NUMBER(0x0B)
    ;

    val expectedResponseCode: Byte
        get() = (ResponseCode.GET_INFO_BASE.toInt() + code.toInt()).toByte()

    companion object {
        fun fromResponseCode(responseCode: Byte): PrinterInfoType? =
            entries.firstOrNull { it.expectedResponseCode == responseCode }
    }
}

/** Label media types reported in `RfidInfo` (`0x1B`) and accepted by `SetLabelType` (`0x23`). */
enum class LabelPaperType(val code: Int) {
    GAP(1),
    BLACK_MARK(2),
    CONTINUOUS(3),
    TRANSPARENT(5)
    ;

    companion object {
        fun fromCode(code: Int): LabelPaperType? = entries.firstOrNull { it.code == code }
    }
}
