package com.logosforgestudios.romodel.ui.setup

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.logosforgestudios.romodel.engine.io.HardwareReport
import com.logosforgestudios.romodel.engine.io.ProjectStorage
import com.logosforgestudios.romodel.engine.scene.StudioSettings
import com.logosforgestudios.romodel.engine.scene.ThemePreset
import com.logosforgestudios.romodel.engine.scene.UnitSystem
import com.logosforgestudios.romodel.nativebridge.NativeMeshEngine
import com.logosforgestudios.romodel.ui.theme.RoModelTheme
import com.logosforgestudios.romodel.ui.theme.isPcMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

private const val STUDIO_PREFS_NAME = "romodel_studio_settings"
private const val KEY_SETUP_COMPLETE = "setupComplete"

private enum class SetupStep(
    val index: Int,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
) {
    HARDWARE(
        index = 0,
        title = "Hardware & Engine",
        subtitle = "ABI, OpenGL ES 3.0 & C++17 check",
        icon = Icons.Rounded.DeveloperBoard
    ),
    STUDIO_CONFIG(
        index = 1,
        title = "Studio Defaults",
        subtitle = "Units, theme & grid snapping",
        icon = Icons.Rounded.Tune
    )
}

private enum class VerificationState {
    RUNNING,
    PASSED,
    WARNING,
    FAILED
}

private data class SetupDiagnostics(
    val isRunning: Boolean = true,
    val hardwareReport: HardwareReport? = null,
    val supportsOpenGlEs3: Boolean = false,
    val nativeSelfTestPassed: Boolean = false,
    val nativeLibraryLoaded: Boolean = false,
    val nativeEngineInfo: String = "",
    val workspaceInitialized: Boolean = false,
    val workspacePath: String = "",
    val errorMessage: String? = null
)

