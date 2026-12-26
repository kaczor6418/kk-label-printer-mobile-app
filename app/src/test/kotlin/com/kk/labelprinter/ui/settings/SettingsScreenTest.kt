package com.kk.labelprinter.ui.settings

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import com.kk.labelprinter.engine.model.AppLanguage
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.DateOrder
import com.kk.labelprinter.engine.model.DateSeparator
import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.i18n.AppLocaleController
import com.kk.labelprinter.ui.start.FakeAppSettingsRepository
import com.kk.labelprinter.ui.theme.KKLabelPrinterTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class SettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `given default settings when settings screen rendered then basic controls shown without save button`() {
        val repository = FakeAppSettingsRepository(AppSettings())
        val localeController = FakeAppLocaleController(AppLanguage.POLISH)
        val viewModel = SettingsViewModel(repository, localeController)
        var closed = false

        composeRule.setContent {
            KKLabelPrinterTheme {
                SettingsScreen(
                    viewModel = viewModel,
                    onClose = { closed = true }
                )
            }
        }

        composeRule.onNodeWithTag("btn_close_settings")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("btn_lang_pl").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_lang_en").assertIsDisplayed()
        composeRule.onNodeWithTag("select_theme_mode").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("input_default_font_size").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("select_default_font").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("checkbox_advanced_mode")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsOff()

        composeRule.onNodeWithTag("input_image_nudge_step").assertDoesNotExist()
        composeRule.onNodeWithTag("select_date_order").assertDoesNotExist()
        composeRule.onNodeWithTag("select_date_separator").assertDoesNotExist()
        composeRule.onNodeWithTag("select_print_density").assertDoesNotExist()
        composeRule.onNodeWithText("Zapisz").assertDoesNotExist()
        composeRule.onNodeWithText("Save").assertDoesNotExist()

        composeRule.onNodeWithTag("btn_close_settings").performClick()
        assertTrue(closed)
    }

    @Test
    fun `given simple mode when advanced checkbox toggled then persists immediately and reveals extra controls`() {
        val repository = FakeAppSettingsRepository(AppSettings(advancedMode = false))
        val localeController = FakeAppLocaleController(AppLanguage.POLISH)
        val viewModel = SettingsViewModel(repository, localeController)

        composeRule.setContent {
            KKLabelPrinterTheme {
                SettingsScreen(
                    viewModel = viewModel,
                    onClose = {}
                )
            }
        }

        composeRule.onNodeWithTag("checkbox_advanced_mode").performScrollTo().performClick()
        composeRule.onNodeWithTag("checkbox_advanced_mode").assertIsOn()

        assertTrue(repository.current.advancedMode)
        composeRule.onNodeWithTag("input_image_nudge_step").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("select_date_order").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("select_date_separator").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("select_print_density").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `given settings screen when language and font size changed then updates repository and locale immediately`() {
        val repository = FakeAppSettingsRepository(AppSettings())
        val localeController = FakeAppLocaleController(AppLanguage.POLISH)
        val viewModel = SettingsViewModel(repository, localeController)

        composeRule.setContent {
            KKLabelPrinterTheme {
                SettingsScreen(
                    viewModel = viewModel,
                    onClose = {}
                )
            }
        }

        composeRule.onNodeWithTag("btn_lang_en").performClick()
        assertEquals(AppLanguage.ENGLISH, repository.current.language)
        assertEquals(AppLanguage.ENGLISH, localeController.appliedLanguage)

        composeRule.onNodeWithTag("input_default_font_size").performTextReplacement("28")
        assertEquals(28, repository.current.defaultFontSizePt)

        // Out-of-range value must not overwrite valid value or crash
        composeRule.onNodeWithTag("input_default_font_size").performTextReplacement("99")
        assertEquals(28, repository.current.defaultFontSizePt)

        composeRule.onNodeWithTag("select_default_font").performScrollTo().performClick()
        composeRule.onNodeWithTag("font_option_${FontFamilyId.MERRIWEATHER.name}").performClick()
        assertEquals(FontFamilyId.MERRIWEATHER, repository.current.defaultFontFamily)
    }

    @Test
    fun `given advanced mode when extra controls changed then all values persist immediately`() {
        val repository = FakeAppSettingsRepository(AppSettings(advancedMode = true))
        val localeController = FakeAppLocaleController(AppLanguage.POLISH)
        val viewModel = SettingsViewModel(repository, localeController)

        composeRule.setContent {
            KKLabelPrinterTheme {
                SettingsScreen(
                    viewModel = viewModel,
                    onClose = {}
                )
            }
        }

        composeRule.onNodeWithTag("input_image_nudge_step")
            .performScrollTo()
            .performTextReplacement("25")
        assertEquals(25, repository.current.imageNudgeStepPx)

        // Out-of-range nudge step ("1000") must mark error without truncating to 100
        composeRule.onNodeWithTag("input_image_nudge_step")
            .performScrollTo()
            .performTextReplacement("1000")
        assertEquals(25, repository.current.imageNudgeStepPx)
        composeRule.onNodeWithTag("input_image_nudge_step")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))

        composeRule.onNodeWithTag("select_date_order").performScrollTo().performClick()
        composeRule.onNodeWithTag("date_order_option_${DateOrder.YYYY_MM_DD.name}").performClick()
        assertEquals(DateOrder.YYYY_MM_DD, repository.current.dateOrder)

        composeRule.onNodeWithTag("select_date_separator").performScrollTo().performClick()
        composeRule.onNodeWithTag("date_separator_option_${DateSeparator.SLASH.name}").performClick()
        assertEquals(DateSeparator.SLASH, repository.current.dateSeparator)

        composeRule.onNodeWithTag("select_print_density").performScrollTo().performClick()
        composeRule.onNodeWithTag("density_option_5").performClick()
        assertEquals(5, repository.current.printDensity)

        composeRule.onNodeWithTag("checkbox_advanced_mode").performScrollTo().performClick()
        assertFalse(repository.current.advancedMode)
        composeRule.onNodeWithTag("input_image_nudge_step").assertDoesNotExist()
    }

    @Test
    fun `given language buttons when rendered and toggled then exposes talkback selected semantics`() {
        val repository = FakeAppSettingsRepository(AppSettings(language = AppLanguage.POLISH))
        val localeController = FakeAppLocaleController(AppLanguage.POLISH)
        val viewModel = SettingsViewModel(repository, localeController)

        composeRule.setContent {
            KKLabelPrinterTheme {
                SettingsScreen(viewModel = viewModel, onClose = {})
            }
        }

        composeRule.onNodeWithTag("btn_lang_pl").assertIsSelected()
        composeRule.onNodeWithTag("btn_lang_en").assertIsNotSelected()

        composeRule.onNodeWithTag("btn_lang_en").performClick()
        composeRule.onNodeWithTag("btn_lang_pl").assertIsNotSelected()
        composeRule.onNodeWithTag("btn_lang_en").assertIsSelected()
    }

    @Config(qualifiers = "en")
    @Test
    fun `given english locale when settings screen rendered then displays english labels`() {
        val repository = FakeAppSettingsRepository(AppSettings(advancedMode = false))
        val localeController = FakeAppLocaleController(AppLanguage.ENGLISH)
        val viewModel = SettingsViewModel(repository, localeController)

        composeRule.setContent {
            KKLabelPrinterTheme {
                SettingsScreen(viewModel = viewModel, onClose = {})
            }
        }

        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        composeRule.onNodeWithText("App language").assertIsDisplayed()
        composeRule.onNodeWithText("Default font size").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Advanced mode").performScrollTo().assertIsDisplayed()
    }
}

private class FakeAppLocaleController(
    initial: AppLanguage
) : AppLocaleController {
    var appliedLanguage: AppLanguage = initial
        private set

    override fun applyLanguage(language: AppLanguage) {
        appliedLanguage = language
    }

    override fun currentLanguage(): AppLanguage = appliedLanguage
}
