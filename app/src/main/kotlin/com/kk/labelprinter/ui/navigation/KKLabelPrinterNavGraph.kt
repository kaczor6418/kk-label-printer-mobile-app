package com.kk.labelprinter.ui.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.kk.labelprinter.di.AppContainer
import com.kk.labelprinter.ui.editor.EditorScreen
import com.kk.labelprinter.ui.editor.EditorScreenCallbacks
import com.kk.labelprinter.ui.editor.LabelSessionViewModel
import com.kk.labelprinter.ui.gallery.GalleryScreen
import com.kk.labelprinter.ui.gallery.GalleryViewModel
import com.kk.labelprinter.ui.print.PrintScreen
import com.kk.labelprinter.ui.print.PrintSessionBridge
import com.kk.labelprinter.ui.print.PrintViewModel
import com.kk.labelprinter.ui.settings.SettingsScreen
import com.kk.labelprinter.ui.settings.SettingsViewModel
import com.kk.labelprinter.ui.start.StartScreen
import com.kk.labelprinter.ui.start.StartViewModel

/** Root Compose navigation graph connecting Start, Editor, Print, Gallery, and Settings screens. */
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
        printDestination(appContainer, navController, sessionViewModel)
        galleryDestination(appContainer, navController, sessionViewModel)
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

private fun NavGraphBuilder.printDestination(
    appContainer: AppContainer,
    navController: NavHostController,
    sessionViewModel: LabelSessionViewModel
) {
    composable(AppRoutes.PRINT) {
        val printViewModel: PrintViewModel = viewModel(
            factory = PrintViewModel.Factory(
                settingsRepository = appContainer.settingsRepository,
                connectionManager = appContainer.printerConnectionManager,
                templateRepository = appContainer.savedTemplateRepository,
                renderer = appContainer.labelBitmapRenderer,
                session = PrintSessionBridge(
                    sessionState = sessionViewModel.uiState,
                    setNegative = sessionViewModel::setNegative
                )
            )
        )
        PrintScreen(
            viewModel = printViewModel,
            onBack = { navController.popBackStack() }
        )
    }
}

private fun NavGraphBuilder.galleryDestination(
    appContainer: AppContainer,
    navController: NavHostController,
    sessionViewModel: LabelSessionViewModel
) {
    composable(AppRoutes.GALLERY) { backStackEntry ->
        val activeSpecId = backStackEntry.arguments?.getString(AppRoutes.ARG_LABEL_SPEC_ID)
        val galleryViewModel: GalleryViewModel = viewModel(
            factory = GalleryViewModel.Factory(
                activeLabelSpecId = activeSpecId,
                templateRepository = appContainer.savedTemplateRepository,
                renderer = appContainer.labelBitmapRenderer,
                connectionState = appContainer.printerConnectionManager.connectionState,
                onLoadDraft = sessionViewModel::loadDraft
            )
        )
        GalleryScreen(
            viewModel = galleryViewModel,
            onBack = { navController.popBackStack() },
            onOpenEditor = { specId -> navController.navigate(AppRoutes.editorRoute(specId)) },
            onOpenPrint = { navController.navigate(AppRoutes.PRINT) }
        )
    }
}
