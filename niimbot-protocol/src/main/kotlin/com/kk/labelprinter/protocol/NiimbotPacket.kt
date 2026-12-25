package com.kk.labelprinter.protocol

/** Binary frame for Niimbot communication: `0x55 0x55 CMD LEN DATA... XOR 0xAA 0xAA`. */
data class NiimbotPacket(
    val command: Byte,
    val data: ByteArray = ByteArray(0)
) {
    init {
        require(data.size <= ProtocolConstants.MAX_PAYLOAD_LENGTH_BYTES) {
            "Payload length ${data.size} exceeds max ${ProtocolConstants.MAX_PAYLOAD_LENGTH_BYTES} bytes."
        }
    }

    /** Encodes this packet into a wire frame with header, length, XOR checksum, and footer. */
    fun toBytes(): ByteArray {
        val frameLengthBytes = ProtocolConstants.FRAME_OVERHEAD_BYTES + data.size
        val frame = ByteArray(frameLengthBytes)
        frame[0] = ProtocolConstants.FRAME_HEADER_BYTE
        frame[1] = ProtocolConstants.FRAME_HEADER_BYTE
        frame[ProtocolConstants.COMMAND_INDEX] = command
        frame[ProtocolConstants.LENGTH_INDEX] = data.size.toByte()
        data.copyInto(destination = frame, destinationOffset = ProtocolConstants.DATA_START_INDEX)
        val checksumIndex = ProtocolConstants.DATA_START_INDEX + data.size
        frame[checksumIndex] = computeXorChecksum(command, data)
        frame[checksumIndex + 1] = ProtocolConstants.FRAME_FOOTER_BYTE
        frame[checksumIndex + 2] = ProtocolConstants.FRAME_FOOTER_BYTE
        return frame
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is NiimbotPacket) return false
        return command == other.command && data.contentEquals(other.data)
    }

    override fun hashCode(): Int {
        var result = command.toInt()
        result = 31 * result + data.contentHashCode()
        return result
    }

    override fun toString(): String {
        val commandHex = (command.toInt() and ProtocolConstants.UNSIGNED_BYTE_MASK)
            .toString(HEX_RADIX)
            .uppercase()
            .padStart(2, '0')
        return "NiimbotPacket(command=0x$commandHex, dataSizeBytes=${data.size})"
    }

    companion object {
        private const val HEX_RADIX: Int = 16

        /** Computes 8-bit XOR checksum over `CMD`, `LEN`, and all payload bytes. */
        fun computeXorChecksum(command: Byte, data: ByteArray, dataOffset: Int = 0, dataLength: Int = data.size): Byte {
            var checksum = (command.toInt() and ProtocolConstants.UNSIGNED_BYTE_MASK) xor
                (dataLength and ProtocolConstants.UNSIGNED_BYTE_MASK)
            for (index in dataOffset until dataOffset + dataLength) {
                checksum = checksum xor (data[index].toInt() and ProtocolConstants.UNSIGNED_BYTE_MASK)
            }
            return checksum.toByte()
        }

        /** Decodes a single exact frame, returning `null` if framing, length, or XOR checksum is invalid. */
        fun fromBytes(rawFrame: ByteArray): NiimbotPacket? {
            if (!isCompleteFrame(rawFrame)) return null
            val payloadLengthBytes = rawFrame[ProtocolConstants.LENGTH_INDEX].toInt() and
                ProtocolConstants.UNSIGNED_BYTE_MASK
            val command = rawFrame[ProtocolConstants.COMMAND_INDEX]
            val payloadEndIndex = ProtocolConstants.DATA_START_INDEX + payloadLengthBytes
            val expectedChecksum = computeXorChecksum(
                command = command,
                data = rawFrame,
                dataOffset = ProtocolConstants.DATA_START_INDEX,
                dataLength = payloadLengthBytes
            )
            return if (rawFrame[payloadEndIndex] == expectedChecksum) {
                NiimbotPacket(
                    command = command,
                    data = rawFrame.copyOfRange(ProtocolConstants.DATA_START_INDEX, payloadEndIndex)
                )
            } else {
                null
            }
        }

        private fun isCompleteFrame(rawFrame: ByteArray): Boolean {
            if (rawFrame.size < ProtocolConstants.FRAME_OVERHEAD_BYTES) return false
            val payloadLengthBytes = rawFrame[ProtocolConstants.LENGTH_INDEX].toInt() and
                ProtocolConstants.UNSIGNED_BYTE_MASK
            return hasValidMarkers(rawFrame, offset = 0, frameLengthBytes = rawFrame.size) &&
                ProtocolConstants.FRAME_OVERHEAD_BYTES + payloadLengthBytes == rawFrame.size
        }

        internal fun hasValidMarkers(buffer: ByteArray, offset: Int, frameLengthBytes: Int): Boolean {
            val endOffset = offset + frameLengthBytes
            return buffer[offset] == ProtocolConstants.FRAME_HEADER_BYTE &&
                buffer[offset + 1] == ProtocolConstants.FRAME_HEADER_BYTE &&
                buffer[endOffset - 2] == ProtocolConstants.FRAME_FOOTER_BYTE &&
                buffer[endOffset - 1] == ProtocolConstants.FRAME_FOOTER_BYTE
        }
    }
}
