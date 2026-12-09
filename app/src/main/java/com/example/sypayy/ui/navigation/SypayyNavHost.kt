package com.example.sypayy.ui.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.sypayy.core.StudioContainer
import com.example.sypayy.ui.screens.AudioLibraryScreen
import com.example.sypayy.ui.screens.EffectsLibraryScreen
import com.example.sypayy.ui.screens.ExportScreen
import com.example.sypayy.ui.screens.FiltersLibraryScreen
import com.example.sypayy.ui.screens.HomeScreen
import com.example.sypayy.ui.screens.MainEditorScreen
import com.example.sypayy.ui.screens.MediaImportScreen
import com.example.sypayy.ui.screens.NewProjectScreen
import com.example.sypayy.ui.screens.ProjectsLibraryScreen
import com.example.sypayy.ui.screens.SettingsScreen
import com.example.sypayy.ui.screens.SplashScreen
import com.example.sypayy.ui.screens.TextEditorScreen
import com.example.sypayy.ui.viewmodel.EditorViewModel
import com.example.sypayy.ui.viewmodel.HomeViewModel
import com.example.sypayy.ui.viewmodel.SettingsViewModel
import com.example.sypayy.ui.viewmodel.StudioViewModelFactory
import kotlinx.serialization.Serializable

@Serializable
sealed interface SypayyRoute {
    @Serializable data object Splash : SypayyRoute
    @Serializable data object Home : SypayyRoute
    @Serializable data object NewProject : SypayyRoute
    @Serializable data object ProjectsLibrary : SypayyRoute
    @Serializable data object Settings : SypayyRoute
    @Serializable data class MainEditor(val projectId: String) : SypayyRoute
    @Serializable data class MediaImport(val asOverlay: Boolean = false) : SypayyRoute
    @Serializable data object AudioLibrary : SypayyRoute
    @Serializable data object TextEditor : SypayyRoute
    @Serializable data object EffectsLibrary : SypayyRoute
    @Serializable data object FiltersLibrary : SypayyRoute
    @Serializable data object Export : SypayyRoute
}

@Composable
fun SypayyNavHost(container: StudioContainer) {
    val navController = rememberNavController()
    val factory = StudioViewModelFactory(container)
    val homeViewModel: HomeViewModel = viewModel(factory = factory)
    val editorViewModel: EditorViewModel = viewModel(factory = factory)
    val settingsViewModel: SettingsViewModel = viewModel(factory = factory)

    NavHost(
        navController = navController,
        startDestination = SypayyRoute.Splash
    ) {
        composable<SypayyRoute.Splash> {
            SplashScreen(
                onFinished = {
                    navController.navigate(SypayyRoute.Home) {
                        popUpTo<SypayyRoute.Splash> { inclusive = true }
                    }
                }
            )
        }

        composable<SypayyRoute.Home> {
            HomeScreen(
                homeViewModel = homeViewModel,
                onOpenNewProject = { navController.navigate(SypayyRoute.NewProject) },
                onOpenProject = { id -> navController.navigate(SypayyRoute.MainEditor(id)) },
                onOpenProjectsLibrary = { navController.navigate(SypayyRoute.ProjectsLibrary) },
                onOpenSettings = { navController.navigate(SypayyRoute.Settings) }
            )
        }

        composable<SypayyRoute.NewProject> {
            NewProjectScreen(
                homeViewModel = homeViewModel,
                onBack = { navController.popBackStack() },
                onProjectCreated = { id ->
                    navController.navigate(SypayyRoute.MainEditor(id)) {
                        popUpTo<SypayyRoute.NewProject> { inclusive = true }
                    }
                }
            )
        }

        composable<SypayyRoute.ProjectsLibrary> {
            ProjectsLibraryScreen(
                homeViewModel = homeViewModel,
                onBack = { navController.popBackStack() },
                onOpenProject = { id -> navController.navigate(SypayyRoute.MainEditor(id)) }
            )
        }

        composable<SypayyRoute.Settings> {
            SettingsScreen(
                settingsViewModel = settingsViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable<SypayyRoute.MainEditor> { entry ->
            val route = entry.toRoute<SypayyRoute.MainEditor>()
            MainEditorScreen(
                projectId = route.projectId,
                editorViewModel = editorViewModel,
                onBackHome = { navController.popBackStack(SypayyRoute.Home, inclusive = false) },
                onOpenMediaImport = { asOverlay -> navController.navigate(SypayyRoute.MediaImport(asOverlay)) },
                onOpenAudioStudio = { navController.navigate(SypayyRoute.AudioLibrary) },
                onOpenTextEditor = { navController.navigate(SypayyRoute.TextEditor) },
                onOpenEffects = { navController.navigate(SypayyRoute.EffectsLibrary) },
                onOpenFilters = { navController.navigate(SypayyRoute.FiltersLibrary) },
                onOpenExport = { navController.navigate(SypayyRoute.Export) }
            )
        }

        composable<SypayyRoute.MediaImport> { entry ->
            val route = entry.toRoute<SypayyRoute.MediaImport>()
            MediaImportScreen(
                editorViewModel = editorViewModel,
                asOverlayMode = route.asOverlay,
                onBack = { navController.popBackStack() },
                onImported = { navController.popBackStack() }
            )
        }

        composable<SypayyRoute.AudioLibrary> {
            AudioLibraryScreen(
                editorViewModel = editorViewModel,
                onBack = { navController.popBackStack() },
                onOpenImportAudio = { navController.navigate(SypayyRoute.MediaImport(asOverlay = false)) }
            )
        }

        composable<SypayyRoute.TextEditor> {
            TextEditorScreen(
                editorViewModel = editorViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable<SypayyRoute.EffectsLibrary> {
            EffectsLibraryScreen(
                editorViewModel = editorViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable<SypayyRoute.FiltersLibrary> {
            FiltersLibraryScreen(
                editorViewModel = editorViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable<SypayyRoute.Export> {
            ExportScreen(
                editorViewModel = editorViewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
