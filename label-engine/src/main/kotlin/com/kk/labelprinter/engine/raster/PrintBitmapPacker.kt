package com.kk.labelprinter.engine.raster

import com.kk.labelprinter.engine.layout.PrintheadPlacement
import com.kk.labelprinter.protocol.PrintBitmap1Bit

/**
 * Packs flat 1-bit pixel arrays into MSB-first [PrintBitmap1Bit] rows and fits label bitmaps
 * horizontally inside the target Niimbot printhead buffer (`384 px` B1 / `567 px` B1 Pro).
 */
object PrintBitmapPacker {
    private const val BITS_PER_BYTE: Int = PrintBitmap1Bit.BITS_PER_BYTE
    private const val MSB_BIT_MASK: Int = PrintBitmap1Bit.MSB_BIT_MASK

    /** Packs flat [binaryPixels] (`0` white, non-zero black) into MSB-first [PrintBitmap1Bit]. */
    fun packToBitmap(binaryPixels: ByteArray, widthPx: Int, heightPx: Int): PrintBitmap1Bit {
        require(widthPx > 0) { "widthPx must be positive, got $widthPx." }
        require(heightPx > 0) { "heightPx must be positive, got $heightPx." }
        val expected = widthPx.toLong() * heightPx.toLong()
        require(binaryPixels.size.toLong() == expected) {
            "Expected $expected pixels for ${widthPx}x$heightPx, got ${binaryPixels.size}."
        }
        val strideBytes = (widthPx + BITS_PER_BYTE - 1) / BITS_PER_BYTE
        val packedRows = Array(heightPx) { rowIndex ->
            val row = ByteArray(strideBytes)
            val rowOffset = rowIndex * widthPx
            for (x in 0 until widthPx) {
                if (binaryPixels[rowOffset + x] != FloydSteinbergDitherer.WHITE_BIT) {
                    setBit(row, x)
                }
            }
            row
        }
        return PrintBitmap1Bit(widthPx = widthPx, heightPx = heightPx, packedRows = packedRows)
    }

    /** Centers narrow labels with white margins or symmetrically crops wide labels to [placement]. */
    fun fitToPrinthead(labelBitmap: PrintBitmap1Bit, placement: PrintheadPlacement): PrintBitmap1Bit {
        require(labelBitmap.widthPx == placement.labelWidthPx) {
            "Bitmap width ${labelBitmap.widthPx} does not match placement.labelWidthPx=${placement.labelWidthPx}."
        }
        if (
            placement.cropLeftPx == 0 &&
            placement.leftPaddingPx == 0 &&
            placement.visibleWidthPx == placement.headWidthPx
        ) {
            val copiedRows = Array(labelBitmap.heightPx) { rowIndex -> labelBitmap.packedRows[rowIndex].copyOf() }
            return PrintBitmap1Bit(
                widthPx = placement.headWidthPx,
                heightPx = labelBitmap.heightPx,
                packedRows = copiedRows
            )
        }
        val headStrideBytes = (placement.headWidthPx + BITS_PER_BYTE - 1) / BITS_PER_BYTE
        val fittedRows = Array(labelBitmap.heightPx) { rowIndex ->
            val srcRow = labelBitmap.packedRows[rowIndex]
            val dstRow = ByteArray(headStrideBytes)
            for (offset in 0 until placement.visibleWidthPx) {
                if (isBitSet(srcRow, placement.cropLeftPx + offset)) {
                    setBit(dstRow, placement.leftPaddingPx + offset)
                }
            }
            dstRow
        }
        return PrintBitmap1Bit(
            widthPx = placement.headWidthPx,
            heightPx = labelBitmap.heightPx,
            packedRows = fittedRows
        )
    }

    internal fun isBitSet(packedRow: ByteArray, xPx: Int): Boolean {
        val byteIndex = xPx / BITS_PER_BYTE
        val bitMask = MSB_BIT_MASK ushr (xPx % BITS_PER_BYTE)
        return (packedRow[byteIndex].toInt() and bitMask) != 0
    }

    internal fun setBit(packedRow: ByteArray, xPx: Int) {
        val byteIndex = xPx / BITS_PER_BYTE
        val bitMask = MSB_BIT_MASK ushr (xPx % BITS_PER_BYTE)
        packedRow[byteIndex] = (packedRow[byteIndex].toInt() or bitMask).toByte()
    }
}
