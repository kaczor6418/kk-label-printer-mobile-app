package com.kk.labelprinter.transport

import com.kk.labelprinter.protocol.TransportState
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.util.UUID
import java.util.concurrent.CountDownLatch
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
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ClassicSppPrinterTransportTest {

    @Test
    fun `given paired b1 device when connected then opens rfcomm with standard spp uuid and streams bytes`() =
        runBlocking {
            val socket = FakeClassicSppSocket()
            val connector = FakeClassicSppConnector(socket)
            val transport = ClassicSppPrinterTransport(
                deviceAddress = "AA:BB:CC:11:22:33",
                connector = connector,
                ioDispatcher = Dispatchers.IO
            )

            transport.connect()
            assertEquals(TransportState.CONNECTED, transport.connectionState.value)
            assertEquals(NiimbotTransportConstants.CLASSIC_SPP_UUID, connector.requestedUuid)
            assertEquals("AA:BB:CC:11:22:33", connector.requestedAddress)

            val receivedDeferred = async(start = CoroutineStart.UNDISPATCHED) {
                withTimeout(2_000L) { transport.incomingBytes.first() }
            }
            val payload = byteArrayOf(0x55, 0x55, 0x1B, 0x01, 0x00, 0x1A, 0xAA.toByte(), 0xAA.toByte())
            socket.emitIncoming(payload)
            val received = receivedDeferred.await()

            transport.write(byteArrayOf(0x03, 0x55, 0x55))
            assertArrayEquals(byteArrayOf(0x03, 0x55, 0x55), socket.writtenBytes())

            transport.disconnect()

            assertEquals(TransportState.DISCONNECTED, transport.connectionState.value)
            assertArrayEquals(payload, received)
            assertTrue(socket.closed)
        }

    @Test
    fun `given socket connect failure when connected then transitions to error and closes nothing leaked`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val connector = FakeClassicSppConnector(socket = null, failure = IOException("Connection refused"))
        val transport = ClassicSppPrinterTransport(
            deviceAddress = "AA:BB:CC:11:22:33",
            connector = connector,
            ioDispatcher = dispatcher
        )

        val result = runCatching { transport.connect() }

        assertTrue(result.exceptionOrNull() is PrinterTransportException.IoFailure)
        assertEquals(TransportState.ERROR, transport.connectionState.value)
    }

    @Test
    fun `given disconnected transport when write invoked then throws DeviceUnavailable`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val connector = FakeClassicSppConnector(FakeClassicSppSocket())
        val transport = ClassicSppPrinterTransport(
            deviceAddress = "AA:BB:CC:11:22:33",
            connector = connector,
            ioDispatcher = dispatcher
        )

        val result = runCatching { transport.write(byteArrayOf(0x01)) }

        assertTrue(result.exceptionOrNull() is PrinterTransportException.DeviceUnavailable)
    }

    @Test
    fun `given connect cancelled during openSocket when openSocket completes then closes socket without leaking`() =
        runBlocking {
            val openStarted = CountDownLatch(1)
            val allowOpenReturn = CountDownLatch(1)
            val socket = FakeClassicSppSocket()
            val connector = FakeClassicSppConnector(
                socket = socket,
                onBeforeOpenReturn = {
                    openStarted.countDown()
                    allowOpenReturn.await(2L, TimeUnit.SECONDS)
                }
            )
            val transport = ClassicSppPrinterTransport(
                deviceAddress = "AA:BB:CC:11:22:33",
                connector = connector,
                ioDispatcher = Dispatchers.IO
            )

            val connectJob = launch(Dispatchers.Default) { transport.connect() }
            assertTrue(openStarted.await(2L, TimeUnit.SECONDS))
            connectJob.cancel()
            allowOpenReturn.countDown()
            connectJob.join()

            assertTrue("Expected opened RFCOMM socket to be closed on cancellation", socket.closed)
            assertEquals(TransportState.DISCONNECTED, transport.connectionState.value)
        }

    @Test
    fun `given stream hits eof when connected then transitions to error and closes socket`() = runBlocking {
        val socket = FakeClassicSppSocket()
        val transport = ClassicSppPrinterTransport(
            deviceAddress = "AA:BB:CC:11:22:33",
            connector = FakeClassicSppConnector(socket),
            ioDispatcher = Dispatchers.IO
        )

        transport.connect()
        socket.closeIncomingSource()
        withTimeout(2_000L) {
            transport.connectionState.first { it == TransportState.ERROR }
        }

        assertTrue(socket.closed)
    }

    @Test
    fun `given write throws IOException when connected then throws IoFailure and closes socket`() = runBlocking {
        val socket = FakeClassicSppSocket(writeFailure = IOException("Broken pipe"))
        val transport = ClassicSppPrinterTransport(
            deviceAddress = "AA:BB:CC:11:22:33",
            connector = FakeClassicSppConnector(socket),
            ioDispatcher = Dispatchers.IO
        )

        transport.connect()
        val result = runCatching { transport.write(byteArrayOf(0x01, 0x02)) }

        assertTrue(result.exceptionOrNull() is PrinterTransportException.IoFailure)
        assertEquals(TransportState.ERROR, transport.connectionState.value)
        assertTrue(socket.closed)
    }

    @Test
    fun `given read throws IOException when connected then transitions to error and closes socket`() = runBlocking {
        val socket = FakeClassicSppSocket(readFailure = IOException("Socket reset"))
        val transport = ClassicSppPrinterTransport(
            deviceAddress = "AA:BB:CC:11:22:33",
            connector = FakeClassicSppConnector(socket),
            ioDispatcher = Dispatchers.IO
        )

        transport.connect()
        withTimeout(2_000L) {
            transport.connectionState.first { it == TransportState.ERROR }
        }

        assertTrue(socket.closed)
    }

    private class FakeClassicSppConnector(
        private val socket: ClassicSppSocket?,
        private val failure: IOException? = null,
        private val onBeforeOpenReturn: () -> Unit = {}
    ) : ClassicSppConnector {
        var requestedAddress: String? = null
        var requestedUuid: UUID? = null

        override suspend fun openSocket(address: String, uuid: UUID): ClassicSppSocket {
            requestedAddress = address
            requestedUuid = uuid
            onBeforeOpenReturn()
            if (failure != null) throw failure
            return requireNotNull(socket)
        }
    }

    private class FakeClassicSppSocket(
        private val readFailure: IOException? = null,
        private val writeFailure: IOException? = null
    ) : ClassicSppSocket {
        private val incomingSource = PipedOutputStream()
        private val incomingPipe = PipedInputStream(incomingSource)
        private val outputBuffer = ByteArrayOutputStream()
        var closed: Boolean = false

        override val inputStream: InputStream = if (readFailure != null) {
            object : InputStream() {
                override fun read(): Int = throw readFailure
            }
        } else {
            incomingPipe
        }
        override val outputStream: OutputStream = if (writeFailure != null) {
            object : OutputStream() {
                override fun write(b: Int) = throw writeFailure
            }
        } else {
            outputBuffer
        }

        fun emitIncoming(bytes: ByteArray) {
            incomingSource.write(bytes)
            incomingSource.flush()
        }

        fun closeIncomingSource() {
            incomingSource.close()
        }

        fun writtenBytes(): ByteArray = outputBuffer.toByteArray()

        override fun close() {
            closed = true
            incomingSource.close()
            incomingPipe.close()
            outputBuffer.close()
        }
    }
}
