package com.logosforgestudios.romodel.engine.io

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.StatFs
import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.mesh.PrimitiveGenerator
import com.logosforgestudios.romodel.engine.scene.AnimationClip
import com.logosforgestudios.romodel.engine.scene.AnimationTrack
import com.logosforgestudios.romodel.engine.scene.BoneData
import com.logosforgestudios.romodel.engine.scene.EasingType
import com.logosforgestudios.romodel.engine.scene.Keyframe
import com.logosforgestudios.romodel.engine.scene.LightData
import com.logosforgestudios.romodel.engine.scene.LightKind
import com.logosforgestudios.romodel.engine.scene.MaterialAlphaMode
import com.logosforgestudios.romodel.engine.scene.MaterialData
import com.logosforgestudios.romodel.engine.scene.MeshData
import com.logosforgestudios.romodel.engine.scene.NodeType
import com.logosforgestudios.romodel.engine.scene.ProjectMetadata
import com.logosforgestudios.romodel.engine.scene.SceneNode
import com.logosforgestudios.romodel.engine.scene.ShadingMode
import com.logosforgestudios.romodel.engine.scene.StudioScene
import com.logosforgestudios.romodel.engine.scene.StudioSettings
import com.logosforgestudios.romodel.engine.scene.ThemePreset
import com.logosforgestudios.romodel.engine.scene.Transform
import android.util.JsonReader
import kotlin.math.abs
import android.util.JsonToken
import com.logosforgestudios.romodel.engine.scene.EnvironmentPreset
import com.logosforgestudios.romodel.engine.scene.FilamentAoType
import com.logosforgestudios.romodel.engine.scene.FilamentBloomBlendMode
import com.logosforgestudios.romodel.engine.scene.FilamentQuality
import com.logosforgestudios.romodel.engine.scene.FilamentShadowType
import com.logosforgestudios.romodel.engine.scene.PostProcessSettings
import com.logosforgestudios.romodel.engine.scene.ToneMappingMode
import com.logosforgestudios.romodel.engine.scene.UnitSystem
import com.logosforgestudios.romodel.engine.scene.VertexWeight
import com.logosforgestudios.romodel.engine.scene.VfxEmitterRecord
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID


data class HardwareReport(
    val abiList: String,
    val primaryAbi: String,
    val cpuCores: Int,
    val totalRamMb: Long,
    val freeStorageMb: Long,
    val glRenderer: String,
    val glVersion: String,
    val nativeEngineOk: Boolean
)


sealed class ProjectLoadResult {
    data class Success(val scene: StudioScene) : ProjectLoadResult()
    object NotFound : ProjectLoadResult()
    data class Corrupt(val fileName: String, val message: String) : ProjectLoadResult()
}

object ProjectStorage {

    private const val WORKSPACE_DIR_NAME = "romodel_workspace"
    private const val PROJECTS_DIR_NAME = "projects"
    private const val ASSETS_DIR_NAME = "assets"
    private const val TEXTURES_DIR_NAME = "textures"
    private const val EXPORTS_DIR_NAME = "exports"
    private const val AUTOSAVE_DIR_NAME = "autosave"
    private const val MANIFEST_FILE_NAME = "workspace_manifest.json"
    private const val PROJECT_EXT = ".romodel"
    private const val PREFS_NAME = "romodel_studio_settings"
    private const val CURRENT_SCHEMA_VERSION = 2
    private const val MR_SCALAR_MIGRATION_SCHEMA_VERSION = 2
    private const val SCENE_FORMAT = "romodel_scene"
    private const val LEGACY_SCENE_FORMAT = "rublend_scene"

    fun workspaceRoot(context: Context): File = File(context.filesDir, WORKSPACE_DIR_NAME)

    fun projectsDir(context: Context): File = File(workspaceRoot(context), PROJECTS_DIR_NAME)

    fun texturesDir(context: Context): File =
        File(File(workspaceRoot(context), ASSETS_DIR_NAME), TEXTURES_DIR_NAME)

    fun exportsDir(context: Context): File = File(workspaceRoot(context), EXPORTS_DIR_NAME)

    fun autosaveDir(context: Context): File = File(workspaceRoot(context), AUTOSAVE_DIR_NAME)

    fun projectFile(context: Context, projectId: String): File {
        val safeId = sanitizeId(projectId)
        return File(projectsDir(context), "$safeId$PROJECT_EXT")
    }

    fun resolveProjectFile(context: Context, projectId: String): File? {
        val safeId = sanitizeId(projectId)
        val primary = File(projectsDir(context), "$safeId$PROJECT_EXT")
        if (primary.exists() && primary.isFile) return primary
        val legacy = File(projectsDir(context), "$safeId.rublend")
        if (legacy.exists() && legacy.isFile) return legacy
        return null
    }


    fun inspectHardware(
        context: Context,
        glRenderer: String,
        glVersion: String,
        nativeOk: Boolean
    ): HardwareReport {
        val abis = Build.SUPPORTED_ABIS ?: emptyArray()
        val abiList = if (abis.isNotEmpty()) abis.joinToString(", ") else "unknown"
        val primaryAbi = abis.firstOrNull() ?: "unknown"
        val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)
        val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(0L)

        val statFs = StatFs(context.filesDir.absolutePath)
        val freeStorageMb = (statFs.availableBytes / (1024L * 1024L)).coerceAtLeast(0L)

