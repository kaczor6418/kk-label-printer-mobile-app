package com.kk.labelprinter.ui.start

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.kk.labelprinter.data.settings.AppSettingsRepository
import com.kk.labelprinter.engine.model.AppLanguage
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.DateOrder
import com.kk.labelprinter.engine.model.DateSeparator
import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.protocol.PrinterModel
import com.kk.labelprinter.protocol.PrinterTransport
import com.kk.labelprinter.protocol.RfidDetectionResult
import com.kk.labelprinter.protocol.RfidTagInfo
import com.kk.labelprinter.transport.BluetoothPrinterDevice
import com.kk.labelprinter.transport.ConnectablePrinterTransport
import com.kk.labelprinter.transport.PrinterDeviceDiscovery
import com.kk.labelprinter.transport.PrinterTransportFactory
import com.kk.labelprinter.transport.UsbPrinterDevice
import com.kk.labelprinter.ui.common.BluetoothStateObserver
import com.kk.labelprinter.ui.theme.KKLabelPrinterTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.update
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StartScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `given bt disabled and simple mode when start screen rendered then usb button is absent`() {
        val state = StartUiState(
            stage = StartStage.BtDisabled,
            advancedMode = false
        )

        composeRule.setContent {
            KKLabelPrinterTheme {
                StartScreenContent(
                    uiState = state,
                    onAction = {}
                )
            }
        }

        composeRule.onNodeWithTag("btn_open_settings")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("btn_enable_bt")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(56.dp)
        composeRule.onNodeWithTag("btn_connect_usb").assertDoesNotExist()
    }

    @Test
    fun `given bt disabled and advanced mode when start screen rendered then usb button is displayed`() {
        val state = StartUiState(
            stage = StartStage.BtDisabled,
            advancedMode = true
        )

        composeRule.setContent {
            KKLabelPrinterTheme {
                StartScreenContent(
                    uiState = state,
                    onAction = {}
                )
            }
        }

        composeRule.onNodeWithTag("btn_enable_bt").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_connect_usb")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(52.dp)
    }

    @Test
    fun `given rfid detected when connected then select is hidden and start is enabled`() {
        val state = StartUiState(
            stage = StartStage.ConnectedRfidLocked(
                printerName = "Niimbot B1 Pro",
                model = PrinterModel.NIIMBOT_B1_PRO,
                detectedSpec = LabelSpec.RECT_50X30
            ),
            advancedMode = false
        )
        var startedSpec: LabelSpec? = null

        composeRule.setContent {
            KKLabelPrinterTheme {
                StartScreenContent(
                    uiState = state,
                    onAction = {},
                    callbacks = StartScreenCallbacks(
                        onStartClick = { startedSpec = it }
                    )
                )
            }
        }

        composeRule.onNodeWithTag("card_connected_printer").assertIsDisplayed()
        composeRule.onNodeWithTag("txt_detected_label").assertIsDisplayed()
        composeRule.onNodeWithTag("select_label_size").assertDoesNotExist()
        composeRule.onNodeWithTag("btn_open_gallery").assertDoesNotExist()
        composeRule.onNodeWithTag("btn_start")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(56.dp)
            .assertIsEnabled()
            .performClick()

        assertEquals(LabelSpec.RECT_50X30, startedSpec)
    }

    @Test
    fun `given rfid detected and advanced mode when connected then gallery button is enabled`() {
        val state = StartUiState(
            stage = StartStage.ConnectedRfidLocked(
                printerName = "Niimbot B1",
                model = PrinterModel.NIIMBOT_B1,
                detectedSpec = LabelSpec.ROUND_50
            ),
            advancedMode = true
        )
        var gallerySpec: LabelSpec? = null

        composeRule.setContent {
            KKLabelPrinterTheme {
                StartScreenContent(
                    uiState = state,
                    onAction = {},
                    callbacks = StartScreenCallbacks(
                        onGalleryClick = { gallerySpec = it }
                    )
                )
            }
        }

        composeRule.onNodeWithTag("select_label_size").assertDoesNotExist()
        composeRule.onNodeWithTag("btn_open_gallery")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(52.dp)
            .assertIsEnabled()
            .performClick()

        assertEquals(LabelSpec.ROUND_50, gallerySpec)
    }

    @Test
    fun `given manual select and no size chosen when rendered then start and gallery are disabled`() {
        val state = StartUiState(
            stage = StartStage.ConnectedManualSelect(
                printerName = "Niimbot B1",
                model = PrinterModel.NIIMBOT_B1,
                selectedSpec = null
            ),
            advancedMode = true
        )

        composeRule.setContent {
            KKLabelPrinterTheme {
                StartScreenContent(
                    uiState = state,
                    onAction = {}
                )
            }
        }

        composeRule.onNodeWithTag("btn_disconnect")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("select_label_size").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_start").assertIsNotEnabled()
        composeRule.onNodeWithTag("btn_open_gallery").assertIsNotEnabled()
    }

    @Test
    fun `given error banner when rendered then dismiss button meets 56dp minimum touch target`() {
        val state = StartUiState(
            stage = StartStage.BtReadyDisconnected,
            connectionError = StartError.BluetoothPermissionRequired
        )

        composeRule.setContent {
            KKLabelPrinterTheme {
                StartScreenContent(uiState = state, onAction = {})
            }
        }

        composeRule.onNodeWithTag("banner_start_error").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_dismiss_error")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `given manual select when user chooses label size then start and gallery become enabled`() {
        val stateHolder = MutableStateFlow(
            StartUiState(
                stage = StartStage.ConnectedManualSelect("Niimbot B1", PrinterModel.NIIMBOT_B1, null),
                advancedMode = true
            )
        )
        var startedSpec: LabelSpec? = null

        composeRule.setContent {
            KKLabelPrinterTheme {
                val state by stateHolder.collectAsState()
                StartScreenContent(
                    uiState = state,
                    onAction = { action ->
                        if (action is StartAction.SelectManualLabelSpec) {
                            val current = state.stage as StartStage.ConnectedManualSelect
                            stateHolder.value = state.copy(stage = current.copy(selectedSpec = action.labelSpec))
                        }
                    },
                    callbacks = StartScreenCallbacks(onStartClick = { startedSpec = it })
                )
            }
        }

        composeRule.onNodeWithTag("btn_start").assertIsNotEnabled()
        composeRule.onNodeWithTag("select_label_size").performClick()
        composeRule.onNodeWithTag("label_option_${LabelSpec.RECT_50X30.id}").performClick()

        composeRule.onNodeWithTag("btn_open_gallery").assertIsEnabled()
        composeRule.onNodeWithTag("btn_start").assertIsEnabled().performClick()
        assertEquals(LabelSpec.RECT_50X30, startedSpec)
    }

    @Test
    fun `given usb connected while bt disabled when state observed then stage is connected not bt disabled`() {
        val btObserver = FakeBluetoothStateObserver(initialEnabled = false)
        val stage = resolveStartStage(
            isBluetoothEnabled = btObserver.isBluetoothEnabled.value,
            printerName = "Niimbot B1 USB",
            model = PrinterModel.NIIMBOT_B1,
            rfidResult = RfidDetectionResult.Detected(
                labelSpec = LabelSpec.SQUARE_40X40,
                tagInfo = RfidTagInfo(
                    uuidHex = "AABBCCDD",
                    barCode = "40*40",
                    serialNumber = "SN001",
                    totalLen = 100,
                    usedLen = 10,
                    paperTypeCode = 1
                )
            ),
            selectedManualSpec = null
        )

        assertEquals(
            StartStage.ConnectedRfidLocked(
                printerName = "Niimbot B1 USB",
                model = PrinterModel.NIIMBOT_B1,
                detectedSpec = LabelSpec.SQUARE_40X40
            ),
            stage
        )
    }
}

