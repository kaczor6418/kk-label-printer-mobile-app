package com.kk.labelprinter.transport

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat

private const val TRANSPORT_LOG_TAG: String = "NiimbotTransport"

internal val androidDiagnosticLogger: (String, Throwable) -> Unit = { message, error ->
    Log.w(TRANSPORT_LOG_TAG, message, error)
}

/** Production [PrinterDeviceDiscovery] reading paired Niimbot BT devices and supported USB OTG devices. */
class AndroidPrinterDiscovery(
    context: Context,
    private val usbGateway: UsbSerialGateway,
    private val onDiagnostic: (String, Throwable) -> Unit = androidDiagnosticLogger
) : PrinterDeviceDiscovery {
    private val appContext: Context = context.applicationContext

    override fun listBluetoothDevices(): List<BluetoothPrinterDevice> {
        val adapter = if (hasBluetoothConnectPermission()) {
            appContext.getSystemService(BluetoothManager::class.java)?.adapter
        } else {
            null
        } ?: return emptyList()
        return try {
            @Suppress("MissingPermission")
            adapter.bondedDevices.orEmpty()
                .filter { device -> PrinterNameFilter.isNiimbotB1Name(device.name) }
                .map { device ->
                    BluetoothPrinterDevice(
                        address = device.address,
                        displayName = device.name.orEmpty(),
                        isBonded = true,
                        transportType = mapBluetoothDeviceType(device.type)
                    )
                }
        } catch (exception: SecurityException) {
            onDiagnostic("Bluetooth permission revoked while listing paired devices", exception)
            emptyList()
        }
    }

    override fun listUsbDevices(): List<UsbPrinterDevice> = usbGateway.listSupportedDevices()
        .map { summary ->
            UsbPrinterDevice(
                deviceName = summary.deviceName,
                displayName = summary.productName?.takeIf { it.isNotBlank() }
                    ?: "USB Niimbot (${summary.vendorId.toString(HEX_RADIX)})",
                vendorId = summary.vendorId,
                productId = summary.productId
            )
        }

    private fun hasBluetoothConnectPermission(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    private companion object {
        const val HEX_RADIX: Int = 16

        fun mapBluetoothDeviceType(androidType: Int): BluetoothDeviceTransportType = when (androidType) {
            BluetoothDevice.DEVICE_TYPE_CLASSIC -> BluetoothDeviceTransportType.CLASSIC
            BluetoothDevice.DEVICE_TYPE_LE -> BluetoothDeviceTransportType.LE
            BluetoothDevice.DEVICE_TYPE_DUAL -> BluetoothDeviceTransportType.DUAL
            else -> BluetoothDeviceTransportType.UNKNOWN
        }
    }
}

/** Production [PrinterTransportFactory] creating Android BLE GATT, Classic SPP, and USB Serial transports. */
class AndroidPrinterTransportFactory(
    context: Context,
    private val usbGateway: UsbSerialGateway,
    private val onDiagnostic: (String, Throwable) -> Unit = androidDiagnosticLogger
) : PrinterTransportFactory {
    private val appContext: Context = context.applicationContext

    override fun createBleTransport(device: BluetoothPrinterDevice): ConnectablePrinterTransport =
        BleGattPrinterTransport(
            deviceAddress = device.address,
            gateway = AndroidBleGattGateway(appContext, onDiagnostic),
            onDiagnostic = onDiagnostic
        )

    override fun createClassicSppTransport(device: BluetoothPrinterDevice): ConnectablePrinterTransport =
        ClassicSppPrinterTransport(
            deviceAddress = device.address,
            connector = AndroidClassicSppConnector(appContext, onDiagnostic),
            onDiagnostic = onDiagnostic
        )

    override fun createUsbTransport(device: UsbPrinterDevice): ConnectablePrinterTransport = UsbSerialPrinterTransport(
        deviceName = device.deviceName,
        gateway = usbGateway,
        onDiagnostic = onDiagnostic
    )
}
