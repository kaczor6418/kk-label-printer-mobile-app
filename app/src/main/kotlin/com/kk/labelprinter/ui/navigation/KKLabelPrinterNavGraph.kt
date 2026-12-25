package com.kk.labelprinter.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.kk.labelprinter.R
import com.kk.labelprinter.di.AppContainer
import com.kk.labelprinter.engine.catalog.LabelSpecCatalog
import com.kk.labelprinter.ui.common.localizedDisplayName
import com.kk.labelprinter.ui.editor.EditorScreen
import com.kk.labelprinter.ui.editor.EditorScreenCallbacks
import com.kk.labelprinter.ui.editor.LabelSessionViewModel
import com.kk.labelprinter.ui.settings.SettingsScreen
import com.kk.labelprinter.ui.settings.SettingsViewModel
import com.kk.labelprinter.ui.start.StartScreen
import com.kk.labelprinter.ui.start.StartViewModel
import com.kk.labelprinter.ui.theme.SeniorUiMetrics

/** Root Compose navigation graph connecting Start, Editor, Settings, and next-checkpoint routes. */
@Composable
fun KKLabelPrinterNavGraph(appContainer: AppContainer, navController: NavHostController = rememberNavController()) {
    val sessionViewModel: LabelSessionViewModel = viewModel(
        factory = LabelSessionViewModel.Factory(
            settingsRepository = appContainer.settingsRepository,
            connectionState = appContainer.printerConnectionManager.connectionState,
            renderer = appContainer.labelBitmapRenderer,
            draftImageStorage = appContainer.draftImageStorage
        )
    )
    NavHost(
        navController = navController,
        startDestination = AppRoutes.START
    ) {
        startDestination(appContainer, navController, sessionViewModel)
        settingsDestination(appContainer, navController)
        editorDestination(appContainer, navController, sessionViewModel)
        placeholderDestination(
            route = AppRoutes.PRINT,
            titleRes = R.string.title_print,
            navController = navController
        )
        placeholderDestination(
            route = AppRoutes.GALLERY,
            titleRes = R.string.title_gallery,
            navController = navController
        )
    }
}

private fun NavGraphBuilder.startDestination(
    appContainer: AppContainer,
    navController: NavHostController,
    sessionViewModel: LabelSessionViewModel
) {
    composable(AppRoutes.START) {
        val startViewModel: StartViewModel = viewModel(
            factory = StartViewModel.Factory(
                settingsRepository = appContainer.settingsRepository,
                connectionManager = appContainer.printerConnectionManager,
                bluetoothStateObserver = appContainer.bluetoothStateObserver
            )
        )
        StartScreen(
            viewModel = startViewModel,
            onOpenSettings = { navController.navigate(AppRoutes.SETTINGS) },
            onStartClick = { spec ->
                sessionViewModel.startNewDraft(spec.id)
                navController.navigate(AppRoutes.editorRoute(spec.id))
            },
            onGalleryClick = { spec -> navController.navigate(AppRoutes.galleryRoute(spec.id)) }
        )
    }
}

private fun NavGraphBuilder.editorDestination(
    appContainer: AppContainer,
    navController: NavHostController,
    sessionViewModel: LabelSessionViewModel
) {
    composable(AppRoutes.EDITOR) { backStackEntry ->
        val specId = backStackEntry.arguments?.getString(AppRoutes.ARG_LABEL_SPEC_ID).orEmpty()
        EditorScreen(
            labelSpecId = specId,
            sessionViewModel = sessionViewModel,
            draftImageStorage = appContainer.draftImageStorage,
            navigation = EditorScreenCallbacks(
                onBack = { navController.popBackStack() },
                onGoToPrint = { navController.navigate(AppRoutes.PRINT) },
                onOpenSettings = { navController.navigate(AppRoutes.SETTINGS) }
            )
        )
    }
}

private fun NavGraphBuilder.settingsDestination(appContainer: AppContainer, navController: NavHostController) {
    composable(AppRoutes.SETTINGS) {
        val settingsViewModel: SettingsViewModel = viewModel(
            factory = SettingsViewModel.Factory(
                settingsRepository = appContainer.settingsRepository,
                localeController = appContainer.localeController
            )
        )
        SettingsScreen(
            viewModel = settingsViewModel,
            onClose = { navController.popBackStack(AppRoutes.SETTINGS, inclusive = true) }
        )
    }
}

private fun NavGraphBuilder.placeholderDestination(route: String, titleRes: Int, navController: NavHostController) {
    composable(route) { backStackEntry ->
        val specId = backStackEntry.arguments?.getString(AppRoutes.ARG_LABEL_SPEC_ID)
        val spec = specId?.let(LabelSpecCatalog::findById)
        NextCheckpointPlaceholderScreen(
            title = stringResource(titleRes),
            subtitle = spec?.localizedDisplayName() ?: specId.orEmpty(),
            onBack = { navController.popBackStack() }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NextCheckpointPlaceholderScreen(title: String, subtitle: String, onBack: () -> Unit) {
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
        topBar = {
            TopAppBar(
                title = { Text(title, style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.sizeIn(
                            minWidth = SeniorUiMetrics.MinIconTouchTarget,
                            minHeight = SeniorUiMetrics.MinIconTouchTarget
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = subtitle, style = MaterialTheme.typography.titleMedium)
        }
    }
}
