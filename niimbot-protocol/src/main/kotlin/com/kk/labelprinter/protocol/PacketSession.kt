package com.kk.labelprinter.protocol

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val INCOMING_PACKET_BUFFER_CAPACITY: Int = 64

/** Streaming frame reader session bound to a single print or cancel operation. */
class PacketSession(
    private val readerJob: Job,
    private val channel: Channel<NiimbotPacket>
) {
    /**
     * Waits up to [timeoutMs] for a packet matching [parser].
     * Returns `null` on timeout; throws [PrintTaskException.Disconnected] if the incoming stream closes.
     */
    suspend fun <T : Any> awaitResponse(timeoutMs: Long, parser: (NiimbotPacket) -> T?): T? =
        withTimeoutOrNull(timeoutMs) {
            var matched: T? = null
            while (matched == null) {
                val result = channel.receiveCatching()
                val packet = result.getOrNull() ?: throw PrintTaskException.Disconnected()
                matched = parser(packet)
            }
            matched
        }

    fun close() {
        readerJob.cancel()
        channel.close()
    }
}

internal fun CoroutineScope.startPacketSession(transport: PrinterTransport): PacketSession {
    val parser = PacketStreamParser()
    val channel = Channel<NiimbotPacket>(capacity = INCOMING_PACKET_BUFFER_CAPACITY)
    // Subscribe synchronously before returning so responses emitted during write() are never dropped.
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
