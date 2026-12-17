package com.logosforgestudios.romodel.engine.render

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.util.Log
import android.view.Choreographer
import android.view.MotionEvent
import android.view.Surface
import android.view.SurfaceView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.filament.Box
import com.google.android.filament.Camera
import com.google.android.filament.ColorGrading
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Filament
import com.google.android.filament.IndexBuffer
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Material
import com.google.android.filament.MaterialInstance
import com.google.android.filament.RenderableManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.Skybox
import com.google.android.filament.SwapChain
import com.google.android.filament.Texture
import com.google.android.filament.ToneMapper
import com.google.android.filament.VertexBuffer
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.DisplayHelper
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.MaterialProvider
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.google.android.filament.utils.Utils
import com.logosforgestudios.romodel.engine.io.CrashLogger
import com.logosforgestudios.romodel.engine.io.ModelExchange
import com.logosforgestudios.romodel.engine.math.Mat4
import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.math.Vec4
import com.logosforgestudios.romodel.engine.mesh.ScalpPaintMode
import com.logosforgestudios.romodel.engine.scene.EnvironmentPreset
import com.logosforgestudios.romodel.engine.scene.FilamentAoType
import com.logosforgestudios.romodel.engine.scene.FilamentBloomBlendMode
import com.logosforgestudios.romodel.engine.scene.FilamentQuality
import com.logosforgestudios.romodel.engine.scene.FilamentShadowType
import com.logosforgestudios.romodel.engine.scene.GizmoTool
import com.logosforgestudios.romodel.engine.scene.InteractionMode
import com.logosforgestudios.romodel.engine.scene.LightKind
import com.logosforgestudios.romodel.engine.scene.MeshData
import com.logosforgestudios.romodel.engine.scene.NodeType
import com.logosforgestudios.romodel.engine.scene.PostProcessSettings
import com.logosforgestudios.romodel.engine.scene.RenderEngine
import com.logosforgestudios.romodel.engine.scene.SceneNode
import com.logosforgestudios.romodel.engine.scene.ShadingMode
import com.logosforgestudios.romodel.engine.scene.StudioScene
import com.logosforgestudios.romodel.engine.scene.StudioSettings
import com.logosforgestudios.romodel.engine.scene.ToneMappingMode
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val FILAMENT_TAG = "RoModelFilament"
private const val MATERIAL_REBUILD_DEBOUNCE_MS = 90L
private const val GEOMETRY_REBUILD_MIN_INTERVAL_MS = 48L
private const val REBUILD_RETRY_MS = 500L
private const val FILAMENT_DEG_TO_RAD = (PI / 180.0).toFloat()
private const val FILAMENT_FPS_INTERVAL_NS = 650_000_000L
private const val CUBEMAP_SIZE = 64
private const val CUBEMAP_LEVELS = 7

private object FilamentBootstrap {
    @Volatile
    private var initialized = false

    fun ensureInitialized() {
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    runCatching { Filament.init() }
                    runCatching { Utils.init() }
                    initialized = true
                }
            }
        }
    }
}



private class RenderedOverlaySnapshot(
    val scene: StudioScene,
    val selectedNodeId: String?,
    val shadingMode: ShadingMode,
    val gizmoTool: GizmoTool,
    val interactionMode: InteractionMode,
    val activeAxis: Int,
    val eye: Vec3,
    val viewProj: Mat4,
    val outlineColorHex: Long,
    val outlineThickness: Float,
    val scalpSelectedFaces: Set<Int>,
    val scalpSelectionNodeId: String?,
    val scalpPaintMode: ScalpPaintMode
)

private class RenderedOverlaySnapshotHolder {
    var snapshot: RenderedOverlaySnapshot? = null
        private set
    var version: Long = 0L
        private set
    private val delayQueue = OverlayDelayQueue<RenderedOverlaySnapshot>()

    fun update(next: RenderedOverlaySnapshot, delayFrames: Int = 1) {
        val prev = snapshot
        if (prev != null &&
            prev.scene === next.scene &&
            prev.selectedNodeId == next.selectedNodeId &&
            prev.shadingMode == next.shadingMode &&
            prev.gizmoTool == next.gizmoTool &&
            prev.interactionMode == next.interactionMode &&
            prev.activeAxis == next.activeAxis &&
            prev.eye == next.eye &&
            prev.viewProj.m.contentEquals(next.viewProj.m) &&
            prev.outlineColorHex == next.outlineColorHex &&
            prev.outlineThickness == next.outlineThickness &&
            prev.scalpSelectedFaces === next.scalpSelectedFaces &&
            prev.scalpSelectionNodeId == next.scalpSelectionNodeId &&
            prev.scalpPaintMode == next.scalpPaintMode
        ) {
            val aged = delayQueue.submit(next, delayFrames)
            if (aged != null && aged !== snapshot) {
                snapshot = aged
                version++
            }
            return
        }
        val published = delayQueue.submit(next, delayFrames)
        if (published != null && published !== snapshot) {
            snapshot = published
            version++
        }
    }

    fun flush() {
        val last = delayQueue.flush() ?: return
        if (last !== snapshot) {
            snapshot = last
            version++
        }
    }
}

private class SelectedOutlineCacheHolder {
    private var cache: SelectedOutlineCache? = null

