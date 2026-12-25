package com.kk.labelprinter.protocol

/** Parameters controlling a single Niimbot label print job. */
data class PrintJobConfig(
    val copies: Int = 1,
    val density: Int = DEFAULT_DENSITY,
    val labelType: LabelPaperType = LabelPaperType.GAP
) {
    init {
        require(copies in PrintProtocolCommands.MIN_UNSIGNED_COUNT..PrintProtocolCommands.MAX_UNSIGNED_SHORT) {
            "copies must be in ${PrintProtocolCommands.MIN_UNSIGNED_COUNT}.." +
                "${PrintProtocolCommands.MAX_UNSIGNED_SHORT}, got $copies."
        }
        require(density in PrintProtocolCommands.MIN_DENSITY..PrintProtocolCommands.MAX_DENSITY) {
            "density must be in ${PrintProtocolCommands.MIN_DENSITY}..${PrintProtocolCommands.MAX_DENSITY}, " +
                "got $density."
        }
    }

    companion object {
        const val DEFAULT_DENSITY: Int = 3
    }
}

/** Timeout and polling configuration for print task execution (unit suffixes required). */
data class PrintTaskTiming(
    val commandTimeoutMs: Long = DEFAULT_COMMAND_TIMEOUT_MS,
    val statusPollIntervalMs: Long = DEFAULT_STATUS_POLL_INTERVAL_MS,
    val pageTimeoutMs: Long = DEFAULT_PAGE_TIMEOUT_MS
) {
    init {
        require(commandTimeoutMs > 0L) { "commandTimeoutMs must be positive, got $commandTimeoutMs." }
        require(statusPollIntervalMs > 0L) { "statusPollIntervalMs must be positive, got $statusPollIntervalMs." }
        require(pageTimeoutMs > 0L) { "pageTimeoutMs must be positive, got $pageTimeoutMs." }
    }

    companion object {
        const val DEFAULT_COMMAND_TIMEOUT_MS: Long = 2_000L
        const val DEFAULT_STATUS_POLL_INTERVAL_MS: Long = 200L
        const val DEFAULT_PAGE_TIMEOUT_MS: Long = 15_000L
    }
}

/** Progress milestones emitted while executing a Niimbot print task. */
sealed interface PrintProgress {
    data object Preparing : PrintProgress

    data class SendingRows(val sentRows: Int, val totalRows: Int) : PrintProgress

    data class Printing(
        val printedPages: Int,
        val totalPages: Int,
        val pagePrintProgressPercent: Int,
        val pageFeedProgressPercent: Int
    ) : PrintProgress

    data object Finishing : PrintProgress

    data class Completed(val totalPages: Int) : PrintProgress
}

/** Typed failures raised by [NiimbotPrintTask] implementations. */
sealed class PrintTaskException(message: String, cause: Throwable? = null) : RuntimeException(message, cause) {
    class Disconnected : PrintTaskException("Printer transport is not connected.")

    class CommandTimeout(val commandName: String, val timeoutMs: Long) :
        PrintTaskException("Timed out after ${timeoutMs}ms waiting for $commandName acknowledgement.")

    class CommandRejected(val commandName: String) :
        PrintTaskException("Printer rejected command $commandName.")

    class PrintTimeout(val printedPages: Int, val totalPages: Int, val timeoutMs: Long) :
        PrintTaskException(
            "Printer stalled at $printedPages/$totalPages pages for ${timeoutMs}ms."
        )
}
