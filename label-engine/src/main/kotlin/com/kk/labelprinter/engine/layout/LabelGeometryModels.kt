package com.kk.labelprinter.engine.layout

import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.protocol.LabelSpec

/** Axis-aligned bounding rectangle in label canvas pixels. */
data class RectPx(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float
        get() = right - left

    val height: Float
        get() = bottom - top

    val centerX: Float
        get() = (left + right) / 2f

    val centerY: Float
        get() = (top + bottom) / 2f
}

/** Width and height pair in pixels. */
data class SizePx(
    val widthPx: Float,
    val heightPx: Float
)

/** Horizontal alignment applied when drawing a label element. */
enum class HorizontalAlign {
    LEFT,
    CENTER
}

/** Computed pixel dimensions and physical scaling constants for a label on a target DPI. */
data class LabelCanvasMetrics(
    val labelSpec: LabelSpec,
    val dpi: Int,
    val pxPerMm: Float,
    val canvasWidthPx: Int,
    val canvasHeightPx: Int,
    val safeMarginPx: Int,
    val contentWidthPx: Int,
    val contentHeightPx: Int,
    val cornerRadiusPx: Float,
    val iconSizePx: Int,
    val textIconGapPx: Int
) {
    /** Converts typographic points to physical printer pixels independent of DPI. */
    fun fontSizePx(fontSizePt: Int): Float = fontSizePt * (dpi / LabelLayoutEngine.POINTS_PER_INCH)
}

/** Horizontal placement of a label canvas inside a printer head buffer (384 px / 567 px). */
data class PrintheadPlacement(
    val headWidthPx: Int,
    val labelWidthPx: Int,
    val leftPaddingPx: Int,
    val cropLeftPx: Int,
    val visibleWidthPx: Int
)

/** Positioned layout metadata for the label text block. */
data class TextLayout(
    val text: String,
    val bounds: RectPx,
    val fontSizePt: Int,
    val fontSizePx: Float,
    val maxWidthPx: Float,
    val horizontalAlign: HorizontalAlign
) {
    val centerX: Float
        get() = bounds.centerX

    val centerY: Float
        get() = bounds.centerY
}

/** Positioned layout metadata for the single monochrome vector icon. */
data class IconLayout(
    val iconId: String,
    val bounds: RectPx
)

/** Positioned layout metadata for the optional date stamp. */
sealed interface DateLayout {
    val text: String
    val fontSizePt: Int
    val fontSizePx: Float
    val horizontalAlign: HorizontalAlign

    /** Bottom-left date placement for rectangular and square labels. */
    data class CornerDateLayout(
        override val text: String,
        override val fontSizePt: Int,
        override val fontSizePx: Float,
        val baselineX: Float,
        val baselineY: Float,
        override val horizontalAlign: HorizontalAlign = HorizontalAlign.LEFT
    ) : DateLayout

    /** Curved bottom-arc date placement for round labels (6 o'clock, CCW left-to-right). */
    data class ArcDateLayout(
        override val text: String,
        override val fontSizePt: Int,
        override val fontSizePx: Float,
        val centerX: Float,
        val centerY: Float,
        val arcRadiusPx: Float,
        val startAngleDeg: Float,
        val sweepAngleDeg: Float,
        override val horizontalAlign: HorizontalAlign = HorizontalAlign.CENTER
    ) : DateLayout
}

/** Full deterministic geometry result consumed by the 1-bit renderer and Compose editor preview. */
data class LabelLayoutResult(
    val metrics: LabelCanvasMetrics,
    val effectiveFontSizePt: Int,
    val textIconGapPx: Int,
    val textLayout: TextLayout?,
    val iconLayout: IconLayout?,
    val dateLayout: DateLayout?
)

/** Measured pixel size of wrapped text supplied by platform text metrics. */
data class MeasuredTextSize(
    val widthPx: Float,
    val heightPx: Float
)

/** Parameters describing a text block measurement request. */
data class TextMeasureRequest(
    val text: String,
    val fontSizePx: Float,
    val maxWidthPx: Float,
    val fontFamily: FontFamilyId,
    val isBold: Boolean,
    val isItalic: Boolean
)

/** Abstraction over platform text measurement so `:label-engine` stays pure JVM. */
fun interface TextBlockMeasurer {
    fun measure(request: TextMeasureRequest): MeasuredTextSize
}
