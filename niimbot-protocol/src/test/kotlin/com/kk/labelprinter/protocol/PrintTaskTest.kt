package com.kk.labelprinter.protocol

import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PrintTaskTest {

    @Test
    fun `given B1 bitmap and 2 copies when printed then executes full command sequence and emits progress`() = runTest {
        val transport = FakePrinterTransport(
            FakePrinterBehavior(statusPollsPerPage = 2, fragmentResponseChunkSizeBytes = 3)
        )
        val bitmap = PrintBitmap1Bit(
            widthPx = 384,
            heightPx = 3,
            packedRows = arrayOf(
                ByteArray(48),
                ByteArray(48).apply { this[0] = 0x80.toByte() },
                ByteArray(48) { 0xFF.toByte() }
            )
        )
        val progressEvents = mutableListOf<PrintProgress>()
        val timing = PrintTaskTiming(commandTimeoutMs = 1_000L, statusPollIntervalMs = 200L, pageTimeoutMs = 15_000L)

        B1PrintTask(timing).print(
            transport = transport,
            bitmap = bitmap,
            config = PrintJobConfig(copies = 2, density = 4, labelType = LabelPaperType.GAP),
            onProgress = { progressEvents.add(it) }
        )

        assertFullB1Sequence(transport.sentPackets)
        assertEquals(PrintProgress.Preparing, progressEvents.first())
        assertEquals(PrintProgress.Completed(totalPages = 2), progressEvents.last())
        assertTrue(progressEvents.any { it is PrintProgress.SendingRows && it.sentRows == 3 && it.totalRows == 3 })
        assertTrue(progressEvents.any { it is PrintProgress.Printing && it.printedPages == 1 && it.totalPages == 2 })
        assertTrue(progressEvents.any { it is PrintProgress.Printing && it.printedPages == 2 && it.totalPages == 2 })
    }

    @Test
    fun `given B1 Pro 567px bitmap when printed then sends 9-byte printStart and cols 568`() = runTest {
        val transport = FakePrinterTransport(
            FakePrinterBehavior(printerModel = PrinterModel.NIIMBOT_B1_PRO, statusPollsPerPage = 1)
        )
        val bitmap = PrintBitmap1Bit(
            widthPx = 567,
            heightPx = 2,
            packedRows = Array(2) { ByteArray(71) { 0xFF.toByte() } }
        )

        B1ProPrintTask().print(
            transport = transport,
            bitmap = bitmap,
            config = PrintJobConfig(copies = 1, density = 3, labelType = LabelPaperType.BLACK_MARK)
        )

        val printStart = transport.sentPackets.first { it.command == RequestCode.PRINT_START }
        val setDimension = transport.sentPackets.first { it.command == RequestCode.SET_DIMENSION }
        val rasterRow = transport.sentPackets.first { it.command == RequestCode.PRINT_BITMAP_ROW }

        assertEquals(9, printStart.data.size)
        assertArrayEquals(byteArrayOf(0x00, 0x02, 0x02, 0x38, 0x00, 0x01), setDimension.data)
        assertEquals(0xFE.toByte(), rasterRow.data.last())
    }

    @Test
    fun `given B1 Pro firmware ignoring 9-byte start when printed then falls back to 7-byte printStart`() = runTest {
        val transport = FakePrinterTransport(
            FakePrinterBehavior(
                printerModel = PrinterModel.NIIMBOT_B1_PRO,
                ignoreB1ProStartV5 = true,
                statusPollsPerPage = 1
            )
        )
        val bitmap = PrintBitmap1Bit(widthPx = 567, heightPx = 1, packedRows = arrayOf(ByteArray(71)))
        val task = B1ProPrintTask(timing = PrintTaskTiming(commandTimeoutMs = 500L))

        task.print(transport = transport, bitmap = bitmap, config = PrintJobConfig(copies = 1))

        val printStarts = transport.sentPackets.filter { it.command == RequestCode.PRINT_START }
        assertEquals(2, printStarts.size)
        assertEquals(9, printStarts[0].data.size)
        assertEquals(7, printStarts[1].data.size)
    }

    @Test
    fun `given bitmap wider than B1 printhead when printed then throws IllegalArgumentException`() = runTest {
        val transport = FakePrinterTransport()
        val oversized = PrintBitmap1Bit(widthPx = 385, heightPx = 1, packedRows = arrayOf(ByteArray(49)))
        var caught = false

        try {
            B1PrintTask().print(transport = transport, bitmap = oversized, config = PrintJobConfig())
        } catch (_: IllegalArgumentException) {
            caught = true
        }

        assertTrue(caught)
        assertTrue(transport.sentPackets.isEmpty())
    }

    @Test
    fun `given bitmap wider than B1 Pro byte-aligned head when printed then throws IllegalArgumentException`() =
        runTest {
            val transport = FakePrinterTransport(
                FakePrinterBehavior(printerModel = PrinterModel.NIIMBOT_B1_PRO)
            )
            val oversized = PrintBitmap1Bit(widthPx = 569, heightPx = 1, packedRows = arrayOf(ByteArray(72)))
            var caught = false

            try {
                B1ProPrintTask().print(transport = transport, bitmap = oversized, config = PrintJobConfig())
            } catch (_: IllegalArgumentException) {
                caught = true
            }

            assertTrue(caught)
        }

    @Test
    fun `given printer rejects setDensity when printed then throws CommandRejected`() = runTest {
        val transport = FakePrinterTransport(FakePrinterBehavior(rejectDensity = true))
        val bitmap = PrintBitmap1Bit(widthPx = 384, heightPx = 1, packedRows = arrayOf(ByteArray(48)))
        var rejected = false

        try {
            B1PrintTask().print(transport = transport, bitmap = bitmap, config = PrintJobConfig(density = 5))
        } catch (_: PrintTaskException.CommandRejected) {
            rejected = true
        }

        assertTrue(rejected)
    }

    @Test
    fun `given print status stalls for 15s on a page when printed then throws PrintTimeout`() = runTest {
        val transport = FakePrinterTransport(FakePrinterBehavior(stallStatusAtPrintedPages = 0))
        val bitmap = PrintBitmap1Bit(widthPx = 384, heightPx = 1, packedRows = arrayOf(ByteArray(48)))
        var timedOut: PrintTaskException.PrintTimeout? = null

        try {
            B1PrintTask().print(transport = transport, bitmap = bitmap, config = PrintJobConfig(copies = 1))
        } catch (expected: PrintTaskException.PrintTimeout) {
            timedOut = expected
        }

        assertEquals(0, timedOut?.printedPages)
        assertEquals(1, timedOut?.totalPages)
        assertEquals(15_000L, timedOut?.timeoutMs)
    }

    @Test
    fun `given disconnected transport when printed then throws Disconnected`() = runTest {
        val transport = FakePrinterTransport()
        transport.setConnectionState(TransportState.DISCONNECTED)
        val bitmap = PrintBitmap1Bit(widthPx = 384, heightPx = 1, packedRows = arrayOf(ByteArray(48)))
        var disconnected = false

        try {
            B1PrintTask().print(transport = transport, bitmap = bitmap, config = PrintJobConfig())
        } catch (_: PrintTaskException.Disconnected) {
            disconnected = true
        }

        assertTrue(disconnected)
    }

    @Test
    fun `given active print job cancelled during status polling when cancelled then sends PrintClear 0xDA`() = runTest {
        val transport = FakePrinterTransport(FakePrinterBehavior(stallStatusAtPrintedPages = 0))
        val bitmap = PrintBitmap1Bit(widthPx = 384, heightPx = 1, packedRows = arrayOf(ByteArray(48)))
        var cancellationPropagated = false

        val job = launch {
            try {
                B1PrintTask().print(transport = transport, bitmap = bitmap, config = PrintJobConfig(copies = 2))
            } catch (cancelled: CancellationException) {
                cancellationPropagated = true
                throw cancelled
            }
        }

        advanceTimeBy(600L)
        runCurrent()
        job.cancel()
        job.join()

        assertTrue(cancellationPropagated)
        assertTrue(transport.sentPackets.any { it.command == RequestCode.PRINT_CLEAR })
    }

    @Test
    fun `given explicit cancelPrint call when printer acks 0xD0 then returns true`() = runTest {
        val transport = FakePrinterTransport()

        val cleared = B1PrintTask().cancelPrint(transport)

        assertTrue(cleared)
        assertEquals(RequestCode.PRINT_CLEAR, transport.sentPackets.single().command)
    }

    @Test
    fun `given cancelPrint call when transport disconnected then returns false`() = runTest {
        val transport = FakePrinterTransport()
        transport.setConnectionState(TransportState.DISCONNECTED)

        val cleared = B1PrintTask().cancelPrint(transport)

        assertFalse(cleared)
    }

    @Test
    fun `given printProgress flow API when collected then emits Preparing through Completed`() = runTest {
        val transport = FakePrinterTransport(FakePrinterBehavior(statusPollsPerPage = 1))
        val bitmap = PrintBitmap1Bit(widthPx = 384, heightPx = 1, packedRows = arrayOf(ByteArray(48)))

        val events = B1PrintTask().execute(transport, bitmap, PrintJobConfig(copies = 1)).toList()

        assertEquals(PrintProgress.Preparing, events.first())
        assertEquals(PrintProgress.Completed(totalPages = 1), events.last())
    }

    @Test
    fun `given custom computeDispatcher when printed then encodes rows on computeDispatcher`() = runTest {
        val dispatched = AtomicBoolean(false)
        val recordingDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                dispatched.set(true)
                block.run()
            }
        }
        val transport = FakePrinterTransport(FakePrinterBehavior(statusPollsPerPage = 1))
        val bitmap = PrintBitmap1Bit(widthPx = 384, heightPx = 2, packedRows = Array(2) { ByteArray(48) })

        B1PrintTask(computeDispatcher = recordingDispatcher).print(transport, bitmap, PrintJobConfig())

        assertTrue(dispatched.get())
    }

    @Test
    fun `given incoming stream closes before ack when printed then fails fast with Disconnected`() = runTest {
        val closingTransport = object : PrinterTransport {
            override val incomingBytes: Flow<ByteArray> = emptyFlow()
            override val connectionState = MutableStateFlow(TransportState.CONNECTED)
            override suspend fun write(bytes: ByteArray, withResponse: Boolean) = Unit
            override suspend fun disconnect() = Unit
        }
        val bitmap = PrintBitmap1Bit(widthPx = 384, heightPx = 1, packedRows = arrayOf(ByteArray(48)))
        var disconnected = false

        try {
            B1PrintTask().print(closingTransport, bitmap, PrintJobConfig())
        } catch (_: PrintTaskException.Disconnected) {
            disconnected = true
        }

        assertTrue(disconnected)
    }

    private fun assertFullB1Sequence(packets: List<NiimbotPacket>) {
        assertEquals(
            listOf(
                RequestCode.SET_DENSITY,
                RequestCode.SET_LABEL_TYPE,
                RequestCode.PRINT_START,
                RequestCode.PAGE_START,
                RequestCode.SET_DIMENSION,
                RequestCode.PRINT_EMPTY_ROW,
                RequestCode.PRINT_BITMAP_ROW_INDEXED,
                RequestCode.PRINT_BITMAP_ROW,
                RequestCode.PAGE_END,
                RequestCode.PRINT_STATUS,
                RequestCode.PRINT_STATUS,
                RequestCode.PRINT_STATUS,
                RequestCode.PRINT_STATUS,
                RequestCode.PRINT_END
            ),
            packets.map { it.command }
        )
        assertEquals(7, packets[2].data.size)
        assertArrayEquals(byteArrayOf(0x00, 0x03, 0x01, 0x80.toByte(), 0x00, 0x02), packets[4].data)
    }
}
