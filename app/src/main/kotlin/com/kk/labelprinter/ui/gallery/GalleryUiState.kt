package com.kk.labelprinter.ui.gallery

import com.kk.labelprinter.data.templates.SavedTemplate
import com.kk.labelprinter.ui.editor.RenderedLabelPreview

/** Display item pairing a frozen [SavedTemplate], roll-match flag, and rendered 1-bit thumbnail. */
data class GalleryItemUi(
    val template: SavedTemplate,
    val isMatching: Boolean,
    val preview: RenderedLabelPreview? = null
)

/** Immutable UI state observed by [GalleryScreen]. */
data class GalleryUiState(
    val activeLabelSpecId: String? = null,
    val items: List<GalleryItemUi> = emptyList(),
    val pendingDeleteTemplateId: String? = null,
    val isLoading: Boolean = true
)

/** Navigation callbacks emitted from [GalleryScreenContent]. */
data class GalleryScreenCallbacks(
    val onBack: () -> Unit = {},
    val onOpenEditor: (String) -> Unit = {},
    val onOpenPrint: () -> Unit = {}
)

/** Explicit user intents emitted from [GalleryScreen]. */
sealed interface GalleryAction {
    data class RequestDelete(val templateId: String) : GalleryAction

    data object DismissDelete : GalleryAction

    data object ConfirmDelete : GalleryAction

    data class EditTemplate(val templateId: String, val onReady: (String) -> Unit) : GalleryAction

    data class PrintTemplate(val templateId: String, val onReady: () -> Unit) : GalleryAction
}