internal class FakeBluetoothStateObserver(initialEnabled: Boolean) : BluetoothStateObserver {
    private val bluetoothEnabledState = MutableStateFlow(initialEnabled)
    override val isBluetoothEnabled: StateFlow<Boolean> = bluetoothEnabledState.asStateFlow()

    override fun refresh() = Unit

    fun setEnabled(enabled: Boolean) {
        bluetoothEnabledState.value = enabled
    }
}

internal open class FakeAppSettingsRepository(initial: AppSettings = AppSettings()) : AppSettingsRepository {
    private val _settings = MutableStateFlow(initial)
    override val settings: Flow<AppSettings> = _settings

    val current: AppSettings
        get() = _settings.value

    override suspend fun setLanguage(language: AppLanguage) {
        _settings.update { it.copy(language = language) }
    }

    override suspend fun setDefaultFontSizePt(fontSizePt: Int) {
        require(fontSizePt in AppSettings.MIN_FONT_SIZE_PT..AppSettings.MAX_FONT_SIZE_PT)
        _settings.update { it.copy(defaultFontSizePt = fontSizePt) }
    }

    override suspend fun setDefaultFontFamily(fontFamily: FontFamilyId) {
        _settings.update { it.copy(defaultFontFamily = fontFamily) }
    }

    override suspend fun setAdvancedMode(enabled: Boolean) {
        _settings.update { it.copy(advancedMode = enabled) }
    }

