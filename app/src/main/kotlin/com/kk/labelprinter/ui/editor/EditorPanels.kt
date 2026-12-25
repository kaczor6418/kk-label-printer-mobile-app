package com.kk.labelprinter.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kk.labelprinter.R
import com.kk.labelprinter.engine.layout.NudgeDirection
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.ui.theme.EditorPalette
import com.kk.labelprinter.ui.theme.SeniorUiMetrics

@Composable
internal fun EditorActivePanel(uiState: EditorUiState, draft: LabelDraft, onAction: (EditorAction) -> Unit) {
    when (uiState.activePanel) {
        EditorPanel.NONE -> Unit
        EditorPanel.ICONS -> IconPickerPanel(
            selectedCategory = uiState.selectedIconCategory,
            selectedIconId = draft.iconId,
            onAction = onAction
        )
        EditorPanel.IMAGE_CONTROLS -> {
            if (uiState.settings.advancedMode && draft.imageAttachment != null) {
                ImageControlsPanel(onAction = onAction)
            }
        }
        EditorPanel.TEXT_STYLE -> {
            if (uiState.settings.advancedMode) {
                TextStylePanel(draft = draft, fontSizeInput = uiState.fontSizeInput, onAction = onAction)
            }
        }
    }
}

@Composable
internal fun PanelHeader(title: String, onClose: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .sizeIn(minWidth = SeniorUiMetrics.MinIconTouchTarget, minHeight = SeniorUiMetrics.MinIconTouchTarget)
                .testTag("btn_close_panel")
        ) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.editor_close_panel))
        }
    }
}

@Composable
private fun ImageControlsPanel(onAction: (EditorAction) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HorizontalDivider()
            PanelHeader(
                title = stringResource(R.string.editor_image_controls),
                onClose = { onAction(EditorAction.ClosePanel) }
            )
            ImageAlignmentRow(onAction = onAction)
            ImageNudgeAndDeleteRow(onAction = onAction)
        }
    }
}

@Composable
private fun ImageAlignmentRow(onAction: (EditorAction) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CompactControlButton(
            label = stringResource(R.string.editor_fit_to_label),
            testTag = "btn_img_fit",
            modifier = Modifier.weight(1f),
            onClick = { onAction(EditorAction.FitImageToLabel) }
        )
        CompactControlButton(
            label = stringResource(R.string.editor_center_vertical),
            testTag = "btn_img_center_v",
            modifier = Modifier.weight(1f),
            onClick = { onAction(EditorAction.CenterImageVertically) }
        )
        CompactControlButton(
            label = stringResource(R.string.editor_center_horizontal),
            testTag = "btn_img_center_h",
            modifier = Modifier.weight(1f),
            onClick = { onAction(EditorAction.CenterImageHorizontally) }
        )
    }
}

@Composable
private fun ImageNudgeAndDeleteRow(onAction: (EditorAction) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NudgeArrowCluster(onNudge = { onAction(EditorAction.NudgeImage(it)) })
        DeleteImageButton(onClick = { onAction(EditorAction.RemoveImage) })
    }
}

@Composable
private fun NudgeArrowCluster(onNudge: (NudgeDirection) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        NudgeArrowButton(
            icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            cdRes = R.string.editor_move_left,
            testTag = "btn_img_move_left",
            onClick = { onNudge(NudgeDirection.LEFT) }
        )
        NudgeArrowButton(
            icon = Icons.Default.KeyboardArrowUp,
            cdRes = R.string.editor_move_up,
            testTag = "btn_img_move_up",
            onClick = { onNudge(NudgeDirection.UP) }
        )
        NudgeArrowButton(
            icon = Icons.Default.KeyboardArrowDown,
            cdRes = R.string.editor_move_down,
            testTag = "btn_img_move_down",
            onClick = { onNudge(NudgeDirection.DOWN) }
        )
        NudgeArrowButton(
            icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            cdRes = R.string.editor_move_right,
            testTag = "btn_img_move_right",
            onClick = { onNudge(NudgeDirection.RIGHT) }
        )
    }
}

@Composable
private fun DeleteImageButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = EditorPalette.DestructiveRed,
            contentColor = EditorPalette.OnDestructiveRed
        ),
        modifier = Modifier
            .sizeIn(minWidth = SeniorUiMetrics.MinIconTouchTarget, minHeight = SeniorUiMetrics.MinIconTouchTarget)
            .testTag("btn_img_delete"),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(20.dp))
        Text(
            text = stringResource(R.string.editor_remove_image),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 6.dp)
        )
    }
}

@Composable
private fun NudgeArrowButton(icon: ImageVector, cdRes: Int, testTag: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .sizeIn(minWidth = SeniorUiMetrics.MinIconTouchTarget, minHeight = SeniorUiMetrics.MinIconTouchTarget)
            .testTag(testTag),
        contentPadding = PaddingValues(0.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Icon(imageVector = icon, contentDescription = stringResource(cdRes), modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun CompactControlButton(label: String, testTag: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .widthIn(min = SeniorUiMetrics.MinIconTouchTarget)
            .heightIn(min = SeniorUiMetrics.MinIconTouchTarget)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}
