package com.kk.labelprinter.ui.gallery

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kk.labelprinter.R
import com.kk.labelprinter.engine.catalog.LabelSpecCatalog
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.ui.common.resolveLabelComposeShape
import com.kk.labelprinter.ui.common.shortDimensionsLabel
import com.kk.labelprinter.ui.editor.RenderedLabelPreview
import com.kk.labelprinter.ui.theme.SeniorUiMetrics

private const val MISMATCHED_CARD_ALPHA: Float = 0.50f

@Composable
internal fun GalleryTemplateCard(
    item: GalleryItemUi,
    onDeleteClick: () -> Unit,
    onEditClick: () -> Unit,
    onPrintClick: () -> Unit
) {
    val template = item.template
    val spec = remember(template.labelSpecId) {
        LabelSpecCatalog.findById(template.labelSpecId) ?: LabelSpec.RECT_50X30
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (item.isMatching) 1f else MISMATCHED_CARD_ALPHA)
            .testTag("gallery_card_${template.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (item.isMatching) {
                MaterialTheme.colorScheme.surfaceContainerLow
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!item.isMatching) {
                MismatchedSizeBadge(templateId = template.id, spec = spec)
            }
            GalleryTemplatePreview(spec = spec, preview = item.preview)
            GalleryTemplateSummary(text = template.text, spec = spec, date = template.formattedDate)
            GalleryCardActionsRow(
                templateId = template.id,
                isMatching = item.isMatching,
                onDeleteClick = onDeleteClick,
                onEditClick = onEditClick,
                onPrintClick = onPrintClick
            )
        }
    }
}

@Composable
private fun MismatchedSizeBadge(templateId: String, spec: LabelSpec) {
    Surface(
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.testTag("gallery_mismatch_badge_$templateId")
    ) {
        Text(
            text = stringResource(R.string.gallery_mismatch_badge, spec.shortDimensionsLabel()),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun GalleryTemplatePreview(spec: LabelSpec, preview: RenderedLabelPreview?) {
    val aspectRatio = spec.widthMm.toFloat() / spec.heightMm.toFloat()
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 84.dp, max = 116.dp)
                .padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            val shape = resolveLabelComposeShape(spec, maxWidth, maxHeight)
            Surface(
                modifier = Modifier
                    .aspectRatio(aspectRatio, matchHeightConstraintsFirst = aspectRatio < 1f)
                    .fillMaxWidth(),
                shape = shape,
                color = if (preview != null) Color.Transparent else Color.White,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                if (preview != null) {
                    Image(
                        bitmap = preview.bitmap,
                        contentDescription = stringResource(R.string.gallery_template_preview_cd),
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(shape)
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryTemplateSummary(text: String, spec: LabelSpec, date: String?) {
    val title = text.ifBlank { stringResource(R.string.gallery_untitled_template) }
    val subtitle = buildString {
        append(spec.shortDimensionsLabel())
        if (!date.isNullOrBlank()) {
            append(" • ")
            append(date)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun GalleryCardActionsRow(
    templateId: String,
    isMatching: Boolean,
    onDeleteClick: () -> Unit,
    onEditClick: () -> Unit,
    onPrintClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconButton(
            onClick = onDeleteClick,
            modifier = Modifier
                .size(SeniorUiMetrics.MinIconTouchTarget)
                .testTag("btn_gallery_delete_$templateId")
        ) {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = stringResource(R.string.action_delete),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        GalleryEditActionButton(templateId = templateId, enabled = isMatching, onClick = onEditClick)
        GalleryPrintActionButton(templateId = templateId, enabled = isMatching, onClick = onPrintClick)
    }
}

@Composable
private fun GalleryEditActionButton(templateId: String, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        modifier = Modifier
            .height(SeniorUiMetrics.MinIconTouchTarget)
            .testTag("btn_gallery_edit_$templateId")
    ) {
        Icon(imageVector = Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = stringResource(R.string.action_edit), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun GalleryPrintActionButton(templateId: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
        modifier = Modifier
            .height(SeniorUiMetrics.MinIconTouchTarget)
            .testTag("btn_gallery_print_$templateId")
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_ui_print),
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = stringResource(R.string.action_print), style = MaterialTheme.typography.labelLarge)
    }
}
