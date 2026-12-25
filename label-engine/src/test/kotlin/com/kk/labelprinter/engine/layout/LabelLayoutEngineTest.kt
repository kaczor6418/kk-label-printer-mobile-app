package com.kk.labelprinter.engine.layout

import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.engine.model.OffsetPx
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.protocol.PrinterModel
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelLayoutEngineTest {
    private val proportionalMeasurer = TextBlockMeasurer { req ->
        val approxCharWidthPx = req.fontSizePx * 0.55f
        val maxCharsPerLine = (req.maxWidthPx / approxCharWidthPx).toInt().coerceAtLeast(1)
        val lines = req.text.split('\n')
        val lineCount = lines.sumOf { line ->
            ((line.length + maxCharsPerLine - 1) / maxCharsPerLine).coerceAtLeast(1)
        }
        val widestLinePx = lines.maxOfOrNull { line ->
            (line.length * approxCharWidthPx).coerceAtMost(req.maxWidthPx)
        } ?: 0f
        MeasuredTextSize(
            widthPx = widestLinePx,
            heightPx = lineCount * req.fontSizePx * 1.2f
        )
    }

    @Test
    fun `given b1 and b1 pro when computing metrics then converts mm and pt physically independent of dpi`() {
        val b1 = LabelLayoutEngine.computeMetrics(LabelSpec.RECT_50X30, PrinterModel.NIIMBOT_B1)
        val b1Pro = LabelLayoutEngine.computeMetrics(LabelSpec.RECT_50X30, PrinterModel.NIIMBOT_B1_PRO)

        assertEquals(203, b1.dpi)
        assertEquals(400, b1.canvasWidthPx)
        assertEquals(240, b1.canvasHeightPx)
        assertEquals(12, b1.safeMarginPx)
        assertEquals(67, b1.iconSizePx)
        assertEquals(12, b1.textIconGapPx)

        assertEquals(300, b1Pro.dpi)
        assertEquals(591, b1Pro.canvasWidthPx)
        assertEquals(354, b1Pro.canvasHeightPx)
        assertEquals(18, b1Pro.safeMarginPx)
        assertEquals(99, b1Pro.iconSizePx)
        assertEquals(18, b1Pro.textIconGapPx)

        assertEquals(b1.fontSizePx(20) / b1.pxPerMm, b1Pro.fontSizePx(20) / b1Pro.pxPerMm, 0.01f)
    }

    @Test
    fun `given tall 50x80 label when computing icon size then caps at 12mm`() {
        val b1 = LabelLayoutEngine.computeMetrics(LabelSpec.RECT_50X80, PrinterModel.NIIMBOT_B1)
        val expectedMaxIconPx = (12.0f * b1.pxPerMm).roundToInt()

        assertEquals(expectedMaxIconPx, b1.iconSizePx)
    }

    @Test
    fun `given labels narrower and wider than printhead then centers or crops symmetrically`() {
        val b1Wide = LabelLayoutEngine.computePrintheadPlacement(LabelSpec.RECT_50X30, PrinterModel.NIIMBOT_B1)
        assertEquals(384, b1Wide.headWidthPx)
        assertEquals(400, b1Wide.labelWidthPx)
        assertEquals(0, b1Wide.leftPaddingPx)
        assertEquals(8, b1Wide.cropLeftPx)
        assertEquals(384, b1Wide.visibleWidthPx)

        val b1Narrow = LabelLayoutEngine.computePrintheadPlacement(LabelSpec.RECT_40X30, PrinterModel.NIIMBOT_B1)
        assertEquals(32, b1Narrow.leftPaddingPx)
        assertEquals(0, b1Narrow.cropLeftPx)
        assertEquals(320, b1Narrow.visibleWidthPx)

        val b1Square30 = LabelLayoutEngine.computePrintheadPlacement(LabelSpec.SQUARE_30X30, PrinterModel.NIIMBOT_B1)
        assertEquals(72, b1Square30.leftPaddingPx)

        val proWide = LabelLayoutEngine.computePrintheadPlacement(LabelSpec.RECT_50X30, PrinterModel.NIIMBOT_B1_PRO)
        assertEquals(567, proWide.headWidthPx)
        assertEquals(591, proWide.labelWidthPx)
        assertEquals(0, proWide.leftPaddingPx)
        assertEquals(12, proWide.cropLeftPx)
        assertEquals(567, proWide.visibleWidthPx)

        val proRound41 = LabelLayoutEngine.computePrintheadPlacement(LabelSpec.ROUND_41, PrinterModel.NIIMBOT_B1_PRO)
        assertEquals(41, proRound41.leftPaddingPx)
        assertEquals(484, proRound41.visibleWidthPx)
    }

    @Test
    fun `given text only draft when computing layout then centers text block at exact canvas midpoint`() {
        val draft = LabelDraft(
            labelSpecId = LabelSpec.RECT_50X30.id,
            text = "Pierogi",
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 20
        )

        val layout = LabelLayoutEngine.calculateLayout(
            draft = draft,
            printerModel = PrinterModel.NIIMBOT_B1,
            advancedMode = false,
            textMeasurer = proportionalMeasurer
        )

        val text = checkNotNull(layout.textLayout)
        assertNull(layout.iconLayout)
        assertEquals(20, layout.effectiveFontSizePt)
        assertEquals(layout.metrics.canvasWidthPx / 2f, text.centerX, 0.01f)
        assertEquals(layout.metrics.canvasHeightPx / 2f, text.centerY, 0.01f)
        assertEquals(HorizontalAlign.CENTER, text.horizontalAlign)
    }

    @Test
    fun `given icon with blank text when computing layout then centers icon alone with zero gap`() {
        val draft = LabelDraft(
            labelSpecId = LabelSpec.SQUARE_40X40.id,
            text = "   ",
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 20,
            iconId = "mushroom"
        )

        val layout = LabelLayoutEngine.calculateLayout(
            draft = draft,
            printerModel = PrinterModel.NIIMBOT_B1,
            advancedMode = false,
            textMeasurer = proportionalMeasurer
        )

        val icon = checkNotNull(layout.iconLayout)
        assertNull(layout.textLayout)
        assertEquals(0, layout.textIconGapPx)
        assertEquals(layout.metrics.canvasWidthPx / 2f, icon.bounds.centerX, 0.01f)
        assertEquals(layout.metrics.canvasHeightPx / 2f, icon.bounds.centerY, 0.01f)
    }

    @Test
    fun `given polish text and icon when computing layout then centers combined group vertically and horizontally`() {
        val draft = LabelDraft(
            labelSpecId = LabelSpec.RECT_50X30.id,
            text = "Żurek świąteczny",
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 20,
            iconId = "soup"
        )
        val constantMeasurer = TextBlockMeasurer { MeasuredTextSize(widthPx = 220f, heightPx = 60f) }

        val layout = LabelLayoutEngine.calculateLayout(
            draft = draft,
            printerModel = PrinterModel.NIIMBOT_B1,
            advancedMode = false,
            textMeasurer = constantMeasurer
        )

        val text = checkNotNull(layout.textLayout)
        val icon = checkNotNull(layout.iconLayout)
        val expectedGap = layout.metrics.textIconGapPx
        val expectedGroupHeight = 60f + expectedGap + layout.metrics.iconSizePx
        val expectedTop = (layout.metrics.canvasHeightPx - expectedGroupHeight) / 2f

        assertEquals(expectedGap, layout.textIconGapPx)
        assertEquals(expectedTop, text.bounds.top, 0.01f)
        assertEquals(expectedTop + 60f + expectedGap, icon.bounds.top, 0.01f)
        assertEquals(layout.metrics.canvasWidthPx / 2f, text.centerX, 0.01f)
        assertEquals(layout.metrics.canvasWidthPx / 2f, icon.bounds.centerX, 0.01f)
        assertEquals(layout.metrics.canvasHeightPx - expectedTop, icon.bounds.bottom, 0.01f)
    }

    @Test
    fun `given overflowing text and icon in simple mode when computing layout then auto shrinks font to fit`() {
        val draft = LabelDraft(
            labelSpecId = LabelSpec.RECT_50X20.id,
            text = "Zupa grzybowa z borowików",
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 36,
            iconId = "mushroom"
        )

        val layout = LabelLayoutEngine.calculateLayout(
            draft = draft,
            printerModel = PrinterModel.NIIMBOT_B1,
            advancedMode = false,
            textMeasurer = proportionalMeasurer
        )

        val text = checkNotNull(layout.textLayout)
        val icon = checkNotNull(layout.iconLayout)
        val groupHeight = icon.bounds.bottom - text.bounds.top

        assertTrue("expected shrink below 36pt, got ${layout.effectiveFontSizePt}", layout.effectiveFontSizePt < 36)
        assertTrue(layout.effectiveFontSizePt >= LabelLayoutEngine.MIN_FONT_SIZE_PT)
        assertTrue(groupHeight <= layout.metrics.contentHeightPx + 0.01f)
    }

    @Test
    fun `given massively overflowing text in simple mode when computing layout then stops at 8pt floor`() {
        val draft = LabelDraft(
            labelSpecId = LabelSpec.RECT_40X20.id,
            text = "Bardzo długi tekst etykiety ".repeat(10),
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 28
        )

        val layout = LabelLayoutEngine.calculateLayout(
            draft = draft,
            printerModel = PrinterModel.NIIMBOT_B1,
            advancedMode = false,
            textMeasurer = proportionalMeasurer
        )

        assertEquals(LabelLayoutEngine.MIN_FONT_SIZE_PT, layout.effectiveFontSizePt)
    }

    @Test
    fun `given overflowing text in advanced mode when computing layout then keeps requested font size`() {
        val draft = LabelDraft(
            labelSpecId = LabelSpec.RECT_50X20.id,
            text = "Bardzo długi tekst etykiety ".repeat(5),
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 36
        )

        val layout = LabelLayoutEngine.calculateLayout(
            draft = draft,
            printerModel = PrinterModel.NIIMBOT_B1,
            advancedMode = true,
            textMeasurer = proportionalMeasurer
        )

        assertEquals(36, layout.effectiveFontSizePt)
    }

    @Test
    fun `given manually moved text when simple mode active then ignores offset and re-centers`() {
        val draft = LabelDraft(
            labelSpecId = LabelSpec.RECT_50X30.id,
            text = "Mleko",
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 20,
            textOffsetPx = OffsetPx(60f, -40f),
            isTextManuallyMoved = true
        )
        val fixedMeasurer = TextBlockMeasurer { MeasuredTextSize(100f, 40f) }

        val simpleText = checkNotNull(
            LabelLayoutEngine.calculateLayout(draft, PrinterModel.NIIMBOT_B1, false, fixedMeasurer).textLayout
        )
        val advancedText = checkNotNull(
            LabelLayoutEngine.calculateLayout(draft, PrinterModel.NIIMBOT_B1, true, fixedMeasurer).textLayout
        )

        assertEquals(200f, simpleText.centerX, 0.01f)
        assertEquals(120f, simpleText.centerY, 0.01f)
        assertEquals(260f, advancedText.centerX, 0.01f)
        assertEquals(80f, advancedText.centerY, 0.01f)
    }
}
