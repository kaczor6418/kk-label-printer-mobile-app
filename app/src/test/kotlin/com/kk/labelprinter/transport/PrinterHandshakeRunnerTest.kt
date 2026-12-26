package com.kk.labelprinter.transport

import com.kk.labelprinter.protocol.NiimbotPacket
import com.kk.labelprinter.protocol.PrinterInfoType
import com.kk.labelprinter.protocol.PrinterModel
import com.kk.labelprinter.protocol.PrinterTransport
import com.kk.labelprinter.protocol.ProtocolConstants
import com.kk.labelprinter.protocol.RequestCode
import com.kk.labelprinter.protocol.ResponseCode
import com.kk.labelprinter.protocol.RfidDetectionResult
import com.kk.labelprinter.protocol.TransportState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrinterHandshakeRunnerTest {

    @Test
    fun `given connect ack returns ConnectedV3 0x03 when handshaking then runs post-connect init and succeeds`() =
        runTest {
            val transport = ScriptedTransport { command ->
                when (command) {
                    RequestCode.CONNECT -> NiimbotPacket(ResponseCode.CONNECT_ACK, byteArrayOf(0x03))
                    RequestCode.PRINTER_STATUS_DATA ->
                        NiimbotPacket(ResponseCode.PRINTER_STATUS_DATA_ACK, byteArrayOf(0x01))
                    RequestCode.HEARTBEAT -> NiimbotPacket(ResponseCode.HEARTBEAT_V3_ACK, byteArrayOf(0x01))
                    RequestCode.GET_INFO -> NiimbotPacket(
                        command = PrinterInfoType.DEVICE_TYPE.expectedResponseCode,
                        data = byteArrayOf(0x10, 0x00)
                    )
                    RequestCode.RFID_INFO -> NiimbotPacket(ResponseCode.RFID_INFO, byteArrayOf(0x00))
                    else -> null
                }
            }

            val result = PrinterHandshakeRunner().performHandshake(transport, deviceName = "B1-12345")

            assertEquals(PrinterModel.NIIMBOT_B1, result.model)
            assertEquals(RfidDetectionResult.NotDetected, result.rfidResult)
            assertTrue(transport.sentCommands.contains(RequestCode.PRINTER_STATUS_DATA))
            assertTrue(transport.sentCommands.contains(RequestCode.HEARTBEAT))
        }

    private class ScriptedTransport(
        private val responder: (Byte) -> NiimbotPacket?
    ) : PrinterTransport {
        private val incoming = MutableSharedFlow<ByteArray>(extraBufferCapacity = 16)
        private val state = MutableStateFlow(TransportState.CONNECTED)
        val sentCommands = mutableListOf<Byte>()

        override val incomingBytes: Flow<ByteArray> = incoming
        override val connectionState: StateFlow<TransportState> = state.asStateFlow()

        override suspend fun write(bytes: ByteArray, withResponse: Boolean) {
            val offset = if (bytes.firstOrNull() == ProtocolConstants.CONNECT_PREFIX_BYTE) 1 else 0
            val command = bytes[offset + ProtocolConstants.COMMAND_INDEX]
            sentCommands.add(command)
            responder(command)?.let { packet -> incoming.tryEmit(packet.toBytes()) }
        }

        override suspend fun disconnect() {
            state.value = TransportState.DISCONNECTED
        }
    }
}
