package com.kk.labelprinter.ui.navigation

/** Navigation route constants for KK Label Printer. */
object AppRoutes {
    const val START: String = "start"
    const val SETTINGS: String = "settings"
    const val PRINT: String = "print"
    const val EDITOR_BASE: String = "editor"
    const val GALLERY_BASE: String = "gallery"
    const val ARG_LABEL_SPEC_ID: String = "labelSpecId"
    const val EDITOR: String = "$EDITOR_BASE/{$ARG_LABEL_SPEC_ID}"
    const val GALLERY: String = "$GALLERY_BASE/{$ARG_LABEL_SPEC_ID}"

    fun editorRoute(labelSpecId: String): String = "$EDITOR_BASE/$labelSpecId"

    fun galleryRoute(labelSpecId: String): String = "$GALLERY_BASE/$labelSpecId"
}
