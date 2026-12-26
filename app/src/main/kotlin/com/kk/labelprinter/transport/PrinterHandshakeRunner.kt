package com.kk.labelprinter.transport

import com.kk.labelprinter.protocol.NiimbotPacket
import com.kk.labelprinter.protocol.PacketSession
import com.kk.labelprinter.protocol.PacketStreamParser
import com.kk.labelprinter.protocol.PrinterInfoType
import com.kk.labelprinter.protocol.PrinterModel
import com.kk.labelprinter.protocol.PrinterModelDetector
import com.kk.labelprinter.protocol.PrinterTransport
import com.kk.labelprinter.protocol.ProtocolCommands
import com.kk.labelprinter.protocol.ProtocolConstants
import com.kk.labelprinter.protocol.ProtocolResponses
import com.kk.labelprinter.protocol.ResponseCode
import com.kk.labelprinter.protocol.RfidDetectionResult
import com.kk.labelprinter.protocol.RfidLabelCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Timeouts and retry settings for the Niimbot `Connect -> DeviceType -> RfidInfo` handshake. */
data class PrinterHandshakeTiming(
    val connectTimeoutMs: Long = NiimbotTransportConstants.CONNECT_ACK_TIMEOUT_MS,
    val infoTimeoutMs: Long = NiimbotTransportConstants.PRINTER_INFO_TIMEOUT_MS,
    val rfidTimeoutMs: Long = ProtocolConstants.RFID_TIMEOUT_MS,
    val rfidRetryDelayMs: Long = ProtocolConstants.RFID_RETRY_DELAY_MS,
    val rfidMaxRetries: Int = NiimbotTransportConstants.RFID_MAX_RETRIES
) {
    init {
        require(connectTimeoutMs > 0L) { "connectTimeoutMs must be positive." }
        require(infoTimeoutMs > 0L) { "infoTimeoutMs must be positive." }
        require(rfidTimeoutMs > 0L) { "rfidTimeoutMs must be positive." }
        require(rfidRetryDelayMs >= 0L) { "rfidRetryDelayMs must not be negative." }
        require(rfidMaxRetries >= 0) { "rfidMaxRetries must not be negative." }
    }
}

/** Result returned by [PrinterHandshakeRunner.performHandshake]. */
data class HandshakeResult(
    val model: PrinterModel,
    val rfidResult: RfidDetectionResult
)

/**
 * Executes the initial Niimbot session handshake:
 * `0x03 + Connect (0xC1)`, `GetPrinterInfo (DEVICE_TYPE)`, and `RfidInfo (0x1A)` with retry.
 */
class PrinterHandshakeRunner(
    private val timing: PrinterHandshakeTiming = PrinterHandshakeTiming()
) {
    suspend fun performHandshake(transport: PrinterTransport, deviceName: String): HandshakeResult = coroutineScope {
        val session = startHandshakeSession(transport)
        try {
            val connectAck = awaitConnectAck(transport, session)
            if (connectAck.protocolVersionCode >= ProtocolConstants.CONNECT_EXTENDED_PROTOCOL_MIN_CODE) {
                runExtendedPostConnectInit(transport, session)
            }
            val model = identifyPrinterModel(transport, session, deviceName)
            val rfidResult = readRfidWithRetry(transport, session)
            HandshakeResult(model = model, rfidResult = rfidResult)
        } finally {
            session.close()
        }
    }

    private suspend fun awaitConnectAck(
        transport: PrinterTransport,
        session: PacketSession
    ): com.kk.labelprinter.protocol.ConnectResponse {
        transport.write(ProtocolCommands.connectFrameWithWakePrefix(), withResponse = true)
        val connectAck = session.awaitResponse(timing.connectTimeoutMs, ProtocolResponses::parseConnect)
            ?: throw PrinterTransportException.Timeout("Connect(0xC1)", timing.connectTimeoutMs)
        if (!connectAck.connected) {
            throw PrinterTransportException.IoFailure("Printer rejected Connect(0xC1) handshake.")
        }
        return connectAck
    }

    private suspend fun runExtendedPostConnectInit(transport: PrinterTransport, session: PacketSession) {
        // WORKAROUND(Niimbot B1/B1 Pro ConnectedV3): Modern B1 firmware expects a status/heartbeat probe
        // after 0xC2 (0x02/0x03) before accepting print jobs; best-effort with short timeout.
        transport.write(ProtocolCommands.printerStatusDataPacket().toBytes(), withResponse = true)
        session.awaitResponse(ProtocolConstants.POST_CONNECT_INIT_TIMEOUT_MS) { packet ->
            packet.takeIf { it.command == ResponseCode.PRINTER_STATUS_DATA_ACK }
        }
        transport.write(
            ProtocolCommands.heartbeatPacket(ProtocolConstants.HEARTBEAT_V3_PAYLOAD_BYTE).toBytes(),
            withResponse = true
        )
        session.awaitResponse(ProtocolConstants.POST_CONNECT_INIT_TIMEOUT_MS) { packet ->
            packet.takeIf {
                it.command == ResponseCode.HEARTBEAT_V3_ACK || it.command == ResponseCode.HEARTBEAT
            }
        }
    }

    private suspend fun identifyPrinterModel(
        transport: PrinterTransport,
        session: PacketSession,
        deviceName: String
    ): PrinterModel {
        transport.write(
            ProtocolCommands.getPrinterInfoPacket(PrinterInfoType.DEVICE_TYPE).toBytes(),
            withResponse = true
        )
        val info = session.awaitResponse(timing.infoTimeoutMs) { packet ->
            ProtocolResponses.parsePrinterInfo(packet)?.takeIf { it.type == PrinterInfoType.DEVICE_TYPE }
        }
        return PrinterModelDetector.identify(deviceName = deviceName, deviceTypeCode = info?.asUnsignedInt())
    }

    private suspend fun readRfidWithRetry(transport: PrinterTransport, session: PacketSession): RfidDetectionResult {
        val requestBytes = ProtocolCommands.rfidInfoPacket().toBytes()
        for (attempt in 0..timing.rfidMaxRetries) {
            transport.write(requestBytes, withResponse = true)
            val rfidPacket = session.awaitResponse(timing.rfidTimeoutMs) { packet ->
                packet.takeIf { it.command == ResponseCode.RFID_INFO }
            }
            val result = rfidPacket?.let(RfidLabelCatalog::detectFromPacket)
            if (result is RfidDetectionResult.Detected) {
                return result
            }
            // B1 Pro sometimes needs extra time to energize its RFID antenna before replying validly.
            if (attempt < timing.rfidMaxRetries) {
                delay(timing.rfidRetryDelayMs)
            }
        }
        return RfidDetectionResult.NotDetected
    }

    private fun CoroutineScope.startHandshakeSession(transport: PrinterTransport): PacketSession {
        val parser = PacketStreamParser()
        val channel = Channel<NiimbotPacket>(capacity = SESSION_PACKET_BUFFER_CAPACITY)
        val readerJob = launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                transport.incomingBytes.collect { chunk ->
                    for (packet in parser.feed(chunk)) {
                        channel.send(packet)
                    }
                }
            } finally {
                channel.close()
            }
        }
        return PacketSession(readerJob, channel)
    }

    private companion object {
        const val SESSION_PACKET_BUFFER_CAPACITY: Int = 64
    }
}
