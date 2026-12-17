package com.logosforgestudios.romodel.ui.settings

import android.app.ActivityManager
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import com.logosforgestudios.romodel.engine.io.CrashLogger
import com.logosforgestudios.romodel.engine.render.VulkanSafetyGuard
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.logosforgestudios.romodel.engine.scene.FilamentQuality
import com.logosforgestudios.romodel.engine.scene.FilamentShadowType
import com.logosforgestudios.romodel.engine.scene.RenderEngine
import com.logosforgestudios.romodel.engine.scene.StudioSettings
import com.logosforgestudios.romodel.engine.scene.ThemePreset
import com.logosforgestudios.romodel.engine.scene.UnitSystem
import com.logosforgestudios.romodel.nativebridge.NativeMeshEngine
import com.logosforgestudios.romodel.ui.theme.RoModelIcons
import com.logosforgestudios.romodel.ui.theme.isPcMotion
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class SettingsCategory(
    val title: String,
    val subtitle: String,
    val icon: ImageVector
) {
    VIDEO_GRAPHICS(
        title = "Video & Graphics",
        subtitle = "Renderer, resolution, FPS & shadows",
        icon = Icons.Rounded.DisplaySettings
    ),
    VIEWPORT_CONTROLS(
        title = "Viewport & Controls",
        subtitle = "Gizmos, camera, outline & snapping",
        icon = Icons.Rounded.Tune
    ),
    APPEARANCE_WORKSPACE(
        title = "Appearance & Workspace",
        subtitle = "Theme, units, autosave & undo stack",
        icon = Icons.Rounded.Palette
    ),
    SYSTEM_MEMORY(
        title = "System & Memory",
        subtitle = "Heap, RAM, native C++17 & display",
        icon = RoModelIcons.RamChip
    )
}

private data class OutlineColorPreset(
    val label: String,
    val hex: Long
)

private val OUTLINE_COLOR_SWATCHES = listOf(
    OutlineColorPreset("Orange", 0xFFFF8A2BL),
    OutlineColorPreset("Blue", 0xFF528BFFL),
    OutlineColorPreset("Cyan", 0xFF22D3EEL),
    OutlineColorPreset("Mint", 0xFF34D399L),
    OutlineColorPreset("Violet", 0xFFA78BFAL),
    OutlineColorPreset("White", 0xFFFFFFFFL)
)

