package com.kk.labelprinter.di

import android.content.Context
import com.kk.labelprinter.data.settings.AppSettingsRepository
import com.kk.labelprinter.data.settings.DataStoreAppSettingsRepository
import com.kk.labelprinter.data.settings.appSettingsDataStore
import com.kk.labelprinter.data.templates.LabelPrinterDatabase
import com.kk.labelprinter.data.templates.RoomSavedTemplateRepository
import com.kk.labelprinter.data.templates.SavedTemplateRepository
import com.kk.labelprinter.i18n.AndroidAppLocaleController
import com.kk.labelprinter.i18n.AppLocaleController
import com.kk.labelprinter.render.AndroidLabelIconResolver
import com.kk.labelprinter.render.AndroidLabelTypefaceResolver
import com.kk.labelprinter.render.LabelBitmapRenderer
import com.kk.labelprinter.transport.AndroidPrinterDiscovery
import com.kk.labelprinter.transport.AndroidPrinterTransportFactory
import com.kk.labelprinter.transport.AndroidUsbSerialGateway
import com.kk.labelprinter.transport.PrinterConnectionManager
import com.kk.labelprinter.ui.common.AndroidBluetoothStateObserver
import com.kk.labelprinter.ui.common.BluetoothStateObserver
import com.kk.labelprinter.ui.editor.DraftImageStorage
import com.kk.labelprinter.ui.editor.FileDraftImageStorage
import java.io.File

/** Application-scoped dependency container surviving Activity locale recreations. */
class AppContainer(
    context: Context,
    connectionManagerOverride: PrinterConnectionManager? = null,
    bluetoothStateObserverOverride: BluetoothStateObserver? = null
) {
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
        connectionManagerOverride ?: PrinterConnectionManager(
            transportFactory = AndroidPrinterTransportFactory(appContext, usbGateway),
            deviceDiscovery = AndroidPrinterDiscovery(appContext, usbGateway)
        )
    }

    val bluetoothStateObserver: BluetoothStateObserver by lazy {
        bluetoothStateObserverOverride ?: AndroidBluetoothStateObserver(appContext)
    }

    val labelBitmapRenderer: LabelBitmapRenderer by lazy {
        LabelBitmapRenderer(
            typefaceResolver = AndroidLabelTypefaceResolver(appContext),
            iconResolver = AndroidLabelIconResolver(appContext)
        )
    }

    val draftImageStorage: DraftImageStorage by lazy {
        FileDraftImageStorage(draftImagesDir = File(appContext.filesDir, DRAFT_IMAGES_DIR_NAME))
    }

    val savedTemplateRepository: SavedTemplateRepository by lazy {
        RoomSavedTemplateRepository(
            dao = LabelPrinterDatabase.getInstance(appContext).savedTemplateDao(),
            filesRootDir = appContext.filesDir
        )
    }

    private companion object {
        const val DRAFT_IMAGES_DIR_NAME: String = "draft_images"
    }
}
