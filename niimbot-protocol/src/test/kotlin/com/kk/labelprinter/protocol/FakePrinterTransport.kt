package com.kk.labelprinter.protocol

import java.util.Collections
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/** Scripted printer behavior configuration for [FakePrinterTransport]. */
data class FakePrinterBehavior(
    val printerModel: PrinterModel = PrinterModel.NIIMBOT_B1,
    val rfidPayload: ByteArray = byteArrayOf(0x00),
    val ignoreB1ProStartV5: Boolean = false,
    val rejectDensity: Boolean = false,
    val stallStatusAtPrintedPages: Int? = null,
    val statusPollsPerPage: Int = 2,
    val fragmentResponseChunkSizeBytes: Int = Int.MAX_VALUE
)

/**
 * In-memory [PrinterTransport] test double that decodes written Niimbot frames,
 * captures all outgoing packets for TDD assertions, and emits scripted responses.
 */
class FakePrinterTransport(
    private val behavior: FakePrinterBehavior = FakePrinterBehavior()
) : PrinterTransport {

    private val incomingFlow = MutableSharedFlow<ByteArray>(extraBufferCapacity = 256)
    private val stateFlow = MutableStateFlow(TransportState.CONNECTED)
    private val parser = PacketStreamParser()

    private val _sentPackets = Collections.synchronizedList(mutableListOf<NiimbotPacket>())
    val sentPackets: List<NiimbotPacket>
        get() = _sentPackets.toList()

    private val _rawWrites = Collections.synchronizedList(mutableListOf<ByteArray>())
    val rawWrites: List<ByteArray>
        get() = _rawWrites.toList()

    @Volatile
    var disconnectCount: Int = 0
        private set

    private var expectedTotalPages: Int = 1
    private var statusPollCount: Int = 0
    private var currentPrintedPages: Int = 0

    override val incomingBytes: Flow<ByteArray> = incomingFlow.asSharedFlow()
    override val connectionState: StateFlow<TransportState> = stateFlow.asStateFlow()

    override suspend fun write(bytes: ByteArray, withResponse: Boolean) {
        check(stateFlow.value == TransportState.CONNECTED) {
            "Transport is not connected: ${stateFlow.value}"
        }
        _rawWrites.add(bytes.copyOf())
        for (packet in parser.feed(bytes)) {
            _sentPackets.add(packet)
            respondTo(packet)
        }
    }

    override suspend fun disconnect() {
        disconnectCount++
        stateFlow.value = TransportState.DISCONNECTED
    }

    fun setConnectionState(state: TransportState) {
        stateFlow.value = state
    }

    fun emitRawChunk(bytes: ByteArray) {
        incomingFlow.tryEmit(bytes.copyOf())
    }

    fun emitPacket(packet: NiimbotPacket) {
        val raw = packet.toBytes()
        val chunkSize = behavior.fragmentResponseChunkSizeBytes
        if (chunkSize >= raw.size) {
            incomingFlow.tryEmit(raw)
            return
        }
        var offset = 0
        while (offset < raw.size) {
            val end = minOf(offset + chunkSize, raw.size)
            incomingFlow.tryEmit(raw.copyOfRange(offset, end))
            offset = end
        }
    }

    private fun respondTo(packet: NiimbotPacket) {
        if (handleSystemCommand(packet)) return
        handlePrintCommand(packet)
    }

    private fun handleSystemCommand(packet: NiimbotPacket): Boolean = when (packet.command) {
        RequestCode.CONNECT -> {
            emitPacket(NiimbotPacket(ResponseCode.CONNECT_ACK, byteArrayOf(0x01)))
            true
        }
        RequestCode.RFID_INFO -> {
            emitPacket(NiimbotPacket(ResponseCode.RFID_INFO, behavior.rfidPayload))
            true
        }
        RequestCode.GET_INFO -> {
            respondToGetInfo(packet)
            true
        }
        else -> false
    }

    private fun handlePrintCommand(packet: NiimbotPacket) {
        val simpleAckCode = SIMPLE_ACK_CODES[packet.command]
        if (simpleAckCode != null) {
            emitPacket(NiimbotPacket(simpleAckCode, byteArrayOf(0x01)))
            return
        }
        when (packet.command) {
            RequestCode.SET_DENSITY -> {
                val ackByte: Byte = if (behavior.rejectDensity) 0x00 else 0x01
                emitPacket(NiimbotPacket(ResponseCode.SET_DENSITY_ACK, byteArrayOf(ackByte)))
            }
            RequestCode.PRINT_START -> respondToPrintStart(packet)
            RequestCode.SET_DIMENSION -> respondToSetDimension(packet)
            RequestCode.PRINT_STATUS -> respondToPrintStatus()
            // Row stream packets (0x83, 0x84, 0x85) carry no printer ACK.
            else -> Unit
        }
    }

    private fun respondToGetInfo(packet: NiimbotPacket) {
        val code = packet.data.firstOrNull() ?: return
        val infoType = PrinterInfoType.entries.firstOrNull { it.code == code } ?: return
        val payload = when (infoType) {
            PrinterInfoType.DEVICE_TYPE -> {
                val deviceCode = if (behavior.printerModel == PrinterModel.NIIMBOT_B1_PRO) {
                    PrinterModelDetector.B1_PRO_DEVICE_TYPE_CODE
                } else {
                    PrinterModelDetector.B1_DEVICE_TYPE_CODE
                }
                byteArrayOf(
                    ((deviceCode ushr 8) and 0xFF).toByte(),
                    (deviceCode and 0xFF).toByte()
                )
            }
            PrinterInfoType.SOFTWARE_VERSION -> byteArrayOf(0x01, 0x02)
            PrinterInfoType.BATTERY_LEVEL -> byteArrayOf(0x04)
            PrinterInfoType.SERIAL_NUMBER -> "B1-TEST".toByteArray(Charsets.US_ASCII)
        }
        emitPacket(NiimbotPacket(infoType.expectedResponseCode, payload))
    }

    private fun respondToPrintStart(packet: NiimbotPacket) {
        if (behavior.ignoreB1ProStartV5 && packet.data.size == B1_PRO_PRINT_START_SIZE_BYTES) {
            return
        }
        if (packet.data.size >= 2) {
            expectedTotalPages = readUnsignedShortBigEndian(packet.data, offset = 0)
        }
        statusPollCount = 0
        currentPrintedPages = 0
        emitPacket(NiimbotPacket(ResponseCode.PRINT_START_ACK, byteArrayOf(0x01)))
    }

    private fun respondToSetDimension(packet: NiimbotPacket) {
        if (packet.data.size == 6) {
            expectedTotalPages = readUnsignedShortBigEndian(packet.data, offset = 4)
        }
        emitPacket(NiimbotPacket(ResponseCode.SET_DIMENSION_ACK, byteArrayOf(0x01)))
    }

    private fun respondToPrintStatus() {
        statusPollCount++
        val stallPage = behavior.stallStatusAtPrintedPages
        val pollsPerPage = maxOf(1, behavior.statusPollsPerPage)
        val canAdvance = stallPage == null || currentPrintedPages < stallPage
        if (canAdvance && statusPollCount >= pollsPerPage && currentPrintedPages < expectedTotalPages) {
            currentPrintedPages++
            statusPollCount = 0
        }
        val progressPercent = if (canAdvance) minOf(100, (statusPollCount * 100) / pollsPerPage) else 50
        val payload = byteArrayOf(
            ((currentPrintedPages ushr 8) and 0xFF).toByte(),
            (currentPrintedPages and 0xFF).toByte(),
            progressPercent.toByte(),
            progressPercent.toByte()
        )
        emitPacket(NiimbotPacket(ResponseCode.PRINT_STATUS, payload))
    }

    companion object {
        private const val B1_PRO_PRINT_START_SIZE_BYTES: Int = 9
        private val SIMPLE_ACK_CODES: Map<Byte, Byte> = mapOf(
            RequestCode.SET_LABEL_TYPE to ResponseCode.SET_LABEL_TYPE_ACK,
            RequestCode.PAGE_START to ResponseCode.PAGE_START_ACK,
            RequestCode.PAGE_END to ResponseCode.PAGE_END_ACK,
            RequestCode.PRINT_END to ResponseCode.PRINT_END_ACK,
            RequestCode.PRINT_CLEAR to ResponseCode.PRINT_CLEAR_ACK
        )
    }
}
