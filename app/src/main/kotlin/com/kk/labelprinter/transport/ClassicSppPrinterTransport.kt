package com.kk.labelprinter.transport

import com.kk.labelprinter.protocol.TransportState
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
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

/** Thin socket abstraction over Android `BluetoothSocket` for Classic SPP fallback tests. */
interface ClassicSppSocket : Closeable {
    val inputStream: InputStream
    val outputStream: OutputStream
}

/** Opens an RFCOMM socket for [address] and [uuid]. */
interface ClassicSppConnector {
    suspend fun openSocket(address: String, uuid: UUID): ClassicSppSocket
}

/** Classic Bluetooth RFCOMM SPP fallback transport used when a paired B1 printer lacks BLE GATT. */
class ClassicSppPrinterTransport(
    private val deviceAddress: String,
    private val connector: ClassicSppConnector,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val onDiagnostic: (String, Throwable) -> Unit = { _, _ -> }
) : ConnectablePrinterTransport {
    private val _connectionState = MutableStateFlow(TransportState.DISCONNECTED)
    private val byteStream = TransportByteStream(onDiagnostic = onDiagnostic)
    private val closedGuard = AtomicBoolean(false)
    private val writeMutex = Mutex()
    private val transportScope = CoroutineScope(SupervisorJob() + ioDispatcher)

    @Volatile
    private var socket: ClassicSppSocket? = null

    @Volatile
    private var readerJob: Job? = null

    override val connectionState: StateFlow<TransportState> = _connectionState.asStateFlow()

    override val incomingBytes: Flow<ByteArray> = byteStream.flow

    override suspend fun connect() {
        check(!closedGuard.get()) { "ClassicSppPrinterTransport cannot be reconnected after closing." }
        _connectionState.value = TransportState.CONNECTING
        byteStream.open()
        try {
            val openedSocket = openSocketSafely()
            val transitionedToConnected = !closedGuard.get() &&
                _connectionState.compareAndSet(TransportState.CONNECTING, TransportState.CONNECTED)
            if (!transitionedToConnected) {
                withContext(ioDispatcher + NonCancellable) { releaseOrphanedSocket(openedSocket) }
                throw CancellationException("Classic SPP connect cancelled before entering connected state.")
            }
            startReadLoop(openedSocket)
        } catch (exception: CancellationException) {
            withContext(ioDispatcher + NonCancellable) { cleanup(TransportState.DISCONNECTED) }
            throw exception
        } catch (exception: PrinterTransportException) {
            withContext(ioDispatcher + NonCancellable) { cleanup(TransportState.ERROR) }
            throw exception
        } catch (exception: IOException) {
            withContext(ioDispatcher + NonCancellable) { cleanup(TransportState.ERROR) }
            throw PrinterTransportException.IoFailure("Classic SPP connect failed for $deviceAddress.", exception)
        }
    }

    private suspend fun openSocketSafely(): ClassicSppSocket = withContext(ioDispatcher) {
        val candidate = connector.openSocket(deviceAddress, NiimbotTransportConstants.CLASSIC_SPP_UUID)
        socket = candidate
        if (closedGuard.get() || !currentCoroutineContext().isActive) {
            releaseOrphanedSocket(candidate)
            throw CancellationException("Classic SPP connect cancelled after opening socket.")
        }
        candidate
    }

    private fun releaseOrphanedSocket(candidate: ClassicSppSocket) {
        if (closedGuard.get()) {
            // disconnect() may already have set closedGuard while openSocket() was blocking.
            socket = null
            closeQuietly("ClassicSppSocket", onDiagnostic) { candidate.close() }
        } else {
            cleanup(TransportState.DISCONNECTED)
        }
    }

    override suspend fun write(bytes: ByteArray, withResponse: Boolean) {
        if (bytes.isEmpty()) return
        writeMutex.withLock {
            val activeSocket = socket
            if (_connectionState.value != TransportState.CONNECTED || activeSocket == null) {
                throw PrinterTransportException.DeviceUnavailable("Classic SPP transport is not connected.")
            }
            try {
                withContext(ioDispatcher) {
                    activeSocket.outputStream.write(bytes)
                    activeSocket.outputStream.flush()
                }
            } catch (exception: IOException) {
                withContext(ioDispatcher + NonCancellable) { cleanup(TransportState.ERROR) }
                throw PrinterTransportException.IoFailure("Classic SPP write failed.", exception)
            }
        }
    }

    override suspend fun disconnect() {
        withContext(ioDispatcher + NonCancellable) {
            cleanup(TransportState.DISCONNECTED)
        }
    }

    private fun startReadLoop(activeSocket: ClassicSppSocket) {
        readerJob = transportScope.launch {
            val buffer = ByteArray(NiimbotTransportConstants.SPP_READ_BUFFER_BYTES)
            try {
                while (true) {
                    ensureActive()
                    val bytesRead = activeSocket.inputStream.read(buffer)
                    if (bytesRead < 0) {
                        cleanup(TransportState.ERROR)
                        break
                    }
                    if (bytesRead > 0) {
                        byteStream.emit(buffer.copyOf(bytesRead))
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: IOException) {
                if (!closedGuard.get()) {
                    onDiagnostic("Classic SPP read loop terminated", exception)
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
        val activeSocket = socket
        socket = null
        if (activeSocket != null) {
            closeQuietly("ClassicSppSocket", onDiagnostic) { activeSocket.close() }
        }
        transportScope.cancel()
    }
}
