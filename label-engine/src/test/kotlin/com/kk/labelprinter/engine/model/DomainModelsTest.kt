package com.kk.labelprinter.engine.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class DomainModelsTest {
    @Test
    fun `given default AppSettings when constructed then matches specification defaults`() {
        val settings = AppSettings()

        assertEquals(AppLanguage.POLISH, settings.language)
        assertEquals("pl", settings.language.tag)
        assertEquals("en", AppLanguage.ENGLISH.tag)
        assertEquals(20, settings.defaultFontSizePt)
        assertEquals(FontFamilyId.ATKINSON_HYPERLEGIBLE, settings.defaultFontFamily)
        assertFalse(settings.advancedMode)
        assertEquals(10, settings.imageNudgeStepPx)
        assertEquals(DateOrder.DD_MM_YYYY, settings.dateOrder)
        assertEquals(DateSeparator.HYPHEN, settings.dateSeparator)
        assertEquals("-", settings.dateSeparator.symbol)
        assertEquals(3, settings.printDensity)
    }

    @Test
    fun `given boundary AppSettings values when constructed then succeeds`() {
        val min = AppSettings(defaultFontSizePt = 8, imageNudgeStepPx = 1, printDensity = 1)
        val max = AppSettings(defaultFontSizePt = 72, imageNudgeStepPx = 100, printDensity = 5)

        assertEquals(8, min.defaultFontSizePt)
        assertEquals(1, min.imageNudgeStepPx)
        assertEquals(1, min.printDensity)
        assertEquals(72, max.defaultFontSizePt)
        assertEquals(100, max.imageNudgeStepPx)
        assertEquals(5, max.printDensity)
    }

    @Test
    fun `given out of range AppSettings values when constructed then throws IllegalArgumentException`() {
        assertThrows(IllegalArgumentException::class.java) { AppSettings(defaultFontSizePt = 7) }
        assertThrows(IllegalArgumentException::class.java) { AppSettings(defaultFontSizePt = 73) }
        assertThrows(IllegalArgumentException::class.java) { AppSettings(imageNudgeStepPx = 0) }
        assertThrows(IllegalArgumentException::class.java) { AppSettings(imageNudgeStepPx = 101) }
        assertThrows(IllegalArgumentException::class.java) { AppSettings(printDensity = 0) }
        assertThrows(IllegalArgumentException::class.java) { AppSettings(printDensity = 6) }
    }

    @Test
    fun `given AppSettings when creating LabelDraft fromSettings then copies font family and size`() {
        val settings = AppSettings(
            defaultFontFamily = FontFamilyId.MERRIWEATHER,
            defaultFontSizePt = 28
        )

        val draft = LabelDraft.fromSettings(labelSpecId = "RECT_50X30", settings = settings)

        assertEquals("RECT_50X30", draft.labelSpecId)
        assertEquals("", draft.text)
        assertEquals(FontFamilyId.MERRIWEATHER, draft.fontFamily)
        assertEquals(28, draft.fontSizePt)
        assertFalse(draft.isBold)
        assertFalse(draft.isItalic)
        assertFalse(draft.isUnderline)
        assertEquals(OffsetPx(0f, 0f), draft.textOffsetPx)
        assertFalse(draft.isTextManuallyMoved)
        assertNull(draft.iconId)
        assertNull(draft.formattedDate)
        assertNull(draft.imageAttachment)
        assertFalse(draft.isNegative)
    }

    @Test
    fun `given invalid font size or image scale when constructing draft models then throws IllegalArgumentException`() {
        assertThrows(IllegalArgumentException::class.java) {
            LabelDraft(
                labelSpecId = "RECT_50X30",
                fontFamily = FontFamilyId.ROBOTO,
                fontSizePt = 7
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            LabelDraft(
                labelSpecId = "RECT_50X30",
                fontFamily = FontFamilyId.ROBOTO,
                fontSizePt = 73
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            ImageAttachment(localImagePath = "images/a.png", scale = 0.09f)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ImageAttachment(localImagePath = "images/a.png", scale = 5.01f)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ImageAttachment(localImagePath = "images/a.png", scale = Float.NaN)
        }
    }

    @Test
    fun `given font families when inspecting display names then contains all 5 OFL fonts`() {
        val names = FontFamilyId.entries.map(FontFamilyId::displayName)

        assertEquals(
            listOf(
                "Atkinson Hyperlegible",
                "Roboto",
                "Nunito",
                "Merriweather",
                "Patrick Hand"
            ),
            names
        )
    }
}
