package com.kk.labelprinter.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kk.labelprinter.R
import com.kk.labelprinter.render.FoodIconEntry
import com.kk.labelprinter.render.LabelIconCatalog
import com.kk.labelprinter.render.LabelIconCategory
import com.kk.labelprinter.ui.theme.SeniorUiMetrics

@Composable
internal fun IconPickerPanel(
    selectedCategory: LabelIconCategory,
    selectedIconId: String?,
    onAction: (EditorAction) -> Unit
) {
    val categoryIcons = remember(selectedCategory) { LabelIconCatalog.byCategory(selectedCategory) }
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider()
            PanelHeader(
                title = stringResource(R.string.action_icons),
                onClose = { onAction(EditorAction.ClosePanel) }
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(LabelIconCategory.entries, key = { it.id }) { category ->
                    FilterChip(
                        selected = category == selectedCategory,
                        onClick = { onAction(EditorAction.SelectIconCategory(category)) },
                        label = { Text(stringResource(category.labelResId)) },
                        modifier = Modifier
                            .widthIn(min = SeniorUiMetrics.MinIconTouchTarget)
                            .heightIn(min = SeniorUiMetrics.MinIconTouchTarget)
                            .testTag("icon_category_${category.id}")
                    )
                }
            }
            IconSelectionGrid(
                selectedIconId = selectedIconId,
                icons = categoryIcons,
                onSelectIcon = { onAction(EditorAction.SelectIcon(it)) }
            )
        }
    }
}

@Composable
private fun IconSelectionGrid(selectedIconId: String?, icons: List<FoodIconEntry>, onSelectIcon: (String?) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 84.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 220.dp),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "none") {
            IconTileButton(
                label = stringResource(R.string.editor_no_icon),
                selected = selectedIconId == null,
                testTag = "btn_icon_none",
                onClick = { onSelectIcon(null) },
                icon = { Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(28.dp)) }
            )
        }
        items(icons, key = { it.id }) { entry ->
            IconTileButton(
                label = stringResource(entry.labelResId),
                selected = entry.id == selectedIconId,
                testTag = "btn_icon_${entry.id}",
                onClick = { onSelectIcon(entry.id) },
                icon = {
                    Icon(
                        painter = painterResource(entry.drawableResId),
                        contentDescription = null,
                        modifier = Modifier.size(28.dp)
                    )
                }
            )
        }
    }
}

@Composable
private fun IconTileButton(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .sizeIn(minWidth = SeniorUiMetrics.MinIconTouchTarget, minHeight = SeniorUiMetrics.MinIconTouchTarget)
            .semantics { this.selected = selected }
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = containerColor,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            icon()
            Text(
                text = label,
                fontSize = 12.sp,
                lineHeight = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}
