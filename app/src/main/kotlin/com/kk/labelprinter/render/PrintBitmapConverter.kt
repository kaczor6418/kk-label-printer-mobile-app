package com.kk.labelprinter.render

import android.graphics.Bitmap
import android.graphics.Color
import com.kk.labelprinter.protocol.PrintBitmap1Bit

/** Converts 1-bit packed thermal bitmaps to Android `ARGB_8888` bitmaps without per-pixel allocations. */
object PrintBitmapConverter {
    /** Returns an immutable `ARGB_8888` bitmap mapping bit `1 -> BLACK` and bit `0 -> WHITE`. */
    fun toArgbBitmap(source: PrintBitmap1Bit): Bitmap {
        val width = source.widthPx
        val height = source.heightPx
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val row = source.packedRows[y]
            val rowOffset = y * width
            for (x in 0 until width) {
                val byteValue = row[x / PrintBitmap1Bit.BITS_PER_BYTE].toInt()
                val bitMask = PrintBitmap1Bit.MSB_BIT_MASK ushr (x % PrintBitmap1Bit.BITS_PER_BYTE)
                pixels[rowOffset + x] = if ((byteValue and bitMask) != 0) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }
}
