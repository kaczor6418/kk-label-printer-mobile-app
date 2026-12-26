package com.kk.labelprinter.ui.editor

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kk.labelprinter.R
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.ImageAttachment
import com.kk.labelprinter.engine.model.LabelDraft
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.ui.theme.KKLabelPrinterTheme
import com.kk.labelprinter.ui.theme.SeniorUiMetrics
import kotlinx.coroutines.launch

/** Stateful entry point wiring [LabelSessionViewModel] and Android Photo Picker (`PickVisualMedia.ImageOnly`). */
@Composable
fun EditorScreen(
    labelSpecId: String,
    sessionViewModel: LabelSessionViewModel,
    draftImageStorage: DraftImageStorage,
    navigation: EditorScreenCallbacks
) {
    val uiState by sessionViewModel.uiState.collectAsStateWithLifecycle()
    val appContext = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()

    LaunchedEffect(labelSpecId) {
        sessionViewModel.ensureDraftForSpec(labelSpecId)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = draftImageStorage.importFromContentUri(appContext, uri)
                result.fold(
                    onSuccess = { path -> sessionViewModel.onAction(EditorAction.ImageImported(path)) },
                    onFailure = { sessionViewModel.onAction(EditorAction.ImageImportFailed) }
                )
            }
        }
    }

    EditorScreenContent(
        uiState = uiState,
        onAction = sessionViewModel::onAction,
        callbacks = navigation.copy(
            onRequestPickImage = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        )
    )
}

/** Stateless [EditorScreen] presentation used by production code, Compose UI tests, and previews. */
@Composable
fun EditorScreenContent(uiState: EditorUiState, onAction: (EditorAction) -> Unit, callbacks: EditorScreenCallbacks) {
    val snackbarHostState = remember { SnackbarHostState() }
    val imageErrorText = stringResource(R.string.editor_image_load_error)

    LaunchedEffect(uiState.showImageLoadError) {
        if (uiState.showImageLoadError) {
            snackbarHostState.showSnackbar(imageErrorText)
            onAction(EditorAction.DismissImageError)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            EditorTopBar(
                onBack = callbacks.onBack,
                onGoToPrint = callbacks.onGoToPrint,
                onOpenSettings = callbacks.onOpenSettings
            )
        }
    ) { innerPadding ->
        uiState.draft?.let { draft ->
            EditorScaffoldBody(
                uiState = uiState,
                draft = draft,
                onAction = onAction,
                onRequestPickImage = callbacks.onRequestPickImage,
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@Composable
private fun EditorScaffoldBody(
    uiState: EditorUiState,
    draft: LabelDraft,
    onAction: (EditorAction) -> Unit,
    onRequestPickImage: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        EditorWorkspaceArea(
            uiState = uiState,
            draft = draft,
            onAction = onAction,
            modifier = Modifier.weight(1f)
        )
        EditorActivePanel(uiState = uiState, draft = draft, onAction = onAction)
        FloatingEditorToolbar(
            hasDate = draft.formattedDate != null,
            advancedMode = uiState.settings.advancedMode,
            activePanel = uiState.activePanel,
            onAction = onAction,
            onRequestPickImage = onRequestPickImage
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorTopBar(onBack: () -> Unit, onGoToPrint: () -> Unit, onOpenSettings: () -> Unit) {
    Column {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                actionIconContentColor = MaterialTheme.colorScheme.onSurface
            ),
            title = { PrintTopBarButton(onGoToPrint = onGoToPrint) },
            navigationIcon = {
                TopBarIconAction(
                    onClick = onBack,
                    testTag = "btn_back",
                    content = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                )
            },
            actions = {
                TopBarIconAction(
                    onClick = onOpenSettings,
                    testTag = "btn_open_settings",
                    content = {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.cd_settings)
                        )
                    }
                )
            }
        )
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        )
    }
}

@Composable
private fun PrintTopBarButton(onGoToPrint: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = onGoToPrint,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .height(40.dp)
                .testTag("btn_go_to_print")
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_ui_print),
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.action_print),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun TopBarIconAction(onClick: () -> Unit, testTag: String, content: @Composable () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .sizeIn(minWidth = SeniorUiMetrics.MinIconTouchTarget, minHeight = SeniorUiMetrics.MinIconTouchTarget)
            .testTag(testTag),
        content = content
    )
}

@Preview(showBackground = true, locale = "pl")
@Composable
private fun EditorScreenSimplePreview() {
    KKLabelPrinterTheme {
        EditorScreenContent(
            uiState = EditorUiState(
                settings = AppSettings(advancedMode = false),
                draft = LabelDraft.fromSettings(LabelSpec.RECT_50X30.id, AppSettings())
            ),
            onAction = {},
            callbacks = EditorScreenCallbacks()
        )
    }
}

@Preview(showBackground = true, locale = "pl")
@Composable
private fun EditorScreenAdvancedPreview() {
    KKLabelPrinterTheme {
        val advanced = AppSettings(advancedMode = true)
        EditorScreenContent(
            uiState = EditorUiState(
                settings = advanced,
                draft = LabelDraft.fromSettings(LabelSpec.ROUND_50.id, advanced).copy(
                    text = "Powidła",
                    formattedDate = "25-12-2026",
                    imageAttachment = ImageAttachment("/tmp/sample.png")
                ),
                activePanel = EditorPanel.IMAGE_CONTROLS
            ),
            onAction = {},
            callbacks = EditorScreenCallbacks()
        )
    }
}
