package com.kk.labelprinter.ui.print

import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.protocol.PrinterModel
import com.kk.labelprinter.ui.editor.EditorUiState
import com.kk.labelprinter.ui.editor.RenderedLabelPreview
import com.kk.labelprinter.ui.settings.NumericInputState
import kotlinx.coroutines.flow.StateFlow

/** Bridges graph-scoped session state and negative toggle updates into [PrintViewModel]. */
data class PrintSessionBridge(
    val sessionState: StateFlow<EditorUiState>,
    val setNegative: (Boolean) -> Unit
)

/** Active progress shown inside the print progress modal (`Drukowanie kopii X z Y...`). */
data class PrintJobProgressUi(
    val currentCopy: Int,
    val totalCopies: Int
)

/** Typed print failures mapped to localized PL/EN user-facing messages (Section 5.3). */
sealed interface PrintError {
    data object PrinterDisconnected : PrintError

    data object CommandTimeout : PrintError

    data object CommandRejected : PrintError

    data class PrintStalled(val printedPages: Int, val totalPages: Int) : PrintError

    data object GenericFailure : PrintError
}

/** Immutable UI state observed by [PrintScreen]. */
data class PrintUiState(
    val labelSpec: LabelSpec = LabelSpec.RECT_50X30,
    val printerModel: PrinterModel = PrinterModel.NIIMBOT_B1,
    val advancedMode: Boolean = false,
    val copies: Int = DEFAULT_COPIES,
    val copiesInput: NumericInputState = NumericInputState(DEFAULT_COPIES.toString()),
    val isNegative: Boolean = false,
    val isEmptyLabel: Boolean = false,
    val preview: RenderedLabelPreview? = null,
    val progress: PrintJobProgressUi? = null,
    val isCancelling: Boolean = false,
    val isSavingTemplate: Boolean = false,
    val error: PrintError? = null,
    val showPrintSuccess: Boolean = false,
    val showTemplateSaved: Boolean = false
) {
    val isPrinting: Boolean
        get() = progress != null

    val isBusy: Boolean
        get() = isPrinting || isCancelling

    val canPrint: Boolean
        get() = !isBusy && !copiesInput.isInvalid && !isEmptyLabel

    companion object {
        const val MIN_COPIES: Int = 1
        const val MAX_COPIES: Int = 99
        const val DEFAULT_COPIES: Int = 1
    }
}

/** Navigation callbacks emitted from [PrintScreenContent]. */
data class PrintScreenCallbacks(
    val onBack: () -> Unit = {}
)

/** Explicit user intents emitted from [PrintScreen]. */
sealed interface PrintAction {
    data class StepCopies(val delta: Int) : PrintAction

    data class UpdateCopiesInput(val rawText: String) : PrintAction

    data class ToggleNegative(val isNegative: Boolean) : PrintAction

    data object ExecutePrint : PrintAction

    data object CancelPrint : PrintAction

    data object RetryPrint : PrintAction

    data object DismissError : PrintAction

    data object SaveTemplate : PrintAction

    data object DismissPrintSuccess : PrintAction

    data object DismissTemplateSaved : PrintAction
}
