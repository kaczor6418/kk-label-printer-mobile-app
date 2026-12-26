package com.kk.labelprinter.ui.gallery

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (item.isMatching) 1f else MISMATCHED_CARD_ALPHA)
            .testTag("gallery_card_${template.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (item.isMatching) {
                MaterialTheme.colorScheme.surfaceContainerLow
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        elevation = CardDefaults.elevatedCardElevation(
            defaultElevation = if (item.isMatching) 6.dp else 1.dp
        )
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
            GalleryTemplateSummary(text = template.text, date = template.formattedDate)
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
            fontWeight = FontWeight.Bold,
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
        shape = RoundedCornerShape(14.dp),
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
                color = Color.White,
                shadowElevation = 3.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                if (preview != null) {
                    Image(
                        bitmap = preview.bitmap,
                        contentDescription = stringResource(R.string.gallery_template_preview_cd),
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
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
private fun GalleryTemplateSummary(text: String, date: String?) {
    val title = text.ifBlank { stringResource(R.string.gallery_untitled_template) }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!date.isNullOrBlank()) {
            Text(
                text = date,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private data class GalleryIconActionSpec(
    val testTag: String,
    val enabled: Boolean,
    val containerColor: Color,
    val contentColor: Color,
    val onClick: () -> Unit
)

@Composable
private fun GalleryCardActionsRow(
    templateId: String,
    isMatching: Boolean,
    onDeleteClick: () -> Unit,
    onEditClick: () -> Unit,
    onPrintClick: () -> Unit
) {
    val deleteSpec = GalleryIconActionSpec(
        testTag = "btn_gallery_delete_$templateId",
        enabled = true,
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        onClick = onDeleteClick
    )
    val editSpec = GalleryIconActionSpec(
        testTag = "btn_gallery_edit_$templateId",
        enabled = isMatching,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        onClick = onEditClick
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GalleryTonalIconAction(spec = deleteSpec, modifier = Modifier.weight(1f)) {
            Icon(
                Icons.Default.Delete,
                contentDescription = stringResource(R.string.action_delete),
                Modifier.size(24.dp)
            )
        }
        GalleryTonalIconAction(spec = editSpec, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.action_edit), Modifier.size(24.dp))
        }
        GalleryPrintIconButton(
            testTag = "btn_gallery_print_$templateId",
            enabled = isMatching,
            onClick = onPrintClick,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun GalleryPrintIconButton(
    testTag: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(0.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 6.dp),
        modifier = modifier
            .widthIn(min = SeniorUiMetrics.MinIconTouchTarget)
            .height(SeniorUiMetrics.MinIconTouchTarget)
            .testTag(testTag)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_ui_print),
            contentDescription = stringResource(R.string.action_print),
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun GalleryTonalIconAction(
    spec: GalleryIconActionSpec,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    FilledTonalButton(
        onClick = spec.onClick,
        enabled = spec.enabled,
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(0.dp),
        elevation = ButtonDefaults.filledTonalButtonElevation(defaultElevation = 3.dp, pressedElevation = 5.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = spec.containerColor,
            contentColor = spec.contentColor
        ),
        modifier = modifier
            .widthIn(min = SeniorUiMetrics.MinIconTouchTarget)
            .height(SeniorUiMetrics.MinIconTouchTarget)
            .testTag(spec.testTag)
    ) {
        icon()
    }
}