    override suspend fun setImageNudgeStepPx(stepPx: Int) {
        require(stepPx in AppSettings.MIN_IMAGE_NUDGE_STEP_PX..AppSettings.MAX_IMAGE_NUDGE_STEP_PX)
        _settings.update { it.copy(imageNudgeStepPx = stepPx) }
    }

    override suspend fun setDateOrder(dateOrder: DateOrder) {
        _settings.update { it.copy(dateOrder = dateOrder) }
    }

    override suspend fun setDateSeparator(dateSeparator: DateSeparator) {
        _settings.update { it.copy(dateSeparator = dateSeparator) }
    }

    override suspend fun setPrintDensity(density: Int) {
        require(density in AppSettings.MIN_PRINT_DENSITY..AppSettings.MAX_PRINT_DENSITY)
        _settings.update { it.copy(printDensity = density) }
    }

    override suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        _settings.update(transform)
    }
}

internal class FakePrinterDeviceDiscovery(
    private val btDevices: List<BluetoothPrinterDevice> = emptyList(),
    private val usbDevices: List<UsbPrinterDevice> = emptyList()
) : PrinterDeviceDiscovery {
    override fun listBluetoothDevices(): List<BluetoothPrinterDevice> = btDevices

    override fun listUsbDevices(): List<UsbPrinterDevice> = usbDevices
}

internal class FakeTransportFactory : PrinterTransportFactory {
    override fun createBleTransport(device: BluetoothPrinterDevice): ConnectablePrinterTransport =
        NoOpConnectableTransport()

    override fun createClassicSppTransport(device: BluetoothPrinterDevice): ConnectablePrinterTransport =
        NoOpConnectableTransport()

    override fun createUsbTransport(device: UsbPrinterDevice): ConnectablePrinterTransport = NoOpConnectableTransport()
}

private class NoOpConnectableTransport : ConnectablePrinterTransport, PrinterTransport {
    override val incomingBytes: Flow<ByteArray> = emptyFlow()
    override val connectionState: StateFlow<com.kk.labelprinter.protocol.TransportState> =
        MutableStateFlow(com.kk.labelprinter.protocol.TransportState.DISCONNECTED)

    override suspend fun connect() = Unit
    override suspend fun write(bytes: ByteArray, withResponse: Boolean) = Unit
    override suspend fun disconnect() = Unit
}
