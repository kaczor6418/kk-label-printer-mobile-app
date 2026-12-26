package com.kk.labelprinter.ui.navigation

import android.Manifest
import android.app.Application
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.navigation.compose.rememberNavController
import com.kk.labelprinter.di.AppContainer
import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.protocol.NiimbotPacket
import com.kk.labelprinter.protocol.PacketStreamParser
import com.kk.labelprinter.protocol.PrinterInfoType
import com.kk.labelprinter.protocol.PrinterModelDetector
import com.kk.labelprinter.protocol.RequestCode
import com.kk.labelprinter.protocol.ResponseCode
import com.kk.labelprinter.protocol.TransportState
import com.kk.labelprinter.transport.BluetoothPrinterDevice
import com.kk.labelprinter.transport.ConnectablePrinterTransport
import com.kk.labelprinter.transport.PrinterConnectionManager
import com.kk.labelprinter.transport.PrinterDeviceDiscovery
import com.kk.labelprinter.transport.PrinterHandshakeTiming
import com.kk.labelprinter.transport.PrinterTransportFactory
import com.kk.labelprinter.transport.UsbPrinterDevice
import com.kk.labelprinter.ui.common.BluetoothStateObserver
import com.kk.labelprinter.ui.theme.KKLabelPrinterTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EndToEndFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `given B1 Pro connected on start when user creates prints saves and edits then 5 screen flow succeeds`() {
        val context = RuntimeEnvironment.getApplication()
        grantBluetoothPermissions(context)
        val fakeTransport = ProtocolRespondingFakeTransport()
        val b1ProDevice = BluetoothPrinterDevice(
            address = "AA:BB:CC:DD:EE:01",
            displayName = "Niimbot B1 Pro",
            isBonded = true
        )
        val connectionManager = PrinterConnectionManager(
            transportFactory = E2ETransportFactory(fakeTransport),
            deviceDiscovery = E2EDeviceDiscovery(listOf(b1ProDevice)),
            ioDispatcher = Dispatchers.IO,
            timing = PrinterHandshakeTiming(rfidTimeoutMs = 300L, rfidRetryDelayMs = 10L)
        )
        val container = AppContainer(
            context = context,
            connectionManagerOverride = connectionManager,
            bluetoothStateObserverOverride = AlwaysEnabledBluetoothObserver()
        )
        val initialSettings = runBlocking { container.settingsRepository.settings.first() }
        runBlocking {
            container.settingsRepository.updateSettings {
                it.copy(
                    advancedMode = false,
                    defaultFontFamily = FontFamilyId.ATKINSON_HYPERLEGIBLE,
                    defaultFontSizePt = 20
                )
            }
        }

        try {
            runFullFiveScreenJourney(container, b1ProDevice, fakeTransport)
        } finally {
            runBlocking {
                container.settingsRepository.updateSettings { initialSettings }
            }
        }
    }

    private fun runFullFiveScreenJourney(
        container: AppContainer,
        b1ProDevice: BluetoothPrinterDevice,
        fakeTransport: ProtocolRespondingFakeTransport
    ) {
        composeRule.setContent {
            val navController = rememberNavController()
            KKLabelPrinterTheme {
                KKLabelPrinterNavGraph(appContainer = container, navController = navController)
            }
        }
        connectB1ProAndStart(b1ProDevice)
        editLabelAndEnableAdvancedMode()
        printAndSaveLabel(container, fakeTransport)
        editAndDeleteFromGallery(container)
    }

    private fun connectB1ProAndStart(b1ProDevice: BluetoothPrinterDevice) {
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("btn_connect_bt").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("btn_connect_bt").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("device_item_${b1ProDevice.id}").assertIsDisplayed().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("select_label_size").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("btn_start").assertIsNotEnabled()
        composeRule.onNodeWithTag("btn_open_gallery").assertDoesNotExist()
        composeRule.onNodeWithTag("select_label_size").performClick()
        composeRule.onNodeWithTag("label_option_${LabelSpec.RECT_50X30.id}").performClick()
        composeRule.onNodeWithTag("btn_start").assertIsEnabled().performClick()
    }

    private fun editLabelAndEnableAdvancedMode() {
        composeRule.onNodeWithTag("editor_label_canvas").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("editor_text_input").performTextInput("Dżem wiśniowy")
        composeRule.onNodeWithTag("editor_text_input").performImeAction()
        composeRule.onNodeWithTag("btn_toggle_icons").performClick()
        composeRule.onNodeWithTag("btn_icon_fruit_cherries").performClick()
        composeRule.onNodeWithTag("btn_toggle_date").performClick()

        composeRule.onNodeWithTag("btn_open_settings").performClick()
        composeRule.onNodeWithTag("checkbox_advanced_mode").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_close_settings").performClick()

        composeRule.onNodeWithTag("btn_text_style").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_go_to_print").performClick()
    }

    private fun printAndSaveLabel(container: AppContainer, fakeTransport: ProtocolRespondingFakeTransport) {
        composeRule.onNodeWithTag("print_preview_image").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_copies_plus").performScrollTo().performClick()
        composeRule.onNodeWithTag("input_copies").assertTextContains("2")
        composeRule.onNodeWithTag("chk_negative").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_save_template").assertIsDisplayed().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            runBlocking { container.savedTemplateRepository.observeAll().first().any { it.text == "Dżem wiśniowy" } }
        }
        composeRule.onNodeWithTag("btn_print_execute")
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        runCatching {
            composeRule.waitUntil(timeoutMillis = 12_000L) {
                fakeTransport.sawPrintEnd ||
                    composeRule.onAllNodesWithTag("dialog_print_error").fetchSemanticsNodes().isNotEmpty()
            }
        }.onFailure { failure ->
            val hasProgress = composeRule.onAllNodesWithTag("dialog_print_progress").fetchSemanticsNodes().isNotEmpty()
            throw AssertionError(
                "Timed out waiting for print. hasProgress=$hasProgress, seen=${fakeTransport.seenCommands}, " +
                    "conn=${container.printerConnectionManager.connectionState.value}",
                failure
            )
        }
        assertTrue(
            "Expected PrintEnd without error (seen=${fakeTransport.seenCommands})",
            fakeTransport.sawPrintEnd
        )
        assertTrue(fakeTransport.sawPrintStart)
        assertEquals(2, fakeTransport.totalCopiesRequested)
    }

    private fun editAndDeleteFromGallery(container: AppContainer) {
        composeRule.onNodeWithTag("btn_back").performClick()
        composeRule.onNodeWithTag("btn_back").performClick()
        composeRule.onNodeWithTag("btn_open_gallery").assertIsDisplayed().performClick()

        val savedId = runBlocking {
            container.savedTemplateRepository.observeAll().first().first { it.text == "Dżem wiśniowy" }.id
        }
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("gallery_card_$savedId").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("btn_gallery_edit_$savedId").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("editor_label_canvas").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("editor_label_canvas").performClick()
        composeRule.onNodeWithTag("editor_text_input").assertTextContains("Dżem wiśniowy")
        composeRule.onNodeWithTag("editor_text_input").performImeAction()
        composeRule.onNodeWithTag("btn_back").performClick()

        composeRule.onNodeWithTag("gallery_list").performScrollToNode(hasTestTag("gallery_card_$savedId"))
        composeRule.onNodeWithTag("btn_gallery_delete_$savedId").performClick()
        composeRule.onNodeWithTag("btn_confirm_delete").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("gallery_empty_state").fetchSemanticsNodes().isNotEmpty()
        }
    }
}

