package com.kk.labelprinter.transport

import com.kk.labelprinter.protocol.TransportState
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Subset of Android GATT status codes exposed cleanly to pure-Kotlin transport logic and tests. */
object BleGattStatus {
    const val SUCCESS: Int = 0
}

/** Callback events forwarded from the Android `BluetoothGattCallback` layer. */
interface BleGattCallbacks {
    fun onConnectionStateChange(status: Int, isConnected: Boolean)

    fun onServicesDiscovered(status: Int)

    fun onMtuChanged(mtuBytes: Int, status: Int)

    fun onDescriptorWrite(status: Int)

    fun onCharacteristicWrite(status: Int)

    fun onCharacteristicChanged(bytes: ByteArray)
}

/** Thin platform abstraction around Android `BluetoothGatt` for deterministic unit testing. */
interface BleGattGateway {
    fun connect(address: String, callbacks: BleGattCallbacks)

    fun discoverServices(): Boolean

    fun selectNiimbotCharacteristic(serviceUuid: UUID, characteristicUuid: UUID): Boolean

    fun requestMtu(mtuBytes: Int): Boolean

    fun enableNotifications(characteristicUuid: UUID, cccdUuid: UUID): Boolean

    fun writeCharacteristic(chunk: ByteArray, withResponse: Boolean): Boolean

    fun disconnect()

    fun close()
}

/**
 * Primary Bluetooth transport using Niimbot's BLE GATT UART service:
 * negotiates MTU (`512`), enables CCCD notifications (`0x2902`), and chunks writes to `mtu - 3`.
 */
