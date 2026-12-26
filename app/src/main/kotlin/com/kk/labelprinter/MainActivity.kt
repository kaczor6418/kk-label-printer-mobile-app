package com.kk.labelprinter

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kk.labelprinter.debug.DemoPrinterBootstrapper
import com.kk.labelprinter.di.AppContainer
import com.kk.labelprinter.engine.model.AppLanguage
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.ui.navigation.KKLabelPrinterNavGraph
import com.kk.labelprinter.ui.theme.KKLabelPrinterTheme
import java.util.Locale

/** Root Android host activity for KK Label Printer. */
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = DemoPrinterBootstrapper.resolveAppContainer(
            application = application as KKLabelPrinterApplication,
            intent = intent
        )
        setContent {
            KKLabelPrinterRoot(appContainer = appContainer)
        }
    }
}

/** Root Material 3 container hosting app navigation with in-place, flash-free locale switching. */
@Composable
fun KKLabelPrinterRoot(appContainer: AppContainer) {
    val settings by appContainer.settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    ProvideAppLocale(language = settings.language) {
        KKLabelPrinterTheme(themeMode = settings.themeMode) {
            Surface(modifier = Modifier.fillMaxSize()) {
                KKLabelPrinterNavGraph(appContainer = appContainer)
            }
        }
    }
}

/**
 * Provides localized [LocalConfiguration] and [LocalContext] in-place so toggling PL/EN updates
 * every `stringResource(...)` in a single frame without recreating `MainActivity` or flashing the screen.
 */
@Composable
internal fun ProvideAppLocale(language: AppLanguage, content: @Composable () -> Unit) {
    val baseContext = LocalContext.current
    val baseConfiguration = LocalConfiguration.current
    val (localizedConfig, localizedContext) = remember(language, baseConfiguration, baseContext) {
        val locale = Locale.forLanguageTag(language.tag)
        val updatedConfig = Configuration(baseConfiguration).apply { setLocale(locale) }
        val localizedResources = baseContext.createConfigurationContext(updatedConfig).resources
        updatedConfig to LocalizedContextWrapper(baseContext, localizedResources)
    }
    CompositionLocalProvider(
        LocalConfiguration provides localizedConfig,
        LocalContext provides localizedContext,
        content = content
    )
}

private class LocalizedContextWrapper(
    base: Context,
    private val localizedResources: Resources
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
}