    fun cacheFor(mesh: MeshData): SelectedOutlineCache {
        val current = cache
        if (current != null && current.vertices === mesh.vertices && current.indices === mesh.indices) {
            return current
        }
        val built = buildSelectedOutlineCache(mesh)
        cache = built
        return built
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
fun FilamentViewportHost(
    scene: StudioScene,
    selectedNodeId: String?,
    shadingMode: ShadingMode,
    interactionMode: InteractionMode,
    gizmoTool: GizmoTool,
    showGrid: Boolean,
    renderer: ViewportRenderer,
    settings: StudioSettings,
    scalpSelectedFaces: Set<Int> = emptySet(),
    scalpSelectionNodeId: String? = null,
    scalpPaintMode: ScalpPaintMode = ScalpPaintMode.SELECT,
    onFpsUpdate: (Int) -> Unit,
    onBeforeRenderFrame: () -> Unit = {},
    onFilamentUnavailable: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val currentScene by rememberUpdatedState(scene)
    val currentSelectedNodeId by rememberUpdatedState(selectedNodeId)
    val currentShadingMode by rememberUpdatedState(shadingMode)
    val currentInteractionMode by rememberUpdatedState(interactionMode)
    val currentGizmoTool by rememberUpdatedState(gizmoTool)
    val currentShowGrid by rememberUpdatedState(showGrid)
    val currentSettings by rememberUpdatedState(settings)
    val currentScalpSelectedFaces by rememberUpdatedState(scalpSelectedFaces)
    val currentScalpSelectionNodeId by rememberUpdatedState(scalpSelectionNodeId)
    val currentScalpPaintMode by rememberUpdatedState(scalpPaintMode)
    val currentOnFpsUpdate by rememberUpdatedState(onFpsUpdate)
    val currentOnBeforeRenderFrame by rememberUpdatedState(onBeforeRenderFrame)
    val currentOnFilamentUnavailable by rememberUpdatedState(onFilamentUnavailable)

    val outlineCacheHolder = remember { SelectedOutlineCacheHolder() }

    var overlayFrameTick by remember { mutableLongStateOf(0L) }
    var nativeOverlayActive by remember(settings.renderEngine) { mutableStateOf(false) }
    val overlaySnapshotHolder = remember(settings.renderEngine) { RenderedOverlaySnapshotHolder() }
    var initFailed by remember(settings.renderEngine) { mutableStateOf(false) }
    val arrowheadPath = remember { Path() }

    val sessionHolder = remember { FilamentSessionHolder() }
    var session by remember { mutableStateOf<FilamentSession?>(null) }
    var sessionBackend by remember { mutableStateOf<RenderEngine?>(null) }

    val effectiveBackend = if (settings.renderEngine == RenderEngine.FILAMENT_AUTO) {
        RenderEngine.FILAMENT_OPENGL
    } else {
        settings.renderEngine
    }

    LaunchedEffect(context, effectiveBackend) {
        if (sessionBackend == effectiveBackend && session != null) return@LaunchedEffect
        val oldSession = sessionHolder.session
        sessionHolder.session = null
        session = null
        sessionBackend = null
        if (oldSession != null) {
            withFrameNanos { }
            oldSession.destroy()
        }
        FilamentBootstrap.ensureInitialized()
        val created = runCatching {
            FilamentSession.create(context, effectiveBackend)
        }.onFailure { err ->
            Log.e(FILAMENT_TAG, "Filament Engine.create() failed", err)
            CrashLogger.recordError(context, "Filament Engine.create() failed", err)
        }.getOrNull()
        sessionHolder.session = created
        sessionBackend = effectiveBackend
        session = created
        if (created == null) initFailed = true
    }

    DisposableEffect(sessionHolder) {
        onDispose {
            sessionHolder.session?.destroy()
            sessionHolder.session = null
        }
    }

    LaunchedEffect(initFailed) {
        if (initFailed) currentOnFilamentUnavailable()
    }

    val surfaceView = remember(context, sessionBackend) {
        SurfaceView(context)
    }

    val activeSession = session

    DisposableEffect(lifecycleOwner, surfaceView, activeSession) {
        val session = activeSession
        if (session == null) {
            return@DisposableEffect onDispose { }
        }
        val choreographer = Choreographer.getInstance()
        val displayHelper = DisplayHelper(context)
        val uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)

        var rawSurfaceWidth = max(surfaceView.width, 1)
        var rawSurfaceHeight = max(surfaceView.height, 1)
        var surfaceWidth = rawSurfaceWidth
        var surfaceHeight = rawSurfaceHeight
        var appliedRenderScale = -1f
        var frameCount = 0
        var lastFpsTimestampNs = System.nanoTime()
        val framePacer = FramePacer()
        var activeSurface: Surface? = null
        var appliedSurfaceFrameRate = Float.NaN
        var appliedSurfaceTargetFps = Int.MIN_VALUE
        var isRunning = true

        var lastCamHash = 0
        var hasLastCamSnapshot = false
        var lastOverlayTickVersion = 0L
        var lastMotionMs = 0L
        var appliedMotionQuality = false
        var lastMotionScene: StudioScene? = null
        var hasPresentedFrame = false
        var hasReportedFps = false
        var lastRenderMs = 0L
        var surfaceDirty = true
        var wasIdleSkipping = false
        var lastRenderedScene: StudioScene? = null
        var lastRenderedSelectedNodeId: String? = null
        var lastRenderedShadingMode: ShadingMode? = null
        var lastRenderedGizmoTool: GizmoTool? = null
        var lastRenderedInteractionMode: InteractionMode? = null
        var lastRenderedActiveAxis = Int.MIN_VALUE
        var lastRenderedShowGrid: Boolean? = null
        var lastRenderedSettings: StudioSettings? = null
        var lastRenderedScalpFaces: Set<Int>? = null
        var lastRenderedScalpNodeId: String? = null
        var lastRenderedScalpPaintMode: ScalpPaintMode? = null
        var lastRenderedSurfaceWidth = -1
        var lastRenderedSurfaceHeight = -1
        var lastLightCheckScene: StudioScene? = null
        var lastLightCheckHasVisibleLight = false

        fun applyRenderScaleIfNeeded(): Boolean {
            val rawW = surfaceView.width
            val rawH = surfaceView.height
            if (rawW <= 0 || rawH <= 0) return false
            val scale = currentSettings.renderScale.coerceIn(0.5f, 1.0f)
            if (rawW == rawSurfaceWidth && rawH == rawSurfaceHeight && scale == appliedRenderScale) {
                return false
            }
            rawSurfaceWidth = rawW
            rawSurfaceHeight = rawH
            appliedRenderScale = scale
            renderer.updateViewportSize(rawSurfaceWidth, rawSurfaceHeight)
            val desiredW = max(1, kotlin.math.round(rawSurfaceWidth * scale).toInt())
            val desiredH = max(1, kotlin.math.round(rawSurfaceHeight * scale).toInt())
            uiHelper.setDesiredSize(desiredW, desiredH)
            surfaceDirty = true
            return true
        }

        val layoutListener = android.view.View.OnLayoutChangeListener { _, left, top, right, bottom, _, _, _, _ ->
            val w = right - left
            val h = bottom - top
            if (w > 0 && h > 0) {
                applyRenderScaleIfNeeded()
            }
        }
        surfaceView.addOnLayoutChangeListener(layoutListener)

        fun applySurfaceFrameRate(surface: Surface, targetFps: Int) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
            if (appliedSurfaceTargetFps == targetFps && !appliedSurfaceFrameRate.isNaN()) return
            appliedSurfaceTargetFps = targetFps
            val display = surfaceView.display
            val modes = display?.supportedModes?.map { mode ->
                DisplayModeOption(
                    modeId = mode.modeId,
                    physicalWidth = mode.physicalWidth,
                    physicalHeight = mode.physicalHeight,
                    refreshRate = mode.refreshRate
                )
            } ?: emptyList()
            val currentMode = display?.mode
            val desiredRate = FrameRatePolicy.desiredSurfaceFrameRate(
                targetFps = targetFps,
                modes = modes,
                currentWidth = currentMode?.physicalWidth ?: 0,
                currentHeight = currentMode?.physicalHeight ?: 0
            )
            if (appliedSurfaceFrameRate == desiredRate) return
            appliedSurfaceFrameRate = desiredRate
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    surface.setFrameRate(
                        desiredRate,
                        Surface.FRAME_RATE_COMPATIBILITY_DEFAULT,
                        Surface.CHANGE_FRAME_RATE_ALWAYS
                    )
                } else {
                    surface.setFrameRate(
                        desiredRate,
                        Surface.FRAME_RATE_COMPATIBILITY_DEFAULT
                    )
                }
            }
        }

        uiHelper.renderCallback = object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(surface: Surface) {
                if (session.isDestroyed) return
                activeSurface = surface
                surfaceDirty = true
                hasPresentedFrame = false
                appliedSurfaceFrameRate = Float.NaN
                appliedSurfaceTargetFps = Int.MIN_VALUE
                applySurfaceFrameRate(surface, currentSettings.targetFps)
                runCatching {
                    val oldSwapChain = session.swapChain
                    session.swapChain = null
                    if (oldSwapChain != null) {
                        session.engine.destroySwapChain(oldSwapChain)
                        session.engine.flushAndWait()
                    }
                    session.swapChain = session.engine.createSwapChain(surface)
                    surfaceView.display?.let { displayHelper.attach(session.filamentRenderer, it) }
                }.onFailure { err ->
                    Log.e(FILAMENT_TAG, "Failed creating Filament SwapChain", err)
                    CrashLogger.recordError(context, "Failed creating Filament SwapChain", err)
                    if (session.isVulkan &&
                        VulkanSafetyGuard.shouldBlacklistForSwapChainFailure(session.vulkanPresentedFrames)
                    ) {
                        VulkanSafetyGuard.markVulkanFailed(context, err)
                    }
                    initFailed = true
                }
            }

            override fun onDetachedFromSurface() {
                if (session.isDestroyed) return
                activeSurface?.let { surface ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        runCatching {
                            surface.setFrameRate(0f, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)
                        }
                    }
                }
                activeSurface = null
                surfaceDirty = true
                hasPresentedFrame = false
                appliedSurfaceFrameRate = Float.NaN
                appliedSurfaceTargetFps = Int.MIN_VALUE
                runCatching { displayHelper.detach() }
                val detachedSwapChain = session.swapChain
                session.swapChain = null
                if (detachedSwapChain != null) {
                    runCatching { session.engine.destroySwapChain(detachedSwapChain) }
                    runCatching { session.engine.flushAndWait() }
                }
            }

            override fun onResized(width: Int, height: Int) {
                if (session.isDestroyed) return
                surfaceWidth = max(width, 1)
                surfaceHeight = max(height, 1)
                surfaceDirty = true
                session.view.viewport = Viewport(0, 0, surfaceWidth, surfaceHeight)
                val rawW = surfaceView.width
                val rawH = surfaceView.height
                if (rawW > 0 && rawH > 0) {
                    renderer.updateViewportSize(rawW, rawH)
                } else {
                    renderer.updateViewportSize(surfaceWidth, surfaceHeight)
                }
                applyRenderScaleIfNeeded()
                overlayFrameTick++
            }
        }
        uiHelper.attachTo(surfaceView)
        applyRenderScaleIfNeeded()

        val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!isRunning || session.isDestroyed) return
                choreographer.postFrameCallback(this)

                val activeSettings = currentSettings
                val targetFps = activeSettings.targetFps
                activeSurface?.let { surface ->
                    applySurfaceFrameRate(surface, targetFps)
                }
                if (!framePacer.shouldRender(targetFps, frameTimeNanos)) {
                    return
                }

                currentOnBeforeRenderFrame()
                applyRenderScaleIfNeeded()

                val activeScene = renderer.getCurrentScene() ?: currentScene
                val activeShadingMode = currentShadingMode
                val cam = renderer.camera


                val eye = cam.getEyePosition()
                val target = cam.target
                var camHash = eye.x.toBits()
                camHash = camHash * 31 + eye.y.toBits()
                camHash = camHash * 31 + eye.z.toBits()
                camHash = camHash * 31 + target.x.toBits()
                camHash = camHash * 31 + target.y.toBits()
                camHash = camHash * 31 + target.z.toBits()
                camHash = camHash * 31 + cam.fovDeg.toBits()
                camHash = camHash * 31 + cam.nearPlane.toBits()
                camHash = camHash * 31 + cam.farPlane.toBits()
                camHash = camHash * 31 + surfaceWidth
                camHash = camHash * 31 + surfaceHeight

                val aspect = surfaceWidth.toDouble() / max(surfaceHeight, 1).toDouble()
                val safeEye = if (eye.x.isFinite() && eye.y.isFinite() && eye.z.isFinite()) eye else Vec3(5f, 4f, 6f)
                val safeTarget = if (target.x.isFinite() && target.y.isFinite() && target.z.isFinite()) target else Vec3.ZERO
                val finalEye = if ((safeEye - safeTarget).lengthSquared() < 1e-6f) safeTarget + Vec3(0f, 1f, 5f) else safeEye
                val safeFov = if (cam.fovDeg.isFinite()) cam.fovDeg.coerceIn(10f, 120f) else 52f
                val safeNear = if (cam.nearPlane.isFinite() && cam.nearPlane > 0.001f) cam.nearPlane else 0.08f
                val safeFar = if (cam.farPlane.isFinite() && cam.farPlane > safeNear + 1.0f) cam.farPlane else 500f
                val safeAspect = if (aspect.isFinite() && aspect > 0.05) aspect else 1.0

                val frameNowMs = frameTimeNanos / 1_000_000L
                val cameraChanged = !hasLastCamSnapshot || camHash != lastCamHash
                if (renderer.activeGizmoAxis >= 0 || activeScene !== lastMotionScene || cameraChanged) {
                    lastMotionMs = frameNowMs
                }
                lastMotionScene = activeScene
                val motionActive = MotionQualityPolicy.isMotionActive(frameNowMs, lastMotionMs)
                val motionQualityChanged = motionActive != appliedMotionQuality
                if (motionQualityChanged) {
                    appliedMotionQuality = motionActive
                    session.view.dynamicResolutionOptions = session.view.dynamicResolutionOptions.apply {
                        enabled = !session.vulkanSafeMode
                        quality = if (motionActive) View.QualityLevel.LOW else View.QualityLevel.MEDIUM
                        minScale = MotionQualityPolicy.dynamicMinScale(motionActive)
                        maxScale = MotionQualityPolicy.dynamicMaxScale(motionActive)
                    }
                    session.applyMotionQuality(motionActive, activeScene.postProcess, activeShadingMode)
                    if (!motionActive) {
                        overlaySnapshotHolder.flush()
                    }
                }

                val inputsChanged = surfaceDirty ||
                    !hasReportedFps ||
                    cameraChanged ||
                    motionQualityChanged ||
                    activeScene !== lastRenderedScene ||
                    currentSelectedNodeId != lastRenderedSelectedNodeId ||
                    activeShadingMode != lastRenderedShadingMode ||
                    currentGizmoTool != lastRenderedGizmoTool ||
                    currentInteractionMode != lastRenderedInteractionMode ||
                    renderer.activeGizmoAxis != lastRenderedActiveAxis ||
                    currentShowGrid != lastRenderedShowGrid ||
                    activeSettings !== lastRenderedSettings ||
                    currentScalpSelectedFaces !== lastRenderedScalpFaces ||
                    currentScalpSelectionNodeId != lastRenderedScalpNodeId ||
                    currentScalpPaintMode != lastRenderedScalpPaintMode ||
                    surfaceWidth != lastRenderedSurfaceWidth ||
                    surfaceHeight != lastRenderedSurfaceHeight
                val hasPendingWork = session.hasPendingWork()
                val surfaceReady = uiHelper.isReadyToRender && session.swapChain != null
                if (!IdleFramePolicy.shouldRender(
                        inputsChanged = inputsChanged,
                        motionActive = motionActive,
                        hasPendingWork = hasPendingWork,
                        hasPresentedFrame = hasPresentedFrame,
                        surfaceReady = surfaceReady,
                        nowMs = frameNowMs,
                        lastRenderMs = lastRenderMs
                    )
                ) {
                    wasIdleSkipping = true
                    return
                }
                val heartbeatRender = IdleFramePolicy.isHeartbeatRender(
                    inputsChanged = inputsChanged,
                    motionActive = motionActive,
                    hasPendingWork = hasPendingWork,
                    hasPresentedFrame = hasPresentedFrame
                )

                if (!hasLastCamSnapshot || camHash != lastCamHash) {
                    hasLastCamSnapshot = true
                    lastCamHash = camHash
                    session.filamentCamera.lookAt(
                        finalEye.x.toDouble(), finalEye.y.toDouble(), finalEye.z.toDouble(),
                        safeTarget.x.toDouble(), safeTarget.y.toDouble(), safeTarget.z.toDouble(),
                        0.0, 1.0, 0.0
                    )
                    session.filamentCamera.setProjection(
                        safeFov.toDouble(),
                        safeAspect,
                        safeNear.toDouble(),
                        safeFar.toDouble(),
                        Camera.Fov.VERTICAL
                    )
                }

                val presentedScene = session.syncSceneIfNeeded(activeScene, currentShowGrid)
                val publishedSnapshot = overlaySnapshotHolder.snapshot
                val pendingOverlaySnapshot = if (!cameraChanged && publishedSnapshot != null &&
                    publishedSnapshot.scene === presentedScene &&
                    publishedSnapshot.selectedNodeId == currentSelectedNodeId &&
                    publishedSnapshot.shadingMode == activeShadingMode &&
                    publishedSnapshot.gizmoTool == currentGizmoTool &&
                    publishedSnapshot.interactionMode == currentInteractionMode &&
                    publishedSnapshot.activeAxis == renderer.activeGizmoAxis &&
                    publishedSnapshot.eye == finalEye &&
                    publishedSnapshot.outlineColorHex == activeSettings.outlineColorHex &&
                    publishedSnapshot.outlineThickness == activeSettings.outlineThickness &&
                    publishedSnapshot.scalpSelectedFaces === currentScalpSelectedFaces &&
                    publishedSnapshot.scalpSelectionNodeId == currentScalpSelectionNodeId &&
                    publishedSnapshot.scalpPaintMode == currentScalpPaintMode
                ) {
                    publishedSnapshot
                } else {
                    RenderedOverlaySnapshot(
                        scene = presentedScene,
                        selectedNodeId = currentSelectedNodeId,
                        shadingMode = activeShadingMode,
                        gizmoTool = currentGizmoTool,
                        interactionMode = currentInteractionMode,
                        activeAxis = renderer.activeGizmoAxis,
                        eye = finalEye,
                        viewProj = if (!cameraChanged && publishedSnapshot != null) {
                            publishedSnapshot.viewProj
                        } else {
                            Mat4.perspective(
                                safeFov * FILAMENT_DEG_TO_RAD,
                                safeAspect.toFloat(),
                                safeNear,
                                safeFar
                            ) * Mat4.lookAt(finalEye, safeTarget, Vec3.UP)
                        },
                        outlineColorHex = activeSettings.outlineColorHex,
                        outlineThickness = activeSettings.outlineThickness,
                        scalpSelectedFaces = currentScalpSelectedFaces,
                        scalpSelectionNodeId = currentScalpSelectionNodeId,
                        scalpPaintMode = currentScalpPaintMode
                    )
                }


                session.syncLightsAndEnvironmentIfNeeded(activeScene, activeShadingMode, activeSettings.shadowMapSize)
                session.syncPostProcessIfNeeded(activeScene.postProcess, activeShadingMode, activeSettings)
                if (motionActive) {
                    session.applyMotionQuality(true, activeScene.postProcess, activeShadingMode)
                }

                val nativeActiveNow = session.syncNativeOverlay(
                    scene = presentedScene,
                    selectedNodeId = currentSelectedNodeId,
                    gizmoTool = currentGizmoTool,
                    interactionMode = currentInteractionMode,
                    activeAxis = renderer.activeGizmoAxis,
                    eye = finalEye,
                    settings = activeSettings,
                    fovDeg = safeFov,
                    viewportHeightPx = rawSurfaceHeight.toFloat()
                )
                if (nativeActiveNow != nativeOverlayActive) {
                    nativeOverlayActive = nativeActiveNow
                }

                if (presentedScene !== lastLightCheckScene) {
                    lastLightCheckScene = presentedScene
                    lastLightCheckHasVisibleLight = presentedScene.nodes.any {
                        it.visible && it.type == NodeType.LIGHT && it.light != null
                    }
                }
                val composeOverlayNeeded = !nativeActiveNow ||
                    activeShadingMode == ShadingMode.WIREFRAME ||
                    activeShadingMode == ShadingMode.XRAY ||
                    currentInteractionMode == InteractionMode.SCALP ||
                    lastLightCheckHasVisibleLight

                val sc = session.swapChain
                if (uiHelper.isReadyToRender && sc != null) {
                    if (session.filamentRenderer.beginFrame(sc, frameTimeNanos)) {
                        try {
                            session.filamentRenderer.render(session.view)
                        } finally {
                            session.filamentRenderer.endFrame()
                        }
                        overlaySnapshotHolder.update(
                            pendingOverlaySnapshot,
                            MotionQualityPolicy.overlayDelayFrames(motionActive)
                        )
                        if (!motionActive && inputsChanged && composeOverlayNeeded) {
                            overlaySnapshotHolder.flush()
                        }

                        if (!session.vulkanHealthMarked && session.isVulkan) {
                            session.vulkanPresentedFrames++
                            if (session.vulkanPresentedFrames >= VulkanSafetyGuard.HEALTHY_FRAME_COUNT) {
                                session.vulkanHealthMarked = true
                                VulkanSafetyGuard.markVulkanHealthy(context)
                            }
                        }

                        hasPresentedFrame = true
                        surfaceDirty = false
                        lastRenderMs = frameNowMs
                        lastRenderedScene = activeScene
                        lastRenderedSelectedNodeId = currentSelectedNodeId
                        lastRenderedShadingMode = activeShadingMode
                        lastRenderedGizmoTool = currentGizmoTool
                        lastRenderedInteractionMode = currentInteractionMode
                        lastRenderedActiveAxis = renderer.activeGizmoAxis
                        lastRenderedShowGrid = currentShowGrid
                        lastRenderedSettings = activeSettings
                        lastRenderedScalpFaces = currentScalpSelectedFaces
                        lastRenderedScalpNodeId = currentScalpSelectionNodeId
                        lastRenderedScalpPaintMode = currentScalpPaintMode
                        lastRenderedSurfaceWidth = surfaceWidth
                        lastRenderedSurfaceHeight = surfaceHeight

                        if (!heartbeatRender) {
                            if (wasIdleSkipping) {
                                wasIdleSkipping = false
                                frameCount = 0
                                lastFpsTimestampNs = frameTimeNanos
                            }
                            if (frameCount == 0) {
                                lastFpsTimestampNs = frameTimeNanos
                            }
                            frameCount++
                            val elapsedNs = frameTimeNanos - lastFpsTimestampNs
                            if (elapsedNs >= FILAMENT_FPS_INTERVAL_NS) {
                                val fps = FrameRatePolicy.measuredFps(frameCount, elapsedNs)
                                    .coerceAtLeast(1)
                                currentOnFpsUpdate(fps)
                                hasReportedFps = true
                                frameCount = 0
                                lastFpsTimestampNs = frameTimeNanos
                            }
                        }
                    }
                }

                if (overlaySnapshotHolder.version != lastOverlayTickVersion) {
                    lastOverlayTickVersion = overlaySnapshotHolder.version
                    if (composeOverlayNeeded) {
                        overlayFrameTick++
                    }
                }
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    if (!isRunning) {
                        isRunning = true
                        surfaceDirty = true
                        frameCount = 0
                        lastFpsTimestampNs = System.nanoTime()
                        framePacer.reset()
                        choreographer.postFrameCallback(frameCallback)
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isRunning = false
                    choreographer.removeFrameCallback(frameCallback)
                }
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        choreographer.postFrameCallback(frameCallback)

        onDispose {
            isRunning = false
            choreographer.removeFrameCallback(frameCallback)
            lifecycleOwner.lifecycle.removeObserver(observer)
            surfaceView.removeOnLayoutChangeListener(layoutListener)
            runCatching { uiHelper.detach() }
            runCatching { displayHelper.detach() }
            session.destroy()
        }
    }

    if (activeSession == null || initFailed) {
        Box(modifier = modifier.clipToBounds())
        return
    }

    Box(modifier = modifier.clipToBounds()) {
        key(sessionBackend) {
            AndroidView(
                factory = { surfaceView },
                modifier = Modifier.fillMaxSize()
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    @Suppress("UNUSED_VARIABLE")
                    val tick = overlayFrameTick
                    val nativeActive = nativeOverlayActive
                    val w = size.width
                    val h = size.height
                    if (w <= 1f || h <= 1f) return@drawBehind

                    val snap = overlaySnapshotHolder.snapshot
                    val overlayScene = snap?.scene ?: renderer.getCurrentScene() ?: currentScene
            val overlaySelectedNodeId = if (snap != null) snap.selectedNodeId else currentSelectedNodeId
            val overlayShadingMode = snap?.shadingMode ?: currentShadingMode
            val overlayGizmoTool = snap?.gizmoTool ?: currentGizmoTool
            val overlayInteractionMode = snap?.interactionMode ?: currentInteractionMode
            val overlayActiveAxis = snap?.activeAxis ?: renderer.activeGizmoAxis
            val overlayOutlineColorHex = snap?.outlineColorHex ?: currentSettings.outlineColorHex
            val overlayOutlineThickness = snap?.outlineThickness ?: currentSettings.outlineThickness
            val overlayScalpFaces = snap?.scalpSelectedFaces ?: currentScalpSelectedFaces
            val overlayScalpNodeId = if (snap != null) snap.scalpSelectionNodeId else currentScalpSelectionNodeId
            val overlayScalpPaintMode = snap?.scalpPaintMode ?: currentScalpPaintMode
            val eye = snap?.eye ?: renderer.camera.getEyePosition()
            val vp = snap?.viewProj ?: (
                renderer.camera.getProjectionMatrix(w / h) * renderer.camera.getViewMatrix()
                )

            if (nativeActive &&
                overlayShadingMode != ShadingMode.WIREFRAME &&
                overlayShadingMode != ShadingMode.XRAY &&
                overlayInteractionMode != InteractionMode.SCALP &&
                overlayScene.nodes.none { it.visible && it.type == NodeType.LIGHT && it.light != null }
            ) {
                return@drawBehind
            }


            if (overlayShadingMode == ShadingMode.WIREFRAME || overlayShadingMode == ShadingMode.XRAY) {
                drawMeshEdgesOverlay(
                    scene = overlayScene,
                    vp = vp,
                    width = w,
                    height = h,
                    isXray = (overlayShadingMode == ShadingMode.XRAY),
                    outlineColor = Color(overlayOutlineColorHex)
                )
            }


            val selId = overlaySelectedNodeId
            if (!nativeActive && selId != null) {
                val selNode = overlayScene.findNode(selId)
                if (selNode != null && selNode.visible) {
                    val outlineColor = Color(overlayOutlineColorHex)
                    val strokePx = (2.4f * overlayOutlineThickness).coerceIn(1.2f, 6.0f)
                    val cache = selNode.mesh?.let { outlineCacheHolder.cacheFor(it) }
                    drawSelectedOutlineOverlay(
                        scene = overlayScene,
                        node = selNode,
                        outlineCache = cache,
                        vp = vp,
                        eye = eye,
                        width = w,
                        height = h,
                        outlineColor = outlineColor,
                        strokeWidth = strokePx
                    )
                }
            }


            if (overlayInteractionMode == InteractionMode.SCALP && selId != null) {
                val scalpNode = overlayScene.findNode(selId)
                if (scalpNode != null && scalpNode.visible) {
                    drawScalpOverlay(
                        scene = overlayScene,
                        node = scalpNode,
                        selectedFaces = if (overlayScalpNodeId == selId) overlayScalpFaces else emptySet(),
                        showDensity = overlayScalpPaintMode == ScalpPaintMode.DENSITY,
                        vp = vp,
                        width = w,
                        height = h
                    )
                }
            }

            drawLightIconsOverlay(
                scene = overlayScene,
                selectedNodeId = selId,
                vp = vp,
                width = w,
                height = h,
                outlineColor = Color(overlayOutlineColorHex)
            )


            if (!nativeActive && selId != null &&
                overlayGizmoTool != GizmoTool.SELECT &&
                overlayInteractionMode != InteractionMode.SCULPT &&
                overlayInteractionMode != InteractionMode.SCALP
            ) {
                val selNode = overlayScene.findNode(selId)
                if (selNode != null && selNode.visible) {
                    drawTransformGizmoOverlay(
                        scene = overlayScene,
                        node = selNode,
                        tool = overlayGizmoTool,
                        activeAxis = overlayActiveAxis,
                        eye = eye,
                        vp = vp,
                        width = w,
                        height = h,
                        arrowheadPath = arrowheadPath
                    )
                }
            }
                }
        )
    }
}


