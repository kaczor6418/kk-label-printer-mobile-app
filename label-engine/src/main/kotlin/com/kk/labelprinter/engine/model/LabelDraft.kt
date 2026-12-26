package com.kk.labelprinter.engine.model

/** Pixel displacement relative to the centered position in label canvas coordinates. */
data class OffsetPx(
    val x: Float = 0f,
    val y: Float = 0f
)

/** Background gallery image attached to a label draft (Section 4.2). */
data class ImageAttachment(
    val localImagePath: String,
    val scale: Float = DEFAULT_SCALE,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f
) {
    init {
        require(scale.isFinite() && scale in MIN_SCALE..MAX_SCALE) {
            "Image scale must be finite and in $MIN_SCALE..$MAX_SCALE, was $scale"
        }
    }

    companion object {
        const val MIN_SCALE: Float = 0.1f
        const val MAX_SCALE: Float = 5.0f
        const val DEFAULT_SCALE: Float = 1.0f
    }
}

/** Mutable-by-copy working state of a label being edited (Section 4.2). */
data class LabelDraft(
    val labelSpecId: String,
    val text: String = "",
    val fontFamily: FontFamilyId,
    val fontSizePt: Int,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val textOffsetPx: OffsetPx = OffsetPx(),
    val isTextManuallyMoved: Boolean = false,
    val iconId: String? = null,
    val formattedDate: String? = null,
    val imageAttachment: ImageAttachment? = null,
    val isNegative: Boolean = false
) {
    init {
        require(fontSizePt in AppSettings.MIN_FONT_SIZE_PT..AppSettings.MAX_FONT_SIZE_PT) {
            "fontSizePt must be in ${AppSettings.MIN_FONT_SIZE_PT}..${AppSettings.MAX_FONT_SIZE_PT}, was $fontSizePt"
        }
    }

    /** True when the label has no printable content (blank text, no icon, no date, and no image). */
    val isEmpty: Boolean
        get() = text.isBlank() && iconId == null && formattedDate == null && imageAttachment == null

    companion object {
        /** Initializes a new draft from current global defaults in [settings]. */
        fun fromSettings(labelSpecId: String, settings: AppSettings): LabelDraft = LabelDraft(
            labelSpecId = labelSpecId,
            fontFamily = settings.defaultFontFamily,
            fontSizePt = settings.defaultFontSizePt
        )
    }
}
