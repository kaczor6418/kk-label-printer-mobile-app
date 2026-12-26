package com.kk.labelprinter.ui.editor

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kk.labelprinter.R
import com.kk.labelprinter.ui.theme.EditorPalette
import com.kk.labelprinter.ui.theme.SeniorUiMetrics

private data class ToolbarButtonColors(
    val container: Color,
    val content: Color
)

private data class ToolbarButtonFrameSpec(
    val label: String,
    val colors: ToolbarButtonColors,
    val testTag: String
)

private data class ToolbarIconButtonSpec(
    val label: String,
    @DrawableRes val iconRes: Int,
    val selected: Boolean,
    val testTag: String
)

/** Material Design 3 elevated bottom toolbar floating above the IME keyboard. */
@Composable
internal fun FloatingEditorToolbar(
    hasDate: Boolean,
    advancedMode: Boolean,
    activePanel: EditorPanel,
    onAction: (EditorAction) -> Unit,
    onRequestPickImage: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ToolbarIconActionButton(
                spec = ToolbarIconButtonSpec(
                    label = stringResource(R.string.action_icons),
                    iconRes = R.drawable.ic_ui_icons_grid,
                    selected = activePanel == EditorPanel.ICONS,
                    testTag = "btn_toggle_icons"
                ),
                modifier = Modifier.weight(1f),
                onClick = { onAction(EditorAction.TogglePanel(EditorPanel.ICONS)) }
            )
            DateToggleToolbarButton(
                hasDate = hasDate,
                modifier = Modifier.weight(1f),
                onClick = { onAction(EditorAction.ToggleDate) }
            )
            if (advancedMode) {
                AdvancedToolbarButtons(activePanel, onAction, onRequestPickImage)
            }
        }
    }
}

@Composable
private fun RowScope.AdvancedToolbarButtons(
    activePanel: EditorPanel,
    onAction: (EditorAction) -> Unit,
    onRequestPickImage: () -> Unit
) {
    ToolbarIconActionButton(
        spec = ToolbarIconButtonSpec(
            label = stringResource(R.string.action_add_image),
            iconRes = R.drawable.ic_ui_image,
            selected = activePanel == EditorPanel.IMAGE_CONTROLS,
            testTag = "btn_add_image"
        ),
        modifier = Modifier.weight(1f),
        onClick = onRequestPickImage
    )
    ToolbarIconActionButton(
        spec = ToolbarIconButtonSpec(
            label = stringResource(R.string.action_text_style),
            iconRes = R.drawable.ic_ui_text_style,
            selected = activePanel == EditorPanel.TEXT_STYLE,
            testTag = "btn_text_style"
        ),
        modifier = Modifier.weight(1f),
        onClick = { onAction(EditorAction.TogglePanel(EditorPanel.TEXT_STYLE)) }
    )
}

@Composable
private fun DateToggleToolbarButton(hasDate: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = if (hasDate) {
        ToolbarButtonColors(
            container = EditorPalette.DestructiveRed,
            content = EditorPalette.OnDestructiveRed
        )
    } else {
        ToolbarButtonColors(
            container = MaterialTheme.colorScheme.surfaceContainerLowest,
            content = MaterialTheme.colorScheme.onSurface
        )
    }
    val label = stringResource(if (hasDate) R.string.action_remove_date else R.string.action_add_date)

    ToolbarButtonFrame(
        spec = ToolbarButtonFrameSpec(label = label, colors = colors, testTag = "btn_toggle_date"),
        modifier = modifier,
        onClick = onClick
    ) {
        Icon(imageVector = Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun ToolbarIconActionButton(spec: ToolbarIconButtonSpec, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = if (spec.selected) {
        ToolbarButtonColors(
            container = MaterialTheme.colorScheme.primaryContainer,
            content = MaterialTheme.colorScheme.onPrimaryContainer
        )
    } else {
        ToolbarButtonColors(
            container = MaterialTheme.colorScheme.surfaceContainerLowest,
            content = MaterialTheme.colorScheme.onSurface
        )
    }

    ToolbarButtonFrame(
        spec = ToolbarButtonFrameSpec(label = spec.label, colors = colors, testTag = spec.testTag),
        modifier = modifier,
        onClick = onClick
    ) {
        Icon(painter = painterResource(spec.iconRes), contentDescription = null, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun ToolbarButtonFrame(
    spec: ToolbarButtonFrameSpec,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier
            .widthIn(min = SeniorUiMetrics.MinIconTouchTarget)
            .heightIn(min = SeniorUiMetrics.MinActionButtonHeight)
            .testTag(spec.testTag),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
        elevation = ButtonDefaults.filledTonalButtonElevation(defaultElevation = 1.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = spec.colors.container,
            contentColor = spec.colors.content
        )
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            icon()
            Text(
                text = spec.label,
                fontSize = 13.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
