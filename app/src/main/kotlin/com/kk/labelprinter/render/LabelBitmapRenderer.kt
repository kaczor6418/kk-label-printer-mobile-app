package com.kk.labelprinter.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.kk.labelprinter.engine.layout.DateLayout
import com.kk.labelprinter.engine.layout.IconLayout
import com.kk.labelprinter.engine.layout.ImageTransformEngine
import com.kk.labelprinter.engine.layout.LabelLayoutEngine
import com.kk.labelprinter.engine.layout.LabelLayoutResult
import com.kk.labelprinter.engine.layout.MeasuredTextSize
import com.kk.labelprinter.engine.layout.TextBlockMeasurer
import com.kk.labelprinter.engine.layout.TextLayout
import com.kk.labelprinter.engine.layout.TextMeasureRequest
import com.kk.labelprinter.engine.model.ImageAttachment
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.engine.raster.FloydSteinbergDitherer
import com.kk.labelprinter.engine.raster.LabelMaskSpec
import com.kk.labelprinter.engine.raster.LabelShapeMask
import com.kk.labelprinter.engine.raster.PrintBitmapPacker
import com.kk.labelprinter.protocol.PrintBitmap1Bit
import com.kk.labelprinter.protocol.PrinterModel
import kotlin.math.max
import kotlin.math.roundToInt

/** Rendered 1-bit label bitmap along with the geometry metadata used to produce it. */
data class RenderedLabelResult(
    val labelBitmap: PrintBitmap1Bit,
    val layout: LabelLayoutResult
) {
    /** Centers or symmetrically crops [labelBitmap] to the physical head width of [printerModel]. */
    fun toPrintheadBitmap(printerModel: PrinterModel): PrintBitmap1Bit {
        val placement = LabelLayoutEngine.computePrintheadPlacement(
            labelSpec = layout.metrics.labelSpec,
            printerModel = printerModel
        )
        return PrintBitmapPacker.fitToPrinthead(labelBitmap, placement)
    }
}

/**
 * Renders a [LabelDraft] into a sharp 1-bit thermal [PrintBitmap1Bit] following the exact
 * Z-order from the specification (Sections 5.2 and 5.3).
 *
 * Call from `Dispatchers.Default`; decode gallery images beforehand on `Dispatchers.IO`
 * using [DownsampledImageDecoder] and pass them via `preloadedImage`.
 */