private class AlwaysEnabledBluetoothObserver : BluetoothStateObserver {
    override val isBluetoothEnabled: StateFlow<Boolean> = MutableStateFlow(true)
    override fun refresh() = Unit
}

private class E2EDeviceDiscovery(
    private val btDevices: List<BluetoothPrinterDevice>
) : PrinterDeviceDiscovery {
    override fun listBluetoothDevices(): List<BluetoothPrinterDevice> = btDevices
    override fun listUsbDevices(): List<UsbPrinterDevice> = emptyList()
}

private class E2ETransportFactory(
    private val transport: ConnectablePrinterTransport
) : PrinterTransportFactory {
    override fun createBleTransport(device: BluetoothPrinterDevice): ConnectablePrinterTransport = transport
    override fun createClassicSppTransport(device: BluetoothPrinterDevice): ConnectablePrinterTransport = transport
    override fun createUsbTransport(device: UsbPrinterDevice): ConnectablePrinterTransport = transport
}

private class ProtocolRespondingFakeTransport : ConnectablePrinterTransport {
    private val parser = PacketStreamParser()
    private val stateFlow = MutableStateFlow(TransportState.DISCONNECTED)
    private val incomingFlow = MutableSharedFlow<ByteArray>(extraBufferCapacity = 64)
    private var printedPagesCount = 0

