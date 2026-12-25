package com.kk.labelprinter.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.engine.model.ImageAttachment
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.protocol.PrintBitmap1Bit
import com.kk.labelprinter.protocol.PrinterModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LabelBitmapRendererTest {
    private val renderer = LabelBitmapRenderer(
        iconResolver = LabelIconResolver { iconId ->
            if (iconId == "test_square_icon") SolidSquareDrawable() else null
        }
    )

    @Test
    fun `given text only rectangular label when rendered then draws black pixels inside margins`() {
        val draft = LabelDraft(
            labelSpecId = LabelSpec.RECT_50X30.id,
            text = "Miód lipowy",
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 20
        )

        val result = renderer.render(draft, PrinterModel.NIIMBOT_B1, advancedMode = false)
        val bitmap = result.labelBitmap
        val blackCount = countBlackPixels(bitmap, 0 until bitmap.widthPx, 0 until bitmap.heightPx)

        assertTrue("Expected text pixels to be rendered, got blackCount=$blackCount", blackCount > 50)
        assertFalse(bitmap.isBlackPixel(0, 0))
        assertFalse(bitmap.isBlackPixel(bitmap.widthPx - 1, bitmap.heightPx - 1))
    }

    @Test
    fun `given polish diacritics text when rendered then produces sharp non empty bitmap`() {
        val draft = LabelDraft(
            labelSpecId = LabelSpec.RECT_50X30.id,
            text = "Łódź Żółć ĄĘŚĆŃÓ",
            fontFamily = FontFamilyId.ROBOTO,
            fontSizePt = 18
        )

        val result = renderer.render(draft, PrinterModel.NIIMBOT_B1, advancedMode = false)
        val blackCount = countBlackPixels(
            result.labelBitmap,
            0 until result.labelBitmap.widthPx,
            0 until result.labelBitmap.heightPx
        )

        assertTrue("Expected Polish text pixels, got blackCount=$blackCount", blackCount > 50)
    }

    @Test
    fun `given text and icon when rendered then icon pixels appear below text block`() {
        val draft = LabelDraft(
            labelSpecId = LabelSpec.RECT_50X30.id,
            text = "Jagody",
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 18,
            iconId = "test_square_icon"
        )

        val result = renderer.render(draft, PrinterModel.NIIMBOT_B1, advancedMode = false)
        val iconBounds = result.layout.iconLayout?.bounds
        assertTrue("Expected icon layout", iconBounds != null)
        val bounds = checkNotNull(iconBounds)
        val textBottom = checkNotNull(result.layout.textLayout).bounds.bottom
        assertTrue("Icon should sit below text", bounds.top > textBottom)

        val iconBlack = countBlackPixels(
            result.labelBitmap,
            bounds.left.toInt() until bounds.right.toInt(),
            bounds.top.toInt() until bounds.bottom.toInt()
        )
        assertTrue("Expected filled square icon pixels, got $iconBlack", iconBlack > 200)
    }

    @Test
    fun `given round 41mm label with date when rendered then arc date pixels appear in lower hemisphere`() {
        val draft = LabelDraft(
            labelSpecId = LabelSpec.ROUND_41.id,
            text = "",
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 20,
            formattedDate = "25-12-2026"
        )

        val result = renderer.render(draft, PrinterModel.NIIMBOT_B1, advancedMode = false)
        val bitmap = result.labelBitmap
        val lowerStartY = (bitmap.heightPx * 0.65f).toInt()
        val lowerLeft = countBlackPixels(bitmap, 0 until (bitmap.widthPx / 2), lowerStartY until bitmap.heightPx)
        val lowerRight = countBlackPixels(
            bitmap,
            (bitmap.widthPx / 2) until bitmap.widthPx,
            lowerStartY until bitmap.heightPx
        )
        val upperHalf = countBlackPixels(bitmap, 0 until bitmap.widthPx, 0 until (bitmap.heightPx / 2))

        assertTrue("Expected date pixels in lower-left hemisphere (y>$lowerStartY), got $lowerLeft", lowerLeft > 15)
        assertTrue("Expected date pixels in lower-right hemisphere (y>$lowerStartY), got $lowerRight", lowerRight > 15)
        assertEquals("Expected no ink in upper half for date-only round label", 0, upperHalf)

        val centerBandMaxY = maxBlackY(
            bitmap,
            (bitmap.widthPx / 2 - 25)..(bitmap.widthPx / 2 + 25),
            lowerStartY until bitmap.heightPx
        )
        val outerBandMaxY = maxBlackY(
            bitmap,
            0 until (bitmap.widthPx / 2 - 40),
            lowerStartY until bitmap.heightPx
        )
        assertTrue(
            "Expected bottom arc curvature (center maxY=$centerBandMaxY > outer maxY=$outerBandMaxY)",
            centerBandMaxY > outerBandMaxY
        )
    }

    @Test
    fun `given round 50mm label on b1 pro 300 dpi with date when rendered then fits 567px head width`() {
        val draft = LabelDraft(
            labelSpecId = LabelSpec.ROUND_50.id,
            text = "",
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 20,
            formattedDate = "25-12-2026"
        )

        val result = renderer.render(draft, PrinterModel.NIIMBOT_B1_PRO, advancedMode = false)
        val lowerStartY = (result.labelBitmap.heightPx * 0.65f).toInt()
        val lowerBlack = countBlackPixels(
            result.labelBitmap,
            0 until result.labelBitmap.widthPx,
            lowerStartY until result.labelBitmap.heightPx
        )
        val headBitmap = result.toPrintheadBitmap(PrinterModel.NIIMBOT_B1_PRO)

        assertTrue("Expected 300 DPI arc date pixels, got $lowerBlack", lowerBlack > 30)
        assertEquals(PrinterModel.NIIMBOT_B1_PRO.printheadPixels, headBitmap.widthPx)
    }

    @Test
    fun `given rectangular label with date when rendered then date pixels appear in bottom left corner`() {
        val draft = LabelDraft(
            labelSpecId = LabelSpec.RECT_50X30.id,
            text = "",
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 20,
            formattedDate = "25-12-2026"
        )

        val result = renderer.render(draft, PrinterModel.NIIMBOT_B1, advancedMode = false)
        val bitmap = result.labelBitmap
        val lowerStartY = (bitmap.heightPx * 0.65f).toInt()
        val bottomLeft = countBlackPixels(bitmap, 0 until (bitmap.widthPx / 2), lowerStartY until bitmap.heightPx)
        val upperHalf = countBlackPixels(bitmap, 0 until bitmap.widthPx, 0 until (bitmap.heightPx / 2))

        assertTrue("Expected bottom-left date pixels, got $bottomLeft", bottomLeft > 15)
        assertEquals(0, upperHalf)
    }

    @Test
    fun `given round label with negative true when rendered then interior flips black and corners stay white`() {
        val draft = LabelDraft(
            labelSpecId = LabelSpec.ROUND_41.id,
            text = "SOK",
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 24,
            isNegative = true
        )

        val positive = renderer.render(draft.copy(isNegative = false), PrinterModel.NIIMBOT_B1, advancedMode = false)
        val negative = renderer.render(draft, PrinterModel.NIIMBOT_B1, advancedMode = false)
        val bitmap = negative.labelBitmap
        val width = bitmap.widthPx
        val height = bitmap.heightPx

        assertFalse(bitmap.isBlackPixel(0, 0))
        assertFalse(bitmap.isBlackPixel(width - 1, 0))
        assertFalse(bitmap.isBlackPixel(0, height - 1))
        assertFalse(bitmap.isBlackPixel(width - 1, height - 1))

        val positiveBlack = countBlackPixels(positive.labelBitmap, 0 until width, 0 until height)
        val negativeBlack = countBlackPixels(bitmap, 0 until width, 0 until height)
        assertTrue(
            "Expected negative ($negativeBlack) to invert circle interior vs positive ($positiveBlack)",
            negativeBlack > positiveBlack * 3
        )
    }

    @Test
    fun `given rectangular label with negative true when rendered then rounded corners stay white`() {
        val draft = LabelDraft(
            labelSpecId = LabelSpec.RECT_50X30.id,
            text = "ZUPA",
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 20,
            isNegative = true
        )

        val result = renderer.render(draft, PrinterModel.NIIMBOT_B1, advancedMode = false)
        val bitmap = result.labelBitmap

        assertFalse(bitmap.isBlackPixel(0, 0))
        assertFalse(bitmap.isBlackPixel(bitmap.widthPx - 1, 0))
        assertFalse(bitmap.isBlackPixel(0, bitmap.heightPx - 1))
        assertFalse(bitmap.isBlackPixel(bitmap.widthPx - 1, bitmap.heightPx - 1))
        assertTrue(bitmap.isBlackPixel(bitmap.widthPx / 2, 4))
    }

    @Test
    fun `given mid gray background image when rendered then applies floyd steinberg dithering`() {
        val grayBitmap = Bitmap.createBitmap(80, 60, Bitmap.Config.ARGB_8888)
        grayBitmap.eraseColor(Color.rgb(128, 128, 128))
        val draft = LabelDraft(
            labelSpecId = LabelSpec.SQUARE_30X30.id,
            text = "",
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 20,
            imageAttachment = ImageAttachment(localImagePath = "in-memory-test", scale = 1.5f)
        )

        try {
            val result = renderer.render(
                draft = draft,
                printerModel = PrinterModel.NIIMBOT_B1,
                advancedMode = true,
                preloadedImage = grayBitmap
            )
            val bitmap = result.labelBitmap
            val totalPixels = bitmap.widthPx * bitmap.heightPx
            val blackCount = countBlackPixels(bitmap, 0 until bitmap.widthPx, 0 until bitmap.heightPx)
            val blackRatio = blackCount.toDouble() / totalPixels

            assertTrue("Expected mixed dithered pixels, got blackRatio=$blackRatio", blackRatio in 0.05..0.55)
        } finally {
            grayBitmap.recycle()
        }
    }

    @Test
    fun `given long text in simple mode on small label when rendered then auto shrinks font size`() {
        val draft = LabelDraft.fromSettings(
            labelSpecId = LabelSpec.RECT_40X20.id,
            settings = AppSettings(defaultFontSizePt = 32, advancedMode = false)
        ).copy(text = "Bardzo długa etykieta do zamrażarki na zimowe zapasy")

        val result = renderer.render(draft, PrinterModel.NIIMBOT_B1, advancedMode = false)

        assertTrue(
            "Expected auto-shrink below 32 pt, got ${result.layout.effectiveFontSizePt}",
            result.layout.effectiveFontSizePt < 32
        )
        assertTrue(
            "Expected font size >= 8 pt, got ${result.layout.effectiveFontSizePt}",
            result.layout.effectiveFontSizePt >= AppSettings.MIN_FONT_SIZE_PT
        )
    }

    private fun countBlackPixels(bitmap: PrintBitmap1Bit, xRange: IntRange, yRange: IntRange): Int {
        var count = 0
        for (y in yRange) {
            for (x in xRange) {
                if (bitmap.isBlackPixel(x, y)) {
                    count += 1
                }
            }
        }
        return count
    }

    private fun maxBlackY(bitmap: PrintBitmap1Bit, xRange: IntRange, yRange: IntRange): Int {
        var maxY = -1
        for (y in yRange) {
            for (x in xRange) {
                if (bitmap.isBlackPixel(x, y) && y > maxY) {
                    maxY = y
                }
            }
        }
        return maxY
    }

    private class SolidSquareDrawable : Drawable() {
        private val paint = Paint().apply {
            color = Color.RED
            style = Paint.Style.FILL
            isAntiAlias = false
        }

        override fun draw(canvas: Canvas) {
            canvas.drawRect(bounds, paint)
        }

        override fun setAlpha(alpha: Int) {
            paint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            paint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Drawable")
        override fun getOpacity(): Int = PixelFormat.OPAQUE
    }
}
