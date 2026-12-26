package com.kk.labelprinter.ui.editor

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kk.labelprinter.R
import com.kk.labelprinter.ui.theme.SeniorUiMetrics

private data class ToolbarItemColors(
    val indicator: Color,
    val iconTint: Color,
    val labelColor: Color
)

private data class ToolbarItemSpec(
    val label: String,
    val colors: ToolbarItemColors,
    val testTag: String
)

private data class ToolbarIconButtonSpec(
    val label: String,
    @DrawableRes val iconRes: Int,
    val selected: Boolean,
    val testTag: String
)

/** Material Design 3 NavigationBar-styled bottom toolbar floating above the IME keyboard. */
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
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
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
        ToolbarItemColors(
            indicator = MaterialTheme.colorScheme.errorContainer,
            iconTint = MaterialTheme.colorScheme.onErrorContainer,
            labelColor = MaterialTheme.colorScheme.error
        )
    } else {
        ToolbarItemColors(
            indicator = Color.Transparent,
            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    val label = stringResource(if (hasDate) R.string.action_remove_date else R.string.action_add_date)

    ToolbarNavigationItem(
        spec = ToolbarItemSpec(label = label, colors = colors, testTag = "btn_toggle_date"),
        modifier = modifier,
        onClick = onClick
    ) {
        Icon(imageVector = Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun ToolbarIconActionButton(spec: ToolbarIconButtonSpec, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = if (spec.selected) {
        ToolbarItemColors(
            indicator = MaterialTheme.colorScheme.secondaryContainer,
            iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
            labelColor = MaterialTheme.colorScheme.onSurface
        )
    } else {
        ToolbarItemColors(
            indicator = Color.Transparent,
            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    ToolbarNavigationItem(
        spec = ToolbarItemSpec(label = spec.label, colors = colors, testTag = spec.testTag),
        modifier = modifier,
        onClick = onClick
    ) {
        Icon(painter = painterResource(spec.iconRes), contentDescription = null, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun ToolbarNavigationItem(
    spec: ToolbarItemSpec,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .widthIn(min = SeniorUiMetrics.MinIconTouchTarget)
            .height(60.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(spec.testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(32.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(spec.colors.indicator),
            contentAlignment = Alignment.Center
        ) {
            CompositionLocalProvider(LocalContentColor provides spec.colors.iconTint) {
                icon()
            }
        }
        Text(
            text = spec.label,
            style = MaterialTheme.typography.labelMedium,
            color = spec.colors.labelColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}
