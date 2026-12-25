package com.kk.labelprinter.ui.start

import android.Manifest
import android.app.Application
import android.content.Intent
import android.os.Build
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.transport.BluetoothPrinterDevice
import com.kk.labelprinter.transport.PrinterConnectionManager
import com.kk.labelprinter.ui.theme.KKLabelPrinterTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class StartScreenPermissionsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `given bt ready disconnected with permissions when pair clicked then device picker sheet opens`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            shadowOf(app).grantPermissions(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        val settingsRepo = FakeAppSettingsRepository(AppSettings(advancedMode = false))
        val btObserver = FakeBluetoothStateObserver(initialEnabled = true)
        val discovery = FakePrinterDeviceDiscovery(
            btDevices = listOf(
                BluetoothPrinterDevice(
                    address = "AA:BB:CC:11:22:33",
                    displayName = "Niimbot B1 Pro",
                    isBonded = true
                )
            )
        )
        val viewModel = StartViewModel(
            settingsRepository = settingsRepo,
            connectionManager = PrinterConnectionManager(FakeTransportFactory(), discovery),
            bluetoothStateObserver = btObserver
        )

        composeRule.setContent {
            KKLabelPrinterTheme {
                StartScreen(
                    viewModel = viewModel,
                    onOpenSettings = {},
                    onStartClick = {},
                    onGalleryClick = {}
                )
            }
        }

        composeRule.onNodeWithTag("btn_connect_bt")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(72.dp)
        composeRule.onNodeWithTag("btn_connect_usb").assertDoesNotExist()
        composeRule.onNodeWithTag("btn_connect_bt").performClick()

        composeRule.onNodeWithTag("sheet_device_picker").assertIsDisplayed()
        composeRule.onNodeWithText("Niimbot B1 Pro").assertIsDisplayed()
    }

    @Config(sdk = [33])
    @Test
    fun `given android 13 without bluetooth permission when pair clicked then picker does not open`() {
        val viewModel = StartViewModel(
            settingsRepository = FakeAppSettingsRepository(AppSettings(advancedMode = false)),
            connectionManager = PrinterConnectionManager(FakeTransportFactory(), FakePrinterDeviceDiscovery()),
            bluetoothStateObserver = FakeBluetoothStateObserver(initialEnabled = true)
        )

        composeRule.setContent {
            KKLabelPrinterTheme {
                StartScreen(
                    viewModel = viewModel,
                    onOpenSettings = {},
                    onStartClick = {},
                    onGalleryClick = {}
                )
            }
        }

        composeRule.onNodeWithTag("btn_connect_bt").performClick()
        composeRule.onNodeWithTag("sheet_device_picker").assertDoesNotExist()
    }

    @Config(sdk = [33])
    @Test
    fun `given empty permission result map when pair clicked then picker stays closed and shows permission error`() {
        val registry = RecordingActivityResultRegistry(
            onPermissionRequest = { callback -> callback(emptyMap()) }
        )
        val viewModel = StartViewModel(
            settingsRepository = FakeAppSettingsRepository(AppSettings(advancedMode = false)),
            connectionManager = PrinterConnectionManager(FakeTransportFactory(), FakePrinterDeviceDiscovery()),
            bluetoothStateObserver = FakeBluetoothStateObserver(initialEnabled = true)
        )

        composeRule.setContent {
            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides StaticRegistryOwner(registry)
            ) {
                KKLabelPrinterTheme {
                    StartScreen(
                        viewModel = viewModel,
                        onOpenSettings = {},
                        onStartClick = {},
                        onGalleryClick = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("btn_connect_bt").performClick()

        composeRule.onNodeWithTag("sheet_device_picker").assertDoesNotExist()
        composeRule.onNodeWithTag("banner_start_error").assertIsDisplayed()
        assertEquals(
            listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT),
            registry.requestedPermissions
        )
    }

    @Config(sdk = [33])
    @Test
    fun `given empty permission result map when enable bt clicked then enable intent is not launched`() {
        val registry = RecordingActivityResultRegistry(
            onPermissionRequest = { callback -> callback(emptyMap()) }
        )
        val viewModel = StartViewModel(
            settingsRepository = FakeAppSettingsRepository(AppSettings(advancedMode = false)),
            connectionManager = PrinterConnectionManager(FakeTransportFactory(), FakePrinterDeviceDiscovery()),
            bluetoothStateObserver = FakeBluetoothStateObserver(initialEnabled = false)
        )

        composeRule.setContent {
            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides StaticRegistryOwner(registry)
            ) {
                KKLabelPrinterTheme {
                    StartScreen(
                        viewModel = viewModel,
                        onOpenSettings = {},
                        onStartClick = {},
                        onGalleryClick = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("btn_enable_bt").performClick()

        assertEquals(emptyList<Intent>(), registry.launchedIntents)
        composeRule.onNodeWithTag("banner_start_error").assertIsDisplayed()
    }

    @Config(sdk = [29])
    @Test
    fun `given api 29 without fine location when pair clicked then requests access fine location only`() {
        val registry = RecordingActivityResultRegistry(
            onPermissionRequest = { callback ->
                callback(mapOf(Manifest.permission.ACCESS_FINE_LOCATION to true))
            }
        )
        val viewModel = StartViewModel(
            settingsRepository = FakeAppSettingsRepository(AppSettings(advancedMode = false)),
            connectionManager = PrinterConnectionManager(FakeTransportFactory(), FakePrinterDeviceDiscovery()),
            bluetoothStateObserver = FakeBluetoothStateObserver(initialEnabled = true)
        )

        composeRule.setContent {
            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides StaticRegistryOwner(registry)
            ) {
                KKLabelPrinterTheme {
                    StartScreen(
                        viewModel = viewModel,
                        onOpenSettings = {},
                        onStartClick = {},
                        onGalleryClick = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("btn_connect_bt").performClick()

        assertEquals(listOf(Manifest.permission.ACCESS_FINE_LOCATION), registry.requestedPermissions)
        composeRule.onNodeWithTag("sheet_device_picker").assertIsDisplayed()
    }

    @Config(qualifiers = "en")
    @Test
    fun `given english locale when start screen rendered then displays english button labels`() {
        composeRule.setContent {
            KKLabelPrinterTheme {
                StartScreenContent(
                    uiState = StartUiState(
                        stage = StartStage.BtDisabled,
                        advancedMode = true
                    ),
                    onAction = {}
                )
            }
        }

        composeRule.onNodeWithText("Enable Bluetooth").assertIsDisplayed()
        composeRule.onNodeWithText("Connect via USB cable").assertIsDisplayed()
    }
}

private class StaticRegistryOwner(
    override val activityResultRegistry: ActivityResultRegistry
) : ActivityResultRegistryOwner

private class RecordingActivityResultRegistry(
    private val onPermissionRequest: ((Map<String, Boolean>) -> Unit) -> Unit = {}
) : ActivityResultRegistry() {
    var requestedPermissions: List<String> = emptyList()
        private set
    val launchedIntents: MutableList<Intent> = mutableListOf()

    @Suppress("UNCHECKED_CAST")
    override fun <I : Any?, O : Any?> onLaunch(
        requestCode: Int,
        contract: ActivityResultContract<I, O>,
        input: I,
        options: ActivityOptionsCompat?
    ) {
        when (input) {
            is Array<*> -> {
                requestedPermissions = input.filterIsInstance<String>()
                onPermissionRequest { result -> dispatchResult(requestCode, result) }
            }
            is Intent -> launchedIntents.add(input)
        }
    }
}