class BleGattPrinterTransport(
    private val deviceAddress: String,
    private val gateway: BleGattGateway,
    private val connectTimeoutMs: Long = NiimbotTransportConstants.BLE_CONNECT_TIMEOUT_MS,
    private val operationTimeoutMs: Long = NiimbotTransportConstants.BLE_GATT_OPERATION_TIMEOUT_MS,
    onDiagnostic: (String, Throwable) -> Unit = { _, _ -> }
) : ConnectablePrinterTransport {
    private val _connectionState = MutableStateFlow(TransportState.DISCONNECTED)
    private val byteStream = TransportByteStream(onDiagnostic = onDiagnostic)
    private val stateLock = Any()
    private val pendingConnect = AtomicReference<CompletableDeferred<Unit>?>(null)
    private val pendingWrite = AtomicReference<CompletableDeferred<Int>?>(null)
    private val closedGuard = AtomicBoolean(false)
    private val writeMutex = Mutex()

    @Volatile
    var negotiatedMtuBytes: Int = NiimbotTransportConstants.DEFAULT_BLE_MTU_BYTES
        private set

    override val connectionState: StateFlow<TransportState> = _connectionState.asStateFlow()

    override val incomingBytes: Flow<ByteArray> = byteStream.flow

    override suspend fun connect() {
        val connectDeferred = CompletableDeferred<Unit>()
        synchronized(stateLock) {
            if (closedGuard.get()) {
                throw PrinterTransportException.DeviceUnavailable("BLE transport cannot be reconnected after closing.")
            }
            check(_connectionState.value == TransportState.DISCONNECTED) {
                "BleGattPrinterTransport is already ${_connectionState.value}."
            }
            negotiatedMtuBytes = NiimbotTransportConstants.DEFAULT_BLE_MTU_BYTES
            byteStream.open()
            pendingConnect.set(connectDeferred)
            _connectionState.value = TransportState.CONNECTING
        }

        try {
            if (closedGuard.get()) {
                throw PrinterTransportException.DeviceUnavailable("BLE transport disconnected before connect.")
            }
            gateway.connect(deviceAddress, gattCallbacks)
            if (closedGuard.get()) {
                // disconnect() may have finished before connectGatt() returned the active handle.
                gateway.disconnect()
                gateway.close()
                throw PrinterTransportException.DeviceUnavailable("BLE transport disconnected during connect.")
            }
            val completed = withTimeoutOrNull(connectTimeoutMs) {
                connectDeferred.await()
                true
            } ?: false
            if (!completed) {
                val timeout = PrinterTransportException.Timeout("bleConnect", connectTimeoutMs)
                failTransport(timeout)
                throw timeout
            }
        } catch (exception: CancellationException) {
            withContext(NonCancellable) { disconnect() }
            throw exception
        } catch (exception: PrinterTransportException) {
            failTransport(exception)
            throw exception
        } finally {
            pendingConnect.compareAndSet(connectDeferred, null)
        }
    }

    override suspend fun write(bytes: ByteArray, withResponse: Boolean) {
        if (bytes.isEmpty()) return
        writeMutex.withLock {
            val maxChunkSizeBytes = (negotiatedMtuBytes - NiimbotTransportConstants.ATT_HEADER_OVERHEAD_BYTES)
                .coerceAtLeast(NiimbotTransportConstants.MIN_BLE_CHUNK_BYTES)
            var offset = 0
            while (offset < bytes.size) {
                val endIndex = (offset + maxChunkSizeBytes).coerceAtMost(bytes.size)
                val chunk = bytes.copyOfRange(offset, endIndex)
                writeSingleChunk(chunk, withResponse)
                offset = endIndex
            }
        }
    }

    override suspend fun disconnect() {
        val shouldClose = synchronized(stateLock) {
            if (!closedGuard.compareAndSet(false, true)) {
                false
            } else {
                _connectionState.value = TransportState.DISCONNECTED
                val cancelled = PrinterTransportException.DeviceUnavailable("BLE transport disconnected.")
                pendingConnect.getAndSet(null)?.completeExceptionally(cancelled)
                pendingWrite.getAndSet(null)?.completeExceptionally(cancelled)
                byteStream.close()
                true
            }
        }
        if (shouldClose) {
            gateway.disconnect()
            gateway.close()
        }
    }

    private suspend fun writeSingleChunk(chunk: ByteArray, withResponse: Boolean) {
        val ack = CompletableDeferred<Int>()
        synchronized(stateLock) {
            if (closedGuard.get() || _connectionState.value != TransportState.CONNECTED) {
                throw PrinterTransportException.DeviceUnavailable("BLE transport is not connected.")
            }
            pendingWrite.set(ack)
        }
        try {
            val writeError = when {
                closedGuard.get() ->
                    PrinterTransportException.DeviceUnavailable("BLE transport disconnected before write.")
                !gateway.writeCharacteristic(chunk, withResponse) ->
                    PrinterTransportException.IoFailure("BLE writeCharacteristic rejected chunk.")
                else -> null
            }
            if (writeError != null) {
                throw writeError
            }
            awaitWriteAck(ack, operationTimeoutMs)
        } finally {
            pendingWrite.compareAndSet(ack, null)
        }
    }

    private fun handleConnectionStateChange(status: Int, isConnected: Boolean) {
        if (closedGuard.get()) return
        when {
            status != BleGattStatus.SUCCESS ->
                failTransport(PrinterTransportException.IoFailure("BLE GATT error status=$status."))
            isConnected -> {
                if (!gateway.discoverServices()) {
                    failTransport(PrinterTransportException.IoFailure("BLE discoverServices() returned false."))
                }
            }
            else ->
                failTransport(PrinterTransportException.DeviceUnavailable("BLE link disconnected."))
        }
    }

    private fun handleServicesDiscovered(status: Int) {
        if (closedGuard.get()) return
        when {
            status != BleGattStatus.SUCCESS ->
                failTransport(PrinterTransportException.IoFailure("BLE service discovery failed (status=$status)."))
            !gateway.selectNiimbotCharacteristic(
                serviceUuid = NiimbotTransportConstants.BLE_SERVICE_UUID,
                characteristicUuid = NiimbotTransportConstants.BLE_CHARACTERISTIC_UUID
            ) -> failTransport(PrinterTransportException.BleServiceNotFound(deviceAddress))
            !gateway.requestMtu(NiimbotTransportConstants.REQUESTED_BLE_MTU_BYTES) ->
                proceedToEnableNotifications()
        }
    }

    private fun handleMtuChanged(mtuBytes: Int, status: Int) {
        if (closedGuard.get()) return
        if (status == BleGattStatus.SUCCESS && mtuBytes > NiimbotTransportConstants.ATT_HEADER_OVERHEAD_BYTES) {
            negotiatedMtuBytes = mtuBytes
        }
        if (_connectionState.value == TransportState.CONNECTING) {
            proceedToEnableNotifications()
        }
    }

    private fun proceedToEnableNotifications() {
        val enabled = gateway.enableNotifications(
            characteristicUuid = NiimbotTransportConstants.BLE_CHARACTERISTIC_UUID,
            cccdUuid = NiimbotTransportConstants.CCCD_DESCRIPTOR_UUID
        )
        if (!enabled) {
            failTransport(PrinterTransportException.IoFailure("BLE failed to enable notifications."))
        }
    }

    private fun handleDescriptorWrite(status: Int) {
        if (status == BleGattStatus.SUCCESS) {
            val connected = synchronized(stateLock) {
                !closedGuard.get() &&
                    _connectionState.compareAndSet(TransportState.CONNECTING, TransportState.CONNECTED)
            }
            if (connected) {
                pendingConnect.getAndSet(null)?.complete(Unit)
            }
        } else if (!closedGuard.get()) {
            failTransport(PrinterTransportException.IoFailure("BLE CCCD write failed (status=$status)."))
        }
    }

    private fun failTransport(cause: PrinterTransportException) {
        val shouldClose = synchronized(stateLock) {
            if (!closedGuard.compareAndSet(false, true)) {
                false
            } else {
                _connectionState.value = TransportState.ERROR
                pendingConnect.getAndSet(null)?.completeExceptionally(cause)
                pendingWrite.getAndSet(null)?.completeExceptionally(cause)
                byteStream.close()
                true
            }
        }
        if (shouldClose) {
            // Disconnect before closing to expedite ACL link teardown on Samsung/MediaTek stacks before SPP fallback.
            gateway.disconnect()
            gateway.close()
        }
    }

    private val gattCallbacks = object : BleGattCallbacks {
        override fun onConnectionStateChange(status: Int, isConnected: Boolean) {
            handleConnectionStateChange(status, isConnected)
        }

        override fun onServicesDiscovered(status: Int) {
            handleServicesDiscovered(status)
        }

        override fun onMtuChanged(mtuBytes: Int, status: Int) {
            handleMtuChanged(mtuBytes, status)
        }

        override fun onDescriptorWrite(status: Int) {
            handleDescriptorWrite(status)
        }

        override fun onCharacteristicWrite(status: Int) {
            pendingWrite.getAndSet(null)?.complete(status)
        }

        override fun onCharacteristicChanged(bytes: ByteArray) {
            if (bytes.isNotEmpty()) {
                byteStream.emit(bytes.copyOf())
            }
        }
    }
}

private suspend fun awaitWriteAck(ack: CompletableDeferred<Int>, operationTimeoutMs: Long) {
    val status = withTimeoutOrNull(operationTimeoutMs) { ack.await() }
        ?: throw PrinterTransportException.Timeout("writeCharacteristic", operationTimeoutMs)
    if (status != BleGattStatus.SUCCESS) {
        throw PrinterTransportException.IoFailure("BLE write failed with GATT status $status.")
    }
}
