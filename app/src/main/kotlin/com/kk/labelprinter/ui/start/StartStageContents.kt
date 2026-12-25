package com.kk.labelprinter.ui.start

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.kk.labelprinter.R

@Composable
internal fun StartStageSection(
    uiState: StartUiState,
    onAction: (StartAction) -> Unit,
    callbacks: StartScreenCallbacks
) {
    when (val stage = uiState.stage) {
        StartStage.BtDisabled -> BtDisabledContent(
            advancedMode = uiState.advancedMode,
            isConnecting = uiState.isConnecting,
            onEnableBluetooth = callbacks.onEnableBluetooth,
            onConnectUsb = { onAction(StartAction.ConnectViaUsb) }
        )
        StartStage.BtReadyDisconnected -> BtReadyDisconnectedContent(
            advancedMode = uiState.advancedMode,
            isConnecting = uiState.isConnecting,
            onConnectBluetooth = callbacks.onConnectBluetooth,
            onConnectUsb = { onAction(StartAction.ConnectViaUsb) }
        )
        is StartStage.ConnectedRfidLocked -> ConnectedRfidLockedContent(
            stage = stage,
            advancedMode = uiState.advancedMode,
            onAction = onAction,
            callbacks = callbacks
        )
        is StartStage.ConnectedManualSelect -> ConnectedManualSelectContent(
            stage = stage,
            advancedMode = uiState.advancedMode,
            onAction = onAction,
            callbacks = callbacks
        )
    }
}

@Composable
private fun BtDisabledContent(
    advancedMode: Boolean,
    isConnecting: Boolean,
    onEnableBluetooth: () -> Unit,
    onConnectUsb: () -> Unit
) {
    Text(
        text = stringResource(R.string.start_bt_disabled_hint),
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center
    )
    PrimaryHeroButton(
        text = stringResource(R.string.start_enable_bluetooth),
        testTag = "btn_enable_bt",
        enabled = !isConnecting,
        onClick = onEnableBluetooth
    )
    if (advancedMode) {
        SecondaryActionButton(
            text = stringResource(R.string.start_connect_usb),
            testTag = "btn_connect_usb",
            enabled = !isConnecting,
            onClick = onConnectUsb
        )
    }
}

@Composable
private fun BtReadyDisconnectedContent(
    advancedMode: Boolean,
    isConnecting: Boolean,
    onConnectBluetooth: () -> Unit,
    onConnectUsb: () -> Unit
) {
    Text(
        text = stringResource(R.string.start_bt_ready_hint),
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center
    )
    PrimaryHeroButton(
        text = stringResource(R.string.start_pair_printer),
        testTag = "btn_connect_bt",
        enabled = !isConnecting,
        onClick = onConnectBluetooth
    )
    if (advancedMode) {
        SecondaryActionButton(
            text = stringResource(R.string.start_connect_usb),
            testTag = "btn_connect_usb",
            enabled = !isConnecting,
            onClick = onConnectUsb
        )
    }
}

@Composable
private fun ConnectedRfidLockedContent(
    stage: StartStage.ConnectedRfidLocked,
    advancedMode: Boolean,
    onAction: (StartAction) -> Unit,
    callbacks: StartScreenCallbacks
) {
    ConnectedPrinterCard(
        printerName = stage.printerName,
        model = stage.model,
        detectedSpec = stage.detectedSpec,
        onDisconnect = { onAction(StartAction.DisconnectPrinter) }
    )
    PrimaryHeroButton(
        text = stringResource(R.string.action_start),
        testTag = "btn_start",
        enabled = true,
        onClick = { callbacks.onStartClick(stage.detectedSpec) }
    )
    if (advancedMode) {
        SecondaryActionButton(
            text = stringResource(R.string.title_gallery),
            testTag = "btn_open_gallery",
            enabled = true,
            onClick = { callbacks.onGalleryClick(stage.detectedSpec) }
        )
    }
}

@Composable
private fun ConnectedManualSelectContent(
    stage: StartStage.ConnectedManualSelect,
    advancedMode: Boolean,
    onAction: (StartAction) -> Unit,
    callbacks: StartScreenCallbacks
) {
    ConnectedPrinterCard(
        printerName = stage.printerName,
        model = stage.model,
        detectedSpec = null,
        onDisconnect = { onAction(StartAction.DisconnectPrinter) }
    )
    ManualLabelSizeDropdown(
        selectedSpec = stage.selectedSpec,
        onSelectSpec = { onAction(StartAction.SelectManualLabelSpec(it)) }
    )
    val chosenSpec = stage.selectedSpec
    PrimaryHeroButton(
        text = stringResource(R.string.action_start),
        testTag = "btn_start",
        enabled = chosenSpec != null,
        onClick = { if (chosenSpec != null) callbacks.onStartClick(chosenSpec) }
    )
    if (advancedMode) {
        SecondaryActionButton(
            text = stringResource(R.string.title_gallery),
            testTag = "btn_open_gallery",
            enabled = chosenSpec != null,
            onClick = { if (chosenSpec != null) callbacks.onGalleryClick(chosenSpec) }
        )
    }
}
