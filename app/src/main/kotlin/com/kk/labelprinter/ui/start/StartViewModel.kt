package com.kk.labelprinter.ui.start

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kk.labelprinter.data.settings.AppSettingsRepository
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.transport.BluetoothPrinterDevice
import com.kk.labelprinter.transport.PrinterConnectionError
import com.kk.labelprinter.transport.PrinterConnectionManager
import com.kk.labelprinter.transport.PrinterConnectionState
import com.kk.labelprinter.transport.PrinterDeviceDescriptor
import com.kk.labelprinter.transport.UsbPrinterDevice
import com.kk.labelprinter.ui.common.BluetoothStateObserver
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class StartLocalState(
    val selectedManualSpec: LabelSpec? = null,
    val availableBluetoothDevices: List<BluetoothPrinterDevice> = emptyList(),
    val availableUsbDevices: List<UsbPrinterDevice> = emptyList(),
    val isDeviceSheetOpen: Boolean = false,
    val activeSheetMode: DevicePickerMode = DevicePickerMode.BLUETOOTH,
    val localError: StartError? = null,
    val dismissedConnectionErrorRef: PrinterConnectionError? = null
)

/** ViewModel driving the deterministic [StartScreen] state machine and printer connection flow. */
class StartViewModel(
    private val settingsRepository: AppSettingsRepository,
    private val connectionManager: PrinterConnectionManager,
    private val bluetoothStateObserver: BluetoothStateObserver,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val localState = MutableStateFlow(StartLocalState())

    val uiState: StateFlow<StartUiState> = combine(
        settingsRepository.settings,
        connectionManager.connectionState,
        bluetoothStateObserver.isBluetoothEnabled,
        localState
    ) { settings, connection, isBtEnabled, local ->
        buildStartUiState(
            advancedMode = settings.advancedMode,
            connection = connection,
            isBtEnabled = isBtEnabled,
            local = local
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = buildStartUiState(
            advancedMode = false,
            connection = connectionManager.connectionState.value,
            isBtEnabled = bluetoothStateObserver.isBluetoothEnabled.value,
            local = localState.value
        )
    )

    fun refreshBluetoothState() {
        bluetoothStateObserver.refresh()
    }

    fun onAction(action: StartAction) {
        when (action) {
            StartAction.OpenBluetoothPicker -> openBluetoothPicker()
            StartAction.DismissDevicePicker -> localState.update { it.copy(isDeviceSheetOpen = false) }
            StartAction.RefreshDeviceList -> refreshActiveDeviceList()
            is StartAction.ConnectToDevice -> connectToDevice(action.device)
            StartAction.ConnectViaUsb -> handleUsbConnect()
            StartAction.DisconnectPrinter -> disconnectPrinter()
            is StartAction.SelectManualLabelSpec -> localState.update {
                it.copy(selectedManualSpec = action.labelSpec)
            }
            StartAction.BluetoothPermissionDenied -> localState.update {
                it.copy(localError = StartError.BluetoothPermissionRequired)
            }
            StartAction.DismissError -> dismissCurrentError()
        }
    }

    private fun openBluetoothPicker() {
        viewModelScope.launch {
            val devices = discoverBluetoothDevices()
            localState.update {
                it.copy(
                    availableBluetoothDevices = devices,
                    activeSheetMode = DevicePickerMode.BLUETOOTH,
                    isDeviceSheetOpen = true,
                    localError = null
                )
            }
        }
    }

    private fun refreshActiveDeviceList() {
        viewModelScope.launch {
            val mode = localState.value.activeSheetMode
            if (mode == DevicePickerMode.BLUETOOTH) {
                val devices = discoverBluetoothDevices()
                localState.update { it.copy(availableBluetoothDevices = devices) }
            } else {
                val isAdvancedMode = settingsRepository.settings.first().advancedMode
                val usbDevices = discoverUsbDevices(advancedMode = isAdvancedMode)
                localState.update { it.copy(availableUsbDevices = usbDevices) }
            }
        }
    }

    private fun handleUsbConnect() {
        viewModelScope.launch {
            val isAdvancedMode = settingsRepository.settings.first().advancedMode
            if (!isAdvancedMode) {
                localState.update { it.copy(localError = StartError.UsbRequiresAdvancedMode) }
                return@launch
            }
            val usbDevices = discoverUsbDevices(advancedMode = true)
            when {
                usbDevices.isEmpty() -> localState.update {
                    it.copy(localError = StartError.NoUsbPrinterFound)
                }
                usbDevices.size == 1 -> connectToDevice(usbDevices.first())
                else -> localState.update {
                    it.copy(
                        availableUsbDevices = usbDevices,
                        activeSheetMode = DevicePickerMode.USB,
                        isDeviceSheetOpen = true,
                        localError = null
                    )
                }
            }
        }
    }

    private fun connectToDevice(device: PrinterDeviceDescriptor) {
        localState.update {
            it.copy(
                isDeviceSheetOpen = false,
                selectedManualSpec = null,
                localError = null,
                dismissedConnectionErrorRef = null
            )
        }
        viewModelScope.launch {
            val isAdvancedMode = settingsRepository.settings.first().advancedMode
            connectionManager.connect(device, isAdvancedMode)
        }
    }

    private fun disconnectPrinter() {
        localState.update {
            it.copy(
                selectedManualSpec = null,
                localError = null,
                dismissedConnectionErrorRef = null
            )
        }
        viewModelScope.launch {
            connectionManager.disconnect()
        }
    }

    private fun dismissCurrentError() {
        if (localState.value.localError != null) {
            localState.update { it.copy(localError = null) }
            return
        }
        val connectionError = (connectionManager.connectionState.value as? PrinterConnectionState.Error)?.error
        localState.update {
            it.copy(dismissedConnectionErrorRef = connectionError ?: it.dismissedConnectionErrorRef)
        }
    }

    private suspend fun discoverBluetoothDevices(): List<BluetoothPrinterDevice> =
        withContext(ioDispatcher) { connectionManager.discoverBluetoothDevices() }

    private suspend fun discoverUsbDevices(advancedMode: Boolean): List<UsbPrinterDevice> =
        withContext(ioDispatcher) { connectionManager.discoverUsbDevices(advancedMode = advancedMode) }

    /** Factory instantiating [StartViewModel] with explicit dependencies. */
    class Factory(
        private val settingsRepository: AppSettingsRepository,
        private val connectionManager: PrinterConnectionManager,
        private val bluetoothStateObserver: BluetoothStateObserver
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = StartViewModel(
            settingsRepository = settingsRepository,
            connectionManager = connectionManager,
            bluetoothStateObserver = bluetoothStateObserver
        ) as T
    }

    private companion object {
        const val STOP_TIMEOUT_MS: Long = 5_000L
    }
}

private fun buildStartUiState(
    advancedMode: Boolean,
    connection: PrinterConnectionState,
    isBtEnabled: Boolean,
    local: StartLocalState
): StartUiState {
    val connectedInfo = (connection as? PrinterConnectionState.Connected)?.info
    val connectingDevice = (connection as? PrinterConnectionState.Connecting)?.device
    val stage = resolveStartStage(
        isBluetoothEnabled = isBtEnabled,
        printerName = connectedInfo?.device?.displayName,
        model = connectedInfo?.model,
        rfidResult = connectedInfo?.rfidResult,
        selectedManualSpec = local.selectedManualSpec
    )
    val connectionError = (connection as? PrinterConnectionState.Error)?.error
    val visibleError = local.localError ?: connectionError
        ?.takeIf { it != local.dismissedConnectionErrorRef }
        ?.let(::mapPrinterConnectionError)

    return StartUiState(
        stage = stage,
        advancedMode = advancedMode,
        availableBluetoothDevices = local.availableBluetoothDevices,
        availableUsbDevices = local.availableUsbDevices,
        isDeviceSheetOpen = local.isDeviceSheetOpen,
        activeSheetMode = local.activeSheetMode,
        isConnecting = connectingDevice != null,
        connectingDeviceName = connectingDevice?.displayName,
        connectionError = visibleError
    )
}

private fun mapPrinterConnectionError(error: PrinterConnectionError): StartError = when (error) {
    PrinterConnectionError.PermissionDenied -> StartError.BluetoothPermissionRequired
    PrinterConnectionError.UsbPermissionDenied -> StartError.UsbPermissionDenied
    PrinterConnectionError.UsbRequiresAdvancedMode -> StartError.UsbRequiresAdvancedMode
    PrinterConnectionError.Disconnected -> StartError.PrinterDisconnected
    is PrinterConnectionError.ConnectFailed -> StartError.ConnectionFailed(error.reason)
    is PrinterConnectionError.HandshakeFailed -> StartError.ConnectionFailed(error.reason)
}
