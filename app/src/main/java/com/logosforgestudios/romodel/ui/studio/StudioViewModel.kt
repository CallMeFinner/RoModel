package com.logosforgestudios.romodel.ui.studio

import com.logosforgestudios.romodel.engine.mesh.KnifeTool
import com.logosforgestudios.romodel.engine.vfx.VfxManager
import com.logosforgestudios.romodel.engine.vfx.VfxPresets
import com.logosforgestudios.romodel.engine.vfx.VfxTemplate
import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.logosforgestudios.romodel.engine.anim.AnimationEngine
import com.logosforgestudios.romodel.engine.io.CrashLogger
import com.logosforgestudios.romodel.engine.io.ModelExchange
import com.logosforgestudios.romodel.engine.io.ModelImporter
import com.logosforgestudios.romodel.engine.io.ProjectLoadResult
import com.logosforgestudios.romodel.engine.io.ProjectStorage
import com.logosforgestudios.romodel.engine.scene.VfxEmitterRecord
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.logosforgestudios.romodel.engine.mcp.RoModelMcpServer
import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.mesh.Axis
import com.logosforgestudios.romodel.engine.mesh.MeshOperations
import com.logosforgestudios.romodel.engine.mesh.PartPreset
import com.logosforgestudios.romodel.engine.mesh.PrimitiveGenerator
import com.logosforgestudios.romodel.engine.mesh.ScalpPaintMode
import com.logosforgestudios.romodel.engine.mesh.ScalpTools
import com.logosforgestudios.romodel.engine.mesh.SculptTools
import com.logosforgestudios.romodel.engine.mesh.UvProjectionMode
import com.logosforgestudios.romodel.engine.rig.RiggingEngine
import com.logosforgestudios.romodel.engine.scene.AnimationClip
import com.logosforgestudios.romodel.engine.scene.BoneData
import com.logosforgestudios.romodel.engine.scene.EasingType
import com.logosforgestudios.romodel.engine.scene.EnvironmentPreset
import com.logosforgestudios.romodel.engine.scene.GizmoTool
import com.logosforgestudios.romodel.engine.scene.InteractionMode
import com.logosforgestudios.romodel.engine.scene.LightData
import com.logosforgestudios.romodel.engine.scene.LightKind
import com.logosforgestudios.romodel.engine.scene.MaterialData
import com.logosforgestudios.romodel.engine.scene.MaterialMath
import com.logosforgestudios.romodel.engine.scene.MeshData
import com.logosforgestudios.romodel.engine.scene.NodeType
import com.logosforgestudios.romodel.engine.scene.PostProcessSettings
import com.logosforgestudios.romodel.engine.scene.ProjectMetadata
import com.logosforgestudios.romodel.engine.scene.SceneNode
import com.logosforgestudios.romodel.engine.scene.SculptBrush
import com.logosforgestudios.romodel.engine.scene.SculptFalloff
import com.logosforgestudios.romodel.engine.scene.ShadingMode
import com.logosforgestudios.romodel.engine.scene.StudioScene
import com.logosforgestudios.romodel.engine.scene.StudioSettings
import com.logosforgestudios.romodel.engine.scene.ToneMappingMode
import com.logosforgestudios.romodel.engine.scene.Transform
import com.logosforgestudios.romodel.engine.undo.UndoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

enum class InspectorTab(val label: String) {
    OUTLINER("Hierarchy"),
    POST_FX("Post-FX"),
    TRANSFORM("Transform"),
    MATERIAL("Material"),
    SCULPT("Sculpt"),
    SCALP("Part Tools"),
    RIG("Rig")
}

data class VfxEmitterSummary(
    val id: String,
    val name: String,
    val isPlaying: Boolean,
    val attachedNodeId: String?,
    val position: Vec3
)

