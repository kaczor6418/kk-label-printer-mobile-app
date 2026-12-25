package com.kk.labelprinter.transport

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.hoho.android.usbserial.driver.CdcAcmSerialDriver
import com.hoho.android.usbserial.driver.UsbSerialDriver
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/** Android `UsbManager` + `usb-serial-for-android` implementation of [UsbSerialGateway]. */
class AndroidUsbSerialGateway(
    context: Context,
    private val onDiagnostic: (String, Throwable) -> Unit = androidDiagnosticLogger
) : UsbSerialGateway {
    private val appContext: Context = context.applicationContext

    private val usbManager: UsbManager?
        get() = appContext.getSystemService(UsbManager::class.java)

    override fun listSupportedDevices(): List<UsbDeviceSummary> {
        val manager = usbManager ?: return emptyList()
        return manager.deviceList.values
            .map { device -> device.toSummary() }
            .filter(UsbDeviceFilter::isSupportedPrinter)
    }

    override fun hasPermission(deviceName: String): Boolean = usbManager?.let { manager ->
        manager.deviceList[deviceName]?.let(manager::hasPermission)
    } ?: false

    override suspend fun requestPermission(deviceName: String, timeoutMs: Long): Boolean {
        val manager = usbManager
        val device = manager?.deviceList?.get(deviceName)
        return when {
            manager == null || device == null -> false
            manager.hasPermission(device) -> true
            else -> awaitPermissionBroadcast(manager, device, deviceName, timeoutMs)
        }
    }

    private suspend fun awaitPermissionBroadcast(
        manager: UsbManager,
        device: UsbDevice,
        deviceName: String,
        timeoutMs: Long
    ): Boolean {
        val grantedDeferred = CompletableDeferred<Boolean>()
        val action = "${appContext.packageName}.USB_PERMISSION"
        val receiver = createPermissionReceiver(action, deviceName, grantedDeferred)
        ContextCompat.registerReceiver(
            appContext,
            receiver,
            IntentFilter(action),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        return try {
            val intent = Intent(action).setPackage(appContext.packageName)
            val pendingIntent = PendingIntent.getBroadcast(appContext, 0, intent, permissionPendingIntentFlags())
            manager.requestPermission(device, pendingIntent)
            withTimeoutOrNull(timeoutMs) { grantedDeferred.await() } ?: false
        } finally {
            appContext.unregisterReceiver(receiver)
        }
    }

    override fun openPort(deviceName: String): UsbSerialConnection {
        val manager = usbManager
            ?: throw PrinterTransportException.DeviceUnavailable("UsbManager unavailable.")
        val device = manager.deviceList[deviceName]
            ?: throw PrinterTransportException.DeviceUnavailable("USB device $deviceName is no longer attached.")
        val driver = probeDriver(device)
            ?: throw PrinterTransportException.DeviceUnavailable("No serial driver found for $deviceName.")
        val port = driver.ports.firstOrNull()
            ?: throw PrinterTransportException.DeviceUnavailable("No serial ports exposed by $deviceName.")
        val deviceConnection = try {
            manager.openDevice(device)
        } catch (exception: SecurityException) {
            throw PrinterTransportException.PermissionRequired("USB:$deviceName", exception)
        } ?: throw PrinterTransportException.DeviceUnavailable("Failed to open USB device $deviceName.")
        return openSerialPort(deviceName, port, deviceConnection)
    }

    private fun openSerialPort(
        deviceName: String,
        port: UsbSerialPort,
        deviceConnection: UsbDeviceConnection
    ): UsbSerialConnection = try {
        port.open(deviceConnection)
        AndroidUsbSerialConnection(port, deviceConnection, onDiagnostic)
    } catch (exception: IOException) {
        closeQuietly("UsbDeviceConnection", onDiagnostic) { deviceConnection.close() }
        throw PrinterTransportException.IoFailure("Failed to open USB serial port $deviceName.", exception)
    }
}

internal fun shouldUseCdcFallback(vendorId: Int, hasCommInterface: Boolean): Boolean =
    vendorId == NiimbotTransportConstants.NIIMBOT_USB_VENDOR_ID || hasCommInterface

private fun UsbDevice.hasCommInterface(): Boolean {
    for (index in 0 until interfaceCount) {
        if (getInterface(index).interfaceClass == UsbConstants.USB_CLASS_COMM) {
            return true
        }
    }
    return false
}

private fun probeDriver(device: UsbDevice): UsbSerialDriver? {
    val defaultDriver = UsbSerialProber.getDefaultProber().probeDevice(device)
    if (defaultDriver != null) return defaultDriver
    // WORKAROUND(usb-serial-for-android): Niimbot VID 0x3513 and generic CDC-ACM printers with
    // USB_CLASS_COMM interfaces outside the static 3.8.0 probe table need an explicit fallback.
    return if (shouldUseCdcFallback(vendorId = device.vendorId, hasCommInterface = device.hasCommInterface())) {
        CdcAcmSerialDriver(device)
    } else {
        null
    }
}

private fun UsbDevice.toSummary(): UsbDeviceSummary = UsbDeviceSummary(
    deviceName = deviceName,
    vendorId = vendorId,
    productId = productId,
    productName = productName,
    isCdcAcm = hasCommInterface() || UsbSerialProber.getDefaultProber().probeDevice(this) is CdcAcmSerialDriver
)

private fun createPermissionReceiver(
    action: String,
    targetDeviceName: String,
    grantedDeferred: CompletableDeferred<Boolean>
): BroadcastReceiver = object : BroadcastReceiver() {
    override fun onReceive(recvContext: Context, intent: Intent) {
        if (intent.action != action) return
        val device = extractUsbDevice(intent)
        if (device?.deviceName == targetDeviceName) {
            grantedDeferred.complete(intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false))
        }
    }
}

private fun extractUsbDevice(intent: Intent): UsbDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
} else {
    @Suppress("DEPRECATION")
    intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
}

private fun permissionPendingIntentFlags(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
} else {
    PendingIntent.FLAG_UPDATE_CURRENT
}

private class AndroidUsbSerialConnection(
    private val port: UsbSerialPort,
    private val deviceConnection: UsbDeviceConnection,
    private val onDiagnostic: (String, Throwable) -> Unit
) : UsbSerialConnection {
    override fun setParameters(baudRate: Int, dataBits: Int, stopBits: Int, parity: Int) {
        port.setParameters(baudRate, dataBits, stopBits, parity)
    }

    override fun read(dest: ByteArray, timeoutMs: Int): Int = port.read(dest, timeoutMs)

    override fun write(src: ByteArray, timeoutMs: Int) {
        port.write(src, timeoutMs)
    }

    override fun close() {
        closeQuietly("UsbSerialPort", onDiagnostic) { port.close() }
        closeQuietly("UsbDeviceConnection", onDiagnostic) { deviceConnection.close() }
    }
}
