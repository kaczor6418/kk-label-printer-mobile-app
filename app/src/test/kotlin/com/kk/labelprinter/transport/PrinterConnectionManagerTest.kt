package com.kk.labelprinter.transport

import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.protocol.NiimbotPacket
import com.kk.labelprinter.protocol.PrinterInfoType
import com.kk.labelprinter.protocol.PrinterModel
import com.kk.labelprinter.protocol.PrinterModelDetector
import com.kk.labelprinter.protocol.ProtocolConstants
import com.kk.labelprinter.protocol.RequestCode
import com.kk.labelprinter.protocol.ResponseCode
import com.kk.labelprinter.protocol.RfidDetectionResult
import com.kk.labelprinter.protocol.TransportState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PrinterConnectionManagerTest {

    private val btDevice = BluetoothPrinterDevice(
        address = "AA:BB:CC:DD:EE:FF",
        displayName = "B1-12345",
        isBonded = true
    )

    private val usbDevice = UsbPrinterDevice(
        deviceName = "/dev/bus/usb/001/002",
        displayName = "Niimbot B1 Pro",
        vendorId = 0x3513,
        productId = 0x0002
    )

    @Test
    fun `given simple mode when discovering and connecting usb then usb is hidden and rejected`() = runTest {
        val discovery = FakeDiscovery(btDevices = listOf(btDevice), usbDevices = listOf(usbDevice))
        val factory = FakeTransportFactory()
        val manager = PrinterConnectionManager(
            transportFactory = factory,
            deviceDiscovery = discovery,
            ioDispatcher = StandardTestDispatcher(testScheduler)
        )

        val simpleDevices = manager.discoverDevices(advancedMode = false)
        assertEquals(listOf(btDevice), simpleDevices)

        val advancedDevices = manager.discoverDevices(advancedMode = true)
        assertEquals(listOf(btDevice, usbDevice), advancedDevices)

        val usbConnect = manager.connect(usbDevice, advancedMode = false)
        assertTrue(usbConnect.isFailure)
        assertEquals(
            PrinterConnectionState.Error(PrinterConnectionError.UsbRequiresAdvancedMode),
            manager.connectionState.value
        )
        assertEquals(0, factory.usbCreatedCount)
    }

    @Test
    fun `given ble service missing when connecting bluetooth then falls back to classic spp and completes handshake`() =
        runTest {
            val bleTransport = FakeConnectableTransport(
                connectFailure = PrinterTransportException.BleServiceNotFound(btDevice.address)
            )
            val sppTransport = FakeConnectableTransport(
                responder = buildHandshakeResponder(
                    deviceTypeCode = PrinterModelDetector.B1_DEVICE_TYPE_CODE,
                    rfidPackets = listOf(rfidPacketFor("50*30"))
                )
            )
            val manager = PrinterConnectionManager(
                transportFactory = FakeTransportFactory(ble = bleTransport, spp = sppTransport),
                deviceDiscovery = FakeDiscovery(btDevices = listOf(btDevice)),
                ioDispatcher = StandardTestDispatcher(testScheduler)
            )

            val result = manager.connect(btDevice, advancedMode = false)

            assertTrue(result.isSuccess)
            val info = result.getOrThrow()
            assertEquals(PrinterConnectionKind.CLASSIC_SPP, info.transportKind)
            assertEquals(PrinterModel.NIIMBOT_B1, info.model)
            val rfid = info.rfidResult as RfidDetectionResult.Detected
            assertEquals(LabelSpec.RECT_50X30, rfid.labelSpec)
            assertEquals(1, bleTransport.disconnectCount)
            assertNotNull(manager.activeTransport)
            assertEquals(PrinterConnectionState.Connected(info), manager.connectionState.value)
        }

    @Test
    fun `given b1 pro rfid times out once when connecting then retries after 400ms and succeeds`() = runTest {
        val bleTransport = FakeConnectableTransport(
            responder = buildHandshakeResponder(
                deviceTypeCode = PrinterModelDetector.B1_PRO_DEVICE_TYPE_CODE,
                // First RFID query yields no response (simulates B1 Pro antenna wake-up delay).
                rfidPackets = listOf(null, rfidPacketFor("50*50R"))
            )
        )
        val manager = PrinterConnectionManager(
            transportFactory = FakeTransportFactory(ble = bleTransport),
            deviceDiscovery = FakeDiscovery(btDevices = listOf(btDevice)),
            ioDispatcher = StandardTestDispatcher(testScheduler),
            timing = PrinterHandshakeTiming(
                rfidTimeoutMs = ProtocolConstants.RFID_TIMEOUT_MS,
                rfidRetryDelayMs = ProtocolConstants.RFID_RETRY_DELAY_MS
            )
        )

        val startTimeMs = testScheduler.currentTime
        val result = manager.connect(btDevice, advancedMode = false)
        val elapsedMs = testScheduler.currentTime - startTimeMs

        assertTrue(result.isSuccess)
        val info = result.getOrThrow()
        assertEquals(PrinterModel.NIIMBOT_B1_PRO, info.model)
        val rfid = info.rfidResult as RfidDetectionResult.Detected
        assertEquals(LabelSpec.ROUND_50, rfid.labelSpec)
        assertTrue("Expected retry delay >= 2900ms, got $elapsedMs", elapsedMs >= 2_900L)
        assertEquals(ProtocolConstants.CONNECT_PREFIX_BYTE, bleTransport.writtenPayloads.first().first())
    }

    @Test
    fun `given rfid unknown barcode on both attempts when connecting then returns NotDetected`() = runTest {
        val bleTransport = FakeConnectableTransport(
            responder = buildHandshakeResponder(
                deviceTypeCode = PrinterModelDetector.B1_DEVICE_TYPE_CODE,
                rfidPackets = listOf(rfidPacketFor("99*99"), rfidPacketFor("99*99"))
            )
        )
        val manager = PrinterConnectionManager(
            transportFactory = FakeTransportFactory(ble = bleTransport),
            deviceDiscovery = FakeDiscovery(btDevices = listOf(btDevice)),
            ioDispatcher = StandardTestDispatcher(testScheduler)
        )

        val result = manager.connect(btDevice, advancedMode = false)

        assertTrue(result.isSuccess)
        assertEquals(RfidDetectionResult.NotDetected, result.getOrThrow().rfidResult)
    }

    @Test
    fun `given connected printer when disconnect called then clears active transport and resets state`() = runTest {
        val bleTransport = FakeConnectableTransport(
            responder = buildHandshakeResponder(
                deviceTypeCode = PrinterModelDetector.B1_DEVICE_TYPE_CODE,
                rfidPackets = listOf(rfidPacketFor("40*30"))
            )
        )
        val manager = PrinterConnectionManager(
            transportFactory = FakeTransportFactory(ble = bleTransport),
            deviceDiscovery = FakeDiscovery(btDevices = listOf(btDevice)),
            ioDispatcher = StandardTestDispatcher(testScheduler)
        )

        manager.connect(btDevice, advancedMode = false).getOrThrow()
        manager.disconnect()

        assertNull(manager.activeTransport)
        assertEquals(PrinterConnectionState.Disconnected, manager.connectionState.value)
        assertEquals(1, bleTransport.disconnectCount)
    }

    @Test
    fun `given usb advanced mode when connecting then uses usb transport and completes handshake`() = runTest {
        val usbTransport = FakeConnectableTransport(
            responder = buildHandshakeResponder(
                deviceTypeCode = PrinterModelDetector.B1_PRO_DEVICE_TYPE_CODE,
                rfidPackets = listOf(rfidPacketFor("50*80"))
            )
        )
        val manager = PrinterConnectionManager(
            transportFactory = FakeTransportFactory(usb = usbTransport),
            deviceDiscovery = FakeDiscovery(usbDevices = listOf(usbDevice)),
            ioDispatcher = StandardTestDispatcher(testScheduler)
        )

        val result = manager.connect(usbDevice, advancedMode = true)

        assertTrue(result.isSuccess)
        val info = result.getOrThrow()
        assertEquals(PrinterConnectionKind.USB, info.transportKind)
        assertEquals(PrinterModel.NIIMBOT_B1_PRO, info.model)
        assertEquals(LabelSpec.RECT_50X80, (info.rfidResult as RfidDetectionResult.Detected).labelSpec)
    }

    @Test
    fun `given ble permission denied when connecting then reports PermissionDenied without spp fallback`() = runTest {
        val bleTransport = FakeConnectableTransport(
            connectFailure = PrinterTransportException.PermissionRequired("BLUETOOTH_CONNECT")
        )
        val factory = FakeTransportFactory(ble = bleTransport)
        val manager = PrinterConnectionManager(
            transportFactory = factory,
            deviceDiscovery = FakeDiscovery(btDevices = listOf(btDevice)),
            ioDispatcher = StandardTestDispatcher(testScheduler)
        )

        val result = manager.connect(btDevice, advancedMode = false)

        assertTrue(result.isFailure)
        assertEquals(
            PrinterConnectionState.Error(PrinterConnectionError.PermissionDenied),
            manager.connectionState.value
        )
        assertEquals(0, factory.sppCreatedCount)
        assertEquals(1, bleTransport.disconnectCount)
    }

    @Test
    fun `given ble connect times out when connecting bluetooth then falls back to classic spp and succeeds`() =
        runTest {
            val bleTransport = FakeConnectableTransport(
                connectFailure = PrinterTransportException.Timeout("bleConnect", 5_000L)
            )
            val sppTransport = FakeConnectableTransport(
                responder = buildHandshakeResponder(
                    deviceTypeCode = PrinterModelDetector.B1_DEVICE_TYPE_CODE,
                    rfidPackets = listOf(rfidPacketFor("50*30"))
                )
            )
            val factory = FakeTransportFactory(ble = bleTransport, spp = sppTransport)
            val manager = PrinterConnectionManager(
                transportFactory = factory,
                deviceDiscovery = FakeDiscovery(btDevices = listOf(btDevice)),
                ioDispatcher = StandardTestDispatcher(testScheduler)
            )

            val result = manager.connect(btDevice, advancedMode = false)

            assertTrue(result.isSuccess)
            assertEquals(PrinterConnectionKind.CLASSIC_SPP, result.getOrThrow().transportKind)
            assertEquals(1, bleTransport.disconnectCount)
            assertEquals(1, factory.sppCreatedCount)
        }

    @Test
    fun `given ble connect fails with gatt io failure when connecting bluetooth then falls back to classic spp`() =
        runTest {
            val bleTransport = FakeConnectableTransport(
                connectFailure = PrinterTransportException.IoFailure("BLE GATT error status=133.")
            )
            val sppTransport = FakeConnectableTransport(
                responder = buildHandshakeResponder(
                    deviceTypeCode = PrinterModelDetector.B1_PRO_DEVICE_TYPE_CODE,
                    rfidPackets = listOf(rfidPacketFor("40*30"))
                )
            )
            val factory = FakeTransportFactory(ble = bleTransport, spp = sppTransport)
            val manager = PrinterConnectionManager(
                transportFactory = factory,
                deviceDiscovery = FakeDiscovery(btDevices = listOf(btDevice)),
                ioDispatcher = StandardTestDispatcher(testScheduler)
            )

            val result = manager.connect(btDevice, advancedMode = false)

            assertTrue(result.isSuccess)
            assertEquals(PrinterConnectionKind.CLASSIC_SPP, result.getOrThrow().transportKind)
            assertEquals(PrinterModel.NIIMBOT_B1_PRO, result.getOrThrow().model)
            assertEquals(1, bleTransport.disconnectCount)
            assertEquals(1, factory.sppCreatedCount)
        }

    @Test
    fun `given classic-only bonded printer when connecting then uses classic spp directly without ble attempt`() =
        runTest {
            val classicDevice = BluetoothPrinterDevice(
                address = "AA:BB:CC:DD:EE:FF",
                displayName = "B1-12345",
                isBonded = true,
                transportType = BluetoothDeviceTransportType.CLASSIC
            )
            val bleTransport = FakeConnectableTransport(
                connectFailure = PrinterTransportException.Timeout("bleConnect", 5_000L)
            )
            val sppTransport = FakeConnectableTransport(
                responder = buildHandshakeResponder(
                    deviceTypeCode = PrinterModelDetector.B1_DEVICE_TYPE_CODE,
                    rfidPackets = listOf(rfidPacketFor("50*30"))
                )
            )
            val factory = FakeTransportFactory(ble = bleTransport, spp = sppTransport)
            val manager = PrinterConnectionManager(
                transportFactory = factory,
                deviceDiscovery = FakeDiscovery(btDevices = listOf(classicDevice)),
                ioDispatcher = StandardTestDispatcher(testScheduler)
            )

            val result = manager.connect(classicDevice, advancedMode = false)

            assertTrue(result.isSuccess)
            assertEquals(PrinterConnectionKind.CLASSIC_SPP, result.getOrThrow().transportKind)
            assertEquals(0, factory.bleCreatedCount)
            assertEquals(1, factory.sppCreatedCount)
        }

    private fun buildHandshakeResponder(
        deviceTypeCode: Int,
        rfidPackets: List<NiimbotPacket?>
    ): (ByteArray) -> NiimbotPacket? {
        var rfidCallIndex = 0
        return { rawBytes ->
            val command = extractCommandByte(rawBytes)
            when (command) {
                RequestCode.CONNECT -> NiimbotPacket(ResponseCode.CONNECT_ACK, byteArrayOf(0x01))
                RequestCode.GET_INFO -> NiimbotPacket(
                    command = PrinterInfoType.DEVICE_TYPE.expectedResponseCode,
                    data = byteArrayOf(
                        ((deviceTypeCode ushr 8) and 0xFF).toByte(),
                        (deviceTypeCode and 0xFF).toByte()
                    )
                )
                RequestCode.RFID_INFO -> {
                    val response = rfidPackets.getOrNull(rfidCallIndex)
                    rfidCallIndex++
                    response
                }
                else -> null
            }
        }
    }

    private fun extractCommandByte(rawBytes: ByteArray): Byte {
        val offset = if (rawBytes.firstOrNull() == ProtocolConstants.CONNECT_PREFIX_BYTE) 1 else 0
        return rawBytes[offset + ProtocolConstants.COMMAND_INDEX]
    }

    private fun rfidPacketFor(barCode: String): NiimbotPacket {
        val uuid = byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08)
        val barCodeBytes = barCode.toByteArray(Charsets.US_ASCII)
        val serialBytes = "SN001".toByteArray(Charsets.US_ASCII)
        val payload = uuid +
            byteArrayOf(barCodeBytes.size.toByte()) + barCodeBytes +
            byteArrayOf(serialBytes.size.toByte()) + serialBytes +
            byteArrayOf(0x00, 0xE6.toByte(), 0x00, 0x0A, 0x01)
        return NiimbotPacket(ResponseCode.RFID_INFO, payload)
    }

    private class FakeDiscovery(
        private val btDevices: List<BluetoothPrinterDevice> = emptyList(),
        private val usbDevices: List<UsbPrinterDevice> = emptyList()
    ) : PrinterDeviceDiscovery {
        override fun listBluetoothDevices(): List<BluetoothPrinterDevice> = btDevices

        override fun listUsbDevices(): List<UsbPrinterDevice> = usbDevices
    }

    private class FakeTransportFactory(
        private val ble: ConnectablePrinterTransport = FakeConnectableTransport(),
        private val spp: ConnectablePrinterTransport = FakeConnectableTransport(),
        private val usb: ConnectablePrinterTransport = FakeConnectableTransport()
    ) : PrinterTransportFactory {
        var usbCreatedCount: Int = 0
        var sppCreatedCount: Int = 0
        var bleCreatedCount: Int = 0

        override fun createBleTransport(device: BluetoothPrinterDevice): ConnectablePrinterTransport {
            bleCreatedCount++
            return ble
        }

        override fun createClassicSppTransport(device: BluetoothPrinterDevice): ConnectablePrinterTransport {
            sppCreatedCount++
            return spp
        }

        override fun createUsbTransport(device: UsbPrinterDevice): ConnectablePrinterTransport {
            usbCreatedCount++
            return usb
        }
    }

    private class FakeConnectableTransport(
        private val connectFailure: Exception? = null,
        private val responder: (ByteArray) -> NiimbotPacket? = { null }
    ) : ConnectablePrinterTransport {
        private val incoming = MutableSharedFlow<ByteArray>(extraBufferCapacity = 32)
        private val state = MutableStateFlow(TransportState.DISCONNECTED)
        val writtenPayloads = mutableListOf<ByteArray>()
        var disconnectCount: Int = 0

        override val incomingBytes: Flow<ByteArray> = incoming
        override val connectionState: StateFlow<TransportState> = state.asStateFlow()

        override suspend fun connect() {
            state.value = TransportState.CONNECTING
            if (connectFailure != null) {
                state.value = TransportState.ERROR
                throw connectFailure
            }
            state.value = TransportState.CONNECTED
        }

        override suspend fun write(bytes: ByteArray, withResponse: Boolean) {
            writtenPayloads.add(bytes.copyOf())
            responder(bytes)?.let { packet -> incoming.tryEmit(packet.toBytes()) }
        }

        override suspend fun disconnect() {
            disconnectCount++
            state.value = TransportState.DISCONNECTED
        }
    }
}
