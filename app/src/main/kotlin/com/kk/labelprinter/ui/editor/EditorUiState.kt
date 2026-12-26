package com.kk.labelprinter.ui.editor

import androidx.compose.ui.graphics.ImageBitmap
import com.kk.labelprinter.engine.layout.LabelLayoutResult
import com.kk.labelprinter.engine.layout.NudgeDirection
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.engine.model.OffsetPx
import com.kk.labelprinter.protocol.PrinterModel
import com.kk.labelprinter.render.LabelIconCategory
import com.kk.labelprinter.ui.settings.NumericInputState

/** Active bottom panel shown above the editor toolbar. */
enum class EditorPanel {
    NONE,
    ICONS,
    IMAGE_CONTROLS,
    TEXT_STYLE
}

/** Immutable rendered 1-bit label preview ready for Compose display. */
data class RenderedLabelPreview(
    val bitmap: ImageBitmap,
    val widthPx: Int,
    val heightPx: Int,
    val layout: LabelLayoutResult
)

/** Immutable UI state observed by [EditorScreen]. */
data class EditorUiState(
    val settings: AppSettings = AppSettings(),
    val printerModel: PrinterModel = PrinterModel.NIIMBOT_B1,
    val draft: LabelDraft? = null,
    val isEditingText: Boolean = false,
    val activePanel: EditorPanel = EditorPanel.NONE,
    val selectedIconCategory: LabelIconCategory = LabelIconCategory.FRUITS,
    val fontSizeInput: NumericInputState = NumericInputState(AppSettings.DEFAULT_FONT_SIZE_PT.toString()),
    val preview: RenderedLabelPreview? = null,
    val previewGeneration: Long = 0L,
    val showImageLoadError: Boolean = false
)

/** Navigation and platform-launcher callbacks emitted by [EditorScreenContent]. */
data class EditorScreenCallbacks(
    val onBack: () -> Unit = {},
    val onGoToPrint: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onRequestPickImage: () -> Unit = {}
)

/** Explicit user intents emitted from [EditorScreen]. */
sealed interface EditorAction {
    data object StartTextEdit : EditorAction

    data class UpdateText(val text: String) : EditorAction

    data object FinishTextEdit : EditorAction

    data class DragText(val deltaCanvasPx: OffsetPx) : EditorAction

    data class TogglePanel(val panel: EditorPanel) : EditorAction

    data object ClosePanel : EditorAction

    data class SelectIconCategory(val category: LabelIconCategory) : EditorAction

    data class SelectIcon(val iconId: String?) : EditorAction

    data object ToggleDate : EditorAction

    data class ImageImported(val localImagePath: String) : EditorAction

    data object ImageImportFailed : EditorAction

    data object DismissImageError : EditorAction

    data class NudgeImage(val direction: NudgeDirection) : EditorAction

    data object CenterImageVertically : EditorAction

    data object CenterImageHorizontally : EditorAction

    data object FitImageToLabel : EditorAction

    data class TransformImage(val scaleFactor: Float, val panDeltaCanvasPx: OffsetPx) : EditorAction

    data object RemoveImage : EditorAction

    data class SelectFontFamily(val fontFamily: FontFamilyId) : EditorAction

    data object ToggleBold : EditorAction

    data object ToggleItalic : EditorAction

    data object ToggleUnderline : EditorAction

    data class UpdateFontSizeInput(val rawText: String) : EditorAction

    data class StepFontSize(val deltaPt: Int) : EditorAction
}
