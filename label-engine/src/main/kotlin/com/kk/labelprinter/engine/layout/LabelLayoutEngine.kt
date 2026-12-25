package com.kk.labelprinter.engine.layout

import com.kk.labelprinter.engine.catalog.LabelSpecCatalog
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.engine.model.OffsetPx
import com.kk.labelprinter.protocol.LabelShape
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.protocol.PrinterModel
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** Pure-Kotlin deterministic layout engine for Niimbot labels (Section 5.2). */
object LabelLayoutEngine {
    const val MM_PER_INCH: Float = 25.4f
    const val POINTS_PER_INCH: Float = 72.0f
    const val SAFE_MARGIN_MM: Float = 1.5f
    const val MAX_ICON_SIZE_MM: Float = 12.0f
    const val ICON_HEIGHT_RATIO: Float = 0.28f
    const val TEXT_ICON_GAP_MM: Float = 1.5f
    const val MIN_FONT_SIZE_PT: Int = AppSettings.MIN_FONT_SIZE_PT
    const val DATE_FONT_SIZE_PT: Int = 9

    /** Start at 9 o'clock (180 deg) and sweep -180 deg CCW through 6 o'clock so text reads left-to-right. */
    const val ROUND_DATE_START_ANGLE_DEG: Float = 180f
    const val ROUND_DATE_SWEEP_ANGLE_DEG: Float = -180f

    fun computeMetrics(labelSpec: LabelSpec, printerModel: PrinterModel): LabelCanvasMetrics {
        val dpi = printerModel.dpi
        val pxPerMm = dpi / MM_PER_INCH
        val canvasWidthPx = (labelSpec.widthMm * pxPerMm).roundToInt()
        val canvasHeightPx = (labelSpec.heightMm * pxPerMm).roundToInt()
        val safeMarginPx = (SAFE_MARGIN_MM * pxPerMm).roundToInt()
        val iconSizePx = min(
            (canvasHeightPx * ICON_HEIGHT_RATIO).roundToInt(),
            (MAX_ICON_SIZE_MM * pxPerMm).roundToInt()
        )
        return LabelCanvasMetrics(
            labelSpec = labelSpec,
            dpi = dpi,
            pxPerMm = pxPerMm,
            canvasWidthPx = canvasWidthPx,
            canvasHeightPx = canvasHeightPx,
            safeMarginPx = safeMarginPx,
            contentWidthPx = (canvasWidthPx - 2 * safeMarginPx).coerceAtLeast(0),
            contentHeightPx = (canvasHeightPx - 2 * safeMarginPx).coerceAtLeast(0),
            cornerRadiusPx = LabelSpecCatalog.cornerRadiusMm(labelSpec) * pxPerMm,
            iconSizePx = iconSizePx,
            textIconGapPx = (TEXT_ICON_GAP_MM * pxPerMm).roundToInt()
        )
    }

    fun computePrintheadPlacement(labelSpec: LabelSpec, printerModel: PrinterModel): PrintheadPlacement {
        val labelWidthPx = computeMetrics(labelSpec, printerModel).canvasWidthPx
        val headWidthPx = printerModel.printheadPixels
        return if (labelWidthPx <= headWidthPx) {
            PrintheadPlacement(
                headWidthPx = headWidthPx,
                labelWidthPx = labelWidthPx,
                leftPaddingPx = (headWidthPx - labelWidthPx) / 2,
                cropLeftPx = 0,
                visibleWidthPx = labelWidthPx
            )
        } else {
            PrintheadPlacement(
                headWidthPx = headWidthPx,
                labelWidthPx = labelWidthPx,
                leftPaddingPx = 0,
                cropLeftPx = (labelWidthPx - headWidthPx) / 2,
                visibleWidthPx = headWidthPx
            )
        }
    }

