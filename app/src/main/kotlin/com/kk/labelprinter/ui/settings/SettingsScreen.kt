package com.kk.labelprinter.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kk.labelprinter.R
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.DateOrder
import com.kk.labelprinter.engine.model.DateSeparator
import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.ui.theme.KKLabelPrinterTheme
import com.kk.labelprinter.ui.theme.SeniorUiMetrics

/** Stateful entry point for [SettingsScreen] persisting preferences in real time. */
@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onClose: () -> Unit) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsScreenContent(
        uiState = uiState,
        onAction = viewModel::onAction,
        onClose = onClose
    )
}

/** Stateless [SettingsScreen] presentation rendered by tests, previews, and [SettingsScreen]. */
@Composable
fun SettingsScreenContent(uiState: SettingsUiState, onAction: (SettingsAction) -> Unit, onClose: () -> Unit) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = { SettingsTopBar(onClose = onClose) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(
                    start = SeniorUiMetrics.ScreenHorizontalPadding,
                    end = SeniorUiMetrics.ScreenHorizontalPadding,
                    top = 16.dp,
                    bottom = 32.dp
                ),
            verticalArrangement = Arrangement.spacedBy(SeniorUiMetrics.SectionSpacing)
        ) {
            BasicSettingsSection(uiState = uiState, onAction = onAction)
            if (uiState.settings.advancedMode) {
                AdvancedSettingsSection(uiState = uiState, onAction = onAction)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsTopBar(onClose: () -> Unit) {
    Column {
        CenterAlignedTopAppBar(
            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                navigationIconContentColor = MaterialTheme.colorScheme.onSurface
            ),
            title = {
                Text(
                    text = stringResource(R.string.title_settings),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            navigationIcon = {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .sizeIn(
                            minWidth = SeniorUiMetrics.MinIconTouchTarget,
                            minHeight = SeniorUiMetrics.MinIconTouchTarget
                        )
                        .testTag("btn_close_settings")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.cd_close_settings)
                    )
                }
            }
        )
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp)
    )
}

@Composable
private fun BasicSettingsSection(uiState: SettingsUiState, onAction: (SettingsAction) -> Unit) {
    SettingsSectionHeader(title = stringResource(R.string.settings_section_general))
    LanguageSelectorSection(
        selectedLanguage = uiState.settings.language,
        onSelectLanguage = { onAction(SettingsAction.SelectLanguage(it)) }
    )
    ThemeSelectorSection(
        selectedTheme = uiState.settings.themeMode,
        onSelectTheme = { onAction(SettingsAction.SelectThemeMode(it)) }
    )
    SettingsSectionHeader(title = stringResource(R.string.settings_section_default_label))
    NumericSettingField(
        label = stringResource(R.string.settings_default_font_size),
        supportingHint = stringResource(
            R.string.settings_font_size_range_hint,
            AppSettings.MIN_FONT_SIZE_PT,
            AppSettings.MAX_FONT_SIZE_PT
        ),
        state = uiState.fontSizeInput,
        testTag = "input_default_font_size",
        onValueChange = { onAction(SettingsAction.UpdateFontSizeInput(it)) }
    )
    SettingsDropdownField(
        label = stringResource(R.string.settings_default_font),
        selectedDisplayText = uiState.settings.defaultFontFamily.displayName,
        options = FontFamilyId.entries.map { font ->
            DropdownOption(
                value = font,
                label = font.displayName,
                testTag = "font_option_${font.name}"
            )
        },
        fieldTestTag = "select_default_font",
        onOptionSelected = { onAction(SettingsAction.SelectFontFamily(it)) }
    )
    SettingsSectionHeader(title = stringResource(R.string.settings_section_advanced))
    AdvancedModeCheckboxRow(
        checked = uiState.settings.advancedMode,
        onCheckedChange = { onAction(SettingsAction.ToggleAdvancedMode(it)) }
    )
}

@Composable
private fun AdvancedSettingsSection(uiState: SettingsUiState, onAction: (SettingsAction) -> Unit) {
    NumericSettingField(
        label = stringResource(R.string.settings_image_nudge_step),
        supportingHint = stringResource(
            R.string.settings_nudge_step_range_hint,
            AppSettings.MIN_IMAGE_NUDGE_STEP_PX,
            AppSettings.MAX_IMAGE_NUDGE_STEP_PX
        ),
        state = uiState.imageNudgeStepInput,
        testTag = "input_image_nudge_step",
        onValueChange = { onAction(SettingsAction.UpdateImageNudgeStepInput(it)) }
    )
    DateSettingsDropdowns(uiState = uiState, onAction = onAction)
    val densityOptions = (AppSettings.MIN_PRINT_DENSITY..AppSettings.MAX_PRINT_DENSITY).map { density ->
        DropdownOption(
            value = density,
            label = densityDisplayLabel(density),
            testTag = "density_option_$density"
        )
    }
    SettingsDropdownField(
        label = stringResource(R.string.settings_print_density),
        selectedDisplayText = densityDisplayLabel(uiState.settings.printDensity),
        options = densityOptions,
        fieldTestTag = "select_print_density",
        onOptionSelected = { onAction(SettingsAction.SelectPrintDensity(it)) }
    )
}

@Composable
private fun DateSettingsDropdowns(uiState: SettingsUiState, onAction: (SettingsAction) -> Unit) {
    SettingsDropdownField(
        label = stringResource(R.string.settings_date_order),
        selectedDisplayText = uiState.settings.dateOrder.localizedLabel(),
        options = DateOrder.entries.map { order ->
            DropdownOption(
                value = order,
                label = order.localizedLabel(),
                testTag = "date_order_option_${order.name}"
            )
        },
        fieldTestTag = "select_date_order",
        onOptionSelected = { onAction(SettingsAction.SelectDateOrder(it)) }
    )
    SettingsDropdownField(
        label = stringResource(R.string.settings_date_separator),
        selectedDisplayText = uiState.settings.dateSeparator.localizedLabel(),
        options = DateSeparator.entries.map { separator ->
            DropdownOption(
                value = separator,
                label = separator.localizedLabel(),
                testTag = "date_separator_option_${separator.name}"
            )
        },
        fieldTestTag = "select_date_separator",
        onOptionSelected = { onAction(SettingsAction.SelectDateSeparator(it)) }
    )
}

@Composable
private fun densityDisplayLabel(density: Int): String = if (density == AppSettings.DEFAULT_PRINT_DENSITY) {
    stringResource(R.string.settings_density_option_default, density)
} else {
    density.toString()
}

@Preview(showBackground = true, locale = "pl")
@Composable
private fun SettingsScreenSimplePreview() {
    KKLabelPrinterTheme {
        SettingsScreenContent(
            uiState = SettingsUiState(settings = AppSettings(advancedMode = false)),
            onAction = {},
            onClose = {}
        )
    }
}

@Preview(showBackground = true, locale = "pl")
@Composable
private fun SettingsScreenAdvancedPreview() {
    KKLabelPrinterTheme {
        SettingsScreenContent(
            uiState = SettingsUiState(settings = AppSettings(advancedMode = true)),
            onAction = {},
            onClose = {}
        )
    }
}
