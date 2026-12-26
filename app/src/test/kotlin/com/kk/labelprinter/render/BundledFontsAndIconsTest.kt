package com.kk.labelprinter.render

import android.content.Context
import android.content.res.Configuration
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import androidx.test.core.app.ApplicationProvider
import com.kk.labelprinter.R
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.protocol.PrintBitmap1Bit
import com.kk.labelprinter.protocol.PrinterModel
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BundledFontsAndIconsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `given default app settings when checking default font then atkinson hyperlegible is selected`() {
        assertEquals(FontFamilyId.ATKINSON_HYPERLEGIBLE, AppSettings().defaultFontFamily)
    }

    @Test
    fun `given bundled ofl font resources when loaded via resources compat then all 17 ttf files resolve`() {
        val fontResIds = listOf(
            R.font.atkinson_regular,
            R.font.atkinson_bold,
            R.font.atkinson_italic,
            R.font.atkinson_bold_italic,
            R.font.roboto_regular,
            R.font.roboto_bold,
            R.font.roboto_italic,
            R.font.roboto_bold_italic,
            R.font.nunito_regular,
            R.font.nunito_bold,
            R.font.nunito_italic,
            R.font.nunito_bold_italic,
            R.font.merriweather_regular,
            R.font.merriweather_bold,
            R.font.merriweather_italic,
            R.font.merriweather_bold_italic,
            R.font.patrick_hand_regular
        )

        fontResIds.forEach { resId ->
            val typeface = ResourcesCompat.getFont(context, resId)
            assertNotNull("Expected bundled font resource $resId to load", typeface)
        }
    }

    @Test
    fun `given all 5 font families when checked with polish sample string then all glyphs exist`() {
        val resolver = AndroidLabelTypefaceResolver(context)
        val requiredChars = MANDATORY_POLISH_TEST_STRING.filterNot { it.isWhitespace() }.toSet()
        val paint = Paint()

        FontFamilyId.entries.forEach { family ->
            val styles = listOf(false to false, true to false, false to true, true to true)
            styles.forEach { (isBold, isItalic) ->
                val typeface = resolver.resolve(family, isBold = isBold, isItalic = isItalic)
                assertNotEquals(Typeface.DEFAULT, typeface)
                paint.typeface = typeface
                requiredChars.forEach { ch ->
                    assertTrue(
                        "Font $family (bold=$isBold, italic=$isItalic) missing glyph for '$ch'",
                        paint.hasGlyph(ch.toString())
                    )
                }
            }
        }
    }

    @Test
    fun `given all 5 font families when rendered with polish test string then produces non empty bitmap`() {
        val resolver = AndroidLabelTypefaceResolver(context)
        val renderer = LabelBitmapRenderer(
            typefaceResolver = resolver,
            iconResolver = AndroidLabelIconResolver(context)
        )

        FontFamilyId.entries.forEach { family ->
            val draft = LabelDraft(
                labelSpecId = LabelSpec.RECT_50X30.id,
                text = MANDATORY_POLISH_TEST_STRING,
                fontFamily = family,
                fontSizePt = 12
            )
            val result = renderer.render(draft, PrinterModel.NIIMBOT_B1, advancedMode = true)
            val blackPixels = countBlackPixels(result.labelBitmap)
            assertTrue(
                "Expected black pixels for font $family with Polish text, got $blackPixels",
                blackPixels > 100
            )
        }
    }

    @Test
    fun `given patrick hand font when bold and italic applied then renders differently than regular`() {
        val resolver = AndroidLabelTypefaceResolver(context)
        val renderer = LabelBitmapRenderer(
            typefaceResolver = resolver,
            iconResolver = AndroidLabelIconResolver(context)
        )
        val baseDraft = LabelDraft(
            labelSpecId = LabelSpec.RECT_50X30.id,
            text = "Domowy Dżem",
            fontFamily = FontFamilyId.PATRICK_HAND,
            fontSizePt = 20
        )

        val regular = renderer.render(baseDraft, PrinterModel.NIIMBOT_B1, advancedMode = true)
        val bold = renderer.render(baseDraft.copy(isBold = true), PrinterModel.NIIMBOT_B1, advancedMode = true)
        val italic = renderer.render(baseDraft.copy(isItalic = true), PrinterModel.NIIMBOT_B1, advancedMode = true)

        assertFalseBytesEqual(
            "Expected bold Patrick Hand to differ from regular",
            regular.labelBitmap,
            bold.labelBitmap
        )
        assertFalseBytesEqual(
            "Expected italic Patrick Hand to differ from regular",
            regular.labelBitmap,
            italic.labelBitmap
        )
    }

    @Test
    fun `given all 5 font families when bold or italic applied then output differs from regular`() {
        val renderer = LabelBitmapRenderer(
            typefaceResolver = AndroidLabelTypefaceResolver(context),
            iconResolver = AndroidLabelIconResolver(context)
        )
        FontFamilyId.entries.forEach { family ->
            val baseDraft = LabelDraft(
                labelSpecId = LabelSpec.RECT_50X30.id,
                text = "Przetwory 2026",
                fontFamily = family,
                fontSizePt = 18
            )
            val regular = renderer.render(baseDraft, PrinterModel.NIIMBOT_B1, advancedMode = true)
            val bold = renderer.render(baseDraft.copy(isBold = true), PrinterModel.NIIMBOT_B1, advancedMode = true)
            val italic = renderer.render(baseDraft.copy(isItalic = true), PrinterModel.NIIMBOT_B1, advancedMode = true)

            assertFalseBytesEqual(
                "Expected bold $family to differ from regular",
                regular.labelBitmap,
                bold.labelBitmap
            )
            assertFalseBytesEqual(
                "Expected italic $family to differ from regular",
                regular.labelBitmap,
                italic.labelBitmap
            )
        }
    }

    @Test
    fun `given polish locale when resolving categories and icons then all labels are localized`() {
        val plConfig = Configuration(context.resources.configuration).apply {
            setLocale(Locale("pl"))
        }
        val plContext = context.createConfigurationContext(plConfig)

        LabelIconCategory.entries.forEach { category ->
            val plLabel = plContext.getString(category.labelResId)
            assertTrue("Missing Polish label for ${category.id}", plLabel.isNotBlank())
        }
        LabelIconCatalog.allIcons.forEach { entry ->
            val plLabel = plContext.getString(entry.labelResId)
            assertTrue("Missing Polish label for icon ${entry.id}", plLabel.isNotBlank())
        }
    }

    @Test
    fun `given bundled food icon with negative mode on round label when rendered then inverts inside circle only`() {
        val renderer = LabelBitmapRenderer(
            typefaceResolver = AndroidLabelTypefaceResolver(context),
            iconResolver = AndroidLabelIconResolver(context)
        )
        val draft = LabelDraft(
            labelSpecId = LabelSpec.ROUND_41.id,
            text = "Śliwki",
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 18,
            iconId = "fruit_plum",
            isNegative = true
        )

        val result = renderer.render(draft, PrinterModel.NIIMBOT_B1, advancedMode = false)
        assertFalse(result.labelBitmap.isBlackPixel(0, 0))
        val iconBounds = checkNotNull(result.layout.iconLayout).bounds
        val whitePixelsInsideIcon = countPixelsInBounds(
            bitmap = result.labelBitmap,
            xRange = iconBounds.left.toInt() until iconBounds.right.toInt(),
            yRange = iconBounds.top.toInt() until iconBounds.bottom.toInt(),
            countBlack = false
        )
        assertTrue(
            "Expected inverted white icon pixels inside negative mask, got $whitePixelsInsideIcon",
            whitePixelsInsideIcon > 10
        )
    }

    @Test
    fun `given food icon catalog when inspected then has 6 categories and rich fruit and vegetable icons`() {
        val categories = LabelIconCategory.entries
        assertEquals(6, categories.size)
        assertEquals(
            setOf(
                "cat_fruits",
                "cat_vegetables",
                "cat_meat_fish",
                "cat_meals",
                "cat_dairy_bakery",
                "cat_herbs_sweet"
            ),
            categories.map { it.id }.toSet()
        )

        val allIcons = LabelIconCatalog.allIcons
        assertTrue("Expected at least 70 icons, got ${allIcons.size}", allIcons.size >= 70)
        assertEquals(
            "Expected all icon IDs to be unique",
            allIcons.size,
            allIcons.map { it.id }.toSet().size
        )
        assertNotNull(LabelIconCatalog.findById("fruit_plum"))
        assertNotNull(LabelIconCatalog.findById("fruit_peach"))
        assertNotNull(LabelIconCatalog.findById("fruit_gooseberry"))
        assertNotNull(LabelIconCatalog.findById("veg_parsley"))
        assertNotNull(LabelIconCatalog.findById("veg_celery"))
        assertEquals(LabelIconCategory.VEGETABLES, LabelIconCatalog.findById("veg_mushroom")?.category)

        categories.forEach { category ->
            val categoryIcons = LabelIconCatalog.byCategory(category)
            assertTrue(
                "Category ${category.id} must have at least 6 icons, got ${categoryIcons.size}",
                categoryIcons.size >= 6
            )
            assertTrue(context.getString(category.labelResId).isNotBlank())
        }
    }

    @Test
    fun `given every icon in catalog when resolved and rendered then draws visible black pixels`() {
        val resolver = AndroidLabelIconResolver(context)
        val renderer = LabelBitmapRenderer(
            typefaceResolver = AndroidLabelTypefaceResolver(context),
            iconResolver = resolver
        )

        assertNull(resolver.resolve("non_existent_icon_id"))

        LabelIconCatalog.allIcons.forEach { entry ->
            assertTrue(
                "Icon ${entry.id} must have non-blank label",
                context.getString(entry.labelResId).isNotBlank()
            )
            val drawable = resolver.resolve(entry.id)
            assertNotNull("Icon ${entry.id} failed to resolve drawable", drawable)

            val draft = LabelDraft(
                labelSpecId = LabelSpec.RECT_50X30.id,
                text = "Test",
                fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
                fontSizePt = 18,
                iconId = entry.id
            )
            val rendered = renderer.render(draft, PrinterModel.NIIMBOT_B1, advancedMode = false)
            val iconBounds = checkNotNull(rendered.layout.iconLayout).bounds
            val iconBlack = countPixelsInBounds(
                bitmap = rendered.labelBitmap,
                xRange = iconBounds.left.toInt() until iconBounds.right.toInt(),
                yRange = iconBounds.top.toInt() until iconBounds.bottom.toInt(),
                countBlack = true
            )
            assertTrue(
                "Icon ${entry.id} rendered too few black pixels ($iconBlack)",
                iconBlack > 10
            )
        }
    }

    private fun assertFalseBytesEqual(message: String, a: PrintBitmap1Bit, b: PrintBitmap1Bit) {
        assertTrue(message, !a.packedRows.contentEquals(b.packedRows))
    }

    private fun countBlackPixels(bitmap: PrintBitmap1Bit): Int = countPixelsInBounds(
        bitmap = bitmap,
        xRange = 0 until bitmap.widthPx,
        yRange = 0 until bitmap.heightPx,
        countBlack = true
    )

    private fun countPixelsInBounds(
        bitmap: PrintBitmap1Bit,
        xRange: IntRange,
        yRange: IntRange,
        countBlack: Boolean
    ): Int {
        val clampedLeft = xRange.first.coerceIn(0, bitmap.widthPx)
        val clampedRight = (xRange.last + 1).coerceIn(0, bitmap.widthPx)
        val clampedTop = yRange.first.coerceIn(0, bitmap.heightPx)
        val clampedBottom = (yRange.last + 1).coerceIn(0, bitmap.heightPx)
        var count = 0
        for (y in clampedTop until clampedBottom) {
            for (x in clampedLeft until clampedRight) {
                if (bitmap.isBlackPixel(x, y) == countBlack) {
                    count++
                }
            }
        }
        return count
    }

    private companion object {
        const val MANDATORY_POLISH_TEST_STRING = "Zażółć gęślą jaźń ZAŻÓŁĆ GĘŚLĄ JAŹŃ 0123456789 -./"
    }
}