    fun calculateLayout(
        draft: LabelDraft,
        printerModel: PrinterModel,
        advancedMode: Boolean,
        textMeasurer: TextBlockMeasurer,
        dateFontDescentPx: Float = 0f
    ): LabelLayoutResult {
        val metrics = computeMetrics(LabelSpecCatalog.requireById(draft.labelSpecId), printerModel)
        val hasText = draft.text.isNotBlank()
        val hasIcon = draft.iconId != null
        val gapPx = if (hasText && hasIcon) metrics.textIconGapPx else 0
        val context = GroupLayoutContext(
            draft = draft,
            metrics = metrics,
            advancedMode = advancedMode,
            gapPx = gapPx,
            hasIcon = hasIcon
        )
        val attempt = if (hasText) {
            resolveTextSize(context, textMeasurer)
        } else {
            TextMeasurementAttempt(draft.fontSizePt, MeasuredTextSize(0f, 0f))
        }
        val iconHeightPx = if (hasIcon) metrics.iconSizePx.toFloat() else 0f
        val groupTopPx = (metrics.canvasHeightPx - (attempt.size.heightPx + gapPx + iconHeightPx)) / 2f
        val offset = if (advancedMode && draft.isTextManuallyMoved) draft.textOffsetPx else OffsetPx()
        val textLayout = if (hasText) buildTextLayout(context, attempt, groupTopPx, offset) else null
        val iconLayout = draft.iconId?.let { iconId ->
            val iconTopPx = if (hasText) groupTopPx + attempt.size.heightPx + gapPx else groupTopPx
            buildIconLayout(iconId, metrics, iconTopPx)
        }
        val dateLayout = draft.formattedDate?.takeIf(String::isNotBlank)?.let { dateText ->
            buildDateLayout(dateText, metrics, dateFontDescentPx)
        }
        return LabelLayoutResult(
            metrics = metrics,
            effectiveFontSizePt = attempt.fontSizePt,
            textIconGapPx = gapPx,
            textLayout = textLayout,
            iconLayout = iconLayout,
            dateLayout = dateLayout
        )
    }

    /** Applies a drag delta in advanced mode while keeping text inside safe margins. */
    fun applyTextDrag(
        draft: LabelDraft,
        deltaPx: OffsetPx,
        printerModel: PrinterModel,
        advancedMode: Boolean,
        textMeasurer: TextBlockMeasurer
    ): LabelDraft {
        if (!advancedMode || draft.text.isBlank()) {
            return draft
        }
        val baseDraft = draft.copy(textOffsetPx = OffsetPx(), isTextManuallyMoved = false)
        val baseLayout = calculateLayout(baseDraft, printerModel, advancedMode = true, textMeasurer = textMeasurer)
        val baseText = baseLayout.textLayout
        return if (baseText == null) {
            draft
        } else {
            val metrics = baseLayout.metrics
            val minBound = metrics.safeMarginPx.toFloat()
            val clampedOffsetX = clampAxisOffset(
                baseStartPx = baseText.bounds.left,
                sizePx = baseText.bounds.width,
                requestedOffsetPx = draft.textOffsetPx.x + deltaPx.x,
                minBoundPx = minBound,
                maxBoundPx = (metrics.canvasWidthPx - metrics.safeMarginPx).toFloat()
            )
            val clampedOffsetY = clampAxisOffset(
                baseStartPx = baseText.bounds.top,
                sizePx = baseText.bounds.height,
                requestedOffsetPx = draft.textOffsetPx.y + deltaPx.y,
                minBoundPx = minBound,
                maxBoundPx = (metrics.canvasHeightPx - metrics.safeMarginPx).toFloat()
            )
            draft.copy(
                textOffsetPx = OffsetPx(clampedOffsetX, clampedOffsetY),
                isTextManuallyMoved = true
            )
        }
    }

    /** Resets manual text offset after editing text when an icon is present (Requirement 2f). */
    fun recenterAfterTextEdit(draft: LabelDraft): LabelDraft = if (draft.iconId != null) {
        draft.copy(textOffsetPx = OffsetPx(), isTextManuallyMoved = false)
    } else {
        draft
    }
}

private data class GroupLayoutContext(
    val draft: LabelDraft,
    val metrics: LabelCanvasMetrics,
    val advancedMode: Boolean,
    val gapPx: Int,
    val hasIcon: Boolean
)

private data class TextMeasurementAttempt(
    val fontSizePt: Int,
    val size: MeasuredTextSize
)

private fun resolveTextSize(context: GroupLayoutContext, textMeasurer: TextBlockMeasurer): TextMeasurementAttempt {
    val maxWidthPx = context.metrics.contentWidthPx.toFloat()
    var candidatePt = context.draft.fontSizePt
    var measured = measureDraftText(context, candidatePt, maxWidthPx, textMeasurer)
    if (context.advancedMode) {
        return TextMeasurementAttempt(candidatePt, measured)
    }
    val iconReservePx = if (context.hasIcon) context.metrics.iconSizePx.toFloat() else 0f
    while (candidatePt > LabelLayoutEngine.MIN_FONT_SIZE_PT) {
        val groupHeightPx = measured.heightPx + context.gapPx + iconReservePx
        if (groupHeightPx <= context.metrics.contentHeightPx && measured.widthPx <= maxWidthPx) {
            break
        }
        candidatePt -= 1
        measured = measureDraftText(context, candidatePt, maxWidthPx, textMeasurer)
    }
    return TextMeasurementAttempt(candidatePt, measured)
}

