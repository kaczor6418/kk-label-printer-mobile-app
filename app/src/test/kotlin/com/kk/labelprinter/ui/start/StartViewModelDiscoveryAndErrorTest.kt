package com.kk.labelprinter.ui.start

import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.protocol.PrinterModel
import com.kk.labelprinter.transport.BluetoothPrinterDevice
import com.kk.labelprinter.transport.PrinterConnectionManager
import com.kk.labelprinter.transport.PrinterDeviceDiscovery
import com.kk.labelprinter.transport.PrinterHandshakeTiming
import com.kk.labelprinter.transport.PrinterTransportException
import com.kk.labelprinter.transport.UsbPrinterDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StartViewModelDiscoveryAndErrorTest {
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
    fun `given device picker open when refresh clicked then reloads device list`() = runTest(testDispatcher) {
        val mutableBtDevices = mutableListOf(
            BluetoothPrinterDevice("AA:BB:CC:01:02:03", "Niimbot B1", true)
        )
        val manager = PrinterConnectionManager(
            transportFactory = StubHandshakeTransportFactory(null, 4_096),
            deviceDiscovery = object : PrinterDeviceDiscovery {
                override fun listBluetoothDevices(): List<BluetoothPrinterDevice> = mutableBtDevices.toList()
                override fun listUsbDevices(): List<UsbPrinterDevice> = emptyList()
            },
            ioDispatcher = testDispatcher
        )
        val viewModel = StartViewModel(
            settingsRepository = FakeAppSettingsRepository(),
            connectionManager = manager,
            bluetoothStateObserver = FakeBluetoothStateObserver(initialEnabled = true),
            ioDispatcher = testDispatcher
        )
        val collectorJob = backgroundScope.launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.onAction(StartAction.OpenBluetoothPicker)
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.availableBluetoothDevices.size)

        mutableBtDevices.add(BluetoothPrinterDevice("AA:BB:CC:01:02:04", "Niimbot B1 Pro", true))
        viewModel.onAction(StartAction.RefreshDeviceList)
        advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.availableBluetoothDevices.size)
        collectorJob.cancel()
    }

    @Test
    fun `given usb connect clicked then does not query bluetooth devices`() = runTest(testDispatcher) {
        var btCalls = 0
        val manager = PrinterConnectionManager(
            transportFactory = StubHandshakeTransportFactory(null, 4_096),
            deviceDiscovery = object : PrinterDeviceDiscovery {
                override fun listBluetoothDevices(): List<BluetoothPrinterDevice> {
                    btCalls += 1
                    return emptyList()
                }

                override fun listUsbDevices(): List<UsbPrinterDevice> = listOf(
                    UsbPrinterDevice("/dev/bus/usb/001/002", "Niimbot B1", 0x3513, 0x0001)
                )
            },
            ioDispatcher = testDispatcher
        )
        val viewModel = StartViewModel(
            settingsRepository = FakeAppSettingsRepository(AppSettings(advancedMode = true)),
            connectionManager = manager,
            bluetoothStateObserver = FakeBluetoothStateObserver(initialEnabled = false),
            ioDispatcher = testDispatcher
        )
        val collectorJob = backgroundScope.launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.onAction(StartAction.ConnectViaUsb)
        advanceUntilIdle()

        assertEquals(0, btCalls)
        collectorJob.cancel()
    }

    @Test
    fun `given already connected printer when viewModel created then initialValue is connected`() =
        runTest(testDispatcher) {
            val btDevice = BluetoothPrinterDevice("AA:BB:CC:01:02:03", "Niimbot B1 Pro", true)
            val manager = PrinterConnectionManager(
                transportFactory = StubHandshakeTransportFactory("50*30", 4_097),
                deviceDiscovery = object : PrinterDeviceDiscovery {
                    override fun listBluetoothDevices(): List<BluetoothPrinterDevice> = listOf(btDevice)
                    override fun listUsbDevices(): List<UsbPrinterDevice> = emptyList()
                },
                ioDispatcher = testDispatcher
            )
            manager.connect(btDevice, advancedMode = false)
            advanceUntilIdle()

            val viewModel = StartViewModel(
                settingsRepository = FakeAppSettingsRepository(),
                connectionManager = manager,
                bluetoothStateObserver = FakeBluetoothStateObserver(initialEnabled = false),
                ioDispatcher = testDispatcher
            )

            assertEquals(
                StartStage.ConnectedRfidLocked(
                    printerName = "Niimbot B1 Pro",
                    model = PrinterModel.NIIMBOT_B1_PRO,
                    detectedSpec = LabelSpec.RECT_50X30
                ),
                viewModel.uiState.value.stage
            )
        }

    @Test
    fun `given local error over connection error when dismiss clicked then reveals connection error next`() =
        runTest(testDispatcher) {
            val btDevice = BluetoothPrinterDevice("AA:BB:CC:01:02:03", "Niimbot B1", true)
            val manager = PrinterConnectionManager(
                transportFactory = StubHandshakeTransportFactory(
                    rfidBarcode = null,
                    deviceTypeCode = 4_096,
                    connectFailure = PrinterTransportException.IoFailure("GATT failed")
                ),
                deviceDiscovery = object : PrinterDeviceDiscovery {
                    override fun listBluetoothDevices(): List<BluetoothPrinterDevice> = listOf(btDevice)
                    override fun listUsbDevices(): List<UsbPrinterDevice> = emptyList()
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
            val viewModel = StartViewModel(
                settingsRepository = FakeAppSettingsRepository(),
                connectionManager = manager,
                bluetoothStateObserver = FakeBluetoothStateObserver(initialEnabled = true),
                ioDispatcher = testDispatcher
            )
            val collectorJob = backgroundScope.launch { viewModel.uiState.collect {} }
            advanceUntilIdle()

            viewModel.onAction(StartAction.ConnectToDevice(btDevice))
            advanceUntilIdle()
            viewModel.onAction(StartAction.BluetoothPermissionDenied)
            advanceUntilIdle()
            assertEquals(StartError.BluetoothPermissionRequired, viewModel.uiState.value.connectionError)

            viewModel.onAction(StartAction.DismissError)
            advanceUntilIdle()
            assertEquals(StartError.ConnectionFailed("GATT failed"), viewModel.uiState.value.connectionError)

            viewModel.onAction(StartAction.DismissError)
            advanceUntilIdle()
            assertEquals(null, viewModel.uiState.value.connectionError)
            collectorJob.cancel()
        }
}
