package com.kk.labelprinter.protocol

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Contract for model-specific Niimbot print tasks (`B1PrintTask` / `B1ProPrintTask`). */
interface NiimbotPrintTask {
    val model: PrinterModel

    fun execute(
        transport: PrinterTransport,
        bitmap: PrintBitmap1Bit,
        config: PrintJobConfig = PrintJobConfig()
    ): Flow<PrintProgress> = flow {
        print(transport = transport, bitmap = bitmap, config = config) { progress -> emit(progress) }
    }

    suspend fun print(
        transport: PrinterTransport,
        bitmap: PrintBitmap1Bit,
        config: PrintJobConfig = PrintJobConfig(),
        onProgress: suspend (PrintProgress) -> Unit = {}
    )

    suspend fun cancelPrint(transport: PrinterTransport): Boolean
}

/**
 * Shared 9-step print state machine for Niimbot B1 (203 DPI, 384 px) and B1 Pro (300 DPI, 567 px).
 *
 * CPU-bound row encoding runs on [computeDispatcher] (`Dispatchers.Default` by default) for Main-Safety.
 * Subclasses differ only in accepted byte-aligned head width and `PrintStart (0x01)` payload framing.
 */
abstract class AbstractB1PrintTask(
    override val model: PrinterModel,
    protected val timing: PrintTaskTiming = PrintTaskTiming(),
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default
) : NiimbotPrintTask {

    /**
     * Byte-aligned maximum bitmap width accepted by this task (384 px / 48 B for B1,
     * 568 px / 71 B for the 567 px B1 Pro printhead, matching `protocol-packets.md`;
     * `PrinterModel.NIIMBOT_B1_PRO.bufferWidthBytes` is 72 B as the rounded buffer upper bound).
     */
    protected val maxAcceptedWidthPx: Int =
        ((model.printheadPixels + PrintBitmap1Bit.BITS_PER_BYTE - 1) / PrintBitmap1Bit.BITS_PER_BYTE) *
            PrintBitmap1Bit.BITS_PER_BYTE

    override suspend fun print(
        transport: PrinterTransport,
        bitmap: PrintBitmap1Bit,
        config: PrintJobConfig,
        onProgress: suspend (PrintProgress) -> Unit
    ) {
        require(bitmap.widthPx <= maxAcceptedWidthPx) {
            "Bitmap width ${bitmap.widthPx} px exceeds ${model.name} limit $maxAcceptedWidthPx px."
        }
        if (transport.connectionState.value != TransportState.CONNECTED) {
            throw PrintTaskException.Disconnected()
        }

        var printStarted = false
        coroutineScope {
            val context = PrintExecutionContext(transport, startPacketSession(transport), onProgress)
            try {
                context.onProgress(PrintProgress.Preparing)
                sendSetupCommands(context, config)
                sendPrintStart(context, config.copies)
                printStarted = true
                sendPageAndRows(context, bitmap, config.copies)
                pollUntilComplete(context, config.copies)
                context.onProgress(PrintProgress.Finishing)
                context.sendAndAwaitAck(
                    packet = PrintControlCommands.printEndPacket(),
                    expectedAck = ResponseCode.PRINT_END_ACK,
                    commandName = "PrintEnd",
                    timeoutMs = timing.commandTimeoutMs
                )
                context.onProgress(PrintProgress.Completed(totalPages = config.copies))
            } catch (cancellation: CancellationException) {
                if (printStarted) {
                    sendBestEffortPrintClear(transport)
                }
                throw cancellation
            } finally {
                context.session.close()
            }
        }
    }

    override suspend fun cancelPrint(transport: PrinterTransport): Boolean {
        if (transport.connectionState.value != TransportState.CONNECTED) {
            return false
        }
        return coroutineScope {
            val session = startPacketSession(transport)
            try {
                transport.write(PrintControlCommands.printClearPacket().toBytes(), withResponse = true)
                session.awaitResponse(timing.commandTimeoutMs) { packet ->
                    PrintProtocolResponses.parseAck(packet, ResponseCode.PRINT_CLEAR_ACK)
                } ?: false
            } catch (_: PrintTaskException.Disconnected) {
                false
            } finally {
                session.close()
            }
        }
    }

    protected abstract suspend fun sendPrintStart(context: PrintExecutionContext, totalPages: Int)

    private suspend fun sendSetupCommands(context: PrintExecutionContext, config: PrintJobConfig) {
        context.sendAndAwaitAck(
            packet = PrintProtocolCommands.setDensityPacket(config.density),
            expectedAck = ResponseCode.SET_DENSITY_ACK,
            commandName = "SetDensity",
            timeoutMs = timing.commandTimeoutMs
        )
        context.sendAndAwaitAck(
            packet = PrintProtocolCommands.setLabelTypePacket(config.labelType),
            expectedAck = ResponseCode.SET_LABEL_TYPE_ACK,
            commandName = "SetLabelType",
            timeoutMs = timing.commandTimeoutMs
        )
    }

    private suspend fun sendPageAndRows(context: PrintExecutionContext, bitmap: PrintBitmap1Bit, copies: Int) {
        val alignedColsPx = bitmap.rowStrideBytes * PrintBitmap1Bit.BITS_PER_BYTE
        context.sendAndAwaitAck(
            packet = PrintControlCommands.pageStartPacket(),
            expectedAck = ResponseCode.PAGE_START_ACK,
            commandName = "PageStart",
            timeoutMs = timing.commandTimeoutMs
        )
        context.sendAndAwaitAck(
            packet = PrintProtocolCommands.setPageSizePacket(
                rows = bitmap.heightPx,
                cols = alignedColsPx,
                copies = copies
            ),
            expectedAck = ResponseCode.SET_DIMENSION_ACK,
            commandName = "SetPageSize",
            timeoutMs = timing.commandTimeoutMs
        )
        streamRows(context, bitmap)
        context.sendAndAwaitAck(
            packet = PrintControlCommands.pageEndPacket(),
            expectedAck = ResponseCode.PAGE_END_ACK,
            commandName = "PageEnd",
            timeoutMs = timing.commandTimeoutMs
        )
    }

    private suspend fun streamRows(context: PrintExecutionContext, bitmap: PrintBitmap1Bit) {
        val rowPackets = withContext(computeDispatcher) {
            BitmapRowEncoder.encode(bitmap = bitmap, maxActiveWidthPx = model.printheadPixels)
        }
        for (packet in rowPackets) {
            currentCoroutineContext().ensureActive()
            context.transport.write(packet.toBytes(), withResponse = false)
            val coveredRows = extractCoveredRowEnd(packet)
            context.onProgress(PrintProgress.SendingRows(sentRows = coveredRows, totalRows = bitmap.heightPx))
        }
    }

    private suspend fun pollUntilComplete(context: PrintExecutionContext, totalPages: Int) {
        var lastPrintedPages = 0
        while (lastPrintedPages < totalPages) {
            lastPrintedPages = awaitPageAdvance(context, lastPrintedPages, totalPages)
        }
    }

    private suspend fun awaitPageAdvance(context: PrintExecutionContext, lastPrintedPages: Int, totalPages: Int): Int {
        val nextPages = withTimeoutOrNull(timing.pageTimeoutMs) {
            var advancedPages: Int? = null
            while (advancedPages == null) {
                currentCoroutineContext().ensureActive()
                context.transport.write(PrintControlCommands.printStatusPacket().toBytes(), withResponse = true)
                val status = context.session.awaitResponse(
                    timeoutMs = timing.commandTimeoutMs,
                    parser = PrintProtocolResponses::parsePrintStatus
                ) ?: throw PrintTaskException.CommandTimeout("PrintStatus", timing.commandTimeoutMs)

                context.onProgress(
                    PrintProgress.Printing(
                        printedPages = status.printedPages,
                        totalPages = totalPages,
                        pagePrintProgressPercent = status.pagePrintProgressPercent,
                        pageFeedProgressPercent = status.pageFeedProgressPercent
                    )
                )
                val singlePageCompletedByProgress = totalPages == 1 &&
                    status.pagePrintProgressPercent >= FULL_PROGRESS_PERCENT &&
                    status.pageFeedProgressPercent >= FULL_PROGRESS_PERCENT
                if (singlePageCompletedByProgress) {
                    advancedPages = totalPages
                } else if (status.printedPages > lastPrintedPages || status.printedPages >= totalPages) {
                    advancedPages = status.printedPages
                } else {
                    delay(timing.statusPollIntervalMs)
                }
            }
            advancedPages
        }
        return nextPages ?: throw PrintTaskException.PrintTimeout(lastPrintedPages, totalPages, timing.pageTimeoutMs)
    }

    private suspend fun sendBestEffortPrintClear(transport: PrinterTransport) {
        if (transport.connectionState.value != TransportState.CONNECTED) return
        withContext(NonCancellable) {
            try {
                withTimeoutOrNull(timing.commandTimeoutMs) {
                    transport.write(PrintControlCommands.printClearPacket().toBytes(), withResponse = true)
                }
            } catch (_: IOException) {
                // Best-effort clear must not mask the caller's CancellationException when socket died.
            } catch (_: IllegalStateException) {
                // Best-effort clear must not mask the caller's CancellationException when transport closed.
            }
        }
    }

    protected class PrintExecutionContext(
        val transport: PrinterTransport,
        val session: PacketSession,
        val onProgress: suspend (PrintProgress) -> Unit
    ) {
        suspend fun sendAndAwaitAck(packet: NiimbotPacket, expectedAck: Byte, commandName: String, timeoutMs: Long) {
            transport.write(packet.toBytes(), withResponse = true)
            val accepted = session.awaitResponse(timeoutMs) { response ->
                PrintProtocolResponses.parseAck(response, expectedAck)
            } ?: throw PrintTaskException.CommandTimeout(commandName, timeoutMs)
            if (!accepted) {
                throw PrintTaskException.CommandRejected(commandName)
            }
        }
    }
}

