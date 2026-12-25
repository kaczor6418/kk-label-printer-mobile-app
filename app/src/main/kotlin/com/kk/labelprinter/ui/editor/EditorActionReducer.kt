package com.kk.labelprinter.ui.editor

import com.kk.labelprinter.engine.date.DateFormatter
import com.kk.labelprinter.engine.layout.LabelLayoutEngine
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.engine.model.OffsetPx
import com.kk.labelprinter.render.LabelBitmapRenderer
import com.kk.labelprinter.ui.settings.NumericInputState
import java.time.LocalDate

private const val MAX_FONT_INPUT_CHARS: Int = 3

internal data class EditorReductionResult(
    val nextState: EditorUiState,
    val obsoleteDraftImagePath: String? = null
)

internal object EditorActionReducer {
    fun reduce(
        state: EditorUiState,
        action: EditorAction,
        renderer: LabelBitmapRenderer,
        currentDateProvider: () -> LocalDate
    ): EditorReductionResult = when (action) {
        EditorAction.StartTextEdit,
        is EditorAction.UpdateText,
        EditorAction.FinishTextEdit,
        is EditorAction.DragText -> reduceTextAction(state, action, renderer)
        is EditorAction.TogglePanel,
        EditorAction.ClosePanel,
        is EditorAction.SelectIconCategory,
        is EditorAction.SelectIcon,
        EditorAction.ToggleDate -> reducePanelOrMetaAction(state, action, currentDateProvider)
        is EditorAction.ImageImported,
        EditorAction.ImageImportFailed,
        EditorAction.DismissImageError,
        is EditorAction.NudgeImage,
        EditorAction.CenterImageVertically,
        EditorAction.CenterImageHorizontally,
        EditorAction.FitImageToLabel,
        is EditorAction.TransformImage,
        EditorAction.RemoveImage -> reduceEditorImageAction(state, action)
        is EditorAction.SelectFontFamily,
        EditorAction.ToggleBold,
        EditorAction.ToggleItalic,
        EditorAction.ToggleUnderline,
        is EditorAction.UpdateFontSizeInput,
        is EditorAction.StepFontSize -> EditorReductionResult(reduceStyleAction(state, action))
    }

    fun isAdvancedOnly(panel: EditorPanel): Boolean =
        panel == EditorPanel.IMAGE_CONTROLS || panel == EditorPanel.TEXT_STYLE
}

private fun reduceTextAction(
    state: EditorUiState,
    action: EditorAction,
    renderer: LabelBitmapRenderer
): EditorReductionResult {
    val draft = state.draft ?: return EditorReductionResult(state)
    val next = when (action) {
        EditorAction.StartTextEdit -> state.copy(isEditingText = true, activePanel = EditorPanel.NONE)
        is EditorAction.UpdateText -> state.copy(draft = draft.copy(text = action.text))
        EditorAction.FinishTextEdit -> state.copy(
            draft = LabelLayoutEngine.recenterAfterTextEdit(draft),
            isEditingText = false
        )
        is EditorAction.DragText -> applyDrag(state, draft, action.deltaCanvasPx, renderer)
        else -> state
    }
    return EditorReductionResult(next)
}

private fun reducePanelOrMetaAction(
    state: EditorUiState,
    action: EditorAction,
    currentDateProvider: () -> LocalDate
): EditorReductionResult {
    val draft = state.draft ?: return EditorReductionResult(state)
    val next = when (action) {
        is EditorAction.TogglePanel -> togglePanel(state, draft, action.panel)
        EditorAction.ClosePanel -> state.copy(activePanel = EditorPanel.NONE)
        is EditorAction.SelectIconCategory -> state.copy(selectedIconCategory = action.category)
        is EditorAction.SelectIcon -> {
            val nextIconId = if (action.iconId == null || draft.iconId == action.iconId) null else action.iconId
            state.copy(draft = draft.copy(iconId = nextIconId, textOffsetPx = OffsetPx(), isTextManuallyMoved = false))
        }
        EditorAction.ToggleDate -> {
            val nextDate = if (draft.formattedDate == null) {
                DateFormatter.format(currentDateProvider(), state.settings)
            } else {
                null
            }
            state.copy(draft = draft.copy(formattedDate = nextDate))
        }
        else -> state
    }
    return EditorReductionResult(next)
}

private fun reduceStyleAction(state: EditorUiState, action: EditorAction): EditorUiState {
    val draft = state.draft
    return if (draft == null || !state.settings.advancedMode) {
        state
    } else {
        when (action) {
            is EditorAction.SelectFontFamily -> state.copy(draft = draft.copy(fontFamily = action.fontFamily))
            EditorAction.ToggleBold -> state.copy(draft = draft.copy(isBold = !draft.isBold))
            EditorAction.ToggleItalic -> state.copy(draft = draft.copy(isItalic = !draft.isItalic))
            EditorAction.ToggleUnderline -> state.copy(draft = draft.copy(isUnderline = !draft.isUnderline))
            is EditorAction.UpdateFontSizeInput -> updateFontSizeInput(state, draft, action.rawText)
            is EditorAction.StepFontSize -> stepFontSize(state, draft, action.deltaPt)
            else -> state
        }
    }
}

private fun applyDrag(
    state: EditorUiState,
    draft: LabelDraft,
    deltaPx: OffsetPx,
    renderer: LabelBitmapRenderer
): EditorUiState = if (!state.settings.advancedMode || draft.text.isBlank()) {
    state
} else {
    val updated = LabelLayoutEngine.applyTextDrag(
        draft = draft,
        deltaPx = deltaPx,
        printerModel = state.printerModel,
        advancedMode = true,
        textMeasurer = renderer.createTextMeasurer()
    )
    state.copy(draft = updated)
}

private fun togglePanel(state: EditorUiState, draft: LabelDraft, panel: EditorPanel): EditorUiState {
    val blocked = (EditorActionReducer.isAdvancedOnly(panel) && !state.settings.advancedMode) ||
        (panel == EditorPanel.IMAGE_CONTROLS && draft.imageAttachment == null)
    return if (blocked) {
        state
    } else {
        val nextDraft = if (state.isEditingText) LabelLayoutEngine.recenterAfterTextEdit(draft) else draft
        val nextPanel = if (state.activePanel == panel) EditorPanel.NONE else panel
        state.copy(draft = nextDraft, isEditingText = false, activePanel = nextPanel)
    }
}

private fun updateFontSizeInput(state: EditorUiState, draft: LabelDraft, rawText: String): EditorUiState {
    val digits = rawText.filter(Char::isDigit).take(MAX_FONT_INPUT_CHARS)
    val parsed = digits.toIntOrNull()
    val isInRange = parsed != null && parsed in AppSettings.MIN_FONT_SIZE_PT..AppSettings.MAX_FONT_SIZE_PT
    val nextDraft = if (isInRange) draft.copy(fontSizePt = requireNotNull(parsed)) else draft
    return state.copy(
        fontSizeInput = NumericInputState(text = digits, isInvalid = !isInRange),
        draft = nextDraft
    )
}

private fun stepFontSize(state: EditorUiState, draft: LabelDraft, deltaPt: Int): EditorUiState {
    val nextPt = (draft.fontSizePt + deltaPt)
        .coerceIn(AppSettings.MIN_FONT_SIZE_PT, AppSettings.MAX_FONT_SIZE_PT)
    return state.copy(
        draft = draft.copy(fontSizePt = nextPt),
        fontSizeInput = NumericInputState(text = nextPt.toString(), isInvalid = false)
    )
}
