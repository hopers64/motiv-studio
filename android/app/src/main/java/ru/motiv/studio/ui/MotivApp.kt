package ru.motiv.studio.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.motiv.studio.AppServices
import ru.motiv.studio.editor.EditorViewModel
import ru.motiv.studio.model.AppScreen
import ru.motiv.studio.model.ThemeMode
import ru.motiv.studio.ui.theme.MotivTheme
import ru.motiv.studio.ui.theme.SunlitPalette

/**
 * Root of МОТИВ 2.0. Sunlit screens (boot, home, profile, works, templates, help) stay light in the
 * default hybrid theme; editor, AI Studio, settings and update centre use the Graphite palette.
 */
@Composable
fun MotivApp(viewModel: EditorViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    AppServicesContextHolder.context = LocalContext.current.applicationContext
    AppServicesHolder.message = { text -> viewModel.postMessage(text) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(viewModel, lifecycleOwner) {
        // Bitmap memory hygiene: previews are derivable caches. Drop them while the app is hidden
        // or the OS reports moderate pressure, and rebuild them on the next visible frame.
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                Lifecycle.Event.ON_START -> viewModel.onAppForegrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        val trimCallback: (Int) -> Unit = { level -> viewModel.onTrimMemory(level) }
        AppServices.onTrimMemory = trimCallback
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (AppServices.onTrimMemory === trimCallback) AppServices.onTrimMemory = null
        }
    }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        val message = state.message
        if (message != null) {
            snackbar.showSnackbar(message)
            viewModel.clearMessage()
        }
    }
    val darkScreen = when (state.screen) {
        AppScreen.EDITOR, AppScreen.SETTINGS, AppScreen.AI_STUDIO, AppScreen.UPDATES -> true
        else -> false
    }
    val palette = paletteFor(state.settings.themeMode, darkScreen)
    Box(Modifier.fillMaxSize().background(if (state.bootVisible) SunlitPalette.bg else palette.bg)) {
        if (state.bootVisible) {
            MotivTheme(SunlitPalette) { BootScreen { viewModel.finishBoot() } }
        } else {
            MotivTheme(palette) {
                BackHandler(enabled = state.aiTool != null || (state.screen != AppScreen.MAIN && state.screen != AppScreen.EDITOR)) {
                    if (state.aiTool != null) viewModel.cancelAi()
                    else viewModel.goBack()
                }
                AnimatedContent(
                    targetState = state.screen,
                    transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(160)) },
                    label = "motiv-screen"
                ) { screen ->
                    when (screen) {
                        AppScreen.MAIN -> HomeScreen(state, viewModel)
                        AppScreen.EDITOR -> EditorScreen(state, viewModel, palette)
                        AppScreen.PROFILE -> ProfileScreen(state, viewModel, palette)
                        AppScreen.ACCOUNT -> AccountScreen(state, viewModel, palette)
                        AppScreen.WORKS -> WorksScreen(state, viewModel, palette)
                        AppScreen.TEMPLATES -> TemplatesScreen(state, viewModel, palette)
                        AppScreen.AI_STUDIO -> AiStudioScreen(state, viewModel, palette)
                        AppScreen.SETTINGS -> SettingsScreen(state, viewModel, palette)
                        AppScreen.HELP -> HelpScreen(palette, viewModel)
                        AppScreen.ABOUT -> AboutScreen(state, palette, viewModel)
                        AppScreen.UPDATES -> UpdatesScreen(state, viewModel, palette)
                    }
                }
                Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding()) { SnackbarHost(snackbar) }
            }
        }
    }
}
