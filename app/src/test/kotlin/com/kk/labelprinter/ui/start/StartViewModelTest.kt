package com.kk.labelprinter.ui.start

import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.protocol.NiimbotPacket
import com.kk.labelprinter.protocol.PacketStreamParser
import com.kk.labelprinter.protocol.PrinterInfoType
import com.kk.labelprinter.protocol.PrinterModel
import com.kk.labelprinter.protocol.RequestCode
import com.kk.labelprinter.protocol.ResponseCode
import com.kk.labelprinter.protocol.TransportState
import com.kk.labelprinter.transport.BluetoothPrinterDevice
import com.kk.labelprinter.transport.ConnectablePrinterTransport
import com.kk.labelprinter.transport.PrinterConnectionManager
import com.kk.labelprinter.transport.PrinterDeviceDiscovery
import com.kk.labelprinter.transport.PrinterHandshakeTiming
import com.kk.labelprinter.transport.PrinterTransportException
import com.kk.labelprinter.transport.PrinterTransportFactory
import com.kk.labelprinter.transport.UsbPrinterDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StartViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `given bt off then turned on when observed then stage transitions to bt ready disconnected`() =
        runTest(testDispatcher) {
            val btObserver = FakeBluetoothStateObserver(initialEnabled = false)
            val viewModel = createViewModel(StartFixtureConfig(btObserver = btObserver))
            val collectorJob = backgroundScope.launch { viewModel.uiState.collect {} }

            advanceUntilIdle()
            assertEquals(StartStage.BtDisabled, viewModel.uiState.value.stage)

            btObserver.setEnabled(true)
            advanceUntilIdle()
            assertEquals(StartStage.BtReadyDisconnected, viewModel.uiState.value.stage)
            collectorJob.cancel()
        }

    @Test
    fun `given usb connect clicked without advanced mode then sets usb advanced mode error`() =
        runTest(testDispatcher) {
            val viewModel = createViewModel(
                StartFixtureConfig(
                    initialSettings = AppSettings(advancedMode = false),
                    btObserver = FakeBluetoothStateObserver(initialEnabled = false)
                )
            )
            val collectorJob = backgroundScope.launch { viewModel.uiState.collect {} }
            advanceUntilIdle()

            viewModel.onAction(StartAction.ConnectViaUsb)
            advanceUntilIdle()

            assertEquals(StartError.UsbRequiresAdvancedMode, viewModel.uiState.value.connectionError)
            viewModel.onAction(StartAction.DismissError)
            advanceUntilIdle()
            assertEquals(null, viewModel.uiState.value.connectionError)
            collectorJob.cancel()
        }

    @Test
    fun `given advanced mode and no usb devices when connect via usb clicked then sets no usb error`() =
        runTest(testDispatcher) {
            val viewModel = createViewModel(
                StartFixtureConfig(
                    initialSettings = AppSettings(advancedMode = true),
                    usbDevices = emptyList()
                )
            )
            val collectorJob = backgroundScope.launch { viewModel.uiState.collect {} }
            advanceUntilIdle()

            viewModel.onAction(StartAction.ConnectViaUsb)
            advanceUntilIdle()

            assertEquals(StartError.NoUsbPrinterFound, viewModel.uiState.value.connectionError)
            collectorJob.cancel()
        }

    @Test
    fun `given advanced mode and multiple usb devices when connect via usb clicked then opens usb picker`() =
        runTest(testDispatcher) {
            val usbDevices = listOf(
                UsbPrinterDevice("/dev/bus/usb/001/002", "Niimbot B1", 0x3513, 0x0001),
                UsbPrinterDevice("/dev/bus/usb/001/003", "Niimbot B1 Pro", 0x3513, 0x0002)
            )
            val viewModel = createViewModel(
                StartFixtureConfig(
                    initialSettings = AppSettings(advancedMode = true),
                    usbDevices = usbDevices
                )
            )
            val collectorJob = backgroundScope.launch { viewModel.uiState.collect {} }
            advanceUntilIdle()

            viewModel.onAction(StartAction.ConnectViaUsb)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertTrue(state.isDeviceSheetOpen)
            assertEquals(DevicePickerMode.USB, state.activeSheetMode)
            assertEquals(2, state.availableUsbDevices.size)
            collectorJob.cancel()
        }

    @Test
    fun `given bt device with rfid tag when connected then enters rfid locked stage and disconnects cleanly`() =
        runTest(testDispatcher) {
            val btDevice = BluetoothPrinterDevice("AA:BB:CC:01:02:03", "Niimbot B1 Pro", true)
            val viewModel = createViewModel(
                StartFixtureConfig(
                    btDevices = listOf(btDevice),
                    rfidBarcode = "50*30",
                    deviceTypeCode = 4_097
                )
            )
            val collectorJob = backgroundScope.launch { viewModel.uiState.collect {} }
            advanceUntilIdle()

            viewModel.onAction(StartAction.ConnectToDevice(btDevice))
            advanceUntilIdle()

            assertEquals(
                StartStage.ConnectedRfidLocked(
                    printerName = "Niimbot B1 Pro",
                    model = PrinterModel.NIIMBOT_B1_PRO,
                    detectedSpec = LabelSpec.RECT_50X30
                ),
                viewModel.uiState.value.stage
            )

            viewModel.onAction(StartAction.DisconnectPrinter)
            advanceUntilIdle()
            assertEquals(StartStage.BtReadyDisconnected, viewModel.uiState.value.stage)
            collectorJob.cancel()
        }

    @Test
    fun `given printer without rfid when connected then manual select starts null and resets after disconnect`() =
        runTest(testDispatcher) {
            val usbDevice = UsbPrinterDevice("/dev/bus/usb/001/002", "Niimbot B1", 0x3513, 0x0001)
            val viewModel = createViewModel(
                StartFixtureConfig(
                    initialSettings = AppSettings(advancedMode = true),
                    btObserver = FakeBluetoothStateObserver(initialEnabled = false),
                    usbDevices = listOf(usbDevice),
                    rfidBarcode = null,
                    deviceTypeCode = 4_096
                )
            )
            val collectorJob = backgroundScope.launch { viewModel.uiState.collect {} }
            advanceUntilIdle()

            viewModel.onAction(StartAction.ConnectViaUsb)
            advanceUntilIdle()

            assertEquals(
                StartStage.ConnectedManualSelect(
                    printerName = "Niimbot B1",
                    model = PrinterModel.NIIMBOT_B1,
                    selectedSpec = null
                ),
                viewModel.uiState.value.stage
            )

            viewModel.onAction(StartAction.SelectManualLabelSpec(LabelSpec.ROUND_41))
            advanceUntilIdle()
            assertEquals(
                LabelSpec.ROUND_41,
                (viewModel.uiState.value.stage as StartStage.ConnectedManualSelect).selectedSpec
            )

            viewModel.onAction(StartAction.DisconnectPrinter)
            advanceUntilIdle()
            assertEquals(StartStage.BtDisabled, viewModel.uiState.value.stage)

            viewModel.onAction(StartAction.ConnectViaUsb)
            advanceUntilIdle()
            assertEquals(
                null,
                (viewModel.uiState.value.stage as StartStage.ConnectedManualSelect).selectedSpec
            )
            collectorJob.cancel()
        }

    @Test
    fun `given bt permission denied action then sets permission error and dismiss clears it`() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()
            val collectorJob = backgroundScope.launch { viewModel.uiState.collect {} }
            advanceUntilIdle()

            viewModel.onAction(StartAction.BluetoothPermissionDenied)
            advanceUntilIdle()
            assertEquals(StartError.BluetoothPermissionRequired, viewModel.uiState.value.connectionError)

            viewModel.onAction(StartAction.DismissError)
            advanceUntilIdle()
            assertEquals(null, viewModel.uiState.value.connectionError)
            collectorJob.cancel()
        }

    @Test
    fun `given transport failure when connecting then maps ConnectFailed and clears on dismiss or reconnect`() =
        runTest(testDispatcher) {
            val btDevice = BluetoothPrinterDevice("AA:BB:CC:01:02:03", "Niimbot B1", true)
            val viewModel = createViewModel(
                StartFixtureConfig(
                    btDevices = listOf(btDevice),
                    connectFailure = PrinterTransportException.IoFailure("GATT timeout")
                )
            )
            val collectorJob = backgroundScope.launch { viewModel.uiState.collect {} }
            advanceUntilIdle()

            viewModel.onAction(StartAction.ConnectToDevice(btDevice))
            advanceUntilIdle()
            assertEquals(StartError.ConnectionFailed("GATT timeout"), viewModel.uiState.value.connectionError)

            viewModel.onAction(StartAction.DismissError)
            advanceUntilIdle()
            assertEquals(null, viewModel.uiState.value.connectionError)

            viewModel.onAction(StartAction.ConnectToDevice(btDevice))
            advanceUntilIdle()
            assertEquals(StartError.ConnectionFailed("GATT timeout"), viewModel.uiState.value.connectionError)
            collectorJob.cancel()
        }

    private data class StartFixtureConfig(
        val initialSettings: AppSettings = AppSettings(),
        val btObserver: FakeBluetoothStateObserver = FakeBluetoothStateObserver(initialEnabled = true),
        val btDevices: List<BluetoothPrinterDevice> = emptyList(),
        val usbDevices: List<UsbPrinterDevice> = emptyList(),
        val rfidBarcode: String? = null,
        val deviceTypeCode: Int = 4_096,
        val connectFailure: PrinterTransportException? = null
    )

    private fun TestScope.createViewModel(config: StartFixtureConfig = StartFixtureConfig()): StartViewModel {
        val manager = PrinterConnectionManager(
            transportFactory = StubHandshakeTransportFactory(
                rfidBarcode = config.rfidBarcode,
                deviceTypeCode = config.deviceTypeCode,
                connectFailure = config.connectFailure
            ),
            deviceDiscovery = object : PrinterDeviceDiscovery {
                override fun listBluetoothDevices(): List<BluetoothPrinterDevice> = config.btDevices
                override fun listUsbDevices(): List<UsbPrinterDevice> = config.usbDevices
            },
            ioDispatcher = testDispatcher,
            timing = PrinterHandshakeTiming(
                connectTimeoutMs = 500L,
                infoTimeoutMs = 500L,
                rfidTimeoutMs = 200L,
                rfidRetryDelayMs = 0L,
                rfidMaxRetries = 0
            )
        )
        return StartViewModel(
            settingsRepository = FakeAppSettingsRepository(config.initialSettings),
            connectionManager = manager,
            bluetoothStateObserver = config.btObserver,
            ioDispatcher = testDispatcher
        )
    }
}

