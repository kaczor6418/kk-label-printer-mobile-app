package com.kk.labelprinter.protocol

/** Supported Niimbot printer hardware profiles (Section 3.1). */
enum class PrinterModel(
    val dpi: Int,
    val printheadPixels: Int,
    val bufferWidthBytes: Int,
    val maxPrintWidthMm: Int
) {
    NIIMBOT_B1(
        dpi = 203,
        printheadPixels = 384,
        bufferWidthBytes = 48,
        maxPrintWidthMm = 48
    ),
    NIIMBOT_B1_PRO(
        dpi = 300,
        printheadPixels = 567,
        bufferWidthBytes = 72,
        maxPrintWidthMm = 48
    )
    ;

    val pixelsPerMm: Double
        get() = dpi / MM_PER_INCH

    companion object {
        private const val MM_PER_INCH: Double = 25.4
    }
}

/** Identifies whether a connected printer is a standard B1 (203 DPI) or B1 Pro (300 DPI). */
object PrinterModelDetector {
    /** niimbluelib model IDs: B1 = 4096 (0x1000), B1 Pro = 4097 (0x1001). */
    const val B1_DEVICE_TYPE_CODE: Int = 4_096
    const val B1_PRO_DEVICE_TYPE_CODE: Int = 4_097

    private val B1_PRO_NAME_TOKENS: List<String> = listOf("B1 PRO", "B1_PRO", "B1PRO")

    fun identify(deviceName: String?, deviceTypeCode: Int? = null): PrinterModel {
        val normalizedName = deviceName?.trim()?.uppercase().orEmpty()
        val isProName = B1_PRO_NAME_TOKENS.any { token -> normalizedName.contains(token) }
        val isProCode = deviceTypeCode == B1_PRO_DEVICE_TYPE_CODE
        return if (isProName || isProCode) {
            PrinterModel.NIIMBOT_B1_PRO
        } else {
            PrinterModel.NIIMBOT_B1
        }
    }
}
