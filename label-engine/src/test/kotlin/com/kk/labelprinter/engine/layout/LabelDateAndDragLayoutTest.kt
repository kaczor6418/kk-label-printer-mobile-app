package com.kk.labelprinter.engine.layout

import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.engine.model.OffsetPx
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.protocol.PrinterModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelDateAndDragLayoutTest {
    private val fixedMeasurer = TextBlockMeasurer { MeasuredTextSize(120f, 40f) }

    @Test
    fun `given text drag in advanced mode when exceeding bounds then clamps within safe margins`() {
        val draft = LabelDraft(
            labelSpecId = LabelSpec.RECT_50X30.id,
            text = "Chleb",
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 20
        )

        val moved = LabelLayoutEngine.applyTextDrag(
            draft = draft,
            deltaPx = OffsetPx(500f, -500f),
            printerModel = PrinterModel.NIIMBOT_B1,
            advancedMode = true,
            textMeasurer = fixedMeasurer
        )
        val layout = LabelLayoutEngine.calculateLayout(
            draft = moved,
            printerModel = PrinterModel.NIIMBOT_B1,
            advancedMode = true,
            textMeasurer = fixedMeasurer
        )

        val text = checkNotNull(layout.textLayout)
        val marginPx = layout.metrics.safeMarginPx.toFloat()
        assertTrue(moved.isTextManuallyMoved)
        assertEquals(layout.metrics.canvasWidthPx - marginPx, text.bounds.right, 0.01f)
        assertEquals(marginPx, text.bounds.top, 0.01f)
    }

    @Test
    fun `given text drag in simple mode then returns draft unchanged`() {
        val draft = LabelDraft(
            labelSpecId = LabelSpec.RECT_50X30.id,
            text = "Chleb",
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 20
        )

        val result = LabelLayoutEngine.applyTextDrag(
            draft = draft,
            deltaPx = OffsetPx(40f, 20f),
            printerModel = PrinterModel.NIIMBOT_B1,
            advancedMode = false,
            textMeasurer = fixedMeasurer
        )

        assertEquals(draft, result)
    }

    @Test
    fun `given wide text wider than content width when dragged in advanced mode then centers without crash`() {
        val draft = LabelDraft(
            labelSpecId = LabelSpec.RECT_40X20.id,
            text = "Superszeroki",
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 24
        )
        val wideMeasurer = TextBlockMeasurer { MeasuredTextSize(400f, 40f) }

        val moved = LabelLayoutEngine.applyTextDrag(
            draft = draft,
            deltaPx = OffsetPx(120f, 0f),
            printerModel = PrinterModel.NIIMBOT_B1,
            advancedMode = true,
            textMeasurer = wideMeasurer
        )

        assertTrue(moved.isTextManuallyMoved)
        assertEquals(0f, moved.textOffsetPx.x, 0.01f)
    }

    @Test
    fun `given text edit finished when icon is present then resets manual offset and re-centers group`() {
        val withIcon = LabelDraft(
            labelSpecId = LabelSpec.RECT_50X30.id,
            text = "Bigos",
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 20,
            textOffsetPx = OffsetPx(35f, -15f),
            isTextManuallyMoved = true,
            iconId = "pot"
        )
        val withoutIcon = withIcon.copy(iconId = null)

        val recentered = LabelLayoutEngine.recenterAfterTextEdit(withIcon)
        val unchanged = LabelLayoutEngine.recenterAfterTextEdit(withoutIcon)

        assertFalse(recentered.isTextManuallyMoved)
        assertEquals(OffsetPx(0f, 0f), recentered.textOffsetPx)
        assertTrue(unchanged.isTextManuallyMoved)
        assertEquals(OffsetPx(35f, -15f), unchanged.textOffsetPx)
    }

    @Test
    fun `given rectangular and square labels with date then places date in bottom left safe corner`() {
        val rectDraft = LabelDraft(
            labelSpecId = LabelSpec.RECT_50X30.id,
            text = "Dżem",
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 20,
            formattedDate = "25-12-2026"
        )
        val squareDraft = rectDraft.copy(labelSpecId = LabelSpec.SQUARE_40X40.id)

        val rectDate = LabelLayoutEngine.calculateLayout(
            rectDraft,
            PrinterModel.NIIMBOT_B1,
            false,
            fixedMeasurer
        ).dateLayout as DateLayout.CornerDateLayout
        assertEquals(12f, rectDate.baselineX, 0.01f)
        assertEquals(228f, rectDate.baselineY, 0.01f)
        assertEquals(HorizontalAlign.LEFT, rectDate.horizontalAlign)
        assertEquals(9, rectDate.fontSizePt)
        assertEquals("25-12-2026", rectDate.text)

        val squareDate = LabelLayoutEngine.calculateLayout(
            squareDraft,
            PrinterModel.NIIMBOT_B1,
            false,
            fixedMeasurer
        ).dateLayout as DateLayout.CornerDateLayout
        assertEquals(12f, squareDate.baselineX, 0.01f)
        assertEquals(308f, squareDate.baselineY, 0.01f)
    }

    @Test
    fun `given round label with date then computes curved bottom arc ccw path using abs descent`() {
        val roundDraft = LabelDraft(
            labelSpecId = LabelSpec.ROUND_50.id,
            text = "Dżem",
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 20,
            formattedDate = "25-12-2026"
        )

        val posLayout = LabelLayoutEngine.calculateLayout(
            roundDraft,
            PrinterModel.NIIMBOT_B1,
            false,
            fixedMeasurer,
            dateFontDescentPx = 6f
        ).dateLayout as DateLayout.ArcDateLayout
        val negLayout = LabelLayoutEngine.calculateLayout(
            roundDraft,
            PrinterModel.NIIMBOT_B1,
            false,
            fixedMeasurer,
            dateFontDescentPx = -6f
        ).dateLayout as DateLayout.ArcDateLayout

        assertEquals(200f, posLayout.centerX, 0.01f)
        assertEquals(200f, posLayout.centerY, 0.01f)
        assertEquals(200f - 12f - 6f, posLayout.arcRadiusPx, 0.01f)
        assertEquals(posLayout.arcRadiusPx, negLayout.arcRadiusPx, 0.01f)
        assertEquals(180f, posLayout.startAngleDeg, 0.01f)
        assertEquals(-180f, posLayout.sweepAngleDeg, 0.01f)
        assertEquals(HorizontalAlign.CENTER, posLayout.horizontalAlign)
        assertEquals(9, posLayout.fontSizePt)
        assertEquals("25-12-2026", posLayout.text)
    }

    @Test
    fun `given null or blank formatted date then returns null dateLayout`() {
        val base = LabelDraft(
            labelSpecId = LabelSpec.ROUND_50.id,
            text = "Dżem",
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 20
        )

        assertNull(
            LabelLayoutEngine.calculateLayout(
                base.copy(formattedDate = null),
                PrinterModel.NIIMBOT_B1,
                false,
                fixedMeasurer
            ).dateLayout
        )
        assertNull(
            LabelLayoutEngine.calculateLayout(
                base.copy(formattedDate = "   "),
                PrinterModel.NIIMBOT_B1,
                false,
                fixedMeasurer
            ).dateLayout
        )
    }
}
