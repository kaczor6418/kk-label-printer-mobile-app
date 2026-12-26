package com.kk.labelprinter.protocol

/** Factory builders for CP-02 Niimbot request packets (`Connect`, `Heartbeat`, `GetInfo`, `RfidInfo`). */
object ProtocolCommands {
    fun connectPacket(): NiimbotPacket = NiimbotPacket(
        command = RequestCode.CONNECT,
        data = byteArrayOf(ProtocolConstants.CONNECT_PAYLOAD_BYTE)
    )

    /** Encodes `Connect (0xC1)` prefixed with the single `0x03` wake byte expected by B1/B1 Pro UART/BLE. */
    fun connectFrameWithWakePrefix(): ByteArray {
        val frame = connectPacket().toBytes()
        val prefixed = ByteArray(frame.size + 1)
        prefixed[0] = ProtocolConstants.CONNECT_PREFIX_BYTE
        frame.copyInto(destination = prefixed, destinationOffset = 1)
        return prefixed
    }

    fun heartbeatPacket(payloadByte: Byte = ProtocolConstants.HEARTBEAT_PAYLOAD_BYTE): NiimbotPacket = NiimbotPacket(
        command = RequestCode.HEARTBEAT,
        data = byteArrayOf(payloadByte)
    )

    fun printerStatusDataPacket(): NiimbotPacket = NiimbotPacket(
        command = RequestCode.PRINTER_STATUS_DATA,
        data = byteArrayOf(ProtocolConstants.PRINTER_STATUS_PAYLOAD_BYTE)
    )

    fun getPrinterInfoPacket(infoType: PrinterInfoType): NiimbotPacket = NiimbotPacket(
        command = RequestCode.GET_INFO,
        data = byteArrayOf(infoType.code)
    )

    fun rfidInfoPacket(): NiimbotPacket = NiimbotPacket(
        command = RequestCode.RFID_INFO,
        data = byteArrayOf(ProtocolConstants.RFID_REQUEST_PAYLOAD_BYTE)
    )
}
