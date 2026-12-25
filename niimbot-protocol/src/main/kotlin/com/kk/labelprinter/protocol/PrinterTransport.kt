package com.kk.labelprinter.protocol

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Lifecycle states reported by a [PrinterTransport] implementation. */
enum class TransportState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

/**
 * Hardware-agnostic bidirectional byte stream abstraction for Niimbot printers
 * (BLE GATT, Classic SPP, USB OTG Serial, or [FakePrinterTransport] in tests).
 */
interface PrinterTransport {
    val incomingBytes: Flow<ByteArray>
    val connectionState: StateFlow<TransportState>

    suspend fun write(bytes: ByteArray, withResponse: Boolean = false)

    suspend fun disconnect()
}
