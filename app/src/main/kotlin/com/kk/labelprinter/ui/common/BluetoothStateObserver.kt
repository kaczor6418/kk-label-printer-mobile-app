package com.kk.labelprinter.ui.common

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Observes whether the device Bluetooth adapter is currently turned on. */
interface BluetoothStateObserver {
    val isBluetoothEnabled: StateFlow<Boolean>

    fun refresh()
}

/**
 * Android [BluetoothAdapter.ACTION_STATE_CHANGED] observer.
 *
 * Implements [AutoCloseable] for scoped callers/tests; when held as a process-wide singleton in
 * [com.kk.labelprinter.di.AppContainer] via `applicationContext`, it intentionally stays registered
 * for the process lifetime without leaking any `Activity`.
 */
class AndroidBluetoothStateObserver(
    context: Context
) : BluetoothStateObserver, AutoCloseable {
    private val appContext: Context = context.applicationContext
    private val bluetoothManager: BluetoothManager? =
        appContext.getSystemService(BluetoothManager::class.java)

    private val _isBluetoothEnabled = MutableStateFlow(readAdapterEnabled())
    override val isBluetoothEnabled: StateFlow<Boolean> = _isBluetoothEnabled.asStateFlow()

    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != BluetoothAdapter.ACTION_STATE_CHANGED) return
            val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
            when (state) {
                BluetoothAdapter.STATE_ON -> _isBluetoothEnabled.value = true
                BluetoothAdapter.STATE_OFF -> _isBluetoothEnabled.value = false
                else -> _isBluetoothEnabled.value = readAdapterEnabled()
            }
        }
    }

    init {
        val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
        // System broadcast BluetoothAdapter.ACTION_STATE_CHANGED requires RECEIVER_EXPORTED on API 33+
        // and avoids DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION enforcement on API 26-32.
        ContextCompat.registerReceiver(
            appContext,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        registered = true
    }

    override fun refresh() {
        _isBluetoothEnabled.value = readAdapterEnabled()
    }

    override fun close() {
        if (!registered) return
        registered = false
        try {
            appContext.unregisterReceiver(receiver)
        } catch (exception: IllegalArgumentException) {
            Log.w(TAG, "Bluetooth state receiver already unregistered", exception)
        }
    }

    private fun readAdapterEnabled(): Boolean = bluetoothManager?.adapter?.isEnabled == true

    private companion object {
        const val TAG: String = "BtStateObserver"
    }
}