class LabelBitmapRenderer(
    private val typefaceResolver: LabelTypefaceResolver = DefaultLabelTypefaceResolver,
    private val iconResolver: LabelIconResolver = EmptyLabelIconResolver
) {
    /** Creates a fresh text measurer safe for single-call layout calculations across threads. */
    fun createTextMeasurer(): TextBlockMeasurer = StaticLayoutTextMeasurer(typefaceResolver)

    /** Produces a 1-bit bitmap sized strictly to the label canvas (`widthPx x heightPx`). */
    fun render(
        draft: LabelDraft,
        printerModel: PrinterModel,
        advancedMode: Boolean,
        preloadedImage: Bitmap? = null,
        includeText: Boolean = true
    ): RenderedLabelResult {
        val dateFontPx = LabelLayoutEngine.DATE_FONT_SIZE_PT * (printerModel.dpi / LabelLayoutEngine.POINTS_PER_INCH)
        val datePaint = createDatePaint(draft, dateFontPx)
        val layout = LabelLayoutEngine.calculateLayout(
            draft = draft,
            printerModel = printerModel,
            advancedMode = advancedMode,
            textMeasurer = createTextMeasurer(),
            dateFontDescentPx = datePaint.fontMetrics.descent
        )
        val widthPx = layout.metrics.canvasWidthPx
        val heightPx = layout.metrics.canvasHeightPx
        val binaryPixels = ByteArray(widthPx * heightPx)

        val attachment = draft.imageAttachment
        if (attachment != null && preloadedImage != null) {
            renderDitheredImageLayer(binaryPixels, preloadedImage, attachment, widthPx, heightPx)
        }
        renderForegroundOverlay(binaryPixels, draft, layout, datePaint, includeText = includeText)

        val maskSpec = LabelMaskSpec(
            widthPx = widthPx,
            heightPx = heightPx,
            shape = layout.metrics.labelSpec.shape,
            cornerRadiusPx = layout.metrics.cornerRadiusPx
        )
        LabelShapeMask.applyMaskAndNegativeInPlace(binaryPixels, maskSpec, draft.isNegative)

        return RenderedLabelResult(
            labelBitmap = PrintBitmapPacker.packToBitmap(binaryPixels, widthPx, heightPx),
            layout = layout
        )
    }

    private fun renderDitheredImageLayer(
        targetPixels: ByteArray,
        sourceImage: Bitmap,
        attachment: ImageAttachment,
        widthPx: Int,
        heightPx: Int
    ) {
        val layerBitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(layerBitmap)
            canvas.drawColor(Color.WHITE)
            val fitSize = ImageTransformEngine.computeFitSizePx(
                imageWidthPx = sourceImage.width,
                imageHeightPx = sourceImage.height,
                canvasWidthPx = widthPx,
                canvasHeightPx = heightPx
            )
            val scaledWidth = fitSize.widthPx * attachment.scale
            val scaledHeight = fitSize.heightPx * attachment.scale
            val centerX = widthPx / 2f + attachment.offsetX
            val centerY = heightPx / 2f + attachment.offsetY
            val destination = RectF(
                centerX - scaledWidth / 2f,
                centerY - scaledHeight / 2f,
                centerX + scaledWidth / 2f,
                centerY + scaledHeight / 2f
            )
            val imagePaint = Paint(Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(sourceImage, null, destination, imagePaint)

            val argbBuffer = IntArray(widthPx * heightPx)
            layerBitmap.getPixels(argbBuffer, 0, widthPx, 0, 0, widthPx, heightPx)
            val dithered = FloydSteinbergDitherer.ditherArgbTo1Bit(argbBuffer, widthPx, heightPx)
            dithered.copyInto(targetPixels)
        } finally {
            layerBitmap.recycle()
        }
    }

    private fun renderForegroundOverlay(
        targetPixels: ByteArray,
        draft: LabelDraft,
        layout: LabelLayoutResult,
        datePaint: TextPaint,
        includeText: Boolean
    ) {
        val widthPx = layout.metrics.canvasWidthPx
        val heightPx = layout.metrics.canvasHeightPx
        val overlayBitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(overlayBitmap)
            if (includeText) {
                layout.textLayout?.let { textLayout -> drawTextLayer(canvas, draft, textLayout) }
            }
            layout.iconLayout?.let { iconLayout -> drawIconLayer(canvas, iconLayout) }
            layout.dateLayout?.let { dateLayout -> drawDateLayer(canvas, dateLayout, datePaint) }

            val overlayPixels = IntArray(widthPx * heightPx)
            overlayBitmap.getPixels(overlayPixels, 0, widthPx, 0, 0, widthPx, heightPx)
            val threshold = FloydSteinbergDitherer.DEFAULT_TEXT_LUMINANCE_THRESHOLD
            for (i in overlayPixels.indices) {
                if (FloydSteinbergDitherer.luminanceOfArgb(overlayPixels[i]) < threshold) {
                    targetPixels[i] = FloydSteinbergDitherer.BLACK_BIT
                }
            }
        } finally {
            overlayBitmap.recycle()
        }
    }

    private fun drawTextLayer(canvas: Canvas, draft: LabelDraft, textLayout: TextLayout) {
        val paint = createTextPaint(draft, textLayout.fontSizePx)
        val layoutWidthPx = max(1, textLayout.maxWidthPx.roundToInt())
        val staticLayout = buildCenteredStaticLayout(textLayout.text, paint, layoutWidthPx)
        // StaticLayout centers lines inside [0, layoutWidthPx], so align its center to textLayout.centerX.
        val originX = textLayout.centerX - layoutWidthPx / 2f
        canvas.save()
        canvas.translate(originX, textLayout.bounds.top)
        staticLayout.draw(canvas)
        canvas.restore()
    }

    private fun drawIconLayer(canvas: Canvas, iconLayout: IconLayout) {
        val resolved = iconResolver.resolve(iconLayout.iconId) ?: return
        val drawable = resolved.mutate()
        drawable.colorFilter = PorterDuffColorFilter(Color.BLACK, PorterDuff.Mode.SRC_IN)
        drawable.setBounds(
            iconLayout.bounds.left.roundToInt(),
            iconLayout.bounds.top.roundToInt(),
            iconLayout.bounds.right.roundToInt(),
            iconLayout.bounds.bottom.roundToInt()
        )
        drawable.draw(canvas)
    }

    private fun drawDateLayer(canvas: Canvas, dateLayout: DateLayout, datePaint: TextPaint) {
        when (dateLayout) {
            is DateLayout.CornerDateLayout -> {
                datePaint.textAlign = Paint.Align.LEFT
                canvas.drawText(dateLayout.text, dateLayout.baselineX, dateLayout.baselineY, datePaint)
            }
            is DateLayout.ArcDateLayout -> {
                datePaint.textAlign = Paint.Align.CENTER
                val path = Path()
                val oval = RectF(
                    dateLayout.centerX - dateLayout.arcRadiusPx,
                    dateLayout.centerY - dateLayout.arcRadiusPx,
                    dateLayout.centerX + dateLayout.arcRadiusPx,
                    dateLayout.centerY + dateLayout.arcRadiusPx
                )
                // CCW sweep from 9 o'clock (180 deg) through 6 o'clock keeps bottom text upright left-to-right.
                path.addArc(oval, dateLayout.startAngleDeg, dateLayout.sweepAngleDeg)
                canvas.drawTextOnPath(dateLayout.text, path, 0f, 0f, datePaint)
            }
        }
    }

    private fun createTextPaint(draft: LabelDraft, fontSizePx: Float): TextPaint = TextPaint().apply {
        color = Color.BLACK
        isAntiAlias = false
        textSize = fontSizePx
        isUnderlineText = draft.isUnderline
        typefaceResolver.applyTextStyle(this, draft.fontFamily, draft.isBold, draft.isItalic)
    }

    private fun createDatePaint(draft: LabelDraft, fontSizePx: Float): TextPaint = TextPaint().apply {
        color = Color.BLACK
        isAntiAlias = false
        textSize = fontSizePx
        typefaceResolver.applyTextStyle(this, draft.fontFamily, isBold = true, isItalic = false)
    }
}

