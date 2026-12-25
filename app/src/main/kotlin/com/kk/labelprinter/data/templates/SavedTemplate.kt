package com.kk.labelprinter.data.templates

import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.engine.model.ImageAttachment
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.engine.model.OffsetPx

/** Immutable domain representation of a frozen label template stored in Room (Section 4.2). */
data class SavedTemplate(
    val id: String,
    val labelSpecId: String,
    val text: String,
    val fontFamily: FontFamilyId,
    val fontSizePt: Int,
    val isBold: Boolean,
    val isItalic: Boolean,
    val isUnderline: Boolean,
    val textOffsetPx: OffsetPx,
    val isTextManuallyMoved: Boolean,
    val iconId: String?,
    val formattedDate: String?,
    val imageAttachment: ImageAttachment?,
    val isNegative: Boolean,
    val createdAt: Long
) {
    /** Converts this frozen template into an editable [LabelDraft] using [copiedImagePath] if present. */
    fun toLabelDraft(copiedImagePath: String? = imageAttachment?.localImagePath): LabelDraft {
        val attachment = imageAttachment?.let { current ->
            copiedImagePath?.let { path ->
                current.copy(localImagePath = path)
            }
        }
        return LabelDraft(
            labelSpecId = labelSpecId,
            text = text,
            fontFamily = fontFamily,
            fontSizePt = fontSizePt,
            isBold = isBold,
            isItalic = isItalic,
            isUnderline = isUnderline,
            textOffsetPx = textOffsetPx,
            isTextManuallyMoved = isTextManuallyMoved,
            iconId = iconId,
            formattedDate = formattedDate,
            imageAttachment = attachment,
            isNegative = isNegative
        )
    }
}

/** Gallery list item pairing a [SavedTemplate] with whether it matches the active label roll. */
data class GalleryTemplateItem(
    val template: SavedTemplate,
    val isMatching: Boolean
)
