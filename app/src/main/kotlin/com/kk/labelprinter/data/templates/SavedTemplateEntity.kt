package com.kk.labelprinter.data.templates

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.engine.model.ImageAttachment
import com.kk.labelprinter.engine.model.OffsetPx

/** Room table storing frozen label templates independent of subsequent [AppSettings] changes. */
@Entity(tableName = "saved_templates")
data class SavedTemplateEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "label_spec_id")
    val labelSpecId: String,
    @ColumnInfo(name = "text")
    val text: String,
    @ColumnInfo(name = "font_family")
    val fontFamily: String,
    @ColumnInfo(name = "font_size_pt")
    val fontSizePt: Int,
    @ColumnInfo(name = "is_bold")
    val isBold: Boolean,
    @ColumnInfo(name = "is_italic")
    val isItalic: Boolean,
    @ColumnInfo(name = "is_underline")
    val isUnderline: Boolean,
    @ColumnInfo(name = "text_offset_x")
    val textOffsetX: Float,
    @ColumnInfo(name = "text_offset_y")
    val textOffsetY: Float,
    @ColumnInfo(name = "is_text_manually_moved")
    val isTextManuallyMoved: Boolean,
    @ColumnInfo(name = "icon_id")
    val iconId: String?,
    @ColumnInfo(name = "formatted_date")
    val formattedDate: String?,
    @ColumnInfo(name = "image_path")
    val imagePath: String?,
    @ColumnInfo(name = "image_scale")
    val imageScale: Float,
    @ColumnInfo(name = "image_offset_x")
    val imageOffsetX: Float,
    @ColumnInfo(name = "image_offset_y")
    val imageOffsetY: Float,
    @ColumnInfo(name = "is_negative")
    val isNegative: Boolean,
    @ColumnInfo(name = "created_at")
    val createdAt: Long
) {
    /** Maps this persisted entity into an immutable domain [SavedTemplate]. */
    fun toDomain(): SavedTemplate {
        val resolvedFont = FontFamilyId.entries.firstOrNull { it.name == fontFamily }
            ?: FontFamilyId.ATKINSON_HYPERLEGIBLE
        val safeFontSizePt = fontSizePt.coerceIn(AppSettings.MIN_FONT_SIZE_PT, AppSettings.MAX_FONT_SIZE_PT)
        val attachment = imagePath?.let { path ->
            val safeScale = if (imageScale.isFinite()) {
                imageScale.coerceIn(ImageAttachment.MIN_SCALE, ImageAttachment.MAX_SCALE)
            } else {
                ImageAttachment.DEFAULT_SCALE
            }
            ImageAttachment(
                localImagePath = path,
                scale = safeScale,
                offsetX = imageOffsetX,
                offsetY = imageOffsetY
            )
        }
        return SavedTemplate(
            id = id,
            labelSpecId = labelSpecId,
            text = text,
            fontFamily = resolvedFont,
            fontSizePt = safeFontSizePt,
            isBold = isBold,
            isItalic = isItalic,
            isUnderline = isUnderline,
            textOffsetPx = OffsetPx(x = textOffsetX, y = textOffsetY),
            isTextManuallyMoved = isTextManuallyMoved,
            iconId = iconId,
            formattedDate = formattedDate,
            imageAttachment = attachment,
            isNegative = isNegative,
            createdAt = createdAt
        )
    }

    companion object {
        /** Converts a domain [SavedTemplate] into a Room [SavedTemplateEntity]. */
        fun fromDomain(template: SavedTemplate): SavedTemplateEntity = SavedTemplateEntity(
            id = template.id,
            labelSpecId = template.labelSpecId,
            text = template.text,
            fontFamily = template.fontFamily.name,
            fontSizePt = template.fontSizePt,
            isBold = template.isBold,
            isItalic = template.isItalic,
            isUnderline = template.isUnderline,
            textOffsetX = template.textOffsetPx.x,
            textOffsetY = template.textOffsetPx.y,
            isTextManuallyMoved = template.isTextManuallyMoved,
            iconId = template.iconId,
            formattedDate = template.formattedDate,
            imagePath = template.imageAttachment?.localImagePath,
            imageScale = template.imageAttachment?.scale ?: ImageAttachment.DEFAULT_SCALE,
            imageOffsetX = template.imageAttachment?.offsetX ?: 0f,
            imageOffsetY = template.imageAttachment?.offsetY ?: 0f,
            isNegative = template.isNegative,
            createdAt = template.createdAt
        )
    }
}
