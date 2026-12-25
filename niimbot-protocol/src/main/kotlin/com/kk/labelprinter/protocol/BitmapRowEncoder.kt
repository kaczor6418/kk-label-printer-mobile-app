package com.kk.labelprinter.protocol

/**
 * Encodes a [PrintBitmap1Bit] into Niimbot row stream packets (`0x84`, `0x83`, `0x85`)
 * with run-length compression (`repeatCount` in `1..255`) and 3-zone popcount headers.
 *
 * Uses only primitive arrays and bitwise ops to avoid GC pressure on older Android devices.
 */
object BitmapRowEncoder {
    const val MAX_INDEXED_BLACK_PIXELS: Int = 6
    const val MAX_REPEAT_COUNT: Int = 255
    const val MAX_ROW_COUNT: Int = 65_535

    private const val EMPTY_ROW_PAYLOAD_BYTES: Int = 3
    private const val RASTER_HEADER_BYTES: Int = 6
    private const val HEADER_COUNT_LEFT_INDEX: Int = 2
    private const val HEADER_COUNT_MIDDLE_INDEX: Int = 3
    private const val HEADER_COUNT_RIGHT_INDEX: Int = 4
    private const val HEADER_REPEAT_INDEX: Int = 5
    private const val ZONE_COUNT: Int = 3
    private const val BYTES_PER_PIXEL_INDEX: Int = 2
    private const val TWO_BYTES_WIDTH: Int = 2

    /**
     * Encodes all rows of [bitmap] while masking out any bits at `xPx >= maxActiveWidthPx`.
     * Caller-owned row arrays inside [bitmap] are never mutated.
     */
    fun encode(bitmap: PrintBitmap1Bit, maxActiveWidthPx: Int = bitmap.widthPx): List<NiimbotPacket> {
        require(maxActiveWidthPx > 0) { "maxActiveWidthPx must be positive, got $maxActiveWidthPx." }
        require(bitmap.heightPx <= MAX_ROW_COUNT) {
            "Bitmap height ${bitmap.heightPx} px exceeds protocol limit $MAX_ROW_COUNT."
        }
        require(RASTER_HEADER_BYTES + bitmap.rowStrideBytes <= ProtocolConstants.MAX_PAYLOAD_LENGTH_BYTES) {
            "Row stride ${bitmap.rowStrideBytes} bytes exceeds single Niimbot packet payload limit."
        }
        val zones = computeZoneBoundaries(bitmap.rowStrideBytes)
        val maxZoneBytes = maxOf(
            zones.leftEndExclusive,
            zones.middleEndExclusive - zones.leftEndExclusive,
            bitmap.rowStrideBytes - zones.middleEndExclusive
        )
        require(maxZoneBytes * PrintBitmap1Bit.BITS_PER_BYTE <= ProtocolConstants.UNSIGNED_BYTE_MASK) {
            "Row stride ${bitmap.rowStrideBytes} bytes can exceed unsigned-byte zone popcount limit (255)."
        }

        val effectiveWidthPx = minOf(bitmap.widthPx, maxActiveWidthPx)
        return RowStreamEncoder(bitmap, effectiveWidthPx).encodeAll()
    }

