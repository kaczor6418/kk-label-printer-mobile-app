package com.kk.labelprinter.transport

import com.hoho.android.usbserial.driver.UsbSerialPort
import com.kk.labelprinter.protocol.TransportState
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UsbSerialPrinterTransportTest {

    @Test
    fun `given niimbot vid 0x3513 and cdc acm devices when filtered then accepts only valid printers`() {
        val niimbotByVid = UsbDeviceSummary(
            deviceName = "/dev/bus/usb/001/002",
            vendorId = 0x3513,
            productId = 0x0002,
            productName = "Label Printer",
            isCdcAcm = false
        )
        val cdcB1 = UsbDeviceSummary(
            deviceName = "/dev/bus/usb/001/003",
            vendorId = 0x1234,
            productId = 0x5678,
            productName = "Niimbot B1 Pro",
            isCdcAcm = true
        )
        val unrelatedCdc = UsbDeviceSummary(
            deviceName = "/dev/bus/usb/001/004",
            vendorId = 0x1234,
            productId = 0x5679,
            productName = "Arduino Uno",
            isCdcAcm = true
        )
        val nonCdcRandom = UsbDeviceSummary(
            deviceName = "/dev/bus/usb/001/005",
            vendorId = 0x0999,
            productId = 0x0001,
            productName = "B1 Mouse",
            isCdcAcm = false
        )

        assertTrue(UsbDeviceFilter.isSupportedPrinter(niimbotByVid))
        assertTrue(UsbDeviceFilter.isSupportedPrinter(cdcB1))
        assertFalse(UsbDeviceFilter.isSupportedPrinter(unrelatedCdc))
        assertFalse(UsbDeviceFilter.isSupportedPrinter(nonCdcRandom))
    }

    @Test
    fun `given permission missing when granted then opens 115200 8N1 port and transfers bytes`() = runBlocking {
        val connection = FakeUsbSerialConnection()
        val gateway = FakeUsbSerialGateway(
            initialHasPermission = false,
            grantPermissionResult = true,
            connection = connection
        )
        val transport = UsbSerialPrinterTransport(
            deviceName = "/dev/bus/usb/001/002",
            gateway = gateway,
            ioDispatcher = Dispatchers.IO
        )

        transport.connect()
        assertEquals(1, gateway.permissionRequests)
        assertEquals(TransportState.CONNECTED, transport.connectionState.value)
        assertEquals(115_200, connection.baudRate)
        assertEquals(8, connection.dataBits)
        assertEquals(UsbSerialPort.STOPBITS_1, connection.stopBits)
        assertEquals(UsbSerialPort.PARITY_NONE, connection.parity)

        val receivedDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeout(2_000L) { transport.incomingBytes.first() }
        }
        val incoming = byteArrayOf(0x55, 0x55, 0xC2.toByte(), 0x01, 0x01, 0xC2.toByte(), 0xAA.toByte(), 0xAA.toByte())
        connection.enqueueRead(incoming)
        val received = receivedDeferred.await()

        val outgoing = byteArrayOf(0x03, 0x55, 0x55)
        transport.write(outgoing)
        assertArrayEquals(outgoing, connection.writtenPayloads.single())

        transport.disconnect()

        assertEquals(TransportState.DISCONNECTED, transport.connectionState.value)
        assertArrayEquals(incoming, received)
        assertTrue(connection.closed)
    }

    @Test
    fun `given usb permission denied when connected then throws PermissionRequired and never opens port`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val connection = FakeUsbSerialConnection()
        val gateway = FakeUsbSerialGateway(
            initialHasPermission = false,
            grantPermissionResult = false,
            connection = connection
        )
        val transport = UsbSerialPrinterTransport(
            deviceName = "/dev/bus/usb/001/002",
            gateway = gateway,
            ioDispatcher = dispatcher
        )

        val result = runCatching { transport.connect() }

        assertTrue(result.exceptionOrNull() is PrinterTransportException.PermissionRequired)
        assertEquals(0, gateway.openCallCount)
        assertEquals(TransportState.ERROR, transport.connectionState.value)
    }

    @Test
    fun `given setParameters throws IOException when connected then closes port and sets error`() = runTest {
        val connection = FakeUsbSerialConnection(setParametersFailure = IOException("Baud unsupported"))
        val gateway = FakeUsbSerialGateway(
            initialHasPermission = true,
            grantPermissionResult = true,
            connection = connection
        )
        val transport = UsbSerialPrinterTransport(
            deviceName = "/dev/bus/usb/001/002",
            gateway = gateway,
            ioDispatcher = StandardTestDispatcher(testScheduler)
        )

        val result = runCatching { transport.connect() }

        assertTrue(result.exceptionOrNull() is PrinterTransportException.IoFailure)
        assertTrue(connection.closed)
        assertEquals(TransportState.ERROR, transport.connectionState.value)
    }

    @Test
    fun `given setParameters throws UnsupportedOperationException when connected then closes port and sets error`() =
        runTest {
            val connection = FakeUsbSerialConnection(
                setParametersFailure = UnsupportedOperationException("CDC control unsupported")
            )
            val gateway = FakeUsbSerialGateway(
                initialHasPermission = true,
                grantPermissionResult = true,
                connection = connection
            )
            val transport = UsbSerialPrinterTransport(
                deviceName = "/dev/bus/usb/001/002",
                gateway = gateway,
                ioDispatcher = StandardTestDispatcher(testScheduler)
            )

            val result = runCatching { transport.connect() }

            assertTrue(result.exceptionOrNull() is PrinterTransportException.IoFailure)
            assertTrue(connection.closed)
            assertEquals(TransportState.ERROR, transport.connectionState.value)
        }

    @Test
    fun `given connect cancelled during openPort when openPort completes then closes port without leaking`() =
        runBlocking {
            val openStarted = CountDownLatch(1)
            val allowOpenReturn = CountDownLatch(1)
            val connection = FakeUsbSerialConnection()
            val gateway = FakeUsbSerialGateway(
                initialHasPermission = true,
                grantPermissionResult = true,
                connection = connection,
                onBeforeOpenReturn = {
                    openStarted.countDown()
                    allowOpenReturn.await(2L, TimeUnit.SECONDS)
                }
            )
            val transport = UsbSerialPrinterTransport(
                deviceName = "/dev/bus/usb/001/002",
                gateway = gateway,
                ioDispatcher = Dispatchers.IO
            )

            val connectJob = launch(Dispatchers.Default) { transport.connect() }
            assertTrue(openStarted.await(2L, TimeUnit.SECONDS))
            connectJob.cancel()
            allowOpenReturn.countDown()
            connectJob.join()

            assertTrue("Expected opened USB port to be closed on cancellation", connection.closed)
            assertEquals(TransportState.DISCONNECTED, transport.connectionState.value)
        }

    @Test
    fun `given cdc acm fallback predicate when checked then matches vid 0x3513 or comm interface`() {
        assertTrue(shouldUseCdcFallback(vendorId = 0x3513, hasCommInterface = false))
        assertTrue(shouldUseCdcFallback(vendorId = 0x1234, hasCommInterface = true))
        assertFalse(shouldUseCdcFallback(vendorId = 0x1234, hasCommInterface = false))
    }

    @Test
    fun `given disconnected usb transport when write invoked then throws DeviceUnavailable`() = runTest {
        val gateway = FakeUsbSerialGateway(
            initialHasPermission = true,
            grantPermissionResult = true,
            connection = FakeUsbSerialConnection()
        )
        val transport = UsbSerialPrinterTransport(
            deviceName = "/dev/bus/usb/001/002",
            gateway = gateway,
            ioDispatcher = StandardTestDispatcher(testScheduler)
        )

        val result = runCatching { transport.write(byteArrayOf(0x01)) }

        assertTrue(result.exceptionOrNull() is PrinterTransportException.DeviceUnavailable)
    }

    @Test
    fun `given usb write throws IOException when connected then throws IoFailure and closes port`() = runBlocking {
        val connection = FakeUsbSerialConnection(writeFailure = IOException("Cable unplugged"))
        val gateway = FakeUsbSerialGateway(
            initialHasPermission = true,
            grantPermissionResult = true,
            connection = connection
        )
        val transport = UsbSerialPrinterTransport(
            deviceName = "/dev/bus/usb/001/002",
            gateway = gateway,
            ioDispatcher = Dispatchers.IO
        )

        transport.connect()
        val result = runCatching { transport.write(byteArrayOf(0x01, 0x02)) }

        assertTrue(result.exceptionOrNull() is PrinterTransportException.IoFailure)
        assertEquals(TransportState.ERROR, transport.connectionState.value)
        assertTrue(connection.closed)
    }

    @Test
    fun `given usb read throws IOException when connected then transitions to error and closes port`() = runBlocking {
        val connection = FakeUsbSerialConnection(readFailure = IOException("USB transfer error"))
        val gateway = FakeUsbSerialGateway(
            initialHasPermission = true,
            grantPermissionResult = true,
            connection = connection
        )
        val transport = UsbSerialPrinterTransport(
            deviceName = "/dev/bus/usb/001/002",
            gateway = gateway,
            ioDispatcher = Dispatchers.IO
        )

        transport.connect()
        withTimeout(2_000L) {
            transport.connectionState.first { it == TransportState.ERROR }
        }

        assertTrue(connection.closed)
    }

    private class FakeUsbSerialGateway(
        private val initialHasPermission: Boolean,
        private val grantPermissionResult: Boolean,
        private val connection: UsbSerialConnection,
        private val onBeforeOpenReturn: () -> Unit = {}
    ) : UsbSerialGateway {
        var permissionRequests: Int = 0
        var openCallCount: Int = 0

        override fun listSupportedDevices(): List<UsbDeviceSummary> = emptyList()

        override fun hasPermission(deviceName: String): Boolean = initialHasPermission

        override suspend fun requestPermission(deviceName: String, timeoutMs: Long): Boolean {
            permissionRequests++
            return grantPermissionResult
        }

        override fun openPort(deviceName: String): UsbSerialConnection {
            openCallCount++
            onBeforeOpenReturn()
            return connection
        }
    }

    private class FakeUsbSerialConnection(
        private val setParametersFailure: Exception? = null,
        private val readFailure: IOException? = null,
        private val writeFailure: IOException? = null
    ) : UsbSerialConnection {
        private val incomingQueue = LinkedBlockingQueue<ByteArray>()
        val writtenPayloads = mutableListOf<ByteArray>()
        var baudRate: Int = 0
        var dataBits: Int = 0
        var stopBits: Int = 0
        var parity: Int = -1
        var closed: Boolean = false

        fun enqueueRead(bytes: ByteArray) {
            incomingQueue.add(bytes)
        }

        override fun setParameters(baudRate: Int, dataBits: Int, stopBits: Int, parity: Int) {
            if (setParametersFailure != null) throw setParametersFailure
            this.baudRate = baudRate
            this.dataBits = dataBits
            this.stopBits = stopBits
            this.parity = parity
        }

        override fun read(dest: ByteArray, timeoutMs: Int): Int {
            if (readFailure != null) throw readFailure
            val next = incomingQueue.poll(5L, TimeUnit.MILLISECONDS) ?: return 0
            next.copyInto(dest)
            return next.size
        }

        override fun write(src: ByteArray, timeoutMs: Int) {
            if (writeFailure != null) throw writeFailure
            writtenPayloads.add(src.copyOf())
        }

        override fun close() {
            closed = true
        }
    }
}