/** Print task for Niimbot B1 (203 DPI, 384 px printhead, 7-byte `PrintStart`). */
class B1PrintTask(
    timing: PrintTaskTiming = PrintTaskTiming(),
    computeDispatcher: CoroutineDispatcher = Dispatchers.Default
) : AbstractB1PrintTask(PrinterModel.NIIMBOT_B1, timing, computeDispatcher) {

    override suspend fun sendPrintStart(context: PrintExecutionContext, totalPages: Int) {
        context.sendAndAwaitAck(
            packet = PrintProtocolCommands.printStartB1Packet(totalPages),
            expectedAck = ResponseCode.PRINT_START_ACK,
            commandName = "PrintStart",
            timeoutMs = timing.commandTimeoutMs
        )
    }
}

/** Print task for Niimbot B1 Pro (300 DPI, 567 px printhead, 9-byte v5 `PrintStart` with 7-byte fallback). */
class B1ProPrintTask(
    timing: PrintTaskTiming = PrintTaskTiming(),
    computeDispatcher: CoroutineDispatcher = Dispatchers.Default
) : AbstractB1PrintTask(PrinterModel.NIIMBOT_B1_PRO, timing, computeDispatcher) {

    override suspend fun sendPrintStart(context: PrintExecutionContext, totalPages: Int) {
        // WORKAROUND(B1 Pro firmware): Starsze wersje firmware B1 Pro nie wysyłają ACK na 9-bajtowy
        // pakiet PrintStart v5; fallback do 7-bajtowego PrintStart zapewnia kompatybilność.
        try {
            context.sendAndAwaitAck(
                packet = PrintProtocolCommands.printStartB1ProPacket(totalPages),
                expectedAck = ResponseCode.PRINT_START_ACK,
                commandName = "PrintStart(v5)",
                timeoutMs = timing.commandTimeoutMs
            )
        } catch (_: PrintTaskException.CommandTimeout) {
            context.sendAndAwaitAck(
                packet = PrintProtocolCommands.printStartB1Packet(totalPages),
                expectedAck = ResponseCode.PRINT_START_ACK,
                commandName = "PrintStart(legacy)",
                timeoutMs = timing.commandTimeoutMs
            )
        }
    }
}

private const val FULL_PROGRESS_PERCENT: Int = 100
private const val EMPTY_ROW_REPEAT_INDEX: Int = 2
private const val RASTER_ROW_REPEAT_INDEX: Int = 5

private fun extractCoveredRowEnd(packet: NiimbotPacket): Int {
    val data = packet.data
    val startRow = readUnsignedShortBigEndian(data, offset = 0)
    val repeatIndex = if (packet.command == RequestCode.PRINT_EMPTY_ROW) {
        EMPTY_ROW_REPEAT_INDEX
    } else {
        RASTER_ROW_REPEAT_INDEX
    }
    val repeatCount = data[repeatIndex].toInt() and ProtocolConstants.UNSIGNED_BYTE_MASK
    return startRow + repeatCount
}
