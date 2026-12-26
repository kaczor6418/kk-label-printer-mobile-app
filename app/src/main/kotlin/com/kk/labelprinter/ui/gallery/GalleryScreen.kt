package com.kk.labelprinter.ui.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kk.labelprinter.R
import com.kk.labelprinter.data.templates.SavedTemplate
import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.engine.model.OffsetPx
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.ui.theme.KKLabelPrinterTheme
import com.kk.labelprinter.ui.theme.SeniorUiMetrics

/** Stateful entry point wiring [GalleryViewModel] and navigation callbacks. */
@Composable
fun GalleryScreen(
    viewModel: GalleryViewModel,
    onBack: () -> Unit,
    onOpenEditor: (String) -> Unit,
    onOpenPrint: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    GalleryScreenContent(
        uiState = uiState,
        onAction = viewModel::onAction,
        callbacks = GalleryScreenCallbacks(
            onBack = onBack,
            onOpenEditor = onOpenEditor,
            onOpenPrint = onOpenPrint
        )
    )
}

/** Stateless [GalleryScreen] presentation rendered by production code, tests, and previews. */
@Composable
fun GalleryScreenContent(
    uiState: GalleryUiState,
    onAction: (GalleryAction) -> Unit,
    callbacks: GalleryScreenCallbacks
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = { GalleryTopBar(onBack = callbacks.onBack) }
    ) { innerPadding ->
        when {
            uiState.items.isEmpty() && uiState.isLoading ->
                GalleryLoadingState(modifier = Modifier.padding(innerPadding))
            uiState.items.isEmpty() ->
                GalleryEmptyState(modifier = Modifier.padding(innerPadding))
            else ->
                GalleryTemplateList(
                    items = uiState.items,
                    onAction = onAction,
                    callbacks = callbacks,
                    modifier = Modifier.padding(innerPadding)
                )
        }
    }

    if (uiState.pendingDeleteTemplateId != null) {
        DeleteTemplateConfirmationDialog(
            onConfirm = { onAction(GalleryAction.ConfirmDelete) },
            onDismiss = { onAction(GalleryAction.DismissDelete) }
        )
    }
}

@Composable
private fun GalleryTemplateList(
    items: List<GalleryItemUi>,
    onAction: (GalleryAction) -> Unit,
    callbacks: GalleryScreenCallbacks,
    modifier: Modifier = Modifier
) {
    val matchingItems = items.filter { it.isMatching }
    val mismatchedItems = items.filter { !it.isMatching }
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .testTag("gallery_list"),
        contentPadding = PaddingValues(
            horizontal = SeniorUiMetrics.ScreenHorizontalPadding,
            vertical = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(items = matchingItems, key = { it.template.id }) { item ->
            GalleryTemplateCard(
                item = item,
                onDeleteClick = { onAction(GalleryAction.RequestDelete(item.template.id)) },
                onEditClick = { onAction(GalleryAction.EditTemplate(item.template.id, callbacks.onOpenEditor)) },
                onPrintClick = { onAction(GalleryAction.PrintTemplate(item.template.id, callbacks.onOpenPrint)) }
            )
        }
        if (mismatchedItems.isNotEmpty()) {
            item(key = "gallery_mismatch_section_header") {
                MismatchedTemplatesSectionHeader(showDivider = matchingItems.isNotEmpty())
            }
            items(items = mismatchedItems, key = { it.template.id }) { item ->
                GalleryTemplateCard(
                    item = item,
                    onDeleteClick = { onAction(GalleryAction.RequestDelete(item.template.id)) },
                    onEditClick = { onAction(GalleryAction.EditTemplate(item.template.id, callbacks.onOpenEditor)) },
                    onPrintClick = { onAction(GalleryAction.PrintTemplate(item.template.id, callbacks.onOpenPrint)) }
                )
            }
        }
    }
}

@Composable
private fun MismatchedTemplatesSectionHeader(showDivider: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .testTag("gallery_mismatch_section_header"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (showDivider) {
            HorizontalDivider(modifier = Modifier.padding(bottom = 8.dp))
        }
        Text(
            text = stringResource(R.string.gallery_mismatch_section_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = stringResource(R.string.gallery_mismatch_section_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun GalleryLoadingState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("gallery_loading"),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(modifier = Modifier.size(40.dp))
    }
}

@Composable
private fun GalleryEmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(SeniorUiMetrics.ScreenHorizontalPadding)
            .testTag("gallery_empty_state"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_ui_icons_grid),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(48.dp)
        )
        Text(
            text = stringResource(R.string.gallery_empty),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.gallery_empty_hint),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DeleteTemplateConfirmationDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("dialog_delete_template"),
        title = {
            Text(text = stringResource(R.string.gallery_delete_title), style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Text(text = stringResource(R.string.gallery_delete_message), style = MaterialTheme.typography.bodyLarge)
        },
        confirmButton = { DeleteConfirmButton(onConfirm = onConfirm) },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .widthIn(min = SeniorUiMetrics.MinIconTouchTarget)
                    .heightIn(min = SeniorUiMetrics.MinIconTouchTarget)
                    .testTag("btn_cancel_delete")
            ) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    )
}

@Composable
private fun DeleteConfirmButton(onConfirm: () -> Unit) {
    Button(
        onClick = onConfirm,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError
        ),
        modifier = Modifier
            .widthIn(min = SeniorUiMetrics.MinIconTouchTarget)
            .heightIn(min = SeniorUiMetrics.MinIconTouchTarget)
            .testTag("btn_confirm_delete")
    ) {
        Text(
            text = stringResource(R.string.action_delete),
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GalleryTopBar(onBack: () -> Unit) {
    Column {
        CenterAlignedTopAppBar(
            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                navigationIconContentColor = MaterialTheme.colorScheme.onSurface
            ),
            title = {
                Text(
                    text = stringResource(R.string.title_gallery),
                    style = MaterialTheme.typography.titleLarge
                )
            },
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
private fun GalleryScreenPreview() {
    KKLabelPrinterTheme {
        val sampleMatch = SavedTemplate(
            id = "1",
            labelSpecId = LabelSpec.RECT_50X30.id,
            text = "Ogórki kiszone",
            fontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
            fontSizePt = 20,
            isBold = false,
            isItalic = false,
            isUnderline = false,
            textOffsetPx = OffsetPx(),
            isTextManuallyMoved = false,
            iconId = null,
            formattedDate = "25-12-2026",
            imageAttachment = null,
            isNegative = false,
            createdAt = 200L
        )
        val sampleMismatch = sampleMatch.copy(
            id = "2",
            labelSpecId = LabelSpec.ROUND_50.id,
            text = "Miód lipowy",
            createdAt = 100L
        )
        GalleryScreenContent(
            uiState = GalleryUiState(
                activeLabelSpecId = LabelSpec.RECT_50X30.id,
                items = listOf(
                    GalleryItemUi(sampleMatch, isMatching = true),
                    GalleryItemUi(sampleMismatch, isMatching = false)
                ),
                isLoading = false
            ),
            onAction = {},
            callbacks = GalleryScreenCallbacks()
        )
    }
}
