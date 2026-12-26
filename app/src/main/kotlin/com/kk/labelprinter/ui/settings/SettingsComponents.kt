package com.kk.labelprinter.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.settings_language),
            style = MaterialTheme.typography.titleMedium
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LanguageChoiceButton(
                label = stringResource(R.string.language_polish),
                selected = selectedLanguage == AppLanguage.POLISH,
                testTag = "btn_lang_pl",
                modifier = Modifier.weight(1f),
                onClick = { onSelectLanguage(AppLanguage.POLISH) }
            )
            LanguageChoiceButton(
                label = stringResource(R.string.language_english),
                selected = selectedLanguage == AppLanguage.ENGLISH,
                testTag = "btn_lang_en",
                modifier = Modifier.weight(1f),
                onClick = { onSelectLanguage(AppLanguage.ENGLISH) }
            )
        }
    }
}

@Composable
internal fun ThemeSelectorSection(selectedTheme: ThemeMode, onSelectTheme: (ThemeMode) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.settings_theme),
            style = MaterialTheme.typography.titleMedium
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LanguageChoiceButton(
                label = stringResource(R.string.theme_light),
                selected = selectedTheme == ThemeMode.LIGHT,
                testTag = "btn_theme_light",
                modifier = Modifier.weight(1f),
                onClick = { onSelectTheme(ThemeMode.LIGHT) }
            )
            LanguageChoiceButton(
                label = stringResource(R.string.theme_dark),
                selected = selectedTheme == ThemeMode.DARK,
                testTag = "btn_theme_dark",
                modifier = Modifier.weight(1f),
                onClick = { onSelectTheme(ThemeMode.DARK) }
            )
            LanguageChoiceButton(
                label = stringResource(R.string.theme_system),
                selected = selectedTheme == ThemeMode.SYSTEM,
                testTag = "btn_theme_system",
                modifier = Modifier.weight(1f),
                onClick = { onSelectTheme(ThemeMode.SYSTEM) }
            )
        }
    }
}

@Composable
private fun LanguageChoiceButton(
    label: String,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surface
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = SeniorUiMetrics.MinIconTouchTarget)
            .semantics { this.selected = selected }
            .testTag(testTag),
        shape = RoundedCornerShape(SeniorUiMetrics.CardCornerRadius),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.5.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        )
    ) {
        Text(text = label, fontWeight = FontWeight.Bold)
    }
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
                role = Role.Checkbox
            )
            .testTag("checkbox_advanced_mode"),
        shape = RoundedCornerShape(SeniorUiMetrics.CardCornerRadius),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SeniorUiMetrics.MinIconTouchTarget)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = null
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
