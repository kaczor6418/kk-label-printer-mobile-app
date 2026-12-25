package com.kk.labelprinter

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kk.labelprinter.di.AppContainer
import com.kk.labelprinter.ui.navigation.KKLabelPrinterNavGraph
import com.kk.labelprinter.ui.theme.KKLabelPrinterTheme

/** Root Android host activity for KK Label Printer. */
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as KKLabelPrinterApplication).appContainer
        setContent {
            KKLabelPrinterRoot(appContainer = appContainer)
        }
    }
}

/** Root Material 3 container hosting app navigation. */
@Composable
fun KKLabelPrinterRoot(appContainer: AppContainer) {
    KKLabelPrinterTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            KKLabelPrinterNavGraph(appContainer = appContainer)
        }
    }
}
