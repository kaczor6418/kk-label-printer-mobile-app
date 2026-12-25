package com.kk.labelprinter.transport

import com.kk.labelprinter.protocol.TransportState
import java.io.Closeable
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Lightweight metadata for evaluating whether a USB device is a supported Niimbot printer. */
data class UsbDeviceSummary(
    val deviceName: String,
    val vendorId: Int,
    val productId: Int,
    val productName: String?,
    val isCdcAcm: Boolean
)

/** Filters USB devices to Niimbot VID `0x3513` or CDC-ACM interfaces reporting `B1` / `Niimbot`. */
object UsbDeviceFilter {
    fun isSupportedPrinter(summary: UsbDeviceSummary): Boolean =
        summary.vendorId == NiimbotTransportConstants.NIIMBOT_USB_VENDOR_ID ||
            (summary.isCdcAcm && PrinterNameFilter.isNiimbotB1Name(summary.productName))
}

/** Thin wrapper over `UsbSerialPort` + `UsbDeviceConnection` for unit-testable USB I/O. */
interface UsbSerialConnection : Closeable {
    fun setParameters(baudRate: Int, dataBits: Int, stopBits: Int, parity: Int)

    fun read(dest: ByteArray, timeoutMs: Int): Int

    fun write(src: ByteArray, timeoutMs: Int)
}

/** Platform boundary for USB OTG enumeration, runtime permission requests, and port opening. */
interface UsbSerialGateway {
    fun listSupportedDevices(): List<UsbDeviceSummary>

    fun hasPermission(deviceName: String): Boolean

    suspend fun requestPermission(deviceName: String, timeoutMs: Long): Boolean

    fun openPort(deviceName: String): UsbSerialConnection
}

/**
 * Wired USB-C OTG serial transport (`115200 8N1`) backed by `usb-serial-for-android`.
 * Exposed and allowed only when `AppSettings.advancedMode == true`.
 */