@Composable
fun SetupScreen(
    initialSettings: StudioSettings,
    onSetupCompleted: (StudioSettings) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentStep by remember { mutableStateOf(SetupStep.HARDWARE) }
    var verificationRunId by remember { mutableIntStateOf(0) }
    var diagnostics by remember { mutableStateOf(SetupDiagnostics(isRunning = true)) }

    var unitSystem by remember(initialSettings) { mutableStateOf(initialSettings.unitSystem) }
    var themePreset by remember(initialSettings) { mutableStateOf(initialSettings.themePreset) }
    var snapToGrid by remember(initialSettings) { mutableStateOf(initialSettings.snapToGrid) }
    var gridStep by remember(initialSettings) { mutableStateOf(initialSettings.gridStep) }
    var angleSnapDeg by remember(initialSettings) { mutableStateOf(initialSettings.angleSnapDeg) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(verificationRunId) {
        diagnostics = SetupDiagnostics(isRunning = true)
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val activityManager =
                    context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val configInfo = activityManager?.deviceConfigurationInfo
                val reqGlEsVersion = configInfo?.reqGlEsVersion ?: 0
                val glEsVersion = configInfo?.glEsVersion ?: "Unknown"
                val supportsGlEs3 = reqGlEsVersion >= 0x30000
                val glRenderer = if (supportsGlEs3) {
                    "OpenGL ES $glEsVersion Hardware Pipeline"
                } else {
                    "OpenGL ES $glEsVersion"
                }

                val selfTestPassed = NativeMeshEngine.selfTest()
                val nativeLoaded = NativeMeshEngine.isNativeLoaded
                val engineInfo = NativeMeshEngine.getEngineInfo()
                val hardware = ProjectStorage.inspectHardware(
                    context = context,
                    glRenderer = glRenderer,
                    glVersion = glEsVersion,
                    nativeOk = selfTestPassed
                )
                val workspaceReady = ProjectStorage.initializeWorkspace(context)
                val workspacePath = ProjectStorage.workspaceRoot(context).absolutePath

                SetupDiagnostics(
                    isRunning = false,
                    hardwareReport = hardware,
                    supportsOpenGlEs3 = supportsGlEs3,
                    nativeSelfTestPassed = selfTestPassed,
                    nativeLibraryLoaded = nativeLoaded,
                    nativeEngineInfo = engineInfo,
                    workspaceInitialized = workspaceReady,
                    workspacePath = workspacePath
                )
            }.getOrElse { throwable ->
                SetupDiagnostics(
                    isRunning = false,
                    errorMessage = throwable.message ?: "Hardware inspection failed"
                )
            }
        }
        diagnostics = result
    }


    BackHandler(enabled = currentStep == SetupStep.STUDIO_CONFIG) {
        currentStep = SetupStep.HARDWARE
    }

    RoModelTheme(preset = themePreset) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .imePadding()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {

                SetupSideRail(
                    modifier = Modifier
                        .weight(0.34f)
                        .fillMaxHeight(),
                    currentStep = currentStep,
                    diagnostics = diagnostics,
                    unitSystem = unitSystem,
                    themePreset = themePreset,
                    snapToGrid = snapToGrid,
                    gridStep = gridStep,
                    angleSnapDeg = angleSnapDeg,
                    onSelectStep = { target ->
                        if (target == SetupStep.HARDWARE || !diagnostics.isRunning) {
                            currentStep = target
                        }
                    }
                )


                ElevatedCard(
                    modifier = Modifier
                        .weight(0.66f)
                        .fillMaxHeight(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    val pcMotion = isPcMotion()
                    AnimatedContent(
                        targetState = currentStep,
                        transitionSpec = {
                            if (pcMotion) {
                                return@AnimatedContent fadeIn(tween(90)) togetherWith fadeOut(tween(70))
                            }
                            val forward = targetState.index >= initialState.index
                            val slideSpring = spring<IntOffset>(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                            if (forward) {
                                (slideInHorizontally(animationSpec = slideSpring) { it / 4 } + fadeIn())
                                    .togetherWith(
                                        slideOutHorizontally(animationSpec = slideSpring) { -it / 4 } + fadeOut()
                                    )
                            } else {
                                (slideInHorizontally(animationSpec = slideSpring) { -it / 4 } + fadeIn())
                                    .togetherWith(
                                        slideOutHorizontally(animationSpec = slideSpring) { it / 4 } + fadeOut()
                                    )
                            }
                        },
                        label = "setup_step_transition"
                    ) { step ->
                        when (step) {
                            SetupStep.HARDWARE -> {
                                HardwareVerificationPane(
                                    diagnostics = diagnostics,
                                    onReRunChecks = { verificationRunId++ },
                                    onContinue = { currentStep = SetupStep.STUDIO_CONFIG }
                                )
                            }

                            SetupStep.STUDIO_CONFIG -> {
                                StudioConfigurationPane(
                                    unitSystem = unitSystem,
                                    themePreset = themePreset,
                                    snapToGrid = snapToGrid,
                                    gridStep = gridStep,
                                    angleSnapDeg = angleSnapDeg,
                                    isSaving = isSaving,
                                    onUnitSystemChange = { selected ->
                                        unitSystem = selected
                                        gridStep = if (selected == UnitSystem.STUDS) 1.0f else 0.5f
                                    },
                                    onThemePresetChange = { themePreset = it },
                                    onSnapToGridChange = { snapToGrid = it },
                                    onGridStepChange = { gridStep = it },
                                    onAngleSnapChange = { angleSnapDeg = it },
                                    onBack = { currentStep = SetupStep.HARDWARE },
                                    onFinish = {
                                        if (!isSaving) {
                                            isSaving = true
                                            val finalSettings = initialSettings.copy(
                                                unitSystem = unitSystem,
                                                themePreset = themePreset,
                                                snapToGrid = snapToGrid,
                                                gridStep = gridStep,
                                                angleSnapDeg = angleSnapDeg,
                                                setupComplete = true
                                            )
                                            scope.launch {
                                                withContext(Dispatchers.IO) {
                                                    ProjectStorage.saveSettings(context, finalSettings)
                                                    context
                                                        .getSharedPreferences(STUDIO_PREFS_NAME, Context.MODE_PRIVATE)
                                                        .edit()
                                                        .putBoolean(KEY_SETUP_COMPLETE, true)
                                                        .apply()
                                                }
                                                isSaving = false
                                                onSetupCompleted(finalSettings)
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupSideRail(
    modifier: Modifier,
    currentStep: SetupStep,
    diagnostics: SetupDiagnostics,
    unitSystem: UnitSystem,
    themePreset: ThemePreset,
    snapToGrid: Boolean,
    gridStep: Float,
    angleSnapDeg: Float,
    onSelectStep: (SetupStep) -> Unit
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.ViewInAr,
                                contentDescription = "RoModel",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "RoModel",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Native Android 3D Studio",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)


                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SetupStep.entries.forEach { step ->
                        val isActive = step == currentStep
                        val isCompleted = step == SetupStep.HARDWARE &&
                            !diagnostics.isRunning &&
                            diagnostics.errorMessage == null
                        StepRailItem(
                            step = step,
                            isActive = isActive,
                            isCompleted = isCompleted,
                            enabled = step == SetupStep.HARDWARE || !diagnostics.isRunning,
                            onClick = { onSelectStep(step) }
                        )
                    }
                }
            }


            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Active Profile",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    SummaryRow(
                        label = "Units",
                        value = if (unitSystem == UnitSystem.STUDS) "Studs (RuStudio)" else "Meters (Metric)"
                    )
                    SummaryRow(
                        label = "Theme",
                        value = themePresetLabel(themePreset)
                    )
                    SummaryRow(
                        label = "Snap",
                        value = if (snapToGrid) {
                            "${formatStep(gridStep)} ${unitSuffix(unitSystem)} / ${angleSnapDeg.toInt()}°"
                        } else {
                            "Free (${formatStep(gridStep)} ${unitSuffix(unitSystem)} grid)"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun StepRailItem(
    step: SetupStep,
    isActive: Boolean,
    isCompleted: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = when {
            isActive -> MaterialTheme.colorScheme.primaryContainer
            isCompleted -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> Color.Transparent
        },
        animationSpec = if (isPcMotion()) tween(90) else spring(stiffness = Spring.StiffnessMediumLow),
        label = "step_rail_bg"
    )
    val scale by animateFloatAsState(
        targetValue = if (isPcMotion() || isActive) 1.0f else 0.98f,
        animationSpec = if (isPcMotion()) {
            tween(90)
        } else {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        },
        label = "step_rail_scale"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = enabled, onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = if (isActive) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
        } else {
            null
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = when {
                    isActive -> MaterialTheme.colorScheme.primary
                    isCompleted -> MaterialTheme.colorScheme.tertiaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                },
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isCompleted && !isActive) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Verified",
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Text(
                            text = "${step.index + 1}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isActive) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isActive) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                Text(
                    text = step.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isActive) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HardwareVerificationPane(
    diagnostics: SetupDiagnostics,
    onReRunChecks: () -> Unit,
    onContinue: () -> Unit
) {
    val report = diagnostics.hardwareReport
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hardware & Native Engine Check",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Live verification of CPU ABI, memory, storage, OpenGL ES 3.0, and C++17 mesh kernel.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                VerificationStatusChip(
                    state = when {
                        diagnostics.isRunning -> VerificationState.RUNNING
                        diagnostics.errorMessage != null -> VerificationState.FAILED
                        diagnostics.supportsOpenGlEs3 &&
                            diagnostics.nativeSelfTestPassed &&
                            diagnostics.workspaceInitialized -> VerificationState.PASSED
                        else -> VerificationState.WARNING
                    },
                    label = when {
                        diagnostics.isRunning -> "Inspecting"
                        diagnostics.errorMessage != null -> "Check Error"
                        diagnostics.supportsOpenGlEs3 &&
                            diagnostics.nativeSelfTestPassed &&
                            diagnostics.workspaceInitialized -> "Ready"
                        else -> "Attention"
                    }
                )
            }

            if (diagnostics.errorMessage != null) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = diagnostics.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }


            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val abiValue = report?.primaryAbi
                    ?: Build.SUPPORTED_ABIS.firstOrNull().orEmpty().ifBlank { "unknown" }
                val abiState = when {
                    diagnostics.isRunning -> VerificationState.RUNNING
                    abiValue in setOf("arm64-v8a", "armeabi-v7a", "x86_64") -> VerificationState.PASSED
                    else -> VerificationState.WARNING
                }
                HardwareMetricCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.DeveloperBoard,
                    title = "CPU Architecture",
                    primaryValue = if (diagnostics.isRunning) "Detecting..." else abiValue,
                    detail = if (report != null) {
                        "${report.cpuCores} cores • ABIs: ${report.abiList}"
                    } else {
                        "Reading processor topology"
                    },
                    state = abiState,
                    chipText = if (diagnostics.isRunning) "Scanning" else abiValue
                )

                val ramState = when {
                    diagnostics.isRunning -> VerificationState.RUNNING
                    (report?.totalRamMb ?: 0L) >= 2048L -> VerificationState.PASSED
                    report != null -> VerificationState.WARNING
                    else -> VerificationState.FAILED
                }
                HardwareMetricCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Memory,
                    title = "System Memory",
                    primaryValue = if (report != null) formatMegabytes(report.totalRamMb) else "Detecting...",
                    detail = if (report != null) {
                        "Available for high-poly meshes & undo history"
                    } else {
                        "Querying ActivityManager memory info"
                    },
                    state = ramState,
                    chipText = when (ramState) {
                        VerificationState.RUNNING -> "Scanning"
                        VerificationState.PASSED -> "Optimal"
                        VerificationState.WARNING -> "Low RAM"
                        VerificationState.FAILED -> "Error"
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val storageState = when {
                    diagnostics.isRunning -> VerificationState.RUNNING
                    diagnostics.workspaceInitialized && (report?.freeStorageMb ?: 0L) >= 256L ->
                        VerificationState.PASSED
                    diagnostics.workspaceInitialized -> VerificationState.WARNING
                    else -> VerificationState.FAILED
                }
                HardwareMetricCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Storage,
                    title = "Workspace Storage",
                    primaryValue = if (report != null) "${formatMegabytes(report.freeStorageMb)} free" else "Detecting...",
                    detail = if (diagnostics.workspaceInitialized) {
                        "Initialized at ${diagnostics.workspacePath}"
                    } else if (diagnostics.isRunning) {
                        "Initializing local project directories"
                    } else {
                        "Workspace directory could not be initialized"
                    },
                    state = storageState,
                    chipText = when (storageState) {
                        VerificationState.RUNNING -> "Preparing"
                        VerificationState.PASSED -> "Initialized"
                        VerificationState.WARNING -> "Low Space"
                        VerificationState.FAILED -> "Unavailable"
                    }
                )

                val glesState = when {
                    diagnostics.isRunning -> VerificationState.RUNNING
                    diagnostics.supportsOpenGlEs3 -> VerificationState.PASSED
                    report != null -> VerificationState.FAILED
                    else -> VerificationState.WARNING
                }
                HardwareMetricCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Speed,
                    title = "OpenGL ES Viewport",
                    primaryValue = if (report != null) "GLES ${report.glVersion}" else "Detecting...",
                    detail = if (report != null && diagnostics.supportsOpenGlEs3) {
                        "${report.glRenderer} verified"
                    } else if (diagnostics.isRunning) {
                        "Checking GPU context capability"
                    } else {
                        "OpenGL ES 3.0 required for hardware viewport"
                    },
                    state = glesState,
                    chipText = when (glesState) {
                        VerificationState.RUNNING -> "Checking"
                        VerificationState.PASSED -> "ES 3.0+"
                        VerificationState.WARNING -> "Unknown"
                        VerificationState.FAILED -> "Unsupported"
                    }
                )
            }


            val nativeState = when {
                diagnostics.isRunning -> VerificationState.RUNNING
                diagnostics.nativeSelfTestPassed && diagnostics.nativeLibraryLoaded -> VerificationState.PASSED
                diagnostics.nativeSelfTestPassed -> VerificationState.WARNING
                else -> VerificationState.FAILED
            }
            HardwareMetricCard(
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Rounded.FolderOpen,
                title = "Native C++17 Mesh Kernel (romodel_native)",
                primaryValue = when {
                    diagnostics.isRunning -> "Running Möller–Trumbore raycast self-test..."
                    diagnostics.nativeSelfTestPassed && diagnostics.nativeLibraryLoaded ->
                        "Native JNI C++17 Self-Test Passed"
                    diagnostics.nativeSelfTestPassed ->
                        "Kotlin Fallback Self-Test Passed (JNI unavailable)"
                    else -> "Mesh Engine Self-Test Failed"
                },
                detail = diagnostics.nativeEngineInfo.ifBlank {
                    "Verifying native ray-triangle picking, area-weighted normals, and sculpt kernels"
                },
                state = nativeState,
                chipText = when (nativeState) {
                    VerificationState.RUNNING -> "Testing"
                    VerificationState.PASSED -> "C++17 Active"
                    VerificationState.WARNING -> "Fallback"
                    VerificationState.FAILED -> "Failed"
                }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))


        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onReRunChecks,
                enabled = !diagnostics.isRunning
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Re-run Checks")
            }

            Button(
                onClick = onContinue,
                enabled = !diagnostics.isRunning,
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp)
            ) {
                Text("Configure Studio")
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun HardwareMetricCard(
    modifier: Modifier,
    icon: ImageVector,
    title: String,
    primaryValue: String,
    detail: String,
    state: VerificationState,
    chipText: String
) {
    val borderColor by animateColorAsState(
        targetValue = when (state) {
            VerificationState.PASSED -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
            VerificationState.WARNING -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            VerificationState.FAILED -> MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
            VerificationState.RUNNING -> MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = if (isPcMotion()) tween(90) else spring(stiffness = Spring.StiffnessMediumLow),
        label = "metric_border"
    )

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                VerificationStatusChip(state = state, label = chipText)
            }

            Text(
                text = primaryValue,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VerificationStatusChip(
    state: VerificationState,
    label: String
) {
    val containerColor by animateColorAsState(
        targetValue = when (state) {
            VerificationState.RUNNING -> MaterialTheme.colorScheme.surfaceContainerHighest
            VerificationState.PASSED -> MaterialTheme.colorScheme.tertiaryContainer
            VerificationState.WARNING -> MaterialTheme.colorScheme.primaryContainer
            VerificationState.FAILED -> MaterialTheme.colorScheme.errorContainer
        },
        animationSpec = if (isPcMotion()) tween(90) else spring(stiffness = Spring.StiffnessMedium),
        label = "chip_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = when (state) {
            VerificationState.RUNNING -> MaterialTheme.colorScheme.onSurfaceVariant
            VerificationState.PASSED -> MaterialTheme.colorScheme.onTertiaryContainer
            VerificationState.WARNING -> MaterialTheme.colorScheme.onPrimaryContainer
            VerificationState.FAILED -> MaterialTheme.colorScheme.onErrorContainer
        },
        animationSpec = if (isPcMotion()) tween(90) else spring(stiffness = Spring.StiffnessMedium),
        label = "chip_fg"
    )

    AssistChip(
        onClick = {},
        enabled = true,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        },
        leadingIcon = {
            when (state) {
                VerificationState.RUNNING -> CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = contentColor
                )
                VerificationState.PASSED -> Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                VerificationState.WARNING -> Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                VerificationState.FAILED -> Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
            }
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = containerColor,
            labelColor = contentColor,
            leadingIconContentColor = contentColor
        ),
        border = null
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioConfigurationPane(
    unitSystem: UnitSystem,
    themePreset: ThemePreset,
    snapToGrid: Boolean,
    gridStep: Float,
    angleSnapDeg: Float,
    isSaving: Boolean,
    onUnitSystemChange: (UnitSystem) -> Unit,
    onThemePresetChange: (ThemePreset) -> Unit,
    onSnapToGridChange: (Boolean) -> Unit,
    onGridStepChange: (Float) -> Unit,
    onAngleSnapChange: (Float) -> Unit,
    onBack: () -> Unit,
    onFinish: () -> Unit
) {
    val scrollState = rememberScrollState()
    val gridStepOptions = remember(unitSystem) {
        if (unitSystem == UnitSystem.STUDS) {
            listOf(0.25f, 0.5f, 1.0f, 2.0f)
        } else {
            listOf(0.1f, 0.25f, 0.5f, 1.0f)
        }
    }
    val angleOptions = remember { listOf(5f, 15f, 30f, 45f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column {
                Text(
                    text = "Studio Configuration",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Set your default scene units, Material You theme, and precision snapping.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }


            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel(icon = Icons.Rounded.Straighten, title = "Unit System")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SelectableOptionCard(
                        modifier = Modifier.weight(1f),
                        title = "Studs (RuStudio / Roblox)",
                        subtitle = "1 stud grid • R6/R15 & .rbxmx ready",
                        selected = unitSystem == UnitSystem.STUDS,
                        onClick = { onUnitSystemChange(UnitSystem.STUDS) }
                    )
                    SelectableOptionCard(
                        modifier = Modifier.weight(1f),
                        title = "Meters (Metric)",
                        subtitle = "1.0 m scale • .glb, .obj & .stl standard",
                        selected = unitSystem == UnitSystem.METERS,
                        onClick = { onUnitSystemChange(UnitSystem.METERS) }
                    )
                }
            }


            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel(icon = Icons.Rounded.Palette, title = "Theme Preset (Live Preview)")
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SelectableOptionCard(
                            modifier = Modifier.weight(1f),
                            title = "Material You",
                            subtitle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                "Wallpaper dynamic colors"
                            } else {
                                "Adaptive Studio fallback"
                            },
                            selected = themePreset == ThemePreset.DYNAMIC_MATERIAL_YOU,
                            onClick = { onThemePresetChange(ThemePreset.DYNAMIC_MATERIAL_YOU) }
                        )
                        SelectableOptionCard(
                            modifier = Modifier.weight(1f),
                            title = "Studio Dark",
                            subtitle = "Obsidian, amber & cyan",
                            selected = themePreset == ThemePreset.STUDIO_DARK,
                            onClick = { onThemePresetChange(ThemePreset.STUDIO_DARK) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SelectableOptionCard(
                            modifier = Modifier.weight(1f),
                            title = "AMOLED Black",
                            subtitle = "Pure #000000 OLED",
                            selected = themePreset == ThemePreset.AMOLED_DARK,
                            onClick = { onThemePresetChange(ThemePreset.AMOLED_DARK) }
                        )
                        SelectableOptionCard(
                            modifier = Modifier.weight(1f),
                            title = "Pro Studio",
                            subtitle = "PC-style grey, blue & orange",
                            selected = themePreset == ThemePreset.PRO_STUDIO,
                            onClick = { onThemePresetChange(ThemePreset.PRO_STUDIO) }
                        )
                    }
                }
            }


            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GridOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Snap to Grid by Default",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Quantize gizmo movement and rotation to crisp increments",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = snapToGrid,
                            onCheckedChange = onSnapToGridChange
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Grid Increment (${unitSuffix(unitSystem)})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                gridStepOptions.forEach { step ->
                                    val selected = abs(gridStep - step) < 0.001f
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onGridStepChange(step) },
                                        label = { Text("${formatStep(step)} ${unitSuffix(unitSystem)}") },
                                        leadingIcon = if (selected) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(FilterChipDefaults.IconSize)
                                                )
                                            }
                                        } else {
                                            null
                                        }
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Rotation Snap",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                angleOptions.forEach { angle ->
                                    val selected = abs(angleSnapDeg - angle) < 0.01f
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onAngleSnapChange(angle) },
                                        label = { Text("${angle.toInt()}°") },
                                        leadingIcon = if (selected) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(FilterChipDefaults.IconSize)
                                                )
                                            }
                                        } else {
                                            null
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))


        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onBack,
                enabled = !isSaving
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Back")
            }

            Button(
                onClick = onFinish,
                enabled = !isSaving,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Saving...")
                } else {
                    Icon(
                        imageVector = Icons.Rounded.RocketLaunch,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Enter RoModel Studio")
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(icon: ImageVector, title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SelectableOptionCard(
    modifier: Modifier,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        animationSpec = if (isPcMotion()) tween(90) else spring(stiffness = Spring.StiffnessMediumLow),
        label = "option_card_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = if (isPcMotion()) tween(90) else spring(stiffness = Spring.StiffnessMediumLow),
        label = "option_card_border"
    )
    val scale by animateFloatAsState(
        targetValue = if (isPcMotion() || selected) 1.0f else 0.985f,
        animationSpec = if (isPcMotion()) {
            tween(90)
        } else {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        },
        label = "option_card_scale"
    )

    ElevatedCard(
        modifier = modifier
            .scale(scale)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.elevatedCardColors(containerColor = containerColor),
        elevation = CardDefaults.elevatedCardElevation(
            defaultElevation = if (selected) 4.dp else 1.dp
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = containerColor,
            border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun themePresetLabel(preset: ThemePreset): String = when (preset) {
    ThemePreset.DYNAMIC_MATERIAL_YOU -> "Material You"
    ThemePreset.STUDIO_DARK -> "Studio Dark"
    ThemePreset.AMOLED_DARK -> "AMOLED Black"
    ThemePreset.DESKTOP -> "Desktop"
    ThemePreset.PRO_STUDIO -> "Pro Studio"
}

private fun unitSuffix(unitSystem: UnitSystem): String = when (unitSystem) {
    UnitSystem.STUDS -> "st"
    UnitSystem.METERS -> "m"
}

private fun formatStep(step: Float): String {
    return if (step == step.toInt().toFloat()) {
        step.toInt().toString()
    } else {
        String.format(Locale.US, "%.2f", step).trimEnd('0').trimEnd('.')
    }
}

private fun formatMegabytes(mb: Long): String {
    return if (mb >= 1024L) {
        String.format(Locale.US, "%.1f GB", mb / 1024.0)
    } else {
        "$mb MB"
    }
}