data class StudioUiState(
    val scene: StudioScene,
    val selectedNodeId: String? = null,
    val shadingMode: ShadingMode = ShadingMode.PBR,
    val interactionMode: InteractionMode = InteractionMode.OBJECT,
    val gizmoTool: GizmoTool = GizmoTool.MOVE,
    val sculptBrush: SculptBrush = SculptBrush.DRAW,
    val sculptRadius: Float = 0.65f,
    val sculptStrength: Float = 0.28f,
    val sculptInvert: Boolean = false,
    val sculptSymmetryX: Boolean = false,
    val sculptSymmetryY: Boolean = false,
    val sculptSymmetryZ: Boolean = false,
    val sculptFalloff: SculptFalloff = SculptFalloff.SMOOTH,
    val sculptStabilize: Boolean = true,
    val scalpPaintMode: ScalpPaintMode = ScalpPaintMode.SELECT,
    val scalpBrushRadius: Float = 0.45f,
    val scalpSubtract: Boolean = false,
    val scalpBlur: Boolean = false,
    val scalpSelectedFaces: Set<Int> = emptySet(),
    val scalpSelectionNodeId: String? = null,
    val partPreset: PartPreset = PartPreset.SCALP,
    val partOffsetScale: Float = 1f,
    val activeTab: InspectorTab = InspectorTab.OUTLINER,
    val inspectorExpanded: Boolean = true,
    val timelineExpanded: Boolean = false,
    val currentFrame: Float = 0f,
    val isPlaying: Boolean = false,
    val autoKey: Boolean = false,
    val fps: Int = 60,
    val renderFps: Int = 60,
    val gizmoSensitivity: Float = 1.0f,
    val snapToGrid: Boolean = false,
    val gridStep: Float = 0.5f,
    val angleSnapDeg: Float = 15.0f,
    val postProcessSelected: Boolean = false,
    val showGrid: Boolean = true,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val vfxEmitters: List<VfxEmitterSummary> = emptyList(),
    val mcpRunning: Boolean = false,
    val mcpUrl: String = "",
    val mcpRelayBaseUrl: String = RoModelMcpServer.DEFAULT_CLOUD_RELAY_URL,
    val mcpSessionCode: String = "",
    val mcpRelayConnected: Boolean = false,
    val mcpPublicUrl: String = "",
    val mcpRequestCount: Int = 0,
    val mcpLastAction: String? = null,
    val statusMessage: String? = null,
    val sceneVersion: Int = 0,
    val isDirty: Boolean = false,
    val loadErrorMessage: String? = null
) {
    val showInspector: Boolean
        get() = inspectorExpanded

    val showTimeline: Boolean
        get() = timelineExpanded

    val showWireframeOverlay: Boolean
        get() = shadingMode == ShadingMode.WIREFRAME

    val totalFrames: Int
        get() {
            val activeClip = scene.activeClipId?.let { id -> scene.clips.firstOrNull { it.id == id } }
                ?: scene.clips.firstOrNull()
            val duration = activeClip?.durationSec?.coerceAtLeast(0.1f) ?: 4.0f
            return (duration * fps.coerceIn(1, 120)).roundToInt().coerceAtLeast(1)
        }
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val undoManager = UndoManager()
    private val saveMutex = Mutex()
    private var playbackJob: Job? = null
    private var loadJob: Job? = null
    private var autosaveJob: Job? = null
    private var autosaveIntervalSec: Int = 120
    private var loadedProjectCorrupt: Boolean = false
    private var mcpServerCreated: Boolean = false
    private var gizmoDragUndoCaptured = false
    private var gizmoDragStartTransform: Transform? = null
    private var gizmoAccumDelta: Float = 0f
    private var gizmoDragScene: StudioScene? = null
    private var gizmoDragBaseScene: StudioScene? = null
    private var gizmoDragNodeId: String? = null
    private var gizmoUndoPushed = false
    private var sculptStrokeUndoCaptured = false
    private var lastSculptLocalHit: Vec3? = null
    private var lastScalpLocalHit: Vec3? = null
    private var previousNonWireframeShading: ShadingMode = ShadingMode.PBR


    val vfxManager = VfxManager()
    private val vfxAttachments = LinkedHashMap<String, String>()

    private val mcpPrefs = application.getSharedPreferences(MCP_PREFS_NAME, Context.MODE_PRIVATE)

    private val initialRelayBaseUrl: String =
        mcpPrefs.getString(KEY_MCP_RELAY_URL, null)
            ?.takeIf { it.isNotBlank() }
            ?: RoModelMcpServer.DEFAULT_CLOUD_RELAY_URL

    private val initialSessionCode: String =
        mcpPrefs.getString(KEY_MCP_SESSION_CODE, null)
            ?.takeIf { it.length >= 4 }
            ?: RoModelMcpServer.generateSessionCode().also { code ->
                mcpPrefs.edit().putString(KEY_MCP_SESSION_CODE, code).apply()
            }

    private val mcpServer by lazy {
        mcpServerCreated = true
        RoModelMcpServer(this, initialSessionCode) { running, localUrl, relayConnected, publicUrl, count, lastAction ->
            _uiState.update { state ->
                state.copy(
                    mcpRunning = running,
                    mcpUrl = localUrl,
                    mcpRelayConnected = relayConnected,
                    mcpPublicUrl = publicUrl,
                    mcpRequestCount = count,
                    mcpLastAction = lastAction
                )
            }
        }
    }

    private val initialScene: StudioScene = createStarterScene()
    private val _uiState = MutableStateFlow(
        StudioUiState(
            scene = initialScene,
            selectedNodeId = initialScene.nodes.firstOrNull { it.type == NodeType.MESH }?.id,
            fps = initialScene.clips.firstOrNull()?.fps ?: DEFAULT_FPS,
            mcpRelayBaseUrl = initialRelayBaseUrl,
            mcpSessionCode = initialSessionCode,
            mcpPublicUrl = RoModelMcpServer.buildPublicUrl(initialRelayBaseUrl, initialSessionCode)
        )
    )
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()


    var onFrameCameraRequest: (() -> Unit)? = null


    var onRenderViewportRequest: (((Bitmap) -> Unit) -> Unit)? = null


    fun addVfxPreset(
        presetName: String,
        position: Vec3? = null,
        attachToSelected: Boolean = false,
        attachNodeId: String? = null
    ): String? {
        val normalized = presetName.trim().lowercase(Locale.US)
        val template: VfxTemplate = when (normalized) {
            "fire" -> VfxPresets.fire()
            "smoke" -> VfxPresets.smoke()
            "sparkle", "sparkles", "sparks" -> VfxPresets.sparkle()
            "explosion", "boom" -> VfxPresets.explosion()
            "rain" -> VfxPresets.rain()
            else -> {
                setStatus("Unknown VFX preset: $presetName")
                return null
            }
        }

        val state = _uiState.value
        val resolvedAttachId = attachNodeId?.takeIf { state.scene.findNode(it) != null }
            ?: if (attachToSelected) state.selectedNodeId?.takeIf { state.scene.findNode(it) != null } else null

        val spawnPos = position ?: when {
            resolvedAttachId != null -> {
                val m = state.scene.getWorldMatrix(resolvedAttachId).m
                Vec3(m[12], m[13], m[14])
            }
            normalized == "rain" -> Vec3(0f, 5.5f, 0f)
            else -> Vec3(0f, 0.5f, 0f)
        }

        val emitterId = vfxManager.createEmitter(template, spawnPos)
        if (resolvedAttachId != null) {
            vfxAttachments[emitterId] = resolvedAttachId
        }
        vfxManager.play(emitterId)
        publishVfxState()
        syncVfxEmittersToScene(undoLabel = "Add ${template.name} VFX", status = "Spawned ${template.name} VFX")
        return emitterId
    }

    fun toggleVfxEmitterPlay(emitterId: String) {
        val emitter = vfxManager.getEmitter(emitterId) ?: return
        if (emitter.isPlaying) {
            vfxManager.pause(emitterId)
        } else {
            vfxManager.resume(emitterId)
        }
        publishVfxState()
        syncVfxEmittersToScene(undoLabel = null)
    }

    fun pauseVfxEmitter(emitterId: String) {
        val emitter = vfxManager.getEmitter(emitterId) ?: return
        if (emitter.isPlaying) {
            vfxManager.pause(emitterId)
            publishVfxState()
            syncVfxEmittersToScene(undoLabel = null)
        }
    }

    fun replayVfxEmitter(emitterId: String) {
        vfxManager.play(emitterId)
        publishVfxState()
        syncVfxEmittersToScene(undoLabel = null)
    }

    fun removeVfxEmitter(emitterId: String) {
        vfxManager.removeEmitter(emitterId)
        vfxAttachments.remove(emitterId)
        publishVfxState()
        syncVfxEmittersToScene(undoLabel = "Remove VFX", status = "Removed VFX emitter")
    }

    fun clearAllVfx() {
        vfxManager.clear()
        vfxAttachments.clear()
        publishVfxState()
        syncVfxEmittersToScene(undoLabel = "Clear All VFX", status = "Cleared all VFX emitters")
    }

    private fun resolveVfxTemplate(presetName: String): VfxTemplate? {
        return when (presetName.trim().lowercase(Locale.US)) {
            "fire" -> VfxPresets.fire()
            "smoke" -> VfxPresets.smoke()
            "sparkle", "sparkles", "sparks" -> VfxPresets.sparkle()
            "explosion", "boom" -> VfxPresets.explosion()
            "rain" -> VfxPresets.rain()
            else -> null
        }
    }

    private fun syncVfxEmittersToScene(undoLabel: String?, status: String? = null) {
        val records = vfxManager.allEmitters().map { e ->
            VfxEmitterRecord(
                id = e.id,
                presetName = e.template.name,
                position = Vec3(e.worldPosition.x, e.worldPosition.y, e.worldPosition.z),
                attachedNodeId = vfxAttachments[e.id],
                isPlaying = e.isPlaying
            )
        }
        mutateScene(undoLabel = undoLabel, status = status) { scene ->
            scene.copy(vfxEmitters = records)
        }
    }

    private fun hydrateVfxFromScene(scene: StudioScene) {
        vfxManager.clear()
        vfxAttachments.clear()
        for (record in scene.vfxEmitters) {
            val template = resolveVfxTemplate(record.presetName) ?: continue
            val emitterId = vfxManager.createEmitter(template, record.position)
            val attachId = record.attachedNodeId?.takeIf { scene.findNode(it) != null }
            if (attachId != null) {
                vfxAttachments[emitterId] = attachId
            }
            if (record.isPlaying) {
                vfxManager.play(emitterId)
            } else {
                vfxManager.pause(emitterId)
            }
        }
        publishVfxState()
    }


    fun updateVfx(dtSec: Float) {
        if (vfxManager.allEmitters().isEmpty()) return
        val scene = _uiState.value.scene
        if (vfxAttachments.isNotEmpty()) {
            val iter = vfxAttachments.entries.iterator()
            while (iter.hasNext()) {
                val (emitterId, nodeId) = iter.next()
                if (scene.findNode(nodeId) != null) {
                    val m = scene.getWorldMatrix(nodeId).m
                    vfxManager.setPosition(emitterId, Vec3(m[12], m[13], m[14]))
                } else {
                    iter.remove()
                }
            }
        }
        vfxManager.update(dtSec.coerceIn(0f, 0.1f))
    }

    private fun publishVfxState() {
        val summaries = vfxManager.allEmitters().map { e ->
            VfxEmitterSummary(
                id = e.id,
                name = e.template.name,
                isPlaying = e.isPlaying,
                attachedNodeId = vfxAttachments[e.id],
                position = e.worldPosition
            )
        }
        _uiState.update { it.copy(vfxEmitters = summaries) }
    }


    fun toggleMcpServer(port: Int = RoModelMcpServer.DEFAULT_PORT) {
        if (mcpServer.isRunning) {
            stopMcpServer()
        } else {
            startMcpServer(port)
        }
    }

    fun startMcpServer(port: Int = RoModelMcpServer.DEFAULT_PORT) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = mcpServer.start(port)
            result.onSuccess { url ->
                setStatus("MCP Server active at $url")
            }.onFailure { err ->
                setStatus("MCP Server error: ${err.message ?: "port busy"}")
            }
        }
    }

    fun stopMcpServer() {
        viewModelScope.launch(Dispatchers.IO) {
            mcpServer.stop()
            setStatus("MCP Server stopped")
        }
    }

    fun updateMcpRelayBaseUrl(url: String) {
        val cleaned = RoModelMcpServer.normalizeBaseUrl(url).ifEmpty { RoModelMcpServer.DEFAULT_CLOUD_RELAY_URL }
        mcpPrefs.edit().putString(KEY_MCP_RELAY_URL, cleaned).apply()
        val code = _uiState.value.mcpSessionCode
        _uiState.update {
            it.copy(
                mcpRelayBaseUrl = cleaned,
                mcpPublicUrl = RoModelMcpServer.buildPublicUrl(cleaned, code)
            )
        }
    }

    fun toggleMcpCloudRelay(relayBaseUrl: String = _uiState.value.mcpRelayBaseUrl) {
        if (mcpServer.isRelayConnected) {
            disconnectMcpCloudRelay()
        } else {
            connectMcpCloudRelay(relayBaseUrl)
        }
    }

    fun connectMcpCloudRelay(relayBaseUrl: String = _uiState.value.mcpRelayBaseUrl) {
        val cleaned = RoModelMcpServer.normalizeBaseUrl(relayBaseUrl)
            .ifEmpty { RoModelMcpServer.DEFAULT_CLOUD_RELAY_URL }
        val code = _uiState.value.mcpSessionCode
        updateMcpRelayBaseUrl(cleaned)
        viewModelScope.launch(Dispatchers.IO) {
            val res = mcpServer.connectRelay(cleaned, code)
            res.onSuccess { publicUrl ->
                setStatus("Cloud MCP connected: $publicUrl")
            }.onFailure { err ->
                setStatus("Cloud Relay error: ${err.message ?: "failed"}")
            }
        }
    }

    fun disconnectMcpCloudRelay() {
        viewModelScope.launch(Dispatchers.IO) {
            mcpServer.disconnectRelay()
            setStatus("Cloud MCP Relay disconnected")
        }
    }

    fun regenerateMcpSessionCode() {
        val newCode = RoModelMcpServer.generateSessionCode()
        mcpPrefs.edit().putString(KEY_MCP_SESSION_CODE, newCode).apply()
        val base = _uiState.value.mcpRelayBaseUrl.ifBlank { RoModelMcpServer.DEFAULT_CLOUD_RELAY_URL }
        val newPublicUrl = RoModelMcpServer.buildPublicUrl(base, newCode)
        val wasConnected = mcpServer.isRelayConnected
        mcpServer.setSessionCode(newCode)
        _uiState.update {
            it.copy(
                mcpSessionCode = newCode,
                mcpPublicUrl = newPublicUrl
            )
        }
        if (wasConnected) {
            connectMcpCloudRelay(base)
        }
        setStatus("Generated new MCP session code: $newCode")
    }


    fun loadProject(projectId: String) {
        loadJob?.cancel()
        stopPlayback()
        gizmoDragUndoCaptured = false
        gizmoDragScene = null
        gizmoDragBaseScene = null
        gizmoDragNodeId = null
        gizmoUndoPushed = false
        gizmoDragStartTransform = null
        gizmoAccumDelta = 0f
        sculptStrokeUndoCaptured = false
        lastSculptLocalHit = null
        lastScalpLocalHit = null
        _uiState.update { it.copy(scalpSelectedFaces = emptySet(), scalpSelectionNodeId = null) }
        undoManager.clear()
        vfxManager.clear()
        vfxAttachments.clear()

        loadJob = viewModelScope.launch {
            val loadResult = withContext(Dispatchers.IO) {
                runCatching {
                    ProjectStorage.loadProjectDetailed(getApplication<Application>(), projectId)
                }.getOrElse { err ->
                    ProjectLoadResult.Corrupt(projectId, err.message ?: err.javaClass.simpleName)
                }
            }

            when (loadResult) {
                is ProjectLoadResult.Success -> {
                    loadedProjectCorrupt = false
                    val resolvedScene = ensureActiveClip(loadResult.scene)
                    val firstSelectable = resolvedScene.nodes.firstOrNull { it.type == NodeType.MESH }?.id
                        ?: resolvedScene.nodes.firstOrNull()?.id
                    val clipFps = getActiveClip(resolvedScene)?.fps?.coerceIn(1, 120) ?: DEFAULT_FPS
                    hydrateVfxFromScene(resolvedScene)
                    _uiState.update { state ->
                        state.copy(
                            scene = resolvedScene,
                            selectedNodeId = firstSelectable,
                            currentFrame = 0f,
                            isPlaying = false,
                            fps = clipFps,
                            canUndo = undoManager.canUndo,
                            canRedo = undoManager.canRedo,
                            isDirty = false,
                            loadErrorMessage = null,
                            statusMessage = "Loaded \"${resolvedScene.metadata.name}\"",
                            sceneVersion = state.sceneVersion + 1
                        )
                    }
                }
                is ProjectLoadResult.NotFound -> {
                    loadedProjectCorrupt = false
                    val resolvedScene = ensureActiveClip(createStarterScene(projectId = projectId))
                    val firstSelectable = resolvedScene.nodes.firstOrNull { it.type == NodeType.MESH }?.id
                        ?: resolvedScene.nodes.firstOrNull()?.id
                    val clipFps = getActiveClip(resolvedScene)?.fps?.coerceIn(1, 120) ?: DEFAULT_FPS
                    _uiState.update { state ->
                        state.copy(
                            scene = resolvedScene,
                            selectedNodeId = firstSelectable,
                            currentFrame = 0f,
                            isPlaying = false,
                            fps = clipFps,
                            vfxEmitters = emptyList(),
                            canUndo = undoManager.canUndo,
                            canRedo = undoManager.canRedo,
                            isDirty = false,
                            loadErrorMessage = null,
                            statusMessage = "Created new studio scene",
                            sceneVersion = state.sceneVersion + 1
                        )
                    }
                }
                is ProjectLoadResult.Corrupt -> {
                    loadedProjectCorrupt = true
                    val safeScene = ensureActiveClip(createStarterScene(projectId = "recovery_${UUID.randomUUID()}"))
                    val errorText = "Could not load \"${loadResult.fileName}\": ${loadResult.message}. Original file was left untouched."
                    _uiState.update { state ->
                        state.copy(
                            scene = safeScene,
                            selectedNodeId = safeScene.nodes.firstOrNull { it.type == NodeType.MESH }?.id,
                            currentFrame = 0f,
                            isPlaying = false,
                            vfxEmitters = emptyList(),
                            canUndo = false,
                            canRedo = false,
                            isDirty = false,
                            loadErrorMessage = errorText,
                            statusMessage = errorText,
                            sceneVersion = state.sceneVersion + 1
                        )
                    }
                }
            }
        }
    }

    fun dismissLoadError() {
        _uiState.update { it.copy(loadErrorMessage = null) }
    }

    fun saveProject() {
        viewModelScope.launch {
            saveProjectAndAwait()
        }
    }

    suspend fun saveProjectAndAwait(): Boolean {
        if (loadedProjectCorrupt) {
            setStatus("Cannot overwrite corrupt project file; export or create a new project")
            return false
        }
        return saveMutex.withLock {
            val stateBefore = _uiState.value
            val versionBefore = stateBefore.sceneVersion
            val snapshot = stateBefore.scene.deepCopy().let { current ->
                current.copy(
                    metadata = current.metadata.copy(
                        modifiedAtEpochMs = System.currentTimeMillis()
                    )
                )
            }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    ProjectStorage.saveProject(getApplication<Application>(), snapshot)
                }
            }
            _uiState.update { state ->
                val stillClean = result.isSuccess && state.sceneVersion == versionBefore
                state.copy(
                    scene = if (stillClean) snapshot else state.scene,
                    isDirty = if (stillClean) false else state.isDirty,
                    statusMessage = if (result.isSuccess) {
                        "Saved \"${snapshot.metadata.name}\""
                    } else {
                        "Save failed: ${result.exceptionOrNull()?.message ?: "unknown error"}"
                    }
                )
            }
            result.isSuccess
        }
    }

    fun autosaveIfDirty() {
        if (loadedProjectCorrupt || !_uiState.value.isDirty) return
        viewModelScope.launch {
            saveMutex.withLock {
                if (loadedProjectCorrupt || !_uiState.value.isDirty) return@withLock
                val snapshot = _uiState.value.scene.deepCopy()
                withContext(Dispatchers.IO) {
                    runCatching {
                        ProjectStorage.saveAutosave(getApplication<Application>(), snapshot)
                    }
                }
            }
        }
    }

    fun pauseForLifecycle() {
        stopPlayback()
        if (_uiState.value.isDirty && !loadedProjectCorrupt) {
            saveProject()
        }
    }

    private fun restartAutosaveLoop() {
        autosaveJob?.cancel()
        val interval = autosaveIntervalSec
        if (interval <= 0) {
            autosaveJob = null
            return
        }
        autosaveJob = viewModelScope.launch {
            val delayMs = interval.coerceAtLeast(15) * 1000L
            while (isActive) {
                delay(delayMs)
                autosaveIfDirty()
            }
        }
    }


    fun selectNode(id: String?) {
        gizmoDragUndoCaptured = false
        sculptStrokeUndoCaptured = false
        _uiState.update { state ->
            val validId = id?.takeIf { targetId -> state.scene.findNode(targetId) != null }
            state.copy(
                selectedNodeId = validId,
                postProcessSelected = false,
                scalpSelectedFaces = if (validId == state.scalpSelectionNodeId) state.scalpSelectedFaces else emptySet(),
                scalpSelectionNodeId = if (validId == state.scalpSelectionNodeId) state.scalpSelectionNodeId else null
            )
        }
    }

    fun selectPostProcess() {
        gizmoDragUndoCaptured = false
        sculptStrokeUndoCaptured = false
        _uiState.update { state ->
            state.copy(
                selectedNodeId = null,
                postProcessSelected = true,
                activeTab = InspectorTab.POST_FX,
                inspectorExpanded = true,
                scalpSelectedFaces = emptySet(),
                scalpSelectionNodeId = null
            )
        }
    }

    fun renameNode(id: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return

        mutateScene(undoLabel = "Rename Node", status = "Renamed to \"$trimmed\"") { scene ->
            val updatedNodes = scene.nodes.map { node ->
                if (node.id == id) node.copy(name = trimmed) else node
            }
            scene.copy(nodes = updatedNodes)
        }
    }

    fun toggleVisibility(nodeId: String) {
        val target = _uiState.value.scene.findNode(nodeId) ?: return
        val nextVisible = !target.visible
        mutateScene(
            undoLabel = if (nextVisible) "Show ${target.name}" else "Hide ${target.name}"
        ) { scene ->
            val updatedNodes = scene.nodes.map { node ->
                if (node.id == nodeId) node.copy(visible = !node.visible) else node
            }
            scene.copy(nodes = updatedNodes)
        }
    }

    fun toggleNodeVisibility(id: String) = toggleVisibility(id)

    fun toggleLock(id: String) {
        val target = _uiState.value.scene.findNode(id) ?: return
        val nextLocked = !target.locked
        mutateScene(
            undoLabel = if (nextLocked) "Lock ${target.name}" else "Unlock ${target.name}"
        ) { scene ->
            val updatedNodes = scene.nodes.map { node ->
                if (node.id == id) node.copy(locked = nextLocked) else node
            }
            scene.copy(nodes = updatedNodes)
        }
    }

    fun toggleNodeLocked(id: String) = toggleLock(id)

    fun deleteSelected() {
        val selectedId = _uiState.value.selectedNodeId ?: return
        deleteNode(selectedId)
    }

    fun deleteNode(nodeId: String) {
        val state = _uiState.value
        val target = state.scene.findNode(nodeId) ?: return
        if (target.locked) {
            setStatus("\"${target.name}\" is locked")
            return
        }

        val idsToRemove = collectSubtreeIds(state.scene, nodeId)
        val clearSelection = state.selectedNodeId in idsToRemove
        mutateScene(
            undoLabel = "Delete ${target.name}",
            newSelectedId = if (clearSelection) null else state.selectedNodeId,
            updateSelection = clearSelection,
            status = "Deleted \"${target.name}\""
        ) { scene ->
            val remainingNodes = scene.nodes.filterNot { it.id in idsToRemove }
            val cleanedClips = scene.clips.map { clip ->
                clip.copy(tracks = clip.tracks.filterNot { it.nodeId in idsToRemove })
            }
            scene.copy(nodes = remainingNodes, clips = cleanedClips)
        }
    }

    fun duplicateSelected() {
        val selectedId = _uiState.value.selectedNodeId ?: return
        duplicateNode(selectedId)
    }

    fun duplicateNode(nodeId: String) {
        val state = _uiState.value
        val rootNode = state.scene.findNode(nodeId) ?: return

        val subtreeIds = collectSubtreeIds(state.scene, nodeId)
        val subtreeNodes = state.scene.nodes.filter { it.id in subtreeIds }
        val idRemap = subtreeNodes.associate { it.id to UUID.randomUUID().toString() }

        val duplicatedNodes = subtreeNodes.map { original ->
            val newId = idRemap.getValue(original.id)
            val isRoot = original.id == nodeId
            val remappedParent = if (isRoot) {
                original.parentId
            } else {
                original.parentId?.let { idRemap[it] ?: it }
            }
            val copy = original.deepCopy(newId = newId)
            if (isRoot) {
                copy.copy(
                    name = generateUniqueName(state.scene, "${original.name}_Copy"),
                    parentId = remappedParent,
                    transform = copy.transform.copy(
                        position = generateSequence(1) { it + 1 }.map { i -> copy.transform.position + Vec3(((rootNode.mesh?.computeAABB()?.let { b -> (b.max.x - b.min.x) * abs(rootNode.transform.scale.x) } ?: 1f) + 0.5f) * i, 0f, 0f) }.first { p -> state.scene.nodes.none { n -> n.parentId == rootNode.parentId && (n.transform.position - p).lengthSquared() < 0.01f } }
                    )
                )
            } else {
                copy.copy(parentId = remappedParent)
            }
        }

        val newRootId = idRemap.getValue(nodeId)
        mutateScene(
            undoLabel = "Duplicate ${rootNode.name}",
            newSelectedId = newRootId,
            updateSelection = true,
            status = "Duplicated \"${rootNode.name}\""
        ) { scene ->
            scene.copy(nodes = scene.nodes + duplicatedNodes)
        }
    }

    fun reparentNode(nodeId: String, newParentId: String?) {
        val state = _uiState.value
        val node = state.scene.findNode(nodeId) ?: return
        if (nodeId == newParentId) return
        if (newParentId != null) {
            if (state.scene.findNode(newParentId) == null) return
            val subtreeIds = collectSubtreeIds(state.scene, nodeId)
            if (newParentId in subtreeIds) {
                setStatus("Cannot parent a node inside its own hierarchy")
                return
            }
        }

        mutateScene(
            undoLabel = "Reparent ${node.name}",
            status = if (newParentId == null) {
                "Moved \"${node.name}\" to scene root"
            } else {
                val parentName = state.scene.findNode(newParentId)?.name ?: "parent"
                "Parented \"${node.name}\" under \"$parentName\""
            }
        ) { scene ->
            val updatedNodes = scene.nodes.map { n ->
                if (n.id == nodeId) n.copy(parentId = newParentId) else n
            }
            scene.copy(nodes = updatedNodes)
        }
    }


    fun addObject(kind: String) = addPrimitive(kind)

    fun addPrimitive(typeId: String) {
        addPrimitiveInternal(typeId = typeId, parentId = null)
    }

    fun addChildPrimitive(parentId: String, typeId: String) {
        addPrimitiveInternal(typeId = typeId, parentId = parentId)
    }

    fun addCustomPart(
        name: String,
        shape: String,
        width: Float,
        height: Float,
        depth: Float,
        segments: Int,
        wallThickness: Float,
        parentId: String? = null
    ) {
        val state = _uiState.value
        val scene = state.scene
        val validParentId = parentId?.takeIf { scene.findNode(it) != null }
        val safeW = width.coerceIn(0.05f, 100f)
        val safeH = height.coerceIn(0.05f, 100f)
        val safeD = depth.coerceIn(0.05f, 100f)
        val safeSegs = segments.coerceIn(3, 64)
        val safeWall = wallThickness.coerceIn(0.02f, 10f)

        val mesh = PrimitiveGenerator.createCustomPart(
            shape = shape,
            width = safeW,
            height = safeH,
            depth = safeD,
            segments = safeSegs,
            wallThickness = safeWall
        )
        val baseName = name.trim().ifEmpty { shape.trim().ifEmpty { "CustomPart" } }
        val node = SceneNode(
            id = UUID.randomUUID().toString(),
            name = generateUniqueName(scene, baseName),
            type = NodeType.MESH,
            parentId = validParentId,
            transform = Transform(position = Vec3(0f, safeH * 0.5f, 0f)),
            mesh = mesh,
            material = MaterialData(name = "${baseName}_Mat"),
            metadata = mapOf(
                "customPartShape" to shape,
                "dimensions" to "${safeW}x${safeH}x${safeD}"
            )
        )

        mutateScene(
            undoLabel = "Add ${node.name}",
            newSelectedId = node.id,
            updateSelection = true,
            status = "Added \"${node.name}\""
        ) { current ->
            current.copy(nodes = current.nodes + node)
        }
    }

    private fun addPrimitiveInternal(typeId: String, parentId: String?) {
        val state = _uiState.value
        val scene = state.scene
        val normalized = typeId.trim()
        val validParentId = parentId?.takeIf { scene.findNode(it) != null }

        val addedNodes: List<SceneNode> = when (normalized.lowercase(Locale.US)) {
            "cube", "box" -> listOf(
                createMeshNode(scene, "Cube", PrimitiveGenerator.createCube(), parentId = validParentId)
            )
            "uvsphere", "sphere" -> listOf(
                createMeshNode(scene, "UVSphere", PrimitiveGenerator.createUVSphere(), parentId = validParentId)
            )
            "icosphere" -> listOf(
                createMeshNode(scene, "IcoSphere", PrimitiveGenerator.createIcoSphere(), parentId = validParentId)
            )
            "cylinder" -> listOf(
                createMeshNode(scene, "Cylinder", PrimitiveGenerator.createCylinder(), parentId = validParentId)
            )
            "cone" -> listOf(
                createMeshNode(scene, "Cone", PrimitiveGenerator.createCone(), parentId = validParentId)
            )
            "torus" -> listOf(
                createMeshNode(scene, "Torus", PrimitiveGenerator.createTorus(), parentId = validParentId)
            )
            "plane" -> listOf(
                createMeshNode(scene, "Plane", PrimitiveGenerator.createPlane(), parentId = validParentId)
            )
            "capsule" -> listOf(
                createMeshNode(scene, "Capsule", PrimitiveGenerator.createCapsule(), parentId = validParentId)
            )
            "pyramid" -> listOf(
                createMeshNode(scene, "Pyramid", PrimitiveGenerator.createPyramid(), parentId = validParentId)
            )
            "wedge" -> listOf(
                createMeshNode(scene, "Wedge", PrimitiveGenerator.createWedge(), parentId = validParentId)
            )
            "cornerwedge" -> listOf(
                createMeshNode(scene, "CornerWedge", PrimitiveGenerator.createCornerWedge(), parentId = validParentId)
            )
            "arch" -> listOf(
                createMeshNode(scene, "Arch", PrimitiveGenerator.createArch(), parentId = validParentId)
            )
            "stairs" -> listOf(
                createMeshNode(scene, "Stairs", PrimitiveGenerator.createStairs(), parentId = validParentId)
            )
            "pipe" -> listOf(
                createMeshNode(scene, "Pipe", PrimitiveGenerator.createPipe(), parentId = validParentId)
            )
            "gear" -> listOf(
                createMeshNode(scene, "Gear", PrimitiveGenerator.createGear(), parentId = validParentId)
            )
            "hollowbox" -> listOf(
                createMeshNode(scene, "HollowBox", PrimitiveGenerator.createHollowBox(), parentId = validParentId)
            )
            "terrain" -> listOf(
                createMeshNode(
                    scene = scene,
                    baseName = "Terrain",
                    mesh = PrimitiveGenerator.createTerrainGrid(),
                    material = MaterialData(
                        name = "TerrainMaterial",
                        baseColor = floatArrayOf(0.36f, 0.52f, 0.34f, 1.0f),
                        roughness = 0.85f,
                        metallic = 0.0f
                    ),
                    parentId = validParentId
                )
            )
            "pointlight" -> listOf(
                SceneNode(
                    id = UUID.randomUUID().toString(),
                    name = generateUniqueName(scene, "PointLight"),
                    type = NodeType.LIGHT,
                    parentId = validParentId,
                    transform = Transform(position = Vec3(0f, 3.0f, 0f)),
                    light = LightData(
                        kind = LightKind.POINT,
                        color = floatArrayOf(1.0f, 0.96f, 0.90f),
                        intensity = 2.0f,
                        range = 18.0f,
                        castShadows = true
                    )
                )
            )
            "directionallight" -> listOf(
                SceneNode(
                    id = UUID.randomUUID().toString(),
                    name = generateUniqueName(scene, "DirectionalLight"),
                    type = NodeType.LIGHT,
                    parentId = validParentId,
                    transform = Transform(
                        position = Vec3(4f, 6f, 4f),
                        rotationDeg = Vec3(-45f, 35f, 0f)
                    ),
                    light = LightData(
                        kind = LightKind.DIRECTIONAL,
                        color = floatArrayOf(1.0f, 0.98f, 0.94f),
                        intensity = 1.6f,
                        range = 50.0f,
                        castShadows = true
                    )
                )
            )
            "spotlight" -> listOf(
                SceneNode(
                    id = UUID.randomUUID().toString(),
                    name = generateUniqueName(scene, "SpotLight"),
                    type = NodeType.LIGHT,
                    parentId = validParentId,
                    transform = Transform(
                        position = Vec3(0f, 4.0f, 3.0f),
                        rotationDeg = Vec3(-50f, 0f, 0f)
                    ),
                    light = LightData(
                        kind = LightKind.SPOT,
                        color = floatArrayOf(1.0f, 0.95f, 0.88f),
                        intensity = 3.0f,
                        range = 22.0f,
                        spotInnerAngleDeg = 20.0f,
                        spotOuterAngleDeg = 40.0f,
                        castShadows = true
                    )
                )
            )
            "arealight" -> listOf(
                SceneNode(
                    id = UUID.randomUUID().toString(),
                    name = generateUniqueName(scene, "AreaLight"),
                    type = NodeType.LIGHT,
                    parentId = validParentId,
                    transform = Transform(
                        position = Vec3(0f, 3.5f, 2.0f),
                        rotationDeg = Vec3(-35f, 0f, 0f)
                    ),
                    light = LightData(
                        kind = LightKind.AREA,
                        color = floatArrayOf(0.95f, 0.98f, 1.0f),
                        intensity = 2.4f,
                        range = 16.0f,
                        castShadows = true
                    )
                )
            )
            "hemispherelight" -> listOf(
                SceneNode(
                    id = UUID.randomUUID().toString(),
                    name = generateUniqueName(scene, "HemisphereLight"),
                    type = NodeType.LIGHT,
                    parentId = validParentId,
                    transform = Transform(position = Vec3(0f, 6.0f, 0f)),
                    light = LightData(
                        kind = LightKind.HEMISPHERE,
                        color = floatArrayOf(0.75f, 0.86f, 1.0f),
                        intensity = 1.2f,
                        range = 50.0f,
                        castShadows = false
                    )
                )
            )
            "camera" -> listOf(
                SceneNode(
                    id = UUID.randomUUID().toString(),
                    name = generateUniqueName(scene, "Camera"),
                    type = NodeType.CAMERA,
                    parentId = validParentId,
                    transform = Transform(
                        position = Vec3(0f, 2.0f, 5.0f),
                        rotationDeg = Vec3(-15f, 0f, 0f)
                    )
                )
            )
            "emptygroup", "empty" -> listOf(
                SceneNode(
                    id = UUID.randomUUID().toString(),
                    name = generateUniqueName(scene, "EmptyGroup"),
                    type = NodeType.EMPTY,
                    parentId = validParentId,
                    transform = Transform()
                )
            )
            "bone" -> {
                val explicitParent = validParentId?.let { scene.findNode(it) }
                val selectedNode = state.selectedNodeId?.let { scene.findNode(it) }
                val parentBone = (explicitParent ?: selectedNode)?.takeIf { it.type == NodeType.BONE }
                val resolvedParentId = validParentId ?: parentBone?.id
                val startPos = if (parentBone != null) {
                    val parentLen = parentBone.bone?.length?.coerceAtLeast(0.1f) ?: 0.5f
                    Vec3(0f, parentLen, 0f)
                } else {
                    Vec3.ZERO
                }
                val boneLength = 0.6f
                listOf(
                    SceneNode(
                        id = UUID.randomUUID().toString(),
                        name = generateUniqueName(scene, "Bone"),
                        type = NodeType.BONE,
                        parentId = resolvedParentId,
                        transform = Transform(position = startPos),
                        bone = BoneData(
                            length = boneLength,
                            headOffset = Vec3.ZERO,
                            tailOffset = Vec3(0f, boneLength, 0f),
                            restPosition = startPos
                        )
                    )
                )
            }
            "r6rig" -> {
                val rigName = generateUniqueName(scene, "R6Rig")
                PrimitiveGenerator.createR6RigNodes(rigName).map { node ->
                    if (node.parentId == null && validParentId != null) node.copy(parentId = validParentId) else node
                }
            }
            "r15rig" -> {
                val rigName = generateUniqueName(scene, "R15Rig")
                PrimitiveGenerator.createR15RigNodes(rigName).map { node ->
                    if (node.parentId == null && validParentId != null) node.copy(parentId = validParentId) else node
                }
            }
            else -> {
                setStatus("Unknown object type: $typeId")
                return
            }
        }

        if (addedNodes.isEmpty()) return
        val focusNode = addedNodes.first()

        mutateScene(
            undoLabel = "Add ${focusNode.name}",
            newSelectedId = focusNode.id,
            updateSelection = true,
            status = "Added \"${focusNode.name}\""
        ) { current ->
            current.copy(nodes = current.nodes + addedNodes)
        }
    }


    fun updateTransform(
        pos: Vec3? = null,
        rotDeg: Vec3? = null,
        scale: Vec3? = null,
        pushUndo: Boolean = true
    ) {
        val state = _uiState.value
        val selectedId = state.selectedNodeId ?: return
        val target = state.scene.findNode(selectedId) ?: return
        if (target.locked) return

        val nextTransform = Transform(
            position = pos ?: target.transform.position,
            rotationDeg = rotDeg ?: target.transform.rotationDeg,
            scale = scale?.let { sanitizeScale(it) } ?: target.transform.scale
        )

        mutateScene(undoLabel = if (pushUndo) "Transform ${target.name}" else null, coalesceWindowMs = 500L) { scene ->
            val updatedNodes = scene.nodes.map { node ->
                if (node.id == selectedId) node.copy(transform = nextTransform) else node
            }
            var updatedScene = scene.copy(nodes = updatedNodes)
            if (state.autoKey) {
                updatedScene = recordAutoKeyframe(updatedScene, selectedId, state.currentFrame)
            }
            updatedScene
        }
    }

    fun updateSelectedTransform(transform: Transform) {
        updateTransform(
            pos = transform.position,
            rotDeg = transform.rotationDeg,
            scale = transform.scale,
            pushUndo = true
        )
    }

    fun resetSelectedTransform() {
        updateTransform(
            pos = Vec3.ZERO,
            rotDeg = Vec3.ZERO,
            scale = Vec3.ONE,
            pushUndo = true
        )
        setStatus("Reset transform to origin")
    }

    fun applyGizmoDelta(axis: Int, delta: Float): StudioScene? {
        if (!delta.isFinite() || abs(delta) < 1e-6f) return null
        val state = _uiState.value
        val selectedId = state.selectedNodeId ?: return null
        val baseScene = gizmoDragScene ?: state.scene
        val target = baseScene.findNode(selectedId) ?: return null
        if (target.locked || state.gizmoTool == GizmoTool.SELECT) return null

        val shouldPushUndo = !gizmoDragUndoCaptured
        if (shouldPushUndo) {
            gizmoDragStartTransform = target.transform.deepCopy()
            gizmoAccumDelta = 0f
            gizmoDragBaseScene = state.scene
            gizmoDragNodeId = selectedId
            gizmoUndoPushed = false
        }
        gizmoDragUndoCaptured = true

        val current = target.transform
        val base = gizmoDragStartTransform ?: current
        val nextTransform = when (state.gizmoTool) {
            GizmoTool.MOVE -> {
                val step = delta.coerceIn(-1.2f, 1.2f)
                gizmoAccumDelta += step
                val gridStep = state.gridStep.coerceAtLeast(0.05f)
                val effective = if (state.snapToGrid) {
                    kotlin.math.round(gizmoAccumDelta / gridStep) * gridStep
                } else {
                    gizmoAccumDelta
                }
                val offset = axisVector(axis) * effective
                base.copy(position = base.position + offset)
            }
            GizmoTool.ROTATE -> {
                val angleDelta = delta.coerceIn(-36f, 36f)
                gizmoAccumDelta += angleDelta
                val snapDeg = state.angleSnapDeg.coerceAtLeast(1f)
                val effective = if (state.snapToGrid) {
                    kotlin.math.round(gizmoAccumDelta / snapDeg) * snapDeg
                } else {
                    gizmoAccumDelta
                }
                val rotOffset = axisVector(axis) * effective
                base.copy(rotationDeg = base.rotationDeg + rotOffset)
            }
            GizmoTool.SCALE -> {
                val factor = (1f + delta * 0.25f).coerceIn(0.75f, 1.25f)
                val nextScale = when (axis) {
                    0 -> Vec3(current.scale.x * factor, current.scale.y, current.scale.z)
                    1 -> Vec3(current.scale.x, current.scale.y * factor, current.scale.z)
                    2 -> Vec3(current.scale.x, current.scale.y, current.scale.z * factor)
                    else -> current.scale * factor
                }
                current.copy(scale = sanitizeScale(nextScale))
            }
            GizmoTool.SELECT -> current
        }

        if (nextTransform == current && !state.autoKey) return null
        if (!gizmoUndoPushed) {
            gizmoUndoPushed = true
            undoManager.pushSnapshot(
                "${state.gizmoTool.name} ${target.name}",
                gizmoDragBaseScene ?: state.scene
            )
        }
        val updatedNodes = baseScene.nodes.map { node ->
            if (node.id == selectedId) node.copy(transform = nextTransform) else node
        }
        var updatedScene = baseScene.copy(nodes = updatedNodes)
        if (state.autoKey) {
            updatedScene = recordAutoKeyframe(updatedScene, selectedId, state.currentFrame)
        }
        gizmoDragScene = updatedScene
        return updatedScene
    }

    fun commitGizmoDrag(): StudioScene? {
        val dragScene = gizmoDragScene
        val baseScene = gizmoDragBaseScene
        val nodeId = gizmoDragNodeId
        gizmoDragUndoCaptured = false
        gizmoDragStartTransform = null
        gizmoAccumDelta = 0f
        gizmoDragScene = null
        gizmoDragBaseScene = null
        gizmoDragNodeId = null
        gizmoUndoPushed = false
        if (dragScene == null) return null
        val current = _uiState.value
        val finalScene = if (current.scene === baseScene || nodeId == null) {
            dragScene
        } else {
            val dragged = dragScene.findNode(nodeId)
            if (dragged == null) {
                current.scene
            } else {
                current.scene.copy(
                    nodes = current.scene.nodes.map { node ->
                        if (node.id == nodeId) node.copy(transform = dragged.transform) else node
                    },
                    clips = dragScene.clips,
                    activeClipId = dragScene.activeClipId
                )
            }
        }
        _uiState.update { state ->
            state.copy(
                scene = finalScene,
                canUndo = undoManager.canUndo,
                canRedo = undoManager.canRedo,
                isDirty = true,
                sceneVersion = state.sceneVersion + 1
            )
        }
        return finalScene
    }


    fun updateMaterial(transform: (MaterialData) -> MaterialData) {
        val state = _uiState.value
        val selectedId = state.selectedNodeId ?: return
        val target = state.scene.findNode(selectedId) ?: return
        if (target.locked) {
            setStatus("\"${target.name}\" is locked")
            return
        }

        val updatedMaterial = transform(target.material.deepCopy()).sanitized()
        if (updatedMaterial == target.material.sanitized()) return
        val previousUris = setOfNotNull(
            target.material.albedoTextureUri,
            target.material.normalTextureUri,
            target.material.roughnessTextureUri,
            target.material.metallicTextureUri,
            target.material.aoTextureUri,
            target.material.emissiveTextureUri
        )
        val textureUris = listOfNotNull(
            updatedMaterial.albedoTextureUri,
            updatedMaterial.normalTextureUri,
            updatedMaterial.roughnessTextureUri,
            updatedMaterial.metallicTextureUri,
            updatedMaterial.aoTextureUri,
            updatedMaterial.emissiveTextureUri
        ).filter { it !in previousUris }
        val unreadable = textureUris.firstOrNull { uri ->
            runCatching {
                getApplication<Application>().contentResolver.openInputStream(android.net.Uri.parse(uri))?.use { true } ?: false
            }.getOrDefault(false).not()
        }
        if (unreadable != null) {
            setStatus("Texture cannot be read: ${unreadable.substringAfterLast('/')}")
        }
        mutateScene(
            undoLabel = MaterialMath.undoLabel(selectedId, target.material.sanitized(), updatedMaterial),
            coalesceWindowMs = 2000L
        ) { scene ->
            val updatedNodes = scene.nodes.map { node ->
                if (node.id == selectedId) node.copy(material = updatedMaterial) else node
            }
            scene.copy(nodes = updatedNodes)
        }
    }

    fun updateSelectedMaterial(material: MaterialData) {
        updateMaterial { material.deepCopy() }
    }


    fun updateSelectedLight(transform: (LightData) -> LightData) {
        val state = _uiState.value
        val selectedId = state.selectedNodeId ?: return
        val target = state.scene.findNode(selectedId) ?: return
        if (target.type != NodeType.LIGHT) return
        if (target.locked) {
            setStatus("\"${target.name}\" is locked")
            return
        }

        val baseLight = target.light?.deepCopy() ?: LightData()
        val updatedLight = transform(baseLight)
        mutateScene(undoLabel = "Edit Light ${target.name}", coalesceWindowMs = 500L) { scene ->
            val updatedNodes = scene.nodes.map { node ->
                if (node.id == selectedId) node.copy(light = updatedLight) else node
            }
            scene.copy(nodes = updatedNodes)
        }
    }

    fun updatePostProcess(transform: (PostProcessSettings) -> PostProcessSettings) {
        mutateScene(undoLabel = "Edit Post-FX", coalesceWindowMs = 500L) { scene ->
            val updated = transform(scene.postProcess.deepCopy())
            scene.copy(postProcess = updated)
        }
    }

    fun togglePostProcessEnabled() {
        val willEnable = !_uiState.value.scene.postProcess.enabled
        mutateScene(
            undoLabel = if (willEnable) "Enable Post-Processing" else "Disable Post-Processing",
            status = if (willEnable) "Post-Processing enabled" else "Post-Processing bypassed"
        ) { scene ->
            val updated = scene.postProcess.deepCopy().copy(enabled = !scene.postProcess.enabled)
            scene.copy(postProcess = updated)
        }
    }

    fun applyEnvironmentPreset(preset: EnvironmentPreset) {
        val (ambient, background, postProcess, label) = when (preset) {
            EnvironmentPreset.STUDIO_NEUTRAL -> EnvironmentConfig(
                ambientColor = floatArrayOf(0.18f, 0.20f, 0.24f),
                backgroundColor = floatArrayOf(0.11f, 0.12f, 0.15f),
                postProcess = PostProcessSettings(
                    enabled = true,
                    toneMapping = ToneMappingMode.ACES_FILMIC,
                    exposure = 1.05f,
                    contrast = 1.02f,
                    saturation = 1.04f,
                    temperature = 0.0f,
                    bloomEnabled = true,
                    bloomStrength = 0.22f,
                    bloomThreshold = true,
                    ssaoEnabled = true,
                    ssaoRadius = 0.35f,
                    ssaoIntensity = 1.0f,
                    vignetteEnabled = false,
                    vignetteStrength = 0.20f,
                    fogEnabled = false,
                    fogDensity = 0.04f,
                    fogDistance = 8.0f,
                    fogColor = floatArrayOf(0.11f, 0.13f, 0.17f),
                    fxaaEnabled = true,
                    ditheringEnabled = true,
                    ambientIntensity = 1.0f,
                    environmentPreset = EnvironmentPreset.STUDIO_NEUTRAL
                ),
                label = "Studio Neutral"
            )
            EnvironmentPreset.SUNSET_WARM -> EnvironmentConfig(
                ambientColor = floatArrayOf(0.28f, 0.19f, 0.15f),
                backgroundColor = floatArrayOf(0.18f, 0.10f, 0.09f),
                postProcess = PostProcessSettings(
                    enabled = true,
                    toneMapping = ToneMappingMode.ACES_FILMIC,
                    exposure = 1.12f,
                    contrast = 1.08f,
                    saturation = 1.18f,
                    temperature = 0.35f,
                    bloomEnabled = true,
                    bloomStrength = 0.34f,
                    bloomThreshold = true,
                    ssaoEnabled = true,
                    ssaoRadius = 0.35f,
                    ssaoIntensity = 0.95f,
                    vignetteEnabled = false,
                    vignetteStrength = 0.28f,
                    fogEnabled = true,
                    fogDensity = 0.035f,
                    fogDistance = 9.0f,
                    fogColor = floatArrayOf(0.32f, 0.18f, 0.13f),
                    fxaaEnabled = true,
                    ditheringEnabled = true,
                    ambientIntensity = 1.05f,
                    environmentPreset = EnvironmentPreset.SUNSET_WARM
                ),
                label = "Sunset Warm"
            )
            EnvironmentPreset.CYBERPUNK_NEON -> EnvironmentConfig(
                ambientColor = floatArrayOf(0.12f, 0.16f, 0.28f),
                backgroundColor = floatArrayOf(0.05f, 0.04f, 0.11f),
                postProcess = PostProcessSettings(
                    enabled = true,
                    toneMapping = ToneMappingMode.AGX,
                    exposure = 1.15f,
                    contrast = 1.18f,
                    saturation = 1.32f,
                    temperature = -0.18f,
                    bloomEnabled = true,
                    bloomStrength = 0.48f,
                    bloomThreshold = true,
                    ssaoEnabled = true,
                    ssaoRadius = 0.40f,
                    ssaoIntensity = 1.15f,
                    vignetteEnabled = false,
                    vignetteStrength = 0.35f,
                    fogEnabled = true,
                    fogDensity = 0.045f,
                    fogDistance = 7.0f,
                    fogColor = floatArrayOf(0.12f, 0.07f, 0.22f),
                    fxaaEnabled = true,
                    ditheringEnabled = true,
                    ambientIntensity = 0.95f,
                    environmentPreset = EnvironmentPreset.CYBERPUNK_NEON
                ),
                label = "Cyberpunk Neon"
            )
            EnvironmentPreset.NIGHT_MOON -> EnvironmentConfig(
                ambientColor = floatArrayOf(0.08f, 0.11f, 0.19f),
                backgroundColor = floatArrayOf(0.03f, 0.05f, 0.09f),
                postProcess = PostProcessSettings(
                    enabled = true,
                    toneMapping = ToneMappingMode.FILMIC,
                    exposure = 0.92f,
                    contrast = 1.10f,
                    saturation = 0.90f,
                    temperature = -0.30f,
                    bloomEnabled = true,
                    bloomStrength = 0.26f,
                    bloomThreshold = true,
                    ssaoEnabled = true,
                    ssaoRadius = 0.42f,
                    ssaoIntensity = 1.20f,
                    vignetteEnabled = false,
                    vignetteStrength = 0.38f,
                    fogEnabled = true,
                    fogDensity = 0.05f,
                    fogDistance = 6.5f,
                    fogColor = floatArrayOf(0.06f, 0.09f, 0.16f),
                    fxaaEnabled = true,
                    ditheringEnabled = true,
                    ambientIntensity = 0.72f,
                    environmentPreset = EnvironmentPreset.NIGHT_MOON
                ),
                label = "Night Moon"
            )
            EnvironmentPreset.OVERCAST_SOFT -> EnvironmentConfig(
                ambientColor = floatArrayOf(0.24f, 0.26f, 0.29f),
                backgroundColor = floatArrayOf(0.19f, 0.21f, 0.24f),
                postProcess = PostProcessSettings(
                    enabled = true,
                    toneMapping = ToneMappingMode.AGX,
                    exposure = 1.00f,
                    contrast = 0.95f,
                    saturation = 0.92f,
                    temperature = -0.05f,
                    bloomEnabled = false,
                    bloomStrength = 0.12f,
                    bloomThreshold = true,
                    ssaoEnabled = true,
                    ssaoRadius = 0.45f,
                    ssaoIntensity = 0.85f,
                    vignetteEnabled = false,
                    vignetteStrength = 0.14f,
                    fogEnabled = true,
                    fogDensity = 0.03f,
                    fogDistance = 10.0f,
                    fogColor = floatArrayOf(0.24f, 0.26f, 0.29f),
                    fxaaEnabled = true,
                    ditheringEnabled = true,
                    ambientIntensity = 1.18f,
                    environmentPreset = EnvironmentPreset.OVERCAST_SOFT
                ),
                label = "Overcast Soft"
            )
        }

        mutateScene(
            undoLabel = "Apply $label Preset",
            status = "Applied $label environment"
        ) { scene ->
            scene.copy(
                ambientColor = ambient.copyOf(),
                backgroundColor = background.copyOf(),
                postProcess = postProcess.deepCopy()
            )
        }
    }

    fun toggleWireframeOverlay() {
        _uiState.update { state ->
            if (state.shadingMode == ShadingMode.WIREFRAME) {
                state.copy(shadingMode = previousNonWireframeShading)
            } else {
                previousNonWireframeShading = state.shadingMode
                state.copy(shadingMode = ShadingMode.WIREFRAME)
            }
        }
    }


    fun applyMeshOperation(op: String) = runMeshOp(op)

    fun runMeshOp(op: String) {
        val state = _uiState.value
        val selectedId = state.selectedNodeId ?: run {
            setStatus("Select a mesh first")
            return
        }
        val target = state.scene.findNode(selectedId) ?: return
        if (target.locked) {
            setStatus("\"${target.name}\" is locked")
            return
        }
        val mesh = target.mesh ?: run {
            setStatus("\"${target.name}\" has no editable mesh")
            return
        }

        val allFaces = (0 until mesh.triangleCount).toSet()
        val (label, newMesh) = when (op.trim().lowercase(Locale.US)) {
            "extrude" -> "Extrude" to MeshOperations.extrudeFaces(mesh, allFaces, 0.25f)
            "inset" -> "Inset" to MeshOperations.insetFaces(mesh, allFaces, 0.2f)
            "subdivide" -> "Subdivide" to MeshOperations.subdivideSimple(mesh, smooth = false)
            "bevel" -> "Bevel" to MeshOperations.bevelMesh(mesh, 0.15f)
            "smooth" -> "Smooth" to MeshOperations.subdivideSimple(mesh, smooth = true)
            "flipnormals" -> "Flip Normals" to MeshOperations.flipNormals(mesh)
            "mirrorx" -> "Mirror X" to MeshOperations.mirrorMesh(mesh, Axis.X, mergeOriginal = true)
            "arrayx" -> "Array X" to MeshOperations.arrayDuplicate(mesh, count = 3, offset = Vec3(1.5f, 0f, 0f))
            "uvbox" -> "UV Box Project" to MeshOperations.applyUvProjection(mesh, UvProjectionMode.BOX)
            "uvspherical" -> "UV Spherical Project" to MeshOperations.applyUvProjection(mesh, UvProjectionMode.SPHERICAL)
            else -> {
                setStatus("Unsupported mesh operation: $op")
                return
            }
        }

        mutateScene(
            undoLabel = "$label ${target.name}",
            status = "$label applied (${newMesh.triangleCount} tris)"
        ) { scene ->
            val updatedNodes = scene.nodes.map { node ->
                if (node.id == selectedId) node.copy(mesh = newMesh) else node
            }
            scene.copy(nodes = updatedNodes)
        }
        _uiState.update { it.copy(scalpSelectedFaces = emptySet(), scalpSelectionNodeId = null) }
    }

    fun applySculptAt(worldHit: Vec3): StudioScene? = applySculptBatch(listOf(worldHit))

    fun applySculptBatch(worldHits: List<Vec3>): StudioScene? {
        if (worldHits.isEmpty()) return null
        val state = _uiState.value
        if (state.interactionMode == InteractionMode.SCALP) {
            for (worldHit in worldHits) applyScalpPaintAt(worldHit)
            return _uiState.value.scene
        }
        val target = state.selectedNodeId?.let { state.scene.findNode(it) }
            ?.takeIf { it.type == NodeType.MESH && it.mesh != null }
            ?: state.scene.nodes.firstOrNull { it.visible && !it.locked && it.type == NodeType.MESH && it.mesh != null }
            ?: return null
        if (target.locked) return null
        val selectedId = target.id
        val mesh = target.mesh ?: return null

        if (state.selectedNodeId != selectedId) {
            _uiState.update { it.copy(selectedNodeId = selectedId, postProcessSelected = false) }
        }

        val worldToLocal = state.scene.getWorldMatrix(selectedId).inverse()
        val symmetryCenter = SculptTools.boundsCenter(mesh)
        var sculpted = mesh
        var previousHit = lastSculptLocalHit
        for (worldHit in worldHits) {
            val rawLocalHit = worldToLocal.transformPoint(worldHit)
            val localHit = if (state.sculptStabilize) {
                SculptTools.stabilizedHit(previousHit, rawLocalHit, 0.45f)
            } else {
                rawLocalHit
            }
            val dabs = SculptTools.dabPositions(
                from = previousHit,
                to = localHit,
                radius = state.sculptRadius,
                maxDabs = SculptTools.maxDabsForVertexCount(mesh.vertexCount)
            )
            var dabFrom = previousHit
            for (dab in dabs) {
                val dabDelta = dabFrom?.let { prev -> dab - prev } ?: Vec3.ZERO
                sculpted = MeshOperations.applySculptStroke(
                    mesh = sculpted,
                    localHit = dab,
                    brush = state.sculptBrush,
                    radius = state.sculptRadius,
                    strength = SculptTools.dabStrength(state.sculptStrength, dabs.size, state.sculptBrush),
                    invert = state.sculptInvert,
                    symmetryX = state.sculptSymmetryX,
                    symmetryY = state.sculptSymmetryY,
                    symmetryZ = state.sculptSymmetryZ,
                    falloff = state.sculptFalloff,
                    dragDelta = dabDelta,
                    symmetryCenter = symmetryCenter
                )
                dabFrom = dab
            }
            previousHit = localHit
        }
        lastSculptLocalHit = previousHit

        val shouldPushUndo = !sculptStrokeUndoCaptured
        sculptStrokeUndoCaptured = true

        return mutateScene(undoLabel = if (shouldPushUndo) "Sculpt ${state.sculptBrush.name}" else null) { scene ->
            val updatedNodes = scene.nodes.map { node ->
                if (node.id == selectedId) node.copy(mesh = sculpted) else node
            }
            scene.copy(nodes = updatedNodes)
        }
    }

    fun commitSculptStroke() {
        sculptStrokeUndoCaptured = false
        lastSculptLocalHit = null
        lastScalpLocalHit = null
    }

    fun setScalpPaintMode(mode: ScalpPaintMode) {
        sculptStrokeUndoCaptured = false
        _uiState.update { it.copy(scalpPaintMode = mode) }
    }

    fun setScalpBrushRadius(radius: Float) {
        _uiState.update { it.copy(scalpBrushRadius = radius.coerceIn(0.03f, 3.0f)) }
    }

    fun setScalpSubtract(subtract: Boolean) {
        _uiState.update { it.copy(scalpSubtract = subtract) }
    }

    fun setScalpBlur(blur: Boolean) {
        _uiState.update { it.copy(scalpBlur = blur) }
    }

    fun setPartPreset(preset: PartPreset) {
        _uiState.update { it.copy(partPreset = preset, partOffsetScale = preset.defaultOffsetScale) }
    }

    fun setPartOffsetScale(scale: Float) {
        _uiState.update { it.copy(partOffsetScale = scale.coerceIn(0f, 8f)) }
    }

    fun clearScalpSelection() {
        _uiState.update {
            it.copy(scalpSelectedFaces = emptySet(), scalpSelectionNodeId = null, statusMessage = "Part selection cleared")
        }
    }

    fun invertScalpSelection() {
        val state = _uiState.value
        val nodeId = state.scalpSelectionNodeId ?: state.selectedNodeId ?: run {
            setStatus("Select a mesh first")
            return
        }
        val mesh = state.scene.findNode(nodeId)?.mesh ?: run {
            setStatus("Selected node has no mesh")
            return
        }
        val inverted = ScalpTools.invertSelection(state.scalpSelectedFaces, mesh.triangleCount)
        _uiState.update {
            it.copy(
                scalpSelectedFaces = inverted,
                scalpSelectionNodeId = nodeId,
                statusMessage = "Part selection inverted (${inverted.size} faces)"
            )
        }
    }

    private fun applyScalpPaintAt(worldHit: Vec3) {
        val state = _uiState.value
        val target = state.selectedNodeId?.let { state.scene.findNode(it) }
            ?.takeIf { it.type == NodeType.MESH && it.mesh != null }
            ?: state.scene.nodes.firstOrNull { it.visible && !it.locked && it.type == NodeType.MESH && it.mesh != null }
            ?: return
        if (target.locked) {
            setStatus("\"${target.name}\" is locked")
            return
        }
        val mesh = target.mesh ?: return
        if (state.selectedNodeId != target.id) {
            _uiState.update {
                it.copy(
                    selectedNodeId = target.id,
                    postProcessSelected = false,
                    scalpSelectedFaces = if (it.scalpSelectionNodeId == target.id) it.scalpSelectedFaces else emptySet(),
                    scalpSelectionNodeId = if (it.scalpSelectionNodeId == target.id) it.scalpSelectionNodeId else null
                )
            }
        }
        val localHit = state.scene.getWorldMatrix(target.id).inverse().transformPoint(worldHit)
        val prevHit = lastScalpLocalHit
        lastScalpLocalHit = localHit
        val hits = ArrayList<Vec3>()
        if (prevHit != null) {
            val dist = prevHit.distanceTo(localHit)
            val step = (state.scalpBrushRadius * 0.5f).coerceAtLeast(0.01f)
            val steps = (dist / step).toInt().coerceIn(1, 24)
            for (i in 1..steps) {
                hits.add(prevHit.lerp(localHit, i.toFloat() / steps.toFloat()))
            }
        } else {
            hits.add(localHit)
        }
        when (state.scalpPaintMode) {
            ScalpPaintMode.SELECT -> {
                var next = if (state.scalpSelectionNodeId == target.id) state.scalpSelectedFaces else emptySet()
                for (hit in hits) {
                    val faces = ScalpTools.facesWithinBrush(mesh, hit, state.scalpBrushRadius)
                    next = ScalpTools.applyFaceSelection(next, faces, state.scalpSubtract)
                }
                if (next == state.scalpSelectedFaces && state.scalpSelectionNodeId == target.id) return
                _uiState.update {
                    it.copy(scalpSelectedFaces = next, scalpSelectionNodeId = target.id)
                }
            }
            ScalpPaintMode.DENSITY -> {
                var painted = mesh
                for (hit in hits) {
                    painted = if (state.scalpBlur) {
                        ScalpTools.blurDensity(painted, hit, state.scalpBrushRadius, 0.55f)
                    } else {
                        ScalpTools.paintDensity(painted, hit, state.scalpBrushRadius, 0.35f, state.scalpSubtract)
                    }
                }
                if (painted === mesh) return
                val shouldPushUndo = !sculptStrokeUndoCaptured
                sculptStrokeUndoCaptured = true
                mutateScene(undoLabel = if (shouldPushUndo) "Paint Mask" else null) { scene ->
                    scene.copy(
                        nodes = scene.nodes.map { node ->
                            if (node.id == target.id) node.copy(mesh = painted) else node
                        }
                    )
                }
            }
        }
    }

    fun separateScalpSelection() {
        val state = _uiState.value
        val sourceId = state.scalpSelectionNodeId ?: state.selectedNodeId
        val source = sourceId?.let { state.scene.findNode(it) } ?: run {
            setStatus("Select a mesh and paint a part region first")
            return
        }
        if (source.locked) {
            setStatus("\"${source.name}\" is locked")
            return
        }
        val mesh = source.mesh ?: run {
            setStatus("\"${source.name}\" has no editable mesh")
            return
        }
        if (state.scalpSelectionNodeId != source.id || state.scalpSelectedFaces.isEmpty()) {
            setStatus("Paint a part region first, then Separate")
            return
        }
        val aabb = mesh.computeAABB()
        val diagonal = (aabb.max - aabb.min).length()
        val offset = ScalpTools.partOffset(diagonal, state.partOffsetScale)
        val scalpMesh = ScalpTools.extractSubMesh(mesh, state.scalpSelectedFaces, offset) ?: run {
            setStatus("Part selection is empty")
            return
        }
        val scalpNode = SceneNode(
            name = generateUniqueName(state.scene, state.partPreset.nodeName),
            type = NodeType.MESH,
            parentId = source.parentId,
            transform = source.transform.deepCopy(),
            mesh = scalpMesh,
            material = source.material.deepCopy().copy(name = "${generateUniqueName(state.scene, state.partPreset.nodeName)}_Mat", doubleSided = true).sanitized(),
            metadata = ScalpTools.partMetadata(state.partPreset, source.id)
        )
        mutateScene(
            undoLabel = "Separate ${state.partPreset.label}",
            newSelectedId = scalpNode.id,
            updateSelection = true,
            status = "Created \"${scalpNode.name}\" (${scalpMesh.triangleCount} faces) — paint Mask for hair, scatter, or detail"
        ) { scene ->
            scene.copy(nodes = scene.nodes + scalpNode)
        }
        _uiState.update {
            it.copy(
                scalpSelectedFaces = emptySet(),
                scalpSelectionNodeId = null,
                scalpPaintMode = ScalpPaintMode.DENSITY,
                scalpSubtract = false,
                scalpBlur = false
            )
        }
    }


    fun autoBindWeights() = autoBindSelectedRig()

    fun autoBindSelectedRig() {
        val state = _uiState.value
        val scene = state.scene
        val allBones = scene.nodes.filter { it.type == NodeType.BONE }
        if (allBones.isEmpty()) {
            setStatus("Add at least one Bone or Rig before auto-binding")
            return
        }

        val selected = state.selectedNodeId?.let { scene.findNode(it) }
        val targetMeshes: List<SceneNode> = when {
            selected != null && selected.type == NodeType.MESH && selected.mesh != null -> listOf(selected)
            selected != null -> {
                val subtreeIds = collectSubtreeIds(scene, selected.id)
                val subtreeMeshes = scene.nodes.filter { it.id in subtreeIds && it.type == NodeType.MESH && it.mesh != null }
                subtreeMeshes.ifEmpty {
                    scene.nodes.filter { it.type == NodeType.MESH && it.mesh != null }
                }
            }
            else -> scene.nodes.filter { it.type == NodeType.MESH && it.mesh != null }
        }

        if (targetMeshes.isEmpty()) {
            setStatus("No mesh available to bind to rig")
            return
        }

        mutateScene(
            undoLabel = "Auto-Bind Skin Weights",
            status = "Bound ${targetMeshes.size} mesh(es) to ${allBones.size} bone(s)"
        ) { currentScene ->
            val workingCopy = currentScene.deepCopy()
            val workingBones = workingCopy.nodes.filter { it.type == NodeType.BONE }
            val targetIds = targetMeshes.map { it.id }.toSet()
            val boundNodes = workingCopy.nodes.map { meshNode ->
                if (meshNode.id in targetIds && meshNode.mesh != null) {
                    RiggingEngine.autoBindWeights(meshNode, workingBones, workingCopy)
                } else {
                    meshNode
                }
            }
            workingCopy.copy(nodes = boundNodes)
        }
    }


    fun setInteractionMode(mode: InteractionMode) {
        gizmoDragUndoCaptured = false
        sculptStrokeUndoCaptured = false
        lastSculptLocalHit = null
        _uiState.update { state ->
            val nextTab = when (mode) {
                InteractionMode.SCULPT -> InspectorTab.SCULPT
                InteractionMode.SCALP -> InspectorTab.SCALP
                InteractionMode.POSE -> InspectorTab.RIG
                else -> state.activeTab
            }
            val selectedIsMesh = state.selectedNodeId?.let { id ->
                val node = state.scene.findNode(id)
                node != null && node.type == NodeType.MESH && node.mesh != null
            } ?: false
            val autoSelectId = if ((mode == InteractionMode.SCULPT || mode == InteractionMode.SCALP) && !selectedIsMesh) {
                state.scene.nodes.firstOrNull { it.visible && !it.locked && it.type == NodeType.MESH && it.mesh != null }?.id
            } else state.selectedNodeId
            state.copy(
                interactionMode = mode,
                activeTab = nextTab,
                selectedNodeId = autoSelectId,
                postProcessSelected = if ((mode == InteractionMode.SCULPT || mode == InteractionMode.SCALP) && autoSelectId != null) false else state.postProcessSelected,
                scalpSelectedFaces = if (autoSelectId == state.scalpSelectionNodeId) state.scalpSelectedFaces else emptySet(),
                scalpSelectionNodeId = if (autoSelectId == state.scalpSelectionNodeId) state.scalpSelectionNodeId else null
            )
        }
    }

    fun setSculptStabilize(stabilize: Boolean) {
        _uiState.update { it.copy(sculptStabilize = stabilize) }
    }

    fun showTooltip(label: String) {
        setStatus(label)
    }

    fun setGizmoTool(tool: GizmoTool) {
        gizmoDragUndoCaptured = false
        _uiState.update { it.copy(gizmoTool = tool) }
    }

    fun setShadingMode(mode: ShadingMode) {
        if (mode != ShadingMode.WIREFRAME) {
            previousNonWireframeShading = mode
        }
        _uiState.update { it.copy(shadingMode = mode) }
    }

    fun setSculptBrush(brush: SculptBrush) {
        val preset = SculptTools.presetFor(brush)
        _uiState.update {
            it.copy(
                sculptBrush = brush,
                sculptRadius = preset.radius,
                sculptStrength = preset.strength,
                sculptFalloff = preset.falloff
            )
        }
    }

    fun setSculptRadius(radius: Float) {
        _uiState.update { it.copy(sculptRadius = radius.coerceIn(0.05f, 5.0f)) }
    }

    fun setSculptStrength(strength: Float) {
        _uiState.update { it.copy(sculptStrength = strength.coerceIn(0.01f, 2.0f)) }
    }

    fun setSculptInvert(invert: Boolean) {
        _uiState.update { it.copy(sculptInvert = invert) }
    }

    fun setSculptSymmetry(
        x: Boolean = _uiState.value.sculptSymmetryX,
        y: Boolean = _uiState.value.sculptSymmetryY,
        z: Boolean = _uiState.value.sculptSymmetryZ
    ) {
        _uiState.update { it.copy(sculptSymmetryX = x, sculptSymmetryY = y, sculptSymmetryZ = z) }
    }

    fun setSculptFalloff(falloff: SculptFalloff) {
        _uiState.update { it.copy(sculptFalloff = falloff) }
    }

    fun subdivideSelectedForSculpt() {
        runMeshOp("subdivide")
    }

    fun setInspectorTab(tab: InspectorTab) {
        _uiState.update { it.copy(activeTab = tab, inspectorExpanded = true) }
    }

    fun toggleInspector() {
        _uiState.update { it.copy(inspectorExpanded = !it.inspectorExpanded) }
    }

    fun setInspectorExpanded(expanded: Boolean) {
        _uiState.update { it.copy(inspectorExpanded = expanded) }
    }

    fun toggleTimeline() {
        _uiState.update { it.copy(timelineExpanded = !it.timelineExpanded) }
    }

    fun toggleGrid() {
        _uiState.update { it.copy(showGrid = !it.showGrid) }
    }

    fun frameCamera() {
        onFrameCameraRequest?.invoke()
        setStatus("Framed active viewport camera")
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun setRenderFps(fps: Int) {
        val clamped = fps.coerceIn(0, 240)
        if (_uiState.value.renderFps != clamped) {
            _uiState.update { it.copy(renderFps = clamped) }
        }
    }

    fun applySettings(settings: StudioSettings) {
        undoManager.setMaxSteps(settings.undoHistoryLimit)
        if (autosaveIntervalSec != settings.autosaveIntervalSec || autosaveJob == null) {
            autosaveIntervalSec = settings.autosaveIntervalSec
            restartAutosaveLoop()
        }
        _uiState.update { state ->
            state.copy(
                gizmoSensitivity = settings.gizmoSensitivity.coerceIn(0.2f, 3.0f),
                showGrid = settings.showGrid,
                snapToGrid = settings.snapToGrid,
                gridStep = settings.gridStep.coerceIn(0.05f, 10.0f),
                angleSnapDeg = settings.angleSnapDeg.coerceIn(1.0f, 90.0f),
                canUndo = undoManager.canUndo,
                canRedo = undoManager.canRedo
            )
        }
    }


    fun seekFrame(frame: Int) = setFrame(frame.toFloat())

    fun setFrame(frame: Float) {
        val state = _uiState.value
        val clip = getActiveClip(state.scene)
        val maxFrame = computeTotalFrames(clip, state.fps)
        val clamped = frame.coerceIn(0f, maxFrame)

        val evaluatedScene = if (clip != null) {
            AnimationEngine.applyClipAtFrame(state.scene, clip, clamped)
        } else {
            state.scene
        }

        _uiState.update { current ->
            current.copy(
                scene = evaluatedScene,
                currentFrame = clamped,
                sceneVersion = current.sceneVersion + 1
            )
        }
    }

    fun togglePlayback() = togglePlay()

    fun togglePlay() {
        if (_uiState.value.isPlaying) {
            stopPlayback()
        } else {
            startPlayback()
        }
    }

    fun toggleAutoKey() {
        _uiState.update { state ->
            val enabled = !state.autoKey
            state.copy(
                autoKey = enabled,
                statusMessage = if (enabled) "Auto-Key enabled" else "Auto-Key disabled"
            )
        }
    }

    fun insertKeyframe() {
        val state = _uiState.value
        val selectedId = state.selectedNodeId ?: run {
            setStatus("Select a node to insert a keyframe")
            return
        }
        val target = state.scene.findNode(selectedId) ?: return
        val frameInt = state.currentFrame.roundToInt().coerceAtLeast(0)

        mutateScene(
            undoLabel = "Insert Keyframe",
            status = "Keyframed \"${target.name}\" at frame $frameInt"
        ) { scene ->
            val ensured = ensureActiveClip(scene)
            val activeClip = getActiveClip(ensured) ?: return@mutateScene ensured
            val targetNode = ensured.findNode(selectedId) ?: return@mutateScene ensured
            val updatedClip = AnimationEngine.insertKeyframe(
                clip = activeClip,
                node = targetNode,
                frame = frameInt,
                easing = EasingType.EASE_IN_OUT
            )
            ensured.copy(
                clips = ensured.clips.map { clip ->
                    if (clip.id == updatedClip.id) updatedClip else clip
                }
            )
        }
    }

    fun deleteKeyframe() {
        val state = _uiState.value
        val selectedId = state.selectedNodeId ?: run {
            setStatus("Select a node to delete a keyframe")
            return
        }
        val target = state.scene.findNode(selectedId) ?: return
        val frameInt = state.currentFrame.roundToInt().coerceAtLeast(0)

        mutateScene(
            undoLabel = "Delete Keyframe",
            status = "Removed keyframe for \"${target.name}\" at frame $frameInt"
        ) { scene ->
            val activeClip = getActiveClip(scene) ?: return@mutateScene scene
            val updatedClip = AnimationEngine.deleteKeyframe(activeClip, selectedId, frameInt)
            scene.copy(
                clips = scene.clips.map { clip ->
                    if (clip.id == updatedClip.id) updatedClip else clip
                }
            )
        }
    }

    fun setFps(fps: Int) = setClipFps(fps)

    fun setClipFps(fps: Int) {
        val clampedFps = fps.coerceIn(1, 120)
        mutateScene(undoLabel = "Set Timeline FPS", status = "Timeline FPS set to $clampedFps") { scene ->
            val ensured = ensureActiveClip(scene)
            val activeId = ensured.activeClipId ?: ensured.clips.firstOrNull()?.id
            val updatedClips = ensured.clips.map { clip ->
                if (clip.id == activeId) clip.copy(fps = clampedFps) else clip
            }
            ensured.copy(clips = updatedClips)
        }
        _uiState.update { it.copy(fps = clampedFps) }
    }

    private fun startPlayback() {
        playbackJob?.cancel()
        _uiState.update { it.copy(isPlaying = true) }

        playbackJob = viewModelScope.launch {
            var lastTimeNanos = System.nanoTime()
            while (isActive && _uiState.value.isPlaying) {
                val currentFps = _uiState.value.fps.coerceIn(1, 120)
                val frameDelayMs = (1000L / currentFps).coerceAtLeast(8L)
                delay(frameDelayMs)

                val nowNanos = System.nanoTime()
                val deltaSec = ((nowNanos - lastTimeNanos) / 1_000_000_000.0).toFloat()
                    .coerceIn(0f, 0.25f)
                lastTimeNanos = nowNanos

                val state = _uiState.value
                val clip = getActiveClip(state.scene)
                val totalFrames = computeTotalFrames(clip, state.fps)
                var nextFrame = state.currentFrame + deltaSec * state.fps
                if (nextFrame > totalFrames) {
                    if (clip == null || clip.loop) {
                        nextFrame %= totalFrames.coerceAtLeast(1f)
                    } else {
                        nextFrame = totalFrames
                        val finalScene = AnimationEngine.applyClipAtFrame(state.scene, clip, nextFrame)
                        _uiState.update { current ->
                            current.copy(
                                scene = finalScene,
                                currentFrame = nextFrame,
                                isPlaying = false,
                                sceneVersion = current.sceneVersion + 1
                            )
                        }
                        break
                    }
                }

                val evaluatedScene = if (clip != null) {
                    AnimationEngine.applyClipAtFrame(state.scene, clip, nextFrame)
                } else {
                    state.scene
                }

                _uiState.update { current ->
                    current.copy(
                        scene = evaluatedScene,
                        currentFrame = nextFrame,
                        sceneVersion = current.sceneVersion + 1
                    )
                }
            }
        }
    }

    private fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        _uiState.update { if (it.isPlaying) it.copy(isPlaying = false) else it }
    }


    fun undo() {
        stopPlayback()
        gizmoDragUndoCaptured = false
        sculptStrokeUndoCaptured = false
        lastSculptLocalHit = null
        lastScalpLocalHit = null
        val state = _uiState.value
        val undoName = undoManager.undoLabel ?: "action"
        val restored = undoManager.undo(state.scene) ?: return
        val validSelection = state.selectedNodeId?.takeIf { id -> restored.findNode(id) != null }
            ?: if (state.selectedNodeId != null) {
                restored.nodes.firstOrNull { it.visible && it.type == NodeType.MESH && it.mesh != null }?.id
            } else null
        hydrateVfxFromScene(restored)

        _uiState.update { current ->
            current.copy(
                scene = restored,
                selectedNodeId = validSelection,
                canUndo = undoManager.canUndo,
                canRedo = undoManager.canRedo,
                isDirty = true,
                statusMessage = "Undid $undoName",
                scalpSelectedFaces = emptySet(),
                scalpSelectionNodeId = null,
                sceneVersion = current.sceneVersion + 1
            )
        }
    }

    fun redo() {
        stopPlayback()
        gizmoDragUndoCaptured = false
        sculptStrokeUndoCaptured = false
        lastSculptLocalHit = null
        lastScalpLocalHit = null
        val state = _uiState.value
        val redoName = undoManager.redoLabel ?: "action"
        val restored = undoManager.redo(state.scene) ?: return
        val validSelection = state.selectedNodeId?.takeIf { id -> restored.findNode(id) != null }
            ?: if (state.selectedNodeId != null) {
                restored.nodes.firstOrNull { it.visible && it.type == NodeType.MESH && it.mesh != null }?.id
            } else null
        hydrateVfxFromScene(restored)

        _uiState.update { current ->
            current.copy(
                scene = restored,
                selectedNodeId = validSelection,
                canUndo = undoManager.canUndo,
                canRedo = undoManager.canRedo,
                isDirty = true,
                statusMessage = "Redid $redoName",
                scalpSelectedFaces = emptySet(),
                scalpSelectionNodeId = null,
                sceneVersion = current.sceneVersion + 1
            )
        }
    }


    fun importModelFromUri(uri: Uri) {
        setStatus("Importing 3D model...")
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    ModelImporter.importFromUri(getApplication<Application>(), uri)
                }
            }

            result.onSuccess { imported ->
                if (imported.isEmpty()) {
                    setStatus("No valid meshes found in file")
                    return@onSuccess
                }

                val addedNodes = ArrayList<SceneNode>(imported.size)
                var tempScene = _uiState.value.scene

                for (item in imported) {
                    val uniqueName = generateUniqueName(tempScene, item.name.ifBlank { "ImportedMesh" })
                    val node = SceneNode(
                        id = UUID.randomUUID().toString(),
                        name = uniqueName,
                        type = NodeType.MESH,
                        transform = Transform(
                            position = item.position,
                            scale = sanitizeScale(item.scale)
                        ),
                        mesh = item.mesh,
                        material = MaterialData(
                            name = "${uniqueName}_Mat",
                            baseColor = item.baseColor.copyOf(),
                            opacity = item.opacity,
                            alphaMode = item.alphaMode,
                            alphaCutoff = item.alphaCutoff,
                            doubleSided = item.doubleSided
                        ).sanitized()
                    )
                    addedNodes.add(node)
                    tempScene = tempScene.copy(nodes = tempScene.nodes + node)
                }

                val focusNode = addedNodes.first()
                mutateScene(
                    undoLabel = "Import ${focusNode.name}",
                    newSelectedId = focusNode.id,
                    updateSelection = true,
                    status = "Imported ${addedNodes.size} mesh(es)"
                ) { current ->
                    current.copy(nodes = current.nodes + addedNodes)
                }
                CrashLogger.log("Imported ${addedNodes.size} mesh(es) from URI")
            }.onFailure { err ->
                CrashLogger.recordError(getApplication<Application>(), "3D Model Import Failed", err)
                setStatus("Import failed: ${err.message ?: "unsupported file"}")
            }
        }
    }

    fun exportScene(format: String): File? {
        val normalized = format.trim().uppercase(Locale.US)
        val ext = when (normalized) {
            "OBJ" -> "obj"
            "STL" -> "stl"
            "GLB" -> "glb"
            "RBXMX" -> "rbxmx"
            "RBXM" -> "rbxm"
            else -> {
                setStatus("Unsupported export format: $format")
                return null
            }
        }

        return runCatching {
            val scene = _uiState.value.scene
            val exportsDir = ensureExportsDir()
            val safeName = sanitizeFilename(scene.metadata.name)
            val stamp = timestampSuffix()
            val outFile = File(exportsDir, "${safeName}_$stamp.$ext")

            val textureFailures = LinkedHashSet<String>()
            when (normalized) {
                "OBJ" -> ModelExchange.exportObj(scene, outFile)
                "STL" -> ModelExchange.exportStl(scene, outFile)
                "GLB" -> ModelExchange.exportGlb(
                    scene = scene,
                    outFile = outFile,
                    context = getApplication<Application>(),
                    onTextureFailure = { textureFailures.add(it) }
                )
                "RBXMX" -> ModelExchange.exportRbxmx(scene, outFile)
                "RBXM" -> ModelExchange.exportRbxm(scene, outFile)
            }

            val notes = ArrayList<String>()
            if (textureFailures.isNotEmpty()) {
                notes.add("${textureFailures.size} texture(s) could not be read and were omitted")
            }
            setStatus(
                "Exported $normalized to exports/${outFile.name}" +
                    if (notes.isEmpty()) "" else " (${notes.joinToString("; ")})"
            )
            outFile
        }.onFailure { err ->
            setStatus("Export failed: ${err.message ?: "unknown error"}")
        }.getOrNull()
    }

    fun exportSceneAsync(format: String) {
        setStatus("Exporting $format...")
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                exportScene(format)
            }
        }
    }

    fun renderViewportPng() {
        val hook = onRenderViewportRequest
        if (hook != null) {
            hook { bitmap ->
                saveRenderedBitmap(bitmap)
            }
        } else {
            setStatus("Viewport PNG capture is unavailable in Filament mode")
        }
    }

    fun saveRenderedBitmap(bitmap: Bitmap): File? {
        return runCatching {
            val exportsDir = ensureExportsDir()
            val safeName = sanitizeFilename(_uiState.value.scene.metadata.name)
            val outFile = File(exportsDir, "${safeName}_Render_${timestampSuffix()}.png")
            FileOutputStream(outFile).use { stream ->
                val ok = bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                if (!ok) error("PNG compression failed")
                stream.flush()
            }
            setStatus("Saved render PNG to exports/${outFile.name}")
            outFile
        }.onFailure { err ->
            setStatus("Render save failed: ${err.message ?: "unknown error"}")
        }.getOrNull()
    }

    override fun onCleared() {
        playbackJob?.cancel()
        playbackJob = null
        loadJob?.cancel()
        loadJob = null
        autosaveJob?.cancel()
        autosaveJob = null
        vfxManager.clear()
        vfxAttachments.clear()
        if (mcpServerCreated) {
            runCatching { mcpServer.stop() }
        }
        super.onCleared()
    }

    private fun mutateScene(
        undoLabel: String?,
        newSelectedId: String? = null,
        updateSelection: Boolean = false,
        status: String? = null,
        coalesceWindowMs: Long = 0L,
        transform: (StudioScene) -> StudioScene
    ): StudioScene {
        val current = _uiState.value
        if (undoLabel != null) {
            undoManager.pushSnapshot(undoLabel, current.scene, coalesceWindowMs)
        }
        val nextScene = transform(current.scene)
        _uiState.update { state ->
            state.copy(
                scene = nextScene,
                selectedNodeId = if (updateSelection) newSelectedId else state.selectedNodeId,
                postProcessSelected = if (updateSelection) false else state.postProcessSelected,
                scalpSelectedFaces = if (!updateSelection || newSelectedId == state.scalpSelectionNodeId) state.scalpSelectedFaces else emptySet(),
                scalpSelectionNodeId = if (!updateSelection || newSelectedId == state.scalpSelectionNodeId) state.scalpSelectionNodeId else null,
                canUndo = undoManager.canUndo,
                canRedo = undoManager.canRedo,
                isDirty = true,
                statusMessage = status ?: state.statusMessage,
                sceneVersion = state.sceneVersion + 1
            )
        }
        return nextScene
    }

    private fun setStatus(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    private fun recordAutoKeyframe(scene: StudioScene, nodeId: String, frame: Float): StudioScene {
        val ensured = ensureActiveClip(scene)
        val clip = getActiveClip(ensured) ?: return ensured
        val node = ensured.findNode(nodeId) ?: return ensured
        val updatedClip = AnimationEngine.insertKeyframe(
            clip = clip,
            node = node,
            frame = frame.roundToInt().coerceAtLeast(0),
            easing = EasingType.EASE_IN_OUT
        )
        return ensured.copy(
            clips = ensured.clips.map { existing ->
                if (existing.id == updatedClip.id) updatedClip else existing
            }
        )
    }

    private fun ensureActiveClip(scene: StudioScene): StudioScene {
        if (scene.clips.isNotEmpty()) {
            val activeExists = scene.activeClipId != null && scene.clips.any { it.id == scene.activeClipId }
            return if (activeExists) scene else scene.copy(activeClipId = scene.clips.first().id)
        }
        val defaultClip = AnimationClip(
            id = UUID.randomUUID().toString(),
            name = "MainClip",
            durationSec = DEFAULT_DURATION_SEC,
            fps = DEFAULT_FPS,
            loop = true
        )
        return scene.copy(
            clips = listOf(defaultClip),
            activeClipId = defaultClip.id
        )
    }

    private fun getActiveClip(scene: StudioScene): AnimationClip? {
        val activeId = scene.activeClipId
        return if (activeId != null) {
            scene.clips.firstOrNull { it.id == activeId } ?: scene.clips.firstOrNull()
        } else {
            scene.clips.firstOrNull()
        }
    }

    private fun computeTotalFrames(clip: AnimationClip?, fps: Int): Float {
        val duration = clip?.durationSec?.coerceAtLeast(0.1f) ?: DEFAULT_DURATION_SEC
        return (duration * fps.coerceIn(1, 120)).coerceAtLeast(1f)
    }

    private fun createStarterScene(projectId: String = UUID.randomUUID().toString()): StudioScene {
        val defaultClip = AnimationClip(
            id = UUID.randomUUID().toString(),
            name = "MainClip",
            durationSec = DEFAULT_DURATION_SEC,
            fps = DEFAULT_FPS,
            loop = true
        )
        val cubeNode = SceneNode(
            id = UUID.randomUUID().toString(),
            name = "Cube",
            type = NodeType.MESH,
            transform = Transform(position = Vec3(0f, 0.5f, 0f)),
            mesh = PrimitiveGenerator.createCube(1.0f),
            material = MaterialData(
                name = "StudioClay",
                baseColor = floatArrayOf(0.76f, 0.80f, 0.86f, 1.0f),
                metallic = 0.05f,
                roughness = 0.48f
            )
        )
        val keyLight = SceneNode(
            id = UUID.randomUUID().toString(),
            name = "KeyLight",
            type = NodeType.LIGHT,
            transform = Transform(
                position = Vec3(5f, 7f, 5f),
                rotationDeg = Vec3(-45f, 35f, 0f)
            ),
            light = LightData(
                kind = LightKind.DIRECTIONAL,
                color = floatArrayOf(1.0f, 0.97f, 0.92f),
                intensity = 1.6f
            )
        )
        return StudioScene(
            metadata = ProjectMetadata(
                id = projectId,
                name = "Untitled Scene"
            ),
            nodes = listOf(cubeNode, keyLight),
            clips = listOf(defaultClip),
            activeClipId = defaultClip.id
        )
    }

    private fun createMeshNode(
        scene: StudioScene,
        baseName: String,
        mesh: MeshData,
        material: MaterialData = MaterialData(name = "${baseName}_Mat"),
        parentId: String? = null
    ): SceneNode = SceneNode(
        id = UUID.randomUUID().toString(),
        name = generateUniqueName(scene, baseName),
        type = NodeType.MESH,
        parentId = parentId,
        transform = Transform(position = Vec3(0f, 0.5f, 0f)),
        mesh = mesh,
        material = material
    )

    private fun generateUniqueName(scene: StudioScene, baseName: String): String {
        val existing = scene.nodes.map { it.name }.toSet()
        if (baseName !in existing) return baseName
        var index = 2
        while ("${baseName}_$index" in existing) {
            index++
        }
        return "${baseName}_$index"
    }

    private fun collectSubtreeIds(scene: StudioScene, rootId: String): Set<String> {
        val result = LinkedHashSet<String>()
        val queue = ArrayDeque<String>()
        queue.add(rootId)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (result.add(current)) {
                for (child in scene.nodes) {
                    if (child.parentId == current) {
                        queue.add(child.id)
                    }
                }
            }
        }
        return result
    }

    private fun axisVector(axis: Int): Vec3 = when (axis) {
        0 -> Vec3.UNIT_X
        1 -> Vec3.UNIT_Y
        2 -> Vec3.UNIT_Z
        else -> Vec3.ONE
    }

    private fun sanitizeScale(scale: Vec3): Vec3 = Vec3(
        x = (if (scale.x.isFinite()) scale.x else 1f).coerceIn(MIN_SCALE, MAX_SCALE),
        y = (if (scale.y.isFinite()) scale.y else 1f).coerceIn(MIN_SCALE, MAX_SCALE),
        z = (if (scale.z.isFinite()) scale.z else 1f).coerceIn(MIN_SCALE, MAX_SCALE)
    )

    private fun ensureExportsDir(): File {
        val exportsDir = ProjectStorage.exportsDir(getApplication<Application>())
        if (!exportsDir.exists()) {
            exportsDir.mkdirs()
        }
        return exportsDir
    }

    private fun sanitizeFilename(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^A-Za-z0-9._-]+"), "_")
        return cleaned.ifBlank { "RoModel_Scene" }
    }

    private fun timestampSuffix(): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

    private data class EnvironmentConfig(
        val ambientColor: FloatArray,
        val backgroundColor: FloatArray,
        val postProcess: PostProcessSettings,
        val label: String
    )

    companion object {
        private const val DEFAULT_FPS = 60
        private const val DEFAULT_DURATION_SEC = 4.0f
        private const val MIN_SCALE = 0.001f
        private const val MAX_SCALE = 10_000f
        private const val MCP_PREFS_NAME = "romodel_mcp_prefs"
        private const val KEY_MCP_RELAY_URL = "mcp_relay_base_url"
        private const val KEY_MCP_SESSION_CODE = "mcp_session_code"
    }
}
