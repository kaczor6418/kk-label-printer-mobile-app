package com.kk.labelprinter.transport

import com.kk.labelprinter.protocol.PrinterModel
import com.kk.labelprinter.protocol.PrinterTransport
import com.kk.labelprinter.protocol.RfidDetectionResult
import java.io.IOException
import java.util.concurrent.CopyOnWriteArraySet
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Physical transport layer used to communicate with a connected Niimbot printer. */
enum class PrinterConnectionKind {
    BLE,
    CLASSIC_SPP,
    USB
}

/** Describes a discoverable Bluetooth or USB OTG printer target. */
sealed interface PrinterDeviceDescriptor {
    val id: String
    val displayName: String
    val kind: PrinterConnectionKind
}

/** Bluetooth radio type reported by Android for a paired/discovered printer. */
enum class BluetoothDeviceTransportType {
    UNKNOWN,
    CLASSIC,
    LE,
    DUAL
}

data class BluetoothPrinterDevice(
    val address: String,
    override val displayName: String,
    val isBonded: Boolean,
    val transportType: BluetoothDeviceTransportType = BluetoothDeviceTransportType.UNKNOWN
) : PrinterDeviceDescriptor {
    override val id: String = "bt:$address"
    override val kind: PrinterConnectionKind = PrinterConnectionKind.BLE
}

data class UsbPrinterDevice(
    val deviceName: String,
    override val displayName: String,
    val vendorId: Int,
    val productId: Int
) : PrinterDeviceDescriptor {
    override val id: String = "usb:$deviceName"
    override val kind: PrinterConnectionKind = PrinterConnectionKind.USB
}

/** Typed transport-layer failures mapped by [PrinterConnectionManager] into domain errors. */
sealed class PrinterTransportException(
    message: String,
    cause: Throwable? = null
) : IOException(message, cause) {
    class BleServiceNotFound(address: String) :
        PrinterTransportException("Device $address does not expose the Niimbot BLE GATT service.")

    class PermissionRequired(permissionName: String, cause: Throwable? = null) :
        PrinterTransportException("Missing required permission: $permissionName.", cause)

    class Timeout(operation: String, timeoutMs: Long) :
        PrinterTransportException("Timed out after ${timeoutMs}ms during $operation.")

    class DeviceUnavailable(message: String, cause: Throwable? = null) :
        PrinterTransportException(message, cause)

    class IoFailure(message: String, cause: Throwable? = null) :
        PrinterTransportException(message, cause)
}

/** High-level connection error exposed to UI layers without leaking platform exceptions. */
sealed interface PrinterConnectionError {
    data object PermissionDenied : PrinterConnectionError

    data object UsbRequiresAdvancedMode : PrinterConnectionError

    data object UsbPermissionDenied : PrinterConnectionError

    data class ConnectFailed(val reason: String) : PrinterConnectionError

    data class HandshakeFailed(val reason: String) : PrinterConnectionError

    data object Disconnected : PrinterConnectionError
}

/** Metadata gathered once transport connection and initial handshake succeed. */
data class ConnectedPrinterInfo(
    val device: PrinterDeviceDescriptor,
    val model: PrinterModel,
    val transportKind: PrinterConnectionKind,
    val rfidResult: RfidDetectionResult
)

/** Observable lifecycle state emitted by [PrinterConnectionManager]. */
sealed interface PrinterConnectionState {
    data object Disconnected : PrinterConnectionState

    data class Connecting(val device: PrinterDeviceDescriptor) : PrinterConnectionState

    data class Connected(val info: ConnectedPrinterInfo) : PrinterConnectionState

    data class Error(val error: PrinterConnectionError) : PrinterConnectionState
}

/** Extension of [PrinterTransport] adding an explicit suspendable connect phase. */
interface ConnectablePrinterTransport : PrinterTransport {
    suspend fun connect()
}

/** Discovers paired Bluetooth printers and attached USB OTG printers. */
interface PrinterDeviceDiscovery {
    fun listBluetoothDevices(): List<BluetoothPrinterDevice>

    fun listUsbDevices(): List<UsbPrinterDevice>
}

/** Creates concrete hardware transports for each supported connection kind. */
interface PrinterTransportFactory {
    fun createBleTransport(device: BluetoothPrinterDevice): ConnectablePrinterTransport

    fun createClassicSppTransport(device: BluetoothPrinterDevice): ConnectablePrinterTransport

    fun createUsbTransport(device: UsbPrinterDevice): ConnectablePrinterTransport
}

/** Utility for safely closing resources while preserving coroutine cancellation. */
internal fun closeQuietly(resourceName: String, onCloseError: (String, Throwable) -> Unit, action: () -> Unit) {
    try {
        action()
    } catch (exception: IOException) {
        onCloseError("Failed to close $resourceName", exception)
    } catch (exception: SecurityException) {
        onCloseError("Permission revoked while closing $resourceName", exception)
    }
}

/**
 * Broadcasts incoming transport byte chunks to active collectors with synchronous subscription
 * and deterministic stream termination on disconnect or error.
 */
internal class TransportByteStream(
    private val capacity: Int = NiimbotTransportConstants.INCOMING_BUFFER_CAPACITY,
    private val onDiagnostic: (String, Throwable) -> Unit = { _, _ -> }
) {
    private val subscribers = CopyOnWriteArraySet<Channel<ByteArray>>()

    @Volatile
    private var closed: Boolean = true

    val flow: Flow<ByteArray> = flow {
        val subscriber = Channel<ByteArray>(capacity = capacity)
        subscribers.add(subscriber)
        if (closed) {
            subscriber.close()
        }
        try {
            for (chunk in subscriber) {
                emit(chunk)
            }
        } finally {
            subscribers.remove(subscriber)
            subscriber.close()
        }
    }

    fun open() {
        closed = false
    }

    fun emit(bytes: ByteArray) {
        if (closed || bytes.isEmpty()) return
        for (subscriber in subscribers) {
            val result = subscriber.trySend(bytes)
            if (result.isFailure && !result.isClosed) {
                onDiagnostic(
                    "Dropped incoming transport chunk (${bytes.size} B): subscriber buffer full",
                    result.exceptionOrNull() ?: IOException("Subscriber buffer full")
                )
            }
        }
    }

    fun close() {
        closed = true
        for (subscriber in subscribers) {
            subscriber.close()
        }
        subscribers.clear()
    }
}