    private class RowStreamEncoder(
        private val bitmap: PrintBitmap1Bit,
        private val maxActiveWidthPx: Int
    ) {
        private val strideBytes: Int = bitmap.rowStrideBytes
        private val zones: ZoneBoundaries = computeZoneBoundaries(strideBytes)
        private val indexedPositionsScratch: IntArray = IntArray(MAX_INDEXED_BLACK_PIXELS)

        fun encodeAll(): List<NiimbotPacket> {
            val packets = ArrayList<NiimbotPacket>(bitmap.heightPx)
            var rowIndex = 0
            while (rowIndex < bitmap.heightPx) {
                val repeatCount = countConsecutiveIdenticalRows(rowIndex)
                val packet = encodeRowRun(bitmap.packedRows[rowIndex], rowIndex, repeatCount)
                packets.add(packet)
                rowIndex += repeatCount
            }
            return packets
        }

        private fun countConsecutiveIdenticalRows(startRowIndex: Int): Int {
            val baseRow = bitmap.packedRows[startRowIndex]
            var repeatCount = 1
            while (startRowIndex + repeatCount < bitmap.heightPx && repeatCount < MAX_REPEAT_COUNT) {
                if (!rowsMatchMasked(baseRow, bitmap.packedRows[startRowIndex + repeatCount])) break
                repeatCount++
            }
            return repeatCount
        }

        private fun rowsMatchMasked(rowA: ByteArray, rowB: ByteArray): Boolean {
            for (byteIndex in 0 until strideBytes) {
                if (maskedByteAt(rowA, byteIndex) != maskedByteAt(rowB, byteIndex)) return false
            }
            return true
        }

        private fun encodeRowRun(row: ByteArray, startRowIndex: Int, repeatCount: Int): NiimbotPacket {
            val stats = analyzeRow(row)
            return when {
                stats.totalBlackPixels == 0 -> buildEmptyRowPacket(startRowIndex, repeatCount)
                stats.totalBlackPixels <= MAX_INDEXED_BLACK_PIXELS ->
                    buildIndexedRowPacket(startRowIndex, repeatCount, stats)
                else -> buildRasterRowPacket(row, startRowIndex, repeatCount, stats)
            }
        }

        private fun analyzeRow(row: ByteArray): RowBitStats {
            var countLeft = 0
            var countMiddle = 0
            var countRight = 0
            var totalBlackPixels = 0

            for (byteIndex in 0 until strideBytes) {
                val unsignedByte = maskedByteAt(row, byteIndex)
                if (unsignedByte == 0) continue
                val bitCount = Integer.bitCount(unsignedByte)
                when {
                    byteIndex < zones.leftEndExclusive -> countLeft += bitCount
                    byteIndex < zones.middleEndExclusive -> countMiddle += bitCount
                    else -> countRight += bitCount
                }
                if (totalBlackPixels + bitCount <= MAX_INDEXED_BLACK_PIXELS) {
                    extractSetBitPositions(unsignedByte, byteIndex, totalBlackPixels)
                }
                totalBlackPixels += bitCount
            }
            return RowBitStats(countLeft, countMiddle, countRight, totalBlackPixels)
        }

        private fun extractSetBitPositions(unsignedByte: Int, byteIndex: Int, startOffset: Int) {
            val basePixelX = byteIndex * PrintBitmap1Bit.BITS_PER_BYTE
            var writeOffset = startOffset
            for (bitOffset in 0 until PrintBitmap1Bit.BITS_PER_BYTE) {
                val mask = PrintBitmap1Bit.MSB_BIT_MASK ushr bitOffset
                if ((unsignedByte and mask) != 0) {
                    indexedPositionsScratch[writeOffset] = basePixelX + bitOffset
                    writeOffset++
                }
            }
        }

        private fun buildEmptyRowPacket(startRowIndex: Int, repeatCount: Int): NiimbotPacket {
            val payload = ByteArray(EMPTY_ROW_PAYLOAD_BYTES)
            writeUnsignedShortBigEndian(payload, offset = 0, value = startRowIndex)
            payload[EMPTY_ROW_PAYLOAD_BYTES - 1] = repeatCount.toByte()
            return NiimbotPacket(RequestCode.PRINT_EMPTY_ROW, payload)
        }

        private fun buildIndexedRowPacket(startRowIndex: Int, repeatCount: Int, stats: RowBitStats): NiimbotPacket {
            val payload = ByteArray(RASTER_HEADER_BYTES + stats.totalBlackPixels * BYTES_PER_PIXEL_INDEX)
            writeRasterHeader(payload, startRowIndex, repeatCount, stats)
            for (pixelIndex in 0 until stats.totalBlackPixels) {
                writeUnsignedShortBigEndian(
                    target = payload,
                    offset = RASTER_HEADER_BYTES + pixelIndex * BYTES_PER_PIXEL_INDEX,
                    value = indexedPositionsScratch[pixelIndex]
                )
            }
            return NiimbotPacket(RequestCode.PRINT_BITMAP_ROW_INDEXED, payload)
        }

        private fun buildRasterRowPacket(
            row: ByteArray,
            startRowIndex: Int,
            repeatCount: Int,
            stats: RowBitStats
        ): NiimbotPacket {
            val payload = ByteArray(RASTER_HEADER_BYTES + strideBytes)
            writeRasterHeader(payload, startRowIndex, repeatCount, stats)
            for (byteIndex in 0 until strideBytes) {
                payload[RASTER_HEADER_BYTES + byteIndex] = maskedByteAt(row, byteIndex).toByte()
            }
            return NiimbotPacket(RequestCode.PRINT_BITMAP_ROW, payload)
        }

        private fun maskedByteAt(row: ByteArray, byteIndex: Int): Int {
            val byteStartBit = byteIndex * PrintBitmap1Bit.BITS_PER_BYTE
            if (byteStartBit >= maxActiveWidthPx) return 0
            val unsignedByte = row[byteIndex].toInt() and ProtocolConstants.UNSIGNED_BYTE_MASK
            val remainingActiveBits = maxActiveWidthPx - byteStartBit
            return if (remainingActiveBits >= PrintBitmap1Bit.BITS_PER_BYTE) {
                unsignedByte
            } else {
                val activeMask = (
                    ProtocolConstants.UNSIGNED_BYTE_MASK shl (PrintBitmap1Bit.BITS_PER_BYTE - remainingActiveBits)
                    ) and ProtocolConstants.UNSIGNED_BYTE_MASK
                unsignedByte and activeMask
            }
        }
    }

    private fun writeRasterHeader(payload: ByteArray, startRowIndex: Int, repeatCount: Int, stats: RowBitStats) {
        writeUnsignedShortBigEndian(payload, offset = 0, value = startRowIndex)
        payload[HEADER_COUNT_LEFT_INDEX] = stats.countLeft.toByte()
        payload[HEADER_COUNT_MIDDLE_INDEX] = stats.countMiddle.toByte()
        payload[HEADER_COUNT_RIGHT_INDEX] = stats.countRight.toByte()
        payload[HEADER_REPEAT_INDEX] = repeatCount.toByte()
    }

    private fun computeZoneBoundaries(strideBytes: Int): ZoneBoundaries = when {
        strideBytes <= 1 -> ZoneBoundaries(leftEndExclusive = 1, middleEndExclusive = 1)
        strideBytes == TWO_BYTES_WIDTH -> ZoneBoundaries(leftEndExclusive = 1, middleEndExclusive = TWO_BYTES_WIDTH)
        else -> {
            val chunkSize = strideBytes / ZONE_COUNT
            ZoneBoundaries(leftEndExclusive = chunkSize, middleEndExclusive = chunkSize * 2)
        }
    }

    private data class RowBitStats(
        val countLeft: Int,
        val countMiddle: Int,
        val countRight: Int,
        val totalBlackPixels: Int
    )

    private data class ZoneBoundaries(
        val leftEndExclusive: Int,
        val middleEndExclusive: Int
    )
}
