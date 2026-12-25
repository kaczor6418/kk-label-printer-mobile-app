package com.kk.labelprinter.ui.start

import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.protocol.PrinterModel
import com.kk.labelprinter.protocol.RfidDetectionResult
import com.kk.labelprinter.transport.BluetoothPrinterDevice
import com.kk.labelprinter.transport.PrinterDeviceDescriptor
import com.kk.labelprinter.transport.UsbPrinterDevice

/** Active target type displayed inside the device picker modal bottom sheet. */
enum class DevicePickerMode {
    BLUETOOTH,
    USB
}

/** Deterministic 4-state StartScreen state machine (Section 5.1). */
sealed interface StartStage {
    data object BtDisabled : StartStage

    data object BtReadyDisconnected : StartStage

    data class ConnectedRfidLocked(
        val printerName: String,
        val model: PrinterModel,
        val detectedSpec: LabelSpec
    ) : StartStage

    data class ConnectedManualSelect(
        val printerName: String,
        val model: PrinterModel,
        val selectedSpec: LabelSpec?
    ) : StartStage
}

/** Typed domain errors rendered on StartScreen without leaking platform exceptions. */
sealed interface StartError {
    data object BluetoothPermissionRequired : StartError

    data object NoUsbPrinterFound : StartError

    data object UsbPermissionDenied : StartError

    data object UsbRequiresAdvancedMode : StartError

    data object PrinterDisconnected : StartError

    data class ConnectionFailed(val reason: String) : StartError
}

/** Immutable UI state for [StartScreen]. */
data class StartUiState(
    val stage: StartStage = StartStage.BtDisabled,
    val advancedMode: Boolean = false,
    val availableBluetoothDevices: List<BluetoothPrinterDevice> = emptyList(),
    val availableUsbDevices: List<UsbPrinterDevice> = emptyList(),
    val isDeviceSheetOpen: Boolean = false,
    val activeSheetMode: DevicePickerMode = DevicePickerMode.BLUETOOTH,
    val isConnecting: Boolean = false,
    val connectingDeviceName: String? = null,
    val connectionError: StartError? = null
)

/** Navigation and system-launcher callbacks invoked from [StartScreenContent]. */
data class StartScreenCallbacks(
    val onOpenSettings: () -> Unit = {},
    val onEnableBluetooth: () -> Unit = {},
    val onConnectBluetooth: () -> Unit = {},
    val onOpenBluetoothSettings: () -> Unit = {},
    val onStartClick: (LabelSpec) -> Unit = {},
    val onGalleryClick: (LabelSpec) -> Unit = {}
)

/** Explicit user intents emitted from [StartScreen]. */
sealed interface StartAction {
    data object OpenBluetoothPicker : StartAction

    data object DismissDevicePicker : StartAction

    data object RefreshDeviceList : StartAction

    data class ConnectToDevice(val device: PrinterDeviceDescriptor) : StartAction

    data object ConnectViaUsb : StartAction

    data object DisconnectPrinter : StartAction

    data class SelectManualLabelSpec(val labelSpec: LabelSpec) : StartAction

    data object BluetoothPermissionDenied : StartAction

    data object DismissError : StartAction
}

/** Pure state-machine resolver ensuring an active USB/BT connection takes precedence over BT-off state. */
fun resolveStartStage(
    isBluetoothEnabled: Boolean,
    printerName: String?,
    model: PrinterModel?,
    rfidResult: RfidDetectionResult?,
    selectedManualSpec: LabelSpec?
): StartStage {
    if (printerName != null && model != null && rfidResult != null) {
        return when (rfidResult) {
            is RfidDetectionResult.Detected -> StartStage.ConnectedRfidLocked(
                printerName = printerName,
                model = model,
                detectedSpec = rfidResult.labelSpec
            )
            RfidDetectionResult.NotDetected -> StartStage.ConnectedManualSelect(
                printerName = printerName,
                model = model,
                selectedSpec = selectedManualSpec
            )
        }
    }
    return if (isBluetoothEnabled) {
        StartStage.BtReadyDisconnected
    } else {
        StartStage.BtDisabled
    }
}
