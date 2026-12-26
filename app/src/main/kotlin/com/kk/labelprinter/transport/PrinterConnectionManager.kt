package com.kk.labelprinter.transport

import com.kk.labelprinter.protocol.PrintTaskException
import com.kk.labelprinter.protocol.PrinterTransport
import com.kk.labelprinter.protocol.TransportState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Coordinates printer discovery, BLE -> Classic SPP fallback, advanced-mode USB gating,
 * Niimbot handshake (`Connect`, `DeviceType`, `RfidInfo`), and deterministic resource cleanup.
 */
class PrinterConnectionManager(
    private val transportFactory: PrinterTransportFactory,
    private val deviceDiscovery: PrinterDeviceDiscovery,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    timing: PrinterHandshakeTiming = PrinterHandshakeTiming()
) {
    private val handshakeRunner = PrinterHandshakeRunner(timing)
    private val connectionMutex = Mutex()
    private val monitorScope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val _connectionState = MutableStateFlow<PrinterConnectionState>(PrinterConnectionState.Disconnected)

    @Volatile
    private var currentTransport: ConnectablePrinterTransport? = null

    @Volatile
    private var transportMonitorJob: Job? = null

    val connectionState: StateFlow<PrinterConnectionState> = _connectionState.asStateFlow()

    val activeTransport: PrinterTransport?
        get() = currentTransport

    /** Returns paired Niimbot Bluetooth printers. */
    fun discoverBluetoothDevices(): List<BluetoothPrinterDevice> = deviceDiscovery.listBluetoothDevices()

    /** Returns attached Niimbot USB OTG printers, or an empty list when [advancedMode] is disabled. */
    fun discoverUsbDevices(advancedMode: Boolean): List<UsbPrinterDevice> =
        if (advancedMode) deviceDiscovery.listUsbDevices() else emptyList()

    /** Returns paired Niimbot Bluetooth printers, plus USB OTG printers when [advancedMode] is enabled. */
    fun discoverDevices(advancedMode: Boolean): List<PrinterDeviceDescriptor> =
        discoverBluetoothDevices() + discoverUsbDevices(advancedMode)

    /** Connects to [device], runs the Niimbot handshake, and updates [connectionState]. */
    suspend fun connect(device: PrinterDeviceDescriptor, advancedMode: Boolean): Result<ConnectedPrinterInfo> =
        connectionMutex.withLock {
            if (device is UsbPrinterDevice && !advancedMode) {
                _connectionState.value = PrinterConnectionState.Error(PrinterConnectionError.UsbRequiresAdvancedMode)
                return Result.failure(PrinterTransportException.DeviceUnavailable("USB requires advanced mode."))
            }
            withContext(ioDispatcher) {
                disconnectCurrentUnlocked()
                _connectionState.value = PrinterConnectionState.Connecting(device)
                establishSession(device)
            }
        }

    /** Disconnects any active printer transport and resets state to [PrinterConnectionState.Disconnected]. */
    suspend fun disconnect() = connectionMutex.withLock {
        withContext(ioDispatcher + NonCancellable) {
            disconnectCurrentUnlocked()
            _connectionState.value = PrinterConnectionState.Disconnected
        }
    }

    private suspend fun establishSession(device: PrinterDeviceDescriptor): Result<ConnectedPrinterInfo> {
        var activeAttempt: ConnectablePrinterTransport? = null
        return try {
            val (transport, kind) = connectTransport(device)
            activeAttempt = transport
            val handshake = handshakeRunner.performHandshake(transport, device.displayName)
            currentTransport = transport
            val info = ConnectedPrinterInfo(
                device = device,
                model = handshake.model,
                transportKind = kind,
                rfidResult = handshake.rfidResult
            )
            _connectionState.value = PrinterConnectionState.Connected(info)
            startTransportMonitor(transport)
            Result.success(info)
        } catch (exception: CancellationException) {
            withContext(NonCancellable) { activeAttempt?.disconnect() }
            throw exception
        } catch (exception: PrinterTransportException) {
            activeAttempt?.disconnect()
            _connectionState.value = PrinterConnectionState.Error(mapTransportError(device, exception))
            Result.failure(exception)
        } catch (exception: PrintTaskException) {
            activeAttempt?.disconnect()
            val error = PrinterConnectionError.HandshakeFailed(exception.message ?: "Handshake failed.")
            _connectionState.value = PrinterConnectionState.Error(error)
            Result.failure(exception)
        }
    }

    private suspend fun connectTransport(
        device: PrinterDeviceDescriptor
    ): Pair<ConnectablePrinterTransport, PrinterConnectionKind> = when (device) {
        is BluetoothPrinterDevice -> connectBluetoothWithFallback(device)
        is UsbPrinterDevice -> {
            val usbTransport = transportFactory.createUsbTransport(device)
            connectOrDisconnect(usbTransport)
            usbTransport to PrinterConnectionKind.USB
        }
    }

    private suspend fun connectBluetoothWithFallback(
        device: BluetoothPrinterDevice
    ): Pair<ConnectablePrinterTransport, PrinterConnectionKind> {
        if (device.transportType == BluetoothDeviceTransportType.CLASSIC) {
            return connectClassicSpp(transportFactory, device)
        }
        val bleTransport = transportFactory.createBleTransport(device)
        return try {
            bleTransport.connect()
            bleTransport to PrinterConnectionKind.BLE
        } catch (exception: CancellationException) {
            withContext(NonCancellable) { bleTransport.disconnect() }
            throw exception
        } catch (exception: PrinterTransportException) {
            bleTransport.disconnect()
            // WORKAROUND(Niimbot B1/B1 Pro dual-mode BT): Bonded Niimbot printers expose a Classic BR/EDR MAC
            // where connectGatt(TRANSPORT_LE) times out or returns GATT 133; fall back to Classic SPP RFCOMM.
            if (shouldFallbackToClassicSpp(device, exception)) {
                connectClassicSpp(transportFactory, device)
            } else {
                throw exception
            }
        }
    }

    private fun startTransportMonitor(transport: ConnectablePrinterTransport) {
        transportMonitorJob?.cancel()
        transportMonitorJob = monitorScope.launch {
            transport.connectionState.first { state ->
                state == TransportState.DISCONNECTED || state == TransportState.ERROR
            }
            connectionMutex.withLock {
                if (currentTransport === transport) {
                    currentTransport = null
                    transport.disconnect()
                    _connectionState.value = PrinterConnectionState.Error(PrinterConnectionError.Disconnected)
                }
            }
        }
    }

    private suspend fun disconnectCurrentUnlocked() {
        transportMonitorJob?.cancel()
        transportMonitorJob = null
        val previous = currentTransport
        currentTransport = null
        previous?.disconnect()
    }
}

