package com.kk.labelprinter.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kk.labelprinter.R
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.ui.settings.DropdownOption
import com.kk.labelprinter.ui.settings.NumericInputState
import com.kk.labelprinter.ui.settings.SettingsDropdownField
import com.kk.labelprinter.ui.theme.SeniorUiMetrics

private val FONT_DROPDOWN_OPTIONS: List<DropdownOption<FontFamilyId>> = FontFamilyId.entries.map { font ->
    DropdownOption(font, font.displayName, "editor_font_option_${font.name}")
}

private data class StyleChipSpec(
    val shortLabel: String,
    val fullDescription: String,
    val selected: Boolean,
    val testTag: String,
    val fontWeight: FontWeight = FontWeight.SemiBold,
    val fontStyle: FontStyle = FontStyle.Normal,
    val textDecoration: TextDecoration = TextDecoration.None
)

@Composable
internal fun TextStylePanel(draft: LabelDraft, fontSizeInput: NumericInputState, onAction: (EditorAction) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HorizontalDivider()
            PanelHeader(
                title = stringResource(R.string.action_text_style),
                onClose = { onAction(EditorAction.ClosePanel) }
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingsDropdownField(
                    label = stringResource(R.string.editor_font_family),
                    selectedDisplayText = draft.fontFamily.displayName,
                    options = FONT_DROPDOWN_OPTIONS,
                    fieldTestTag = "select_editor_font",
                    onOptionSelected = { onAction(EditorAction.SelectFontFamily(it)) }
                )
                TextStyleToggleRow(draft = draft, onAction = onAction)
                FontSizeStepperRow(fontSizeInput = fontSizeInput, onAction = onAction)
            }
        }
    }
}

@Composable
private fun TextStyleToggleRow(draft: LabelDraft, onAction: (EditorAction) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StyleToggleChip(
            spec = StyleChipSpec(
                shortLabel = stringResource(R.string.editor_style_italic_short),
                fullDescription = stringResource(R.string.editor_style_italic),
                selected = draft.isItalic,
                testTag = "btn_style_italic",
                fontStyle = FontStyle.Italic
            ),
            modifier = Modifier.weight(1f),
            onClick = { onAction(EditorAction.ToggleItalic) }
        )
        StyleToggleChip(
            spec = StyleChipSpec(
                shortLabel = stringResource(R.string.editor_style_bold_short),
                fullDescription = stringResource(R.string.editor_style_bold),
                selected = draft.isBold,
                testTag = "btn_style_bold",
                fontWeight = FontWeight.Bold
            ),
            modifier = Modifier.weight(1f),
            onClick = { onAction(EditorAction.ToggleBold) }
        )
        StyleToggleChip(
            spec = StyleChipSpec(
                shortLabel = stringResource(R.string.editor_style_underline_short),
                fullDescription = stringResource(R.string.editor_style_underline),
                selected = draft.isUnderline,
                testTag = "btn_style_underline",
                textDecoration = TextDecoration.Underline
            ),
            modifier = Modifier.weight(1f),
            onClick = { onAction(EditorAction.ToggleUnderline) }
        )
    }
}

@Composable
private fun StyleToggleChip(spec: StyleChipSpec, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FilterChip(
        selected = spec.selected,
        onClick = onClick,
        modifier = modifier
            .sizeIn(minWidth = SeniorUiMetrics.MinIconTouchTarget, minHeight = SeniorUiMetrics.MinIconTouchTarget)
            .semantics { contentDescription = spec.fullDescription }
            .testTag(spec.testTag),
        label = {
            Text(
                text = spec.shortLabel,
                fontWeight = spec.fontWeight,
                fontStyle = spec.fontStyle,
                textDecoration = spec.textDecoration,
                fontSize = 20.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    )
}

@Composable
private fun FontSizeStepperRow(fontSizeInput: NumericInputState, onAction: (EditorAction) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconButton(
            onClick = { onAction(EditorAction.StepFontSize(-1)) },
            modifier = Modifier
                .sizeIn(minWidth = SeniorUiMetrics.MinIconTouchTarget, minHeight = SeniorUiMetrics.MinIconTouchTarget)
                .testTag("btn_font_size_minus")
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_ui_minus),
                contentDescription = stringResource(R.string.editor_decrease_font_size)
            )
        }
        FontSizeInputField(
            fontSizeInput = fontSizeInput,
            modifier = Modifier.weight(1f),
            onValueChange = { onAction(EditorAction.UpdateFontSizeInput(it)) }
        )
        IconButton(
            onClick = { onAction(EditorAction.StepFontSize(1)) },
            modifier = Modifier
                .sizeIn(minWidth = SeniorUiMetrics.MinIconTouchTarget, minHeight = SeniorUiMetrics.MinIconTouchTarget)
                .testTag("btn_font_size_plus")
        ) {
            Icon(Icons.Default.Add, contentDescription = stringResource(R.string.editor_increase_font_size))
        }
    }
}

@Composable
private fun FontSizeInputField(
    fontSizeInput: NumericInputState,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit
) {
    val rangeHint = stringResource(
        R.string.settings_font_size_range_hint,
        AppSettings.MIN_FONT_SIZE_PT,
        AppSettings.MAX_FONT_SIZE_PT
    )
    OutlinedTextField(
        value = fontSizeInput.text,
        onValueChange = onValueChange,
        label = { Text(stringResource(R.string.editor_font_size_pt)) },
        supportingText = { Text(rangeHint) },
        isError = fontSizeInput.isInvalid,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier.testTag("input_editor_font_size")
    )
}