private fun measureDraftText(
    context: GroupLayoutContext,
    fontSizePt: Int,
    maxWidthPx: Float,
    textMeasurer: TextBlockMeasurer
): MeasuredTextSize = textMeasurer.measure(
    TextMeasureRequest(
        text = context.draft.text,
        fontSizePx = context.metrics.fontSizePx(fontSizePt),
        maxWidthPx = maxWidthPx,
        fontFamily = context.draft.fontFamily,
        isBold = context.draft.isBold,
        isItalic = context.draft.isItalic
    )
)

private fun buildTextLayout(
    context: GroupLayoutContext,
    attempt: TextMeasurementAttempt,
    baseTopPx: Float,
    offsetPx: OffsetPx
): TextLayout {
    val left = (context.metrics.canvasWidthPx - attempt.size.widthPx) / 2f + offsetPx.x
    val top = baseTopPx + offsetPx.y
    return TextLayout(
        text = context.draft.text,
        bounds = RectPx(
            left = left,
            top = top,
            right = left + attempt.size.widthPx,
            bottom = top + attempt.size.heightPx
        ),
        fontSizePt = attempt.fontSizePt,
        fontSizePx = context.metrics.fontSizePx(attempt.fontSizePt),
        maxWidthPx = context.metrics.contentWidthPx.toFloat(),
        horizontalAlign = HorizontalAlign.CENTER
    )
}

private fun buildIconLayout(iconId: String, metrics: LabelCanvasMetrics, topPx: Float): IconLayout {
    val sizePx = metrics.iconSizePx.toFloat()
    val leftPx = (metrics.canvasWidthPx - sizePx) / 2f
    return IconLayout(
        iconId = iconId,
        bounds = RectPx(
            left = leftPx,
            top = topPx,
            right = leftPx + sizePx,
            bottom = topPx + sizePx
        )
    )
}

private fun buildDateLayout(formattedDate: String, metrics: LabelCanvasMetrics, dateFontDescentPx: Float): DateLayout {
    val dateFontSizePx = metrics.fontSizePx(LabelLayoutEngine.DATE_FONT_SIZE_PT)
    return when (metrics.labelSpec.shape) {
        LabelShape.RECTANGULAR,
        LabelShape.SQUARE -> DateLayout.CornerDateLayout(
            text = formattedDate,
            fontSizePt = LabelLayoutEngine.DATE_FONT_SIZE_PT,
            fontSizePx = dateFontSizePx,
            baselineX = metrics.safeMarginPx.toFloat(),
            baselineY = (metrics.canvasHeightPx - metrics.safeMarginPx).toFloat()
        )
        LabelShape.ROUND -> {
            val radiusPx = metrics.canvasWidthPx / 2f
            // Use abs(descent) so both Android FontMetrics and Paint.descent() keep descenders inside safeMargin.
            val arcRadiusPx = (radiusPx - metrics.safeMarginPx - abs(dateFontDescentPx)).coerceAtLeast(0f)
            DateLayout.ArcDateLayout(
                text = formattedDate,
                fontSizePt = LabelLayoutEngine.DATE_FONT_SIZE_PT,
                fontSizePx = dateFontSizePx,
                centerX = metrics.canvasWidthPx / 2f,
                centerY = metrics.canvasHeightPx / 2f,
                arcRadiusPx = arcRadiusPx,
                startAngleDeg = LabelLayoutEngine.ROUND_DATE_START_ANGLE_DEG,
                sweepAngleDeg = LabelLayoutEngine.ROUND_DATE_SWEEP_ANGLE_DEG
            )
        }
    }
}

private fun clampAxisOffset(
    baseStartPx: Float,
    sizePx: Float,
    requestedOffsetPx: Float,
    minBoundPx: Float,
    maxBoundPx: Float
): Float {
    val availablePx = maxBoundPx - minBoundPx
    if (sizePx >= availablePx) {
        return 0f
    }
    val clampedStartPx = (baseStartPx + requestedOffsetPx).coerceIn(minBoundPx, maxBoundPx - sizePx)
    return clampedStartPx - baseStartPx
}