private class FilamentSessionHolder {
    var session: FilamentSession? = null
}

private class FilamentSession private constructor(
    val appContext: Context,
    val engine: Engine,
    val filamentRenderer: Renderer,
    val filamentScene: Scene,
    val view: View,
    val cameraEntity: Int,
    val filamentCamera: Camera,
    val materialProvider: UbershaderProvider,
    val assetLoader: AssetLoader,
    val resourceLoader: ResourceLoader,
    val isVulkan: Boolean,
    val vulkanSafeMode: Boolean = false
) {
    var swapChain: SwapChain? = null
    var vulkanPresentedFrames: Int = 0
    var vulkanHealthMarked: Boolean = false
    private var currentAsset: FilamentAsset? = null
    private var nodeEntityById: Map<String, Int> = emptyMap()
    private val appliedTransformByNodeId = HashMap<String, com.logosforgestudios.romodel.engine.scene.Transform>()
    private var lastShadowFlagSignature: Int = Int.MIN_VALUE
    private val activeLightEntities = ArrayList<Int>()
    private val lightEntityByNodeId = HashMap<String, Int>()
    private var lastLightTransformSignature: Int = Int.MIN_VALUE
    private var currentIndirectLight: IndirectLight? = null
    private var currentSkybox: Skybox? = null
    private data class EnvCubemapKey(
        val preset: EnvironmentPreset,
        val bgHash: Int,
        val hemiHash: Int
    )

    private val envCubemapCache = LinkedHashMap<EnvCubemapKey, Texture>()
    private var currentEnvCubemap: Texture? = null
    private var currentSolidSkybox: Skybox? = null
    private var currentColorGrading: ColorGrading? = null

    var lastStructureSignature: Int = 0
        private set
    var lastTransformSignature: Int = 0
        private set
    private var lastCheckedScene: StudioScene? = null
    private var lastCheckedShowGrid: Boolean = true
    private var lastLightScene: StudioScene? = null
    private var lastLightShadingMode: ShadingMode? = null
    private var lastShadowMapSize: Int = -1
    private var lastLightEnvSignature: Int = 0
    private var lastPostProcessRef: PostProcessSettings? = null
    private var lastPostProcessSnapshot: PostProcessSettings? = null
    private var lastPostProcessShadingMode: ShadingMode? = null
    private var lastPostProcessStudioSettings: StudioSettings? = null
    @Volatile
    private var destroyed = false
    val isDestroyed: Boolean get() = destroyed
    private var lastGeometrySignature: Int = 0
    private var pendingMaterialScene: StudioScene? = null
    private var pendingMaterialShowGrid: Boolean = true
    private var pendingMaterialSinceMs: Long = 0L
    private var pendingGeometryScene: StudioScene? = null
    private var pendingGeometryShowGrid: Boolean = true
    private var presentedScene: StudioScene? = null
    private var lastMaterialSignature: Int = 0
    private var lastRebuildFinishedMs: Long = 0L
    private var lastRebuildDurationMs: Long = 0L
    private var motionQualityApplied: Boolean = false
    private var motionQualityKey: Int = Int.MIN_VALUE
    private var mergedCacheScene: StudioScene? = null
    private var mergedCachePresented: StudioScene? = null
    private var mergedCacheResult: StudioScene? = null
    private var lastRebuildAttemptMs: Long = 0L
    private var lastFailedSignature: Int = Int.MIN_VALUE
    private val meshGeometryHashCache = java.util.IdentityHashMap<com.logosforgestudios.romodel.engine.scene.MeshData, Int>()
    var lastTextureFailureUri: String? = null
        private set
    var nativeOverlayActive: Boolean = false
        private set
    private var nativeOverlayRetryAfterMs = 0L
    private var nativeOverlayFailures = 0
    private var overlayMaterialInstance: MaterialInstance? = null
    private var overlayEntity: Int = 0
    private var overlayVertexBuffer: VertexBuffer? = null
    private var overlayIndexBuffer: IndexBuffer? = null
    private var overlayVertexCapacity: Int = 0
    private var overlayIndexCapacity: Int = 0
    private var overlayInScene = false
    private var overlayRequiredAttributes: Set<VertexBuffer.VertexAttribute> = emptySet()
    private val overlayBuilder = RibbonBuilder()
    private val overlayOutlineCacheHolder = SelectedOutlineCacheHolder()
    private var retiredOverlayVertexBuffer: VertexBuffer? = null
    private var retiredOverlayIndexBuffer: IndexBuffer? = null
    private var overlayVertexUploadBuffer: ByteBuffer? = null
    private var overlayIndexUploadBuffer: ByteBuffer? = null
    private var lastOverlayScene: StudioScene? = null
    private var lastOverlaySelectedNodeId: String? = null
    private var lastOverlayGizmoTool: GizmoTool? = null
    private var lastOverlayInteractionMode: InteractionMode? = null
    private var lastOverlayActiveAxis: Int = Int.MIN_VALUE
    private var lastOverlayEye: Vec3? = null
    private var lastOverlayOutlineColorHex: Long = Long.MIN_VALUE
    private var lastOverlayOutlineThickness: Float = Float.NaN
    private var lastOverlayFovDeg: Float = Float.NaN
    private var lastOverlayViewportHeightPx: Float = Float.NaN
    private var lastOverlayIndexCount: Int = -1

    companion object {
        fun create(context: Context, renderEngine: RenderEngine): FilamentSession {
            var isVulkan = false
            val engine = when (renderEngine) {
                RenderEngine.FILAMENT_VULKAN -> {
                    if (VulkanSafetyGuard.shouldAllowVulkan(context)) {
                        VulkanSafetyGuard.beginVulkanInit(context)
                        runCatching { Engine.create(Engine.Backend.VULKAN).also { isVulkan = true } }
                            .onFailure { err ->
                                Log.w(FILAMENT_TAG, "Vulkan backend unavailable, falling back to OpenGL ES", err)
                                VulkanSafetyGuard.markVulkanFailed(context, err)
                            }
                            .getOrElse { Engine.create(Engine.Backend.OPENGL) }
                    } else {
                        Log.i(FILAMENT_TAG, "Vulkan guarded/blacklisted on this device; using OpenGL ES backend")
                        Engine.create(Engine.Backend.OPENGL)
                    }
                }
                RenderEngine.FILAMENT_OPENGL, RenderEngine.FILAMENT_AUTO -> Engine.create(Engine.Backend.OPENGL)
            }

            try {
            val filamentRenderer = engine.createRenderer()
            val filamentScene = engine.createScene()
            val view = engine.createView()
            val cameraEntity = EntityManager.get().create()
            val filamentCamera = engine.createCamera(cameraEntity)

            view.scene = filamentScene
            view.camera = filamentCamera


            val safeMode = isVulkan && VulkanSafetyGuard.isVulkanSafeModeDevice()
            if (safeMode) {
                CrashLogger.log("Vulkan Safe Mode active: Adreno 6xx/bengal class, barrier-heavy post features disabled")
            }
            view.dynamicResolutionOptions = view.dynamicResolutionOptions.apply {
                enabled = !safeMode
                quality = View.QualityLevel.MEDIUM
                minScale = MotionQualityPolicy.IDLE_DYNAMIC_MIN_SCALE
                maxScale = MotionQualityPolicy.IDLE_DYNAMIC_MAX_SCALE
                sharpness = 0.9f
            }
            view.renderQuality = view.renderQuality.apply {
                hdrColorBuffer = if (safeMode) View.QualityLevel.LOW else View.QualityLevel.MEDIUM
            }
            view.multiSampleAntiAliasingOptions = view.multiSampleAntiAliasingOptions.apply {
                enabled = false
            }

            val materialProvider = UbershaderProvider(engine)
            val assetLoader = AssetLoader(engine, materialProvider, EntityManager.get())
            val resourceLoader = ResourceLoader(engine)

            return FilamentSession(
                appContext = context.applicationContext,
                engine = engine,
                filamentRenderer = filamentRenderer,
                filamentScene = filamentScene,
                view = view,
                cameraEntity = cameraEntity,
                filamentCamera = filamentCamera,
                materialProvider = materialProvider,
                assetLoader = assetLoader,
                resourceLoader = resourceLoader,
                isVulkan = isVulkan,
                vulkanSafeMode = safeMode
            )
            } catch (err: Throwable) {
                runCatching { engine.flushAndWait() }
                runCatching { engine.destroy() }
                throw err
            }
        }
    }

    fun syncSceneIfNeeded(scene: StudioScene, showGrid: Boolean): StudioScene {
        if (destroyed) return presentedScene ?: scene
        val nowMs = android.os.SystemClock.uptimeMillis()
        val pendingMaterial = pendingMaterialScene
        if (pendingMaterial != null && scene === lastCheckedScene && showGrid == lastCheckedShowGrid) {
            if (nowMs - pendingMaterialSinceMs < MATERIAL_REBUILD_DEBOUNCE_MS) {
                applyShadowFlags(scene)
                syncTransformsIfNeeded(scene)
                return mergedPresentedScene(scene)
            }
            rebuildSceneAsset(pendingMaterial, pendingMaterialShowGrid, nowMs)
            return mergedPresentedScene(scene)
        }
        val pendingGeometry = pendingGeometryScene
        if (pendingGeometry != null && scene === lastCheckedScene && showGrid == lastCheckedShowGrid) {
            if (nowMs - lastRebuildFinishedMs < geometryRebuildIntervalMs()) {
                applyShadowFlags(scene)
                syncTransformsIfNeeded(scene)
                return mergedPresentedScene(scene)
            }
            rebuildSceneAsset(pendingGeometry, pendingGeometryShowGrid, nowMs)
            return mergedPresentedScene(scene)
        }
        if (scene === lastCheckedScene && showGrid == lastCheckedShowGrid && currentAsset != null &&
            pendingMaterial == null && pendingGeometry == null
        ) {
            if (lastFailedSignature == Int.MIN_VALUE) {
                syncTransformsIfNeeded(scene)
                return mergedPresentedScene(scene)
            }
            if (nowMs - lastRebuildAttemptMs < REBUILD_RETRY_MS) {
                syncTransformsIfNeeded(scene)
                return mergedPresentedScene(scene)
            }
            rebuildSceneAsset(scene, showGrid, nowMs)
            return mergedPresentedScene(scene)
        }
        val previousChecked = lastCheckedScene
        if (currentAsset != null && pendingMaterial == null && pendingGeometry == null &&
            showGrid == lastCheckedShowGrid &&
            TransformOnlyChange.isTransformOnly(previousChecked, scene)
        ) {
            lastCheckedScene = scene
            syncTransformsIfNeeded(scene)
            if (previousChecked != null && TransformOnlyChange.lightTransformChanged(previousChecked, scene)) {
                runCatching { updateLightTransformsInPlace(scene) }
                    .onFailure { err -> Log.w(FILAMENT_TAG, "Failed updating light transforms: ${err.message}") }
                lastLightScene = scene
                lastLightTransformSignature = computeLightTransformSignature(scene)
            }
            presentedScene = scene
            return scene
        }
        lastCheckedScene = scene
        lastCheckedShowGrid = showGrid
        val geometrySig = computeGeometrySignature(scene, showGrid)
        val materialSig = computeMaterialSignature(scene)
        val structSig = geometrySig * 31 + materialSig
        if (structSig == lastStructureSignature && currentAsset != null) {
            pendingMaterialScene = null
            pendingGeometryScene = null
            applyShadowFlags(scene)
            syncTransformsIfNeeded(scene)
            presentedScene = scene
            return scene
        }
        val materialOnly = currentAsset != null && geometrySig == lastGeometrySignature
        if (materialOnly && nowMs - lastRebuildAttemptMs < MATERIAL_REBUILD_DEBOUNCE_MS) {
            if (pendingMaterialScene == null) pendingMaterialSinceMs = nowMs
            pendingMaterialScene = scene
            pendingMaterialShowGrid = showGrid
            applyShadowFlags(scene)
            syncTransformsIfNeeded(scene)
            return mergedPresentedScene(scene)
        }
        if (materialOnly && pendingMaterialScene != null && nowMs - pendingMaterialSinceMs < MATERIAL_REBUILD_DEBOUNCE_MS) {
            pendingMaterialScene = scene
            pendingMaterialShowGrid = showGrid
            applyShadowFlags(scene)
            syncTransformsIfNeeded(scene)
            return mergedPresentedScene(scene)
        }
        val presented = presentedScene
        val geometryOnly = currentAsset != null && presented != null &&
            materialSig == lastMaterialSignature &&
            geometrySig != lastGeometrySignature &&
            presented.nodes.map { it.id } == scene.nodes.map { it.id }
        if (geometryOnly && lastRebuildFinishedMs > 0L &&
            nowMs - lastRebuildFinishedMs < geometryRebuildIntervalMs()
        ) {
            pendingGeometryScene = scene
            pendingGeometryShowGrid = showGrid
            applyShadowFlags(scene)
            syncTransformsIfNeeded(scene)
            return mergedPresentedScene(scene)
        }
        pendingMaterialScene = null
        pendingGeometryScene = null
        rebuildSceneAsset(scene, showGrid, nowMs, structSig, geometrySig, materialSig)
        return mergedPresentedScene(scene)
    }

    private fun mergedPresentedScene(scene: StudioScene): StudioScene {
        syncTransformsIfNeeded(scene)
        val presented = presentedScene ?: return scene
        if (presented === scene) return scene
        val cached = mergedCacheResult
        if (cached != null && mergedCacheScene === scene && mergedCachePresented === presented) {
            return cached
        }
        val presentedById = presented.nodes.associateBy { it.id }
        val merged = scene.copy(
            nodes = scene.nodes.map { node ->
                val presentedNode = presentedById[node.id]
                if (presentedNode == null) {
                    node
                } else {
                    presentedNode.copy(
                        name = node.name,
                        parentId = node.parentId,
                        transform = node.transform,
                        visible = node.visible,
                        locked = node.locked
                    )
                }
            }
        )
        mergedCacheScene = scene
        mergedCachePresented = presented
        mergedCacheResult = merged
        return merged
    }

    private fun rebuildSceneAsset(
        scene: StudioScene,
        showGrid: Boolean,
        nowMs: Long,
        structSig: Int = computeStructureSignature(scene, showGrid),
        geometrySig: Int = computeGeometrySignature(scene, showGrid),
        materialSig: Int = computeMaterialSignature(scene)
    ): Boolean {
        if (structSig == lastFailedSignature && nowMs - lastRebuildAttemptMs < REBUILD_RETRY_MS) return false
        lastRebuildAttemptMs = nowMs
        pendingMaterialScene = null
        pendingGeometryScene = null
        var newAsset: FilamentAsset? = null
        val result = runCatching {
            val glbBytes = ModelExchange.exportGlbToBytes(
                scene = scene,
                useNodeIdsAsNames = true,
                includeStudioGrid = showGrid,
                context = appContext,
                onTextureFailure = { uri ->
                    lastTextureFailureUri = uri
                    Log.w(FILAMENT_TAG, "Texture could not be read: $uri")
                }
            )
            check(glbBytes.isNotEmpty()) { "Empty GLB export" }
            val asset = assetLoader.createAsset(ByteBuffer.wrap(glbBytes))
                ?: error("Filament asset creation failed")
            newAsset = asset
            resourceLoader.loadResources(asset)
            asset.releaseSourceData()
            val gridEntity = asset.getFirstEntityByName("__ROMODEL_FLOOR_GRID__")
            val rm = engine.renderableManager
            val nodeByEntity = HashMap<Int, com.logosforgestudios.romodel.engine.scene.SceneNode>()
            val entityByNodeId = HashMap<String, Int>()
            for (n in scene.nodes) {
                val ent = asset.getFirstEntityByName(n.id)
                if (ent != 0) {
                    nodeByEntity[ent] = n
                    entityByNodeId[n.id] = ent
                }
            }
            for (ent in asset.entities) {
                if (rm.hasComponent(ent)) {
                    val ri = rm.getInstance(ent)
                    val isGrid = ent == gridEntity
                    val nodeMat = nodeByEntity[ent]?.material?.sanitized()
                    val blend = nodeMat?.alphaMode == com.logosforgestudios.romodel.engine.scene.MaterialAlphaMode.BLEND
                    rm.setCastShadows(ri, !isGrid && !blend && (nodeMat?.castShadows ?: true))
                    rm.setReceiveShadows(ri, !isGrid && (nodeMat?.receiveShadows ?: true))
                }
            }
            filamentScene.addEntities(asset.entities)
            currentAsset?.let { oldAsset ->
                filamentScene.removeEntities(oldAsset.entities)
                assetLoader.destroyAsset(oldAsset)
            }
            currentAsset = asset
            newAsset = null
            nodeEntityById = entityByNodeId
            appliedTransformByNodeId.clear()
            for (node in scene.nodes) {
                if (node.visible && entityByNodeId.containsKey(node.id)) {
                    appliedTransformByNodeId[node.id] = node.transform
                }
            }
            lastShadowFlagSignature = computeShadowFlagSignature(scene)
            lastStructureSignature = structSig
            lastGeometrySignature = geometrySig
            lastMaterialSignature = materialSig
            presentedScene = scene
            lastTransformSignature = computeTransformSignature(scene)
            lastFailedSignature = Int.MIN_VALUE
        }
        result.onFailure { err ->
            lastFailedSignature = structSig
            newAsset?.let { leaked ->
                runCatching { filamentScene.removeEntities(leaked.entities) }
                runCatching { assetLoader.destroyAsset(leaked) }
            }
            Log.w(FILAMENT_TAG, "Scene rebuild failed, keeping last good scene: ${err.message}")
        }
        lastRebuildFinishedMs = android.os.SystemClock.uptimeMillis()
        lastRebuildDurationMs = lastRebuildFinishedMs - nowMs
        return result.isSuccess
    }

    private fun geometryRebuildIntervalMs(): Long =
        maxOf(GEOMETRY_REBUILD_MIN_INTERVAL_MS, minOf(lastRebuildDurationMs, 120L))

    private fun computeShadowFlagSignature(scene: StudioScene): Int {
        var h = 23
        for (node in scene.nodes) {
            if (node.type != NodeType.MESH) continue
            h = h * 31 + node.id.hashCode()
            h = h * 31 + if (node.visible) 1 else 0
            h = h * 31 + node.material.alphaMode.ordinal
            h = h * 31 + node.material.opacity.toBits()
            h = h * 31 + node.material.baseColor.getOrElse(3) { 1f }.toBits()
            h = h * 31 + if (node.material.castShadows) 1 else 0
            h = h * 31 + if (node.material.receiveShadows) 1 else 0
        }
        return h
    }

    private fun applyShadowFlags(scene: StudioScene) {
        val signature = computeShadowFlagSignature(scene)
        if (signature == lastShadowFlagSignature) return
        lastShadowFlagSignature = signature
        val rm = engine.renderableManager
        for (node in scene.nodes) {
            if (!node.visible || node.type != NodeType.MESH) continue
            val entity = nodeEntityById[node.id] ?: 0
            if (entity != 0 && rm.hasComponent(entity)) {
                val ri = rm.getInstance(entity)
                val material = node.material.sanitized()
                val blend = material.alphaMode == com.logosforgestudios.romodel.engine.scene.MaterialAlphaMode.BLEND
                rm.setCastShadows(ri, !blend && material.castShadows)
                rm.setReceiveShadows(ri, material.receiveShadows)
            }
        }
    }

    private fun syncTransformsIfNeeded(scene: StudioScene) {
        val transSig = computeTransformSignature(scene)
        if (transSig == lastTransformSignature) return
        if (currentAsset == null) return
        var allApplied = true
        val tm = engine.transformManager
        tm.openLocalTransformTransaction()
        try {
            for (node in scene.nodes) {
                if (appliedTransformByNodeId[node.id] == node.transform) continue
                val entity = nodeEntityById[node.id] ?: 0
                if (entity != 0 && tm.hasComponent(entity)) {
                    val ti = tm.getInstance(entity)
                    tm.setTransform(ti, node.transform.toMatrix().m)
                    appliedTransformByNodeId[node.id] = node.transform
                } else if (node.visible) {
                    allApplied = false
                }
            }
        } finally {
            tm.commitLocalTransformTransaction()
        }
        if (allApplied) {
            lastTransformSignature = transSig
        }
    }

    fun hasPendingWork(): Boolean =
        pendingMaterialScene != null ||
            pendingGeometryScene != null ||
            lastFailedSignature != Int.MIN_VALUE

    fun applyMotionQuality(motionActive: Boolean, pp: PostProcessSettings, shadingMode: ShadingMode) {
        if (destroyed) return
        val qualityKey = (if (motionActive) 1 else 0) * 31 + pp.hashCode() * 31 + shadingMode.ordinal
        if (qualityKey == motionQualityKey) return
        if (!motionActive && !motionQualityApplied && motionQualityKey != Int.MIN_VALUE) {
            motionQualityKey = qualityKey
            return
        }
        motionQualityKey = qualityKey
        motionQualityApplied = motionActive
        runCatching {
            view.ambientOcclusionOptions = view.ambientOcclusionOptions.apply {
                enabled = if (motionActive || vulkanSafeMode) false else pp.ssaoEnabled
            }
            view.bloomOptions = view.bloomOptions.apply {
                enabled = if (motionActive || vulkanSafeMode || shadingMode == ShadingMode.SOLID) false else pp.bloomEnabled
            }
            view.setShadowingEnabled(if (motionActive) false else pp.shadowingEnabled)
            view.setShadowType(
                if (motionActive || vulkanSafeMode) View.ShadowType.PCF else pp.shadowType.toFilamentShadowType()
            )
            view.setScreenSpaceRefractionEnabled(
                if (motionActive || vulkanSafeMode) false else pp.screenSpaceRefraction
            )
            view.renderQuality = view.renderQuality.apply {
                hdrColorBuffer = if (motionActive || vulkanSafeMode) {
                    View.QualityLevel.LOW
                } else {
                    pp.hdrQuality.toFilamentQuality()
                }
            }
        }.onFailure { err -> Log.w(FILAMENT_TAG, "Failed applying motion quality: ${err.message}") }
    }

    fun syncNativeOverlay(
        scene: StudioScene,
        selectedNodeId: String?,
        gizmoTool: GizmoTool,
        interactionMode: InteractionMode,
        activeAxis: Int,
        eye: Vec3,
        settings: StudioSettings,
        fovDeg: Float,
        viewportHeightPx: Float
    ): Boolean {
        if (destroyed || vulkanSafeMode) return false
        if (android.os.SystemClock.uptimeMillis() < nativeOverlayRetryAfterMs) return false
        val result = runCatching {
            ensureNativeOverlay()
            if (nativeOverlayActive &&
                scene === lastOverlayScene &&
                selectedNodeId == lastOverlaySelectedNodeId &&
                gizmoTool == lastOverlayGizmoTool &&
                interactionMode == lastOverlayInteractionMode &&
                activeAxis == lastOverlayActiveAxis &&
                eye == lastOverlayEye &&
                settings.outlineColorHex == lastOverlayOutlineColorHex &&
                settings.outlineThickness == lastOverlayOutlineThickness &&
                fovDeg == lastOverlayFovDeg &&
                viewportHeightPx == lastOverlayViewportHeightPx &&
                lastOverlayIndexCount >= 0
            ) {
                return@runCatching lastOverlayIndexCount == 0 || overlayInScene
            }
            overlayBuilder.reset()
            val node = selectedNodeId?.let { scene.findNode(it) }
            if (node != null && node.visible) {
                val cache = node.mesh?.let { overlayOutlineCacheHolder.cacheFor(it) }
                NativeOverlayGeometry.addSelectionOutline(
                    builder = overlayBuilder,
                    scene = scene,
                    node = node,
                    outlineCache = cache,
                    eye = eye,
                    outlineColorHex = settings.outlineColorHex,
                    outlineThickness = settings.outlineThickness,
                    fovDeg = fovDeg,
                    viewportHeightPx = viewportHeightPx
                )
                if (gizmoTool != GizmoTool.SELECT &&
                    interactionMode != InteractionMode.SCULPT &&
                    interactionMode != InteractionMode.SCALP
                ) {
                    NativeOverlayGeometry.addTransformGizmo(
                        builder = overlayBuilder,
                        scene = scene,
                        node = node,
                        tool = gizmoTool,
                        activeAxis = activeAxis,
                        eye = eye,
                        fovDeg = fovDeg,
                        viewportHeightPx = viewportHeightPx
                    )
                }
            }
            uploadNativeOverlay()
            lastOverlayScene = scene
            lastOverlaySelectedNodeId = selectedNodeId
            lastOverlayGizmoTool = gizmoTool
            lastOverlayInteractionMode = interactionMode
            lastOverlayActiveAxis = activeAxis
            lastOverlayEye = eye
            lastOverlayOutlineColorHex = settings.outlineColorHex
            lastOverlayOutlineThickness = settings.outlineThickness
            lastOverlayFovDeg = fovDeg
            lastOverlayViewportHeightPx = viewportHeightPx
            lastOverlayIndexCount = overlayBuilder.indexCount
            nativeOverlayFailures = 0
            node == null || !node.visible || (overlayInScene && overlayBuilder.indexCount > 0)
        }
        result.onFailure { err ->
            Log.w(FILAMENT_TAG, "Native overlay unavailable, keeping Compose outline and gizmo", err)
            disableNativeOverlay()
        }
        return result.getOrDefault(false)
    }

    private fun ensureNativeOverlay() {
        if (nativeOverlayActive) return
        val key = MaterialProvider.MaterialKey().apply {
            unlit = true
            doubleSided = true
            hasVertexColors = true
            alphaMode = 0
        }
        val uvMap = intArrayOf(0, 1, 0, 0, 0, 0, 0, 0)
        runCatching { key.constrainMaterial(uvMap) }
        val instance = materialProvider.createMaterialInstance(
            key, uvMap, "romodel-native-overlay", null
        ) ?: error("Ubershader overlay material instance was null")
        overlayMaterialInstance = instance
        instance.setDepthCulling(false)
        instance.setDepthWrite(false)
        instance.setCullingMode(Material.CullingMode.NONE)
        runCatching { instance.setDoubleSided(true) }
        runCatching {
            if (instance.material.hasParameter("baseColorFactor")) {
                instance.setParameter("baseColorFactor", 1f, 1f, 1f, 1f)
            }
        }
        val required = instance.material.requiredAttributes ?: emptySet()
        val supported = setOf(
            VertexBuffer.VertexAttribute.POSITION,
            VertexBuffer.VertexAttribute.COLOR,
            VertexBuffer.VertexAttribute.UV0,
            VertexBuffer.VertexAttribute.UV1,
            VertexBuffer.VertexAttribute.TANGENTS
        )
        check(required.all { it in supported }) {
            "Ubershader overlay requires unsupported attributes: $required"
        }
        overlayRequiredAttributes = required
        Log.i(FILAMENT_TAG, "Native overlay material required attributes: $required")
        createOverlayBuffers(16384, 24576)
        val entity = EntityManager.get().create()
        overlayEntity = entity
        val initialVertexBuffer = overlayVertexBuffer ?: error("Overlay vertex buffer was null")
        val initialIndexBuffer = overlayIndexBuffer ?: error("Overlay index buffer was null")
        RenderableManager.Builder(1)
            .geometry(
                0,
                RenderableManager.PrimitiveType.TRIANGLES,
                initialVertexBuffer,
                initialIndexBuffer,
                0,
                0
            )
            .material(0, instance)
            .boundingBox(Box(0f, 0f, 0f, 10000f, 10000f, 10000f))
            .culling(false)
            .castShadows(false)
            .receiveShadows(false)
            .fog(false)
            .priority(7)
            .blendOrder(0, 32767)
            .globalBlendOrderEnabled(0, true)
            .build(engine, entity)
        nativeOverlayActive = true
    }

    private fun createOverlayBuffers(vertexCapacity: Int, indexCapacity: Int) {
        val vertexBuilder = VertexBuffer.Builder()
            .vertexCount(vertexCapacity)
            .bufferCount(1)
            .attribute(
                VertexBuffer.VertexAttribute.POSITION,
                0,
                VertexBuffer.AttributeType.FLOAT3,
                RibbonBuilder.POSITION_OFFSET_BYTES,
                RibbonBuilder.STRIDE_BYTES
            )
            .attribute(
                VertexBuffer.VertexAttribute.COLOR,
                0,
                VertexBuffer.AttributeType.FLOAT4,
                RibbonBuilder.COLOR_OFFSET_BYTES,
                RibbonBuilder.STRIDE_BYTES
            )
        vertexBuilder.attribute(
            VertexBuffer.VertexAttribute.UV0,
            0,
            VertexBuffer.AttributeType.FLOAT2,
            RibbonBuilder.UV_OFFSET_BYTES,
            RibbonBuilder.STRIDE_BYTES
        )
        vertexBuilder.attribute(
            VertexBuffer.VertexAttribute.UV1,
            0,
            VertexBuffer.AttributeType.FLOAT2,
            RibbonBuilder.UV1_OFFSET_BYTES,
            RibbonBuilder.STRIDE_BYTES
        )
        if (VertexBuffer.VertexAttribute.TANGENTS in overlayRequiredAttributes) {
            vertexBuilder.attribute(
                VertexBuffer.VertexAttribute.TANGENTS,
                0,
                VertexBuffer.AttributeType.FLOAT4,
                RibbonBuilder.TANGENTS_OFFSET_BYTES,
                RibbonBuilder.STRIDE_BYTES
            )
        }
        overlayVertexBuffer = vertexBuilder.build(engine)
        overlayIndexBuffer = IndexBuffer.Builder()
            .indexCount(indexCapacity)
            .bufferType(IndexBuffer.Builder.IndexType.UINT)
            .build(engine)
        overlayVertexCapacity = vertexCapacity
        overlayIndexCapacity = indexCapacity
    }

    private fun uploadNativeOverlay() {
        val vertexCount = overlayBuilder.vertexCount
        val indexCount = overlayBuilder.indexCount
        if (vertexCount <= 0 || indexCount <= 0) {
            if (overlayInScene && overlayEntity != 0) {
                filamentScene.removeEntity(overlayEntity)
                overlayInScene = false
            }
            return
        }
        if (vertexCount > overlayVertexCapacity || indexCount > overlayIndexCapacity) {
            var nextVertexCapacity = max(overlayVertexCapacity, 1024)
            while (nextVertexCapacity < vertexCount) nextVertexCapacity *= 2
            var nextIndexCapacity = max(overlayIndexCapacity, 1536)
            while (nextIndexCapacity < indexCount) nextIndexCapacity *= 2
            retiredOverlayVertexBuffer = overlayVertexBuffer
            retiredOverlayIndexBuffer = overlayIndexBuffer
            createOverlayBuffers(nextVertexCapacity, nextIndexCapacity)
        }
        val vertexBytes = vertexCount * RibbonBuilder.STRIDE_BYTES
        var vertexUpload = overlayVertexUploadBuffer
        if (vertexUpload == null || vertexUpload.capacity() < vertexBytes) {
            vertexUpload = ByteBuffer.allocateDirect(vertexBytes).order(ByteOrder.nativeOrder())
            overlayVertexUploadBuffer = vertexUpload
        }
        vertexUpload.clear()
        vertexUpload.asFloatBuffer().put(
            overlayBuilder.vertices,
            0,
            vertexCount * RibbonBuilder.FLOATS_PER_VERTEX
        )
        vertexUpload.position(0)
        vertexUpload.limit(vertexBytes)
        overlayVertexBuffer?.setBufferAt(engine, 0, vertexUpload, 0, vertexBytes)

        val indexBytes = indexCount * 4
        var indexUpload = overlayIndexUploadBuffer
        if (indexUpload == null || indexUpload.capacity() < indexBytes) {
            indexUpload = ByteBuffer.allocateDirect(indexBytes).order(ByteOrder.nativeOrder())
            overlayIndexUploadBuffer = indexUpload
        }
        indexUpload.clear()
        indexUpload.asIntBuffer().put(overlayBuilder.indices, 0, indexCount)
        indexUpload.position(0)
        indexUpload.limit(indexBytes)
        overlayIndexBuffer?.setBuffer(engine, indexUpload, 0, indexBytes)

        val currentVertexBuffer = overlayVertexBuffer ?: error("Overlay vertex buffer was null")
        val currentIndexBuffer = overlayIndexBuffer ?: error("Overlay index buffer was null")
        val renderableManager = engine.renderableManager
        if (overlayEntity != 0 && renderableManager.hasComponent(overlayEntity)) {
            val instance = renderableManager.getInstance(overlayEntity)
            renderableManager.setGeometryAt(
                instance,
                0,
                RenderableManager.PrimitiveType.TRIANGLES,
                currentVertexBuffer,
                currentIndexBuffer,
                0,
                indexCount
            )
            renderableManager.setPriority(instance, 7)
            renderableManager.setBlendOrderAt(instance, 0, 32767)
            renderableManager.setGlobalBlendOrderEnabledAt(instance, 0, true)
            renderableManager.setCulling(instance, false)
            renderableManager.setFogEnabled(instance, false)
            renderableManager.setCastShadows(instance, false)
            renderableManager.setReceiveShadows(instance, false)
        }
        if (!overlayInScene && overlayEntity != 0) {
            filamentScene.addEntity(overlayEntity)
            overlayInScene = true
        }
        retiredOverlayVertexBuffer?.let { runCatching { engine.destroyVertexBuffer(it) } }
        retiredOverlayVertexBuffer = null
        retiredOverlayIndexBuffer?.let { runCatching { engine.destroyIndexBuffer(it) } }
        retiredOverlayIndexBuffer = null
    }

    private fun disableNativeOverlay() {
        nativeOverlayFailures++
        nativeOverlayRetryAfterMs = android.os.SystemClock.uptimeMillis() +
            minOf(1000L shl minOf(nativeOverlayFailures, 5), 30000L)
        lastOverlayIndexCount = -1
        lastOverlayScene = null
        destroyNativeOverlay()
    }

    private fun destroyNativeOverlay() {
        if (overlayInScene && overlayEntity != 0) {
            runCatching { filamentScene.removeEntity(overlayEntity) }
            overlayInScene = false
        }
        if (overlayEntity != 0) {
            runCatching { engine.renderableManager.destroy(overlayEntity) }
            runCatching { engine.destroyEntity(overlayEntity) }
            runCatching { EntityManager.get().destroy(overlayEntity) }
            overlayEntity = 0
        }
        overlayVertexBuffer?.let { buffer ->
            runCatching { engine.destroyVertexBuffer(buffer) }
        }
        overlayVertexBuffer = null
        overlayIndexBuffer?.let { buffer ->
            runCatching { engine.destroyIndexBuffer(buffer) }
        }
        overlayIndexBuffer = null
        retiredOverlayVertexBuffer?.let { buffer ->
            runCatching { engine.destroyVertexBuffer(buffer) }
        }
        retiredOverlayVertexBuffer = null
        retiredOverlayIndexBuffer?.let { buffer ->
            runCatching { engine.destroyIndexBuffer(buffer) }
        }
        retiredOverlayIndexBuffer = null
        overlayMaterialInstance?.let { instance ->
            runCatching { engine.destroyMaterialInstance(instance) }
        }
        overlayMaterialInstance = null
        nativeOverlayActive = false
        overlayVertexCapacity = 0
        overlayIndexCapacity = 0
        lastOverlayIndexCount = -1
    }

    fun syncLightsAndEnvironmentIfNeeded(scene: StudioScene, shadingMode: ShadingMode, shadowMapSize: Int) {
        if (destroyed) return
        val clampedShadowMapSize = if (vulkanSafeMode) 512 else shadowMapSize.coerceIn(512, 4096)
        if (scene === lastLightScene &&
            shadingMode == lastLightShadingMode &&
            clampedShadowMapSize == lastShadowMapSize &&
            currentIndirectLight != null &&
            currentSkybox != null
        ) return
        lastLightScene = scene
        lastLightShadingMode = shadingMode
        lastShadowMapSize = clampedShadowMapSize

        val sig = computeLightEnvSignature(scene, shadingMode, clampedShadowMapSize)
        if (sig == lastLightEnvSignature && currentIndirectLight != null && currentSkybox != null) {
            val transformSig = computeLightTransformSignature(scene)
            if (transformSig != lastLightTransformSignature) {
                lastLightTransformSignature = transformSig
                runCatching { updateLightTransformsInPlace(scene) }
                    .onFailure { err -> Log.w(FILAMENT_TAG, "Failed updating light transforms: ${err.message}") }
            }
            return
        }
        lastLightEnvSignature = sig
        lastLightTransformSignature = computeLightTransformSignature(scene)

        runCatching {

            for (entity in activeLightEntities) {
                filamentScene.removeEntity(entity)
                engine.destroyEntity(entity)
                EntityManager.get().destroy(entity)
            }
            activeLightEntities.clear()
            lightEntityByNodeId.clear()

            fun buildShadowOptions(
                bias: Float = 0.0008f,
                nBias: Float = 0.55f,
                farHint: Float = 26f,
                cascades: Int = 4
            ): LightManager.ShadowOptions = LightManager.ShadowOptions().apply {
                mapSize = clampedShadowMapSize
                constantBias = bias.coerceIn(0.0001f, 0.05f)
                normalBias = nBias.coerceIn(0.0f, 3.0f)
                shadowNearHint = 0.25f
                shadowFarHint = farHint.coerceIn(6f, 120f)
                shadowCascades = if (vulkanSafeMode) 1 else cascades.coerceIn(1, 4)
                stable = true
                lispsm = true
                screenSpaceContactShadows = false
            }
            val defaultShadowOpts = buildShadowOptions()

            val isMatCap = shadingMode == ShadingMode.MATCAP
            val isSolid = shadingMode == ShadingMode.SOLID

            if (isMatCap) {

                val keyEntity = EntityManager.get().create()
                LightManager.Builder(LightManager.Type.DIRECTIONAL)
                    .color(1.0f, 0.94f, 0.86f)
                    .intensity(95_000f)
                    .direction(-0.42f, -0.78f, -0.46f)
                    .castShadows(true)
                    .shadowOptions(defaultShadowOpts)
                    .build(engine, keyEntity)
                filamentScene.addEntity(keyEntity)
                activeLightEntities.add(keyEntity)
            }

            val visibleLights = if (isMatCap) emptyList() else {
                scene.nodes.filter { it.visible && it.type == NodeType.LIGHT && it.light != null }
            }
            var directLightCount = if (isMatCap) 1 else 0
            var hemiR = 0f
            var hemiG = 0f
            var hemiB = 0f
            var hemiWeight = 0f

            for (node in visibleLights) {
                val light = node.light ?: continue
                val r = light.color.getOrElse(0) { 1.0f }.coerceIn(0f, 1f)
                val g = light.color.getOrElse(1) { 0.98f }.coerceIn(0f, 1f)
                val b = light.color.getOrElse(2) { 0.94f }.coerceIn(0f, 1f)

                if (light.kind == LightKind.HEMISPHERE) {
                    hemiR += r * light.intensity
                    hemiG += g * light.intensity
                    hemiB += b * light.intensity
                    hemiWeight += light.intensity
                    continue
                }

                val world = scene.getWorldMatrix(node.id)
                val pos = Vec3(world.m[12], world.m[13], world.m[14])
                val rawDir = world.transformDir(Vec3(0f, 0f, -1f))
                val dir = when {
                    light.kind == LightKind.DIRECTIONAL &&
                        abs(node.transform.rotationDeg.x) < 0.01f &&
                        abs(node.transform.rotationDeg.y) < 0.01f &&
                        abs(node.transform.rotationDeg.z) < 0.01f &&
                        pos.lengthSquared() > 1e-4f -> (Vec3.ZERO - pos).normalized()
                    rawDir.lengthSquared() > 1e-5f -> rawDir.normalized()
                    else -> Vec3(-0.45f, -0.82f, -0.36f).normalized()
                }

                val entity = EntityManager.get().create()
                when (light.kind) {
                    LightKind.DIRECTIONAL -> {
                        LightManager.Builder(LightManager.Type.DIRECTIONAL)
                            .color(r, g, b)
                            .intensity(light.intensity.coerceAtLeast(0.05f) * 65_000f)
                            .direction(dir.x, dir.y, dir.z)
                            .castShadows(light.castShadows)
                            .shadowOptions(buildShadowOptions(light.shadowBias, light.shadowNormalBias, light.shadowFar, 4))
                            .build(engine, entity)
                    }
                    LightKind.POINT -> {
                        LightManager.Builder(LightManager.Type.POINT)
                            .color(r, g, b)
                            .intensity(light.intensity.coerceAtLeast(0.05f) * 18_000f)
                            .position(pos.x, pos.y, pos.z)
                            .falloff(light.range.coerceAtLeast(1.0f))
                            .build(engine, entity)
                    }
                    LightKind.SPOT -> {
                        val innerRad = light.spotInnerAngleDeg.coerceIn(1f, 85f) * FILAMENT_DEG_TO_RAD
                        val outerRad = max(light.spotOuterAngleDeg, light.spotInnerAngleDeg + 1f)
                            .coerceIn(2f, 89f) * FILAMENT_DEG_TO_RAD
                        LightManager.Builder(LightManager.Type.SPOT)
                            .color(r, g, b)
                            .intensity(light.intensity.coerceAtLeast(0.05f) * 28_000f)
                            .position(pos.x, pos.y, pos.z)
                            .direction(dir.x, dir.y, dir.z)
                            .falloff(light.range.coerceAtLeast(1.0f))
                            .spotLightCone(innerRad, outerRad)
                            .castShadows(light.castShadows)
                            .shadowOptions(buildShadowOptions(light.shadowBias, light.shadowNormalBias, light.range.coerceIn(6f, 120f), 1))
                            .build(engine, entity)
                    }
                    LightKind.AREA -> {
                        LightManager.Builder(LightManager.Type.FOCUSED_SPOT)
                            .color(r, g, b)
                            .intensity(light.intensity.coerceAtLeast(0.05f) * 32_000f)
                            .position(pos.x, pos.y, pos.z)
                            .direction(dir.x, dir.y, dir.z)
                            .falloff(light.range.coerceAtLeast(1.5f))
                            .spotLightCone(0.42f, 1.15f)
                            .castShadows(light.castShadows)
                            .shadowOptions(buildShadowOptions(light.shadowBias, light.shadowNormalBias, light.range.coerceIn(6f, 120f), 1))
                            .build(engine, entity)
                    }
                    LightKind.HEMISPHERE -> Unit
                }

                filamentScene.addEntity(entity)
                activeLightEntities.add(entity)
                lightEntityByNodeId[node.id] = entity
                directLightCount++
            }


            val hasAnyLightNode = scene.nodes.any { it.type == NodeType.LIGHT }
            if (directLightCount == 0 && !hasAnyLightNode) {
                val fallbackEntity = EntityManager.get().create()
                LightManager.Builder(LightManager.Type.DIRECTIONAL)
                    .color(1.0f, 0.98f, 0.95f)
                    .intensity(85_000f)
                    .direction(-0.48f, -0.78f, -0.40f)
                    .castShadows(true)
                    .shadowOptions(defaultShadowOpts)
                    .build(engine, fallbackEntity)
                filamentScene.addEntity(fallbackEntity)
                activeLightEntities.add(fallbackEntity)
            }

            val effectivePreset = if (isSolid) EnvironmentPreset.STUDIO_NEUTRAL else scene.postProcess.environmentPreset
            val (skyRgb, groundRgb) = presetEnvironmentRgb(effectivePreset)
            val mixSkyR = if (hemiWeight > 0f) (skyRgb[0] * 0.5f + (hemiR / hemiWeight) * 0.5f) else skyRgb[0]
            val mixSkyG = if (hemiWeight > 0f) (skyRgb[1] * 0.5f + (hemiG / hemiWeight) * 0.5f) else skyRgb[1]
            val mixSkyB = if (hemiWeight > 0f) (skyRgb[2] * 0.5f + (hemiB / hemiWeight) * 0.5f) else skyRgb[2]

            val avgR = (mixSkyR + groundRgb[0]) * 0.5f
            val avgG = (mixSkyG + groundRgb[1]) * 0.5f
            val avgB = (mixSkyB + groundRgb[2]) * 0.5f
            val diffR = (mixSkyR - groundRgb[0]) * 0.35f
            val diffG = (mixSkyG - groundRgb[1]) * 0.35f
            val diffB = (mixSkyB - groundRgb[2]) * 0.35f

            val shBands = floatArrayOf(

                avgR, avgG, avgB,

                diffR, diffG, diffB,
                avgR * 0.14f, avgG * 0.14f, avgB * 0.16f,
                avgR * 0.10f, avgG * 0.10f, avgB * 0.12f,

                0.04f, 0.04f, 0.05f,
                0.03f, 0.03f, 0.04f,
                diffR * 0.25f, diffG * 0.25f, diffB * 0.25f,
                0.02f, 0.02f, 0.03f,
                0.03f, 0.03f, 0.03f
            )


            val cacheKey = EnvCubemapKey(
                preset = effectivePreset,
                bgHash = scene.backgroundColor.contentHashCode(),
                hemiHash = (mixSkyR.toBits() * 31 + mixSkyG.toBits()) * 31 + mixSkyB.toBits()
            )
            val cubemap = envCubemapCache[cacheKey] ?: run {
                if (envCubemapCache.size >= 6) {
                    val evictKey = envCubemapCache.entries
                        .firstOrNull { it.value !== currentEnvCubemap }?.key
                    if (evictKey != null) {
                        envCubemapCache.remove(evictKey)?.let { oldTex ->
                            runCatching { engine.destroyTexture(oldTex) }
                        }
                    }
                }
                val created = buildStudioCubemapTexture(
                    engine = engine,
                    preset = effectivePreset,
                    skyRgb = floatArrayOf(mixSkyR, mixSkyG, mixSkyB),
                    groundRgb = groundRgb,
                    bgRgb = scene.backgroundColor
                )
                envCubemapCache[cacheKey] = created
                created
            }

            val iblIntensity = if (isSolid) {
                40_000f
            } else {
                (28_000f * scene.postProcess.ambientIntensity.coerceAtLeast(0.05f)) +
                    (hemiWeight * 10_000f)
            }
            val newIbl = IndirectLight.Builder()
                .reflections(cubemap)
                .irradiance(3, shBands)
                .intensity(iblIntensity)
                .build(engine)
            filamentScene.indirectLight = newIbl
            currentEnvCubemap = cubemap
            currentIndirectLight?.let { old -> engine.destroyIndirectLight(old) }
            currentIndirectLight = newIbl

            val bgR = srgbToLinear(scene.backgroundColor.getOrElse(0) { 0.157f }.coerceIn(0f, 1f))
            val bgG = srgbToLinear(scene.backgroundColor.getOrElse(1) { 0.165f }.coerceIn(0f, 1f))
            val bgB = srgbToLinear(scene.backgroundColor.getOrElse(2) { 0.180f }.coerceIn(0f, 1f))

            val clearOpts = filamentRenderer.clearOptions
            clearOpts.clear = true
            clearOpts.clearColor = floatArrayOf(bgR, bgG, bgB, 1f)
            filamentRenderer.clearOptions = clearOpts

            val newSolidSkybox = Skybox.Builder()
                .color(bgR, bgG, bgB, 1f)
                .build(engine)
            val newSkybox = Skybox.Builder()
                .environment(cubemap)
                .intensity(if (isSolid) 26_000f else 18_000f)
                .build(engine)
            filamentScene.skybox = if (scene.postProcess.showSkybox) newSkybox else newSolidSkybox
            currentSolidSkybox?.let { old -> engine.destroySkybox(old) }
            currentSolidSkybox = newSolidSkybox
            currentSkybox?.let { old -> engine.destroySkybox(old) }
            currentSkybox = newSkybox
        }.onFailure { err ->
            Log.w(FILAMENT_TAG, "Failed updating Filament lights/IBL: ${err.message}")
        }
    }

    fun syncPostProcessIfNeeded(
        requestedPp: PostProcessSettings,
        shadingMode: ShadingMode,
        settings: StudioSettings
    ) {
        if (destroyed) return
        val pp = if (vulkanSafeMode) requestedPp.vulkanSafeCopy() else requestedPp
        if (pp === lastPostProcessRef &&
            shadingMode == lastPostProcessShadingMode &&
            settings === lastPostProcessStudioSettings &&
            currentColorGrading != null
        ) return

        val prevSettings = lastPostProcessStudioSettings
        if (pp == lastPostProcessSnapshot &&
            shadingMode == lastPostProcessShadingMode &&
            prevSettings != null &&
            settings.shadowType == prevSettings.shadowType &&
            settings.hdrQuality == prevSettings.hdrQuality &&
            settings.aoQuality == prevSettings.aoQuality &&
            settings.msaaSamples == prevSettings.msaaSamples &&
            settings.taaEnabled == prevSettings.taaEnabled &&
            settings.fxaaEnabled == prevSettings.fxaaEnabled &&
            settings.ditheringEnabled == prevSettings.ditheringEnabled &&
            settings.ssrEnabled == prevSettings.ssrEnabled &&
            settings.guardBandEnabled == prevSettings.guardBandEnabled &&
            settings.frustumCullingEnabled == prevSettings.frustumCullingEnabled &&
            currentColorGrading != null
        ) {
            lastPostProcessRef = pp
            lastPostProcessStudioSettings = settings
            return
        }

        lastPostProcessRef = pp
        lastPostProcessSnapshot = pp.deepCopy()
        lastPostProcessShadingMode = shadingMode
        lastPostProcessStudioSettings = settings

        runCatching {
            val isSolid = shadingMode == ShadingMode.SOLID
            val isMatCap = shadingMode == ShadingMode.MATCAP
            view.isPostProcessingEnabled = if (isSolid || isMatCap) true else pp.enabled


            filamentScene.skybox = if (pp.showSkybox) currentSkybox else currentSolidSkybox


            val toneMapper: ToneMapper = when {
                isSolid || isMatCap -> ToneMapper.ACES()
                else -> when (pp.toneMapping) {
                    ToneMappingMode.ACES_FILMIC -> ToneMapper.ACES()
                    ToneMappingMode.AGX -> ToneMapper.Agx()
                    ToneMappingMode.FILMIC -> ToneMapper.Filmic()
                    ToneMappingMode.PBR_NEUTRAL -> ToneMapper.PBRNeutralToneMapper()
                    ToneMappingMode.GT7 -> ToneMapper.GT7ToneMapper()
                    ToneMappingMode.GENERIC -> ToneMapper.Generic()
                    ToneMappingMode.LINEAR -> ToneMapper.Linear()
                }
            }

            val gradingBuilder = ColorGrading.Builder()
                .toneMapper(toneMapper)
                .quality(pp.colorGradingQuality.toColorGradingQuality())
            when {
                isSolid -> {
                    gradingBuilder
                        .exposure(1.12f)
                        .contrast(1.0f)
                        .saturation(1.0f)
                        .vibrance(1.0f)
                        .whiteBalance(0f, 0f)
                        .nightAdaptation(0f)
                        .luminanceScaling(false)
                        .gamutMapping(false)
                }
                isMatCap -> {

                    gradingBuilder
                        .exposure(1.08f)
                        .contrast(1.12f)
                        .saturation(0.45f)
                        .vibrance(1.0f)
                        .whiteBalance(0.22f, 0.04f)
                        .nightAdaptation(0f)
                        .luminanceScaling(false)
                        .gamutMapping(false)
                }
                else -> {
                    gradingBuilder
                        .exposure(pp.exposure)
                        .contrast(pp.contrast)
                        .saturation(pp.saturation)
                        .vibrance(pp.vibrance)
                        .whiteBalance(pp.temperature, pp.tint)
                        .nightAdaptation(pp.nightAdaptation)
                        .luminanceScaling(pp.luminanceScaling)
                        .gamutMapping(pp.gamutMapping)
                }
            }
            val newGrading = gradingBuilder.build(engine)
            view.colorGrading = newGrading
            currentColorGrading?.let { old -> engine.destroyColorGrading(old) }
            currentColorGrading = newGrading


            view.ambientOcclusionOptions = view.ambientOcclusionOptions.apply {
                enabled = pp.ssaoEnabled
                aoType = if (pp.aoType == FilamentAoType.GTAO) {
                    View.AmbientOcclusionOptions.AmbientOcclusionType.GTAO
                } else {
                    View.AmbientOcclusionOptions.AmbientOcclusionType.SAO
                }
                quality = pp.ssaoQuality.toFilamentQuality()
                lowPassFilter = pp.ssaoLowPassFilter.toFilamentQuality()
                upsampling = pp.ssaoUpsampling.toFilamentQuality()
                radius = pp.ssaoRadius
                intensity = pp.ssaoIntensity
                power = pp.ssaoPower
                bias = pp.ssaoBias
                bilateralThreshold = pp.ssaoBilateralThreshold
                minHorizonAngleRad = pp.ssaoMinHorizonAngleRad
                resolution = pp.ssaoResolution
                bentNormals = pp.ssaoBentNormals
                ssctEnabled = pp.ssctEnabled
                ssctIntensity = pp.ssctIntensity
            }


            view.setShadowingEnabled(pp.shadowingEnabled)
            view.setShadowType(pp.shadowType.toFilamentShadowType())
            view.softShadowOptions = view.softShadowOptions.apply {
                penumbraScale = pp.softShadowPenumbraScale
                penumbraRatioScale = pp.softShadowPenumbraRatioScale
            }
            view.vsmShadowOptions = view.vsmShadowOptions.apply {
                lightBleedReduction = pp.vsmLightBleedReduction
                anisotropy = pp.vsmAnisotropy
                mipmapping = pp.vsmMipmapping
                highPrecision = pp.vsmHighPrecision
            }


            view.bloomOptions = view.bloomOptions.apply {
                enabled = if (isSolid) false else pp.bloomEnabled
                strength = pp.bloomStrength
                threshold = pp.bloomThreshold
                highlight = pp.bloomHighlight
                levels = pp.bloomLevels.coerceIn(3, 11)
                resolution = pp.bloomResolution.coerceIn(64, 2048)
                quality = pp.bloomQuality.toFilamentQuality()
                blendMode = pp.bloomBlendMode.toFilamentBloomBlendMode()
                lensFlare = pp.bloomLensFlare
                starburst = pp.bloomStarburst
                chromaticAberration = pp.bloomChromaticAberration
                ghostCount = pp.bloomGhostCount.coerceIn(0, 8)
                haloRadius = pp.bloomHaloRadius
                haloThickness = pp.bloomHaloThickness
            }


            view.depthOfFieldOptions = view.depthOfFieldOptions.apply {
                enabled = if (isSolid || isMatCap) false else pp.dofEnabled
                cocScale = pp.dofCocScale
                maxApertureDiameter = pp.dofMaxApertureDiameter
                nativeResolution = pp.dofNativeResolution
            }


            view.screenSpaceReflectionsOptions = view.screenSpaceReflectionsOptions.apply {
                enabled = if (isSolid || vulkanSafeMode) false else (pp.ssrEnabled || settings.ssrEnabled)
                thickness = pp.ssrThickness
                bias = pp.ssrBias
                maxDistance = pp.ssrMaxDistance
                stride = pp.ssrStride
            }
            view.setScreenSpaceRefractionEnabled(pp.screenSpaceRefraction)


            view.vignetteOptions = view.vignetteOptions.apply {
                enabled = if (isSolid) false else pp.vignetteEnabled
                midPoint = pp.vignetteMidPoint
                roundness = pp.vignetteRoundness
                feather = pp.vignetteFeather
                color = floatArrayOf(0f, 0f, 0f, pp.vignetteStrength)
            }


            view.fogOptions = view.fogOptions.apply {
                enabled = pp.fogEnabled
                density = pp.fogDensity
                distance = pp.fogDistance
                cutOffDistance = if (pp.fogCutOffDistance >= 9000f) Float.POSITIVE_INFINITY else pp.fogCutOffDistance
                height = pp.fogHeight
                heightFalloff = pp.fogHeightFalloff
                maximumOpacity = pp.fogMaxOpacity
                fogColorFromIbl = pp.fogColorFromIbl
                inScatteringStart = pp.fogInScatteringStart
                inScatteringSize = pp.fogInScatteringSize
                color = pp.fogColor.copyOf(3)
            }


            view.antiAliasing = if (pp.fxaaEnabled && settings.fxaaEnabled) {
                View.AntiAliasing.FXAA
            } else {
                View.AntiAliasing.NONE
            }
            view.multiSampleAntiAliasingOptions = view.multiSampleAntiAliasingOptions.apply {
                val samples = if (vulkanSafeMode) 0 else if (pp.msaaEnabled) pp.msaaSampleCount else settings.msaaSamples
                enabled = samples >= 2
                sampleCount = samples.coerceIn(2, 4)
                customResolve = pp.msaaCustomResolve
            }
            view.temporalAntiAliasingOptions = view.temporalAntiAliasingOptions.apply {
                enabled = !vulkanSafeMode && (pp.taaEnabled || settings.taaEnabled)
                feedback = pp.taaFeedback
                sharpness = pp.taaSharpness
                preventFlickering = pp.taaPreventFlickering
                historyReprojection = pp.taaHistoryReprojection
            }
            view.dithering = if (!vulkanSafeMode && pp.ditheringEnabled && settings.ditheringEnabled) {
                View.Dithering.TEMPORAL
            } else {
                View.Dithering.NONE
            }
            view.guardBandOptions = view.guardBandOptions.apply {
                enabled = !vulkanSafeMode && (pp.guardBandEnabled || settings.guardBandEnabled)
            }
            view.isFrustumCullingEnabled = pp.frustumCullingEnabled && settings.frustumCullingEnabled
            view.renderQuality = view.renderQuality.apply {
                hdrColorBuffer = pp.hdrQuality.toFilamentQuality()
            }
        }.onFailure { err ->
            Log.w(FILAMENT_TAG, "Failed applying Filament PostProcessSettings: ${err.message}")
        }
    }

    fun destroy() {
        if (destroyed) return
        destroyed = true
        runCatching { engine.flushAndWait() }
        val finalSwapChain = swapChain
        swapChain = null
        if (finalSwapChain != null) {
            runCatching { engine.destroySwapChain(finalSwapChain) }
            runCatching { engine.flushAndWait() }
        }
        runCatching { filamentScene.indirectLight = null }
        runCatching { filamentScene.skybox = null }
        runCatching { view.colorGrading = null }
        runCatching { view.scene = null }
        runCatching { view.camera = null }
        currentAsset?.let { asset ->
            runCatching { filamentScene.removeEntities(asset.entities) }
            runCatching { assetLoader.destroyAsset(asset) }
            currentAsset = null
            nodeEntityById = emptyMap()
        }
        for (entity in activeLightEntities) {
            runCatching { filamentScene.removeEntity(entity) }
            runCatching { engine.destroyEntity(entity) }
            runCatching { EntityManager.get().destroy(entity) }
        }
        activeLightEntities.clear()
        lightEntityByNodeId.clear()
        appliedTransformByNodeId.clear()
        destroyNativeOverlay()
        currentIndirectLight?.let { runCatching { engine.destroyIndirectLight(it) } }
        currentIndirectLight = null
        currentSkybox?.let { runCatching { engine.destroySkybox(it) } }
        currentSolidSkybox?.let { runCatching { engine.destroySkybox(it) } }
        currentSolidSkybox = null
        currentSkybox = null
        for (tex in envCubemapCache.values) {
            runCatching { engine.destroyTexture(tex) }
        }
        envCubemapCache.clear()
        currentEnvCubemap = null
        currentColorGrading?.let { runCatching { engine.destroyColorGrading(it) } }
        currentColorGrading = null
        runCatching { resourceLoader.destroy() }
        runCatching { assetLoader.destroy() }
        runCatching { materialProvider.destroyMaterials() }
        runCatching { materialProvider.destroy() }
        runCatching { engine.destroyView(view) }
        runCatching { engine.destroyScene(filamentScene) }
        runCatching { engine.destroyCameraComponent(cameraEntity) }
        runCatching { EntityManager.get().destroy(cameraEntity) }
        runCatching { engine.destroyRenderer(filamentRenderer) }
        runCatching { engine.flushAndWait() }
        var engineDestroyed = false
        runCatching {
            engine.destroy()
            engineDestroyed = true
        }
        if (!engineDestroyed) {
            runCatching {
                engine.destroy()
                engineDestroyed = true
            }
        }
        if (isVulkan && engineDestroyed) {
            VulkanSafetyGuard.markGracefulExit(appContext)
        }
    }

    private fun buildStudioCubemapTexture(
        engine: Engine,
        preset: EnvironmentPreset,
        skyRgb: FloatArray,
        groundRgb: FloatArray,
        bgRgb: FloatArray
    ): Texture {
        val tex = Texture.Builder()
            .width(CUBEMAP_SIZE)
            .height(CUBEMAP_SIZE)
            .levels(CUBEMAP_LEVELS)
            .sampler(Texture.Sampler.SAMPLER_CUBEMAP)
            .format(Texture.InternalFormat.RGBA8)
            .usage(Texture.Usage.SAMPLEABLE or Texture.Usage.GEN_MIPMAPPABLE)
            .build(engine)

        val faceBytes = CUBEMAP_SIZE * CUBEMAP_SIZE * 4
        val buf = ByteBuffer.allocateDirect(faceBytes * 6)
        val faceOffsets = IntArray(6) { it * faceBytes }

        val horizonR = bgRgb.getOrElse(0) { 0.14f }.coerceIn(0f, 1f) * 0.65f + skyRgb[0] * 0.35f
        val horizonG = bgRgb.getOrElse(1) { 0.16f }.coerceIn(0f, 1f) * 0.65f + skyRgb[1] * 0.35f
        val horizonB = bgRgb.getOrElse(2) { 0.20f }.coerceIn(0f, 1f) * 0.65f + skyRgb[2] * 0.35f

        val keyDir = Vec3(0.45f, 0.78f, 0.43f).normalized()
        val rimDir = Vec3(-0.60f, 0.45f, -0.66f).normalized()
        val (keyTint, rimTint) = when (preset) {
            EnvironmentPreset.SUNSET_WARM -> floatArrayOf(1.0f, 0.72f, 0.45f) to floatArrayOf(0.55f, 0.62f, 0.95f)
            EnvironmentPreset.CYBERPUNK_NEON -> floatArrayOf(0.25f, 0.90f, 1.0f) to floatArrayOf(0.95f, 0.25f, 0.85f)
            EnvironmentPreset.NIGHT_MOON -> floatArrayOf(0.68f, 0.78f, 1.0f) to floatArrayOf(0.25f, 0.35f, 0.60f)
            EnvironmentPreset.OVERCAST_SOFT -> floatArrayOf(0.95f, 0.97f, 1.0f) to floatArrayOf(0.75f, 0.78f, 0.85f)
            EnvironmentPreset.STUDIO_NEUTRAL -> floatArrayOf(1.0f, 0.98f, 0.95f) to floatArrayOf(0.72f, 0.82f, 1.0f)
        }

        for (face in 0 until 6) {
            for (py in 0 until CUBEMAP_SIZE) {
                val v = 2.0f * ((py + 0.5f) / CUBEMAP_SIZE) - 1.0f
                for (px in 0 until CUBEMAP_SIZE) {
                    val u = 2.0f * ((px + 0.5f) / CUBEMAP_SIZE) - 1.0f
                    val (dx, dy, dz) = cubemapDirection(face, u, v)
                    val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f)
                    val nx = dx / len
                    val ny = dy / len
                    val nz = dz / len

                    var r: Float
                    var g: Float
                    var b: Float
                    if (ny >= 0f) {
                        val t = ny.pow(0.65f)
                        r = horizonR + (skyRgb[0] - horizonR) * t
                        g = horizonG + (skyRgb[1] - horizonG) * t
                        b = horizonB + (skyRgb[2] - horizonB) * t
                    } else {
                        val t = (-ny).pow(0.70f)
                        r = horizonR + (groundRgb[0] - horizonR) * t
                        g = horizonG + (groundRgb[1] - horizonG) * t
                        b = horizonB + (groundRgb[2] - horizonB) * t
                    }


                    val keyDot = max(0f, nx * keyDir.x + ny * keyDir.y + nz * keyDir.z)
                    val keyPanel = keyDot.pow(18f) * 0.95f + keyDot.pow(4f) * 0.18f
                    val rimDot = max(0f, nx * rimDir.x + ny * rimDir.y + nz * rimDir.z)
                    val rimPanel = rimDot.pow(14f) * 0.65f

                    r = (r + keyTint[0] * keyPanel + rimTint[0] * rimPanel).coerceIn(0f, 1f)
                    g = (g + keyTint[1] * keyPanel + rimTint[1] * rimPanel).coerceIn(0f, 1f)
                    b = (b + keyTint[2] * keyPanel + rimTint[2] * rimPanel).coerceIn(0f, 1f)

                    buf.put((r * 255f).toInt().coerceIn(0, 255).toByte())
                    buf.put((g * 255f).toInt().coerceIn(0, 255).toByte())
                    buf.put((b * 255f).toInt().coerceIn(0, 255).toByte())
                    buf.put(255.toByte())
                }
            }
        }
        buf.flip()

        val pbd = Texture.PixelBufferDescriptor(buf, Texture.Format.RGBA, Texture.Type.UBYTE)
        tex.setImage(engine, 0, pbd, faceOffsets)
        tex.generateMipmaps(engine)
        return tex
    }

    private fun cubemapDirection(face: Int, u: Float, v: Float): Triple<Float, Float, Float> = when (face) {
        0 -> Triple(1f, -v, -u)
        1 -> Triple(-1f, -v, u)
        2 -> Triple(u, 1f, v)
        3 -> Triple(u, -1f, -v)
        4 -> Triple(u, -v, 1f)
        else -> Triple(-u, -v, -1f)
    }


    private fun srgbToLinear(c: Float): Float {
        return if (c <= 0.04045f) c / 12.92f else Math.pow(((c + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
    }

    private fun meshGeometryHash(mesh: com.logosforgestudios.romodel.engine.scene.MeshData): Int {
        meshGeometryHashCache[mesh]?.let { return it }
        var h = mesh.vertices.contentHashCode()
        h = h * 31 + mesh.normals.contentHashCode()
        h = h * 31 + mesh.uvs.contentHashCode()
        h = h * 31 + mesh.indices.contentHashCode()
        h = h * 31 + (mesh.vertexColors?.contentHashCode() ?: 0)
        if (meshGeometryHashCache.size > 512) meshGeometryHashCache.clear()
        meshGeometryHashCache[mesh] = h
        return h
    }

    private fun computeGeometrySignature(scene: StudioScene, showGrid: Boolean): Int {
        var h = if (showGrid) 1009 else 37
        h = h * 31 + scene.nodes.size
        for (node in scene.nodes) {
            if (!node.visible) continue
            h = h * 31 + node.id.hashCode()
            h = h * 31 + node.type.ordinal
            h = h * 31 + (node.parentId?.hashCode() ?: 0)
            if (node.type == NodeType.MESH) {
                val mesh = node.mesh
                if (mesh != null) h = h * 31 + meshGeometryHash(mesh)
            }
        }
        return h
    }

    private fun computeStructureSignature(scene: StudioScene, showGrid: Boolean): Int {
        return computeGeometrySignature(scene, showGrid) * 31 + computeMaterialSignature(scene)
    }

    private fun computeMaterialSignature(scene: StudioScene): Int {
        var h = 17
        for (node in scene.nodes) {
            if (!node.visible || node.type != NodeType.MESH) continue
            val material = node.material
            h = h * 31 + material.baseColor.contentHashCode()
            h = h * 31 + material.metallic.toBits()
            h = h * 31 + material.roughness.toBits()
            h = h * 31 + material.emissiveColor.contentHashCode()
            h = h * 31 + material.emissiveStrength.toBits()
            h = h * 31 + material.opacity.toBits()
            h = h * 31 + material.alphaMode.ordinal
            h = h * 31 + material.alphaCutoff.toBits()
            h = h * 31 + if (material.doubleSided) 1 else 0
            h = h * 31 + if (material.unshaded) 1 else 0
            h = h * 31 + material.normalScale.toBits()
            h = h * 31 + material.aoStrength.toBits()
            h = h * 31 + material.uvScaleX.toBits()
            h = h * 31 + material.uvScaleY.toBits()
            h = h * 31 + material.uvOffsetX.toBits()
            h = h * 31 + material.uvOffsetY.toBits()
            h = h * 31 + (material.albedoTextureUri?.hashCode() ?: 0)
            h = h * 31 + (material.normalTextureUri?.hashCode() ?: 0)
            h = h * 31 + (material.roughnessTextureUri?.hashCode() ?: 0)
            h = h * 31 + (material.metallicTextureUri?.hashCode() ?: 0)
            h = h * 31 + (material.aoTextureUri?.hashCode() ?: 0)
            h = h * 31 + (material.emissiveTextureUri?.hashCode() ?: 0)
        }
        return h
    }

    private fun computeTransformSignature(scene: StudioScene): Int {
        var h = 17
        for (node in scene.nodes) {
            h = h * 31 + node.id.hashCode()
            h = h * 31 + (node.parentId?.hashCode() ?: 0)
            h = h * 31 + if (node.visible) 1 else 0
            h = h * 31 + node.transform.position.x.toBits()
            h = h * 31 + node.transform.position.y.toBits()
            h = h * 31 + node.transform.position.z.toBits()
            h = h * 31 + node.transform.rotationDeg.x.toBits()
            h = h * 31 + node.transform.rotationDeg.y.toBits()
            h = h * 31 + node.transform.rotationDeg.z.toBits()
            h = h * 31 + node.transform.scale.x.toBits()
            h = h * 31 + node.transform.scale.y.toBits()
            h = h * 31 + node.transform.scale.z.toBits()
        }
        return h
    }

    private fun computeLightEnvSignature(scene: StudioScene, shadingMode: ShadingMode, shadowMapSize: Int): Int {
        var h = scene.backgroundColor.contentHashCode()
        h = h * 31 + shadingMode.ordinal
        h = h * 31 + shadowMapSize
        h = h * 31 + scene.postProcess.ambientIntensity.toBits()
        h = h * 31 + scene.postProcess.environmentPreset.ordinal
        for (node in scene.nodes) {
            if (node.type != NodeType.LIGHT) continue
            h = h * 31 + node.id.hashCode()
            h = h * 31 + if (node.visible) 1 else 0
            if (node.visible) {
                h = h * 31 + (node.light?.hashCode() ?: 0)
            }
        }
        return h
    }

    private fun computeLightTransformSignature(scene: StudioScene): Int {
        var h = 29
        for (node in scene.nodes) {
            if (!node.visible || node.type != NodeType.LIGHT || node.light == null) continue
            if (node.light.kind == LightKind.HEMISPHERE) continue
            h = h * 31 + node.id.hashCode()
            h = h * 31 + scene.getWorldMatrix(node.id).m.contentHashCode()
        }
        return h
    }

    private fun updateLightTransformsInPlace(scene: StudioScene) {
        val lightManager = engine.lightManager
        for (node in scene.nodes) {
            if (!node.visible || node.type != NodeType.LIGHT) continue
            val light = node.light ?: continue
            if (light.kind == LightKind.HEMISPHERE) continue
            val entity = lightEntityByNodeId[node.id] ?: continue
            if (!lightManager.hasComponent(entity)) continue
            val instance = lightManager.getInstance(entity)
            val world = scene.getWorldMatrix(node.id)
            val pos = Vec3(world.m[12], world.m[13], world.m[14])
            val rawDir = world.transformDir(Vec3(0f, 0f, -1f))
            val dir = when {
                light.kind == LightKind.DIRECTIONAL &&
                    abs(node.transform.rotationDeg.x) < 0.01f &&
                    abs(node.transform.rotationDeg.y) < 0.01f &&
                    abs(node.transform.rotationDeg.z) < 0.01f &&
                    pos.lengthSquared() > 1e-4f -> (Vec3.ZERO - pos).normalized()
                rawDir.lengthSquared() > 1e-5f -> rawDir.normalized()
                else -> Vec3(-0.45f, -0.82f, -0.36f).normalized()
            }
            if (light.kind != LightKind.DIRECTIONAL) {
                lightManager.setPosition(instance, pos.x, pos.y, pos.z)
            }
            lightManager.setDirection(instance, dir.x, dir.y, dir.z)
        }
    }

    private fun presetEnvironmentRgb(preset: EnvironmentPreset): Pair<FloatArray, FloatArray> =
        when (preset) {
            EnvironmentPreset.STUDIO_NEUTRAL ->
                floatArrayOf(0.55f, 0.58f, 0.65f) to floatArrayOf(0.20f, 0.21f, 0.24f)
            EnvironmentPreset.SUNSET_WARM ->
                floatArrayOf(0.88f, 0.52f, 0.34f) to floatArrayOf(0.28f, 0.16f, 0.12f)
            EnvironmentPreset.CYBERPUNK_NEON ->
                floatArrayOf(0.24f, 0.55f, 0.85f) to floatArrayOf(0.42f, 0.12f, 0.44f)
            EnvironmentPreset.NIGHT_MOON ->
                floatArrayOf(0.18f, 0.26f, 0.44f) to floatArrayOf(0.06f, 0.08f, 0.12f)
            EnvironmentPreset.OVERCAST_SOFT ->
                floatArrayOf(0.66f, 0.69f, 0.73f) to floatArrayOf(0.30f, 0.31f, 0.34f)
        }
}

private fun FilamentQuality.toFilamentQuality(): View.QualityLevel = when (this) {
    FilamentQuality.LOW -> View.QualityLevel.LOW
    FilamentQuality.MEDIUM -> View.QualityLevel.MEDIUM
    FilamentQuality.HIGH -> View.QualityLevel.HIGH
    FilamentQuality.ULTRA -> View.QualityLevel.ULTRA
}

private fun FilamentQuality.toColorGradingQuality(): ColorGrading.QualityLevel = when (this) {
    FilamentQuality.LOW -> ColorGrading.QualityLevel.LOW
    FilamentQuality.MEDIUM -> ColorGrading.QualityLevel.MEDIUM
    FilamentQuality.HIGH -> ColorGrading.QualityLevel.HIGH
    FilamentQuality.ULTRA -> ColorGrading.QualityLevel.ULTRA
}

private fun FilamentShadowType.toFilamentShadowType(): View.ShadowType = when (this) {
    FilamentShadowType.PCF -> View.ShadowType.PCF
    FilamentShadowType.VSM -> View.ShadowType.VSM
    FilamentShadowType.DPCF -> View.ShadowType.DPCF
    FilamentShadowType.PCSS -> View.ShadowType.PCSS
}

private fun FilamentBloomBlendMode.toFilamentBloomBlendMode(): View.BloomOptions.BlendMode = when (this) {
    FilamentBloomBlendMode.ADD -> View.BloomOptions.BlendMode.ADD
    FilamentBloomBlendMode.INTERPOLATE -> View.BloomOptions.BlendMode.INTERPOLATE
}


private fun projectWorldToCanvas(world: Vec3, vp: Mat4, width: Float, height: Float): Offset? {
    val clip = vp * Vec4(world.x, world.y, world.z, 1f)
    if (clip.w <= 0.001f) return null
    val invW = 1f / clip.w
    val ndcX = clip.x * invW
    val ndcY = clip.y * invW
    if (ndcX < -2.5f || ndcX > 2.5f || ndcY < -2.5f || ndcY > 2.5f) return null
    val sx = (ndcX + 1f) * 0.5f * width
    val sy = (1f - ndcY) * 0.5f * height
    return Offset(sx, sy)
}


private fun DrawScope.drawScalpOverlay(
    scene: StudioScene,
    node: SceneNode,
    selectedFaces: Set<Int>,
    showDensity: Boolean,
    vp: Mat4,
    width: Float,
    height: Float
) {
    val mesh = node.mesh ?: return
    if (mesh.triangleCount <= 0 || mesh.triangleCount > 16000) return
    if (selectedFaces.isEmpty() && (!showDensity || mesh.hairDensity == null)) return
    val world = scene.getWorldMatrix(node.id)
    val vCount = mesh.vertexCount
    val projected = arrayOfNulls<Offset>(vCount)
    for (v in 0 until vCount) {
        val b = v * 3
        val wp = world.transformPoint(Vec3(mesh.vertices[b], mesh.vertices[b + 1], mesh.vertices[b + 2]))
        projected[v] = projectWorldToCanvas(wp, vp, width, height)
    }
    val density = mesh.hairDensity
    var face = 0
    var t = 0
    while (t + 2 < mesh.indices.size) {
        val i0 = mesh.indices[t]
        val i1 = mesh.indices[t + 1]
        val i2 = mesh.indices[t + 2]
        t += 3
        val currentFace = face
        face++
        if (i0 !in 0 until vCount || i1 !in 0 until vCount || i2 !in 0 until vCount) continue
        val p0 = projected[i0] ?: continue
        val p1 = projected[i1] ?: continue
        val p2 = projected[i2] ?: continue
        if (showDensity && density != null) {
            val avg = ((density.getOrNull(i0) ?: 0f) + (density.getOrNull(i1) ?: 0f) + (density.getOrNull(i2) ?: 0f)) / 3f
            if (avg > 0.01f) {
                val fill = Color(
                    red = avg.coerceIn(0f, 1f),
                    green = (0.85f - 0.55f * avg).coerceIn(0f, 1f),
                    blue = (1f - avg).coerceIn(0f, 1f),
                    alpha = 0.16f + 0.52f * avg
                )
                val path = Path()
                path.moveTo(p0.x, p0.y)
                path.lineTo(p1.x, p1.y)
                path.lineTo(p2.x, p2.y)
                path.close()
                drawPath(path = path, color = fill)
            }
        }
        if (currentFace in selectedFaces) {
            val path = Path()
            path.moveTo(p0.x, p0.y)
            path.lineTo(p1.x, p1.y)
            path.lineTo(p2.x, p2.y)
            path.close()
            drawPath(path = path, color = Color(1f, 0.55f, 0.1f, 0.48f))
            drawLine(Color(1f, 0.62f, 0.15f, 0.95f), p0, p1, strokeWidth = 1.6f)
            drawLine(Color(1f, 0.62f, 0.15f, 0.95f), p1, p2, strokeWidth = 1.6f)
            drawLine(Color(1f, 0.62f, 0.15f, 0.95f), p2, p0, strokeWidth = 1.6f)
        }
    }
}

private fun DrawScope.drawMeshEdgesOverlay(
    scene: StudioScene,
    vp: Mat4,
    width: Float,
    height: Float,
    isXray: Boolean,
    outlineColor: Color
) {
    val edgeColor = if (isXray) outlineColor.copy(alpha = 0.28f) else Color(0xCCDAE3F0)
    val strokeW = if (isXray) 1.2f else 1.5f
    for (node in scene.nodes) {
        if (!node.visible || node.type != NodeType.MESH) continue
        val mesh = node.mesh ?: continue
        if (mesh.triangleCount <= 0 || mesh.triangleCount > 8000) continue
        val world = scene.getWorldMatrix(node.id)
        val vCount = mesh.vertexCount
        val projected = arrayOfNulls<Offset>(vCount)
        for (v in 0 until vCount) {
            val b = v * 3
            val wp = world.transformPoint(Vec3(mesh.vertices[b], mesh.vertices[b + 1], mesh.vertices[b + 2]))
            projected[v] = projectWorldToCanvas(wp, vp, width, height)
        }
        var t = 0
        while (t + 2 < mesh.indices.size) {
            val i0 = mesh.indices[t]
            val i1 = mesh.indices[t + 1]
            val i2 = mesh.indices[t + 2]
            t += 3
            if (i0 !in 0 until vCount || i1 !in 0 until vCount || i2 !in 0 until vCount) continue
            val p0 = projected[i0]
            val p1 = projected[i1]
            val p2 = projected[i2]
            if (p0 != null && p1 != null) drawLine(edgeColor, p0, p1, strokeWidth = strokeW)
            if (p1 != null && p2 != null) drawLine(edgeColor, p1, p2, strokeWidth = strokeW)
            if (p2 != null && p0 != null) drawLine(edgeColor, p2, p0, strokeWidth = strokeW)
        }
    }
}

private fun DrawScope.drawProjectedLocalSegment(
    ax: Float, ay: Float, az: Float,
    bx: Float, by: Float, bz: Float,
    mvp: FloatArray,
    halfW: Float,
    halfH: Float,
    color: Color,
    strokeWidth: Float
): Boolean {
    val aw = mvp[3] * ax + mvp[7] * ay + mvp[11] * az + mvp[15]
    if (aw <= 0.001f) return false
    val bw = mvp[3] * bx + mvp[7] * by + mvp[11] * bz + mvp[15]
    if (bw <= 0.001f) return false

    val invAw = 1f / aw
    val ndcAx = (mvp[0] * ax + mvp[4] * ay + mvp[8] * az + mvp[12]) * invAw
    val ndcAy = (mvp[1] * ax + mvp[5] * ay + mvp[9] * az + mvp[13]) * invAw
    if (ndcAx < -2.5f || ndcAx > 2.5f || ndcAy < -2.5f || ndcAy > 2.5f) return false

    val invBw = 1f / bw
    val ndcBx = (mvp[0] * bx + mvp[4] * by + mvp[8] * bz + mvp[12]) * invBw
    val ndcBy = (mvp[1] * bx + mvp[5] * by + mvp[9] * bz + mvp[13]) * invBw
    if (ndcBx < -2.5f || ndcBx > 2.5f || ndcBy < -2.5f || ndcBy > 2.5f) return false

    drawLine(
        color = color,
        start = Offset((ndcAx + 1f) * halfW, (1f - ndcAy) * halfH),
        end = Offset((ndcBx + 1f) * halfW, (1f - ndcBy) * halfH),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round
    )
    return true
}

private fun DrawScope.drawSelectedOutlineOverlay(
    scene: StudioScene,
    node: SceneNode,
    outlineCache: SelectedOutlineCache?,
    vp: Mat4,
    eye: Vec3,
    width: Float,
    height: Float,
    outlineColor: Color,
    strokeWidth: Float
) {
    val world = scene.getWorldMatrix(node.id)
    val mesh = node.mesh

    if (node.type == NodeType.MESH && mesh != null && mesh.vertexCount > 0 && mesh.triangleCount > 0) {
        val mvp = (vp * world).m
        val halfW = width * 0.5f
        val halfH = height * 0.5f


        if (outlineCache != null && outlineCache.edgeCount > 0 && outlineCache.triCount > 0) {
            val det = worldUpper3x3Determinant(world)
            if (abs(det) > 1e-8f) {
                val detSign = if (det < 0f) -1f else 1f
                val localEye = world.inverse().transformPoint(eye)
                val lex = localEye.x
                val ley = localEye.y
                val lez = localEye.z

                val triNormals = outlineCache.triNormals
                val triCenters = outlineCache.triCenters
                val triFrontFacing = outlineCache.triFrontFacing
                val triCount = outlineCache.triCount

                for (t in 0 until triCount) {
                    val tb = t * 3
                    val dot = triNormals[tb] * (lex - triCenters[tb]) +
                        triNormals[tb + 1] * (ley - triCenters[tb + 1]) +
                        triNormals[tb + 2] * (lez - triCenters[tb + 2])
                    triFrontFacing[t] = (dot * detSign) >= 0f
                }

                val verts = mesh.vertices
                val edgeV0 = outlineCache.edgeV0
                val edgeV1 = outlineCache.edgeV1
                val edgeTri0 = outlineCache.edgeTri0
                val edgeTri1 = outlineCache.edgeTri1
                val edgeCount = outlineCache.edgeCount
                val drawAllFrontBoundary = edgeCount < 24

                var drawn = 0
                for (e in 0 until edgeCount) {
                    val t0 = edgeTri0[e]
                    val t1 = edgeTri1[e]
                    val isSilhouette = if (t1 < 0) {
                        triFrontFacing[t0] || drawAllFrontBoundary
                    } else {
                        triFrontFacing[t0] != triFrontFacing[t1]
                    }
                    if (!isSilhouette) continue

                    val b0 = edgeV0[e] * 3
                    val b1 = edgeV1[e] * 3
                    if (drawProjectedLocalSegment(
                            verts[b0], verts[b0 + 1], verts[b0 + 2],
                            verts[b1], verts[b1 + 1], verts[b1 + 2],
                            mvp, halfW, halfH, outlineColor, strokeWidth
                        )
                    ) {
                        drawn++
                    }
                }
                if (drawn > 0) return
            }
        }


        val corners = outlineCache?.localAabbCorners ?: run {
            val aabb = mesh.computeAABB()
            val mn = aabb.min
            val mx = aabb.max
            floatArrayOf(
                mn.x, mn.y, mn.z, mx.x, mn.y, mn.z, mx.x, mx.y, mn.z, mn.x, mx.y, mn.z,
                mn.x, mn.y, mx.z, mx.x, mn.y, mx.z, mx.x, mx.y, mx.z, mn.x, mx.y, mx.z
            )
        }
        var idx = 0
        while (idx + 1 < AABB_EDGE_INDICES.size) {
            val a = AABB_EDGE_INDICES[idx] * 3
            val b = AABB_EDGE_INDICES[idx + 1] * 3
            idx += 2
            drawProjectedLocalSegment(
                corners[a], corners[a + 1], corners[a + 2],
                corners[b], corners[b + 1], corners[b + 2],
                mvp, halfW, halfH, outlineColor, strokeWidth
            )
        }
    } else {

        val pos = Vec3(world.m[12], world.m[13], world.m[14])
        val pt = projectWorldToCanvas(pos, vp, width, height) ?: return
        drawCircle(
            color = outlineColor,
            radius = 22f,
            center = pt,
            style = Stroke(width = strokeWidth)
        )
    }
}

private fun DrawScope.drawLightIconsOverlay(
    scene: StudioScene,
    selectedNodeId: String?,
    vp: Mat4,
    width: Float,
    height: Float,
    outlineColor: Color
) {
    for (node in scene.nodes) {
        if (!node.visible || node.type != NodeType.LIGHT) continue
        val light = node.light ?: continue
        val world = scene.getWorldMatrix(node.id)
        val pos = Vec3(world.m[12], world.m[13], world.m[14])
        val center = projectWorldToCanvas(pos, vp, width, height) ?: continue

        val r = light.color.getOrElse(0) { 1f }.coerceIn(0f, 1f)
        val g = light.color.getOrElse(1) { 0.95f }.coerceIn(0f, 1f)
        val b = light.color.getOrElse(2) { 0.85f }.coerceIn(0f, 1f)
        val tint = Color(r, g, b, 0.95f)
        val isSelected = node.id == selectedNodeId


        drawCircle(color = tint.copy(alpha = 0.24f), radius = 16f, center = center)
        drawCircle(color = tint, radius = 6.5f, center = center)
        drawCircle(
            color = if (isSelected) outlineColor else tint.copy(alpha = 0.85f),
            radius = if (isSelected) 15f else 11f,
            center = center,
            style = Stroke(width = if (isSelected) 2.6f else 1.6f)
        )


        for (k in 0 until 8) {
            val angle = (k * PI / 4.0).toFloat()
            val inner = 13f
            val outer = 18.5f
            drawLine(
                color = tint.copy(alpha = 0.78f),
                start = Offset(center.x + cos(angle) * inner, center.y + sin(angle) * inner),
                end = Offset(center.x + cos(angle) * outer, center.y + sin(angle) * outer),
                strokeWidth = 1.6f,
                cap = StrokeCap.Round
            )
        }
    }
}

private val GIZMO_AXES = arrayOf(Vec3.UNIT_X, Vec3.UNIT_Y, Vec3.UNIT_Z)
private val GIZMO_AXIS_COLORS = arrayOf(Color(0xFFF23D3D), Color(0xFF3DE057), Color(0xFF3D8AFA))
private val GIZMO_HIGHLIGHT_COLOR = Color(0xFFFFEB3D)

private fun DrawScope.drawTransformGizmoOverlay(
    scene: StudioScene,
    node: SceneNode,
    tool: GizmoTool,
    activeAxis: Int,
    eye: Vec3,
    vp: Mat4,
    width: Float,
    height: Float,
    arrowheadPath: Path
) {
    val world = scene.getWorldMatrix(node.id)
    val origin = Vec3(world.m[12], world.m[13], world.m[14])
    val scale = (eye.distanceTo(origin) * 0.16f).coerceIn(0.45f, 18.0f)
    val origin2d = projectWorldToCanvas(origin, vp, width, height) ?: return

    val axes = GIZMO_AXES
    val colors = GIZMO_AXIS_COLORS
    val highlight = GIZMO_HIGHLIGHT_COLOR

    for (axis in 0..2) {
        val col = if (axis == activeAxis) highlight else colors[axis]
        when (tool) {
            GizmoTool.MOVE -> {
                val tip3d = origin + axes[axis] * (scale * 1.15f)
                val tip2d = projectWorldToCanvas(tip3d, vp, width, height) ?: continue
                drawLine(
                    color = col,
                    start = origin2d,
                    end = tip2d,
                    strokeWidth = if (axis == activeAxis) 5.5f else 4.2f,
                    cap = StrokeCap.Round
                )
                drawArrowhead(origin2d, tip2d, col, arrowheadPath)
            }
            GizmoTool.SCALE -> {
                val tip3d = origin + axes[axis] * (scale * 1.08f)
                val tip2d = projectWorldToCanvas(tip3d, vp, width, height) ?: continue
                drawLine(
                    color = col,
                    start = origin2d,
                    end = tip2d,
                    strokeWidth = if (axis == activeAxis) 5.5f else 4.2f,
                    cap = StrokeCap.Round
                )
                val boxHalf = 8f
                drawRect(
                    color = col,
                    topLeft = Offset(tip2d.x - boxHalf, tip2d.y - boxHalf),
                    size = Size(boxHalf * 2f, boxHalf * 2f)
                )
            }
            GizmoTool.ROTATE -> {
                val u = when (axis) {
                    0 -> Vec3.UNIT_Y
                    1 -> Vec3.UNIT_X
                    else -> Vec3.UNIT_X
                }
                val v = when (axis) {
                    0 -> Vec3.UNIT_Z
                    1 -> Vec3.UNIT_Z
                    else -> Vec3.UNIT_Y
                }
                val segments = 36
                var prev: Offset? = null
                for (s in 0..segments) {
                    val a = (2.0 * PI * s / segments).toFloat()
                    val pt3d = origin + (u * (cos(a) * scale)) + (v * (sin(a) * scale))
                    val pt2d = projectWorldToCanvas(pt3d, vp, width, height)
                    if (prev != null && pt2d != null) {
                        drawLine(
                            color = col,
                            start = prev,
                            end = pt2d,
                            strokeWidth = if (axis == activeAxis) 4.8f else 3.2f,
                            cap = StrokeCap.Round
                        )
                    }
                    prev = pt2d
                }
            }
            GizmoTool.SELECT -> Unit
        }
    }
}

private fun DrawScope.drawArrowhead(start: Offset, tip: Offset, color: Color, path: Path) {
    val dx = tip.x - start.x
    val dy = tip.y - start.y
    val len = hypot(dx, dy)
    if (len < 6f) return
    val ux = dx / len
    val uy = dy / len
    val px = -uy
    val py = ux
    val headLen = 18f
    val headWidth = 8.5f

    val base = Offset(tip.x - ux * headLen, tip.y - uy * headLen)
    val left = Offset(base.x + px * headWidth, base.y + py * headWidth)
    val right = Offset(base.x - px * headWidth, base.y - py * headWidth)

    path.reset()
    path.moveTo(tip.x, tip.y)
    path.lineTo(left.x, left.y)
    path.lineTo(right.x, right.y)
    path.close()
    drawPath(path = path, color = color)
}
