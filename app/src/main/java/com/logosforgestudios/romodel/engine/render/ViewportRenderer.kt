package com.logosforgestudios.romodel.engine.render

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.util.Log
import com.logosforgestudios.romodel.engine.math.AABB
import com.logosforgestudios.romodel.engine.math.Mat4
import com.logosforgestudios.romodel.engine.math.Quat
import com.logosforgestudios.romodel.engine.math.Ray
import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.math.Vec4
import com.logosforgestudios.romodel.engine.scene.EnvironmentPreset
import com.logosforgestudios.romodel.engine.scene.GizmoTool
import com.logosforgestudios.romodel.engine.scene.InteractionMode
import com.logosforgestudios.romodel.engine.scene.LightKind
import com.logosforgestudios.romodel.engine.scene.MeshData
import com.logosforgestudios.romodel.engine.scene.NodeType
import com.logosforgestudios.romodel.engine.scene.SceneNode
import com.logosforgestudios.romodel.engine.scene.ShadingMode
import com.logosforgestudios.romodel.engine.scene.StudioScene
import com.logosforgestudios.romodel.engine.scene.ToneMappingMode
import com.logosforgestudios.romodel.nativebridge.NativeMeshEngine
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import java.util.concurrent.atomic.AtomicReference
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

private const val DEG_TO_RAD = (PI / 180.0).toFloat()

/**
 * Interactive 3D orbital studio camera with spherical orbit, screen-space pan,
 * Roblox-style joystick movement, logarithmic pinch zoom, AABB framing, and exact ray unprojection.
 */
class OrbitCamera(
    var target: Vec3 = Vec3.ZERO,
    var distance: Float = 8.5f,
    var yawDeg: Float = 38f,
    var pitchDeg: Float = 26f,
    var fovDeg: Float = 52f
) {
    var nearPlane: Float = 0.08f
    var farPlane: Float = 500f

    fun getEyePosition(): Vec3 {
        val yawRad = yawDeg * DEG_TO_RAD
        val pitchRad = pitchDeg.coerceIn(-88f, 88f) * DEG_TO_RAD
        val cosPitch = cos(pitchRad)
        val x = target.x + distance * cosPitch * sin(yawRad)
        val y = target.y + distance * sin(pitchRad)
        val z = target.z + distance * cosPitch * cos(yawRad)
        return Vec3(x, y, z)
    }

    fun getViewMatrix(): Mat4 = Mat4.lookAt(getEyePosition(), target, Vec3.UP)

    fun getProjectionMatrix(aspect: Float): Mat4 {
        val safeAspect = if (aspect.isFinite() && aspect > 0.05f) aspect else 1f
        return Mat4.perspective(fovDeg * DEG_TO_RAD, safeAspect, nearPlane, farPlane)
    }

    /**
     * Converts screen pixel coordinates (top-left origin) into a normalized world-space [Ray].
     */
    fun screenToRay(x: Float, y: Float, width: Int, height: Int): Ray {
        if (width <= 0 || height <= 0) {
            return Ray(getEyePosition(), (target - getEyePosition()).normalized())
        }
        val ndcX = (2f * x / width.toFloat()) - 1f
        val ndcY = 1f - (2f * y / height.toFloat())
        val aspect = width.toFloat() / height.toFloat()

        val vp = getProjectionMatrix(aspect) * getViewMatrix()
        val invVp = vp.inverse()

        val nearClip = invVp * Vec4(ndcX, ndcY, -1f, 1f)
        val farClip = invVp * Vec4(ndcX, ndcY, 1f, 1f)

        val nearW = if (abs(nearClip.w) > 1e-6f) 1f / nearClip.w else 1f
        val farW = if (abs(farClip.w) > 1e-6f) 1f / farClip.w else 1f

        val nearWorld = Vec3(nearClip.x * nearW, nearClip.y * nearW, nearClip.z * nearW)
        val farWorld = Vec3(farClip.x * farW, farClip.y * farW, farClip.z * farW)

        return Ray(nearWorld, (farWorld - nearWorld).normalized())
    }

    fun orbit(dx: Float, dy: Float) {
        yawDeg = (yawDeg - dx * 0.35f) % 360f
        pitchDeg = (pitchDeg + dy * 0.35f).coerceIn(-88f, 88f)
    }

    fun pan(dx: Float, dy: Float) {
        val eye = getEyePosition()
        val forward = (target - eye).normalized()
        var right = forward.cross(Vec3.UP).normalized()
        if (right.lengthSquared() < 1e-6f) {
            right = Vec3.UNIT_X
        }
        val up = right.cross(forward).normalized()
        val panSpeed = distance * 0.0016f
        target = target - (right * (dx * panSpeed)) + (up * (dy * panSpeed))
    }

    /**
     * Moves the camera smoothly in world space relative to the current camera yaw,
     * matching Roblox thumbstick controls:
     * - [forward]: +1 = forward (where camera faces), -1 = backward
     * - [strafe]:  +1 = right, -1 = left
     * - [vertical]: +1 = up (+Y), -1 = down (-Y)
     */
    fun moveByJoystick(
        forward: Float,
        strafe: Float,
        vertical: Float = 0f,
        dtSec: Float,
        baseSpeed: Float = 6.5f
    ) {
        if (dtSec <= 0f) return
        val yawRad = yawDeg * DEG_TO_RAD
        val fwdX = -sin(yawRad)
        val fwdZ = -cos(yawRad)
        val rightX = cos(yawRad)
        val rightZ = -sin(yawRad)

        val distanceScale = (distance * 0.65f).coerceIn(2.5f, 36.0f)
        val step = baseSpeed * (distanceScale / 6.5f) * dtSec
        target = Vec3(
            x = target.x + (fwdX * forward + rightX * strafe) * step,
            y = target.y + vertical * step,
            z = target.z + (fwdZ * forward + rightZ * strafe) * step
        )
    }

    fun zoom(scaleFactor: Float) {
        val clamped = scaleFactor.coerceIn(0.25f, 4.0f)
        distance = (distance / clamped).coerceIn(0.75f, 150f)
    }

    fun frameAABB(aabb: AABB) {
        val center = aabb.center
        val radius = max(aabb.extents.length(), 0.5f)
        val halfFovRad = (fovDeg * 0.5f) * DEG_TO_RAD
        val fitDist = (radius / max(sin(halfFovRad), 0.15f)) * 1.35f
        target = center
        distance = fitDist.coerceIn(1.5f, 90f)
    }

    fun reset() {
        target = Vec3(0f, 0.5f, 0f)
        distance = 7.2f
        yawDeg = 38f
        pitchDeg = 24f
        fovDeg = 52f
    }

    fun setPresetView(yaw: Float, pitch: Float) {
        yawDeg = yaw
        pitchDeg = pitch.coerceIn(-88f, 88f)
    }
}

/**
 * OpenGL ES 3.0 3D Viewport Renderer for RoModel Studio.
 * Renders infinite studio floor grid, multi-light Cook-Torrance PBR/Solid/Wireframe/Matcap/X-Ray
 * meshes with live post-processing, crisp inverted-hull blue selection outline, Edit Mode vertex
 * overlays, Bone pyramids, interactive 3D Transform Gizmos, raycast picking, and offscreen PNG
 * framebuffer capture.
 */
