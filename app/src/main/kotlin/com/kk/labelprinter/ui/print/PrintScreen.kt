package com.kk.labelprinter.ui.print

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kk.labelprinter.R
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.ui.theme.KKLabelPrinterTheme
import com.kk.labelprinter.ui.theme.SeniorUiMetrics

/** Stateful entry point wiring [PrintViewModel] and [PrintScreenContent]. */
@Composable
fun PrintScreen(viewModel: PrintViewModel, onBack: () -> Unit) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    PrintScreenContent(
        uiState = uiState,
        onAction = viewModel::onAction,
        callbacks = PrintScreenCallbacks(onBack = onBack)
    )
}

/** Stateless [PrintScreen] presentation rendered by production code, UI tests, and previews. */
@Composable
fun PrintScreenContent(uiState: PrintUiState, onAction: (PrintAction) -> Unit, callbacks: PrintScreenCallbacks) {
    val snackbarHostState = remember { SnackbarHostState() }
    val printSuccessText = stringResource(R.string.print_success)
    val templateSavedText = stringResource(R.string.print_template_saved)

    LaunchedEffect(uiState.showPrintSuccess) {
        if (uiState.showPrintSuccess) {
            snackbarHostState.showSnackbar(printSuccessText)
            onAction(PrintAction.DismissPrintSuccess)
        }
    }
    LaunchedEffect(uiState.showTemplateSaved) {
        if (uiState.showTemplateSaved) {
            snackbarHostState.showSnackbar(templateSavedText)
            onAction(PrintAction.DismissTemplateSaved)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = { PrintTopBar(onBack = callbacks.onBack) }
    ) { innerPadding ->
        PrintScreenBody(
            uiState = uiState,
            snackbarHostState = snackbarHostState,
            onAction = onAction,
            modifier = Modifier.padding(innerPadding)
        )
    }

    uiState.progress?.let { activeProgress ->
        PrintProgressDialog(
            progress = activeProgress,
            onCancel = { onAction(PrintAction.CancelPrint) }
        )
    }
    uiState.error?.let { activeError ->
        PrintErrorDialog(
            error = activeError,
            onRetry = { onAction(PrintAction.RetryPrint) },
            onDismiss = { onAction(PrintAction.DismissError) }
        )
    }
}

@Composable
private fun PrintScreenBody(
    uiState: PrintUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (PrintAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = SeniorUiMetrics.ScreenHorizontalPadding, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(SeniorUiMetrics.SectionSpacing)
    ) {
        Box(modifier = Modifier.weight(1f)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PrintLabelPreviewSection(
                    labelSpec = uiState.labelSpec,
                    printerModel = uiState.printerModel,
                    preview = uiState.preview
                )
                PrintCopiesSelector(
                    copies = uiState.copies,
                    copiesInput = uiState.copiesInput,
                    enabled = !uiState.isBusy,
                    onStepCopies = { onAction(PrintAction.StepCopies(it)) },
                    onUpdateInput = { onAction(PrintAction.UpdateCopiesInput(it)) }
                )
                PrintNegativeRow(
                    isNegative = uiState.isNegative,
                    enabled = !uiState.isBusy,
                    onToggle = { onAction(PrintAction.ToggleNegative(it)) }
                )
            }
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
        if (uiState.isEmptyLabel) {
            EmptyLabelWarningText()
        }
        PrintActionButtons(uiState = uiState, onAction = onAction)
    }
}

@Composable
private fun PrintActionButtons(uiState: PrintUiState, onAction: (PrintAction) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (uiState.advancedMode) {
            OutlinedButton(
                onClick = { onAction(PrintAction.SaveTemplate) },
                enabled = !uiState.isSavingTemplate && !uiState.isBusy,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = SeniorUiMetrics.MinActionButtonHeight)
                    .testTag("btn_save_template")
            ) {
                Text(
                    text = stringResource(R.string.action_save),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
        Button(
            onClick = { onAction(PrintAction.ExecutePrint) },
            enabled = uiState.canPrint,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SeniorUiMetrics.PrimaryHeroButtonHeight)
                .testTag("btn_print_execute")
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_ui_print),
                contentDescription = null,
                modifier = Modifier
                    .padding(end = 10.dp)
                    .size(22.dp)
            )
            Text(
                text = stringResource(R.string.action_print_submit),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun EmptyLabelWarningText() {
    Text(
        text = stringResource(R.string.print_empty_label_warning),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("txt_empty_label_warning")
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PrintTopBar(onBack: () -> Unit) {
    Column {
        CenterAlignedTopAppBar(
            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                navigationIconContentColor = MaterialTheme.colorScheme.onSurface
            ),
            title = { Text(text = stringResource(R.string.title_print), style = MaterialTheme.typography.titleLarge) },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .sizeIn(
                            minWidth = SeniorUiMetrics.MinIconTouchTarget,
                            minHeight = SeniorUiMetrics.MinIconTouchTarget
                        )
                        .testTag("btn_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back)
                    )
                }
            }
        )
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        )
    }
}

@Preview(showBackground = true, locale = "pl")
@Composable
private fun PrintScreenSimplePreview() {
    KKLabelPrinterTheme {
        PrintScreenContent(
            uiState = PrintUiState(labelSpec = LabelSpec.RECT_50X30, advancedMode = false),
            onAction = {},
            callbacks = PrintScreenCallbacks()
        )
    }
}

@Preview(showBackground = true, locale = "pl")
@Composable
private fun PrintScreenAdvancedPreview() {
    KKLabelPrinterTheme {
        PrintScreenContent(
            uiState = PrintUiState(
                labelSpec = LabelSpec.ROUND_50,
                advancedMode = true,
                copies = 3,
                isNegative = true
            ),
            onAction = {},
            callbacks = PrintScreenCallbacks()
        )
    }
}
