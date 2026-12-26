package com.kk.labelprinter.transport

import com.hoho.android.usbserial.driver.UsbSerialPort
import java.util.UUID

/** Hardware UUIDs, MTU/chunking parameters, baud rate, and timeouts for Niimbot transports. */
object NiimbotTransportConstants {
    val BLE_SERVICE_UUID: UUID = UUID.fromString("e7810a71-73ae-499d-8c15-faa9aef0c3f2")
    val BLE_CHARACTERISTIC_UUID: UUID = UUID.fromString("bef8d6c9-9c21-4c9e-b632-bd58c1009f9f")
    val CCCD_DESCRIPTOR_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    val CLASSIC_SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb")

    const val REQUESTED_BLE_MTU_BYTES: Int = 512
    const val DEFAULT_BLE_MTU_BYTES: Int = 23
    const val ATT_HEADER_OVERHEAD_BYTES: Int = 3
    const val MIN_BLE_CHUNK_BYTES: Int = 20

    const val BLE_CONNECT_TIMEOUT_MS: Long = 5_000L
    const val BLE_MTU_TIMEOUT_MS: Long = 1_500L
    const val BLE_GATT_OPERATION_TIMEOUT_MS: Long = 5_000L

    const val SPP_READ_BUFFER_BYTES: Int = 4_096

    const val NIIMBOT_USB_VENDOR_ID: Int = 0x3513
    const val USB_BAUD_RATE: Int = 115_200
    const val USB_DATA_BITS: Int = 8
    const val USB_STOP_BITS: Int = UsbSerialPort.STOPBITS_1
    const val USB_PARITY: Int = UsbSerialPort.PARITY_NONE
    const val USB_READ_BUFFER_BYTES: Int = 4_096
    const val USB_IO_TIMEOUT_MS: Int = 1_000
    const val USB_EMPTY_READ_BACKOFF_MS: Long = 10L
    const val USB_PERMISSION_TIMEOUT_MS: Long = 30_000L

    const val INCOMING_BUFFER_CAPACITY: Int = 256
    const val CONNECT_ACK_TIMEOUT_MS: Long = 2_500L
    const val PRINTER_INFO_TIMEOUT_MS: Long = 2_000L
    const val RFID_MAX_RETRIES: Int = 1
}

/** Filters Bluetooth and USB device names belonging to Niimbot B1 / B1 Pro printers. */
object PrinterNameFilter {
    private const val B1_PREFIX: String = "B1"
    private const val NIIMBOT_TOKEN: String = "NIIMBOT"

    fun isNiimbotB1Name(name: String?): Boolean {
        val normalized = name?.trim()?.uppercase().orEmpty()
        return normalized.startsWith(B1_PREFIX) || normalized.contains(NIIMBOT_TOKEN)
    }
}
