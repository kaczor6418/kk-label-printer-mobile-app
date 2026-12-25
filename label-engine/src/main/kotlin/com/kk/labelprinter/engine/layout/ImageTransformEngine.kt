package com.kk.labelprinter.engine.layout

import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.ImageAttachment
import kotlin.math.min

/** Cardinal directions supported by the advanced image nudge toolbar (Section 5.2). */
enum class NudgeDirection {
    UP,
    DOWN,
    LEFT,
    RIGHT
}

/** Pure transformations for background image positioning and scaling on a label canvas. */
object ImageTransformEngine {
    fun nudge(
        attachment: ImageAttachment,
        direction: NudgeDirection,
        stepPx: Int = AppSettings.DEFAULT_IMAGE_NUDGE_STEP_PX
    ): ImageAttachment {
        require(stepPx in AppSettings.MIN_IMAGE_NUDGE_STEP_PX..AppSettings.MAX_IMAGE_NUDGE_STEP_PX) {
            val minStep = AppSettings.MIN_IMAGE_NUDGE_STEP_PX
            val maxStep = AppSettings.MAX_IMAGE_NUDGE_STEP_PX
            "stepPx must be in $minStep..$maxStep, was $stepPx"
        }
        val step = stepPx.toFloat()
        return when (direction) {
            NudgeDirection.UP -> attachment.copy(offsetY = attachment.offsetY - step)
            NudgeDirection.DOWN -> attachment.copy(offsetY = attachment.offsetY + step)
            NudgeDirection.LEFT -> attachment.copy(offsetX = attachment.offsetX - step)
            NudgeDirection.RIGHT -> attachment.copy(offsetX = attachment.offsetX + step)
        }
    }

    fun centerVertically(attachment: ImageAttachment): ImageAttachment = attachment.copy(offsetY = 0f)

    fun centerHorizontally(attachment: ImageAttachment): ImageAttachment = attachment.copy(offsetX = 0f)

    /** Resets image transform back to proportional ContentScale.Fit centered on the label. */
    fun fitToLabel(attachment: ImageAttachment): ImageAttachment = attachment.copy(
        scale = ImageAttachment.DEFAULT_SCALE,
        offsetX = 0f,
        offsetY = 0f
    )

    /** Computes proportional ContentScale.Fit dimensions inside the target label canvas. */
    fun computeFitSizePx(imageWidthPx: Int, imageHeightPx: Int, canvasWidthPx: Int, canvasHeightPx: Int): SizePx {
        require(imageWidthPx > 0 && imageHeightPx > 0) {
            "Image dimensions must be positive, got ${imageWidthPx}x$imageHeightPx"
        }
        require(canvasWidthPx > 0 && canvasHeightPx > 0) {
            "Canvas dimensions must be positive, got ${canvasWidthPx}x$canvasHeightPx"
        }
        val ratio = min(
            canvasWidthPx.toFloat() / imageWidthPx.toFloat(),
            canvasHeightPx.toFloat() / imageHeightPx.toFloat()
        )
        return SizePx(
            widthPx = imageWidthPx * ratio,
            heightPx = imageHeightPx * ratio
        )
    }

    /** Updates zoom factor while clamping to the supported [ImageAttachment] range. */
    fun withScale(attachment: ImageAttachment, scale: Float): ImageAttachment {
        require(scale.isFinite()) { "Image scale must be finite, was $scale" }
        val clamped = scale.coerceIn(ImageAttachment.MIN_SCALE, ImageAttachment.MAX_SCALE)
        return attachment.copy(scale = clamped)
    }
}
