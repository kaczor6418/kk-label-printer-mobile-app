package com.kk.labelprinter.ui.settings

import com.kk.labelprinter.engine.model.AppLanguage
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.DateOrder
import com.kk.labelprinter.engine.model.DateSeparator
import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.engine.model.ThemeMode

/** Holds a validated numeric text field buffer alongside its error state. */
data class NumericInputState(
    val text: String,
    val isInvalid: Boolean = false
)

/** Immutable UI state rendered by [SettingsScreen]. */
data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val fontSizeInput: NumericInputState = NumericInputState(AppSettings.DEFAULT_FONT_SIZE_PT.toString()),
    val imageNudgeStepInput: NumericInputState = NumericInputState(AppSettings.DEFAULT_IMAGE_NUDGE_STEP_PX.toString())
)

/** Explicit user intents emitted from [SettingsScreen]. */
sealed interface SettingsAction {
    data class SelectLanguage(val language: AppLanguage) : SettingsAction

    data class SelectThemeMode(val themeMode: ThemeMode) : SettingsAction

    data class UpdateFontSizeInput(val rawText: String) : SettingsAction

    data class SelectFontFamily(val fontFamily: FontFamilyId) : SettingsAction

    data class ToggleAdvancedMode(val enabled: Boolean) : SettingsAction

    data class UpdateImageNudgeStepInput(val rawText: String) : SettingsAction

    data class SelectDateOrder(val dateOrder: DateOrder) : SettingsAction

    data class SelectDateSeparator(val dateSeparator: DateSeparator) : SettingsAction

    data class SelectPrintDensity(val density: Int) : SettingsAction
}
