package com.kk.labelprinter.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kk.labelprinter.R
import com.kk.labelprinter.engine.model.AppLanguage
import com.kk.labelprinter.engine.model.DateOrder
import com.kk.labelprinter.engine.model.DateSeparator
import com.kk.labelprinter.engine.model.ThemeMode
import com.kk.labelprinter.ui.theme.SeniorUiMetrics

@Composable
internal fun LanguageSelectorSection(selectedLanguage: AppLanguage, onSelectLanguage: (AppLanguage) -> Unit) {
    val options = listOf(
        Triple(AppLanguage.POLISH, stringResource(R.string.language_polish), "btn_lang_pl"),
        Triple(AppLanguage.ENGLISH, stringResource(R.string.language_english), "btn_lang_en")
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.settings_language),
            style = MaterialTheme.typography.titleMedium
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = CircleShape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            color = MaterialTheme.colorScheme.surface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SeniorUiMetrics.MinIconTouchTarget)
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                options.forEachIndexed { index, (language, label, testTag) ->
                    if (index > 0) {
                        VerticalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
                    }
                    LanguageSegmentItem(
                        label = label,
                        selected = selectedLanguage == language,
                        testTag = testTag,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectLanguage(language) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LanguageSegmentItem(
    label: String,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surface
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Surface(
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier
            .height(SeniorUiMetrics.MinIconTouchTarget)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            if (selected) {
                Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(text = label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
internal fun ThemeSelectorSection(selectedTheme: ThemeMode, onSelectTheme: (ThemeMode) -> Unit) {
    SettingsDropdownField(
        label = stringResource(R.string.settings_theme),
        selectedDisplayText = selectedTheme.localizedLabel(),
        options = ThemeMode.entries.map { mode ->
            DropdownOption(
                value = mode,
                label = mode.localizedLabel(),
                testTag = "theme_option_${mode.name}"
            )
        },
        fieldTestTag = "select_theme_mode",
        onOptionSelected = onSelectTheme
    )
}

@Composable
private fun ThemeMode.localizedLabel(): String = when (this) {
    ThemeMode.LIGHT -> stringResource(R.string.theme_light)
    ThemeMode.DARK -> stringResource(R.string.theme_dark)
    ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
}

@Composable
internal fun NumericSettingField(
    label: String,
    supportingHint: String,
    state: NumericInputState,
    testTag: String,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = state.text,
        onValueChange = onValueChange,
        label = { Text(label) },
        supportingText = { Text(supportingHint) },
        isError = state.isInvalid,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = MaterialTheme.typography.bodyLarge,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}

internal data class DropdownOption<T>(
    val value: T,
    val label: String,
    val testTag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> SettingsDropdownField(
    label: String,
    selectedDisplayText: String,
    options: List<DropdownOption<T>>,
    fieldTestTag: String,
    onOptionSelected: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = selectedDisplayText,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            textStyle = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
                .testTag(fieldTestTag)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    },
                    onClick = {
                        expanded = false
                        onOptionSelected(option.value)
                    },
                    modifier = Modifier
                        .heightIn(min = SeniorUiMetrics.MinIconTouchTarget)
                        .testTag(option.testTag)
                )
            }
        }
    }
}

@Composable
internal fun AdvancedModeCheckboxRow(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                onValueChange = onCheckedChange,
                role = Role.Switch
            )
            .testTag("checkbox_advanced_mode"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SeniorUiMetrics.MinIconTouchTarget)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_advanced_mode),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = stringResource(R.string.settings_advanced_mode_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = null
            )
        }
    }
}

@Composable
internal fun DateOrder.localizedLabel(): String = when (this) {
    DateOrder.DD_MM_YYYY -> stringResource(R.string.date_order_dd_mm_yyyy)
    DateOrder.YYYY_MM_DD -> stringResource(R.string.date_order_yyyy_mm_dd)
    DateOrder.MM_DD_YYYY -> stringResource(R.string.date_order_mm_dd_yyyy)
}

@Composable
internal fun DateSeparator.localizedLabel(): String = when (this) {
    DateSeparator.HYPHEN -> "-"
    DateSeparator.DOT -> "."
    DateSeparator.SLASH -> "/"
    DateSeparator.SPACE -> stringResource(R.string.date_separator_space)
}
