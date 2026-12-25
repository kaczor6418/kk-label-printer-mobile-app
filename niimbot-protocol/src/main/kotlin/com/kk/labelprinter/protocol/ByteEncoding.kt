package com.kk.labelprinter.protocol

/** Shared primitive byte-encoding helpers for Niimbot frames (zero allocations). */
internal fun writeUnsignedShortBigEndian(target: ByteArray, offset: Int, value: Int) {
    target[offset] = ((value ushr ProtocolConstants.BYTE_SHIFT_BITS) and ProtocolConstants.UNSIGNED_BYTE_MASK)
        .toByte()
    target[offset + 1] = (value and ProtocolConstants.UNSIGNED_BYTE_MASK).toByte()
}

internal fun readUnsignedShortBigEndian(source: ByteArray, offset: Int): Int {
    val highByte = source[offset].toInt() and ProtocolConstants.UNSIGNED_BYTE_MASK
    val lowByte = source[offset + 1].toInt() and ProtocolConstants.UNSIGNED_BYTE_MASK
    return (highByte shl ProtocolConstants.BYTE_SHIFT_BITS) or lowByte
}
