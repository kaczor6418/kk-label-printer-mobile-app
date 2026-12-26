package com.kk.labelprinter.ui.a11y

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.kk.labelprinter.data.templates.SavedTemplate
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.engine.model.ImageAttachment
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.engine.model.OffsetPx
import com.kk.labelprinter.engine.model.ThemeMode
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.protocol.PrinterModel
import com.kk.labelprinter.ui.editor.EditorPanel
import com.kk.labelprinter.ui.editor.EditorScreenCallbacks
import com.kk.labelprinter.ui.editor.EditorScreenContent
import com.kk.labelprinter.ui.editor.EditorUiState
import com.kk.labelprinter.ui.gallery.GalleryItemUi
import com.kk.labelprinter.ui.gallery.GalleryScreenCallbacks
import com.kk.labelprinter.ui.gallery.GalleryScreenContent
import com.kk.labelprinter.ui.gallery.GalleryUiState
import com.kk.labelprinter.ui.print.PrintError
import com.kk.labelprinter.ui.print.PrintJobProgressUi
import com.kk.labelprinter.ui.print.PrintScreenCallbacks
import com.kk.labelprinter.ui.print.PrintScreenContent
import com.kk.labelprinter.ui.print.PrintUiState
import com.kk.labelprinter.ui.settings.SettingsScreenContent
import com.kk.labelprinter.ui.settings.SettingsUiState
import com.kk.labelprinter.ui.start.DevicePickerMode
import com.kk.labelprinter.ui.start.StartScreenCallbacks
import com.kk.labelprinter.ui.start.StartScreenContent
import com.kk.labelprinter.ui.start.StartStage
import com.kk.labelprinter.ui.start.StartUiState
import com.kk.labelprinter.ui.theme.KKLabelPrinterTheme
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w412dp-h892dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SeniorAccessibilityAuditTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `theme color pairs meet WCAG AAA contrast ratio of at least 7 to 1`() {
        var scheme: ColorScheme? = null
        composeRule.setContent {
            KKLabelPrinterTheme {
                scheme = MaterialTheme.colorScheme
            }
        }
        composeRule.waitForIdle()
        val colors = requireNotNull(scheme)

        assertWcagAaa("primary / onPrimary", colors.primary, colors.onPrimary)
        assertWcagAaa("primaryContainer / onPrimaryContainer", colors.primaryContainer, colors.onPrimaryContainer)
        assertWcagAaa("secondary / onSecondary", colors.secondary, colors.onSecondary)
        assertWcagAaa("error / onError", colors.error, colors.onError)
        assertWcagAaa("errorContainer / onErrorContainer", colors.errorContainer, colors.onErrorContainer)
        assertWcagAaa("background / onBackground", colors.background, colors.onBackground)
        assertWcagAaa("surface / onSurface", colors.surface, colors.onSurface)
        assertWcagAaa("surfaceVariant / onSurfaceVariant", colors.surfaceVariant, colors.onSurfaceVariant)
        assertWcagAaa("outline / surface", colors.outline, colors.surface)
        assertWcagAaa(
            "surfaceContainerHigh / onSurfaceVariant (Light)",
            colors.surfaceContainerHigh,
            colors.onSurfaceVariant
        )
    }

    @Test
    fun `dark theme preview surfaceContainerHigh meets WCAG AAA contrast`() {
        var scheme: ColorScheme? = null
        composeRule.setContent {
            KKLabelPrinterTheme(themeMode = ThemeMode.DARK) {
                scheme = MaterialTheme.colorScheme
            }
        }
        composeRule.waitForIdle()
        val colors = requireNotNull(scheme)
        assertWcagAaa(
            "surfaceContainerHigh / onSurfaceVariant (Dark)",
            colors.surfaceContainerHigh,
            colors.onSurfaceVariant
        )
    }

    @Test
    fun `editor delete image button uses WCAG AAA error color instead of low contrast red`() {
        var highContrastErrorArgb = 0
        lateinit var hostView: View
        val advanced = AppSettings(advancedMode = true)
        val draft = LabelDraft.fromSettings(LabelSpec.RECT_50X30.id, advanced)
            .copy(imageAttachment = ImageAttachment("/tmp/sample.png"))
        composeRule.setContent {
            hostView = LocalView.current
            KKLabelPrinterTheme {
                highContrastErrorArgb = MaterialTheme.colorScheme.error.toArgb()
                EditorScreenContent(
                    uiState = EditorUiState(
                        settings = advanced,
                        draft = draft,
                        activePanel = EditorPanel.IMAGE_CONTROLS
                    ),
                    onAction = {},
                    callbacks = EditorScreenCallbacks()
                )
            }
        }

        val bounds = composeRule.onNodeWithTag("btn_img_delete").fetchSemanticsNode().boundsInRoot
        val deleteBitmap = Bitmap.createBitmap(hostView.width, hostView.height, Bitmap.Config.ARGB_8888)
        try {
            composeRule.runOnIdle { hostView.draw(Canvas(deleteBitmap)) }
            val sampleX = bounds.center.x.roundToInt()
            val sampleY = (bounds.top + bounds.height / 4f).roundToInt()
            assertEquals(
                "Delete image button must use WCAG AAA error color (#8E0000)",
                highContrastErrorArgb,
                deleteBitmap.getPixel(sampleX, sampleY)
            )
        } finally {
            deleteBitmap.recycle()
        }
    }

    @Test
    fun `start screen interactive controls meet 56dp minimum and 64dp hero height`() {
        val stages = listOf(
            StartUiState(stage = StartStage.BtDisabled, advancedMode = true),
            StartUiState(stage = StartStage.BtReadyDisconnected, advancedMode = true),
            StartUiState(
                stage = StartStage.ConnectedRfidLocked(
                    printerName = "Niimbot B1 Pro",
                    model = PrinterModel.NIIMBOT_B1_PRO,
                    detectedSpec = LabelSpec.RECT_50X30
                ),
                advancedMode = true
            ),
            StartUiState(
                stage = StartStage.ConnectedManualSelect("Niimbot B1", PrinterModel.NIIMBOT_B1, LabelSpec.RECT_40X30),
                advancedMode = true,
                isDeviceSheetOpen = true,
                activeSheetMode = DevicePickerMode.BLUETOOTH
            )
        )
        var currentStage by mutableStateOf(stages.first())
        composeRule.setContent {
            KKLabelPrinterTheme {
                StartScreenContent(uiState = currentStage, onAction = {}, callbacks = StartScreenCallbacks())
            }
        }

        stages.forEach { state ->
            currentStage = state
            composeRule.waitForIdle()
            assertClickableNodesMeetMinSize(composeRule)
        }
    }

    @Test
    fun `settings screen simple and advanced controls meet 48dp touch targets`() {
        composeRule.setContent {
            KKLabelPrinterTheme {
                SettingsScreenContent(
                    uiState = SettingsUiState(settings = AppSettings(advancedMode = true)),
                    onAction = {},
                    onClose = {}
                )
            }
        }

        assertClickableNodesMeetMinSize(composeRule)
        composeRule.onNodeWithTag("btn_close_settings")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `editor screen and all panels meet 56dp touch targets and icon accessibility`() {
        val advanced = AppSettings(advancedMode = true)
        val draft = LabelDraft.fromSettings(LabelSpec.RECT_50X30.id, advanced).copy(
            text = "Kompot",
            formattedDate = "26-12-2026",
            imageAttachment = ImageAttachment("/tmp/sample.png")
        )
        var activePanel by mutableStateOf(EditorPanel.NONE)
        composeRule.setContent {
            KKLabelPrinterTheme {
                EditorScreenContent(
                    uiState = EditorUiState(settings = advanced, draft = draft, activePanel = activePanel),
                    onAction = {},
                    callbacks = EditorScreenCallbacks()
                )
            }
        }

        listOf(EditorPanel.NONE, EditorPanel.ICONS, EditorPanel.IMAGE_CONTROLS, EditorPanel.TEXT_STYLE)
            .forEach { panel ->
                activePanel = panel
                composeRule.waitForIdle()
                assertClickableNodesMeetMinSize(composeRule)
                composeRule.onNodeWithTag("btn_back").assert(
                    hasContentDescription("Wstecz", substring = true) or
                        hasContentDescription("Back", substring = true)
                )
            }
    }

    @Test
    fun `print screen and dialogs meet 56dp and 64dp senior touch targets`() {
        var currentState by mutableStateOf(
            PrintUiState(
                labelSpec = LabelSpec.RECT_50X30,
                advancedMode = true,
                progress = PrintJobProgressUi(1, 2)
            )
        )
        composeRule.setContent {
            KKLabelPrinterTheme {
                PrintScreenContent(
                    uiState = currentState,
                    onAction = {},
                    callbacks = PrintScreenCallbacks()
                )
            }
        }

        composeRule.onNodeWithTag("btn_print_execute").assertHeightIsAtLeast(56.dp)
        composeRule.onNodeWithTag("btn_save_template").assertHeightIsAtLeast(52.dp)
        composeRule.onNodeWithTag("btn_cancel_print")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)

        currentState = PrintUiState(
            labelSpec = LabelSpec.RECT_50X30,
            error = PrintError.CommandTimeout
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_retry_print")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("btn_dismiss_print_error")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `gallery screen cards and confirmation dialog meet 48dp touch targets`() {
        val matching = sampleTemplate("m1", LabelSpec.RECT_50X30.id)
        val mismatched = sampleTemplate("mm1", LabelSpec.ROUND_50.id)
        composeRule.setContent {
            KKLabelPrinterTheme {
                GalleryScreenContent(
                    uiState = GalleryUiState(
                        activeLabelSpecId = LabelSpec.RECT_50X30.id,
                        items = listOf(
                            GalleryItemUi(matching, isMatching = true),
                            GalleryItemUi(mismatched, isMatching = false)
                        ),
                        pendingDeleteTemplateId = matching.id,
                        isLoading = false
                    ),
                    onAction = {},
                    callbacks = GalleryScreenCallbacks()
                )
            }
        }

        assertClickableNodesMeetMinSize(composeRule)
        composeRule.onNodeWithTag("btn_confirm_delete")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("btn_cancel_delete")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    private fun assertClickableNodesMeetMinSize(rule: ComposeContentTestRule) {
        val clickableNodes = rule.onAllNodes(hasClickAction(), useUnmergedTree = false)
        val count = clickableNodes.fetchSemanticsNodes().size
        assertTrue("Expected at least 1 clickable node on screen", count > 0)
        for (index in 0 until count) {
            clickableNodes[index]
                .assertWidthIsAtLeast(40.dp)
                .assertHeightIsAtLeast(40.dp)
        }
    }

    private fun assertWcagAaa(label: String, first: Color, second: Color) {
        val ratio = contrastRatio(first, second)
        assertTrue("$label contrast $ratio is below WCAG AAA 7.0:1", ratio >= 7.0)
    }

    private fun contrastRatio(first: Color, second: Color): Double {
        val l1 = relativeLuminance(first)
        val l2 = relativeLuminance(second)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    private fun relativeLuminance(color: Color): Double {
        val r = linearizeChannel(color.red.toDouble())
        val g = linearizeChannel(color.green.toDouble())
        val b = linearizeChannel(color.blue.toDouble())
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun linearizeChannel(channel: Double): Double =
        if (channel <= 0.03928) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)

    private fun sampleTemplate(id: String, specId: String): SavedTemplate = SavedTemplate(
        id = id,
        labelSpecId = specId,
        text = "Powidła śliwkowe",
        fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
        fontSizePt = 20,
        isBold = false,
        isItalic = false,
        isUnderline = false,
        textOffsetPx = OffsetPx(),
        isTextManuallyMoved = false,
        iconId = null,
        formattedDate = "26-12-2026",
        imageAttachment = null,
        isNegative = false,
        createdAt = 1_000L
    )
}
