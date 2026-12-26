package com.kk.labelprinter.ui.start

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kk.labelprinter.R
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.protocol.PrinterModel
import com.kk.labelprinter.ui.theme.KKLabelPrinterTheme
import com.kk.labelprinter.ui.theme.SeniorUiMetrics

private enum class PendingBluetoothAction {
    ENABLE_ADAPTER,
    OPEN_PICKER
}

/** Stateful entry point for [StartScreen] handling Bluetooth permissions and system enable intent. */
@Composable
fun StartScreen(
    viewModel: StartViewModel,
    onOpenSettings: () -> Unit,
    onStartClick: (LabelSpec) -> Unit,
    onGalleryClick: (LabelSpec) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val runWithBluetoothPermission = rememberBluetoothActionRunner(context, viewModel)

    StartScreenContent(
        uiState = uiState,
        onAction = viewModel::onAction,
        callbacks = StartScreenCallbacks(
            onOpenSettings = onOpenSettings,
            onEnableBluetooth = { runWithBluetoothPermission(PendingBluetoothAction.ENABLE_ADAPTER) },
            onConnectBluetooth = { runWithBluetoothPermission(PendingBluetoothAction.OPEN_PICKER) },
            onOpenBluetoothSettings = { openBluetoothSettingsSafely(context) },
            onStartClick = onStartClick,
            onGalleryClick = onGalleryClick
        )
    )
}

@Composable
private fun rememberBluetoothActionRunner(
    context: Context,
    viewModel: StartViewModel
): (PendingBluetoothAction) -> Unit {
    var pendingAction by remember { mutableStateOf<PendingBluetoothAction?>(null) }
    val btEnableLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshBluetoothState()
    }
    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val action = pendingAction
        pendingAction = null
        if (results.isNotEmpty() && results.values.all { it }) {
            when (action) {
                PendingBluetoothAction.ENABLE_ADAPTER ->
                    btEnableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                PendingBluetoothAction.OPEN_PICKER ->
                    viewModel.onAction(StartAction.OpenBluetoothPicker)
                null -> Unit
            }
        } else {
            viewModel.onAction(StartAction.BluetoothPermissionDenied)
        }
    }
    return { action ->
        val missing = missingBluetoothPermissions(context)
        if (missing.isEmpty()) {
            if (action == PendingBluetoothAction.ENABLE_ADAPTER) {
                btEnableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            } else {
                viewModel.onAction(StartAction.OpenBluetoothPicker)
            }
        } else {
            pendingAction = action
            btPermissionLauncher.launch(missing.toTypedArray())
        }
    }
}

private fun openBluetoothSettingsSafely(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
    } catch (exception: ActivityNotFoundException) {
        Log.w("StartScreen", "Bluetooth settings activity unavailable", exception)
    }
}

/** Stateless [StartScreen] presentation rendered by tests, previews, and [StartScreen]. */
@Composable
fun StartScreenContent(
    uiState: StartUiState,
    onAction: (StartAction) -> Unit,
    callbacks: StartScreenCallbacks = StartScreenCallbacks()
) {
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
        topBar = { StartTopBar(onOpenSettings = callbacks.onOpenSettings) }
    ) { innerPadding ->
        StartScreenBody(
            uiState = uiState,
            onAction = onAction,
            callbacks = callbacks,
            modifier = Modifier.padding(innerPadding)
        )
    }

    if (uiState.isDeviceSheetOpen) {
        val devices = if (uiState.activeSheetMode == DevicePickerMode.BLUETOOTH) {
            uiState.availableBluetoothDevices
        } else {
            uiState.availableUsbDevices
        }
        StartDevicePickerSheet(
            mode = uiState.activeSheetMode,
            devices = devices,
            onAction = onAction,
            onOpenBluetoothSettings = callbacks.onOpenBluetoothSettings
        )
    }
}

@Composable
private fun StartScreenBody(
    uiState: StartUiState,
    onAction: (StartAction) -> Unit,
    callbacks: StartScreenCallbacks,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = SeniorUiMetrics.ScreenHorizontalPadding, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(SeniorUiMetrics.SectionSpacing, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        uiState.connectionError?.let { error ->
            StartErrorBanner(error = error, onDismiss = { onAction(StartAction.DismissError) })
        }
        if (uiState.isConnecting) {
            ConnectingIndicatorCard(deviceName = uiState.connectingDeviceName)
        }
        StartStageSection(
            uiState = uiState,
            onAction = onAction,
            callbacks = callbacks
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartTopBar(onOpenSettings: () -> Unit) {
    Surface(
        shadowElevation = 6.dp,
        tonalElevation = 3.dp,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                actionIconContentColor = MaterialTheme.colorScheme.onSurface
            ),
            title = {},
            actions = {
                EtykierBrandBadge()
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .sizeIn(
                            minWidth = SeniorUiMetrics.MinIconTouchTarget,
                            minHeight = SeniorUiMetrics.MinIconTouchTarget
                        )
                        .testTag("btn_open_settings")
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = stringResource(R.string.cd_settings)
                    )
                }
            }
        )
    }
}

@Composable
private fun EtykierBrandBadge() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(end = 4.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_logo_etykier),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(28.dp)
        )
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun missingBluetoothPermissions(context: Context): List<String> {
    val required = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        listOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }
    return required.filter { permission ->
        ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED
    }
}

@Preview(showBackground = true, locale = "pl")
@Composable
private fun StartScreenBtDisabledAdvancedPreview() {
    KKLabelPrinterTheme {
        StartScreenContent(
            uiState = StartUiState(stage = StartStage.BtDisabled, advancedMode = true),
            onAction = {}
        )
    }
}

@Preview(showBackground = true, locale = "pl")
@Composable
private fun StartScreenConnectedManualPreview() {
    KKLabelPrinterTheme {
        StartScreenContent(
            uiState = StartUiState(
                stage = StartStage.ConnectedManualSelect(
                    printerName = "Niimbot B1 Pro",
                    model = PrinterModel.NIIMBOT_B1_PRO,
                    selectedSpec = null
                ),
                advancedMode = true
            ),
            onAction = {}
        )
    }
}
