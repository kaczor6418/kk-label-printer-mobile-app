package com.kk.labelprinter.ui.editor

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.engine.model.OffsetPx

internal fun buildCanvasGestureModifier(
    labelShape: Shape,
    isImageManipulating: Boolean,
    canDragText: Boolean,
    callbacks: CanvasGestureCallbacks
): Modifier {
    val base = Modifier
        .fillMaxSize()
        .clip(labelShape)
    return if (isImageManipulating) {
        base.pointerInput(isImageManipulating) {
            detectTransformGestures { _, pan, zoom, _ ->
                val delta = screenOffsetToCanvasOffset(pan, size, callbacks.previewProvider())
                callbacks.onAction(EditorAction.TransformImage(scaleFactor = zoom, panDeltaCanvasPx = delta))
            }
        }
    } else {
        base
            .pointerInput(isImageManipulating) {
                detectTapGestures { tapOffset ->
                    val shouldSelectImage = shouldTapSelectImage(
                        tapOffset = tapOffset,
                        surfaceSize = size,
                        preview = callbacks.previewProvider(),
                        draft = callbacks.draftProvider(),
                        advancedMode = callbacks.isAdvancedProvider()
                    )
                    if (shouldSelectImage) {
                        callbacks.onAction(EditorAction.TogglePanel(EditorPanel.IMAGE_CONTROLS))
                    } else if (!callbacks.isEditingProvider()) {
                        callbacks.onAction(EditorAction.StartTextEdit)
                    }
                }
            }
            .then(
                if (canDragText) {
                    Modifier.pointerInput(canDragText) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val delta = screenOffsetToCanvasOffset(dragAmount, size, callbacks.previewProvider())
                            callbacks.onAction(EditorAction.DragText(delta))
                        }
                    }
                } else {
                    Modifier
                }
            )
    }
}

internal fun shouldTapSelectImage(
    tapOffset: Offset,
    surfaceSize: IntSize,
    preview: RenderedLabelPreview?,
    draft: LabelDraft,
    advancedMode: Boolean
): Boolean {
    val canHitTest = advancedMode &&
        draft.imageAttachment != null &&
        draft.text.isNotBlank() &&
        surfaceSize.width > 0 &&
        surfaceSize.height > 0
    val bounds = if (canHitTest) preview?.layout?.textLayout?.bounds else null
    return if (preview == null || bounds == null) {
        false
    } else {
        val canvasX = tapOffset.x * (preview.widthPx.toFloat() / surfaceSize.width.toFloat())
        val canvasY = tapOffset.y * (preview.heightPx.toFloat() / surfaceSize.height.toFloat())
        val hitText = canvasX in bounds.left..bounds.right && canvasY in bounds.top..bounds.bottom
        !hitText
    }
}

internal fun screenOffsetToCanvasOffset(
    screenDelta: Offset,
    surfaceSize: IntSize,
    preview: RenderedLabelPreview?
): OffsetPx = if (preview == null || surfaceSize.width == 0 || surfaceSize.height == 0) {
    OffsetPx(screenDelta.x, screenDelta.y)
} else {
    val scaleX = preview.widthPx.toFloat() / surfaceSize.width.toFloat()
    val scaleY = preview.heightPx.toFloat() / surfaceSize.height.toFloat()
    OffsetPx(x = screenDelta.x * scaleX, y = screenDelta.y * scaleY)
}
