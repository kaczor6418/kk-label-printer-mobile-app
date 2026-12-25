package com.kk.labelprinter

import android.app.Application
import com.kk.labelprinter.di.AppContainer

/** Root [Application] holding process-scoped dependencies such as printer connection and DataStore. */
class KKLabelPrinterApplication : Application() {
    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        appContainer = AppContainer(this)
    }
}