private suspend fun connectClassicSpp(
    transportFactory: PrinterTransportFactory,
    device: BluetoothPrinterDevice
): Pair<ConnectablePrinterTransport, PrinterConnectionKind> {
    val sppTransport = transportFactory.createClassicSppTransport(device)
    connectOrDisconnect(sppTransport)
    return sppTransport to PrinterConnectionKind.CLASSIC_SPP
}

private suspend fun connectOrDisconnect(transport: ConnectablePrinterTransport) {
    try {
        transport.connect()
    } catch (exception: CancellationException) {
        withContext(NonCancellable) { transport.disconnect() }
        throw exception
    } catch (exception: PrinterTransportException) {
        transport.disconnect()
        throw exception
    }
}

private fun shouldFallbackToClassicSpp(device: BluetoothPrinterDevice, exception: PrinterTransportException): Boolean {
    if (device.transportType == BluetoothDeviceTransportType.LE) {
        return false
    }
    return exception is PrinterTransportException.BleServiceNotFound ||
        exception is PrinterTransportException.Timeout ||
        exception is PrinterTransportException.IoFailure
}

private fun mapTransportError(
    device: PrinterDeviceDescriptor,
    exception: PrinterTransportException
): PrinterConnectionError = when (exception) {
    is PrinterTransportException.PermissionRequired ->
        if (device is UsbPrinterDevice) {
            PrinterConnectionError.UsbPermissionDenied
        } else {
            PrinterConnectionError.PermissionDenied
        }
    is PrinterTransportException.Timeout ->
        PrinterConnectionError.ConnectFailed(exception.message ?: "Connection timed out.")
    is PrinterTransportException.BleServiceNotFound,
    is PrinterTransportException.DeviceUnavailable,
    is PrinterTransportException.IoFailure ->
        PrinterConnectionError.ConnectFailed(exception.message ?: "Connection failed.")
}