private class StaticLayoutTextMeasurer(
    private val typefaceResolver: LabelTypefaceResolver
) : TextBlockMeasurer {
    private val measurePaint = TextPaint().apply {
        isAntiAlias = false
    }

    override fun measure(request: TextMeasureRequest): MeasuredTextSize {
        measurePaint.textSize = request.fontSizePx
        typefaceResolver.applyTextStyle(measurePaint, request.fontFamily, request.isBold, request.isItalic)
        val maxWidthPx = max(1, request.maxWidthPx.roundToInt())
        val layout = buildCenteredStaticLayout(request.text, measurePaint, maxWidthPx)
        var maxLineWidth = 0f
        for (lineIndex in 0 until layout.lineCount) {
            val lineWidth = layout.getLineWidth(lineIndex)
            if (lineWidth > maxLineWidth) {
                maxLineWidth = lineWidth
            }
        }
        return MeasuredTextSize(
            widthPx = maxLineWidth.coerceAtMost(maxWidthPx.toFloat()),
            heightPx = layout.height.toFloat()
        )
    }
}

private fun buildCenteredStaticLayout(text: String, paint: TextPaint, widthPx: Int): StaticLayout = StaticLayout.Builder
    .obtain(text, 0, text.length, paint, widthPx)
    .setAlignment(Layout.Alignment.ALIGN_CENTER)
    .setIncludePad(true)
    .build()
