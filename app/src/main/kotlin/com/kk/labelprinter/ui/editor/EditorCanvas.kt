package com.kk.labelprinter.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kk.labelprinter.R
import com.kk.labelprinter.engine.catalog.LabelSpecCatalog
import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.protocol.LabelShape
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.ui.common.localizedDisplayName
import com.kk.labelprinter.ui.theme.EditorPalette
import com.kk.labelprinter.ui.theme.SeniorUiMetrics

private const val MAX_CORNER_RADIUS_FRACTION: Float = 0.2f
private const val MIN_INLINE_FONT_SP: Int = 14
private const val MAX_INLINE_FONT_SP: Int = 34
private const val INLINE_EDITOR_BACKDROP_ALPHA: Float = 0.88f

internal data class CanvasGestureCallbacks(
    val previewProvider: () -> RenderedLabelPreview?,
    val draftProvider: () -> LabelDraft,
    val isAdvancedProvider: () -> Boolean,
    val isEditingProvider: () -> Boolean,
    val onAction: (EditorAction) -> Unit
)

@Composable
internal fun EditorWorkspaceArea(
    uiState: EditorUiState,
    draft: LabelDraft,
    onAction: (EditorAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val labelSpec = remember(draft.labelSpecId) { LabelSpecCatalog.requireById(draft.labelSpecId) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(EditorPalette.WorkspaceBackground)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
    ) {
        Text(
            text = labelSpec.localizedDisplayName(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        EditorLabelCanvas(
            uiState = uiState,
            draft = draft,
            labelSpec = labelSpec,
            onAction = onAction,
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
        )
        if (uiState.settings.advancedMode && draft.imageAttachment != null) {
            AdjustImageModeButton(
                isSelected = uiState.activePanel == EditorPanel.IMAGE_CONTROLS,
                onClick = { onAction(EditorAction.TogglePanel(EditorPanel.IMAGE_CONTROLS)) }
            )
        }
    }
}

@Composable
private fun EditorLabelCanvas(
    uiState: EditorUiState,
    draft: LabelDraft,
    labelSpec: LabelSpec,
    onAction: (EditorAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val aspectRatio = labelSpec.widthMm.toFloat() / labelSpec.heightMm.toFloat()
    val isImageManipulating = uiState.settings.advancedMode &&
        draft.imageAttachment != null &&
        uiState.activePanel == EditorPanel.IMAGE_CONTROLS
    val canvasCd = stringResource(R.string.editor_label_canvas_cd)

    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val labelShape = resolveLabelShape(labelSpec, aspectRatio, maxWidth, maxHeight)
        val borderColor = if (isImageManipulating) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outline
        }
        Surface(
            modifier = Modifier
                .aspectRatio(aspectRatio, matchHeightConstraintsFirst = aspectRatio < 1f)
                .fillMaxWidth()
                .semantics { contentDescription = canvasCd }
                .testTag("editor_label_canvas"),
            shape = labelShape,
            color = Color.White,
            shadowElevation = 4.dp,
            border = BorderStroke(if (isImageManipulating) 3.dp else 1.5.dp, borderColor)
        ) {
            InteractiveCanvasContent(uiState, draft, labelShape, isImageManipulating, onAction)
        }
    }
}

private fun resolveLabelShape(labelSpec: LabelSpec, aspectRatio: Float, maxWidth: Dp, maxHeight: Dp): Shape =
    if (labelSpec.shape == LabelShape.ROUND) {
        CircleShape
    } else {
        val fraction = (LabelSpecCatalog.cornerRadiusMm(labelSpec) / labelSpec.heightMm.toFloat())
            .coerceIn(0f, MAX_CORNER_RADIUS_FRACTION)
        val baseDim = if (maxWidth / aspectRatio <= maxHeight) maxWidth / aspectRatio else maxHeight
        RoundedCornerShape(baseDim * fraction)
    }

@Composable
private fun InteractiveCanvasContent(
    uiState: EditorUiState,
    draft: LabelDraft,
    labelShape: Shape,
    isImageManipulating: Boolean,
    onAction: (EditorAction) -> Unit
) {
    val latestAction by rememberUpdatedState(onAction)
    val latestPreview by rememberUpdatedState(uiState.preview)
    val latestDraft by rememberUpdatedState(draft)
    val latestAdvanced by rememberUpdatedState(uiState.settings.advancedMode)
    val latestEditing by rememberUpdatedState(uiState.isEditingText)

    val gestureModifier = buildCanvasGestureModifier(
        labelShape = labelShape,
        isImageManipulating = isImageManipulating,
        canDragText = uiState.settings.advancedMode && draft.text.isNotBlank() && !uiState.isEditingText,
        callbacks = CanvasGestureCallbacks(
            previewProvider = { latestPreview },
            draftProvider = { latestDraft },
            isAdvancedProvider = { latestAdvanced },
            isEditingProvider = { latestEditing },
            onAction = { latestAction(it) }
        )
    )

    Box(modifier = gestureModifier, contentAlignment = Alignment.Center) {
        uiState.preview?.let { preview ->
            Image(
                bitmap = preview.bitmap,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
        }
        when {
            uiState.isEditingText -> InlineLabelTextEditor(draft = draft, onAction = onAction)
            draft.text.isBlank() -> Text(
                text = stringResource(R.string.editor_tap_to_enter_text),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.outline,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(16.dp)
                    .testTag("editor_placeholder_text")
            )
        }
    }
}

@Composable
private fun InlineLabelTextEditor(draft: LabelDraft, onAction: (EditorAction) -> Unit) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    var hadFocus by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .background(Color.White.copy(alpha = INLINE_EDITOR_BACKDROP_ALPHA), RoundedCornerShape(8.dp))
            .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        BasicTextField(
            value = draft.text,
            onValueChange = { onAction(EditorAction.UpdateText(it)) },
            textStyle = buildInlineTextStyle(draft),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(
                onDone = {
                    keyboardController?.hide()
                    onAction(EditorAction.FinishTextEdit)
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .onFocusChanged { focusState ->
                    if (focusState.isFocused) {
                        hadFocus = true
                    } else if (hadFocus) {
                        hadFocus = false
                        onAction(EditorAction.FinishTextEdit)
                    }
                }
                .testTag("editor_text_input")
        )
    }
}

private fun buildInlineTextStyle(draft: LabelDraft): TextStyle = TextStyle(
    color = Color.Black,
    fontSize = draft.fontSizePt.coerceIn(MIN_INLINE_FONT_SP, MAX_INLINE_FONT_SP).sp,
    fontFamily = draft.fontFamily.toComposeFontFamily(),
    fontWeight = if (draft.isBold) FontWeight.Bold else FontWeight.Normal,
    fontStyle = if (draft.isItalic) FontStyle.Italic else FontStyle.Normal,
    textDecoration = if (draft.isUnderline) TextDecoration.Underline else TextDecoration.None,
    textAlign = TextAlign.Center
)

@Composable
private fun AdjustImageModeButton(isSelected: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .heightIn(min = SeniorUiMetrics.MinIconTouchTarget)
            .widthIn(min = SeniorUiMetrics.MinIconTouchTarget)
            .testTag("btn_select_image"),
        shape = RoundedCornerShape(SeniorUiMetrics.CardCornerRadius),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        )
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_ui_image),
            contentDescription = null,
            modifier = Modifier.padding(end = 8.dp)
        )
        Text(text = stringResource(R.string.editor_select_image), fontWeight = FontWeight.Bold)
    }
}

private fun FontFamilyId.toComposeFontFamily(): FontFamily = when (this) {
    FontFamilyId.MERRIWEATHER -> FontFamily.Serif
    FontFamilyId.ATKINSON_HYPERLEGIBLE,
    FontFamilyId.ROBOTO,
    FontFamilyId.NUNITO,
    FontFamilyId.PATRICK_HAND -> FontFamily.SansSerif
}
