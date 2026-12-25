package com.kk.labelprinter.protocol

/**
 * Platform-independent 1-bit monochrome bitmap for Niimbot thermal printheads.
 *
 * Bit convention: `1 = black (heat dot)`, `0 = white`, MSB-first within each byte
 * (`0x80` is the leftmost pixel `x = 0` of byte `0`).
 */
class PrintBitmap1Bit(
    val widthPx: Int,
    val heightPx: Int,
    val packedRows: Array<ByteArray>
) {
    val rowStrideBytes: Int = (widthPx + BITS_PER_BYTE - 1) / BITS_PER_BYTE

    init {
        require(widthPx > 0) { "widthPx must be positive, got $widthPx." }
        require(heightPx > 0) { "heightPx must be positive, got $heightPx." }
        require(packedRows.size == heightPx) {
            "Expected $heightPx rows, got ${packedRows.size}."
        }
        for (rowIndex in packedRows.indices) {
            require(packedRows[rowIndex].size == rowStrideBytes) {
                "Row $rowIndex has ${packedRows[rowIndex].size} bytes, expected $rowStrideBytes bytes for $widthPx px."
            }
        }
    }

    /** Returns `true` if the pixel at `(xPx, yPx)` is black (heated). */
    fun isBlackPixel(xPx: Int, yPx: Int): Boolean {
        require(xPx in 0 until widthPx) { "xPx=$xPx out of range 0 until $widthPx." }
        require(yPx in 0 until heightPx) { "yPx=$yPx out of range 0 until $heightPx." }
        val byteIndex = xPx / BITS_PER_BYTE
        val bitMask = MSB_BIT_MASK ushr (xPx % BITS_PER_BYTE)
        return (packedRows[yPx][byteIndex].toInt() and bitMask) != 0
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PrintBitmap1Bit) return false
        if (widthPx != other.widthPx || heightPx != other.heightPx) return false
        for (rowIndex in packedRows.indices) {
            if (!packedRows[rowIndex].contentEquals(other.packedRows[rowIndex])) return false
        }
        return true
    }

    override fun hashCode(): Int {
        var result = widthPx
        result = 31 * result + heightPx
        for (row in packedRows) {
            result = 31 * result + row.contentHashCode()
        }
        return result
    }

    override fun toString(): String =
        "PrintBitmap1Bit(widthPx=$widthPx, heightPx=$heightPx, rowStrideBytes=$rowStrideBytes)"

    companion object {
        const val BITS_PER_BYTE: Int = 8
        const val MSB_BIT_MASK: Int = 0x80
    }
}