class UsbSerialPrinterTransport(
    private val deviceName: String,
    private val gateway: UsbSerialGateway,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val permissionTimeoutMs: Long = NiimbotTransportConstants.USB_PERMISSION_TIMEOUT_MS,
    private val onDiagnostic: (String, Throwable) -> Unit = { _, _ -> }
) : ConnectablePrinterTransport {
    private val _connectionState = MutableStateFlow(TransportState.DISCONNECTED)
    private val byteStream = TransportByteStream(onDiagnostic = onDiagnostic)
    private val closedGuard = AtomicBoolean(false)
    private val writeMutex = Mutex()
    private val transportScope = CoroutineScope(SupervisorJob() + ioDispatcher)

    @Volatile
    private var connection: UsbSerialConnection? = null

    @Volatile
    private var readerJob: Job? = null

    override val connectionState: StateFlow<TransportState> = _connectionState.asStateFlow()

    override val incomingBytes: Flow<ByteArray> = byteStream.flow

    override suspend fun connect() {
        check(!closedGuard.get()) { "UsbSerialPrinterTransport cannot be reconnected after closing." }
        _connectionState.value = TransportState.CONNECTING
        byteStream.open()
        try {
            ensureUsbPermission()
            val openedConnection = openAndConfigurePort()
            val transitionedToConnected = !closedGuard.get() &&
                _connectionState.compareAndSet(TransportState.CONNECTING, TransportState.CONNECTED)
            if (!transitionedToConnected) {
                withContext(ioDispatcher + NonCancellable) { releaseOrphanedConnection(openedConnection) }
                throw CancellationException("USB serial connect cancelled before entering connected state.")
            }
            startReadLoop(openedConnection)
        } catch (exception: CancellationException) {
            withContext(ioDispatcher + NonCancellable) { cleanup(TransportState.DISCONNECTED) }
            throw exception
        } catch (exception: PrinterTransportException) {
            withContext(ioDispatcher + NonCancellable) { cleanup(TransportState.ERROR) }
            throw exception
        } catch (exception: IOException) {
            withContext(ioDispatcher + NonCancellable) { cleanup(TransportState.ERROR) }
            throw PrinterTransportException.IoFailure("USB serial connect failed for $deviceName.", exception)
        }
    }

    private suspend fun openAndConfigurePort(): UsbSerialConnection = withContext(ioDispatcher) {
        val serial = gateway.openPort(deviceName)
        connection = serial
        if (closedGuard.get() || !currentCoroutineContext().isActive) {
            releaseOrphanedConnection(serial)
            throw CancellationException("USB serial connect cancelled before configuring port.")
        }
        configurePortParameters(serial)
        if (closedGuard.get() || !currentCoroutineContext().isActive) {
            releaseOrphanedConnection(serial)
            throw CancellationException("USB serial connect cancelled after configuring port.")
        }
        serial
    }

    private fun configurePortParameters(serial: UsbSerialConnection) {
        try {
            serial.setParameters(
                baudRate = NiimbotTransportConstants.USB_BAUD_RATE,
                dataBits = NiimbotTransportConstants.USB_DATA_BITS,
                stopBits = NiimbotTransportConstants.USB_STOP_BITS,
                parity = NiimbotTransportConstants.USB_PARITY
            )
        } catch (exception: IOException) {
            failPortConfiguration("Failed to configure USB port $deviceName.", exception)
        } catch (exception: UnsupportedOperationException) {
            failPortConfiguration("Unsupported USB serial parameters on $deviceName.", exception)
        } catch (exception: IllegalArgumentException) {
            failPortConfiguration("Invalid USB serial parameters for $deviceName.", exception)
        }
    }

    private fun failPortConfiguration(message: String, cause: Throwable): Nothing {
        cleanup(TransportState.ERROR)
        throw PrinterTransportException.IoFailure(message, cause)
    }

    private fun releaseOrphanedConnection(serial: UsbSerialConnection) {
        if (closedGuard.get()) {
            // disconnect() may already have set closedGuard while openPort() was blocking.
            connection = null
            closeQuietly("UsbSerialConnection", onDiagnostic) { serial.close() }
        } else {
            cleanup(TransportState.DISCONNECTED)
        }
    }

    override suspend fun write(bytes: ByteArray, withResponse: Boolean) {
        if (bytes.isEmpty()) return
        writeMutex.withLock {
            val activeConnection = connection
            if (_connectionState.value != TransportState.CONNECTED || activeConnection == null) {
                throw PrinterTransportException.DeviceUnavailable("USB serial transport is not connected.")
            }
            try {
                withContext(ioDispatcher) {
                    activeConnection.write(bytes, NiimbotTransportConstants.USB_IO_TIMEOUT_MS)
                }
            } catch (exception: IOException) {
                withContext(ioDispatcher + NonCancellable) { cleanup(TransportState.ERROR) }
                throw PrinterTransportException.IoFailure("USB serial write failed.", exception)
            }
        }
    }

    override suspend fun disconnect() {
        withContext(ioDispatcher + NonCancellable) {
            cleanup(TransportState.DISCONNECTED)
        }
    }

    private suspend fun ensureUsbPermission() {
        if (gateway.hasPermission(deviceName)) return
        val granted = gateway.requestPermission(deviceName, permissionTimeoutMs)
        if (!granted) {
            throw PrinterTransportException.PermissionRequired("USB:$deviceName")
        }
    }

    private fun startReadLoop(activeConnection: UsbSerialConnection) {
        readerJob = transportScope.launch {
            val buffer = ByteArray(NiimbotTransportConstants.USB_READ_BUFFER_BYTES)
            try {
                while (true) {
                    ensureActive()
                    val bytesRead = activeConnection.read(buffer, NiimbotTransportConstants.USB_IO_TIMEOUT_MS)
                    if (bytesRead > 0) {
                        byteStream.emit(buffer.copyOf(bytesRead))
                    } else {
                        delay(NiimbotTransportConstants.USB_EMPTY_READ_BACKOFF_MS)
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: IOException) {
                if (!closedGuard.get()) {
                    onDiagnostic("USB serial read loop terminated", exception)
                    cleanup(TransportState.ERROR)
                }
            }
        }
    }

    private fun cleanup(targetState: TransportState) {
        if (!closedGuard.compareAndSet(false, true)) {
            return
        }
        _connectionState.value = targetState
        byteStream.close()
        readerJob?.cancel()
        readerJob = null
        val activeConnection = connection
        connection = null
        if (activeConnection != null) {
            closeQuietly("UsbSerialConnection", onDiagnostic) { activeConnection.close() }
        }
        transportScope.cancel()
    }
}
