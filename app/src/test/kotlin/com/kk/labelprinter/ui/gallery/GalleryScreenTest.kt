package com.kk.labelprinter.ui.gallery

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.kk.labelprinter.data.templates.SavedTemplate
import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.engine.model.OffsetPx
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.ui.theme.KKLabelPrinterTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GalleryScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `given matching and mismatched templates then mismatched edit print disabled and delete enabled`() {
        val state = GalleryUiState(
            activeLabelSpecId = LabelSpec.RECT_50X30.id,
            items = listOf(
                GalleryItemUi(createTemplate("tpl_match", LabelSpec.RECT_50X30.id, "Ogórki"), isMatching = true),
                GalleryItemUi(createTemplate("tpl_mismatch", LabelSpec.ROUND_50.id, "Miód"), isMatching = false)
            )
        )

        composeRule.setContent {
            KKLabelPrinterTheme {
                GalleryScreenContent(uiState = state, onAction = {}, callbacks = GalleryScreenCallbacks())
            }
        }

        assertTouchTarget("btn_back")
        assertEnabledActionButton("btn_gallery_edit_tpl_match")
        assertEnabledActionButton("btn_gallery_print_tpl_match")
        assertEnabledActionButton("btn_gallery_delete_tpl_match")

        composeRule.onNodeWithTag("gallery_list")
            .performScrollToNode(hasTestTag("gallery_card_tpl_mismatch"))
        composeRule.onNodeWithTag("gallery_mismatch_badge_tpl_mismatch").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_gallery_edit_tpl_mismatch").assertIsNotEnabled()
        composeRule.onNodeWithTag("btn_gallery_print_tpl_mismatch").assertIsNotEnabled()
        assertEnabledActionButton("btn_gallery_delete_tpl_mismatch")
    }

    private fun assertTouchTarget(tag: String) {
        composeRule.onNodeWithTag(tag)
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    private fun assertEnabledActionButton(tag: String) {
        assertTouchTarget(tag)
        composeRule.onNodeWithTag(tag).assertIsEnabled()
    }

    @Test
    fun `given delete confirmation dialog when confirm clicked then emits ConfirmDelete`() {
        val actions = mutableListOf<GalleryAction>()
        val state = GalleryUiState(
            activeLabelSpecId = LabelSpec.RECT_50X30.id,
            items = listOf(GalleryItemUi(createTemplate("tpl_1", LabelSpec.ROUND_50.id, "Sok"), isMatching = false)),
            pendingDeleteTemplateId = "tpl_1"
        )

        composeRule.setContent {
            KKLabelPrinterTheme {
                GalleryScreenContent(uiState = state, onAction = actions::add, callbacks = GalleryScreenCallbacks())
            }
        }

        composeRule.onNodeWithTag("dialog_delete_template").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_cancel_delete")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("btn_confirm_delete")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(listOf(GalleryAction.ConfirmDelete), actions)
    }

    @Test
    fun `given empty gallery when not loading then displays empty state`() {
        val state = GalleryUiState(
            activeLabelSpecId = LabelSpec.RECT_50X30.id,
            items = emptyList(),
            isLoading = false
        )

        composeRule.setContent {
            KKLabelPrinterTheme {
                GalleryScreenContent(uiState = state, onAction = {}, callbacks = GalleryScreenCallbacks())
            }
        }

        composeRule.onNodeWithTag("gallery_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("gallery_loading").assertDoesNotExist()
    }

    @Test
    fun `given loading gallery with empty items when rendered then displays loading indicator`() {
        val state = GalleryUiState(
            activeLabelSpecId = LabelSpec.RECT_50X30.id,
            items = emptyList(),
            isLoading = true
        )

        composeRule.setContent {
            KKLabelPrinterTheme {
                GalleryScreenContent(uiState = state, onAction = {}, callbacks = GalleryScreenCallbacks())
            }
        }

        composeRule.onNodeWithTag("gallery_loading").assertIsDisplayed()
        composeRule.onNodeWithTag("gallery_empty_state").assertDoesNotExist()
    }
}

private fun createTemplate(id: String, specId: String, text: String): SavedTemplate = SavedTemplate(
    id = id,
    labelSpecId = specId,
    text = text,
    fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
    fontSizePt = 20,
    isBold = false,
    isItalic = false,
    isUnderline = false,
    textOffsetPx = OffsetPx(),
    isTextManuallyMoved = false,
    iconId = null,
    formattedDate = null,
    imageAttachment = null,
    isNegative = false,
    createdAt = 100L
)