    @Volatile
    var sawPrintStart = false

    @Volatile
    var sawPrintEnd = false

    @Volatile
    var totalCopiesRequested = 0

    val seenCommands = java.util.concurrent.CopyOnWriteArrayList<String>()

    override val connectionState: StateFlow<TransportState> = stateFlow
    override val incomingBytes: Flow<ByteArray> = incomingFlow

    override suspend fun connect() {
        stateFlow.value = TransportState.CONNECTED
    }

    override suspend fun disconnect() {
        stateFlow.value = TransportState.DISCONNECTED
    }

    override suspend fun write(packet: ByteArray, withResponse: Boolean) {
        val frames = parser.feed(packet)
        for (frame in frames) {
            handleFrame(frame)
        }
    }

    private suspend fun handleFrame(frame: NiimbotPacket) {
        seenCommands += "0x%02X".format(frame.command.toInt() and 0xFF)
        val simpleAck = SIMPLE_ACK_MAP[frame.command]
        if (simpleAck != null) {
            if (frame.command == RequestCode.PRINT_END) {
                sawPrintEnd = true
            }
            emitPacket(simpleAck, byteArrayOf(1))
            return
        }
        when (frame.command) {
            RequestCode.GET_INFO -> handlePrinterInfo(frame.data.firstOrNull() ?: 0)
            RequestCode.RFID_INFO -> emitPacket(ResponseCode.RFID_INFO, byteArrayOf(0))
            RequestCode.PRINT_START -> handlePrintStart(frame)
            RequestCode.PAGE_END -> {
                printedPagesCount = totalCopiesRequested
                emitPacket(ResponseCode.PAGE_END_ACK, byteArrayOf(1))
            }
            RequestCode.PRINT_STATUS -> emitPacket(
                ResponseCode.PRINT_STATUS,
                byteArrayOf(
                    (printedPagesCount ushr 8).toByte(),
                    (printedPagesCount and 0xFF).toByte(),
                    100,
                    0
                )
            )
        }
    }

    private suspend fun handlePrintStart(frame: NiimbotPacket) {
        sawPrintStart = true
        totalCopiesRequested = if (frame.data.size >= 2) {
            ((frame.data[0].toInt() and 0xFF) shl 8) or (frame.data[1].toInt() and 0xFF)
        } else {
            1
        }
        emitPacket(ResponseCode.PRINT_START_ACK, byteArrayOf(1))
    }

    private suspend fun handlePrinterInfo(infoType: Byte) {
        when (infoType) {
            PrinterInfoType.DEVICE_TYPE.code -> {
                val b1ProId = PrinterModelDetector.B1_PRO_DEVICE_TYPE_CODE
                emitPacket(
                    PrinterInfoType.DEVICE_TYPE.expectedResponseCode,
                    byteArrayOf(((b1ProId ushr 8) and 0xFF).toByte(), (b1ProId and 0xFF).toByte())
                )
            }
            PrinterInfoType.SOFTWARE_VERSION.code ->
                emitPacket(PrinterInfoType.SOFTWARE_VERSION.expectedResponseCode, byteArrayOf(1, 0))
            PrinterInfoType.SERIAL_NUMBER.code ->
                emitPacket(PrinterInfoType.SERIAL_NUMBER.expectedResponseCode, "B1PRO123".encodeToByteArray())
        }
    }

    private suspend fun emitPacket(responseCode: Byte, payload: ByteArray) {
        incomingFlow.emit(NiimbotPacket(responseCode, payload).toBytes())
    }

    private companion object {
        val SIMPLE_ACK_MAP: Map<Byte, Byte> = mapOf(
            RequestCode.CONNECT to ResponseCode.CONNECT_ACK,
            RequestCode.SET_DENSITY to ResponseCode.SET_DENSITY_ACK,
            RequestCode.SET_LABEL_TYPE to ResponseCode.SET_LABEL_TYPE_ACK,
            RequestCode.PAGE_START to ResponseCode.PAGE_START_ACK,
            RequestCode.SET_DIMENSION to ResponseCode.SET_DIMENSION_ACK,
            RequestCode.SET_QUANTITY to ResponseCode.SET_DIMENSION_ACK,
            RequestCode.PRINT_END to ResponseCode.PRINT_END_ACK
        )
    }
}

private fun grantBluetoothPermissions(app: Application) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        shadowOf(app).grantPermissions(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT
        )
    } else {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
    }
}
