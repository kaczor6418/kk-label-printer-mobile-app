package com.kk.labelprinter

import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.kk.labelprinter.engine.model.AppLanguage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProvideAppLocaleTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `given language state toggles between PL and EN when recomposed then updates string resources in place`() {
        val languageState = mutableStateOf(AppLanguage.POLISH)

        composeRule.setContent {
            ProvideAppLocale(language = languageState.value) {
                Text(
                    text = stringResource(R.string.title_settings),
                    modifier = Modifier.testTag("localized_title")
                )
            }
        }

        composeRule.onNodeWithTag("localized_title").assertTextEquals("Ustawienia")

        composeRule.runOnIdle { languageState.value = AppLanguage.ENGLISH }
        composeRule.onNodeWithTag("localized_title").assertTextEquals("Settings")
    }
}
