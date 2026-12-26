package com.kk.labelprinter.ui.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.kk.labelprinter.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StartSettingsNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `given start screen when settings opened and closed then returns cleanly to start screen`() {
        composeRule.onNodeWithTag("btn_open_settings").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("btn_close_settings").assertIsDisplayed()
        composeRule.onNodeWithTag("checkbox_advanced_mode").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("btn_close_settings").performClick()
        composeRule.onNodeWithTag("btn_open_settings").assertIsDisplayed()
    }
}