internal class StubHandshakeTransportFactory(
    private val rfidBarcode: String?,
    private val deviceTypeCode: Int,
    private val connectFailure: PrinterTransportException? = null
) : PrinterTransportFactory {
    override fun createBleTransport(device: BluetoothPrinterDevice): ConnectablePrinterTransport =
        StubHandshakeTransport(rfidBarcode, deviceTypeCode, connectFailure)

    override fun createClassicSppTransport(device: BluetoothPrinterDevice): ConnectablePrinterTransport =
        StubHandshakeTransport(rfidBarcode, deviceTypeCode, connectFailure)

    override fun createUsbTransport(device: UsbPrinterDevice): ConnectablePrinterTransport =
        StubHandshakeTransport(rfidBarcode, deviceTypeCode, connectFailure)
}

private class StubHandshakeTransport(
    private val rfidBarcode: String?,
    private val deviceTypeCode: Int,
    private val connectFailure: PrinterTransportException? = null
) : ConnectablePrinterTransport {
    private val parser = PacketStreamParser()
    private val _incomingBytes = MutableSharedFlow<ByteArray>(extraBufferCapacity = 16)
    private val _connectionState = MutableStateFlow(TransportState.DISCONNECTED)

    override val incomingBytes: Flow<ByteArray> = _incomingBytes
    override val connectionState: StateFlow<TransportState> = _connectionState.asStateFlow()

    override suspend fun connect() {
        connectFailure?.let { throw it }
        _connectionState.value = TransportState.CONNECTED
    }

    override suspend fun write(bytes: ByteArray, withResponse: Boolean) {
        for (packet in parser.feed(bytes)) {
            when (packet.command) {
                RequestCode.CONNECT -> {
                    _incomingBytes.emit(NiimbotPacket(ResponseCode.CONNECT_ACK, byteArrayOf(0x01)).toBytes())
                }
                RequestCode.GET_INFO -> {
                    val infoBytes = byteArrayOf(
                        ((deviceTypeCode ushr 8) and 0xFF).toByte(),
                        (deviceTypeCode and 0xFF).toByte()
                    )
                    _incomingBytes.emit(
                        NiimbotPacket(PrinterInfoType.DEVICE_TYPE.expectedResponseCode, infoBytes).toBytes()
                    )
                }
                RequestCode.RFID_INFO -> {
                    val payload = if (rfidBarcode != null) {
                        buildRfidPayload(rfidBarcode)
                    } else {
                        ByteArray(8)
                    }
                    _incomingBytes.emit(NiimbotPacket(ResponseCode.RFID_INFO, payload).toBytes())
                }
            }
        }
    }

    override suspend fun disconnect() {
        _connectionState.value = TransportState.DISCONNECTED
    }

    private fun buildRfidPayload(barCode: String): ByteArray {
        val uuid = ByteArray(8) { index -> (index + 1).toByte() }
        val barCodeBytes = barCode.encodeToByteArray()
        val serialBytes = "SN01".encodeToByteArray()
        return uuid +
            byteArrayOf(barCodeBytes.size.toByte()) + barCodeBytes +
            byteArrayOf(serialBytes.size.toByte()) + serialBytes +
            byteArrayOf(0x00, 0x64, 0x00, 0x05, 0x01)
    }
}
