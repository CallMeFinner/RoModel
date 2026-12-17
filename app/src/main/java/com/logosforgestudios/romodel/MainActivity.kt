package com.logosforgestudios.romodel

import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.logosforgestudios.romodel.engine.io.CrashLogger
import com.logosforgestudios.romodel.engine.io.ProjectStorage
import com.logosforgestudios.romodel.engine.render.DisplayModeOption
import com.logosforgestudios.romodel.engine.render.FrameRatePolicy
import com.logosforgestudios.romodel.engine.scene.StudioSettings
import com.logosforgestudios.romodel.engine.scene.ThemePreset
import com.logosforgestudios.romodel.ui.hub.ProjectHubScreen
import com.logosforgestudios.romodel.ui.settings.SettingsScreen
import com.logosforgestudios.romodel.ui.setup.SetupScreen
import com.logosforgestudios.romodel.ui.studio.StudioScreen
import com.logosforgestudios.romodel.ui.studio.StudioViewModel
import com.logosforgestudios.romodel.ui.theme.RoModelTheme
import kotlinx.coroutines.launch

private sealed interface AppDestination {
    data object Setup : AppDestination
    data object ProjectHub : AppDestination
    data class Studio(val projectId: String) : AppDestination
}

class MainActivity : ComponentActivity() {

    private var currentTargetFps: Int = FrameRatePolicy.UNLIMITED_TARGET_FPS

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        CrashLogger.install(applicationContext)

        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        enableEdgeToEdge()
        configureImmersiveFullscreen()
        currentTargetFps = ProjectStorage.loadSettings(this).targetFps
        applyDisplayRefreshRate(currentTargetFps)

        setContent {
            RoModelRoot(onTargetFpsChanged = { targetFps ->
                applyDisplayRefreshRate(targetFps)
            })
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            configureImmersiveFullscreen()
            applyDisplayRefreshRate(currentTargetFps)
        }
    }

    override fun onResume() {
        super.onResume()
        applyDisplayRefreshRate(currentTargetFps)
    }

    private fun configureImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    @Suppress("DEPRECATION")
    private fun applyDisplayRefreshRate(targetFps: Int) {
        currentTargetFps = targetFps
        runCatching {
            val activeDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                windowManager.defaultDisplay
            } ?: return
            val currentMode = activeDisplay.mode
            val modes = activeDisplay.supportedModes.map { mode ->
                DisplayModeOption(
                    modeId = mode.modeId,
                    physicalWidth = mode.physicalWidth,
                    physicalHeight = mode.physicalHeight,
                    refreshRate = mode.refreshRate
                )
            }
            val selectedMode = FrameRatePolicy.selectMode(
                targetFps = targetFps,
                modes = modes,
                currentWidth = currentMode.physicalWidth,
                currentHeight = currentMode.physicalHeight
            )
            val desiredRate = FrameRatePolicy.desiredSurfaceFrameRate(
                targetFps = targetFps,
                modes = modes,
                currentWidth = currentMode.physicalWidth,
                currentHeight = currentMode.physicalHeight
            )
            val lp = window.attributes
            val desiredModeId = selectedMode?.modeId ?: 0
            if (lp.preferredDisplayModeId != desiredModeId ||
                lp.preferredRefreshRate != desiredRate
            ) {
                lp.preferredDisplayModeId = desiredModeId
                lp.preferredRefreshRate = desiredRate
                window.attributes = lp
            }
        }
    }
}

