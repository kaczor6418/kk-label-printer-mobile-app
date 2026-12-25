package com.kk.labelprinter.di

import android.content.Context
import com.kk.labelprinter.data.settings.AppSettingsRepository
import com.kk.labelprinter.data.settings.DataStoreAppSettingsRepository
import com.kk.labelprinter.data.settings.appSettingsDataStore
import com.kk.labelprinter.i18n.AndroidAppLocaleController
import com.kk.labelprinter.i18n.AppLocaleController
import com.kk.labelprinter.transport.AndroidPrinterDiscovery
import com.kk.labelprinter.transport.AndroidPrinterTransportFactory
import com.kk.labelprinter.transport.AndroidUsbSerialGateway
import com.kk.labelprinter.transport.PrinterConnectionManager
import com.kk.labelprinter.ui.common.AndroidBluetoothStateObserver
import com.kk.labelprinter.ui.common.BluetoothStateObserver

/** Application-scoped dependency container surviving Activity locale recreations. */
class AppContainer(context: Context) {
    private val appContext: Context = context.applicationContext

    val settingsRepository: AppSettingsRepository by lazy {
        DataStoreAppSettingsRepository(appContext.appSettingsDataStore)
    }

    val localeController: AppLocaleController by lazy {
        AndroidAppLocaleController()
    }

    private val usbGateway: AndroidUsbSerialGateway by lazy {
        AndroidUsbSerialGateway(appContext)
    }

    val printerConnectionManager: PrinterConnectionManager by lazy {
        PrinterConnectionManager(
            transportFactory = AndroidPrinterTransportFactory(appContext, usbGateway),
            deviceDiscovery = AndroidPrinterDiscovery(appContext, usbGateway)
        )
    }

    val bluetoothStateObserver: BluetoothStateObserver by lazy {
        AndroidBluetoothStateObserver(appContext)
    }
}
