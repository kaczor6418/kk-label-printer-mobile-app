package com.kk.labelprinter.debug

import android.content.Intent
import com.kk.labelprinter.KKLabelPrinterApplication
import com.kk.labelprinter.di.AppContainer
import com.kk.labelprinter.protocol.NiimbotPacket
import com.kk.labelprinter.protocol.PrinterInfoType
import com.kk.labelprinter.protocol.PrinterModelDetector
import com.kk.labelprinter.protocol.RequestCode
import com.kk.labelprinter.protocol.ResponseCode
import com.kk.labelprinter.protocol.TransportState
import com.kk.labelprinter.transport.BluetoothDeviceTransportType
import com.kk.labelprinter.transport.BluetoothPrinterDevice
import com.kk.labelprinter.transport.ConnectablePrinterTransport
import com.kk.labelprinter.transport.PrinterConnectionManager
import com.kk.labelprinter.transport.PrinterDeviceDiscovery
import com.kk.labelprinter.transport.PrinterTransportFactory
import com.kk.labelprinter.transport.UsbPrinterDevice
import com.kk.labelprinter.ui.common.BluetoothStateObserver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Debug-only virtual printer bootstrapper activated strictly via launch intent extra
 * `--ez demo_printer true`. Excluded from release builds via source-set isolation (`src/release`).
 */
object DemoPrinterBootstrapper {
    const val EXTRA_DEMO_PRINTER: String = "demo_printer"

    private val demoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var cachedDemoContainer: AppContainer? = null

    fun resolveAppContainer(application: KKLabelPrinterApplication, intent: Intent?): AppContainer {
        if (intent?.getBooleanExtra(EXTRA_DEMO_PRINTER, false) != true) {
            return application.appContainer
        }
        return cachedDemoContainer ?: synchronized(this) {
            cachedDemoContainer ?: createDemoContainer(application).also { cachedDemoContainer = it }
        }
    }

    private fun createDemoContainer(application: KKLabelPrinterApplication): AppContainer {
        val demoDevice = BluetoothPrinterDevice(
            address = "00:11:22:33:44:55",
            displayName = "Niimbot B1 (Demo)",
            isBonded = true,
            transportType = BluetoothDeviceTransportType.CLASSIC
        )
        val manager = PrinterConnectionManager(
            transportFactory = DemoPrinterTransportFactory(),
            deviceDiscovery = DemoPrinterDeviceDiscovery(demoDevice)
        )
        demoScope.launch {
            manager.connect(device = demoDevice, advancedMode = true)
        }
        return AppContainer(
            context = application,
            connectionManagerOverride = manager,
            bluetoothStateObserverOverride = AlwaysEnabledBluetoothObserver()
        )
    }
}

private class AlwaysEnabledBluetoothObserver : BluetoothStateObserver {
    override val isBluetoothEnabled: StateFlow<Boolean> = MutableStateFlow(true)
    override fun refresh() = Unit
}

private class DemoPrinterDeviceDiscovery(
    private val demoDevice: BluetoothPrinterDevice
) : PrinterDeviceDiscovery {
    override fun listBluetoothDevices(): List<BluetoothPrinterDevice> = listOf(demoDevice)
    override fun listUsbDevices(): List<UsbPrinterDevice> = emptyList()
}

private class DemoPrinterTransportFactory : PrinterTransportFactory {
    override fun createBleTransport(device: BluetoothPrinterDevice): ConnectablePrinterTransport =
        DemoPrinterTransport()

    override fun createClassicSppTransport(device: BluetoothPrinterDevice): ConnectablePrinterTransport =
        DemoPrinterTransport()

    override fun createUsbTransport(device: UsbPrinterDevice): ConnectablePrinterTransport = DemoPrinterTransport()
}

private class DemoPrinterTransport : ConnectablePrinterTransport {
    private val mutableState = MutableStateFlow(TransportState.DISCONNECTED)
    private val incomingFlow = MutableSharedFlow<ByteArray>(extraBufferCapacity = 32)
    override val connectionState: StateFlow<TransportState> = mutableState
    override val incomingBytes: Flow<ByteArray> = incomingFlow

    override suspend fun connect() {
        mutableState.value = TransportState.CONNECTED
    }

    override suspend fun write(packet: ByteArray, withResponse: Boolean) {
        val cmdOffset = if (packet.firstOrNull() == 0x03.toByte()) 3 else 2
        when (packet.getOrNull(cmdOffset)) {
            RequestCode.CONNECT ->
                incomingFlow.emit(NiimbotPacket(ResponseCode.CONNECT_ACK, byteArrayOf(0x02)).toBytes())
            RequestCode.GET_INFO -> {
                val code = PrinterModelDetector.B1_DEVICE_TYPE_CODE
                val payload = byteArrayOf(((code shr 8) and 0xFF).toByte(), (code and 0xFF).toByte())
                incomingFlow.emit(NiimbotPacket(PrinterInfoType.DEVICE_TYPE.expectedResponseCode, payload).toBytes())
            }
            RequestCode.RFID_INFO ->
                incomingFlow.emit(NiimbotPacket(ResponseCode.RFID_INFO, byteArrayOf(0x00)).toBytes())
        }
    }

    override suspend fun disconnect() {
        mutableState.value = TransportState.DISCONNECTED
    }
}
