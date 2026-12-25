package com.kk.labelprinter.ui.navigation

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.kk.labelprinter.di.AppContainer
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.ui.theme.KKLabelPrinterTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class PrintGalleryNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `given saved matching and mismatched templates then gallery edits prints and deletes`() {
        val context = RuntimeEnvironment.getApplication()
        val container = AppContainer(context)
        val initialAdvanced = runBlocking { container.settingsRepository.settings.first().advancedMode }
        runBlocking { container.settingsRepository.setAdvancedMode(true) }
        try {
            runEndToEndGalleryFlow(container)
        } finally {
            runBlocking { container.settingsRepository.setAdvancedMode(initialAdvanced) }
        }
    }

    private fun runEndToEndGalleryFlow(container: AppContainer) {
        lateinit var navController: NavHostController
        composeRule.setContent {
            navController = rememberNavController()
            KKLabelPrinterTheme { KKLabelPrinterNavGraph(appContainer = container, navController = navController) }
            LaunchedEffect(Unit) { navController.navigate(AppRoutes.editorRoute(LabelSpec.RECT_50X30.id)) }
        }

        val (matchingId, mismatchedId) = saveTemplatesAndPrepareGallery(container, navController)
        verifyGallerySortingAndButtonStates(matchingId, mismatchedId)
        verifyEditAndPrintRoundTrip(matchingId)
        deleteBothTemplatesAndVerifyEmpty(matchingId, mismatchedId)
    }

    private fun saveTemplatesAndPrepareGallery(
        container: AppContainer,
        navController: NavHostController
    ): Pair<String, String> {
        composeRule.onNodeWithTag("editor_label_canvas").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("editor_text_input").performTextInput("Ogórki 50x30")
        composeRule.onNodeWithTag("editor_text_input").performImeAction()
        composeRule.onNodeWithTag("btn_go_to_print").performClick()

        composeRule.onNodeWithTag("btn_save_template").assertIsDisplayed().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            runBlocking { container.savedTemplateRepository.observeAll().first().any { it.text == "Ogórki 50x30" } }
        }
        val ids = runBlocking {
            val match = container.savedTemplateRepository.observeAll().first().first { it.text == "Ogórki 50x30" }.id
            val mismatch = container.savedTemplateRepository.saveFromDraft(
                LabelDraft.fromSettings(LabelSpec.ROUND_50.id, AppSettings()).copy(text = "Miód okrągły")
            ).id
            match to mismatch
        }
        composeRule.runOnUiThread { navController.navigate(AppRoutes.galleryRoute(LabelSpec.RECT_50X30.id)) }
        return ids
    }

    private fun verifyGallerySortingAndButtonStates(matchingId: String, mismatchedId: String) {
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("gallery_card_$matchingId").fetchSemanticsNodes().isNotEmpty()
        }
        val matchTop = composeRule.onNodeWithTag("gallery_card_$matchingId")
            .fetchSemanticsNode().boundsInRoot.top
        composeRule.onNodeWithTag("btn_gallery_edit_$matchingId").assertIsEnabled()
        composeRule.onNodeWithTag("btn_gallery_print_$matchingId").assertIsEnabled()
        composeRule.onNodeWithTag("gallery_list").performScrollToNode(hasTestTag("gallery_card_$mismatchedId"))
        val mismatchTop = composeRule.onNodeWithTag("gallery_card_$mismatchedId")
            .fetchSemanticsNode().boundsInRoot.top
        assertTrue(matchTop < mismatchTop)
        composeRule.onNodeWithTag("btn_gallery_edit_$mismatchedId").assertIsNotEnabled()
        composeRule.onNodeWithTag("btn_gallery_print_$mismatchedId").assertIsNotEnabled()
        composeRule.onNodeWithTag("btn_gallery_delete_$mismatchedId").assertIsEnabled()
    }

    private fun verifyEditAndPrintRoundTrip(matchingId: String) {
        composeRule.onNodeWithTag("gallery_list").performScrollToNode(hasTestTag("gallery_card_$matchingId"))
        composeRule.onNodeWithTag("btn_gallery_edit_$matchingId").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("editor_label_canvas").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("editor_label_canvas").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("editor_text_input").assertTextContains("Ogórki 50x30")
        composeRule.onNodeWithTag("editor_text_input").performImeAction()
        composeRule.onNodeWithTag("btn_back").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("btn_gallery_print_$matchingId").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("btn_gallery_print_$matchingId").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("btn_print_execute").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("btn_print_execute").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_back").performClick()
    }

    private fun deleteBothTemplatesAndVerifyEmpty(matchingId: String, mismatchedId: String) {
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("gallery_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("gallery_list").performScrollToNode(hasTestTag("gallery_card_$mismatchedId"))
        composeRule.onNodeWithTag("btn_gallery_delete_$mismatchedId").performClick()
        composeRule.onNodeWithTag("dialog_delete_template").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_confirm_delete").performClick()

        composeRule.onNodeWithTag("gallery_list").performScrollToNode(hasTestTag("gallery_card_$matchingId"))
        composeRule.onNodeWithTag("btn_gallery_delete_$matchingId").performClick()
        composeRule.onNodeWithTag("btn_confirm_delete").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("gallery_empty_state").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