@Composable
private fun RoModelRoot(onTargetFpsChanged: (Int) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val studioViewModel: StudioViewModel = viewModel()

    var settings by remember {
        mutableStateOf(ProjectStorage.loadSettings(context))
    }
    var activeProjectId by rememberSaveable { mutableStateOf<String?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var crashText by remember {
        mutableStateOf(
            runCatching {
                CrashLogger.getLatestCrashLog(context)?.readText()?.take(1800)
            }.getOrNull()
        )
    }

    LaunchedEffect(Unit) {
        studioViewModel.applySettings(settings)
    }

    LaunchedEffect(settings.targetFps) {
        onTargetFpsChanged(settings.targetFps)
    }

    LaunchedEffect(activeProjectId) {
        val pid = activeProjectId
        if (pid != null && studioViewModel.uiState.value.scene.metadata.id != pid) {
            studioViewModel.loadProject(pid)
        }
    }

    DisposableEffect(lifecycleOwner, activeProjectId) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                if (activeProjectId != null) {
                    studioViewModel.pauseForLifecycle()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    BackHandler(enabled = showSettings) {
        showSettings = false
    }

    BackHandler(enabled = !showSettings && activeProjectId != null) {
        coroutineScope.launch {
            studioViewModel.saveProjectAndAwait()
            activeProjectId = null
        }
    }

    val destination: AppDestination = when {
        !settings.setupComplete -> AppDestination.Setup
        activeProjectId == null -> AppDestination.ProjectHub
        else -> AppDestination.Studio(activeProjectId!!)
    }

    RoModelTheme(preset = settings.themePreset) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AnimatedContent(
                    targetState = destination,
                    transitionSpec = {
                        if (settings.themePreset == ThemePreset.PRO_STUDIO) {
                            fadeIn(animationSpec = tween(90)) togetherWith
                                fadeOut(animationSpec = tween(70))
                        } else {
                            (fadeIn(animationSpec = tween(220)) +
                                scaleIn(initialScale = 0.98f, animationSpec = tween(220))) togetherWith
                                (fadeOut(animationSpec = tween(180)) +
                                    scaleOut(targetScale = 1.01f, animationSpec = tween(180)))
                        }
                    },
                    label = "RoModelRootNavigation"
                ) { target ->
                    when (target) {
                        is AppDestination.Setup -> {
                            SetupScreen(
                                initialSettings = settings,
                                onSetupCompleted = { completedSettings ->
                                    ProjectStorage.saveSettings(context, completedSettings)
                                    settings = completedSettings
                                    studioViewModel.applySettings(completedSettings)
                                }
                            )
                        }

                        is AppDestination.ProjectHub -> {
                            ProjectHubScreen(
                                settings = settings,
                                onOpenProject = { projectId ->
                                    studioViewModel.loadProject(projectId)
                                    activeProjectId = projectId
                                },
                                onSettingsChanged = { updatedSettings: StudioSettings ->
                                    ProjectStorage.saveSettings(context, updatedSettings)
                                    settings = updatedSettings
                                    studioViewModel.applySettings(updatedSettings)
                                },
                                onOpenSettings = { showSettings = true }
                            )
                        }

                        is AppDestination.Studio -> {
                            StudioScreen(
                                viewModel = studioViewModel,
                                settings = settings,
                                onSettingsChanged = { updatedSettings: StudioSettings ->
                                    ProjectStorage.saveSettings(context, updatedSettings)
                                    settings = updatedSettings
                                    studioViewModel.applySettings(updatedSettings)
                                },
                                onOpenSettings = { showSettings = true },
                                onBackToHub = {
                                    coroutineScope.launch {
                                        studioViewModel.saveProjectAndAwait()
                                        activeProjectId = null
                                    }
                                }
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showSettings,
                    enter = if (settings.themePreset == ThemePreset.PRO_STUDIO) {
                        fadeIn(animationSpec = tween(90))
                    } else {
                        slideInHorizontally(
                            initialOffsetX = { it },
                            animationSpec = tween(220)
                        ) + fadeIn(animationSpec = tween(180))
                    },
                    exit = if (settings.themePreset == ThemePreset.PRO_STUDIO) {
                        fadeOut(animationSpec = tween(70))
                    } else {
                        slideOutHorizontally(
                            targetOffsetX = { it },
                            animationSpec = tween(200)
                        ) + fadeOut(animationSpec = tween(150))
                    }
                ) {
                    SettingsScreen(
                        settings = settings,
                        onSettingsChanged = { updatedSettings: StudioSettings ->
                            ProjectStorage.saveSettings(context, updatedSettings)
                            settings = updatedSettings
                            studioViewModel.applySettings(updatedSettings)
                        },
                        onBack = { showSettings = false }
                    )
                }
            }
        }

        crashText?.let { text ->
            AlertDialog(
                onDismissRequest = {
                    CrashLogger.clearLatestCrash(context)
                    crashText = null
                },
                title = { Text("Previous Session Crash Report") },
                text = {
                    Text(
                        text = text,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            CrashLogger.clearLatestCrash(context)
                            crashText = null
                        }
                    ) {
                        Text("Dismiss")
                    }
                }
            )
        }
    }
}