        return HardwareReport(
            abiList = abiList,
            primaryAbi = primaryAbi,
            cpuCores = cpuCores,
            totalRamMb = totalRamMb,
            freeStorageMb = freeStorageMb,
            glRenderer = glRenderer,
            glVersion = glVersion,
            nativeEngineOk = nativeOk
        )
    }


    fun initializeWorkspace(context: Context): Boolean {
        val dirs = listOf(
            workspaceRoot(context),
            projectsDir(context),
            texturesDir(context),
            exportsDir(context),
            autosaveDir(context)
        )
        for (dir in dirs) {
            if (!dir.exists() && !dir.mkdirs()) {
                return false
            }
        }

        val manifestFile = File(workspaceRoot(context), MANIFEST_FILE_NAME)
        if (!manifestFile.exists()) {
            val manifest = JSONObject().apply {
                put("engine", "RoModel")
                put("schemaVersion", CURRENT_SCHEMA_VERSION)
                put("createdAtEpochMs", System.currentTimeMillis())
                put("projectsDir", PROJECTS_DIR_NAME)
                put("texturesDir", "$ASSETS_DIR_NAME/$TEXTURES_DIR_NAME")
                put("exportsDir", EXPORTS_DIR_NAME)
                put("autosaveDir", AUTOSAVE_DIR_NAME)
            }
            writeTextAtomically(manifestFile, manifest.toString(2))
        }

        val existingProjects = projectsDir(context).listFiles { file ->
            file.isFile && (file.name.endsWith(PROJECT_EXT) || file.name.endsWith(".rublend"))
        }
        if (existingProjects.isNullOrEmpty()) {
            val settings = loadSettings(context)
            createProjectFromTemplate(
                context = context,
                name = "RoModel Studio Stage",
                template = "Studio Turntable",
                unitSystem = settings.unitSystem
            )
        }

        return dirs.all { it.exists() && it.isDirectory && it.canWrite() }
    }

    fun loadSettings(context: Context): StudioSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val defaults = StudioSettings()
        return StudioSettings(
            unitSystem = parseEnum(prefs.getString("unitSystem", null), defaults.unitSystem),
            themePreset = parseEnum(prefs.getString("themePreset", null), defaults.themePreset),
            shadingMode = parseEnum(prefs.getString("shadingMode", null), defaults.shadingMode),
            showGrid = prefs.getBoolean("showGrid", defaults.showGrid),
            showAxes = prefs.getBoolean("showAxes", defaults.showAxes),
            showWireframeOverlay = prefs.getBoolean("showWireframeOverlay", defaults.showWireframeOverlay),
            snapToGrid = prefs.getBoolean("snapToGrid", defaults.snapToGrid),
            gridStep = prefs.getFloat("gridStep", defaults.gridStep),
            angleSnapDeg = prefs.getFloat("angleSnapDeg", defaults.angleSnapDeg),
            autosaveIntervalSec = prefs.getInt("autosaveIntervalSec", defaults.autosaveIntervalSec),
            undoHistoryLimit = prefs.getInt("undoHistoryLimit", defaults.undoHistoryLimit),
            setupComplete = prefs.getBoolean("setupComplete", defaults.setupComplete),
            renderEngine = parseEnum(prefs.getString("renderEngine", null), defaults.renderEngine),
            targetFps = prefs.getInt("targetFps", defaults.targetFps),
            gizmoSensitivity = prefs.getFloat("gizmoSensitivity", defaults.gizmoSensitivity),
            orbitSensitivity = prefs.getFloat("orbitSensitivity", defaults.orbitSensitivity),
            outlineColorHex = prefs.getLong("outlineColorHex", defaults.outlineColorHex),
            outlineThickness = prefs.getFloat("outlineThickness", defaults.outlineThickness),
            showStatsOverlay = prefs.getBoolean("showStatsOverlay", defaults.showStatsOverlay),
            renderScale = prefs.getFloat("renderScale", defaults.renderScale),
            shadowMapSize = prefs.getInt("shadowMapSize", defaults.shadowMapSize),
            hdrQuality = parseEnum(prefs.getString("hdrQuality", null), defaults.hdrQuality),
            shadowType = parseEnum(prefs.getString("shadowType", null), defaults.shadowType),
            msaaSamples = prefs.getInt("msaaSamples", defaults.msaaSamples),
            taaEnabled = prefs.getBoolean("taaEnabled", defaults.taaEnabled),
            fxaaEnabled = prefs.getBoolean("fxaaEnabled", defaults.fxaaEnabled),
            ditheringEnabled = prefs.getBoolean("ditheringEnabled", defaults.ditheringEnabled),
            aoQuality = parseEnum(prefs.getString("aoQuality", null), defaults.aoQuality),
            ssrEnabled = prefs.getBoolean("ssrEnabled", defaults.ssrEnabled),
            guardBandEnabled = prefs.getBoolean("guardBandEnabled", defaults.guardBandEnabled),
            frustumCullingEnabled = prefs.getBoolean("frustumCullingEnabled", defaults.frustumCullingEnabled)
        )
    }

    fun saveSettings(context: Context, settings: StudioSettings) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("unitSystem", settings.unitSystem.name)
            .putString("themePreset", settings.themePreset.name)
            .putString("shadingMode", settings.shadingMode.name)
            .putBoolean("showGrid", settings.showGrid)
            .putBoolean("showAxes", settings.showAxes)
            .putBoolean("showWireframeOverlay", settings.showWireframeOverlay)
            .putBoolean("snapToGrid", settings.snapToGrid)
            .putFloat("gridStep", settings.gridStep)
            .putFloat("angleSnapDeg", settings.angleSnapDeg)
            .putInt("autosaveIntervalSec", settings.autosaveIntervalSec)
            .putInt("undoHistoryLimit", settings.undoHistoryLimit)
            .putBoolean("setupComplete", settings.setupComplete)
            .putString("renderEngine", settings.renderEngine.name)
            .putInt("targetFps", settings.targetFps)
            .putFloat("gizmoSensitivity", settings.gizmoSensitivity)
            .putFloat("orbitSensitivity", settings.orbitSensitivity)
            .putLong("outlineColorHex", settings.outlineColorHex)
            .putFloat("outlineThickness", settings.outlineThickness)
            .putBoolean("showStatsOverlay", settings.showStatsOverlay)
            .putFloat("renderScale", settings.renderScale)
            .putInt("shadowMapSize", settings.shadowMapSize)
            .putString("hdrQuality", settings.hdrQuality.name)
            .putString("shadowType", settings.shadowType.name)
            .putInt("msaaSamples", settings.msaaSamples)
            .putBoolean("taaEnabled", settings.taaEnabled)
            .putBoolean("fxaaEnabled", settings.fxaaEnabled)
            .putBoolean("ditheringEnabled", settings.ditheringEnabled)
            .putString("aoQuality", settings.aoQuality.name)
            .putBoolean("ssrEnabled", settings.ssrEnabled)
            .putBoolean("guardBandEnabled", settings.guardBandEnabled)
            .putBoolean("frustumCullingEnabled", settings.frustumCullingEnabled)
            .apply()
    }

    fun listProjects(context: Context): List<ProjectMetadata> {
        val dir = projectsDir(context)
        if (!dir.exists() || !dir.isDirectory) return emptyList()

        val files = dir.listFiles { file ->
            file.isFile && (file.name.endsWith(PROJECT_EXT) || file.name.endsWith(".rublend"))
        } ?: return emptyList()

        val result = ArrayList<ProjectMetadata>(files.size)
        for (file in files) {
            val meta = readMetadataStreaming(file, fallbackId = file.nameWithoutExtension)
            if (meta != null) {
                result.add(meta)
            }
        }
        result.sortByDescending { it.modifiedAtEpochMs }
        return result
    }

    private fun readMetadataStreaming(file: File, fallbackId: String): ProjectMetadata? {
        return try {
            FileInputStream(file).use { fis ->
                JsonReader(BufferedReader(InputStreamReader(fis, Charsets.UTF_8))).use { reader ->
                    if (reader.peek() != JsonToken.BEGIN_OBJECT) return null
                    reader.beginObject()
                    while (reader.hasNext()) {
                        val key = reader.nextName()
                        if (key == "metadata" && reader.peek() == JsonToken.BEGIN_OBJECT) {
                            val now = System.currentTimeMillis()
                            var id = fallbackId
                            var name = "Untitled Scene"
                            var author = ""
                            var created = now
                            var modified = now
                            var schema = CURRENT_SCHEMA_VERSION
                            var unit = UnitSystem.METERS
                            var objCount = 0
                            reader.beginObject()
                            while (reader.hasNext()) {
                                when (reader.nextName()) {
                                    "id" -> id = reader.nextString().ifBlank { fallbackId }
                                    "name" -> name = reader.nextString()
                                    "author" -> author = reader.nextString()
                                    "createdAtEpochMs" -> created = reader.nextLong()
                                    "modifiedAtEpochMs" -> modified = reader.nextLong()
                                    "schemaVersion" -> schema = reader.nextInt()
                                    "unitSystem" -> unit = parseEnum(reader.nextString(), UnitSystem.METERS)
                                    "objectCount" -> objCount = reader.nextInt()
                                    else -> reader.skipValue()
                                }
                            }
                            reader.endObject()
                            return ProjectMetadata(
                                id = id,
                                name = name,
                                author = author,
                                createdAtEpochMs = created,
                                modifiedAtEpochMs = modified,
                                schemaVersion = schema,
                                unitSystem = unit,
                                objectCount = objCount
                            )
                        } else {
                            reader.skipValue()
                        }
                    }
                    reader.endObject()
                    null
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun saveProject(context: Context, scene: StudioScene): ProjectMetadata {
        val dir = projectsDir(context)
        if (!dir.exists()) dir.mkdirs()

        val now = System.currentTimeMillis()
        val updatedMeta = scene.metadata.copy(
            id = sanitizeId(scene.metadata.id.ifBlank { UUID.randomUUID().toString() }),
            modifiedAtEpochMs = now,
            objectCount = scene.nodes.size,
            schemaVersion = CURRENT_SCHEMA_VERSION
        )
        val sceneToWrite = scene.copy(metadata = updatedMeta)
        val json = serializeScene(sceneToWrite)
        val target = projectFile(context, updatedMeta.id)
        writeTextAtomically(target, json.toString())
        return updatedMeta
    }

    fun saveAutosave(context: Context, scene: StudioScene): File {
        val dir = autosaveDir(context)
        if (!dir.exists()) dir.mkdirs()
        val safeId = sanitizeId(scene.metadata.id.ifBlank { "autosave" })
        val target = File(dir, "${safeId}_autosave$PROJECT_EXT")
        writeTextAtomically(target, serializeScene(scene).toString())
        return target
    }

    fun loadProjectDetailed(context: Context, projectId: String): ProjectLoadResult {
        val file = resolveProjectFile(context, projectId) ?: return ProjectLoadResult.NotFound
        return loadProjectFromFile(file, fallbackId = sanitizeId(projectId))
    }

    fun loadProjectFromFile(file: File, fallbackId: String): ProjectLoadResult {
        if (!file.exists() || !file.isFile) return ProjectLoadResult.NotFound
        return try {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            ProjectLoadResult.Success(deserializeScene(root, fallbackId = fallbackId))
        } catch (t: Throwable) {
            ProjectLoadResult.Corrupt(file.name, t.message ?: t.javaClass.simpleName)
        }
    }

    fun loadProject(context: Context, projectId: String): StudioScene? {
        return (loadProjectDetailed(context, projectId) as? ProjectLoadResult.Success)?.scene
    }

    fun serializeSceneToJson(scene: StudioScene): String = serializeScene(scene).toString()

    fun deserializeSceneFromJson(json: String, fallbackId: String): StudioScene =
        deserializeScene(JSONObject(json), fallbackId = fallbackId)

    fun createProjectFromTemplate(
        context: Context,
        name: String,
        template: String,
        unitSystem: UnitSystem
    ): StudioScene {
        val now = System.currentTimeMillis()
        val projectId = UUID.randomUUID().toString()
        val cleanName = name.trim().ifEmpty { "Untitled Scene" }
        val metadata = ProjectMetadata(
            id = projectId,
            name = cleanName,
            author = "RoModel Artist",
            createdAtEpochMs = now,
            modifiedAtEpochMs = now,
            schemaVersion = CURRENT_SCHEMA_VERSION,
            unitSystem = unitSystem
        )

        val scene = when (template.trim().lowercase()) {
            "blank" -> buildBlankTemplate(metadata)
            "r6 character stage" -> buildR6CharacterStageTemplate(metadata)
            "low-poly terrain" -> buildLowPolyTerrainTemplate(metadata)
            else -> buildStudioTurntableTemplate(metadata)
        }

        val savedMeta = saveProject(context, scene)
        return scene.copy(metadata = savedMeta)
    }

    fun deleteProject(context: Context, projectId: String): Boolean {
        val safeId = sanitizeId(projectId)
        val primary = File(projectsDir(context), "$safeId$PROJECT_EXT")
        val legacy = File(projectsDir(context), "$safeId.rublend")
        val autosave = File(autosaveDir(context), "${safeId}_autosave$PROJECT_EXT")
        var ok = true
        if (primary.exists() && !primary.delete()) ok = false
        if (legacy.exists() && !legacy.delete()) ok = false
        if (autosave.exists()) autosave.delete()
        return ok
    }

    fun duplicateProject(context: Context, projectId: String): ProjectMetadata? {
        val original = loadProject(context, projectId) ?: return null
        val now = System.currentTimeMillis()
        val copyId = UUID.randomUUID().toString()
        val copyName = "${original.metadata.name} (Copy)"
        val duplicated = original.deepCopy().copy(
            metadata = original.metadata.copy(
                id = copyId,
                name = copyName,
                createdAtEpochMs = now,
                modifiedAtEpochMs = now
            )
        )
        return saveProject(context, duplicated)
    }


    private fun buildBlankTemplate(metadata: ProjectMetadata): StudioScene {
        val keyLight = SceneNode(
            id = UUID.randomUUID().toString(),
            name = "Key Sun",
            type = NodeType.LIGHT,
            transform = Transform(
                position = Vec3(4.0f, 6.0f, 4.0f),
                rotationDeg = Vec3(-45.0f, 35.0f, 0.0f)
            ),
            light = LightData(
                kind = LightKind.DIRECTIONAL,
                color = floatArrayOf(1.0f, 0.98f, 0.94f),
                intensity = 1.8f,
                castShadows = true
            )
        )
        val camera = SceneNode(
            id = UUID.randomUUID().toString(),
            name = "Main Camera",
            type = NodeType.CAMERA,
            transform = Transform(
                position = Vec3(3.6f, 2.6f, 4.4f),
                rotationDeg = Vec3(-22.0f, 38.0f, 0.0f)
            )
        )
        return StudioScene(
            metadata = metadata,
            nodes = listOf(keyLight, camera),
            ambientColor = floatArrayOf(0.20f, 0.22f, 0.26f),
            backgroundColor = floatArrayOf(0.11f, 0.12f, 0.15f)
        )
    }

    private fun buildStudioTurntableTemplate(metadata: ProjectMetadata): StudioScene {
        val stageId = UUID.randomUUID().toString()
        val pedestalId = UUID.randomUUID().toString()
        val heroTorusId = UUID.randomUUID().toString()
        val heroCoreId = UUID.randomUUID().toString()

        val floor = SceneNode(
            id = stageId,
            name = "Studio Floor",
            type = NodeType.MESH,
            transform = Transform(position = Vec3(0f, 0f, 0f)),
            mesh = PrimitiveGenerator.createPlane(width = 16f, depth = 16f, subdivisionsX = 4, subdivisionsZ = 4),
            material = MaterialData(
                name = "MatteBackdrop",
                baseColor = floatArrayOf(0.16f, 0.18f, 0.22f, 1.0f),
                metallic = 0.0f,
                roughness = 0.85f
            )
        )

        val pedestal = SceneNode(
            id = pedestalId,
            name = "Turntable Base",
            type = NodeType.MESH,
            transform = Transform(position = Vec3(0f, 0.12f, 0f)),
            mesh = PrimitiveGenerator.createCylinder(radius = 1.6f, height = 0.24f, segments = 36, capped = true),
            material = MaterialData(
                name = "BrushedAlloy",
                baseColor = floatArrayOf(0.28f, 0.31f, 0.37f, 1.0f),
                metallic = 0.72f,
                roughness = 0.32f
            )
        )

        val heroTorus = SceneNode(
            id = heroTorusId,
            name = "Showcase Torus",
            type = NodeType.MESH,
            parentId = pedestalId,
            transform = Transform(
                position = Vec3(0f, 0.95f, 0f),
                rotationDeg = Vec3(24f, 0f, 0f)
            ),
            mesh = PrimitiveGenerator.createTorus(
                majorRadius = 0.72f,
                minorRadius = 0.22f,
                majorSegments = 36,
                minorSegments = 18
            ),
            material = MaterialData(
                name = "AnodizedCobalt",
                baseColor = floatArrayOf(0.22f, 0.56f, 0.96f, 1.0f),
                metallic = 0.65f,
                roughness = 0.24f
            )
        )

        val heroCore = SceneNode(
            id = heroCoreId,
            name = "Core Orb",
            type = NodeType.MESH,
            parentId = pedestalId,
            transform = Transform(position = Vec3(0f, 0.95f, 0f)),
            mesh = PrimitiveGenerator.createUVSphere(radius = 0.32f, segments = 28, rings = 18),
            material = MaterialData(
                name = "WarmAmberGlow",
                baseColor = floatArrayOf(0.98f, 0.68f, 0.22f, 1.0f),
                metallic = 0.2f,
                roughness = 0.22f,
                emissiveColor = floatArrayOf(0.95f, 0.55f, 0.15f),
                emissiveStrength = 0.45f
            )
        )

        val keyLight = SceneNode(
            id = UUID.randomUUID().toString(),
            name = "Key Light",
            type = NodeType.LIGHT,
            transform = Transform(
                position = Vec3(4.5f, 6.0f, 4.5f),
                rotationDeg = Vec3(-45f, 45f, 0f)
            ),
            light = LightData(
                kind = LightKind.DIRECTIONAL,
                color = floatArrayOf(1.0f, 0.97f, 0.92f),
                intensity = 1.85f,
                castShadows = true
            )
        )

        val fillLight = SceneNode(
            id = UUID.randomUUID().toString(),
            name = "Cool Fill Light",
            type = NodeType.LIGHT,
            transform = Transform(position = Vec3(-4.0f, 3.0f, 3.0f)),
            light = LightData(
                kind = LightKind.POINT,
                color = floatArrayOf(0.55f, 0.76f, 1.0f),
                intensity = 1.15f,
                range = 16.0f,
                castShadows = false
            )
        )

        val rimLight = SceneNode(
            id = UUID.randomUUID().toString(),
            name = "Rim Spot",
            type = NodeType.LIGHT,
            transform = Transform(
                position = Vec3(0.0f, 4.5f, -5.0f),
                rotationDeg = Vec3(-35f, 180f, 0f)
            ),
            light = LightData(
                kind = LightKind.SPOT,
                color = floatArrayOf(1.0f, 0.88f, 0.72f),
                intensity = 1.4f,
                range = 18.0f,
                spotInnerAngleDeg = 22f,
                spotOuterAngleDeg = 42f,
                castShadows = true
            )
        )

        val camera = SceneNode(
            id = UUID.randomUUID().toString(),
            name = "Studio Camera",
            type = NodeType.CAMERA,
            transform = Transform(
                position = Vec3(3.6f, 2.3f, 4.2f),
                rotationDeg = Vec3(-20f, 40f, 0f)
            )
        )

        val clipId = UUID.randomUUID().toString()
        val turntableClip = AnimationClip(
            id = clipId,
            name = "Turntable_360",
            durationSec = 4.0f,
            fps = 30,
            loop = true,
            tracks = listOf(
                AnimationTrack(
                    nodeId = pedestalId,
                    property = "rotation",
                    keyframes = listOf(
                        Keyframe(0.0f, Vec3(0f, 0f, 0f), EasingType.LINEAR),
                        Keyframe(2.0f, Vec3(0f, 180f, 0f), EasingType.LINEAR),
                        Keyframe(4.0f, Vec3(0f, 360f, 0f), EasingType.LINEAR)
                    )
                )
            )
        )

        return StudioScene(
            metadata = metadata,
            nodes = listOf(floor, pedestal, heroTorus, heroCore, keyLight, fillLight, rimLight, camera),
            clips = listOf(turntableClip),
            activeClipId = clipId,
            ambientColor = floatArrayOf(0.20f, 0.22f, 0.27f),
            backgroundColor = floatArrayOf(0.10f, 0.11f, 0.14f)
        )
    }

    private fun buildR6CharacterStageTemplate(metadata: ProjectMetadata): StudioScene {
        val stagePlatform = SceneNode(
            id = UUID.randomUUID().toString(),
            name = "Character Platform",
            type = NodeType.MESH,
            transform = Transform(position = Vec3(0f, -0.1f, 0f)),
            mesh = PrimitiveGenerator.createCylinder(radius = 3.2f, height = 0.2f, segments = 32, capped = true),
            material = MaterialData(
                name = "StageDeck",
                baseColor = floatArrayOf(0.22f, 0.25f, 0.30f, 1.0f),
                metallic = 0.25f,
                roughness = 0.65f
            )
        )

        val rigNodes = PrimitiveGenerator.createR6RigNodes(rigName = "Hero_R6")

        val keyLight = SceneNode(
            id = UUID.randomUUID().toString(),
            name = "Stage Key Light",
            type = NodeType.LIGHT,
            transform = Transform(
                position = Vec3(4.0f, 7.0f, 5.0f),
                rotationDeg = Vec3(-50f, 35f, 0f)
            ),
            light = LightData(
                kind = LightKind.DIRECTIONAL,
                color = floatArrayOf(1.0f, 0.98f, 0.95f),
                intensity = 1.75f,
                castShadows = true
            )
        )

        val fillLight = SceneNode(
            id = UUID.randomUUID().toString(),
            name = "Stage Fill",
            type = NodeType.LIGHT,
            transform = Transform(position = Vec3(-4.5f, 3.5f, 3.0f)),
            light = LightData(
                kind = LightKind.POINT,
                color = floatArrayOf(0.65f, 0.80f, 1.0f),
                intensity = 1.0f,
                range = 18.0f,
                castShadows = false
            )
        )

        val camera = SceneNode(
            id = UUID.randomUUID().toString(),
            name = "Character Camera",
            type = NodeType.CAMERA,
            transform = Transform(
                position = Vec3(0.0f, 3.2f, 7.2f),
                rotationDeg = Vec3(-8f, 0f, 0f)
            )
        )

        val rightArmBone = rigNodes.firstOrNull {
            it.type == NodeType.BONE && it.name.contains("RightArm", ignoreCase = true)
        }
        val headBone = rigNodes.firstOrNull {
            it.type == NodeType.BONE && it.name.contains("Head", ignoreCase = true)
        }

        val tracks = ArrayList<AnimationTrack>()
        if (rightArmBone != null) {
            tracks.add(
                AnimationTrack(
                    nodeId = rightArmBone.id,
                    property = "rotation",
                    keyframes = listOf(
                        Keyframe(0.0f, Vec3(0f, 0f, 0f), EasingType.EASE_IN_OUT),
                        Keyframe(0.5f, Vec3(0f, 0f, 135f), EasingType.EASE_IN_OUT),
                        Keyframe(1.0f, Vec3(0f, 0f, 110f), EasingType.EASE_IN_OUT),
                        Keyframe(1.5f, Vec3(0f, 0f, 140f), EasingType.EASE_IN_OUT),
                        Keyframe(2.0f, Vec3(0f, 0f, 0f), EasingType.EASE_IN_OUT)
                    )
                )
            )
        }
        if (headBone != null) {
            tracks.add(
                AnimationTrack(
                    nodeId = headBone.id,
                    property = "rotation",
                    keyframes = listOf(
                        Keyframe(0.0f, Vec3(0f, 0f, 0f), EasingType.EASE_IN_OUT),
                        Keyframe(1.0f, Vec3(4f, 12f, 0f), EasingType.EASE_IN_OUT),
                        Keyframe(2.0f, Vec3(0f, 0f, 0f), EasingType.EASE_IN_OUT)
                    )
                )
            )
        }

        val clipId = UUID.randomUUID().toString()
        val waveClip = AnimationClip(
            id = clipId,
            name = "R6_Wave_Idle",
            durationSec = 2.0f,
            fps = 30,
            loop = true,
            tracks = tracks
        )

        return StudioScene(
            metadata = metadata,
            nodes = listOf(stagePlatform) + rigNodes + listOf(keyLight, fillLight, camera),
            clips = listOf(waveClip),
            activeClipId = clipId,
            ambientColor = floatArrayOf(0.22f, 0.24f, 0.28f),
            backgroundColor = floatArrayOf(0.12f, 0.14f, 0.18f)
        )
    }

    private fun buildLowPolyTerrainTemplate(metadata: ProjectMetadata): StudioScene {
        val terrain = SceneNode(
            id = UUID.randomUUID().toString(),
            name = "LowPoly Terrain",
            type = NodeType.MESH,
            transform = Transform(position = Vec3(0f, 0f, 0f)),
            mesh = PrimitiveGenerator.createTerrainGrid(
                rows = 24,
                cols = 24,
                size = 14.0f,
                seed = 1337L,
                heightScale = 2.2f
            ),
            material = MaterialData(
                name = "AlpineMeadow",
                baseColor = floatArrayOf(0.32f, 0.58f, 0.34f, 1.0f),
                metallic = 0.0f,
                roughness = 0.88f
            )
        )

        val water = SceneNode(
            id = UUID.randomUUID().toString(),
            name = "Valley Water",
            type = NodeType.MESH,
            transform = Transform(position = Vec3(0f, 0.42f, 0f)),
            mesh = PrimitiveGenerator.createPlane(width = 14.0f, depth = 14.0f, subdivisionsX = 2, subdivisionsZ = 2),
            material = MaterialData(
                name = "ClearLake",
                baseColor = floatArrayOf(0.14f, 0.48f, 0.78f, 0.78f),
                metallic = 0.15f,
                roughness = 0.12f,
                opacity = 0.78f,
                doubleSided = true
            )
        )

        val boulderA = SceneNode(
            id = UUID.randomUUID().toString(),
            name = "Granite Boulder A",
            type = NodeType.MESH,
            transform = Transform(
                position = Vec3(-2.6f, 1.15f, 1.8f),
                rotationDeg = Vec3(12f, 28f, -8f),
                scale = Vec3(1.1f, 0.75f, 0.9f)
            ),
            mesh = PrimitiveGenerator.createIcoSphere(radius = 0.65f, subdivisions = 1),
            material = MaterialData(
                name = "GraniteRock",
                baseColor = floatArrayOf(0.46f, 0.48f, 0.51f, 1.0f),
                metallic = 0.0f,
                roughness = 0.92f
            )
        )

        val boulderB = SceneNode(
            id = UUID.randomUUID().toString(),
            name = "Granite Boulder B",
            type = NodeType.MESH,
            transform = Transform(
                position = Vec3(3.1f, 1.05f, -2.1f),
                rotationDeg = Vec3(-10f, 64f, 15f),
                scale = Vec3(0.85f, 0.65f, 1.15f)
            ),
            mesh = PrimitiveGenerator.createIcoSphere(radius = 0.55f, subdivisions = 1),
            material = MaterialData(
                name = "GraniteRock",
                baseColor = floatArrayOf(0.44f, 0.45f, 0.48f, 1.0f),
                metallic = 0.0f,
                roughness = 0.92f
            )
        )

        val sunLight = SceneNode(
            id = UUID.randomUUID().toString(),
            name = "Sun Light",
            type = NodeType.LIGHT,
            transform = Transform(
                position = Vec3(8.0f, 12.0f, 6.0f),
                rotationDeg = Vec3(-52f, 40f, 0f)
            ),
            light = LightData(
                kind = LightKind.DIRECTIONAL,
                color = floatArrayOf(1.0f, 0.95f, 0.85f),
                intensity = 2.0f,
                castShadows = true
            )
        )

        val camera = SceneNode(
            id = UUID.randomUUID().toString(),
            name = "Terrain Camera",
            type = NodeType.CAMERA,
            transform = Transform(
                position = Vec3(8.5f, 6.5f, 9.0f),
                rotationDeg = Vec3(-28f, 42f, 0f)
            )
        )

        return StudioScene(
            metadata = metadata,
            nodes = listOf(terrain, water, boulderA, boulderB, sunLight, camera),
            ambientColor = floatArrayOf(0.24f, 0.28f, 0.34f),
            backgroundColor = floatArrayOf(0.14f, 0.19f, 0.26f)
        )
    }


    private fun serializeScene(scene: StudioScene): JSONObject = JSONObject().apply {
        put("format", SCENE_FORMAT)
        put("schemaVersion", scene.metadata.schemaVersion)
        put("metadata", serializeMetadata(scene.metadata))
        put("activeClipId", scene.activeClipId ?: JSONObject.NULL)
        put("ambientColor", floatArrayToJson(scene.ambientColor))
        put("backgroundColor", floatArrayToJson(scene.backgroundColor))
        put("postProcess", serializePostProcess(scene.postProcess))
        put("vfxEmitters", JSONArray().apply {
            for (emitter in scene.vfxEmitters) {
                put(serializeVfxEmitter(emitter))
            }
        })
        put("nodes", JSONArray().apply {
            for (node in scene.nodes) {
                put(serializeNode(node))
            }
        })
        put("clips", JSONArray().apply {
            for (clip in scene.clips) {
                put(serializeClip(clip))
            }
        })
    }

    private fun deserializeScene(root: JSONObject, fallbackId: String): StudioScene {
        val format = root.optString("format", "")
        require(format == SCENE_FORMAT || format == LEGACY_SCENE_FORMAT) {
            "Unsupported scene format: ${format.ifBlank { "missing" }}"
        }
        val metadataObj = root.optJSONObject("metadata")
            ?: throw IllegalArgumentException("Corrupt scene: missing metadata")
        val nodesArr = root.optJSONArray("nodes")
            ?: throw IllegalArgumentException("Corrupt scene: missing nodes")
        val sourceSchemaVersion = validatedSchemaVersion(root, metadataObj)
        val loadedMetadata = deserializeMetadata(metadataObj, fallbackId)
        val migrateMrScalars = sourceSchemaVersion < MR_SCALAR_MIGRATION_SCHEMA_VERSION
        val metadata = loadedMetadata.copy(schemaVersion = CURRENT_SCHEMA_VERSION)

        val nodes = ArrayList<SceneNode>()
        for (i in 0 until nodesArr.length()) {
            val obj = nodesArr.optJSONObject(i)
                ?: throw IllegalArgumentException("Corrupt scene: node $i is not an object")
            nodes.add(deserializeNode(obj, migrateMrScalars))
        }

        val clips = ArrayList<AnimationClip>()
        val clipsArr = root.optJSONArray("clips")
        if (root.has("clips") && clipsArr == null) {
            throw IllegalArgumentException("Corrupt scene: clips is not an array")
        }
        if (clipsArr != null) {
            for (i in 0 until clipsArr.length()) {
                val obj = clipsArr.optJSONObject(i)
                    ?: throw IllegalArgumentException("Corrupt scene: clip $i is not an object")
                clips.add(deserializeClip(obj))
            }
        }

        val vfxEmitters = ArrayList<VfxEmitterRecord>()
        val vfxArr = root.optJSONArray("vfxEmitters")
        if (root.has("vfxEmitters") && vfxArr == null) {
            throw IllegalArgumentException("Corrupt scene: vfxEmitters is not an array")
        }
        if (vfxArr != null) {
            for (i in 0 until vfxArr.length()) {
                val obj = vfxArr.optJSONObject(i)
                    ?: throw IllegalArgumentException("Corrupt scene: vfx emitter $i is not an object")
                vfxEmitters.add(deserializeVfxEmitter(obj))
            }
        }

        val activeClipId = if (root.isNull("activeClipId")) null else root.optString("activeClipId", null)
        val ambientColor = jsonToFloatArray(root.optJSONArray("ambientColor"), floatArrayOf(0.18f, 0.20f, 0.24f))
        val backgroundColor = jsonToFloatArray(root.optJSONArray("backgroundColor"), floatArrayOf(0.11f, 0.12f, 0.15f))
        val postProcess = root.optJSONObject("postProcess")?.let { deserializePostProcess(it) } ?: PostProcessSettings()

        return StudioScene(
            metadata = metadata,
            nodes = nodes,
            clips = clips,
            activeClipId = activeClipId,
            ambientColor = ambientColor,
            backgroundColor = backgroundColor,
            postProcess = postProcess,
            vfxEmitters = vfxEmitters
        )
    }

    private fun validatedSchemaVersion(root: JSONObject, metadataObj: JSONObject): Int {
        val versions = ArrayList<Int>()
        for (obj in listOf(root, metadataObj)) {
            if (!obj.has("schemaVersion") || obj.isNull("schemaVersion")) continue
            val raw = obj.opt("schemaVersion")
            val numeric = (raw as? Number)?.toDouble()
                ?: throw IllegalArgumentException("Corrupt scene: schemaVersion is not an integer")
            require(numeric % 1.0 == 0.0 && numeric >= 1.0 && numeric <= CURRENT_SCHEMA_VERSION.toDouble()) {
                "Unsupported scene schemaVersion: $raw (this app supports up to $CURRENT_SCHEMA_VERSION)"
            }
            versions.add(numeric.toInt())
        }
        return versions.maxOrNull()
            ?: throw IllegalArgumentException("Corrupt scene: missing schemaVersion")
    }

    private fun serializeVfxEmitter(e: VfxEmitterRecord): JSONObject = JSONObject().apply {
        put("id", e.id)
        put("presetName", e.presetName)
        put("position", vec3ToJson(e.position))
        put("attachedNodeId", e.attachedNodeId ?: JSONObject.NULL)
        put("isPlaying", e.isPlaying)
    }

    private fun deserializeVfxEmitter(obj: JSONObject): VfxEmitterRecord = VfxEmitterRecord(
        id = obj.optString("id", UUID.randomUUID().toString()),
        presetName = obj.optString("presetName", "SPARK"),
        position = jsonToVec3(obj.optJSONArray("position"), Vec3(0f, 0.5f, 0f)),
        attachedNodeId = if (obj.isNull("attachedNodeId")) null else obj.optString("attachedNodeId", null),
        isPlaying = obj.optBoolean("isPlaying", true)
    )

    private fun serializePostProcess(pp: PostProcessSettings): JSONObject = JSONObject().apply {
        put("enabled", pp.enabled)
        put("ambientIntensity", pp.ambientIntensity.toDouble())
        put("environmentPreset", pp.environmentPreset.name)
        put("showSkybox", pp.showSkybox)
        put("toneMapping", pp.toneMapping.name)
        put("colorGradingQuality", pp.colorGradingQuality.name)
        put("exposure", pp.exposure.toDouble())
        put("contrast", pp.contrast.toDouble())
        put("saturation", pp.saturation.toDouble())
        put("vibrance", pp.vibrance.toDouble())
        put("temperature", pp.temperature.toDouble())
        put("tint", pp.tint.toDouble())
        put("nightAdaptation", pp.nightAdaptation.toDouble())
        put("luminanceScaling", pp.luminanceScaling)
        put("gamutMapping", pp.gamutMapping)
        put("bloomEnabled", pp.bloomEnabled)
        put("bloomStrength", pp.bloomStrength.toDouble())
        put("bloomThreshold", pp.bloomThreshold)
        put("bloomHighlight", pp.bloomHighlight.toDouble())
        put("bloomLevels", pp.bloomLevels)
        put("bloomResolution", pp.bloomResolution)
        put("bloomQuality", pp.bloomQuality.name)
        put("bloomBlendMode", pp.bloomBlendMode.name)
        put("bloomLensFlare", pp.bloomLensFlare)
        put("bloomStarburst", pp.bloomStarburst)
        put("bloomChromaticAberration", pp.bloomChromaticAberration.toDouble())
        put("bloomGhostCount", pp.bloomGhostCount)
        put("bloomHaloRadius", pp.bloomHaloRadius.toDouble())
        put("bloomHaloThickness", pp.bloomHaloThickness.toDouble())
        put("ssaoEnabled", pp.ssaoEnabled)
        put("aoType", pp.aoType.name)
        put("ssaoQuality", pp.ssaoQuality.name)
        put("ssaoLowPassFilter", pp.ssaoLowPassFilter.name)
        put("ssaoUpsampling", pp.ssaoUpsampling.name)
        put("ssaoRadius", pp.ssaoRadius.toDouble())
        put("ssaoIntensity", pp.ssaoIntensity.toDouble())
        put("ssaoPower", pp.ssaoPower.toDouble())
        put("ssaoBias", pp.ssaoBias.toDouble())
        put("ssaoBilateralThreshold", pp.ssaoBilateralThreshold.toDouble())
        put("ssaoMinHorizonAngleRad", pp.ssaoMinHorizonAngleRad.toDouble())
        put("ssaoResolution", pp.ssaoResolution.toDouble())
        put("ssaoBentNormals", pp.ssaoBentNormals)
        put("ssctEnabled", pp.ssctEnabled)
        put("ssctIntensity", pp.ssctIntensity.toDouble())
        put("dofEnabled", pp.dofEnabled)
        put("dofCocScale", pp.dofCocScale.toDouble())
        put("dofMaxApertureDiameter", pp.dofMaxApertureDiameter.toDouble())
        put("dofNativeResolution", pp.dofNativeResolution)
        put("ssrEnabled", pp.ssrEnabled)
        put("ssrThickness", pp.ssrThickness.toDouble())
        put("ssrBias", pp.ssrBias.toDouble())
        put("ssrMaxDistance", pp.ssrMaxDistance.toDouble())
        put("ssrStride", pp.ssrStride.toDouble())
        put("screenSpaceRefraction", pp.screenSpaceRefraction)
        put("shadowingEnabled", pp.shadowingEnabled)
        put("shadowType", pp.shadowType.name)
        put("softShadowPenumbraScale", pp.softShadowPenumbraScale.toDouble())
        put("softShadowPenumbraRatioScale", pp.softShadowPenumbraRatioScale.toDouble())
        put("vsmLightBleedReduction", pp.vsmLightBleedReduction.toDouble())
        put("vsmAnisotropy", pp.vsmAnisotropy)
        put("vsmMipmapping", pp.vsmMipmapping)
        put("vsmHighPrecision", pp.vsmHighPrecision)
        put("vignetteEnabled", pp.vignetteEnabled)
        put("vignetteStrength", pp.vignetteStrength.toDouble())
        put("vignetteMidPoint", pp.vignetteMidPoint.toDouble())
        put("vignetteRoundness", pp.vignetteRoundness.toDouble())
        put("vignetteFeather", pp.vignetteFeather.toDouble())
        put("fogEnabled", pp.fogEnabled)
        put("fogDensity", pp.fogDensity.toDouble())
        put("fogDistance", pp.fogDistance.toDouble())
        put("fogCutOffDistance", pp.fogCutOffDistance.toDouble())
        put("fogHeight", pp.fogHeight.toDouble())
        put("fogHeightFalloff", pp.fogHeightFalloff.toDouble())
        put("fogMaxOpacity", pp.fogMaxOpacity.toDouble())
        put("fogColorFromIbl", pp.fogColorFromIbl)
        put("fogInScatteringStart", pp.fogInScatteringStart.toDouble())
        put("fogInScatteringSize", pp.fogInScatteringSize.toDouble())
        put("fogColor", floatArrayToJson(pp.fogColor))
        put("fxaaEnabled", pp.fxaaEnabled)
        put("msaaEnabled", pp.msaaEnabled)
        put("msaaSampleCount", pp.msaaSampleCount)
        put("msaaCustomResolve", pp.msaaCustomResolve)
        put("taaEnabled", pp.taaEnabled)
        put("taaFeedback", pp.taaFeedback.toDouble())
        put("taaSharpness", pp.taaSharpness.toDouble())
        put("taaPreventFlickering", pp.taaPreventFlickering)
        put("taaHistoryReprojection", pp.taaHistoryReprojection)
        put("ditheringEnabled", pp.ditheringEnabled)
        put("guardBandEnabled", pp.guardBandEnabled)
        put("frustumCullingEnabled", pp.frustumCullingEnabled)
        put("hdrQuality", pp.hdrQuality.name)
    }

    private fun deserializePostProcess(obj: JSONObject): PostProcessSettings {
        val d = PostProcessSettings()
        return PostProcessSettings(
            enabled = obj.optBoolean("enabled", d.enabled),
            ambientIntensity = obj.optDouble("ambientIntensity", d.ambientIntensity.toDouble()).toFloat(),
            environmentPreset = parseEnum(obj.optString("environmentPreset", null), d.environmentPreset),
            showSkybox = obj.optBoolean("showSkybox", d.showSkybox),
            toneMapping = parseEnum(obj.optString("toneMapping", null), d.toneMapping),
            colorGradingQuality = parseEnum(obj.optString("colorGradingQuality", null), d.colorGradingQuality),
            exposure = obj.optDouble("exposure", d.exposure.toDouble()).toFloat(),
            contrast = obj.optDouble("contrast", d.contrast.toDouble()).toFloat(),
            saturation = obj.optDouble("saturation", d.saturation.toDouble()).toFloat(),
            vibrance = obj.optDouble("vibrance", d.vibrance.toDouble()).toFloat(),
            temperature = obj.optDouble("temperature", d.temperature.toDouble()).toFloat(),
            tint = obj.optDouble("tint", d.tint.toDouble()).toFloat(),
            nightAdaptation = obj.optDouble("nightAdaptation", d.nightAdaptation.toDouble()).toFloat(),
            luminanceScaling = obj.optBoolean("luminanceScaling", d.luminanceScaling),
            gamutMapping = obj.optBoolean("gamutMapping", d.gamutMapping),
            bloomEnabled = obj.optBoolean("bloomEnabled", d.bloomEnabled),
            bloomStrength = obj.optDouble("bloomStrength", d.bloomStrength.toDouble()).toFloat(),
            bloomThreshold = obj.optBoolean("bloomThreshold", d.bloomThreshold),
            bloomHighlight = obj.optDouble("bloomHighlight", d.bloomHighlight.toDouble()).toFloat(),
            bloomLevels = obj.optInt("bloomLevels", d.bloomLevels),
            bloomResolution = obj.optInt("bloomResolution", d.bloomResolution),
            bloomQuality = parseEnum(obj.optString("bloomQuality", null), d.bloomQuality),
            bloomBlendMode = parseEnum(obj.optString("bloomBlendMode", null), d.bloomBlendMode),
            bloomLensFlare = obj.optBoolean("bloomLensFlare", d.bloomLensFlare),
            bloomStarburst = obj.optBoolean("bloomStarburst", d.bloomStarburst),
            bloomChromaticAberration = obj.optDouble("bloomChromaticAberration", d.bloomChromaticAberration.toDouble()).toFloat(),
            bloomGhostCount = obj.optInt("bloomGhostCount", d.bloomGhostCount),
            bloomHaloRadius = obj.optDouble("bloomHaloRadius", d.bloomHaloRadius.toDouble()).toFloat(),
            bloomHaloThickness = obj.optDouble("bloomHaloThickness", d.bloomHaloThickness.toDouble()).toFloat(),
            ssaoEnabled = obj.optBoolean("ssaoEnabled", d.ssaoEnabled),
            aoType = parseEnum(obj.optString("aoType", null), d.aoType),
            ssaoQuality = parseEnum(obj.optString("ssaoQuality", null), d.ssaoQuality),
            ssaoLowPassFilter = parseEnum(obj.optString("ssaoLowPassFilter", null), d.ssaoLowPassFilter),
            ssaoUpsampling = parseEnum(obj.optString("ssaoUpsampling", null), d.ssaoUpsampling),
            ssaoRadius = obj.optDouble("ssaoRadius", d.ssaoRadius.toDouble()).toFloat(),
            ssaoIntensity = obj.optDouble("ssaoIntensity", d.ssaoIntensity.toDouble()).toFloat(),
            ssaoPower = obj.optDouble("ssaoPower", d.ssaoPower.toDouble()).toFloat(),
            ssaoBias = obj.optDouble("ssaoBias", d.ssaoBias.toDouble()).toFloat(),
            ssaoBilateralThreshold = obj.optDouble("ssaoBilateralThreshold", d.ssaoBilateralThreshold.toDouble()).toFloat(),
            ssaoMinHorizonAngleRad = obj.optDouble("ssaoMinHorizonAngleRad", d.ssaoMinHorizonAngleRad.toDouble()).toFloat(),
            ssaoResolution = obj.optDouble("ssaoResolution", d.ssaoResolution.toDouble()).toFloat(),
            ssaoBentNormals = obj.optBoolean("ssaoBentNormals", d.ssaoBentNormals),
            ssctEnabled = obj.optBoolean("ssctEnabled", d.ssctEnabled),
            ssctIntensity = obj.optDouble("ssctIntensity", d.ssctIntensity.toDouble()).toFloat(),
            dofEnabled = obj.optBoolean("dofEnabled", d.dofEnabled),
            dofCocScale = obj.optDouble("dofCocScale", d.dofCocScale.toDouble()).toFloat(),
            dofMaxApertureDiameter = obj.optDouble("dofMaxApertureDiameter", d.dofMaxApertureDiameter.toDouble()).toFloat(),
            dofNativeResolution = obj.optBoolean("dofNativeResolution", d.dofNativeResolution),
            ssrEnabled = obj.optBoolean("ssrEnabled", d.ssrEnabled),
            ssrThickness = obj.optDouble("ssrThickness", d.ssrThickness.toDouble()).toFloat(),
            ssrBias = obj.optDouble("ssrBias", d.ssrBias.toDouble()).toFloat(),
            ssrMaxDistance = obj.optDouble("ssrMaxDistance", d.ssrMaxDistance.toDouble()).toFloat(),
            ssrStride = obj.optDouble("ssrStride", d.ssrStride.toDouble()).toFloat(),
            screenSpaceRefraction = obj.optBoolean("screenSpaceRefraction", d.screenSpaceRefraction),
            shadowingEnabled = obj.optBoolean("shadowingEnabled", d.shadowingEnabled),
            shadowType = parseEnum(obj.optString("shadowType", null), d.shadowType),
            softShadowPenumbraScale = obj.optDouble("softShadowPenumbraScale", d.softShadowPenumbraScale.toDouble()).toFloat(),
            softShadowPenumbraRatioScale = obj.optDouble("softShadowPenumbraRatioScale", d.softShadowPenumbraRatioScale.toDouble()).toFloat(),
            vsmLightBleedReduction = obj.optDouble("vsmLightBleedReduction", d.vsmLightBleedReduction.toDouble()).toFloat(),
            vsmAnisotropy = obj.optInt("vsmAnisotropy", d.vsmAnisotropy),
            vsmMipmapping = obj.optBoolean("vsmMipmapping", d.vsmMipmapping),
            vsmHighPrecision = obj.optBoolean("vsmHighPrecision", d.vsmHighPrecision),
            vignetteEnabled = obj.optBoolean("vignetteEnabled", d.vignetteEnabled),
            vignetteStrength = obj.optDouble("vignetteStrength", d.vignetteStrength.toDouble()).toFloat(),
            vignetteMidPoint = obj.optDouble("vignetteMidPoint", d.vignetteMidPoint.toDouble()).toFloat(),
            vignetteRoundness = obj.optDouble("vignetteRoundness", d.vignetteRoundness.toDouble()).toFloat(),
            vignetteFeather = obj.optDouble("vignetteFeather", d.vignetteFeather.toDouble()).toFloat(),
            fogEnabled = obj.optBoolean("fogEnabled", d.fogEnabled),
            fogDensity = obj.optDouble("fogDensity", d.fogDensity.toDouble()).toFloat(),
            fogDistance = obj.optDouble("fogDistance", d.fogDistance.toDouble()).toFloat(),
            fogCutOffDistance = obj.optDouble("fogCutOffDistance", d.fogCutOffDistance.toDouble()).toFloat(),
            fogHeight = obj.optDouble("fogHeight", d.fogHeight.toDouble()).toFloat(),
            fogHeightFalloff = obj.optDouble("fogHeightFalloff", d.fogHeightFalloff.toDouble()).toFloat(),
            fogMaxOpacity = obj.optDouble("fogMaxOpacity", d.fogMaxOpacity.toDouble()).toFloat(),
            fogColorFromIbl = obj.optBoolean("fogColorFromIbl", d.fogColorFromIbl),
            fogInScatteringStart = obj.optDouble("fogInScatteringStart", d.fogInScatteringStart.toDouble()).toFloat(),
            fogInScatteringSize = obj.optDouble("fogInScatteringSize", d.fogInScatteringSize.toDouble()).toFloat(),
            fogColor = jsonToFloatArray(obj.optJSONArray("fogColor"), d.fogColor),
            fxaaEnabled = obj.optBoolean("fxaaEnabled", d.fxaaEnabled),
            msaaEnabled = obj.optBoolean("msaaEnabled", d.msaaEnabled),
            msaaSampleCount = obj.optInt("msaaSampleCount", d.msaaSampleCount),
            msaaCustomResolve = obj.optBoolean("msaaCustomResolve", d.msaaCustomResolve),
            taaEnabled = obj.optBoolean("taaEnabled", d.taaEnabled),
            taaFeedback = obj.optDouble("taaFeedback", d.taaFeedback.toDouble()).toFloat(),
            taaSharpness = obj.optDouble("taaSharpness", d.taaSharpness.toDouble()).toFloat(),
            taaPreventFlickering = obj.optBoolean("taaPreventFlickering", d.taaPreventFlickering),
            taaHistoryReprojection = obj.optBoolean("taaHistoryReprojection", d.taaHistoryReprojection),
            ditheringEnabled = obj.optBoolean("ditheringEnabled", d.ditheringEnabled),
            guardBandEnabled = obj.optBoolean("guardBandEnabled", d.guardBandEnabled),
            frustumCullingEnabled = obj.optBoolean("frustumCullingEnabled", d.frustumCullingEnabled),
            hdrQuality = parseEnum(obj.optString("hdrQuality", null), d.hdrQuality)
        )
    }

    private fun serializeMetadata(meta: ProjectMetadata): JSONObject = JSONObject().apply {
        put("id", meta.id)
        put("name", meta.name)
        put("author", meta.author)
        put("createdAtEpochMs", meta.createdAtEpochMs)
        put("modifiedAtEpochMs", meta.modifiedAtEpochMs)
        put("schemaVersion", meta.schemaVersion)
        put("unitSystem", meta.unitSystem.name)
        put("objectCount", meta.objectCount)
    }

    private fun deserializeMetadata(obj: JSONObject, fallbackId: String): ProjectMetadata {
        val now = System.currentTimeMillis()
        return ProjectMetadata(
            id = obj.optString("id", fallbackId).ifBlank { fallbackId },
            name = obj.optString("name", "Untitled Scene"),
            author = obj.optString("author", ""),
            createdAtEpochMs = obj.optLong("createdAtEpochMs", now),
            modifiedAtEpochMs = obj.optLong("modifiedAtEpochMs", now),
            schemaVersion = obj.optInt("schemaVersion", CURRENT_SCHEMA_VERSION),
            unitSystem = parseEnum(obj.optString("unitSystem", null), UnitSystem.METERS),
            objectCount = obj.optInt("objectCount", 0)
        )
    }

    private fun serializeNode(node: SceneNode): JSONObject = JSONObject().apply {
        put("id", node.id)
        put("name", node.name)
        put("type", node.type.name)
        put("parentId", node.parentId ?: JSONObject.NULL)
        put("transform", serializeTransform(node.transform))
        put("visible", node.visible)
        put("locked", node.locked)
        put("material", serializeMaterial(node.material))
        if (node.mesh != null) {
            put("mesh", serializeMesh(node.mesh))
        }
        if (node.light != null) {
            put("light", serializeLight(node.light))
        }
        if (node.bone != null) {
            put("bone", serializeBone(node.bone))
        }
        if (node.metadata.isNotEmpty()) {
            put("metadata", JSONObject().apply {
                for ((k, v) in node.metadata) {
                    put(k, v)
                }
            })
        }
    }

    private fun deserializeNode(obj: JSONObject, migrateMrScalars: Boolean = false): SceneNode {
        val parentId = if (obj.isNull("parentId")) null else obj.optString("parentId", null)
        val metaMap = LinkedHashMap<String, String>()
        val metaObj = obj.optJSONObject("metadata")
        if (metaObj != null) {
            val keys = metaObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                metaMap[key] = metaObj.optString(key, "")
            }
        }
        return SceneNode(
            id = obj.optString("id", UUID.randomUUID().toString()),
            name = obj.optString("name", "Node"),
            type = parseEnum(obj.optString("type", null), NodeType.MESH),
            parentId = parentId,
            transform = obj.optJSONObject("transform")?.let { deserializeTransform(it) } ?: Transform(),
            visible = obj.optBoolean("visible", true),
            locked = obj.optBoolean("locked", false),
            mesh = obj.optJSONObject("mesh")?.let { deserializeMesh(it) },
            material = obj.optJSONObject("material")?.let { deserializeMaterial(it, migrateMrScalars) } ?: MaterialData(),
            light = obj.optJSONObject("light")?.let { deserializeLight(it) },
            bone = obj.optJSONObject("bone")?.let { deserializeBone(it) },
            metadata = metaMap
        )
    }

    private fun serializeTransform(t: Transform): JSONObject = JSONObject().apply {
        put("position", vec3ToJson(t.position))
        put("rotationDeg", vec3ToJson(t.rotationDeg))
        put("scale", vec3ToJson(t.scale))
    }

    private fun deserializeTransform(obj: JSONObject): Transform = Transform(
        position = jsonToVec3(obj.optJSONArray("position"), Vec3.ZERO),
        rotationDeg = jsonToVec3(obj.optJSONArray("rotationDeg"), Vec3.ZERO),
        scale = jsonToVec3(obj.optJSONArray("scale"), Vec3.ONE)
    )

    private fun serializeMaterial(raw: MaterialData): JSONObject { val m = raw.sanitized(); return JSONObject().apply {
        put("name", m.name)
        put("baseColor", floatArrayToJson(m.baseColor))
        put("metallic", m.metallic.toDouble())
        put("roughness", m.roughness.toDouble())
        put("emissiveColor", floatArrayToJson(m.emissiveColor))
        put("emissiveStrength", m.emissiveStrength.toDouble())
        put("opacity", m.opacity.toDouble())
        put("doubleSided", m.doubleSided)
        put("alphaMode", m.alphaMode.name)
        put("alphaCutoff", m.alphaCutoff.toDouble())
        put("unshaded", m.unshaded)
        put("normalScale", m.normalScale.toDouble())
        put("aoStrength", m.aoStrength.toDouble())
        put("uvScaleX", m.uvScaleX.toDouble())
        put("uvScaleY", m.uvScaleY.toDouble())
        put("uvOffsetX", m.uvOffsetX.toDouble())
        put("uvOffsetY", m.uvOffsetY.toDouble())
        put("castShadows", m.castShadows)
        put("receiveShadows", m.receiveShadows)
        put("albedoTextureUri", m.albedoTextureUri ?: JSONObject.NULL)
        put("normalTextureUri", m.normalTextureUri ?: JSONObject.NULL)
        put("roughnessTextureUri", m.roughnessTextureUri ?: JSONObject.NULL)
        put("metallicTextureUri", m.metallicTextureUri ?: JSONObject.NULL)
        put("aoTextureUri", m.aoTextureUri ?: JSONObject.NULL)
        put("emissiveTextureUri", m.emissiveTextureUri ?: JSONObject.NULL)
    } }

    private fun deserializeMaterial(obj: JSONObject, migrateMrScalars: Boolean = false): MaterialData {
        val loaded = MaterialData(
        name = obj.optString("name", "DefaultMaterial"),
        baseColor = jsonToFloatArray(obj.optJSONArray("baseColor"), floatArrayOf(0.78f, 0.80f, 0.84f, 1.0f)),
        metallic = obj.optDouble("metallic", 0.0).toFloat(),
        roughness = obj.optDouble("roughness", 0.55).toFloat(),
        emissiveColor = jsonToFloatArray(obj.optJSONArray("emissiveColor"), floatArrayOf(0f, 0f, 0f)),
        emissiveStrength = obj.optDouble("emissiveStrength", 0.0).toFloat(),
        opacity = obj.optDouble("opacity", 1.0).toFloat(),
        doubleSided = obj.optBoolean("doubleSided", false),
        alphaMode = parseEnum(obj.optString("alphaMode", null), MaterialAlphaMode.OPAQUE),
        alphaCutoff = obj.optDouble("alphaCutoff", 0.5).toFloat(),
        unshaded = obj.optBoolean("unshaded", false),
        normalScale = obj.optDouble("normalScale", 1.0).toFloat(),
        aoStrength = obj.optDouble("aoStrength", 1.0).toFloat(),
        uvScaleX = obj.optDouble("uvScaleX", 1.0).toFloat(),
        uvScaleY = obj.optDouble("uvScaleY", 1.0).toFloat(),
        uvOffsetX = obj.optDouble("uvOffsetX", 0.0).toFloat(),
        uvOffsetY = obj.optDouble("uvOffsetY", 0.0).toFloat(),
        castShadows = obj.optBoolean("castShadows", true),
        receiveShadows = obj.optBoolean("receiveShadows", true),
        albedoTextureUri = if (obj.isNull("albedoTextureUri")) null else obj.optString("albedoTextureUri", null),
        normalTextureUri = if (obj.isNull("normalTextureUri")) null else obj.optString("normalTextureUri", null),
        roughnessTextureUri = if (obj.isNull("roughnessTextureUri")) null else obj.optString("roughnessTextureUri", null),
        metallicTextureUri = if (obj.isNull("metallicTextureUri")) null else obj.optString("metallicTextureUri", null),
        aoTextureUri = if (obj.isNull("aoTextureUri")) null else obj.optString("aoTextureUri", null),
        emissiveTextureUri = if (obj.isNull("emissiveTextureUri")) null else obj.optString("emissiveTextureUri", null)
        ).sanitized()
        if (!migrateMrScalars) return loaded
        return loaded.copy(
            metallic = if (!loaded.metallicTextureUri.isNullOrBlank() && abs(loaded.metallic) < 0.000001f) 1f else loaded.metallic,
            roughness = if (!loaded.roughnessTextureUri.isNullOrBlank() && abs(loaded.roughness) < 0.000001f) 1f else loaded.roughness
        )
    }

    private fun serializeMesh(mesh: MeshData): JSONObject = JSONObject().apply {
        put("vertices", floatArrayToJson(mesh.vertices))
        put("normals", floatArrayToJson(mesh.normals))
        put("uvs", floatArrayToJson(mesh.uvs))
        put("indices", intArrayToJson(mesh.indices))
        if (mesh.vertexColors != null) {
            put("vertexColors", floatArrayToJson(mesh.vertexColors))
        }
        if (mesh.hairDensity != null) {
            put("hairDensity", floatArrayToJson(mesh.hairDensity))
        }
        if (mesh.weights.isNotEmpty()) {
            put("weights", JSONObject().apply {
                for ((vertIdx, list) in mesh.weights) {
                    val arr = JSONArray()
                    for (vw in list) {
                        arr.put(JSONObject().apply {
                            put("boneId", vw.boneId)
                            put("weight", vw.weight.toDouble())
                        })
                    }
                    put(vertIdx.toString(), arr)
                }
            })
        }
    }

    private fun deserializeMesh(obj: JSONObject): MeshData {
        val vertices = jsonToFloatArray(obj.optJSONArray("vertices"), FloatArray(0))
        val normals = jsonToFloatArray(obj.optJSONArray("normals"), FloatArray(vertices.size))
        val expectedUvSize = (vertices.size / 3) * 2
        val uvs = jsonToFloatArray(obj.optJSONArray("uvs"), FloatArray(expectedUvSize))
        val indices = jsonToIntArray(obj.optJSONArray("indices"))
        val vertexColors = obj.optJSONArray("vertexColors")?.let { jsonToFloatArray(it, FloatArray(0)) }
        val hairDensity = obj.optJSONArray("hairDensity")?.let { arr ->
            val raw = jsonToFloatArray(arr, FloatArray(0))
            val count = vertices.size / 3
            if (raw.size == count) {
                FloatArray(count) { i -> if (raw[i].isFinite()) raw[i].coerceIn(0f, 1f) else 0f }
            } else {
                null
            }
        }

        val weightsMap = LinkedHashMap<Int, List<VertexWeight>>()
        val weightsObj = obj.optJSONObject("weights")
        if (weightsObj != null) {
            val keys = weightsObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val vertIdx = key.toIntOrNull() ?: continue
                val arr = weightsObj.optJSONArray(key) ?: continue
                val list = ArrayList<VertexWeight>(arr.length())
                for (i in 0 until arr.length()) {
                    val entry = arr.optJSONObject(i) ?: continue
                    val boneId = entry.optString("boneId", "")
                    val weight = entry.optDouble("weight", 0.0).toFloat()
                    if (boneId.isNotEmpty()) {
                        list.add(VertexWeight(boneId, weight))
                    }
                }
                if (list.isNotEmpty()) {
                    weightsMap[vertIdx] = list
                }
            }
        }

        return MeshData(
            vertices = vertices,
            normals = normals,
            uvs = uvs,
            indices = indices,
            vertexColors = vertexColors,
            weights = weightsMap,
            hairDensity = hairDensity
        )
    }

    private fun serializeLight(light: LightData): JSONObject = JSONObject().apply {
        put("kind", light.kind.name)
        put("color", floatArrayToJson(light.color))
        put("intensity", light.intensity.toDouble())
        put("range", light.range.toDouble())
        put("spotInnerAngleDeg", light.spotInnerAngleDeg.toDouble())
        put("spotOuterAngleDeg", light.spotOuterAngleDeg.toDouble())
        put("castShadows", light.castShadows)
        put("shadowBias", light.shadowBias.toDouble())
        put("shadowNormalBias", light.shadowNormalBias.toDouble())
        put("shadowFar", light.shadowFar.toDouble())
    }

    private fun deserializeLight(obj: JSONObject): LightData = LightData(
        kind = parseEnum(obj.optString("kind", null), LightKind.DIRECTIONAL),
        color = jsonToFloatArray(obj.optJSONArray("color"), floatArrayOf(1.0f, 0.98f, 0.94f)),
        intensity = obj.optDouble("intensity", 1.5).toFloat(),
        range = obj.optDouble("range", 20.0).toFloat(),
        spotInnerAngleDeg = obj.optDouble("spotInnerAngleDeg", 25.0).toFloat(),
        spotOuterAngleDeg = obj.optDouble("spotOuterAngleDeg", 45.0).toFloat(),
        castShadows = obj.optBoolean("castShadows", true),
        shadowBias = obj.optDouble("shadowBias", 0.0008).toFloat(),
        shadowNormalBias = obj.optDouble("shadowNormalBias", 0.55).toFloat(),
        shadowFar = obj.optDouble("shadowFar", 26.0).toFloat()
    )

    private fun serializeBone(bone: BoneData): JSONObject = JSONObject().apply {
        put("length", bone.length.toDouble())
        put("headOffset", vec3ToJson(bone.headOffset))
        put("tailOffset", vec3ToJson(bone.tailOffset))
        put("rollDeg", bone.rollDeg.toDouble())
        put("restPosition", vec3ToJson(bone.restPosition))
        put("restRotationDeg", vec3ToJson(bone.restRotationDeg))
        put("rigTag", bone.rigTag ?: JSONObject.NULL)
    }

    private fun deserializeBone(obj: JSONObject): BoneData = BoneData(
        length = obj.optDouble("length", 0.5).toFloat(),
        headOffset = jsonToVec3(obj.optJSONArray("headOffset"), Vec3.ZERO),
        tailOffset = jsonToVec3(obj.optJSONArray("tailOffset"), Vec3(0f, 0.5f, 0f)),
        rollDeg = obj.optDouble("rollDeg", 0.0).toFloat(),
        restPosition = jsonToVec3(obj.optJSONArray("restPosition"), Vec3.ZERO),
        restRotationDeg = jsonToVec3(obj.optJSONArray("restRotationDeg"), Vec3.ZERO),
        rigTag = if (obj.isNull("rigTag")) null else obj.optString("rigTag", null)
    )

    private fun serializeClip(clip: AnimationClip): JSONObject = JSONObject().apply {
        put("id", clip.id)
        put("name", clip.name)
        put("durationSec", clip.durationSec.toDouble())
        put("fps", clip.fps)
        put("loop", clip.loop)
        put("tracks", JSONArray().apply {
            for (track in clip.tracks) {
                put(JSONObject().apply {
                    put("nodeId", track.nodeId)
                    put("property", track.property)
                    put("keyframes", JSONArray().apply {
                        for (kf in track.keyframes) {
                            put(JSONObject().apply {
                                put("timeSec", kf.timeSec.toDouble())
                                put("value", vec3ToJson(kf.value))
                                put("easing", kf.easing.name)
                            })
                        }
                    })
                })
            }
        })
    }

    private fun deserializeClip(obj: JSONObject): AnimationClip {
        val tracks = ArrayList<AnimationTrack>()
        val tracksArr = obj.optJSONArray("tracks")
        if (tracksArr != null) {
            for (i in 0 until tracksArr.length()) {
                val trackObj = tracksArr.optJSONObject(i) ?: continue
                val keyframes = ArrayList<Keyframe>()
                val kfArr = trackObj.optJSONArray("keyframes")
                if (kfArr != null) {
                    for (j in 0 until kfArr.length()) {
                        val kfObj = kfArr.optJSONObject(j) ?: continue
                        keyframes.add(
                            Keyframe(
                                timeSec = kfObj.optDouble("timeSec", 0.0).toFloat(),
                                value = jsonToVec3(kfObj.optJSONArray("value"), Vec3.ZERO),
                                easing = parseEnum(kfObj.optString("easing", null), EasingType.LINEAR)
                            )
                        )
                    }
                }
                tracks.add(
                    AnimationTrack(
                        nodeId = trackObj.optString("nodeId", ""),
                        property = trackObj.optString("property", "position"),
                        keyframes = keyframes
                    )
                )
            }
        }
        return AnimationClip(
            id = obj.optString("id", UUID.randomUUID().toString()),
            name = obj.optString("name", "Clip_01"),
            durationSec = obj.optDouble("durationSec", 2.0).toFloat(),
            fps = obj.optInt("fps", 30),
            loop = obj.optBoolean("loop", true),
            tracks = tracks
        )
    }


    private fun vec3ToJson(v: Vec3): JSONArray = JSONArray().apply {
        put(v.x.toDouble())
        put(v.y.toDouble())
        put(v.z.toDouble())
    }

    private fun jsonToVec3(arr: JSONArray?, fallback: Vec3): Vec3 {
        if (arr == null || arr.length() < 3) return fallback
        return Vec3(
            x = arr.optDouble(0, fallback.x.toDouble()).toFloat(),
            y = arr.optDouble(1, fallback.y.toDouble()).toFloat(),
            z = arr.optDouble(2, fallback.z.toDouble()).toFloat()
        )
    }

    private fun floatArrayToJson(values: FloatArray): JSONArray = JSONArray().apply {
        for (v in values) {
            put(if (v.isFinite()) v.toDouble() else 0.0)
        }
    }

    private fun jsonToFloatArray(arr: JSONArray?, fallback: FloatArray): FloatArray {
        if (arr == null) return fallback.copyOf()
        val out = FloatArray(arr.length())
        for (i in 0 until arr.length()) {
            out[i] = arr.optDouble(i, 0.0).toFloat()
        }
        return out
    }

    private fun intArrayToJson(values: IntArray): JSONArray = JSONArray().apply {
        for (v in values) {
            put(v)
        }
    }

    private fun jsonToIntArray(arr: JSONArray?): IntArray {
        if (arr == null) return IntArray(0)
        val out = IntArray(arr.length())
        for (i in 0 until arr.length()) {
            out[i] = arr.optInt(i, 0)
        }
        return out
    }

    fun sanitizeId(raw: String): String {
        val cleaned = raw.replace(Regex("[^A-Za-z0-9_-]"), "_").trim('_')
        return if (cleaned.isBlank() || cleaned == "." || cleaned == "..") {
            UUID.randomUUID().toString()
        } else {
            cleaned
        }
    }

    fun writeTextAtomically(target: File, content: String) {
        val parent = target.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tmp = File(parent, "${target.name}.${UUID.randomUUID()}.tmp")
        try {
            FileOutputStream(tmp).use { fos ->
                fos.write(content.toByteArray(Charsets.UTF_8))
                fos.flush()
                fos.fd.sync()
            }
            try {
                Files.move(
                    tmp.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(
                    tmp.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING
                )
            }
        } catch (t: Throwable) {
            tmp.delete()
            throw t
        }
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return try {
            enumValueOf<T>(raw)
        } catch (_: IllegalArgumentException) {
            fallback
        }
    }
}
