package com.kk.labelprinter.debug

import android.content.Intent
import com.kk.labelprinter.KKLabelPrinterApplication
import com.kk.labelprinter.di.AppContainer

/** Release no-op bootstrapper: never exposes or bundles demo printer code in release APKs. */
object DemoPrinterBootstrapper {
    fun resolveAppContainer(application: KKLabelPrinterApplication, intent: Intent?): AppContainer =
        application.appContainer
}
