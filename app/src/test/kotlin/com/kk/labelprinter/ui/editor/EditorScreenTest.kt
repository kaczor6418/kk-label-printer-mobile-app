package com.kk.labelprinter.ui.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.kk.labelprinter.engine.layout.NudgeDirection
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.engine.model.ImageAttachment
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.ui.theme.KKLabelPrinterTheme
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EditorScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `given simple mode when editor screen rendered then hides advanced buttons and meets touch targets`() {
        val state = EditorUiState(
            settings = AppSettings(advancedMode = false),
            draft = LabelDraft.fromSettings(LabelSpec.RECT_50X30.id, AppSettings())
        )

        composeRule.setContent {
            KKLabelPrinterTheme {
                EditorScreenContent(
                    uiState = state,
                    onAction = {},
                    callbacks = EditorScreenCallbacks()
                )
            }
        }

        composeRule.onNodeWithTag("btn_back")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("btn_go_to_print")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(40.dp)
        composeRule.onNodeWithTag("btn_open_settings")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("btn_toggle_icons")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("btn_toggle_date")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("btn_add_image").assertDoesNotExist()
        composeRule.onNodeWithTag("btn_text_style").assertDoesNotExist()
        composeRule.onNodeWithTag("editor_placeholder_text").assertIsDisplayed()
    }

    @Test
    fun `given advanced mode when editor screen rendered then shows image and text style buttons`() {
        val state = EditorUiState(
            settings = AppSettings(advancedMode = true),
            draft = LabelDraft.fromSettings(LabelSpec.RECT_50X30.id, AppSettings(advancedMode = true))
        )

        composeRule.setContent {
            KKLabelPrinterTheme {
                EditorScreenContent(
                    uiState = state,
                    onAction = {},
                    callbacks = EditorScreenCallbacks()
                )
            }
        }

        composeRule.onNodeWithTag("btn_add_image")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("btn_text_style")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `given active editing when user enters text and submits done then emits update and finish`() {
        val actions = mutableListOf<EditorAction>()
        val state = EditorUiState(
            settings = AppSettings(),
            draft = LabelDraft.fromSettings(LabelSpec.RECT_50X30.id, AppSettings()),
            isEditingText = true
        )

        composeRule.setContent {
            KKLabelPrinterTheme {
                EditorScreenContent(
                    uiState = state,
                    onAction = { actions.add(it) },
                    callbacks = EditorScreenCallbacks()
                )
            }
        }

        composeRule.onNodeWithTag("editor_placeholder_text").assertDoesNotExist()
        composeRule.onNodeWithTag("editor_text_input")
            .assertIsDisplayed()
            .performTextInput("Ogórki")
        composeRule.onNodeWithTag("editor_text_input").performImeAction()

        assertTrue(actions.contains(EditorAction.UpdateText("Ogórki")))
        assertTrue(actions.contains(EditorAction.FinishTextEdit))
    }

    @Test
    fun `given date present when toggle date button rendered then shows remove date label`() {
        val draft = LabelDraft.fromSettings(LabelSpec.ROUND_50.id, AppSettings()).copy(formattedDate = "25-12-2026")
        val state = EditorUiState(settings = AppSettings(), draft = draft)
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            KKLabelPrinterTheme {
                EditorScreenContent(
                    uiState = state,
                    onAction = {},
                    callbacks = EditorScreenCallbacks()
                )
            }
        }

        val node = composeRule.onNodeWithTag("btn_toggle_date")
            .assertIsDisplayed()
            .assertTextContains("No date")
        val bounds = node.fetchSemanticsNode().boundsInRoot
        val bitmap = Bitmap.createBitmap(hostView.width, hostView.height, Bitmap.Config.ARGB_8888)
        try {
            composeRule.runOnIdle { hostView.draw(Canvas(bitmap)) }
            val sampleX = (bounds.center.x - bounds.width * 0.15f).roundToInt()
            val sampleY = (bounds.top + bounds.height * 0.25f).roundToInt()
            val sampled = bitmap.getPixel(sampleX, sampleY)
            assertTrue(
                "Expected errorContainer or onErrorContainer pixel on active date pill, got 0x${Integer.toHexString(
                    sampled
                )}",
                sampled == 0xFFFFDAD6.toInt() || sampled == 0xFF410002.toInt()
            )
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun `given image load error flag when rendered then displays snackbar and emits dismiss`() {
        val actions = mutableListOf<EditorAction>()
        val state = EditorUiState(
            settings = AppSettings(advancedMode = true),
            draft = LabelDraft.fromSettings(LabelSpec.RECT_50X30.id, AppSettings(advancedMode = true)),
            showImageLoadError = true
        )

        composeRule.setContent {
            KKLabelPrinterTheme {
                EditorScreenContent(
                    uiState = state,
                    onAction = { actions.add(it) },
                    callbacks = EditorScreenCallbacks()
                )
            }
        }

        composeRule.onNodeWithText("Could not load the selected image.").assertIsDisplayed()
        composeRule.mainClock.advanceTimeBy(5_000L)
        composeRule.waitForIdle()
        assertTrue(actions.contains(EditorAction.DismissImageError))
    }

    @Test
    fun `given icons panel open when icon and none selected then emits select icon actions`() {
        val actions = mutableListOf<EditorAction>()
        val state = EditorUiState(
            settings = AppSettings(),
            draft = LabelDraft.fromSettings(LabelSpec.RECT_50X30.id, AppSettings()).copy(iconId = "fruit_apple"),
            activePanel = EditorPanel.ICONS
        )

        composeRule.setContent {
            KKLabelPrinterTheme {
                EditorScreenContent(
                    uiState = state,
                    onAction = { actions.add(it) },
                    callbacks = EditorScreenCallbacks()
                )
            }
        }

        composeRule.onNodeWithTag("btn_icon_none").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("btn_icon_fruit_apple")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(listOf(EditorAction.SelectIcon(null), EditorAction.SelectIcon("fruit_apple")), actions)
    }

    @Test
    fun `given image controls panel open when controls tapped then emits all image actions`() {
        val actions = mutableListOf<EditorAction>()
        val draft = LabelDraft.fromSettings(LabelSpec.RECT_50X30.id, AppSettings(advancedMode = true))
            .copy(imageAttachment = ImageAttachment("/tmp/sample.png"))
        val state = EditorUiState(
            settings = AppSettings(advancedMode = true),
            draft = draft,
            activePanel = EditorPanel.IMAGE_CONTROLS
        )

        composeRule.setContent {
            KKLabelPrinterTheme {
                EditorScreenContent(
                    uiState = state,
                    onAction = { actions.add(it) },
                    callbacks = EditorScreenCallbacks()
                )
            }
        }

        IMAGE_CONTROL_TAGS.forEach { tag ->
            composeRule.onNodeWithTag(tag)
                .assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
                .performClick()
        }

        assertEquals(EXPECTED_IMAGE_ACTIONS, actions)
    }

    @Test
    fun `given text style panel open then displays all five text controls`() {
        val actions = mutableListOf<EditorAction>()
        val state = EditorUiState(
            settings = AppSettings(advancedMode = true),
            draft = LabelDraft.fromSettings(LabelSpec.RECT_50X30.id, AppSettings(advancedMode = true)),
            activePanel = EditorPanel.TEXT_STYLE
        )

        composeRule.setContent {
            KKLabelPrinterTheme {
                EditorScreenContent(
                    uiState = state,
                    onAction = { actions.add(it) },
                    callbacks = EditorScreenCallbacks()
                )
            }
        }

        composeRule.onNodeWithTag("select_editor_font").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_style_italic").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("btn_style_bold").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("input_editor_font_size").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_font_size_minus").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("btn_font_size_plus").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("btn_style_underline").assertIsDisplayed().performClick()

        composeRule.onNodeWithTag("select_editor_font").performClick()
        composeRule.onNodeWithTag("editor_font_option_${FontFamilyId.MERRIWEATHER.name}").performClick()

        assertTrue(actions.contains(EditorAction.ToggleItalic))
        assertTrue(actions.contains(EditorAction.ToggleBold))
        assertTrue(actions.contains(EditorAction.StepFontSize(-1)))
        assertTrue(actions.contains(EditorAction.StepFontSize(1)))
        assertTrue(actions.contains(EditorAction.ToggleUnderline))
        assertTrue(actions.contains(EditorAction.SelectFontFamily(FontFamilyId.MERRIWEATHER)))
    }

    private companion object {
        val IMAGE_CONTROL_TAGS = listOf(
            "btn_img_fit",
            "btn_img_center_v",
            "btn_img_center_h",
            "btn_img_move_up",
            "btn_img_move_down",
            "btn_img_move_left",
            "btn_img_move_right",
            "btn_img_delete"
        )

        val EXPECTED_IMAGE_ACTIONS = listOf(
            EditorAction.FitImageToLabel,
            EditorAction.CenterImageVertically,
            EditorAction.CenterImageHorizontally,
            EditorAction.NudgeImage(NudgeDirection.UP),
            EditorAction.NudgeImage(NudgeDirection.DOWN),
            EditorAction.NudgeImage(NudgeDirection.LEFT),
            EditorAction.NudgeImage(NudgeDirection.RIGHT),
            EditorAction.RemoveImage
        )
    }
}
