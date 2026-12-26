package com.kk.labelprinter.ui.navigation

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.navigation.compose.rememberNavController
import com.kk.labelprinter.di.AppContainer
import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.ui.theme.KKLabelPrinterTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class EditorSettingsNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `given editor draft when settings opened defaults changed and closed then draft stays intact`() {
        val context = RuntimeEnvironment.getApplication()
        val container = AppContainer(context)

        composeRule.setContent {
            val navController = rememberNavController()
            KKLabelPrinterTheme {
                KKLabelPrinterNavGraph(appContainer = container, navController = navController)
            }
            LaunchedEffect(Unit) {
                navController.navigate(AppRoutes.editorRoute(LabelSpec.RECT_50X30.id))
            }
        }

        composeRule.onNodeWithTag("editor_label_canvas").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("editor_text_input").performTextInput("Kompot wiśniowy")
        composeRule.onNodeWithTag("editor_text_input").performImeAction()

        composeRule.onNodeWithTag("btn_open_settings").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("btn_close_settings").assertIsDisplayed()

        composeRule.onNodeWithTag("checkbox_advanced_mode").performScrollTo().performClick()
        composeRule.onNodeWithTag("input_default_font_size").performTextClearance()
        composeRule.onNodeWithTag("input_default_font_size").performTextInput("36")
        composeRule.onNodeWithTag("select_default_font").performScrollTo().performClick()
        composeRule.onNodeWithTag("font_option_${FontFamilyId.MERRIWEATHER.name}").performClick()

        composeRule.onNodeWithTag("btn_close_settings").performClick()

        composeRule.onNodeWithTag("btn_text_style").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("select_editor_font")
            .assertTextContains(FontFamilyId.ATKINSON_HYPERLEGIBLE.displayName)
        composeRule.onNodeWithTag("input_editor_font_size").assertTextContains("20")

        composeRule.onNodeWithTag("btn_close_panel").performClick()
        composeRule.onNodeWithTag("editor_label_canvas").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("editor_text_input").assertTextContains("Kompot wiśniowy")
    }
}