class ViewportRenderer(
    val onGpuInfoReady: (renderer: String, version: String) -> Unit = { _, _ -> },
    onFpsUpdate: ((Int) -> Unit)? = null
) : GLSurfaceView.Renderer {

    companion object {
        private const val TAG = "RoModelViewport"
        private const val FLOAT_BYTES = 4
        private const val INT_BYTES = 4
        private const val MAX_LIGHTS = 8
        private const val FPS_REPORT_INTERVAL_NS = 400_000_000L
    }

    val camera = OrbitCamera()

    @Volatile
    var onFpsUpdate: ((Int) -> Unit)? = onFpsUpdate

    // Thread-safe state shared between UI/Compose thread and GL render thread
    private val sceneRef = AtomicReference<StudioScene?>(null)
    private val pendingCaptureRef = AtomicReference<((Bitmap) -> Unit)?>(null)

    @Volatile
    var selectedNodeId: String? = null

    @Volatile
    var shadingMode: ShadingMode = ShadingMode.PBR

    @Volatile
    var interactionMode: InteractionMode = InteractionMode.OBJECT

    @Volatile
    var gizmoTool: GizmoTool = GizmoTool.MOVE

    @Volatile
    var showGrid: Boolean = true

    @Volatile
    var activeGizmoAxis: Int = -1

    @Volatile
    var outlineColorHex: Long = 0xFF4DA3FFL

    @Volatile
    var outlineThickness: Float = 1.0f

    @Volatile
    var gizmoSensitivity: Float = 1.0f

    @Volatile
    var orbitSensitivity: Float = 1.0f

    @Volatile
    var viewportWidth: Int = 1
        private set

    @Volatile
    var viewportHeight: Int = 1
        private set

    // Shader programs
    private var pbrProgram: Int = 0
    private var outlineProgram: Int = 0
    private var gridProgram: Int = 0
    private var gizmoProgram: Int = 0

    // Cached PBR uniform locations
    private var pbrUModel = -1
    private var pbrUView = -1
    private var pbrUProj = -1
    private var pbrUNormalMatrix = -1
    private var pbrUCameraPos = -1
    private var pbrUBaseColor = -1
    private var pbrUMetallic = -1
    private var pbrURoughness = -1
    private var pbrUEmissionColor = -1
    private var pbrUEmissionStrength = -1
    private var pbrUAlpha = -1
    private var pbrUShadingMode = -1
    private var pbrUSelected = -1
    private var pbrUHasTexture = -1
    private var pbrUOutlineColor = -1

    // Multi-light uniforms
    private var pbrULightCount = -1
    private val pbrULightType = IntArray(MAX_LIGHTS) { -1 }
    private val pbrULightPos = IntArray(MAX_LIGHTS) { -1 }
    private val pbrULightDir = IntArray(MAX_LIGHTS) { -1 }
    private val pbrULightColor = IntArray(MAX_LIGHTS) { -1 }
    private val pbrULightRange = IntArray(MAX_LIGHTS) { -1 }
    private val pbrULightSpotCos = IntArray(MAX_LIGHTS) { -1 }

    // Post-process & environment uniforms
    private var pbrUPostEnabled = -1
    private var pbrUToneMapping = -1
    private var pbrUExposure = -1
    private var pbrUContrast = -1
    private var pbrUSaturation = -1
    private var pbrUTemperature = -1
    private var pbrUVignetteEnabled = -1
    private var pbrUVignetteStrength = -1
    private var pbrUFogEnabled = -1
    private var pbrUFogDensity = -1
    private var pbrUFogDistance = -1
    private var pbrUFogColor = -1
    private var pbrUAmbientIntensity = -1
    private var pbrUEnvSkyColor = -1
    private var pbrUEnvGroundColor = -1
    private var pbrUViewportSize = -1

    // Cached Outline uniform locations
    private var outlineUModel = -1
    private var outlineUView = -1
    private var outlineUProj = -1
    private var outlineUNormalMatrix = -1
    private var outlineUCameraPos = -1
    private var outlineUThickness = -1
    private var outlineUColor = -1

    // Cached Grid uniform locations
    private var gridUView = -1
    private var gridUProj = -1
    private var gridUCameraPos = -1
    private var gridUGridScale = -1
    private var gridUFadeDistance = -1

    // Cached Gizmo uniform locations
    private var gizmoUModel = -1
    private var gizmoUView = -1
    private var gizmoUProj = -1
    private var gizmoUColor = -1
    private var gizmoUPointSize = -1
    private var gizmoUIsPoint = -1

    // Static GL geometry handles
    private var gridVao = 0
    private var gridVbo = 0

    private var shaftVao = 0
    private var shaftVbo = 0
    private var coneVao = 0
    private var coneVbo = 0
    private var coneVertexCount = 0
    private var cubeVao = 0
    private var cubeVbo = 0
    private var cubeVertexCount = 0
    private var ringVao = 0
    private var ringVbo = 0
    private var ringVertexCount = 0
    private var boneVao = 0
    private var boneVbo = 0
    private var boneVertexCount = 0

    // Per-node GPU mesh cache (GL thread only)
    private class GpuMeshBuffers(
        var vao: Int,
        var posVbo: Int,
        var normVbo: Int,
        var uvVbo: Int,
        var ebo: Int,
        var wireEbo: Int,
        var indexCount: Int,
        var wireIndexCount: Int,
        var vertexCount: Int,
        var signature: Int
    )

    private val meshCache = HashMap<String, GpuMeshBuffers>()

    // FPS tracking (unlocked, reports every ~400ms)
    private var frameCount = 0
    private var lastFpsTimestampNs = 0L

    /**
     * Thread-safe scene update from ViewModel / UI thread.
     */
    fun updateScene(scene: StudioScene) {
        sceneRef.set(scene)
    }

    /**
     * Updates viewport pixel dimensions (also used by Filament host to keep picking in sync).
     */
    fun updateViewportSize(width: Int, height: Int) {
        viewportWidth = max(width, 1)
        viewportHeight = max(height, 1)
    }

    /**
     * Returns the latest published [StudioScene] snapshot.
     */
    fun getCurrentScene(): StudioScene? = sceneRef.get()

    /**
     * Requests a clean upright PNG-ready [Bitmap] capture of the viewport on the next GL frame.
     */
    fun requestRenderPng(onComplete: (Bitmap) -> Unit) {
        pendingCaptureRef.set(onComplete)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.11f, 0.12f, 0.15f, 1.0f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glDisable(GLES30.GL_CULL_FACE)

        // Reset stale GPU caches if context was recreated
        meshCache.clear()

        pbrProgram = GlShaders.compileProgram(GlShaders.PBR_VERT, GlShaders.PBR_FRAG)
        outlineProgram = GlShaders.compileProgram(GlShaders.OUTLINE_VERT, GlShaders.OUTLINE_FRAG)
        gridProgram = GlShaders.compileProgram(GlShaders.GRID_VERT, GlShaders.GRID_FRAG)
        gizmoProgram = GlShaders.compileProgram(GlShaders.GIZMO_VERT, GlShaders.GIZMO_FRAG)

        cacheUniformLocations()
        initGridGeometry()
        initGizmoGeometry()

        val rendererName = GLES30.glGetString(GLES30.GL_RENDERER) ?: "Unknown GPU"
        val versionStr = GLES30.glGetString(GLES30.GL_VERSION) ?: "OpenGL ES 3.0"
        Log.i(TAG, "GLES initialized: $rendererName | $versionStr")
        onGpuInfoReady(rendererName, versionStr)

        lastFpsTimestampNs = System.nanoTime()
        frameCount = 0
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        updateViewportSize(width, height)
        GLES30.glViewport(0, 0, viewportWidth, viewportHeight)
    }

    override fun onDrawFrame(gl: GL10?) {
        val scene = sceneRef.get()
        if (scene != null && scene.backgroundColor.size >= 3) {
            GLES30.glClearColor(
                scene.backgroundColor[0],
                scene.backgroundColor[1],
                scene.backgroundColor[2],
                1.0f
            )
        }
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        val aspect = viewportWidth.toFloat() / max(viewportHeight, 1).toFloat()
        val view = camera.getViewMatrix()
        val proj = camera.getProjectionMatrix(aspect)
        val eye = camera.getEyePosition()

        if (scene != null) {
            renderSceneMeshes(scene, view, proj, eye)
        }

        if (showGrid) {
            renderStudioGrid(view, proj, eye)
        }

        if (scene != null) {
            if (isEditMode(interactionMode)) {
                renderEditModeVertices(scene, view, proj)
            }
            renderBoneOverlays(scene, view, proj)
            if (interactionMode != InteractionMode.SCULPT) {
                renderSelectedGizmo(scene, view, proj)
            }
        }

        // Fulfill pending offscreen framebuffer capture
        pendingCaptureRef.getAndSet(null)?.let { callback ->
            captureFramebufferBitmap()?.let(callback)
        }

        updateFpsCounter()
    }

    // -------------------------------------------------------------------------
    // Scene & Mesh Rendering
    // -------------------------------------------------------------------------

    private fun renderSceneMeshes(
        scene: StudioScene,
        view: Mat4,
        proj: Mat4,
        eye: Vec3
    ) {
        if (pbrProgram == 0) return

        val nodes = scene.nodes
        val activeMeshIds = HashSet<String>(nodes.size)
        val modeInt = shadingModeToInt(shadingMode)
        val isWireframe = (shadingMode == ShadingMode.WIREFRAME)
        val isXray = (shadingMode == ShadingMode.XRAY)
        val outlineRgb = hexColorToRgb(outlineColorHex)

        GLES30.glUseProgram(pbrProgram)
        GLES30.glUniformMatrix4fv(pbrUView, 1, false, view.m, 0)
        GLES30.glUniformMatrix4fv(pbrUProj, 1, false, proj.m, 0)
        GLES30.glUniform3f(pbrUCameraPos, eye.x, eye.y, eye.z)
        GLES30.glUniform1i(pbrUShadingMode, modeInt)
        GLES30.glUniform1i(pbrUHasTexture, 0)
        GLES30.glUniform3f(pbrUOutlineColor, outlineRgb[0], outlineRgb[1], outlineRgb[2])

        uploadSceneLights(scene)
        uploadPostProcessUniforms(scene)

        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_CULL_FACE)

        var selectedMeshNode: SceneNode? = null
        var selectedMeshGpu: GpuMeshBuffers? = null
        var selectedModel: Mat4? = null
        var selectedNormalMat3: FloatArray? = null

        for (node in nodes) {
            if (!node.visible || node.type != NodeType.MESH) continue
            val mesh = node.mesh ?: continue
            if (mesh.vertices.size < 9 || mesh.indices.size < 3) continue

            activeMeshIds.add(node.id)
            val gpu = getOrUploadMesh(node.id, mesh)

            val model = computeWorldMatrix(node, scene)
            val normalMat3 = computeNormalMatrix3(model)

            GLES30.glUniformMatrix4fv(pbrUModel, 1, false, model.m, 0)
            GLES30.glUniformMatrix3fv(pbrUNormalMatrix, 1, false, normalMat3, 0)

            val mat = node.material
            val bcR = mat.baseColor.getOrElse(0) { 0.78f }
            val bcG = mat.baseColor.getOrElse(1) { 0.80f }
            val bcB = mat.baseColor.getOrElse(2) { 0.84f }
            val bcA = mat.baseColor.getOrElse(3) { 1.0f } * mat.opacity
            val emR = mat.emissiveColor.getOrElse(0) { 0.0f }
            val emG = mat.emissiveColor.getOrElse(1) { 0.0f }
            val emB = mat.emissiveColor.getOrElse(2) { 0.0f }

            val needsBlend = isXray || bcA < 0.99f
            if (needsBlend) {
                GLES30.glEnable(GLES30.GL_BLEND)
                GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
                GLES30.glDepthMask(false)
            } else {
                GLES30.glDisable(GLES30.GL_BLEND)
                GLES30.glDepthMask(true)
            }

            val isSelected = (node.id == selectedNodeId)
            GLES30.glUniform3f(pbrUBaseColor, bcR, bcG, bcB)
            GLES30.glUniform1f(pbrUMetallic, mat.metallic)
            GLES30.glUniform1f(pbrURoughness, mat.roughness)
            GLES30.glUniform3f(pbrUEmissionColor, emR, emG, emB)
            GLES30.glUniform1f(pbrUEmissionStrength, mat.emissiveStrength)
            GLES30.glUniform1f(pbrUAlpha, bcA.coerceIn(0f, 1f))
            GLES30.glUniform1i(pbrUSelected, if (isSelected) 1 else 0)

            GLES30.glBindVertexArray(gpu.vao)
            if (isWireframe) {
                GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, gpu.wireEbo)
                GLES30.glLineWidth(1.8f)
                GLES30.glDrawElements(GLES30.GL_LINES, gpu.wireIndexCount, GLES30.GL_UNSIGNED_INT, 0)
                GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, gpu.ebo)
            } else {
                GLES30.glDrawElements(GLES30.GL_TRIANGLES, gpu.indexCount, GLES30.GL_UNSIGNED_INT, 0)
            }

            if (isSelected && !isWireframe) {
                selectedMeshNode = node
                selectedMeshGpu = gpu
                selectedModel = model
                selectedNormalMat3 = normalMat3
            }
        }

        // Inverted-hull silhouette selection outline pass ONLY for the selected mesh node
        if (selectedMeshNode != null && selectedMeshGpu != null && selectedModel != null && selectedNormalMat3 != null && outlineProgram != 0) {
            renderSelectionOutlinePass(
                gpu = selectedMeshGpu,
                model = selectedModel,
                normalMat3 = selectedNormalMat3,
                view = view,
                proj = proj,
                eye = eye,
                outlineRgb = outlineRgb
            )
        }

        GLES30.glBindVertexArray(0)
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)

        // Evict deleted meshes from GPU memory
        val iter = meshCache.entries.iterator()
        while (iter.hasNext()) {
            val entry = iter.next()
            if (entry.key !in activeMeshIds) {
                deleteGpuMesh(entry.value)
                iter.remove()
            }
        }
    }

    private fun renderSelectionOutlinePass(
        gpu: GpuMeshBuffers,
        model: Mat4,
        normalMat3: FloatArray,
        view: Mat4,
        proj: Mat4,
        eye: Vec3,
        outlineRgb: FloatArray
    ) {
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_FRONT)

        GLES30.glUseProgram(outlineProgram)
        GLES30.glUniformMatrix4fv(outlineUModel, 1, false, model.m, 0)
        GLES30.glUniformMatrix4fv(outlineUView, 1, false, view.m, 0)
        GLES30.glUniformMatrix4fv(outlineUProj, 1, false, proj.m, 0)
        GLES30.glUniformMatrix3fv(outlineUNormalMatrix, 1, false, normalMat3, 0)
        GLES30.glUniform3f(outlineUCameraPos, eye.x, eye.y, eye.z)
        GLES30.glUniform1f(outlineUThickness, outlineThickness.coerceIn(0.35f, 3.0f))
        GLES30.glUniform3f(outlineUColor, outlineRgb[0], outlineRgb[1], outlineRgb[2])

        GLES30.glBindVertexArray(gpu.vao)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, gpu.indexCount, GLES30.GL_UNSIGNED_INT, 0)
        GLES30.glBindVertexArray(0)

        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
    }

    private fun uploadSceneLights(scene: StudioScene) {
        val visibleLights = scene.nodes.filter { it.visible && it.type == NodeType.LIGHT && it.light != null }
        var count = 0

        if (visibleLights.isEmpty()) {
            // Balanced 3-point studio fallback lighting when no light nodes exist
            uploadSingleLight(
                idx = 0,
                type = 0,
                pos = Vec3(5f, 8f, 6f),
                dir = Vec3(-0.55f, -0.85f, -0.60f).normalized(),
                color = Vec3(2.4f, 2.32f, 2.20f),
                range = 50f,
                innerCos = 0.9f,
                outerCos = 0.7f
            )
            uploadSingleLight(
                idx = 1,
                type = 0,
                pos = Vec3(-6f, 3f, 4f),
                dir = Vec3(0.75f, -0.35f, -0.45f).normalized(),
                color = Vec3(0.75f, 0.88f, 1.15f),
                range = 50f,
                innerCos = 0.9f,
                outerCos = 0.7f
            )
            uploadSingleLight(
                idx = 2,
                type = 0,
                pos = Vec3(-2f, 4f, -7f),
                dir = Vec3(0.20f, -0.45f, 0.85f).normalized(),
                color = Vec3(0.95f, 0.98f, 1.10f),
                range = 50f,
                innerCos = 0.9f,
                outerCos = 0.7f
            )
            count = 3
        } else {
            for (node in visibleLights) {
                if (count >= MAX_LIGHTS) break
                val ld = node.light ?: continue
                val world = computeWorldMatrix(node, scene)
                val worldPos = Vec3(world.m[12], world.m[13], world.m[14])

                // Light shines along local -Z (or toward origin for directional if unrotated)
                val rawForward = world.transformDir(Vec3(0f, 0f, -1f))
                val lightDir = when {
                    ld.kind == LightKind.DIRECTIONAL &&
                        abs(node.transform.rotationDeg.x) < 0.01f &&
                        abs(node.transform.rotationDeg.y) < 0.01f &&
                        abs(node.transform.rotationDeg.z) < 0.01f &&
                        worldPos.lengthSquared() > 1e-4f -> (Vec3.ZERO - worldPos).normalized()
                    rawForward.lengthSquared() > 1e-5f -> rawForward.normalized()
                    else -> Vec3(-0.45f, -0.80f, -0.40f).normalized()
                }

                val intensityScale = when (ld.kind) {
                    LightKind.DIRECTIONAL -> ld.intensity * 1.45f
                    LightKind.POINT -> ld.intensity * 1.6f
                    LightKind.SPOT -> ld.intensity * 1.8f
                    LightKind.AREA -> ld.intensity * 1.5f
                    LightKind.HEMISPHERE -> ld.intensity * 0.85f
                }
                val r = ld.color.getOrElse(0) { 1f } * intensityScale
                val g = ld.color.getOrElse(1) { 0.98f } * intensityScale
                val b = ld.color.getOrElse(2) { 0.94f } * intensityScale

                val typeInt = when (ld.kind) {
                    LightKind.DIRECTIONAL -> 0
                    LightKind.POINT -> 1
                    LightKind.SPOT -> 2
                    LightKind.AREA -> 3
                    LightKind.HEMISPHERE -> 4
                }
                val innerAngle = ld.spotInnerAngleDeg.coerceIn(1f, 88f) * DEG_TO_RAD
                val outerAngle = max(ld.spotOuterAngleDeg, ld.spotInnerAngleDeg + 1f).coerceIn(2f, 89.5f) * DEG_TO_RAD

                uploadSingleLight(
                    idx = count,
                    type = typeInt,
                    pos = worldPos,
                    dir = lightDir,
                    color = Vec3(r, g, b),
                    range = ld.range.coerceAtLeast(0.5f),
                    innerCos = cos(innerAngle),
                    outerCos = cos(outerAngle)
                )
                count++
            }
        }

        GLES30.glUniform1i(pbrULightCount, count)
    }

    private fun uploadSingleLight(
        idx: Int,
        type: Int,
        pos: Vec3,
        dir: Vec3,
        color: Vec3,
        range: Float,
        innerCos: Float,
        outerCos: Float
    ) {
        if (pbrULightType[idx] >= 0) GLES30.glUniform1i(pbrULightType[idx], type)
        if (pbrULightPos[idx] >= 0) GLES30.glUniform3f(pbrULightPos[idx], pos.x, pos.y, pos.z)
        if (pbrULightDir[idx] >= 0) GLES30.glUniform3f(pbrULightDir[idx], dir.x, dir.y, dir.z)
        if (pbrULightColor[idx] >= 0) GLES30.glUniform3f(pbrULightColor[idx], color.x, color.y, color.z)
        if (pbrULightRange[idx] >= 0) GLES30.glUniform1f(pbrULightRange[idx], range)
        if (pbrULightSpotCos[idx] >= 0) GLES30.glUniform2f(pbrULightSpotCos[idx], innerCos, outerCos)
    }

    private fun uploadPostProcessUniforms(scene: StudioScene) {
        val pp = scene.postProcess
        val toneInt = when (pp.toneMapping) {
            ToneMappingMode.ACES_FILMIC -> 0
            ToneMappingMode.AGX -> 1
            ToneMappingMode.FILMIC -> 2
            ToneMappingMode.PBR_NEUTRAL -> 0
            ToneMappingMode.GT7 -> 1
            ToneMappingMode.GENERIC -> 2
            ToneMappingMode.LINEAR -> 3
        }
        val (sky, ground) = environmentPresetColors(pp.environmentPreset)

        GLES30.glUniform1i(pbrUPostEnabled, if (pp.enabled) 1 else 0)
        GLES30.glUniform1i(pbrUToneMapping, toneInt)
        GLES30.glUniform1f(pbrUExposure, pp.exposure)
        GLES30.glUniform1f(pbrUContrast, pp.contrast)
        GLES30.glUniform1f(pbrUSaturation, pp.saturation)
        GLES30.glUniform1f(pbrUTemperature, pp.temperature)
        GLES30.glUniform1i(pbrUVignetteEnabled, if (pp.vignetteEnabled) 1 else 0)
        GLES30.glUniform1f(pbrUVignetteStrength, pp.vignetteStrength)
        GLES30.glUniform1i(pbrUFogEnabled, if (pp.fogEnabled) 1 else 0)
        GLES30.glUniform1f(pbrUFogDensity, pp.fogDensity)
        GLES30.glUniform1f(pbrUFogDistance, pp.fogDistance)
        GLES30.glUniform3f(
            pbrUFogColor,
            pp.fogColor.getOrElse(0) { 0.11f },
            pp.fogColor.getOrElse(1) { 0.13f },
            pp.fogColor.getOrElse(2) { 0.17f }
        )
        GLES30.glUniform1f(pbrUAmbientIntensity, pp.ambientIntensity)
        GLES30.glUniform3f(pbrUEnvSkyColor, sky[0], sky[1], sky[2])
        GLES30.glUniform3f(pbrUEnvGroundColor, ground[0], ground[1], ground[2])
        GLES30.glUniform2f(pbrUViewportSize, viewportWidth.toFloat(), viewportHeight.toFloat())
    }

    private fun environmentPresetColors(preset: EnvironmentPreset): Pair<FloatArray, FloatArray> =
        when (preset) {
            EnvironmentPreset.STUDIO_NEUTRAL ->
                floatArrayOf(0.46f, 0.50f, 0.58f) to floatArrayOf(0.15f, 0.15f, 0.17f)
            EnvironmentPreset.SUNSET_WARM ->
                floatArrayOf(0.76f, 0.44f, 0.28f) to floatArrayOf(0.22f, 0.13f, 0.10f)
            EnvironmentPreset.CYBERPUNK_NEON ->
                floatArrayOf(0.20f, 0.46f, 0.72f) to floatArrayOf(0.32f, 0.10f, 0.34f)
            EnvironmentPreset.NIGHT_MOON ->
                floatArrayOf(0.16f, 0.22f, 0.36f) to floatArrayOf(0.05f, 0.06f, 0.09f)
            EnvironmentPreset.OVERCAST_SOFT ->
                floatArrayOf(0.56f, 0.59f, 0.63f) to floatArrayOf(0.24f, 0.25f, 0.27f)
        }

    private fun renderStudioGrid(view: Mat4, proj: Mat4, eye: Vec3) {
        if (gridProgram == 0 || gridVao == 0) return

        GLES30.glUseProgram(gridProgram)
        GLES30.glUniformMatrix4fv(gridUView, 1, false, view.m, 0)
        GLES30.glUniformMatrix4fv(gridUProj, 1, false, proj.m, 0)
        GLES30.glUniform3f(gridUCameraPos, eye.x, eye.y, eye.z)
        GLES30.glUniform1f(gridUGridScale, 1.0f)
        GLES30.glUniform1f(gridUFadeDistance, max(35f, camera.distance * 4.5f))

        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        GLES30.glBindVertexArray(gridVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
        GLES30.glBindVertexArray(0)

        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun renderEditModeVertices(scene: StudioScene, view: Mat4, proj: Mat4) {
        val selId = selectedNodeId ?: return
        val node = scene.findNode(selId) ?: return
        if (!node.visible || node.type != NodeType.MESH) return
        val gpu = meshCache[node.id] ?: return
        if (gizmoProgram == 0) return

        val model = computeWorldMatrix(node, scene)
        val outlineRgb = hexColorToRgb(outlineColorHex)

        GLES30.glUseProgram(gizmoProgram)
        GLES30.glUniformMatrix4fv(gizmoUModel, 1, false, model.m, 0)
        GLES30.glUniformMatrix4fv(gizmoUView, 1, false, view.m, 0)
        GLES30.glUniformMatrix4fv(gizmoUProj, 1, false, proj.m, 0)
        GLES30.glUniform4f(gizmoUColor, outlineRgb[0], outlineRgb[1], outlineRgb[2], 1.0f)
        GLES30.glUniform1f(gizmoUPointSize, 11.0f)
        GLES30.glUniform1i(gizmoUIsPoint, 1)

        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glBindVertexArray(gpu.vao)
        GLES30.glDrawArrays(GLES30.GL_POINTS, 0, gpu.vertexCount)
        GLES30.glBindVertexArray(0)
        GLES30.glUniform1i(gizmoUIsPoint, 0)
    }

    private fun renderBoneOverlays(scene: StudioScene, view: Mat4, proj: Mat4) {
        if (gizmoProgram == 0 || boneVao == 0) return
        val bones = scene.nodes.filter { it.visible && it.type == NodeType.BONE }
        if (bones.isEmpty()) return
        val outlineRgb = hexColorToRgb(outlineColorHex)

        GLES30.glUseProgram(gizmoProgram)
        GLES30.glUniformMatrix4fv(gizmoUView, 1, false, view.m, 0)
        GLES30.glUniformMatrix4fv(gizmoUProj, 1, false, proj.m, 0)
        GLES30.glUniform1f(gizmoUPointSize, 1.0f)
        GLES30.glUniform1i(gizmoUIsPoint, 0)

        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        GLES30.glBindVertexArray(boneVao)
        for (bone in bones) {
            val boneLen = (bone.bone?.length ?: 0.5f).coerceAtLeast(0.1f)
            val model = computeWorldMatrix(bone, scene) * Mat4.scale(boneLen, boneLen, boneLen)
            val isSelected = bone.id == selectedNodeId
            GLES30.glUniformMatrix4fv(gizmoUModel, 1, false, model.m, 0)
            if (isSelected) {
                GLES30.glUniform4f(gizmoUColor, outlineRgb[0], outlineRgb[1], outlineRgb[2], 0.88f)
            } else {
                GLES30.glUniform4f(gizmoUColor, 0.78f, 0.86f, 0.96f, 0.54f)
            }
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, boneVertexCount)
        }
        GLES30.glBindVertexArray(0)

        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    private fun renderSelectedGizmo(scene: StudioScene, view: Mat4, proj: Mat4) {
        if (gizmoProgram == 0 || gizmoTool == GizmoTool.SELECT) return

        val selId = selectedNodeId ?: return
        val node = scene.findNode(selId) ?: return
        if (!node.visible) return
        val origin = computeWorldPosition(node, scene)
        val gizmoScale = computeGizmoWorldScale(origin)

        GLES30.glUseProgram(gizmoProgram)
        GLES30.glUniformMatrix4fv(gizmoUView, 1, false, view.m, 0)
        GLES30.glUniformMatrix4fv(gizmoUProj, 1, false, proj.m, 0)
        GLES30.glUniform1f(gizmoUPointSize, 1.0f)
        GLES30.glUniform1i(gizmoUIsPoint, 0)

        // Gizmos always render cleanly on top of scene geometry
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glLineWidth(5.5f)

        val baseTranslate = Mat4.translation(origin)
        val uniformScale = Mat4.scale(gizmoScale, gizmoScale, gizmoScale)

        // Axis orientations: default geometry is along +Y (or XZ ring for Y rotation)
        val rotX = Mat4.rotationZ((-PI / 2.0).toFloat())
        val rotY = Mat4.identity()
        val rotZ = Mat4.rotationX((PI / 2.0).toFloat())
        val axisRotations = arrayOf(rotX, rotY, rotZ)

        val axisColors = arrayOf(
            floatArrayOf(0.95f, 0.24f, 0.24f, 1.0f), // X Red
            floatArrayOf(0.24f, 0.88f, 0.34f, 1.0f), // Y Green
            floatArrayOf(0.24f, 0.54f, 0.98f, 1.0f)  // Z Blue
        )
        val highlightColor = floatArrayOf(1.0f, 0.92f, 0.24f, 1.0f)

        for (axis in 0..2) {
            val col = if (axis == activeGizmoAxis) highlightColor else axisColors[axis]
            GLES30.glUniform4f(gizmoUColor, col[0], col[1], col[2], col[3])

            val axisModel = baseTranslate * axisRotations[axis] * uniformScale
            GLES30.glUniformMatrix4fv(gizmoUModel, 1, false, axisModel.m, 0)

            when (gizmoTool) {
                GizmoTool.MOVE -> {
                    GLES30.glBindVertexArray(shaftVao)
                    GLES30.glDrawArrays(GLES30.GL_LINES, 0, 2)
                    GLES30.glBindVertexArray(coneVao)
                    GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, coneVertexCount)
                }
                GizmoTool.ROTATE -> {
                    GLES30.glBindVertexArray(ringVao)
                    GLES30.glDrawArrays(GLES30.GL_LINE_LOOP, 0, ringVertexCount)
                }
                GizmoTool.SCALE -> {
                    GLES30.glBindVertexArray(shaftVao)
                    GLES30.glDrawArrays(GLES30.GL_LINES, 0, 2)
                    GLES30.glBindVertexArray(cubeVao)
                    GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, cubeVertexCount)
                }
                GizmoTool.SELECT -> Unit
            }
        }

        GLES30.glBindVertexArray(0)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    // -------------------------------------------------------------------------
    // Real 3D Picking (Objects, Gizmo Axes, Sculpt Surface Hits)
    // -------------------------------------------------------------------------

    /**
     * Casts a 3D ray through screen coordinates ([x], [y]) and returns the closest
     * intersected visible node ID, or null if nothing was hit.
     */
    fun pickNodeAt(x: Float, y: Float): String? {
        val scene = sceneRef.get() ?: return null
        val worldRay = camera.screenToRay(x, y, viewportWidth, viewportHeight)

        var bestNodeId: String? = null
        var bestWorldDist = Float.MAX_VALUE

        for (node in scene.nodes) {
            if (!node.visible) continue
            val worldMat = computeWorldMatrix(node, scene)
            val invWorld = worldMat.inverse()

            val localOrigin = invWorld.transformPoint(worldRay.origin)
            val localDirRaw = invWorld.transformDir(worldRay.direction)
            val localDirLen = localDirRaw.length()
            if (localDirLen < 1e-6f) continue
            val localDir = localDirRaw / localDirLen
            val localRay = Ray(localOrigin, localDir)

            val mesh = node.mesh
            if (node.type == NodeType.MESH && mesh != null && mesh.vertices.size >= 9 && mesh.indices.size >= 3) {
                val localAabb = mesh.computeAABB()
                if (localAabb.intersectsRay(localRay) < 0f) continue

                val localT = NativeMeshEngine.raycastMesh(
                    localOrigin.toFloatArray(),
                    localDir.toFloatArray(),
                    mesh.vertices,
                    mesh.indices
                )
                if (localT >= 0f) {
                    val localHit = localRay.pointAt(localT)
                    val worldHit = worldMat.transformPoint(localHit)
                    val worldDist = worldRay.origin.distanceTo(worldHit)
                    if (worldDist < bestWorldDist) {
                        bestWorldDist = worldDist
                        bestNodeId = node.id
                    }
                }
            } else {
                // Non-mesh node (Bone, Light, Camera, Empty): test bounding sphere
                val nodePos = computeWorldPosition(node, scene)
                val radius = if (node.type == NodeType.BONE) (node.bone?.length ?: 0.5f) * 0.55f else 0.55f
                val hitDist = intersectRaySphere(worldRay, nodePos, radius.coerceAtLeast(0.3f))
                if (hitDist >= 0f && hitDist < bestWorldDist) {
                    bestWorldDist = hitDist
                    bestNodeId = node.id
                }
            }
        }
        return bestNodeId
    }

    /**
     * Tests whether screen coordinates ([x], [y]) hit the active 3D Transform Gizmo on the
     * currently selected node. Returns `0` for X, `1` for Y, `2` for Z, or `-1` for none.
     */
    fun pickGizmoAxisAt(x: Float, y: Float): Int {
        val scene = sceneRef.get() ?: return -1
        if (gizmoTool == GizmoTool.SELECT || interactionMode == InteractionMode.SCULPT) return -1

        val selId = selectedNodeId ?: return -1
        val node = scene.findNode(selId) ?: return -1
        if (!node.visible) return -1
        val origin = computeWorldPosition(node, scene)
        val scale = computeGizmoWorldScale(origin)
        val ray = camera.screenToRay(x, y, viewportWidth, viewportHeight)

        val axes = arrayOf(Vec3.UNIT_X, Vec3.UNIT_Y, Vec3.UNIT_Z)
        var bestAxis = -1
        var bestMetric = Float.MAX_VALUE

        if (gizmoTool == GizmoTool.ROTATE) {
            // ROTATE rings: intersect ray with each axis plane and measure radial distance to ring
            val ringRadius = scale
            val tolerance = scale * 0.24f
            for (i in 0..2) {
                val normal = axes[i]
                val denom = ray.direction.dot(normal)
                if (abs(denom) < 1e-4f) continue
                val t = (origin - ray.origin).dot(normal) / denom
                if (t < 0f) continue
                val hitPt = ray.pointAt(t)
                val radialDist = abs(hitPt.distanceTo(origin) - ringRadius)
                if (radialDist < tolerance && radialDist < bestMetric) {
                    bestMetric = radialDist
                    bestAxis = i
                }
            }
        } else {
            // MOVE / SCALE arrows: closest distance between camera ray and each axis segment [0, 1.28 * scale]
            val axisLength = scale * 1.28f
            val tolerance = scale * 0.22f
            for (i in 0..2) {
                val segEnd = origin + axes[i] * axisLength
                val dist = rayToSegmentDistance(ray, origin, segEnd)
                if (dist < tolerance && dist < bestMetric) {
                    bestMetric = dist
                    bestAxis = i
                }
            }
        }
        return bestAxis
    }

    /**
     * Casts a ray against a specific mesh node and returns the exact world-space surface
     * hit position for real-time sculpting, or null if the ray misses the mesh.
     */
    fun pickMeshHit(nodeId: String, x: Float, y: Float): Vec3? {
        val scene = sceneRef.get() ?: return null
        val node = scene.findNode(nodeId) ?: return null
        if (!node.visible) return null
        val mesh = node.mesh ?: return null
        if (mesh.vertices.size < 9 || mesh.indices.size < 3) return null

        val worldRay = camera.screenToRay(x, y, viewportWidth, viewportHeight)
        val worldMat = computeWorldMatrix(node, scene)
        val invWorld = worldMat.inverse()

        val localOrigin = invWorld.transformPoint(worldRay.origin)
        val localDirRaw = invWorld.transformDir(worldRay.direction)
        val localDirLen = localDirRaw.length()
        if (localDirLen < 1e-6f) return null
        val localDir = localDirRaw / localDirLen
        val localRay = Ray(localOrigin, localDir)

        val localAabb = mesh.computeAABB()
        if (localAabb.intersectsRay(localRay) < 0f) return null

        val localT = NativeMeshEngine.raycastMesh(
            localOrigin.toFloatArray(),
            localDir.toFloatArray(),
            mesh.vertices,
            mesh.indices
        )
        if (localT < 0f) return null

        val localHit = localRay.pointAt(localT)
        return worldMat.transformPoint(localHit)
    }

    /**
     * Converts a 2D screen drag delta ([dx], [dy]) into a calibrated, clamped signed
     * world-space scalar delta projected onto the specified gizmo axis (`0=X, 1=Y, 2=Z`).
     */
    fun computeAxisDragDelta(axis: Int, dx: Float, dy: Float): Float {
        if (axis !in 0..2 || viewportWidth <= 0 || viewportHeight <= 0) return 0f
        val scene = sceneRef.get() ?: return 0f
        val selId = selectedNodeId ?: return 0f
        val node = scene.findNode(selId) ?: return 0f
        val origin = computeWorldPosition(node, scene)

        val axisVec = when (axis) {
            0 -> Vec3.UNIT_X
            1 -> Vec3.UNIT_Y
            else -> Vec3.UNIT_Z
        }

        val aspect = viewportWidth.toFloat() / viewportHeight.toFloat()
        val vp = camera.getProjectionMatrix(aspect) * camera.getViewMatrix()
        val p0 = projectToScreen(origin, vp)
        val p1 = projectToScreen(origin + axisVec, vp)
        val sx = p1.x - p0.x
        val sy = p1.y - p0.y
        val lenSq = sx * sx + sy * sy
        if (lenSq < 1e-4f) return 0f

        val len = sqrt(lenSq)
        val projPixels = (dx * sx + dy * sy) / len
        val worldPerPixel = camera.distance * 0.0011f * gizmoSensitivity
        return (projPixels * worldPerPixel).coerceIn(-0.28f, 0.28f)
    }

    // -------------------------------------------------------------------------
    // Offscreen PNG Framebuffer Readback
    // -------------------------------------------------------------------------

    private fun captureFramebufferBitmap(): Bitmap? {
        val w = viewportWidth
        val h = viewportHeight
        if (w <= 0 || h <= 0) return null

        return try {
            val pixelBuffer = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
            GLES30.glFinish()
            GLES30.glPixelStorei(GLES30.GL_PACK_ALIGNMENT, 1)
            GLES30.glReadPixels(0, 0, w, h, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, pixelBuffer)

            val rawBytes = ByteArray(w * h * 4)
            pixelBuffer.rewind()
            pixelBuffer.get(rawBytes)

            // Flip vertically (OpenGL bottom-left origin -> Android top-left origin) and pack ARGB
            val argb = IntArray(w * h)
            for (y in 0 until h) {
                val srcRow = (h - 1 - y) * w * 4
                val dstRow = y * w
                for (x in 0 until w) {
                    val idx = srcRow + x * 4
                    val r = rawBytes[idx].toInt() and 0xFF
                    val g = rawBytes[idx + 1].toInt() and 0xFF
                    val b = rawBytes[idx + 2].toInt() and 0xFF
                    val a = rawBytes[idx + 3].toInt() and 0xFF
                    argb[dstRow + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
            Bitmap.createBitmap(argb, w, h, Bitmap.Config.ARGB_8888)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to capture viewport PNG bitmap", t)
            null
        }
    }

    // -------------------------------------------------------------------------
    // GPU Buffer Management & Static Geometry Generation
    // -------------------------------------------------------------------------

    private fun getOrUploadMesh(nodeId: String, mesh: MeshData): GpuMeshBuffers {
        val sig = computeMeshSignature(mesh)
        val existing = meshCache[nodeId]
        if (existing != null && existing.signature == sig) {
            return existing
        }

        val vao = existing?.vao ?: genVertexArray()
        val posVbo = existing?.posVbo ?: genBuffer()
        val normVbo = existing?.normVbo ?: genBuffer()
        val uvVbo = existing?.uvVbo ?: genBuffer()
        val ebo = existing?.ebo ?: genBuffer()
        val wireEbo = existing?.wireEbo ?: genBuffer()

        val vertexCount = mesh.vertices.size / 3
        val normals = if (mesh.normals.size == mesh.vertices.size) {
            mesh.normals
        } else {
            NativeMeshEngine.recomputeNormals(mesh.vertices, mesh.indices)
        }
        val uvs = if (mesh.uvs.size == vertexCount * 2) {
            mesh.uvs
        } else {
            FloatArray(vertexCount * 2)
        }

        val wireIndices = buildWireframeIndices(mesh.indices)

        GLES30.glBindVertexArray(vao)

        // Position attribute (location = 0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, posVbo)
        GLES30.glBufferData(
            GLES30.GL_ARRAY_BUFFER,
            mesh.vertices.size * FLOAT_BYTES,
            toFloatBuffer(mesh.vertices),
            GLES30.GL_DYNAMIC_DRAW
        )
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 0, 0)

        // Normal attribute (location = 1)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, normVbo)
        GLES30.glBufferData(
            GLES30.GL_ARRAY_BUFFER,
            normals.size * FLOAT_BYTES,
            toFloatBuffer(normals),
            GLES30.GL_DYNAMIC_DRAW
        )
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, 0, 0)

        // UV attribute (location = 2)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, uvVbo)
        GLES30.glBufferData(
            GLES30.GL_ARRAY_BUFFER,
            uvs.size * FLOAT_BYTES,
            toFloatBuffer(uvs),
            GLES30.GL_STATIC_DRAW
        )
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, 0, 0)

        // Wireframe line index buffer
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, wireEbo)
        GLES30.glBufferData(
            GLES30.GL_ELEMENT_ARRAY_BUFFER,
            wireIndices.size * INT_BYTES,
            toIntBuffer(wireIndices),
            GLES30.GL_STATIC_DRAW
        )

        // Triangle index buffer (left bound to VAO as default EBO)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ebo)
        GLES30.glBufferData(
            GLES30.GL_ELEMENT_ARRAY_BUFFER,
            mesh.indices.size * INT_BYTES,
            toIntBuffer(mesh.indices),
            GLES30.GL_STATIC_DRAW
        )

        GLES30.glBindVertexArray(0)

        val gpu = existing?.apply {
            indexCount = mesh.indices.size
            wireIndexCount = wireIndices.size
            this.vertexCount = vertexCount
            signature = sig
        } ?: GpuMeshBuffers(
            vao = vao,
            posVbo = posVbo,
            normVbo = normVbo,
            uvVbo = uvVbo,
            ebo = ebo,
            wireEbo = wireEbo,
            indexCount = mesh.indices.size,
            wireIndexCount = wireIndices.size,
            vertexCount = vertexCount,
            signature = sig
        )
        meshCache[nodeId] = gpu
        return gpu
    }

    private fun deleteGpuMesh(gpu: GpuMeshBuffers) {
        GLES30.glDeleteVertexArrays(1, intArrayOf(gpu.vao), 0)
        GLES30.glDeleteBuffers(
            5,
            intArrayOf(gpu.posVbo, gpu.normVbo, gpu.uvVbo, gpu.ebo, gpu.wireEbo),
            0
        )
    }

    private fun computeMeshSignature(mesh: MeshData): Int {
        var h = mesh.vertices.size * 31 + mesh.indices.size
        // Sample distributed vertices so sculpt/edit mutations trigger immediate GPU re-upload
        val step = max(1, mesh.vertices.size / 32)
        var i = 0
        while (i < mesh.vertices.size) {
            h = h * 31 + mesh.vertices[i].toBits()
            i += step
        }
        return h
    }

    private fun buildWireframeIndices(triIndices: IntArray): IntArray {
        val triCount = triIndices.size / 3
        val lines = IntArray(triCount * 6)
        var out = 0
        var i = 0
        while (i + 2 < triIndices.size) {
            val a = triIndices[i]
            val b = triIndices[i + 1]
            val c = triIndices[i + 2]
            lines[out++] = a; lines[out++] = b
            lines[out++] = b; lines[out++] = c
            lines[out++] = c; lines[out++] = a
            i += 3
        }
        return lines
    }

    private fun initGridGeometry() {
        val extent = 250f
        val quad = floatArrayOf(
            -extent, 0f, -extent,
             extent, 0f, -extent,
             extent, 0f,  extent,
            -extent, 0f, -extent,
             extent, 0f,  extent,
            -extent, 0f,  extent
        )
        val (vao, vbo) = uploadSimplePositionVao(quad)
        gridVao = vao
        gridVbo = vbo
    }

    private fun initGizmoGeometry() {
        // 1. Axis shaft along +Y from 0.0 to 1.0
        val shaft = floatArrayOf(0f, 0f, 0f, 0f, 1.0f, 0f)
        val (sVao, sVbo) = uploadSimplePositionVao(shaft)
        shaftVao = sVao
        shaftVbo = sVbo

        // 2. Cone arrowhead at y = 0.98..1.28 along +Y
        val coneSegments = 16
        val coneRadius = 0.085f
        val coneBaseY = 0.98f
        val coneTipY = 1.28f
        val coneVerts = FloatArray(coneSegments * 6 * 3)
        var cIdx = 0
        for (i in 0 until coneSegments) {
            val a0 = (2.0 * PI * i / coneSegments).toFloat()
            val a1 = (2.0 * PI * (i + 1) / coneSegments).toFloat()
            val x0 = cos(a0) * coneRadius
            val z0 = sin(a0) * coneRadius
            val x1 = cos(a1) * coneRadius
            val z1 = sin(a1) * coneRadius

            // Side triangle
            coneVerts[cIdx++] = 0f; coneVerts[cIdx++] = coneTipY; coneVerts[cIdx++] = 0f
            coneVerts[cIdx++] = x0; coneVerts[cIdx++] = coneBaseY; coneVerts[cIdx++] = z0
            coneVerts[cIdx++] = x1; coneVerts[cIdx++] = coneBaseY; coneVerts[cIdx++] = z1

            // Base cap triangle
            coneVerts[cIdx++] = 0f; coneVerts[cIdx++] = coneBaseY; coneVerts[cIdx++] = 0f
            coneVerts[cIdx++] = x1; coneVerts[cIdx++] = coneBaseY; coneVerts[cIdx++] = z1
            coneVerts[cIdx++] = x0; coneVerts[cIdx++] = coneBaseY; coneVerts[cIdx++] = z0
        }
        coneVertexCount = coneVerts.size / 3
        val (coVao, coVbo) = uploadSimplePositionVao(coneVerts)
        coneVao = coVao
        coneVbo = coVbo

        // 3. Scale handle cube centered at (0, 1.08, 0)
        val hs = 0.09f
        val cy = 1.08f
        val cubeVerts = buildBoxTriangles(-hs, cy - hs, -hs, hs, cy + hs, hs)
        cubeVertexCount = cubeVerts.size / 3
        val (cuVao, cuVbo) = uploadSimplePositionVao(cubeVerts)
        cubeVao = cuVao
        cubeVbo = cuVbo

        // 4. Rotation ring in XZ plane (radius 1.0)
        val ringSegments = 64
        val ringVerts = FloatArray(ringSegments * 3)
        for (i in 0 until ringSegments) {
            val a = (2.0 * PI * i / ringSegments).toFloat()
            ringVerts[i * 3] = cos(a)
            ringVerts[i * 3 + 1] = 0f
            ringVerts[i * 3 + 2] = sin(a)
        }
        ringVertexCount = ringSegments
        val (rVao, rVbo) = uploadSimplePositionVao(ringVerts)
        ringVao = rVao
        ringVbo = rVbo

        // 5. Octahedral bone pyramid along +Y (unit length 1.0, widest at y = 0.18)
        val w = 0.12f
        val midY = 0.18f
        val p0 = floatArrayOf(0f, 0f, 0f)
        val pTop = floatArrayOf(0f, 1.0f, 0f)
        val m0 = floatArrayOf(-w, midY, -w)
        val m1 = floatArrayOf(w, midY, -w)
        val m2 = floatArrayOf(w, midY, w)
        val m3 = floatArrayOf(-w, midY, w)
        val boneVerts = floatArrayOf(
            // Lower pyramid (base to mid)
            p0[0], p0[1], p0[2], m1[0], m1[1], m1[2], m0[0], m0[1], m0[2],
            p0[0], p0[1], p0[2], m2[0], m2[1], m2[2], m1[0], m1[1], m1[2],
            p0[0], p0[1], p0[2], m3[0], m3[1], m3[2], m2[0], m2[1], m2[2],
            p0[0], p0[1], p0[2], m0[0], m0[1], m0[2], m3[0], m3[1], m3[2],
            // Upper pyramid (mid to tip)
            pTop[0], pTop[1], pTop[2], m0[0], m0[1], m0[2], m1[0], m1[1], m1[2],
            pTop[0], pTop[1], pTop[2], m1[0], m1[1], m1[2], m2[0], m2[1], m2[2],
            pTop[0], pTop[1], pTop[2], m2[0], m2[1], m2[2], m3[0], m3[1], m3[2],
            pTop[0], pTop[1], pTop[2], m3[0], m3[1], m3[2], m0[0], m0[1], m0[2]
        )
        boneVertexCount = boneVerts.size / 3
        val (bVao, bVbo) = uploadSimplePositionVao(boneVerts)
        boneVao = bVao
        boneVbo = bVbo
    }

    private fun buildBoxTriangles(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float
    ): FloatArray = floatArrayOf(
        // Front (+Z)
        x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y0, z1, x1, y1, z1, x0, y1, z1,
        // Back (-Z)
        x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y0, z0, x0, y1, z0, x1, y1, z0,
        // Left (-X)
        x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y0, z0, x0, y1, z1, x0, y1, z0,
        // Right (+X)
        x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y0, z1, x1, y1, z0, x1, y1, z1,
        // Top (+Y)
        x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z1, x1, y1, z0, x0, y1, z0,
        // Bottom (-Y)
        x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z0, x1, y0, z1, x0, y0, z1
    )

    private fun uploadSimplePositionVao(vertices: FloatArray): Pair<Int, Int> {
        val vao = genVertexArray()
        val vbo = genBuffer()
        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(
            GLES30.GL_ARRAY_BUFFER,
            vertices.size * FLOAT_BYTES,
            toFloatBuffer(vertices),
            GLES30.GL_STATIC_DRAW
        )
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 0, 0)
        GLES30.glBindVertexArray(0)
        return vao to vbo
    }

    private fun cacheUniformLocations() {
        if (pbrProgram != 0) {
            pbrUModel = GLES30.glGetUniformLocation(pbrProgram, "uModel")
            pbrUView = GLES30.glGetUniformLocation(pbrProgram, "uView")
            pbrUProj = GLES30.glGetUniformLocation(pbrProgram, "uProj")
            pbrUNormalMatrix = GLES30.glGetUniformLocation(pbrProgram, "uNormalMatrix")
            pbrUCameraPos = GLES30.glGetUniformLocation(pbrProgram, "uCameraPos")
            pbrUBaseColor = GLES30.glGetUniformLocation(pbrProgram, "uBaseColor")
            pbrUMetallic = GLES30.glGetUniformLocation(pbrProgram, "uMetallic")
            pbrURoughness = GLES30.glGetUniformLocation(pbrProgram, "uRoughness")
            pbrUEmissionColor = GLES30.glGetUniformLocation(pbrProgram, "uEmissionColor")
            pbrUEmissionStrength = GLES30.glGetUniformLocation(pbrProgram, "uEmissionStrength")
            pbrUAlpha = GLES30.glGetUniformLocation(pbrProgram, "uAlpha")
            pbrUShadingMode = GLES30.glGetUniformLocation(pbrProgram, "uShadingMode")
            pbrUSelected = GLES30.glGetUniformLocation(pbrProgram, "uSelected")
            pbrUHasTexture = GLES30.glGetUniformLocation(pbrProgram, "uHasTexture")
            pbrUOutlineColor = GLES30.glGetUniformLocation(pbrProgram, "uOutlineColor")

            pbrULightCount = GLES30.glGetUniformLocation(pbrProgram, "uLightCount")
            for (i in 0 until MAX_LIGHTS) {
                pbrULightType[i] = GLES30.glGetUniformLocation(pbrProgram, "uLightType[$i]")
                pbrULightPos[i] = GLES30.glGetUniformLocation(pbrProgram, "uLightPos[$i]")
                pbrULightDir[i] = GLES30.glGetUniformLocation(pbrProgram, "uLightDir[$i]")
                pbrULightColor[i] = GLES30.glGetUniformLocation(pbrProgram, "uLightColor[$i]")
                pbrULightRange[i] = GLES30.glGetUniformLocation(pbrProgram, "uLightRange[$i]")
                pbrULightSpotCos[i] = GLES30.glGetUniformLocation(pbrProgram, "uLightSpotCos[$i]")
            }

            pbrUPostEnabled = GLES30.glGetUniformLocation(pbrProgram, "uPostEnabled")
            pbrUToneMapping = GLES30.glGetUniformLocation(pbrProgram, "uToneMapping")
            pbrUExposure = GLES30.glGetUniformLocation(pbrProgram, "uExposure")
            pbrUContrast = GLES30.glGetUniformLocation(pbrProgram, "uContrast")
            pbrUSaturation = GLES30.glGetUniformLocation(pbrProgram, "uSaturation")
            pbrUTemperature = GLES30.glGetUniformLocation(pbrProgram, "uTemperature")
            pbrUVignetteEnabled = GLES30.glGetUniformLocation(pbrProgram, "uVignetteEnabled")
            pbrUVignetteStrength = GLES30.glGetUniformLocation(pbrProgram, "uVignetteStrength")
            pbrUFogEnabled = GLES30.glGetUniformLocation(pbrProgram, "uFogEnabled")
            pbrUFogDensity = GLES30.glGetUniformLocation(pbrProgram, "uFogDensity")
            pbrUFogDistance = GLES30.glGetUniformLocation(pbrProgram, "uFogDistance")
            pbrUFogColor = GLES30.glGetUniformLocation(pbrProgram, "uFogColor")
            pbrUAmbientIntensity = GLES30.glGetUniformLocation(pbrProgram, "uAmbientIntensity")
            pbrUEnvSkyColor = GLES30.glGetUniformLocation(pbrProgram, "uEnvSkyColor")
            pbrUEnvGroundColor = GLES30.glGetUniformLocation(pbrProgram, "uEnvGroundColor")
            pbrUViewportSize = GLES30.glGetUniformLocation(pbrProgram, "uViewportSize")
        }
        if (outlineProgram != 0) {
            outlineUModel = GLES30.glGetUniformLocation(outlineProgram, "uModel")
            outlineUView = GLES30.glGetUniformLocation(outlineProgram, "uView")
            outlineUProj = GLES30.glGetUniformLocation(outlineProgram, "uProj")
            outlineUNormalMatrix = GLES30.glGetUniformLocation(outlineProgram, "uNormalMatrix")
            outlineUCameraPos = GLES30.glGetUniformLocation(outlineProgram, "uCameraPos")
            outlineUThickness = GLES30.glGetUniformLocation(outlineProgram, "uOutlineThickness")
            outlineUColor = GLES30.glGetUniformLocation(outlineProgram, "uOutlineColor")
        }
        if (gridProgram != 0) {
            gridUView = GLES30.glGetUniformLocation(gridProgram, "uView")
            gridUProj = GLES30.glGetUniformLocation(gridProgram, "uProj")
            gridUCameraPos = GLES30.glGetUniformLocation(gridProgram, "uCameraPos")
            gridUGridScale = GLES30.glGetUniformLocation(gridProgram, "uGridScale")
            gridUFadeDistance = GLES30.glGetUniformLocation(gridProgram, "uFadeDistance")
        }
        if (gizmoProgram != 0) {
            gizmoUModel = GLES30.glGetUniformLocation(gizmoProgram, "uModel")
            gizmoUView = GLES30.glGetUniformLocation(gizmoProgram, "uView")
            gizmoUProj = GLES30.glGetUniformLocation(gizmoProgram, "uProj")
            gizmoUColor = GLES30.glGetUniformLocation(gizmoProgram, "uColor")
            gizmoUPointSize = GLES30.glGetUniformLocation(gizmoProgram, "uPointSize")
            gizmoUIsPoint = GLES30.glGetUniformLocation(gizmoProgram, "uIsPoint")
        }
    }

    // -------------------------------------------------------------------------
    // Math & Hierarchy Helpers
    // -------------------------------------------------------------------------

    private fun computeWorldMatrix(node: SceneNode, scene: StudioScene): Mat4 {
        val chain = ArrayList<SceneNode>()
        val visited = HashSet<String>()
        var current: SceneNode? = node
        while (current != null && visited.add(current.id)) {
            chain.add(current)
            val pid = current.parentId
            current = if (pid != null) scene.findNode(pid) else null
        }
        if (chain.isEmpty()) return Mat4.identity()
        var world = localTransformMatrix(chain.last())
        for (i in chain.size - 2 downTo 0) {
            world = world * localTransformMatrix(chain[i])
        }
        return world
    }

    private fun computeWorldPosition(node: SceneNode, scene: StudioScene): Vec3 {
        val m = computeWorldMatrix(node, scene).m
        return Vec3(m[12], m[13], m[14])
    }

    private fun localTransformMatrix(node: SceneNode): Mat4 {
        val t = node.transform
        val q = Quat.fromEulerDegrees(t.rotationDeg.x, t.rotationDeg.y, t.rotationDeg.z)
        return Mat4.fromTRS(t.position, q, t.scale)
    }

    private fun computeNormalMatrix3(model: Mat4): FloatArray {
        val invT = model.inverse().transpose().m
        return floatArrayOf(
            invT[0], invT[1], invT[2],
            invT[4], invT[5], invT[6],
            invT[8], invT[9], invT[10]
        )
    }

    internal fun computeGizmoWorldScale(origin: Vec3): Float {
        val dist = camera.getEyePosition().distanceTo(origin)
        return (dist * 0.16f).coerceIn(0.45f, 18.0f)
    }

    private fun projectToScreen(worldPos: Vec3, vp: Mat4): Vec3 {
        val clip = vp * Vec4(worldPos.x, worldPos.y, worldPos.z, 1f)
        val invW = if (abs(clip.w) > 1e-6f) 1f / clip.w else 1f
        val ndcX = clip.x * invW
        val ndcY = clip.y * invW
        val sx = (ndcX + 1f) * 0.5f * viewportWidth
        val sy = (1f - ndcY) * 0.5f * viewportHeight
        return Vec3(sx, sy, clip.z * invW)
    }

    private fun intersectRaySphere(ray: Ray, center: Vec3, radius: Float): Float {
        val oc = ray.origin - center
        val b = oc.dot(ray.direction)
        val c = oc.dot(oc) - radius * radius
        val disc = b * b - c
        if (disc < 0f) return -1f
        val t = -b - sqrt(disc)
        return if (t >= 0f) t else -1f
    }

    private fun rayToSegmentDistance(ray: Ray, segStart: Vec3, segEnd: Vec3): Float {
        val u = ray.direction
        val v = segEnd - segStart
        val w = ray.origin - segStart
        val a = u.dot(u)
        val b = u.dot(v)
        val c = v.dot(v)
        val d = u.dot(w)
        val e = v.dot(w)
        val denom = a * c - b * b

        var sc: Float
        var tc: Float
        if (denom < 1e-6f) {
            sc = 0f
            tc = if (c > 1e-6f) (e / c).coerceIn(0f, 1f) else 0f
        } else {
            sc = (b * e - c * d) / denom
            tc = (a * e - b * d) / denom
            if (sc < 0f) {
                sc = 0f
                tc = if (c > 1e-6f) (e / c).coerceIn(0f, 1f) else 0f
            }
            if (tc < 0f) {
                tc = 0f
                sc = max(0f, -d / max(a, 1e-6f))
            } else if (tc > 1f) {
                tc = 1f
                sc = max(0f, (b - d) / max(a, 1e-6f))
            }
        }
        val closestOnRay = ray.origin + u * sc
        val closestOnSeg = segStart + v * tc
        return closestOnRay.distanceTo(closestOnSeg)
    }

    private fun hexColorToRgb(argb: Long): FloatArray {
        val r = ((argb shr 16) and 0xFFL) / 255f
        val g = ((argb shr 8) and 0xFFL) / 255f
        val b = (argb and 0xFFL) / 255f
        return floatArrayOf(r, g, b)
    }

    // -------------------------------------------------------------------------
    // Enum Mappers & GL Utilities
    // -------------------------------------------------------------------------

    private fun shadingModeToInt(mode: ShadingMode): Int = when (mode) {
        ShadingMode.SOLID -> 0
        ShadingMode.WIREFRAME -> 1
        ShadingMode.PBR -> 2
        ShadingMode.MATCAP -> 3
        ShadingMode.XRAY -> 4
    }

    private fun isEditMode(mode: InteractionMode): Boolean =
        mode == InteractionMode.EDIT_VERTEX ||
            mode == InteractionMode.EDIT_EDGE ||
            mode == InteractionMode.EDIT_FACE

    private fun updateFpsCounter() {
        frameCount++
        val now = System.nanoTime()
        if (lastFpsTimestampNs == 0L) {
            lastFpsTimestampNs = now
            return
        }
        val elapsedNs = now - lastFpsTimestampNs
        if (elapsedNs >= FPS_REPORT_INTERVAL_NS) {
            val fps = ((frameCount * 1_000_000_000L) / elapsedNs).toInt().coerceAtLeast(1)
            onFpsUpdate?.invoke(fps)
            frameCount = 0
            lastFpsTimestampNs = now
        }
    }

    private fun genVertexArray(): Int {
        val arr = IntArray(1)
        GLES30.glGenVertexArrays(1, arr, 0)
        return arr[0]
    }

    private fun genBuffer(): Int {
        val arr = IntArray(1)
        GLES30.glGenBuffers(1, arr, 0)
        return arr[0]
    }

    private fun toFloatBuffer(data: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(data.size * FLOAT_BYTES)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(data)
                position(0)
            }

    private fun toIntBuffer(data: IntArray): IntBuffer =
        ByteBuffer.allocateDirect(data.size * INT_BYTES)
            .order(ByteOrder.nativeOrder())
            .asIntBuffer()
            .apply {
                put(data)
                position(0)
            }
}
