package com.kk.labelprinter.transport

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/** Android RFCOMM `BluetoothSocket` implementation of [ClassicSppConnector]. */
class AndroidClassicSppConnector(
    context: Context,
    private val onDiagnostic: (String, Throwable) -> Unit = androidDiagnosticLogger
) : ClassicSppConnector {
    private val appContext: Context = context.applicationContext

    @SuppressLint("MissingPermission")
    override suspend fun openSocket(address: String, uuid: UUID): ClassicSppSocket {
        if (!hasConnectPermission()) {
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
        closeQuietly("BluetoothAdapter.cancelDiscovery", onDiagnostic) {
            if (hasScanPermission()) {
                adapter.cancelDiscovery()
            }
        }
        return try {
            connectSocket(device, uuid, secure = true)
        } catch (secureFailure: IOException) {
            onDiagnostic("Secure RFCOMM failed for $address; retrying insecure RFCOMM", secureFailure)
            // WORKAROUND(Android Classic SPP): Many thermal printers including Niimbot B1 reject authenticated
            // RFCOMM sockets on Android 12+; retrying with an insecure RFCOMM socket matches official app behavior.
            try {
                connectSocket(device, uuid, secure = false)
            } catch (insecureFailure: IOException) {
                throw PrinterTransportException.IoFailure("RFCOMM connect failed for $address.", insecureFailure)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun connectSocket(
        device: android.bluetooth.BluetoothDevice,
        uuid: UUID,
        secure: Boolean
    ): ClassicSppSocket {
        val bluetoothSocket = createRfcommSocket(device, uuid, secure)
        return try {
            bluetoothSocket.connect()
            AndroidClassicSppSocket(bluetoothSocket)
        } catch (exception: IOException) {
            closeQuietly("BluetoothSocket", onDiagnostic) { bluetoothSocket.close() }
            throw exception
        } catch (exception: SecurityException) {
            closeQuietly("BluetoothSocket", onDiagnostic) { bluetoothSocket.close() }
            throw PrinterTransportException.PermissionRequired(Manifest.permission.BLUETOOTH_CONNECT, exception)
        }
    }

    @SuppressLint("MissingPermission")
    private fun createRfcommSocket(
        device: android.bluetooth.BluetoothDevice,
        uuid: UUID,
        secure: Boolean
    ): BluetoothSocket = try {
        if (secure) {
            device.createRfcommSocketToServiceRecord(uuid)
        } else {
            device.createInsecureRfcommSocketToServiceRecord(uuid)
        }
    } catch (exception: SecurityException) {
        throw PrinterTransportException.PermissionRequired(Manifest.permission.BLUETOOTH_CONNECT, exception)
    }

    private fun hasConnectPermission(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    private fun hasScanPermission(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.BLUETOOTH_SCAN
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    private class AndroidClassicSppSocket(
        private val delegate: BluetoothSocket
    ) : ClassicSppSocket {
        override val inputStream: InputStream
            get() = delegate.inputStream

        override val outputStream: OutputStream
            get() = delegate.outputStream

        override fun close() {
            delegate.close()
        }
    }
}
