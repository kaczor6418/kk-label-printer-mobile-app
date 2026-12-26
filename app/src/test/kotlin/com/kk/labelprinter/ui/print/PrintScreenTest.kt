package com.kk.labelprinter.ui.print

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.ui.settings.NumericInputState
import com.kk.labelprinter.ui.theme.KKLabelPrinterTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PrintScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `given simple mode when print screen rendered then hides save button and meets touch targets`() {
        val state = PrintUiState(
            labelSpec = LabelSpec.RECT_50X30,
            advancedMode = false,
            copies = 1,
            copiesInput = NumericInputState("1")
        )

        composeRule.setContent {
            KKLabelPrinterTheme {
                PrintScreenContent(uiState = state, onAction = {}, callbacks = PrintScreenCallbacks())
            }
        }

        composeRule.onNodeWithTag("btn_back")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("btn_copies_minus")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .assertIsNotEnabled()
        composeRule.onNodeWithTag("input_copies").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_copies_plus")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .assertIsEnabled()
        composeRule.onNodeWithTag("chk_negative")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("btn_print_execute")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(52.dp)
        composeRule.onNodeWithTag("btn_save_template").assertDoesNotExist()
    }

    @Test
    fun `given advanced mode when print screen rendered then shows save template button`() {
        val state = PrintUiState(
            labelSpec = LabelSpec.RECT_50X30,
            advancedMode = true,
            copies = 99,
            copiesInput = NumericInputState("99")
        )

        composeRule.setContent {
            KKLabelPrinterTheme {
                PrintScreenContent(uiState = state, onAction = {}, callbacks = PrintScreenCallbacks())
            }
        }

        composeRule.onNodeWithTag("btn_save_template")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(52.dp)
        composeRule.onNodeWithTag("btn_copies_plus").assertIsNotEnabled()
        composeRule.onNodeWithTag("btn_copies_minus").assertIsEnabled()
    }

    @Test
    fun `given print screen when negative toggled then emits ToggleNegative action`() {
        val actions = mutableListOf<PrintAction>()
        val state = PrintUiState(labelSpec = LabelSpec.ROUND_50, isNegative = false)

        composeRule.setContent {
            KKLabelPrinterTheme {
                PrintScreenContent(
                    uiState = state,
                    onAction = actions::add,
                    callbacks = PrintScreenCallbacks()
                )
            }
        }

        composeRule.onNodeWithTag("chk_negative").performScrollTo().performClick()

        assertEquals(listOf(PrintAction.ToggleNegative(true)), actions)
    }

    @Test
    fun `given empty label when print screen rendered then print button is disabled and warning shown`() {
        val state = PrintUiState(
            labelSpec = LabelSpec.RECT_50X30,
            isEmptyLabel = true
        )

        composeRule.setContent {
            KKLabelPrinterTheme {
                PrintScreenContent(uiState = state, onAction = {}, callbacks = PrintScreenCallbacks())
            }
        }

        composeRule.onNodeWithTag("txt_empty_label_warning").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_print_execute").assertIsNotEnabled()
    }

    @Test
    fun `given printing progress modal when cancel clicked then emits CancelPrint action`() {
        val actions = mutableListOf<PrintAction>()
        val state = PrintUiState(
            labelSpec = LabelSpec.RECT_50X30,
            progress = PrintJobProgressUi(currentCopy = 2, totalCopies = 5)
        )

        composeRule.setContent {
            KKLabelPrinterTheme {
                PrintScreenContent(
                    uiState = state,
                    onAction = actions::add,
                    callbacks = PrintScreenCallbacks()
                )
            }
        }

        composeRule.onNodeWithTag("dialog_print_progress")
            .assertIsDisplayed()
            .assert(hasAnyDescendant(hasText("2", substring = true)))
            .assert(hasAnyDescendant(hasText("5", substring = true)))
        composeRule.onNodeWithTag("btn_cancel_print")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(listOf(PrintAction.CancelPrint), actions)
    }

    @Test
    fun `given printer error dialog when retry clicked then emits RetryPrint action`() {
        val actions = mutableListOf<PrintAction>()
        val state = PrintUiState(
            labelSpec = LabelSpec.RECT_50X30,
            error = PrintError.CommandRejected
        )

        composeRule.setContent {
            KKLabelPrinterTheme {
                PrintScreenContent(
                    uiState = state,
                    onAction = actions::add,
                    callbacks = PrintScreenCallbacks()
                )
            }
        }

        composeRule.onNodeWithTag("dialog_print_error").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_retry_print")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(listOf(PrintAction.RetryPrint), actions)
    }
}
