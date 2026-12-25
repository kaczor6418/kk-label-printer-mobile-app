package com.kk.labelprinter.ui.print

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kk.labelprinter.R
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.protocol.PrinterModel
import com.kk.labelprinter.ui.common.localizedDisplayName
import com.kk.labelprinter.ui.common.resolveLabelComposeShape
import com.kk.labelprinter.ui.editor.RenderedLabelPreview
import com.kk.labelprinter.ui.settings.NumericInputState
import com.kk.labelprinter.ui.theme.EditorPalette
import com.kk.labelprinter.ui.theme.SeniorUiMetrics

@Composable
internal fun PrintLabelPreviewSection(
    labelSpec: LabelSpec,
    printerModel: PrinterModel,
    preview: RenderedLabelPreview?,
    modifier: Modifier = Modifier
) {
    val previewCd = stringResource(R.string.print_preview_cd)
    val aspectRatio = labelSpec.widthMm.toFloat() / labelSpec.heightMm.toFloat()

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = EditorPalette.WorkspaceBackground,
        shape = RoundedCornerShape(SeniorUiMetrics.CardCornerRadius)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "${labelSpec.localizedDisplayName()} • ${printerModel.dpi} DPI",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            PrintPreviewFrame(
                labelSpec = labelSpec,
                aspectRatio = aspectRatio,
                previewCd = previewCd,
                preview = preview
            )
        }
    }
}

@Composable
private fun PrintPreviewFrame(
    labelSpec: LabelSpec,
    aspectRatio: Float,
    previewCd: String,
    preview: RenderedLabelPreview?
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp, max = 148.dp),
        contentAlignment = Alignment.Center
    ) {
        val shape = resolveLabelComposeShape(labelSpec, maxWidth, maxHeight)
        Surface(
            modifier = Modifier
                .aspectRatio(aspectRatio, matchHeightConstraintsFirst = aspectRatio < 1f)
                .fillMaxWidth()
                .semantics { contentDescription = previewCd }
                .testTag("print_preview_image"),
            shape = shape,
            color = Color.White,
            shadowElevation = 4.dp,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline)
        ) {
            if (preview != null) {
                Image(
                    bitmap = preview.bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(36.dp))
                }
            }
        }
    }
}

@Composable
internal fun PrintCopiesSelector(
    copies: Int,
    copiesInput: NumericInputState,
    enabled: Boolean,
    onStepCopies: (Int) -> Unit,
    onUpdateInput: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.print_copies_label),
            style = MaterialTheme.typography.titleMedium
        )
        PrintCopiesStepperRow(
            copies = copies,
            copiesInput = copiesInput,
            enabled = enabled,
            onStepCopies = onStepCopies,
            onUpdateInput = onUpdateInput
        )
        if (copiesInput.isInvalid) {
            Text(
                text = stringResource(
                    R.string.print_copies_range_hint,
                    PrintUiState.MIN_COPIES,
                    PrintUiState.MAX_COPIES
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun PrintCopiesStepperRow(
    copies: Int,
    copiesInput: NumericInputState,
    enabled: Boolean,
    onStepCopies: (Int) -> Unit,
    onUpdateInput: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
    ) {
        CopiesStepperButton(
            enabled = enabled && copies > PrintUiState.MIN_COPIES,
            testTag = "btn_copies_minus",
            onClick = { onStepCopies(-1) }
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_ui_minus),
                contentDescription = stringResource(R.string.print_decrease_copies)
            )
        }
        OutlinedTextField(
            value = copiesInput.text,
            onValueChange = onUpdateInput,
            enabled = enabled,
            singleLine = true,
            isError = copiesInput.isInvalid,
            textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
                .width(104.dp)
                .testTag("input_copies")
        )
        CopiesStepperButton(
            enabled = enabled && copies < PrintUiState.MAX_COPIES,
            testTag = "btn_copies_plus",
            onClick = { onStepCopies(1) }
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(R.string.print_increase_copies)
            )
        }
    }
}

@Composable
private fun CopiesStepperButton(enabled: Boolean, testTag: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .sizeIn(
                minWidth = SeniorUiMetrics.MinIconTouchTarget,
                minHeight = SeniorUiMetrics.MinIconTouchTarget
            )
            .testTag(testTag),
        content = icon
    )
}

@Composable
internal fun PrintNegativeRow(isNegative: Boolean, enabled: Boolean, onToggle: (Boolean) -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = SeniorUiMetrics.MinIconTouchTarget)
            .toggleable(
                value = isNegative,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = onToggle
            )
            .testTag("chk_negative"),
        shape = RoundedCornerShape(SeniorUiMetrics.CardCornerRadius),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Checkbox(checked = isNegative, onCheckedChange = null, enabled = enabled)
            Text(
                text = stringResource(R.string.print_negative),
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}
