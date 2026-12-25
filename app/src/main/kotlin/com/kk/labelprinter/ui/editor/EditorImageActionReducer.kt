package com.kk.labelprinter.ui.editor

import com.kk.labelprinter.engine.layout.ImageTransformEngine
import com.kk.labelprinter.engine.model.ImageAttachment

internal fun reduceEditorImageAction(state: EditorUiState, action: EditorAction): EditorReductionResult =
    when (action) {
        is EditorAction.ImageImported -> handleImageImported(state, action.localImagePath)
        EditorAction.ImageImportFailed -> EditorReductionResult(state.copy(showImageLoadError = true))
        EditorAction.DismissImageError -> EditorReductionResult(state.copy(showImageLoadError = false))
        EditorAction.RemoveImage -> handleRemoveImage(state)
        else -> EditorReductionResult(applyImageTransform(state, action))
    }

private fun handleImageImported(state: EditorUiState, localImagePath: String): EditorReductionResult {
    val draft = state.draft
    return if (draft == null || !state.settings.advancedMode) {
        EditorReductionResult(state, obsoleteDraftImagePath = localImagePath)
    } else {
        val oldPath = draft.imageAttachment?.localImagePath?.takeIf { it != localImagePath }
        val next = state.copy(
            draft = draft.copy(imageAttachment = ImageAttachment(localImagePath)),
            activePanel = EditorPanel.IMAGE_CONTROLS,
            isEditingText = false,
            showImageLoadError = false
        )
        EditorReductionResult(next, obsoleteDraftImagePath = oldPath)
    }
}

private fun handleRemoveImage(state: EditorUiState): EditorReductionResult {
    val draft = state.draft
    val oldPath = draft?.imageAttachment?.localImagePath
    return if (draft == null || !state.settings.advancedMode || oldPath == null) {
        EditorReductionResult(state)
    } else {
        val nextPanel = if (state.activePanel == EditorPanel.IMAGE_CONTROLS) EditorPanel.NONE else state.activePanel
        EditorReductionResult(
            nextState = state.copy(draft = draft.copy(imageAttachment = null), activePanel = nextPanel),
            obsoleteDraftImagePath = oldPath
        )
    }
}

private fun applyImageTransform(state: EditorUiState, action: EditorAction): EditorUiState {
    val draft = state.draft
    val attachment = draft?.imageAttachment
    return if (draft == null || attachment == null || !state.settings.advancedMode) {
        state
    } else {
        val updated = when (action) {
            is EditorAction.NudgeImage -> ImageTransformEngine.nudge(
                attachment = attachment,
                direction = action.direction,
                stepPx = state.settings.imageNudgeStepPx
            )
            EditorAction.CenterImageVertically -> ImageTransformEngine.centerVertically(attachment)
            EditorAction.CenterImageHorizontally -> ImageTransformEngine.centerHorizontally(attachment)
            EditorAction.FitImageToLabel -> ImageTransformEngine.fitToLabel(attachment)
            is EditorAction.TransformImage -> applyValidatedTransform(attachment, action)
            else -> attachment
        }
        state.copy(draft = draft.copy(imageAttachment = updated))
    }
}

private fun applyValidatedTransform(attachment: ImageAttachment, action: EditorAction.TransformImage): ImageAttachment {
    val validScale = action.scaleFactor.isFinite() && action.scaleFactor > 0f
    val validPan = action.panDeltaCanvasPx.x.isFinite() && action.panDeltaCanvasPx.y.isFinite()
    return if (!validScale || !validPan) {
        attachment
    } else {
        val scaled = ImageTransformEngine.withScale(attachment, attachment.scale * action.scaleFactor)
        scaled.copy(
            offsetX = scaled.offsetX + action.panDeltaCanvasPx.x,
            offsetY = scaled.offsetY + action.panDeltaCanvasPx.y
        )
    }
}
