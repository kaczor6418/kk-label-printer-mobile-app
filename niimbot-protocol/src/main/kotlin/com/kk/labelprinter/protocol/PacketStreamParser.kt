package com.kk.labelprinter.protocol

/**
 * Stateful streaming frame parser that reassembles fragmented BLE MTU / USB chunks
 * into validated [NiimbotPacket] instances using a bounded primitive [ByteArray] buffer.
 *
 * Not thread-safe; callers must serialize [feed] and [reset] invocations.
 */
class PacketStreamParser(
    private val maxBufferBytes: Int = ProtocolConstants.DEFAULT_STREAM_BUFFER_BYTES
) {
    private var buffer: ByteArray = ByteArray(maxBufferBytes)
    private var bufferedBytes: Int = 0

    init {
        require(maxBufferBytes >= ProtocolConstants.FRAME_OVERHEAD_BYTES + ProtocolConstants.MAX_PAYLOAD_LENGTH_BYTES) {
            "maxBufferBytes ($maxBufferBytes) must fit at least one maximum-sized frame."
        }
    }

    /** Feeds an incoming raw chunk and returns every complete valid frame decoded so far. */
    fun feed(chunk: ByteArray): List<NiimbotPacket> {
        if (chunk.isEmpty()) return emptyList()
        appendBounded(chunk)

        val packets = mutableListOf<NiimbotPacket>()
        var readOffset = 0
        var waitingForMoreBytes = false
        while (readOffset < bufferedBytes && !waitingForMoreBytes) {
            val headerOffset = findHeaderOffset(fromOffset = readOffset)
            if (headerOffset < 0) {
                readOffset = keepPossibleTrailingHeaderByte()
                waitingForMoreBytes = true
            } else {
                val nextOffset = consumeAtHeader(headerOffset, packets)
                if (nextOffset < 0) {
                    readOffset = headerOffset
                    waitingForMoreBytes = true
                } else {
                    readOffset = nextOffset
                }
            }
        }
        compact(consumedBytes = readOffset)
        return packets
    }

    /** Clears any partial frame bytes retained in the internal buffer. */
    fun reset() {
        bufferedBytes = 0
    }

    private fun consumeAtHeader(headerOffset: Int, packets: MutableList<NiimbotPacket>): Int {
        val remainingBytes = bufferedBytes - headerOffset
        val frameLengthBytes = if (remainingBytes >= ProtocolConstants.FRAME_OVERHEAD_BYTES) {
            val payloadLengthBytes = buffer[headerOffset + ProtocolConstants.LENGTH_INDEX].toInt() and
                ProtocolConstants.UNSIGNED_BYTE_MASK
            ProtocolConstants.FRAME_OVERHEAD_BYTES + payloadLengthBytes
        } else {
            Int.MAX_VALUE
        }
        return if (remainingBytes < frameLengthBytes) {
            -1
        } else {
            val payloadLengthBytes = frameLengthBytes - ProtocolConstants.FRAME_OVERHEAD_BYTES
            val packet = tryDecodeAt(headerOffset, payloadLengthBytes, frameLengthBytes)
            if (packet != null) {
                packets.add(packet)
                headerOffset + frameLengthBytes
            } else {
                // Step by 1 byte so an embedded real 0x55 0x55 header is never skipped.
                headerOffset + 1
            }
        }
    }

    private fun appendBounded(chunk: ByteArray) {
        if (chunk.size >= maxBufferBytes) {
            chunk.copyInto(
                destination = buffer,
                destinationOffset = 0,
                startIndex = chunk.size - maxBufferBytes,
                endIndex = chunk.size
            )
            bufferedBytes = maxBufferBytes
            return
        }
        val overflowBytes = bufferedBytes + chunk.size - maxBufferBytes
        if (overflowBytes > 0) {
            compact(consumedBytes = overflowBytes)
        }
        chunk.copyInto(destination = buffer, destinationOffset = bufferedBytes)
        bufferedBytes += chunk.size
    }

    private fun findHeaderOffset(fromOffset: Int): Int {
        for (index in fromOffset until bufferedBytes - 1) {
            if (buffer[index] == ProtocolConstants.FRAME_HEADER_BYTE &&
                buffer[index + 1] == ProtocolConstants.FRAME_HEADER_BYTE
            ) {
                return index
            }
        }
        return -1
    }

    private fun keepPossibleTrailingHeaderByte(): Int =
        if (bufferedBytes > 0 && buffer[bufferedBytes - 1] == ProtocolConstants.FRAME_HEADER_BYTE) {
            bufferedBytes - 1
        } else {
            bufferedBytes
        }

    private fun tryDecodeAt(offset: Int, payloadLengthBytes: Int, frameLengthBytes: Int): NiimbotPacket? {
        val command = buffer[offset + ProtocolConstants.COMMAND_INDEX]
        val dataStart = offset + ProtocolConstants.DATA_START_INDEX
        val checksumIndex = dataStart + payloadLengthBytes
        val markersValid = NiimbotPacket.hasValidMarkers(buffer, offset, frameLengthBytes)
        val expectedChecksum = if (markersValid) {
            NiimbotPacket.computeXorChecksum(
                command = command,
                data = buffer,
                dataOffset = dataStart,
                dataLength = payloadLengthBytes
            )
        } else {
            0
        }
        return if (markersValid && buffer[checksumIndex] == expectedChecksum) {
            NiimbotPacket(
                command = command,
                data = buffer.copyOfRange(dataStart, checksumIndex)
            )
        } else {
            null
        }
    }

    private fun compact(consumedBytes: Int) {
        if (consumedBytes <= 0) return
        val remainingBytes = bufferedBytes - consumedBytes
        if (remainingBytes > 0) {
            buffer.copyInto(
                destination = buffer,
                destinationOffset = 0,
                startIndex = consumedBytes,
                endIndex = bufferedBytes
            )
        }
        bufferedBytes = remainingBytes.coerceAtLeast(0)
    }
}