@Composable
fun SettingsScreen(
    settings: StudioSettings,
    onSettingsChanged: (StudioSettings) -> Unit,
    onBack: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf(SettingsCategory.VIDEO_GRAPHICS) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
        ) {

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = "RoModel Settings",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = selectedCategory.title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                }
            }


            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val railWidth = (maxWidth * 0.27f).coerceIn(168.dp, 210.dp)
                Row(modifier = Modifier.fillMaxSize()) {
                    SettingsCategoryRail(
                        selected = selectedCategory,
                        onSelect = { selectedCategory = it },
                        modifier = Modifier
                            .width(railWidth)
                            .fillMaxHeight()
                    )

                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

                val pcMotion = isPcMotion()
                AnimatedContent(
                    targetState = selectedCategory,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(if (pcMotion) 90 else 160)) togetherWith
                            fadeOut(animationSpec = tween(if (pcMotion) 70 else 120))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    label = "settingsCategoryDetail"
                ) { category ->
                    when (category) {
                        SettingsCategory.VIDEO_GRAPHICS -> VideoGraphicsPane(
                            settings = settings,
                            onSettingsChanged = onSettingsChanged
                        )

                        SettingsCategory.VIEWPORT_CONTROLS -> ViewportControlsPane(
                            settings = settings,
                            onSettingsChanged = onSettingsChanged
                        )

                        SettingsCategory.APPEARANCE_WORKSPACE -> AppearanceWorkspacePane(
                            settings = settings,
                            onSettingsChanged = onSettingsChanged
                        )

                        SettingsCategory.SYSTEM_MEMORY -> SystemMemoryPane()
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun SettingsCategoryRail(
    selected: SettingsCategory,
    onSelect: (SettingsCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "CATEGORIES",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )

            SettingsCategory.entries.forEach { category ->
                val isSelected = category == selected
                val containerColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        Color.Transparent
                    },
                    animationSpec = tween(if (isPcMotion()) 70 else 300),
                    label = "catRailBg"
                )
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(if (isPcMotion()) 70 else 300),
                    label = "catRailFg"
                )

                Surface(
                    onClick = { onSelect(category) },
                    shape = RoundedCornerShape(14.dp),
                    color = containerColor,
                    border = if (isSelected) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = category.icon,
                            contentDescription = category.title,
                            tint = contentColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = category.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = category.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = contentColor.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VideoGraphicsPane(
    settings: StudioSettings,
    onSettingsChanged: (StudioSettings) -> Unit
) {
    val context = LocalContext.current
    val vulkanSafeModeDevice = remember { VulkanSafetyGuard.isVulkanSafeModeDevice() }
    val dm = context.resources.displayMetrics
    val scaledW = (dm.widthPixels * settings.renderScale).roundToInt().coerceAtLeast(1)
    val scaledH = (dm.heightPixels * settings.renderScale).roundToInt().coerceAtLeast(1)

    val backendOptions = remember {
        listOf(
            RenderEngine.FILAMENT_AUTO to "Auto (OpenGL ES)",
            RenderEngine.FILAMENT_VULKAN to "Vulkan",
            RenderEngine.FILAMENT_OPENGL to "OpenGL ES 3.0"
        )
    }
    val resolutionOptions = remember {
        listOf(
            0.50f to "50%",
            0.75f to "75%",
            1.00f to "100% Native"
        )
    }
    val fpsOptions = remember {
        listOf(
            0 to "Unlimited (Max Hz)",
            120 to "120 FPS",
            90 to "90 FPS",
            60 to "60 FPS"
        )
    }
    val qualityOptions = remember {
        listOf(
            FilamentQuality.LOW to "Low",
            FilamentQuality.MEDIUM to "Medium",
            FilamentQuality.HIGH to "High",
            FilamentQuality.ULTRA to "Ultra"
        )
    }
    val shadowTypeOptions = remember {
        listOf(
            FilamentShadowType.PCF to "PCF",
            FilamentShadowType.VSM to "VSM",
            FilamentShadowType.DPCF to "DPCF",
            FilamentShadowType.PCSS to "PCSS"
        )
    }
    val shadowMapOptions = remember {
        listOf(
            512 to "512",
            1024 to "1024",
            2048 to "2048",
            4096 to "4096 Ultra"
        )
    }
    val msaaOptions = remember {
        listOf(
            0 to "Off",
            2 to "2x",
            4 to "4x"
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsPaneHeader(
            title = "Video & Graphics",
            subtitle = "Configure PBR rendering backend, viewport resolution scale, frame pacing, and global Filament pipeline options."
        )


        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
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
                    Column {
                        Text(
                            text = "Google Filament 1.69.5",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${scaledW}×${scaledH} • ${settings.shadowMapSize}px ${settings.shadowType.name} • ${if (settings.targetFps == 0) "Max Hz" else "${settings.targetFps} FPS"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = when (settings.renderEngine) {
                                RenderEngine.FILAMENT_VULKAN -> if (vulkanSafeModeDevice) "VULKAN SAFE" else "VULKAN"
                                RenderEngine.FILAMENT_OPENGL -> "GLES 3.0"
                                RenderEngine.FILAMENT_AUTO -> "AUTO GPU"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val quickPresets = listOf(
                        "Performance" to { s: StudioSettings ->
                            s.copy(renderScale = 0.75f, shadowMapSize = 1024, shadowType = FilamentShadowType.PCF, aoQuality = FilamentQuality.LOW, hdrQuality = FilamentQuality.MEDIUM, msaaSamples = 0, fxaaEnabled = true, ssrEnabled = false)
                        },
                        "Balanced" to { s: StudioSettings ->
                            s.copy(renderScale = 1.0f, shadowMapSize = 2048, shadowType = FilamentShadowType.DPCF, aoQuality = FilamentQuality.MEDIUM, hdrQuality = FilamentQuality.HIGH, msaaSamples = 0, fxaaEnabled = true, ssrEnabled = false)
                        },
                        "Studio High" to { s: StudioSettings ->
                            s.copy(renderScale = 1.0f, shadowMapSize = 2048, shadowType = FilamentShadowType.PCSS, aoQuality = FilamentQuality.HIGH, hdrQuality = FilamentQuality.HIGH, msaaSamples = 2, fxaaEnabled = true, ssrEnabled = true)
                        },
                        "Ultra 4K" to { s: StudioSettings ->
                            s.copy(renderScale = 1.0f, shadowMapSize = 4096, shadowType = FilamentShadowType.PCSS, aoQuality = FilamentQuality.ULTRA, hdrQuality = FilamentQuality.ULTRA, msaaSamples = 4, fxaaEnabled = true, ssrEnabled = true)
                        }
                    )
                    quickPresets.forEach { (presetName, applier) ->
                        Surface(
                            onClick = { onSettingsChanged(applier(settings)) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                            ) {
                                Text(
                                    text = presetName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }


        SettingsCard(
            title = "Graphics Backend",
            subtitle = if (vulkanSafeModeDevice) {
                "Vulkan Safe Mode on this Adreno 6xx device: refraction, SSR, SSAO, bloom, MSAA/TAA and dynamic resolution are disabled on Vulkan after a native driver crash in vkCmdPipelineBarrier. OpenGL keeps full quality. One Vulkan init crash blacklists Vulkan until you tap Vulkan again to retry."
            } else {
                "Select the GPU driver path used by the 3D viewport."
            }
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                backendOptions.forEach { (engine, label) ->
                    val apiIcon = when (engine) {
                        RenderEngine.FILAMENT_VULKAN -> RoModelIcons.Vulkan
                        RenderEngine.FILAMENT_OPENGL -> RoModelIcons.OpenGlEs
                        RenderEngine.FILAMENT_AUTO -> RoModelIcons.AutoGpu
                    }
                    SettingsChoiceChip(
                        label = label,
                        selected = settings.renderEngine == engine,
                        onClick = {
                            if (engine == RenderEngine.FILAMENT_VULKAN) {
                                VulkanSafetyGuard.resetVulkanBlacklist(context)
                            }
                            onSettingsChanged(settings.copy(renderEngine = engine))
                        },
                        icon = apiIcon
                    )
                }
            }
        }


        SettingsCard(
            title = "Render Resolution Scale",
            subtitle = "Idle renders exactly at $scaledW × $scaledH px on a ${dm.widthPixels} × ${dm.heightPixels} display. During drag/orbit it may drop to 60-85% of the selected scale, then restores."
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                resolutionOptions.forEach { (scale, label) ->
                    val isSelected = abs(settings.renderScale - scale) < 0.05f
                    val previewW = (dm.widthPixels * scale).roundToInt()
                    val previewH = (dm.heightPixels * scale).roundToInt()
                    SettingsChoiceChip(
                        label = "$label ($previewW × $previewH)",
                        selected = isSelected,
                        onClick = { onSettingsChanged(settings.copy(renderScale = scale)) },
                        icon = RoModelIcons.Resolution
                    )
                }
            }
        }


        SettingsCard(
            title = "Frame Rate Target",
            subtitle = "Cap viewport refresh rate or run unlocked at maximum display Hz."
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                fpsOptions.forEach { (fps, label) ->
                    SettingsChoiceChip(
                        label = label,
                        selected = settings.targetFps == fps,
                        onClick = { onSettingsChanged(settings.copy(targetFps = fps)) }
                    )
                }
            }
        }


        SettingsCard(
            title = "HDR Color Buffer Quality",
            subtitle = "Precision of the floating-point HDR render target used for lighting and post-processing."
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                qualityOptions.forEach { (quality, label) ->
                    SettingsChoiceChip(
                        label = label,
                        selected = settings.hdrQuality == quality,
                        onClick = { onSettingsChanged(settings.copy(hdrQuality = quality)) }
                    )
                }
            }
        }


        SettingsCard(
            title = "Shadows",
            subtitle = "Configure Filament shadow filtering algorithm and shadow map resolution."
        ) {
            Text(
                text = "Shadow Type",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                shadowTypeOptions.forEach { (type, label) ->
                    SettingsChoiceChip(
                        label = label,
                        selected = settings.shadowType == type,
                        onClick = { onSettingsChanged(settings.copy(shadowType = type)) }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            Text(
                text = "Shadow Map Size",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                shadowMapOptions.forEach { (size, label) ->
                    SettingsChoiceChip(
                        label = label,
                        selected = settings.shadowMapSize == size,
                        onClick = { onSettingsChanged(settings.copy(shadowMapSize = size)) },
                        icon = RoModelIcons.ShadowMap
                    )
                }
            }
        }


        SettingsCard(
            title = "Anti-Aliasing & Post-Pipeline",
            subtitle = "Control hardware MSAA, post-process anti-aliasing, and temporal dithering."
        ) {
            Text(
                text = "MSAA",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                msaaOptions.forEach { (samples, label) ->
                    SettingsChoiceChip(
                        label = label,
                        selected = settings.msaaSamples == samples,
                        onClick = { onSettingsChanged(settings.copy(msaaSamples = samples)) }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            SettingsInlineToggleRow(
                title = "FXAA",
                subtitle = "Fast approximate anti-aliasing pass for smoothing high-contrast edges",
                checked = settings.fxaaEnabled,
                onCheckedChange = { checked -> onSettingsChanged(settings.copy(fxaaEnabled = checked)) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            SettingsInlineToggleRow(
                title = "TAA (Temporal AA)",
                subtitle = "Temporal anti-aliasing using sub-pixel jitter and frame history reprojection",
                checked = settings.taaEnabled,
                onCheckedChange = { checked -> onSettingsChanged(settings.copy(taaEnabled = checked)) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            SettingsInlineToggleRow(
                title = "Temporal Dithering",
                subtitle = "Reduce color banding in smooth gradients and dark studio backdrops",
                checked = settings.ditheringEnabled,
                onCheckedChange = { checked -> onSettingsChanged(settings.copy(ditheringEnabled = checked)) }
            )
        }


        SettingsCard(
            title = "Ambient Occlusion & Reflections",
            subtitle = "Configure screen-space occlusion quality, reflections, and culling optimizations."
        ) {
            Text(
                text = "AO Quality",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                qualityOptions.forEach { (quality, label) ->
                    SettingsChoiceChip(
                        label = label,
                        selected = settings.aoQuality == quality,
                        onClick = { onSettingsChanged(settings.copy(aoQuality = quality)) }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            SettingsInlineToggleRow(
                title = "Screen-Space Reflections (SSR)",
                subtitle = "Enable real-time glossy screen-space reflections across PBR materials",
                checked = settings.ssrEnabled,
                onCheckedChange = { checked -> onSettingsChanged(settings.copy(ssrEnabled = checked)) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            SettingsInlineToggleRow(
                title = "Guard Band",
                subtitle = "Render an extended border margin to reduce screen-edge SSAO and SSR artifacts",
                checked = settings.guardBandEnabled,
                onCheckedChange = { checked -> onSettingsChanged(settings.copy(guardBandEnabled = checked)) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            SettingsInlineToggleRow(
                title = "Frustum Culling",
                subtitle = "Skip rendering objects outside the active camera view frustum",
                checked = settings.frustumCullingEnabled,
                onCheckedChange = { checked -> onSettingsChanged(settings.copy(frustumCullingEnabled = checked)) }
            )
        }


        SettingsToggleCard(
            title = "Show Live FPS & Stats Overlay",
            subtitle = "Display live frame rate, vertex count, and triangle count in the top-left of the viewport.",
            checked = settings.showStatsOverlay,
            onCheckedChange = { checked ->
                onSettingsChanged(settings.copy(showStatsOverlay = checked))
            }
        )
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ViewportControlsPane(
    settings: StudioSettings,
    onSettingsChanged: (StudioSettings) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsPaneHeader(
            title = "Viewport & Controls",
            subtitle = "Tune touch sensitivity, selection outline appearance, and floor grid snapping."
        )


        SettingsCard(
            title = "Touch & Camera Sensitivity",
            subtitle = "Adjust responsiveness of transform gizmos and camera orbiting."
        ) {
            SettingsSliderRow(
                label = "Gizmo Sensitivity",
                value = settings.gizmoSensitivity.coerceIn(0.25f, 2.5f),
                valueRange = 0.25f..2.5f,
                valueText = String.format(Locale.US, "%.2fx", settings.gizmoSensitivity),
                onValueChange = { v -> onSettingsChanged(settings.copy(gizmoSensitivity = v)) }
            )
            SettingsSliderRow(
                label = "Camera Orbit Sensitivity",
                value = settings.orbitSensitivity.coerceIn(0.25f, 2.5f),
                valueRange = 0.25f..2.5f,
                valueText = String.format(Locale.US, "%.2fx", settings.orbitSensitivity),
                onValueChange = { v -> onSettingsChanged(settings.copy(orbitSensitivity = v)) }
            )
        }


        SettingsCard(
            title = "Selection Outline",
            subtitle = "Customize the highlight color and thickness around selected 3D objects."
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OUTLINE_COLOR_SWATCHES.forEach { swatch ->
                    val selected = settings.outlineColorHex == swatch.hex
                    val swatchColor = Color(swatch.hex)
                    Surface(
                        onClick = { onSettingsChanged(settings.copy(outlineColorHex = swatch.hex)) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = if (swatch.hex == 0xFFFFFFFFL) Color.Black else Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                            Text(
                                text = swatch.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            SettingsSliderRow(
                label = "Outline Thickness",
                value = settings.outlineThickness.coerceIn(0.5f, 2.5f),
                valueRange = 0.5f..2.5f,
                valueText = String.format(Locale.US, "%.2fx", settings.outlineThickness),
                onValueChange = { v -> onSettingsChanged(settings.copy(outlineThickness = v)) }
            )
        }


        SettingsCard(
            title = "Grid & Snapping",
            subtitle = "Control floor grid visibility and incremental transform snap precision."
        ) {
            SettingsInlineToggleRow(
                title = "Show Floor Grid",
                subtitle = "Render world-space XZ reference grid on the ground plane",
                checked = settings.showGrid,
                onCheckedChange = { checked -> onSettingsChanged(settings.copy(showGrid = checked)) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            SettingsInlineToggleRow(
                title = "Grid Snap",
                subtitle = "Quantize gizmo movement and rotation to snap increments",
                checked = settings.snapToGrid,
                onCheckedChange = { checked -> onSettingsChanged(settings.copy(snapToGrid = checked)) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            SettingsSliderRow(
                label = "Grid Step",
                value = settings.gridStep.coerceIn(0.1f, 2.0f),
                valueRange = 0.1f..2.0f,
                valueText = String.format(Locale.US, "%.2f", settings.gridStep),
                onValueChange = { v ->
                    val quantized = (v * 20f).roundToInt() / 20f
                    onSettingsChanged(settings.copy(gridStep = quantized.coerceIn(0.1f, 2.0f)))
                }
            )
            SettingsSliderRow(
                label = "Angle Snap",
                value = settings.angleSnapDeg.coerceIn(5f, 45f),
                valueRange = 5f..45f,
                valueText = "${settings.angleSnapDeg.roundToInt()}°",
                onValueChange = { v ->
                    val snapped = ((v / 5f).roundToInt() * 5).coerceIn(5, 45).toFloat()
                    onSettingsChanged(settings.copy(angleSnapDeg = snapped))
                }
            )
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceWorkspacePane(
    settings: StudioSettings,
    onSettingsChanged: (StudioSettings) -> Unit
) {
    val themeOptions = remember {
        listOf(
            ThemePreset.DYNAMIC_MATERIAL_YOU to "Material You",
            ThemePreset.STUDIO_DARK to "Studio Dark",
            ThemePreset.AMOLED_DARK to "AMOLED Dark",
            ThemePreset.DESKTOP to "Desktop",
            ThemePreset.PRO_STUDIO to "Pro Studio"
        )
    }
    val unitOptions = remember {
        listOf(
            UnitSystem.METERS to "Meters",
            UnitSystem.STUDS to "Studs"
        )
    }
    val autosaveOptions = remember {
        listOf(
            0 to "Off",
            30 to "30s",
            60 to "1 min",
            120 to "2 min",
            300 to "5 min"
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsPaneHeader(
            title = "Appearance & Workspace",
            subtitle = "Customize interface palette, measurement units, autosave cadence, and undo history."
        )


        SettingsCard(
            title = "Theme & Dynamic Color",
            subtitle = "Choose the visual palette across Project Hub, Studio workspace, and Settings."
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val themeCards = listOf(
                    Triple(ThemePreset.DYNAMIC_MATERIAL_YOU, "Material You", "Wallpaper palette (Default)"),
                    Triple(ThemePreset.STUDIO_DARK, "Studio Dark", "Neutral slate workspace"),
                    Triple(ThemePreset.AMOLED_DARK, "AMOLED Black", "True black OLED contrast"),
                    Triple(ThemePreset.DESKTOP, "Desktop", "Compact PC-style panels"),
                    Triple(ThemePreset.PRO_STUDIO, "Pro Studio", "PC-style grey, blue & orange")
                )
                val swatches = listOf(
                    listOf(Color(0xFF8AB4F8), Color(0xFF1F2430), Color(0xFFA8C7FA)),
                    listOf(Color(0xFF5C8DF6), Color(0xFF17191E), Color(0xFF90A4AE)),
                    listOf(Color(0xFF64B5F6), Color(0xFF000000), Color(0xFF121212)),
                    listOf(Color(0xFF5B9BE6), Color(0xFF2B2B2B), Color(0xFF454545)),
                    listOf(Color(0xFF6FA8DC), Color(0xFF232323), Color(0xFFF2994A))
                )
                themeCards.chunked(3).forEachIndexed { rowIndex, rowCards ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowCards.forEachIndexed { columnIndex, (preset, label, desc) ->
                            val idx = rowIndex * 3 + columnIndex
                            val selected = settings.themePreset == preset
                            Surface(
                                onClick = { onSettingsChanged(settings.copy(themePreset = preset)) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    if (selected) 2.dp else 1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        swatches[idx].forEach { c ->
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(c)
                                            )
                                        }
                                    }
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                        repeat(3 - rowCards.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }


        SettingsCard(
            title = "Default Units",
            subtitle = "Measurement system applied when creating new 3D scenes."
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                unitOptions.forEach { (unit, label) ->
                    SettingsChoiceChip(
                        label = label,
                        selected = settings.unitSystem == unit,
                        onClick = { onSettingsChanged(settings.copy(unitSystem = unit)) }
                    )
                }
            }
        }


        SettingsCard(
            title = "Autosave Interval",
            subtitle = "Automatically persist active scene edits in the background."
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                autosaveOptions.forEach { (sec, label) ->
                    SettingsChoiceChip(
                        label = label,
                        selected = settings.autosaveIntervalSec == sec,
                        onClick = { onSettingsChanged(settings.copy(autosaveIntervalSec = sec)) }
                    )
                }
            }
        }


        SettingsCard(
            title = "Undo History Limit",
            subtitle = "Maximum number of undoable scene snapshots retained in memory."
        ) {
            SettingsSliderRow(
                label = "Max Undo Steps",
                value = settings.undoHistoryLimit.coerceIn(10, 200).toFloat(),
                valueRange = 10f..200f,
                valueText = "${settings.undoHistoryLimit} steps",
                onValueChange = { v ->
                    val rounded = ((v / 10f).roundToInt() * 10).coerceIn(10, 200)
                    onSettingsChanged(settings.copy(undoHistoryLimit = rounded))
                }
            )
        }
    }
}


private data class MemorySnapshot(
    val appHeapUsedMb: Float,
    val appHeapMaxMb: Float,
    val deviceRamUsedGb: Float,
    val deviceRamTotalGb: Float,
    val lowMemory: Boolean
)

private fun readMemorySnapshot(context: Context): MemorySnapshot {
    val runtime = Runtime.getRuntime()
    val usedBytes = (runtime.totalMemory() - runtime.freeMemory()).coerceAtLeast(0L)
    val maxBytes = runtime.maxMemory().coerceAtLeast(1L)
    val appHeapUsedMb = usedBytes / (1024f * 1024f)
    val appHeapMaxMb = maxBytes / (1024f * 1024f)

    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    am?.getMemoryInfo(memInfo)
    val totalGb = memInfo.totalMem / (1024f * 1024f * 1024f)
    val availGb = memInfo.availMem / (1024f * 1024f * 1024f)
    val usedGb = (totalGb - availGb).coerceAtLeast(0f)

    return MemorySnapshot(
        appHeapUsedMb = appHeapUsedMb,
        appHeapMaxMb = appHeapMaxMb,
        deviceRamUsedGb = usedGb,
        deviceRamTotalGb = totalGb,
        lowMemory = memInfo.lowMemory
    )
}

@Composable
private fun SystemMemoryPane() {
    val context = LocalContext.current
    val dm = context.resources.displayMetrics
    var refreshTick by remember { mutableIntStateOf(0) }
    var snapshot by remember { mutableStateOf(readMemorySnapshot(context)) }
    val engineInfo = remember { NativeMeshEngine.getEngineInfo() }

    LaunchedEffect(refreshTick) {
        snapshot = readMemorySnapshot(context)
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(2000L)
            snapshot = readMemorySnapshot(context)
        }
    }

    val heapProgress = (snapshot.appHeapUsedMb / snapshot.appHeapMaxMb.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val ramProgress = if (snapshot.deviceRamTotalGb > 0f) {
        (snapshot.deviceRamUsedGb / snapshot.deviceRamTotalGb).coerceIn(0f, 1f)
    } else {
        0f
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsPaneHeader(
            title = "System & Memory",
            subtitle = "Live app heap usage, device RAM telemetry, native C++17 engine diagnostics, and screen metrics."
        )


        SettingsCard(
            title = "Memory Consumption Monitor",
            subtitle = if (snapshot.lowMemory) {
                "System reports low available memory — consider freeing memory."
            } else {
                "Live JVM heap and system RAM utilization (auto-refreshes every 2s)."
            }
        ) {

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "App Heap (Runtime)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "%.1f MB / %.0f MB (%d%%)",
                            snapshot.appHeapUsedMb,
                            snapshot.appHeapMaxMb,
                            (heapProgress * 100f).roundToInt()
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                LinearProgressIndicator(
                    progress = { heapProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (heapProgress > 0.85f) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    strokeCap = StrokeCap.Round
                )
            }

            Spacer(modifier = Modifier.height(6.dp))


            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Device RAM (System)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "%.2f GB / %.2f GB (%d%%)",
                            snapshot.deviceRamUsedGb,
                            snapshot.deviceRamTotalGb,
                            (ramProgress * 100f).roundToInt()
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                LinearProgressIndicator(
                    progress = { ramProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (ramProgress > 0.88f) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.tertiary
                    },
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    strokeCap = StrokeCap.Round
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = {
                        System.gc()
                        refreshTick++
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CleaningServices,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Refresh / Free Memory",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                IconButton(
                    onClick = { refreshTick++ },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh Memory Stats",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }


        SettingsCard(
            title = "Native C++17 Core",
            subtitle = if (NativeMeshEngine.isNativeLoaded) {
                "JNI native mesh library loaded and active."
            } else {
                "Running deterministic Kotlin fallback engine."
            }
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = engineInfo,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }


        SettingsCard(
            title = "Screen Display Metrics",
            subtitle = "Active display dimensions and pixel density reported by Android."
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Display Resolution & Density",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${dm.widthPixels} × ${dm.heightPixels} px @ ${dm.densityDpi} dpi",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Density Scale Factor",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = String.format(Locale.US, "%.2fx", dm.density),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        CrashLogsCard()
        OpenSourceLicensesCard()
    }
}

@Composable
private fun CrashLogsCard() {
    val context = LocalContext.current
    var logVersion by remember { mutableIntStateOf(0) }
    var showLogDialog by remember { mutableStateOf(false) }
    val crashLogs = remember(logVersion) {
        runCatching { CrashLogger.listCrashLogs(context) }.getOrDefault(emptyList())
    }
    val latestText = remember(logVersion, showLogDialog) {
        if (showLogDialog) {
            runCatching {
                CrashLogger.getLatestCrashLog(context)?.readText()?.take(16000)
            }.getOrNull() ?: "No crash logs recorded."
        } else {
            ""
        }
    }

    SettingsCard(
        title = "Crash Logs & Diagnostics",
        subtitle = if (crashLogs.isEmpty()) {
            "No crashes recorded. New logs append to ${CrashLogger.downloadsLogPathLabel()}."
        } else {
            "${crashLogs.size} crash log(s). Also appended to ${CrashLogger.downloadsLogPathLabel()}."
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = { showLogDialog = true },
                enabled = crashLogs.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) {
                Text("View Latest Log", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = {
                    runCatching {
                        CrashLogger.listCrashLogs(context).forEach { it.delete() }
                        CrashLogger.clearLatestCrash(context)
                    }
                    logVersion++
                },
                enabled = crashLogs.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) {
                Text("Clear Logs", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }

    if (showLogDialog) {
        AlertDialog(
            onDismissRequest = { showLogDialog = false },
            title = {
                Text(
                    text = "Latest Crash Log",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = latestText,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showLogDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}


@Composable
private fun SettingsPaneHeader(
    title: String,
    subtitle: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            content()
        }
    }
}

@Composable
private fun SettingsChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector? = null
) {
    val leadIcon = icon ?: if (selected) Icons.Rounded.Check else null
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        },
        leadingIcon = if (leadIcon != null) {
            {
                Icon(
                    imageVector = leadIcon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            null
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    )
}

@Composable
private fun SettingsToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

@Composable
private fun SettingsInlineToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun SettingsSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun OpenSourceLicensesCard() {
    val context = LocalContext.current
    var showDialog by remember { mutableStateOf(false) }
    val noticesText = remember(showDialog) {
        if (showDialog) {
            runCatching {
                context.assets.open("THIRD_PARTY_NOTICES.md").bufferedReader().use { it.readText() }
            }.getOrElse { "Third-party license notices could not be loaded." }
        } else {
            ""
        }
    }

    SettingsCard(
        title = "Open Source Licenses & Trademarks",
        subtitle = "Third-party software notices, shader attributions, and trademark disclaimers."
    ) {
        FilledTonalButton(
            onClick = { showDialog = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("View Third-Party Notices")
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = {
                Text(
                    text = "Third-Party Notices & Trademarks",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = noticesText,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}
