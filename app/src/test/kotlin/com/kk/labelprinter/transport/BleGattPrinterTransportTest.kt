package com.kk.labelprinter.transport

import com.kk.labelprinter.protocol.TransportState
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BleGattPrinterTransportTest {

    @Test
    fun `given valid ble printer when connected then negotiates mtu 512 and enables cccd notification`() = runTest {
        val gateway = FakeBleGattGateway(negotiatedMtuBytes = 247)
        val transport = BleGattPrinterTransport(
            deviceAddress = "AA:BB:CC:DD:EE:FF",
            gateway = gateway
        )

        val connectJob = launch { transport.connect() }
        runCurrent()
        gateway.simulateConnected()
        runCurrent()
        gateway.simulateServicesDiscovered(hasTargetService = true, hasTargetCharacteristic = true)
        runCurrent()
        gateway.simulateMtuChanged(mtuBytes = 247, status = BleGattStatus.SUCCESS)
        runCurrent()
        gateway.simulateDescriptorWritten(status = BleGattStatus.SUCCESS)
        runCurrent()

        connectJob.join()
        assertEquals(TransportState.CONNECTED, transport.connectionState.value)
        assertEquals(NiimbotTransportConstants.BLE_SERVICE_UUID, gateway.discoveredServiceUuid)
        assertEquals(NiimbotTransportConstants.BLE_CHARACTERISTIC_UUID, gateway.enabledCharacteristicUuid)
        assertEquals(NiimbotTransportConstants.CCCD_DESCRIPTOR_UUID, gateway.writtenDescriptorUuid)
        assertEquals(512, gateway.requestedMtuBytes)
        assertEquals(247, transport.negotiatedMtuBytes)
    }

    @Test
    fun `given large payload when written then chunks by mtu minus 3 and queues writes sequentially`() = runTest {
        val gateway = FakeBleGattGateway(negotiatedMtuBytes = 23, autoCompleteWrites = true)
        val transport = BleGattPrinterTransport(
            deviceAddress = "AA:BB:CC:DD:EE:FF",
            gateway = gateway
        )
        connectSuccessfully(transport, gateway, mtuBytes = 23)

        val payload = ByteArray(55) { index -> index.toByte() }
        transport.write(payload, withResponse = false)

        assertEquals(3, gateway.writtenChunks.size)
        assertEquals(20, gateway.writtenChunks[0].size)
        assertEquals(20, gateway.writtenChunks[1].size)
        assertEquals(15, gateway.writtenChunks[2].size)
        val reassembled = gateway.writtenChunks.fold(ByteArray(0)) { acc, chunk -> acc + chunk }
        assertArrayEquals(payload, reassembled)
        assertEquals(listOf(false, false, false), gateway.writeWithResponseFlags)
    }

    @Test
    fun `given negotiated mtu 512 when written then chunks by 509 bytes`() = runTest {
        val gateway = FakeBleGattGateway(negotiatedMtuBytes = 512, autoCompleteWrites = true)
        val transport = BleGattPrinterTransport(
            deviceAddress = "AA:BB:CC:DD:EE:FF",
            gateway = gateway
        )
        connectSuccessfully(transport, gateway, mtuBytes = 512)

        val payload = ByteArray(600) { index -> (index and 0xFF).toByte() }
        transport.write(payload, withResponse = true)

        assertEquals(2, gateway.writtenChunks.size)
        assertEquals(509, gateway.writtenChunks[0].size)
        assertEquals(91, gateway.writtenChunks[1].size)
        assertEquals(listOf(true, true), gateway.writeWithResponseFlags)
    }

    @Test
    fun `given device without niimbot gatt service when connected then throws BleServiceNotFound and closes gatt`() =
        runTest {
            val gateway = FakeBleGattGateway()
            val transport = BleGattPrinterTransport(
                deviceAddress = "11:22:33:44:55:66",
                gateway = gateway
            )

            val connectResult = async { runCatching { transport.connect() } }
            runCurrent()
            gateway.simulateConnected()
            runCurrent()
            gateway.simulateServicesDiscovered(hasTargetService = false, hasTargetCharacteristic = false)
            runCurrent()

            val exception = connectResult.await().exceptionOrNull()
            assertTrue(exception is PrinterTransportException.BleServiceNotFound)
            assertEquals(TransportState.ERROR, transport.connectionState.value)
            assertEquals(1, gateway.disconnectCallCount)
            assertEquals(1, gateway.closeCallCount)
        }

    @Test
    fun `given write ack never arrives when writing then throws Timeout`() = runTest {
        val gateway = FakeBleGattGateway(autoCompleteWrites = false)
        val transport = BleGattPrinterTransport(
            deviceAddress = "AA:BB:CC:DD:EE:FF",
            gateway = gateway,
            operationTimeoutMs = 50L
        )
        connectSuccessfully(transport, gateway, mtuBytes = 23)

        val result = runCatching { transport.write(byteArrayOf(0x01, 0x02, 0x03)) }

        assertTrue(result.exceptionOrNull() is PrinterTransportException.Timeout)
    }

    @Test
    fun `given incoming notification when disconnected then copies bytes and terminates incoming flow`() = runTest {
        val gateway = FakeBleGattGateway()
        val transport = BleGattPrinterTransport(
            deviceAddress = "AA:BB:CC:DD:EE:FF",
            gateway = gateway
        )
        connectSuccessfully(transport, gateway, mtuBytes = 247)

        val collected = mutableListOf<ByteArray>()
        val collectorJob = launch {
            transport.incomingBytes.toList(collected)
        }
        runCurrent()

        val sourceBuffer = byteArrayOf(0x55, 0x55, 0xC2.toByte())
        gateway.simulateNotification(sourceBuffer)
        sourceBuffer[0] = 0x00 // Simulate Android reusing internal BLE buffer.
        runCurrent()

        transport.disconnect()
        runCurrent()
        collectorJob.join()

        assertEquals(1, collected.size)
        assertArrayEquals(byteArrayOf(0x55, 0x55, 0xC2.toByte()), collected[0])
        assertEquals(TransportState.DISCONNECTED, transport.connectionState.value)
        assertEquals(1, gateway.disconnectCallCount)
        assertEquals(1, gateway.closeCallCount)
    }

    @Test
    fun `given pending write when disconnect called then disconnects idempotently and closes gatt once`() = runTest {
        val gateway = FakeBleGattGateway(autoCompleteWrites = false)
        val transport = BleGattPrinterTransport(
            deviceAddress = "AA:BB:CC:DD:EE:FF",
            gateway = gateway
        )
        connectSuccessfully(transport, gateway, mtuBytes = 23)

        val writeResult = async { runCatching { transport.write(ByteArray(10) { 1 }) } }
        runCurrent()
        transport.disconnect()
        transport.disconnect()
        runCurrent()

        assertTrue(writeResult.await().isFailure)
        assertEquals(1, gateway.closeCallCount)
    }

    @Test
    fun `given requestMtu returns false when connected then still enables notifications with default mtu 23`() =
        runTest {
            val gateway = FakeBleGattGateway(requestMtuAccepted = false)
            val transport = BleGattPrinterTransport(
                deviceAddress = "AA:BB:CC:DD:EE:FF",
                gateway = gateway
            )

            val connectJob = launch { transport.connect() }
            runCurrent()
            gateway.simulateConnected()
            runCurrent()
            gateway.simulateServicesDiscovered(hasTargetService = true, hasTargetCharacteristic = true)
            runCurrent()
            gateway.simulateDescriptorWritten(status = BleGattStatus.SUCCESS)
            runCurrent()

            connectJob.join()
            assertEquals(TransportState.CONNECTED, transport.connectionState.value)
            assertEquals(23, transport.negotiatedMtuBytes)
        }

    @Test
    fun `given connect throws permission error synchronously when connected then sets error and closes gatt`() =
        runTest {
            val gateway = FakeBleGattGateway(
                connectFailure = PrinterTransportException.PermissionRequired("BLUETOOTH_CONNECT")
            )
            val transport = BleGattPrinterTransport(
                deviceAddress = "AA:BB:CC:DD:EE:FF",
                gateway = gateway
            )

            val result = runCatching { transport.connect() }

            assertTrue(result.exceptionOrNull() is PrinterTransportException.PermissionRequired)
            assertEquals(TransportState.ERROR, transport.connectionState.value)
            assertEquals(1, gateway.closeCallCount)
        }

    @Test
    fun `given mtu change fails when connecting then keeps default mtu 23 and enables notifications`() = runTest {
        val gateway = FakeBleGattGateway(negotiatedMtuBytes = 247)
        val transport = BleGattPrinterTransport(deviceAddress = "AA:BB:CC:DD:EE:FF", gateway = gateway)

        val connectJob = launch { transport.connect() }
        runCurrent()
        gateway.simulateConnected()
        runCurrent()
        gateway.simulateServicesDiscovered(hasTargetService = true, hasTargetCharacteristic = true)
        runCurrent()
        gateway.simulateMtuChanged(mtuBytes = 247, status = 133)
        runCurrent()
        gateway.simulateDescriptorWritten(status = BleGattStatus.SUCCESS)
        runCurrent()

        connectJob.join()
        assertEquals(23, transport.negotiatedMtuBytes)
        assertEquals(1, gateway.enableNotificationsCallCount)
        assertEquals(TransportState.CONNECTED, transport.connectionState.value)
    }

    @Test
    fun `given late mtu change after connected when received then does not re-enable notifications`() = runTest {
        val gateway = FakeBleGattGateway(negotiatedMtuBytes = 247)
        val transport = BleGattPrinterTransport(deviceAddress = "AA:BB:CC:DD:EE:FF", gateway = gateway)
        connectSuccessfully(transport, gateway, mtuBytes = 247)

        gateway.simulateMtuChanged(mtuBytes = 512, status = BleGattStatus.SUCCESS)

        assertEquals(1, gateway.enableNotificationsCallCount)
        assertEquals(512, transport.negotiatedMtuBytes)
    }

    @Test
    fun `given descriptor write fails when connecting then throws IoFailure and closes gatt`() = runTest {
        val gateway = FakeBleGattGateway()
        val transport = BleGattPrinterTransport(deviceAddress = "AA:BB:CC:DD:EE:FF", gateway = gateway)

        val connectResult = async { runCatching { transport.connect() } }
        runCurrent()
        gateway.simulateConnected()
        runCurrent()
        gateway.simulateServicesDiscovered(hasTargetService = true, hasTargetCharacteristic = true)
        runCurrent()
        gateway.simulateMtuChanged(mtuBytes = 247, status = BleGattStatus.SUCCESS)
        runCurrent()
        gateway.simulateDescriptorWritten(status = 133)
        runCurrent()

        assertTrue(connectResult.await().exceptionOrNull() is PrinterTransportException.IoFailure)
        assertEquals(TransportState.ERROR, transport.connectionState.value)
        assertEquals(1, gateway.disconnectCallCount)
        assertEquals(1, gateway.closeCallCount)
    }

    @Test
    fun `given characteristic write returns error status when writing then throws IoFailure`() = runTest {
        val gateway = FakeBleGattGateway(writeAckStatus = 133, autoCompleteWrites = true)
        val transport = BleGattPrinterTransport(deviceAddress = "AA:BB:CC:DD:EE:FF", gateway = gateway)
        connectSuccessfully(transport, gateway, mtuBytes = 23)

        val result = runCatching { transport.write(byteArrayOf(0x01, 0x02)) }

        assertTrue(result.exceptionOrNull() is PrinterTransportException.IoFailure)
    }

    @Test
    fun `given disconnect called before connect completes when connect runs then never calls gateway connect`() =
        runTest {
            val gateway = FakeBleGattGateway()
            val transport = BleGattPrinterTransport(deviceAddress = "AA:BB:CC:DD:EE:FF", gateway = gateway)

            transport.disconnect()
            val result = runCatching { transport.connect() }

            assertTrue(result.exceptionOrNull() is PrinterTransportException.DeviceUnavailable)
            assertEquals(0, gateway.connectCallCount)
        }

    @Test
    fun `given mtu callback never arrives when connecting then falls back to default mtu and enables notifications`() =
        runTest {
            val gateway = FakeBleGattGateway(requestMtuAccepted = true)
            val transport = BleGattPrinterTransport(
                deviceAddress = "AA:BB:CC:DD:EE:FF",
                gateway = gateway,
                connectTimeoutMs = 5_000L,
                mtuTimeoutMs = 1_500L
            )

            val connectJob = launch { transport.connect() }
            runCurrent()
            gateway.simulateConnected()
            runCurrent()
            gateway.simulateServicesDiscovered(hasTargetService = true, hasTargetCharacteristic = true)
            runCurrent()
            testScheduler.advanceTimeBy(1_600L)
            runCurrent()
            gateway.simulateDescriptorWritten(status = BleGattStatus.SUCCESS)
            runCurrent()

            connectJob.join()
            assertEquals(TransportState.CONNECTED, transport.connectionState.value)
            assertEquals(NiimbotTransportConstants.DEFAULT_BLE_MTU_BYTES, transport.negotiatedMtuBytes)
            assertEquals(1, gateway.enableNotificationsCallCount)
        }

    private suspend fun kotlinx.coroutines.test.TestScope.connectSuccessfully(
        transport: BleGattPrinterTransport,
        gateway: FakeBleGattGateway,
        mtuBytes: Int
    ) {
        val connectJob = launch { transport.connect() }
        runCurrent()
        gateway.simulateConnected()
        runCurrent()
        gateway.simulateServicesDiscovered(hasTargetService = true, hasTargetCharacteristic = true)
        runCurrent()
        gateway.simulateMtuChanged(mtuBytes = mtuBytes, status = BleGattStatus.SUCCESS)
        runCurrent()
        gateway.simulateDescriptorWritten(status = BleGattStatus.SUCCESS)
        runCurrent()
        connectJob.join()
    }

    private class FakeBleGattGateway(
        private val negotiatedMtuBytes: Int = 23,
        private val requestMtuAccepted: Boolean = true,
        private val autoCompleteWrites: Boolean = false,
        private val writeAckStatus: Int = BleGattStatus.SUCCESS,
        private val connectFailure: Exception? = null
    ) : BleGattGateway {
        private var callbacks: BleGattCallbacks? = null
        var discoveredServiceUuid: UUID? = null
        var enabledCharacteristicUuid: UUID? = null
        var writtenDescriptorUuid: UUID? = null
        var requestedMtuBytes: Int? = null
        var connectCallCount: Int = 0
        var enableNotificationsCallCount: Int = 0
        var disconnectCallCount: Int = 0
        var closeCallCount: Int = 0
        val writtenChunks = mutableListOf<ByteArray>()
        val writeWithResponseFlags = mutableListOf<Boolean>()

        override fun connect(address: String, callbacks: BleGattCallbacks) {
            connectCallCount++
            if (connectFailure != null) throw connectFailure
            this.callbacks = callbacks
        }

        override fun discoverServices(): Boolean = true

        override fun selectNiimbotCharacteristic(serviceUuid: UUID, characteristicUuid: UUID): Boolean {
            discoveredServiceUuid = serviceUuid
            return hasService && hasCharacteristic
        }

        override fun requestMtu(mtuBytes: Int): Boolean {
            requestedMtuBytes = mtuBytes
            return requestMtuAccepted
        }

        override fun enableNotifications(characteristicUuid: UUID, cccdUuid: UUID): Boolean {
            enableNotificationsCallCount++
            enabledCharacteristicUuid = characteristicUuid
            writtenDescriptorUuid = cccdUuid
            return true
        }

        override fun writeCharacteristic(chunk: ByteArray, withResponse: Boolean): Boolean {
            writtenChunks.add(chunk.copyOf())
            writeWithResponseFlags.add(withResponse)
            if (autoCompleteWrites) {
                callbacks?.onCharacteristicWrite(writeAckStatus)
            }
            return true
        }

        override fun disconnect() {
            disconnectCallCount++
        }

        override fun close() {
            closeCallCount++
        }

        private var hasService: Boolean = true
        private var hasCharacteristic: Boolean = true

        fun simulateConnected() {
            callbacks?.onConnectionStateChange(BleGattStatus.SUCCESS, isConnected = true)
        }

        fun simulateServicesDiscovered(hasTargetService: Boolean, hasTargetCharacteristic: Boolean) {
            hasService = hasTargetService
            hasCharacteristic = hasTargetCharacteristic
            callbacks?.onServicesDiscovered(BleGattStatus.SUCCESS)
        }

        fun simulateMtuChanged(mtuBytes: Int, status: Int) {
            callbacks?.onMtuChanged(mtuBytes.takeIf { it > 0 } ?: negotiatedMtuBytes, status)
        }

        fun simulateDescriptorWritten(status: Int) {
            callbacks?.onDescriptorWrite(status)
        }

        fun simulateNotification(bytes: ByteArray) {
            callbacks?.onCharacteristicChanged(bytes)
        }
    }
}
