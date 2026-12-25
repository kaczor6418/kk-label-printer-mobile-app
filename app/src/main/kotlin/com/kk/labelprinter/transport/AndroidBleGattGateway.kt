package com.kk.labelprinter.transport

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import java.util.UUID

/** Android `BluetoothGatt` implementation of [BleGattGateway] supporting API 26 through API 35+. */
class AndroidBleGattGateway(
    context: Context,
    private val onDiagnostic: (String, Throwable) -> Unit = androidDiagnosticLogger
) : BleGattGateway {
    private val appContext: Context = context.applicationContext

    @Volatile
    private var bluetoothGatt: BluetoothGatt? = null

    @Volatile
    private var targetCharacteristic: BluetoothGattCharacteristic? = null

    @SuppressLint("MissingPermission")
    override fun connect(address: String, callbacks: BleGattCallbacks) {
        if (!appContext.hasBluetoothConnectPermission()) {
            throw PrinterTransportException.PermissionRequired(Manifest.permission.BLUETOOTH_CONNECT)
        }
        val manager = appContext.getSystemService(BluetoothManager::class.java)
            ?: throw PrinterTransportException.DeviceUnavailable("BluetoothManager unavailable.")
        val adapter = manager.adapter
            ?: throw PrinterTransportException.DeviceUnavailable("Bluetooth adapter unavailable.")
        val device = try {
            adapter.getRemoteDevice(address)
        } catch (exception: IllegalArgumentException) {
            throw PrinterTransportException.DeviceUnavailable("Invalid Bluetooth address $address.", exception)
        }
        bluetoothGatt = try {
            device.connectGatt(
                appContext,
                false,
                createGattCallback(callbacks),
                BluetoothDevice.TRANSPORT_LE
            )
        } catch (exception: SecurityException) {
            throw PrinterTransportException.PermissionRequired(Manifest.permission.BLUETOOTH_CONNECT, exception)
        } ?: throw PrinterTransportException.IoFailure("connectGatt returned null for $address.")
    }

    @SuppressLint("MissingPermission")
    override fun discoverServices(): Boolean = guardSecurity("discoverServices") {
        appContext.hasBluetoothConnectPermission() && (bluetoothGatt?.discoverServices() ?: false)
    }

    override fun selectNiimbotCharacteristic(serviceUuid: UUID, characteristicUuid: UUID): Boolean {
        val characteristic = bluetoothGatt?.getService(serviceUuid)?.getCharacteristic(characteristicUuid)
        targetCharacteristic = characteristic
        return characteristic != null
    }

    @SuppressLint("MissingPermission")
    override fun requestMtu(mtuBytes: Int): Boolean = guardSecurity("requestMtu") {
        appContext.hasBluetoothConnectPermission() && (bluetoothGatt?.requestMtu(mtuBytes) ?: false)
    }

    @SuppressLint("MissingPermission")
    override fun enableNotifications(characteristicUuid: UUID, cccdUuid: UUID): Boolean =
        guardSecurity("enableNotifications") {
            val gatt = if (appContext.hasBluetoothConnectPermission()) bluetoothGatt else null
            val characteristic = targetCharacteristic?.takeIf { it.uuid == characteristicUuid }
            val descriptor = characteristic?.getDescriptor(cccdUuid)
            gatt != null &&
                characteristic != null &&
                descriptor != null &&
                gatt.setCharacteristicNotification(characteristic, true) &&
                writeDescriptorValue(gatt, descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
        }

    @SuppressLint("MissingPermission")
    override fun writeCharacteristic(chunk: ByteArray, withResponse: Boolean): Boolean =
        guardSecurity("writeCharacteristic") {
            val gatt = if (appContext.hasBluetoothConnectPermission()) bluetoothGatt else null
            val characteristic = targetCharacteristic
            if (gatt != null && characteristic != null) {
                val supportsWrite = (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0
                val writeType = if (withResponse && supportsWrite) {
                    BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                } else {
                    BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                }
                writeCharacteristicValue(gatt, characteristic, chunk, writeType)
            } else {
                false
            }
        }

    private fun guardSecurity(operation: String, action: () -> Boolean): Boolean = try {
        action()
    } catch (exception: SecurityException) {
        onDiagnostic("Bluetooth permission revoked during $operation", exception)
        false
    }

    @SuppressLint("MissingPermission")
    override fun disconnect() {
        val gatt = bluetoothGatt ?: return
        closeQuietly("BluetoothGatt.disconnect", onDiagnostic) { gatt.disconnect() }
    }

    @SuppressLint("MissingPermission")
    override fun close() {
        val gatt = bluetoothGatt
        bluetoothGatt = null
        targetCharacteristic = null
        if (gatt != null) {
            closeQuietly("BluetoothGatt.close", onDiagnostic) { gatt.close() }
        }
    }
}

private fun Context.hasBluetoothConnectPermission(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.BLUETOOTH_CONNECT
    ) == PackageManager.PERMISSION_GRANTED
} else {
    true
}

@SuppressLint("MissingPermission")
private fun writeCharacteristicValue(
    gatt: BluetoothGatt,
    characteristic: BluetoothGattCharacteristic,
    chunk: ByteArray,
    writeType: Int
): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    gatt.writeCharacteristic(characteristic, chunk, writeType) == BluetoothStatusCodes.SUCCESS
} else {
    @Suppress("DEPRECATION")
    characteristic.writeType = writeType
    @Suppress("DEPRECATION")
    characteristic.value = chunk
    @Suppress("DEPRECATION")
    gatt.writeCharacteristic(characteristic)
}

@SuppressLint("MissingPermission")
private fun writeDescriptorValue(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, value: ByteArray): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        gatt.writeDescriptor(descriptor, value) == BluetoothStatusCodes.SUCCESS
    } else {
        @Suppress("DEPRECATION")
        descriptor.value = value
        @Suppress("DEPRECATION")
        gatt.writeDescriptor(descriptor)
    }

private fun createGattCallback(callbacks: BleGattCallbacks): BluetoothGattCallback = object : BluetoothGattCallback() {
    override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
        callbacks.onConnectionStateChange(
            status = status,
            isConnected = newState == BluetoothProfile.STATE_CONNECTED
        )
    }

    override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
        callbacks.onServicesDiscovered(status)
    }

    override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
        callbacks.onMtuChanged(mtuBytes = mtu, status = status)
    }

    override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
        callbacks.onDescriptorWrite(status)
    }

    override fun onCharacteristicWrite(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
        callbacks.onCharacteristicWrite(status)
    }

    @Deprecated("Used on Android API 26..32; API 33+ invokes the 3-argument overload.")
    override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            @Suppress("DEPRECATION")
            val bytes = characteristic.value ?: return
            callbacks.onCharacteristicChanged(bytes)
        }
    }

    override fun onCharacteristicChanged(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray
    ) {
        callbacks.onCharacteristicChanged(value)
    }
}
