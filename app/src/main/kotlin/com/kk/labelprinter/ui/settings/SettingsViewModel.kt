package com.kk.labelprinter.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kk.labelprinter.data.settings.AppSettingsRepository
import com.kk.labelprinter.engine.model.AppLanguage
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.i18n.AppLocaleController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** ViewModel persisting [AppSettings] in real time to DataStore and applying app locale immediately. */
class SettingsViewModel(
    private val settingsRepository: AppSettingsRepository,
    private val localeController: AppLocaleController
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { persisted ->
                _uiState.update { current ->
                    current.copy(
                        settings = persisted,
                        fontSizeInput = syncNumericInput(
                            current = current.fontSizeInput,
                            persistedValue = persisted.defaultFontSizePt
                        ),
                        imageNudgeStepInput = syncNumericInput(
                            current = current.imageNudgeStepInput,
                            persistedValue = persisted.imageNudgeStepPx
                        )
                    )
                }
            }
        }
    }

    fun onAction(action: SettingsAction) {
        when (action) {
            is SettingsAction.SelectLanguage -> selectLanguage(action.language)
            is SettingsAction.SelectThemeMode -> persist {
                settingsRepository.setThemeMode(action.themeMode)
            }
            is SettingsAction.UpdateFontSizeInput -> updateFontSize(action.rawText)
            is SettingsAction.SelectFontFamily -> persist {
                settingsRepository.setDefaultFontFamily(action.fontFamily)
            }
            is SettingsAction.ToggleAdvancedMode -> persist {
                settingsRepository.setAdvancedMode(action.enabled)
            }
            is SettingsAction.UpdateImageNudgeStepInput -> updateImageNudgeStep(action.rawText)
            is SettingsAction.SelectDateOrder -> persist {
                settingsRepository.setDateOrder(action.dateOrder)
            }
            is SettingsAction.SelectDateSeparator -> persist {
                settingsRepository.setDateSeparator(action.dateSeparator)
            }
            is SettingsAction.SelectPrintDensity -> persist {
                settingsRepository.setPrintDensity(action.density)
            }
        }
    }

    private fun selectLanguage(language: AppLanguage) {
        persist {
            settingsRepository.setLanguage(language)
            localeController.applyLanguage(language)
        }
    }

    private fun updateFontSize(rawText: String) {
        updateRangedIntInput(
            rawText = rawText,
            range = AppSettings.MIN_FONT_SIZE_PT..AppSettings.MAX_FONT_SIZE_PT,
            setInput = { input -> _uiState.update { it.copy(fontSizeInput = input) } },
            onValidCommit = { value -> settingsRepository.setDefaultFontSizePt(value) }
        )
    }

    private fun updateImageNudgeStep(rawText: String) {
        updateRangedIntInput(
            rawText = rawText,
            range = AppSettings.MIN_IMAGE_NUDGE_STEP_PX..AppSettings.MAX_IMAGE_NUDGE_STEP_PX,
            setInput = { input -> _uiState.update { it.copy(imageNudgeStepInput = input) } },
            onValidCommit = { value -> settingsRepository.setImageNudgeStepPx(value) }
        )
    }

    private inline fun updateRangedIntInput(
        rawText: String,
        range: IntRange,
        setInput: (NumericInputState) -> Unit,
        crossinline onValidCommit: suspend (Int) -> Unit
    ) {
        val digitsOnly = rawText.filter(Char::isDigit).take(MAX_INPUT_CHARS)
        val parsed = digitsOnly.toIntOrNull()
        val isValid = parsed != null && parsed in range
        setInput(NumericInputState(text = digitsOnly, isInvalid = !isValid))
        if (parsed != null && parsed in range) {
            persist { onValidCommit(parsed) }
        }
    }

    private fun syncNumericInput(current: NumericInputState, persistedValue: Int): NumericInputState =
        if (!current.isInvalid && current.text.toIntOrNull() != persistedValue) {
            NumericInputState(text = persistedValue.toString(), isInvalid = false)
        } else {
            current
        }

    private fun persist(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    /** Factory instantiating [SettingsViewModel] with explicit dependencies. */
    class Factory(
        private val settingsRepository: AppSettingsRepository,
        private val localeController: AppLocaleController
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = SettingsViewModel(
            settingsRepository = settingsRepository,
            localeController = localeController
        ) as T
    }

    private companion object {
        const val MAX_INPUT_CHARS: Int = 6
    }
}
