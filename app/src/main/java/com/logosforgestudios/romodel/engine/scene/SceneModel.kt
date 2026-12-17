package com.logosforgestudios.romodel.engine.scene

import com.logosforgestudios.romodel.engine.math.AABB
import com.logosforgestudios.romodel.engine.math.Mat4
import com.logosforgestudios.romodel.engine.math.Quat
import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.nativebridge.NativeMeshEngine
import java.util.UUID
import kotlin.math.sqrt

enum class NodeType {
    MESH,
    LIGHT,
    CAMERA,
    BONE,
    EMPTY
}

enum class LightKind {
    DIRECTIONAL,
    POINT,
    SPOT,
    AREA,
    HEMISPHERE
}

enum class RenderEngine {
    FILAMENT_AUTO,
    FILAMENT_VULKAN,
    FILAMENT_OPENGL;

    companion object {
        @Deprecated("Use FILAMENT_AUTO", ReplaceWith("FILAMENT_AUTO"))
        val FILAMENT: RenderEngine get() = FILAMENT_AUTO

        @Deprecated("Use FILAMENT_OPENGL", ReplaceWith("FILAMENT_OPENGL"))
        val OPENGL_ES3: RenderEngine get() = FILAMENT_OPENGL
    }
}

enum class ToneMappingMode {
    ACES_FILMIC,
    AGX,
    FILMIC,
    PBR_NEUTRAL,
    GT7,
    GENERIC,
    LINEAR
}

enum class FilamentQuality {
    LOW,
    MEDIUM,
    HIGH,
    ULTRA
}

enum class FilamentShadowType {
    PCF,
    VSM,
    DPCF,
    PCSS
}

enum class FilamentAoType {
    SAO,
    GTAO
}

enum class FilamentBloomBlendMode {
    ADD,
    INTERPOLATE
}

enum class EnvironmentPreset {
    STUDIO_NEUTRAL,
    SUNSET_WARM,
    CYBERPUNK_NEON,
    NIGHT_MOON,
    OVERCAST_SOFT
}

data class PostProcessSettings(
    val enabled: Boolean = true,

    val ambientIntensity: Float = 1.0f,
    val environmentPreset: EnvironmentPreset = EnvironmentPreset.STUDIO_NEUTRAL,
    val showSkybox: Boolean = false,

    val toneMapping: ToneMappingMode = ToneMappingMode.ACES_FILMIC,
    val colorGradingQuality: FilamentQuality = FilamentQuality.MEDIUM,
    val exposure: Float = 1.05f,
    val contrast: Float = 1.02f,
    val saturation: Float = 1.04f,
    val vibrance: Float = 1.0f,
    val temperature: Float = 0.0f,
    val tint: Float = 0.0f,
    val nightAdaptation: Float = 0.0f,
    val luminanceScaling: Boolean = false,
    val gamutMapping: Boolean = false,

    val bloomEnabled: Boolean = true,
    val bloomStrength: Float = 0.22f,
    val bloomThreshold: Boolean = true,
    val bloomHighlight: Float = 1000.0f,
    val bloomLevels: Int = 6,
    val bloomResolution: Int = 360,
    val bloomQuality: FilamentQuality = FilamentQuality.LOW,
    val bloomBlendMode: FilamentBloomBlendMode = FilamentBloomBlendMode.ADD,
    val bloomLensFlare: Boolean = false,
    val bloomStarburst: Boolean = true,
    val bloomChromaticAberration: Float = 0.005f,
    val bloomGhostCount: Int = 4,
    val bloomHaloRadius: Float = 0.4f,
    val bloomHaloThickness: Float = 0.1f,

    val ssaoEnabled: Boolean = true,
    val aoType: FilamentAoType = FilamentAoType.SAO,
    val ssaoQuality: FilamentQuality = FilamentQuality.MEDIUM,
    val ssaoLowPassFilter: FilamentQuality = FilamentQuality.HIGH,
    val ssaoUpsampling: FilamentQuality = FilamentQuality.HIGH,
    val ssaoRadius: Float = 0.35f,
    val ssaoIntensity: Float = 0.85f,
    val ssaoPower: Float = 1.0f,
    val ssaoBias: Float = 0.025f,
    val ssaoBilateralThreshold: Float = 0.08f,
    val ssaoMinHorizonAngleRad: Float = 0.14f,
    val ssaoResolution: Float = 0.5f,
    val ssaoBentNormals: Boolean = false,
    val ssctEnabled: Boolean = false,
    val ssctIntensity: Float = 0.8f,

    val dofEnabled: Boolean = false,
    val dofCocScale: Float = 1.0f,
    val dofMaxApertureDiameter: Float = 0.01f,
    val dofNativeResolution: Boolean = false,

    val ssrEnabled: Boolean = false,
    val ssrThickness: Float = 0.1f,
    val ssrBias: Float = 0.01f,
    val ssrMaxDistance: Float = 6.0f,
    val ssrStride: Float = 2.0f,
    val screenSpaceRefraction: Boolean = true,

    val shadowingEnabled: Boolean = true,
    val shadowType: FilamentShadowType = FilamentShadowType.DPCF,
    val softShadowPenumbraScale: Float = 1.0f,
    val softShadowPenumbraRatioScale: Float = 1.0f,
    val vsmLightBleedReduction: Float = 0.15f,
    val vsmAnisotropy: Int = 0,
    val vsmMipmapping: Boolean = false,
    val vsmHighPrecision: Boolean = false,

    val vignetteEnabled: Boolean = false,
    val vignetteStrength: Float = 0.22f,
    val vignetteMidPoint: Float = 0.5f,
    val vignetteRoundness: Float = 0.5f,
    val vignetteFeather: Float = 0.5f,

    val fogEnabled: Boolean = false,
    val fogDensity: Float = 0.18f,
    val fogDistance: Float = 0.5f,
    val fogCutOffDistance: Float = 10000.0f,
    val fogHeight: Float = 3.0f,
    val fogHeightFalloff: Float = 0.05f,
    val fogMaxOpacity: Float = 0.95f,
    val fogColorFromIbl: Boolean = false,
    val fogInScatteringStart: Float = 0.0f,
    val fogInScatteringSize: Float = -1.0f,
    val fogColor: FloatArray = floatArrayOf(0.45f, 0.52f, 0.64f),

    val fxaaEnabled: Boolean = true,
    val msaaEnabled: Boolean = false,
    val msaaSampleCount: Int = 4,
    val msaaCustomResolve: Boolean = false,
    val taaEnabled: Boolean = false,
    val taaFeedback: Float = 0.12f,
    val taaSharpness: Float = 0.0f,
    val taaPreventFlickering: Boolean = false,
    val taaHistoryReprojection: Boolean = true,
    val ditheringEnabled: Boolean = true,
    val guardBandEnabled: Boolean = false,
    val frustumCullingEnabled: Boolean = true,
    val hdrQuality: FilamentQuality = FilamentQuality.MEDIUM
) {
    fun deepCopy(): PostProcessSettings = copy(fogColor = fogColor.copyOf())

    fun vulkanSafeCopy(): PostProcessSettings = copy(
        showSkybox = false,
        colorGradingQuality = FilamentQuality.LOW,
        bloomEnabled = false,
        bloomStarburst = false,
        bloomChromaticAberration = 0f,
        ssaoEnabled = false,
        ssctEnabled = false,
        dofEnabled = false,
        ssrEnabled = false,
        screenSpaceRefraction = false,
        shadowType = FilamentShadowType.PCF,
        vignetteEnabled = false,
        fogEnabled = false,
        msaaEnabled = false,
        msaaSampleCount = 0,
        msaaCustomResolve = false,
        taaEnabled = false,
        ditheringEnabled = false,
        guardBandEnabled = false,
        hdrQuality = FilamentQuality.LOW,
        fogColor = fogColor.copyOf()
    )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PostProcessSettings) return false
        return enabled == other.enabled &&
            ambientIntensity == other.ambientIntensity &&
            environmentPreset == other.environmentPreset &&
            showSkybox == other.showSkybox &&
            toneMapping == other.toneMapping &&
            colorGradingQuality == other.colorGradingQuality &&
            exposure == other.exposure &&
            contrast == other.contrast &&
            saturation == other.saturation &&
            vibrance == other.vibrance &&
            temperature == other.temperature &&
            tint == other.tint &&
            nightAdaptation == other.nightAdaptation &&
            luminanceScaling == other.luminanceScaling &&
            gamutMapping == other.gamutMapping &&
            bloomEnabled == other.bloomEnabled &&
            bloomStrength == other.bloomStrength &&
            bloomThreshold == other.bloomThreshold &&
            bloomHighlight == other.bloomHighlight &&
            bloomLevels == other.bloomLevels &&
            bloomResolution == other.bloomResolution &&
            bloomQuality == other.bloomQuality &&
            bloomBlendMode == other.bloomBlendMode &&
            bloomLensFlare == other.bloomLensFlare &&
            bloomStarburst == other.bloomStarburst &&
            bloomChromaticAberration == other.bloomChromaticAberration &&
            bloomGhostCount == other.bloomGhostCount &&
            bloomHaloRadius == other.bloomHaloRadius &&
            bloomHaloThickness == other.bloomHaloThickness &&
            ssaoEnabled == other.ssaoEnabled &&
            aoType == other.aoType &&
            ssaoQuality == other.ssaoQuality &&
            ssaoLowPassFilter == other.ssaoLowPassFilter &&
            ssaoUpsampling == other.ssaoUpsampling &&
            ssaoRadius == other.ssaoRadius &&
            ssaoIntensity == other.ssaoIntensity &&
            ssaoPower == other.ssaoPower &&
            ssaoBias == other.ssaoBias &&
            ssaoBilateralThreshold == other.ssaoBilateralThreshold &&
            ssaoMinHorizonAngleRad == other.ssaoMinHorizonAngleRad &&
            ssaoResolution == other.ssaoResolution &&
            ssaoBentNormals == other.ssaoBentNormals &&
            ssctEnabled == other.ssctEnabled &&
            ssctIntensity == other.ssctIntensity &&
            dofEnabled == other.dofEnabled &&
            dofCocScale == other.dofCocScale &&
            dofMaxApertureDiameter == other.dofMaxApertureDiameter &&
            dofNativeResolution == other.dofNativeResolution &&
            ssrEnabled == other.ssrEnabled &&
            ssrThickness == other.ssrThickness &&
            ssrBias == other.ssrBias &&
            ssrMaxDistance == other.ssrMaxDistance &&
            ssrStride == other.ssrStride &&
            screenSpaceRefraction == other.screenSpaceRefraction &&
            shadowingEnabled == other.shadowingEnabled &&
            shadowType == other.shadowType &&
            softShadowPenumbraScale == other.softShadowPenumbraScale &&
            softShadowPenumbraRatioScale == other.softShadowPenumbraRatioScale &&
            vsmLightBleedReduction == other.vsmLightBleedReduction &&
            vsmAnisotropy == other.vsmAnisotropy &&
            vsmMipmapping == other.vsmMipmapping &&
            vsmHighPrecision == other.vsmHighPrecision &&
            vignetteEnabled == other.vignetteEnabled &&
            vignetteStrength == other.vignetteStrength &&
            vignetteMidPoint == other.vignetteMidPoint &&
            vignetteRoundness == other.vignetteRoundness &&
            vignetteFeather == other.vignetteFeather &&
            fogEnabled == other.fogEnabled &&
            fogDensity == other.fogDensity &&
            fogDistance == other.fogDistance &&
            fogCutOffDistance == other.fogCutOffDistance &&
            fogHeight == other.fogHeight &&
            fogHeightFalloff == other.fogHeightFalloff &&
            fogMaxOpacity == other.fogMaxOpacity &&
            fogColorFromIbl == other.fogColorFromIbl &&
            fogInScatteringStart == other.fogInScatteringStart &&
            fogInScatteringSize == other.fogInScatteringSize &&
            fogColor.contentEquals(other.fogColor) &&
            fxaaEnabled == other.fxaaEnabled &&
            msaaEnabled == other.msaaEnabled &&
            msaaSampleCount == other.msaaSampleCount &&
            msaaCustomResolve == other.msaaCustomResolve &&
            taaEnabled == other.taaEnabled &&
            taaFeedback == other.taaFeedback &&
            taaSharpness == other.taaSharpness &&
            taaPreventFlickering == other.taaPreventFlickering &&
            taaHistoryReprojection == other.taaHistoryReprojection &&
            ditheringEnabled == other.ditheringEnabled &&
            guardBandEnabled == other.guardBandEnabled &&
            frustumCullingEnabled == other.frustumCullingEnabled &&
            hdrQuality == other.hdrQuality
    }

    override fun hashCode(): Int {
        var r = enabled.hashCode()
        r = 31 * r + toneMapping.hashCode()
        r = 31 * r + exposure.hashCode()
        r = 31 * r + contrast.hashCode()
        r = 31 * r + saturation.hashCode()
        r = 31 * r + vibrance.hashCode()
        r = 31 * r + temperature.hashCode()
        r = 31 * r + tint.hashCode()
        r = 31 * r + bloomEnabled.hashCode()
        r = 31 * r + bloomStrength.hashCode()
        r = 31 * r + bloomLensFlare.hashCode()
        r = 31 * r + ssaoEnabled.hashCode()
        r = 31 * r + aoType.hashCode()
        r = 31 * r + ssaoQuality.hashCode()
        r = 31 * r + ssaoBias.hashCode()
        r = 31 * r + ssaoIntensity.hashCode()
        r = 31 * r + dofEnabled.hashCode()
        r = 31 * r + ssrEnabled.hashCode()
        r = 31 * r + shadowingEnabled.hashCode()
        r = 31 * r + shadowType.hashCode()
        r = 31 * r + vignetteEnabled.hashCode()
        r = 31 * r + vignetteStrength.hashCode()
        r = 31 * r + fogEnabled.hashCode()
        r = 31 * r + fogColor.contentHashCode()
        r = 31 * r + fxaaEnabled.hashCode()
        r = 31 * r + msaaEnabled.hashCode()
        r = 31 * r + msaaSampleCount
        r = 31 * r + taaEnabled.hashCode()
        r = 31 * r + ditheringEnabled.hashCode()
        r = 31 * r + guardBandEnabled.hashCode()
        r = 31 * r + frustumCullingEnabled.hashCode()
        r = 31 * r + hdrQuality.hashCode()
        r = 31 * r + showSkybox.hashCode()
        r = 31 * r + environmentPreset.hashCode()
        return r
    }
}

enum class ShadingMode {
    SOLID,
    PBR,
    MATCAP,
    WIREFRAME,
    XRAY
}

enum class InteractionMode {
    OBJECT,
    EDIT_VERTEX,
    EDIT_EDGE,
    EDIT_FACE,
    SCULPT,
    SCALP,
    POSE
}

enum class GizmoTool {
    SELECT,
    MOVE,
    ROTATE,
    SCALE
}

enum class SculptBrush {
    DRAW,
    CLAY,
    GRAB,
    INFLATE,
    PINCH,
    SMOOTH,
    CREASE,
    FLATTEN
}

enum class SculptFalloff {
    SMOOTH,
    SHARP,
    CONSTANT
}

enum class MaterialAlphaMode {
    OPAQUE,
    MASK,
    BLEND
}

enum class EasingType {
    LINEAR,
    EASE_IN,
    EASE_OUT,
    EASE_IN_OUT,
    STEP
}

enum class UnitSystem {
    METERS,
    STUDS
}

enum class ThemePreset {
    DYNAMIC_MATERIAL_YOU,
    STUDIO_DARK,
    AMOLED_DARK,
    DESKTOP,
    PRO_STUDIO
}

data class Transform(
    val position: Vec3 = Vec3.ZERO,
    val rotationDeg: Vec3 = Vec3.ZERO,
    val scale: Vec3 = Vec3.ONE
) {
    fun toMatrix(): Mat4 = Mat4.fromTRS(position, Quat.fromEulerDegrees(rotationDeg.x, rotationDeg.y, rotationDeg.z), scale)

    fun deepCopy(): Transform = Transform(
        position = Vec3(position.x, position.y, position.z),
        rotationDeg = Vec3(rotationDeg.x, rotationDeg.y, rotationDeg.z),
        scale = Vec3(scale.x, scale.y, scale.z)
    )
}

data class MaterialData(
    val name: String = "DefaultMaterial",
    val baseColor: FloatArray = floatArrayOf(0.78f, 0.80f, 0.84f, 1.0f),
    val metallic: Float = 0.0f,
    val roughness: Float = 0.55f,
    val emissiveColor: FloatArray = floatArrayOf(0.0f, 0.0f, 0.0f),
    val emissiveStrength: Float = 0.0f,
    val opacity: Float = 1.0f,
    val alphaMode: MaterialAlphaMode = MaterialAlphaMode.OPAQUE,
    val alphaCutoff: Float = 0.5f,
    val doubleSided: Boolean = false,
    val unshaded: Boolean = false,
    val normalScale: Float = 1.0f,
    val aoStrength: Float = 1.0f,
    val uvScaleX: Float = 1.0f,
    val uvScaleY: Float = 1.0f,
    val uvOffsetX: Float = 0.0f,
    val uvOffsetY: Float = 0.0f,
    val castShadows: Boolean = true,
    val receiveShadows: Boolean = true,
    val albedoTextureUri: String? = null,
    val normalTextureUri: String? = null,
    val roughnessTextureUri: String? = null,
    val metallicTextureUri: String? = null,
    val aoTextureUri: String? = null,
    val emissiveTextureUri: String? = null
) {
    fun deepCopy(): MaterialData = copy(
        baseColor = baseColor.copyOf(),
        emissiveColor = emissiveColor.copyOf()
    )

    fun sanitized(): MaterialData {
        fun finite(value: Float, fallback: Float): Float = if (value.isFinite()) value else fallback
        fun unit(value: Float, fallback: Float): Float = finite(value, fallback).coerceIn(0f, 1f)
        fun color(values: FloatArray, defaults: FloatArray): FloatArray =
            FloatArray(defaults.size) { index -> unit(values.getOrElse(index) { defaults[index] }, defaults[index]) }
        val cleanOpacity = unit(opacity, 1f)
        val cleanAlpha = unit(baseColor.getOrElse(3) { 1f }, 1f)
        val resolvedMode = when {
            alphaMode == MaterialAlphaMode.MASK -> MaterialAlphaMode.MASK
            alphaMode == MaterialAlphaMode.BLEND || cleanOpacity * cleanAlpha < 0.999f -> MaterialAlphaMode.BLEND
            else -> MaterialAlphaMode.OPAQUE
        }
        fun uri(value: String?): String? = value?.trim()?.takeIf { it.isNotEmpty() }
        return copy(
            name = name.trim().ifBlank { "DefaultMaterial" },
            baseColor = color(baseColor, floatArrayOf(0.78f, 0.80f, 0.84f, 1f)),
            metallic = unit(metallic, 0f),
            roughness = unit(roughness, 0.55f),
            emissiveColor = color(emissiveColor, floatArrayOf(0f, 0f, 0f)),
            emissiveStrength = finite(emissiveStrength, 0f).coerceIn(0f, 32f),
            opacity = cleanOpacity,
            alphaMode = resolvedMode,
            alphaCutoff = unit(alphaCutoff, 0.5f),
            normalScale = finite(normalScale, 1f).coerceIn(0f, 4f),
            aoStrength = unit(aoStrength, 1f),
            uvScaleX = finite(uvScaleX, 1f).coerceIn(-64f, 64f),
            uvScaleY = finite(uvScaleY, 1f).coerceIn(-64f, 64f),
            uvOffsetX = finite(uvOffsetX, 0f).coerceIn(-64f, 64f),
            uvOffsetY = finite(uvOffsetY, 0f).coerceIn(-64f, 64f),
            albedoTextureUri = uri(albedoTextureUri),
            normalTextureUri = uri(normalTextureUri),
            roughnessTextureUri = uri(roughnessTextureUri),
            metallicTextureUri = uri(metallicTextureUri),
            aoTextureUri = uri(aoTextureUri),
            emissiveTextureUri = uri(emissiveTextureUri)
        )
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MaterialData) return false
        return name == other.name &&
            baseColor.contentEquals(other.baseColor) &&
            metallic == other.metallic &&
            roughness == other.roughness &&
            emissiveColor.contentEquals(other.emissiveColor) &&
            emissiveStrength == other.emissiveStrength &&
            opacity == other.opacity &&
            alphaMode == other.alphaMode &&
            alphaCutoff == other.alphaCutoff &&
            doubleSided == other.doubleSided &&
            unshaded == other.unshaded &&
            normalScale == other.normalScale &&
            aoStrength == other.aoStrength &&
            uvScaleX == other.uvScaleX &&
            uvScaleY == other.uvScaleY &&
            uvOffsetX == other.uvOffsetX &&
            uvOffsetY == other.uvOffsetY &&
            castShadows == other.castShadows &&
            receiveShadows == other.receiveShadows &&
            albedoTextureUri == other.albedoTextureUri &&
            normalTextureUri == other.normalTextureUri &&
            roughnessTextureUri == other.roughnessTextureUri &&
            metallicTextureUri == other.metallicTextureUri &&
            aoTextureUri == other.aoTextureUri &&
            emissiveTextureUri == other.emissiveTextureUri
    }

    override fun hashCode(): Int {
        var result = name.hashCode()
        result = 31 * result + baseColor.contentHashCode()
        result = 31 * result + metallic.hashCode()
        result = 31 * result + roughness.hashCode()
        result = 31 * result + emissiveColor.contentHashCode()
        result = 31 * result + emissiveStrength.hashCode()
        result = 31 * result + opacity.hashCode()
        result = 31 * result + alphaMode.hashCode()
        result = 31 * result + alphaCutoff.hashCode()
        result = 31 * result + doubleSided.hashCode()
        result = 31 * result + unshaded.hashCode()
        result = 31 * result + normalScale.hashCode()
        result = 31 * result + aoStrength.hashCode()
        result = 31 * result + uvScaleX.hashCode()
        result = 31 * result + uvScaleY.hashCode()
        result = 31 * result + uvOffsetX.hashCode()
        result = 31 * result + uvOffsetY.hashCode()
        result = 31 * result + castShadows.hashCode()
        result = 31 * result + receiveShadows.hashCode()
        result = 31 * result + (albedoTextureUri?.hashCode() ?: 0)
        result = 31 * result + (normalTextureUri?.hashCode() ?: 0)
        result = 31 * result + (roughnessTextureUri?.hashCode() ?: 0)
        result = 31 * result + (metallicTextureUri?.hashCode() ?: 0)
        result = 31 * result + (aoTextureUri?.hashCode() ?: 0)
        result = 31 * result + (emissiveTextureUri?.hashCode() ?: 0)
        return result
    }
}


enum class MaterialPresetKind {
    PLASTIC,
    METAL,
    GLASS,
    CLAY,
    NEON
}

object MaterialMath {
    fun metallicRoughnessFactors(material: MaterialData): Pair<Float, Float> {
        val clean = material.sanitized()
        return clean.metallic to clean.roughness
    }

    fun emissiveFactor(material: MaterialData, hasEmissiveTexture: Boolean): FloatArray {
        val clean = material.sanitized()
        val scale = minOf(clean.emissiveStrength, 1f)
        return FloatArray(3) { index -> clean.emissiveColor[index] * scale }
    }

    fun emissiveStrength(material: MaterialData): Float = material.sanitized().emissiveStrength

    fun applyPreset(material: MaterialData, preset: MaterialPresetKind): MaterialData {
        val clean = material.sanitized()
        val reset = clean.copy(
            name = preset.name.lowercase().replaceFirstChar { it.uppercase() },
            emissiveColor = floatArrayOf(0f, 0f, 0f),
            emissiveStrength = 0f,
            opacity = 1f,
            alphaMode = MaterialAlphaMode.OPAQUE,
            alphaCutoff = 0.5f,
            doubleSided = false,
            unshaded = false,
            albedoTextureUri = null,
            normalTextureUri = null,
            roughnessTextureUri = null,
            metallicTextureUri = null,
            aoTextureUri = null,
            emissiveTextureUri = null
        )
        return when (preset) {
            MaterialPresetKind.PLASTIC -> reset.copy(metallic = 0f, roughness = 0.35f)
            MaterialPresetKind.METAL -> reset.copy(metallic = 0.92f, roughness = 0.24f)
            MaterialPresetKind.GLASS -> reset.copy(
                metallic = 0f,
                roughness = 0.08f,
                opacity = 0.28f,
                alphaMode = MaterialAlphaMode.BLEND,
                doubleSided = true
            )
            MaterialPresetKind.CLAY -> reset.copy(metallic = 0f, roughness = 0.88f)
            MaterialPresetKind.NEON -> reset.copy(
                metallic = 0f,
                roughness = 0.2f,
                emissiveColor = floatArrayOf(0.25f, 0.72f, 1f),
                emissiveStrength = 2.2f
            )
        }.sanitized()
    }

    fun matchesPreset(material: MaterialData, preset: MaterialPresetKind): Boolean {
        val applied = applyPreset(material, preset)
        val clean = material.sanitized()
        return clean.name == applied.name &&
            clean.metallic == applied.metallic &&
            clean.roughness == applied.roughness &&
            clean.emissiveColor.contentEquals(applied.emissiveColor) &&
            clean.emissiveStrength == applied.emissiveStrength &&
            clean.opacity == applied.opacity &&
            clean.alphaMode == applied.alphaMode &&
            clean.doubleSided == applied.doubleSided &&
            clean.unshaded == applied.unshaded &&
            clean.albedoTextureUri == applied.albedoTextureUri &&
            clean.normalTextureUri == applied.normalTextureUri &&
            clean.roughnessTextureUri == applied.roughnessTextureUri &&
            clean.metallicTextureUri == applied.metallicTextureUri &&
            clean.aoTextureUri == applied.aoTextureUri &&
            clean.emissiveTextureUri == applied.emissiveTextureUri
    }

    fun hueShift(rgb: FloatArray, hueDegrees: Float): FloatArray {
        val r = rgb.getOrElse(0) { 0.8f }.let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0.8f }
        val g = rgb.getOrElse(1) { 0.8f }.let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0.8f }
        val b = rgb.getOrElse(2) { 0.8f }.let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0.8f }
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val delta = max - min
        if (max <= 0f || delta <= 0.001f) return floatArrayOf(r, g, b)
        val saturation = delta / max
        val hue = ((hueDegrees % 360f) + 360f) % 360f
        val chroma = max * saturation
        val x = chroma * (1f - kotlin.math.abs((hue / 60f) % 2f - 1f))
        val m = max - chroma
        val (rr, gg, bb) = when {
            hue < 60f -> Triple(chroma, x, 0f)
            hue < 120f -> Triple(x, chroma, 0f)
            hue < 180f -> Triple(0f, chroma, x)
            hue < 240f -> Triple(0f, x, chroma)
            hue < 300f -> Triple(x, 0f, chroma)
            else -> Triple(chroma, 0f, x)
        }
        return floatArrayOf(rr + m, gg + m, bb + m)
    }

    fun undoLabel(nodeId: String, before: MaterialData, after: MaterialData): String {
        val fields = ArrayList<String>()
        if (before.name != after.name) fields.add("name")
        if (!before.baseColor.contentEquals(after.baseColor)) fields.add("baseColor")
        if (before.metallic != after.metallic) fields.add("metallic")
        if (before.roughness != after.roughness) fields.add("roughness")
        if (!before.emissiveColor.contentEquals(after.emissiveColor) || before.emissiveStrength != after.emissiveStrength) fields.add("emissive")
        if (before.opacity != after.opacity || before.alphaMode != after.alphaMode || before.alphaCutoff != after.alphaCutoff) fields.add("alpha")
        if (before.doubleSided != after.doubleSided || before.unshaded != after.unshaded) fields.add("shading")
        if (before.normalScale != after.normalScale || before.aoStrength != after.aoStrength) fields.add("maps")
        if (before.uvScaleX != after.uvScaleX || before.uvScaleY != after.uvScaleY || before.uvOffsetX != after.uvOffsetX || before.uvOffsetY != after.uvOffsetY) fields.add("uv")
        if (before.castShadows != after.castShadows || before.receiveShadows != after.receiveShadows) fields.add("shadows")
        if (
            before.albedoTextureUri != after.albedoTextureUri ||
            before.normalTextureUri != after.normalTextureUri ||
            before.roughnessTextureUri != after.roughnessTextureUri ||
            before.metallicTextureUri != after.metallicTextureUri ||
            before.aoTextureUri != after.aoTextureUri ||
            before.emissiveTextureUri != after.emissiveTextureUri
        ) fields.add("textures")
        return "Edit Material $nodeId ${if (fields.isEmpty()) "none" else fields.joinToString("+")}"
    }
}

data class VertexWeight(
    val boneId: String,
    val weight: Float
)

data class MeshData(
    val vertices: FloatArray,
    val normals: FloatArray,
    val uvs: FloatArray,
    val indices: IntArray,
    val vertexColors: FloatArray? = null,
    val weights: Map<Int, List<VertexWeight>> = emptyMap(),
    val hairDensity: FloatArray? = null
) {
    val vertexCount: Int
        get() = vertices.size / 3

    val triangleCount: Int
        get() = indices.size / 3

    fun recomputeNormals(): MeshData {
        if (vertices.isEmpty()) return deepCopy()
        try {
            val nativeNormals: Any? = NativeMeshEngine.recomputeNormals(vertices, indices)
            if (nativeNormals is FloatArray && nativeNormals.size == vertices.size) {
                return copy(normals = nativeNormals)
            }
        } catch (_: Throwable) {

        }
        return copy(normals = computeSmoothNormalsKotlin(vertices, indices))
    }

    fun computeAABB(): AABB {
        val count = vertexCount
        if (count <= 0) return AABB(Vec3.ZERO, Vec3.ZERO)
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY
        var i = 0
        while (i + 2 < vertices.size) {
            val x = vertices[i]
            val y = vertices[i + 1]
            val z = vertices[i + 2]
            if (x < minX) minX = x
            if (y < minY) minY = y
            if (z < minZ) minZ = z
            if (x > maxX) maxX = x
            if (y > maxY) maxY = y
            if (z > maxZ) maxZ = z
            i += 3
        }
        return AABB(Vec3(minX, minY, minZ), Vec3(maxX, maxY, maxZ))
    }

    fun deepCopy(): MeshData = MeshData(
        vertices = vertices.copyOf(),
        normals = normals.copyOf(),
        uvs = uvs.copyOf(),
        indices = indices.copyOf(),
        vertexColors = vertexColors?.copyOf(),
        weights = weights.mapValues { (_, list) -> list.map { it.copy() } },
        hairDensity = hairDensity?.copyOf()
    )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MeshData) return false
        return vertices.contentEquals(other.vertices) &&
            normals.contentEquals(other.normals) &&
            uvs.contentEquals(other.uvs) &&
            indices.contentEquals(other.indices) &&
            ((vertexColors == null && other.vertexColors == null) ||
                (vertexColors != null && other.vertexColors != null && vertexColors.contentEquals(other.vertexColors))) &&
            weights == other.weights &&
            ((hairDensity == null && other.hairDensity == null) ||
                (hairDensity != null && other.hairDensity != null && hairDensity.contentEquals(other.hairDensity)))
    }

    override fun hashCode(): Int {
        var result = vertices.contentHashCode()
        result = 31 * result + normals.contentHashCode()
        result = 31 * result + uvs.contentHashCode()
        result = 31 * result + indices.contentHashCode()
        result = 31 * result + (vertexColors?.contentHashCode() ?: 0)
        result = 31 * result + weights.hashCode()
        result = 31 * result + (hairDensity?.contentHashCode() ?: 0)
        return result
    }

    companion object {
        internal fun computeSmoothNormalsKotlin(vertices: FloatArray, indices: IntArray): FloatArray {
            val out = FloatArray(vertices.size)
            val vCount = vertices.size / 3
            var t = 0
            while (t + 2 < indices.size) {
                val i0 = indices[t]
                val i1 = indices[t + 1]
                val i2 = indices[t + 2]
                t += 3
                if (i0 !in 0 until vCount || i1 !in 0 until vCount || i2 !in 0 until vCount) continue

                val p0 = i0 * 3
                val p1 = i1 * 3
                val p2 = i2 * 3

                val e1x = vertices[p1] - vertices[p0]
                val e1y = vertices[p1 + 1] - vertices[p0 + 1]
                val e1z = vertices[p1 + 2] - vertices[p0 + 2]

                val e2x = vertices[p2] - vertices[p0]
                val e2y = vertices[p2 + 1] - vertices[p0 + 1]
                val e2z = vertices[p2 + 2] - vertices[p0 + 2]

                val nx = e1y * e2z - e1z * e2y
                val ny = e1z * e2x - e1x * e2z
                val nz = e1x * e2y - e1y * e2x

                out[p0] += nx; out[p0 + 1] += ny; out[p0 + 2] += nz
                out[p1] += nx; out[p1 + 1] += ny; out[p1 + 2] += nz
                out[p2] += nx; out[p2 + 1] += ny; out[p2 + 2] += nz
            }

            var v = 0
            while (v + 2 < out.size) {
                val nx = out[v]
                val ny = out[v + 1]
                val nz = out[v + 2]
                val len = sqrt(nx * nx + ny * ny + nz * nz)
                if (len > 1e-8f) {
                    val inv = 1f / len
                    out[v] = nx * inv
                    out[v + 1] = ny * inv
                    out[v + 2] = nz * inv
                } else {
                    out[v] = 0f
                    out[v + 1] = 1f
                    out[v + 2] = 0f
                }
                v += 3
            }
            return out
        }
    }
}

data class LightData(
    val kind: LightKind = LightKind.DIRECTIONAL,
    val color: FloatArray = floatArrayOf(1.0f, 0.98f, 0.94f),
    val intensity: Float = 1.5f,
    val range: Float = 20.0f,
    val spotInnerAngleDeg: Float = 25.0f,
    val spotOuterAngleDeg: Float = 45.0f,
    val castShadows: Boolean = true,
    val shadowBias: Float = 0.0008f,
    val shadowNormalBias: Float = 0.55f,
    val shadowFar: Float = 26.0f
) {
    fun deepCopy(): LightData = copy(color = color.copyOf())

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LightData) return false
        return kind == other.kind &&
            color.contentEquals(other.color) &&
            intensity == other.intensity &&
            range == other.range &&
            spotInnerAngleDeg == other.spotInnerAngleDeg &&
            spotOuterAngleDeg == other.spotOuterAngleDeg &&
            castShadows == other.castShadows &&
            shadowBias == other.shadowBias &&
            shadowNormalBias == other.shadowNormalBias &&
            shadowFar == other.shadowFar
    }

    override fun hashCode(): Int {
        var result = kind.hashCode()
        result = 31 * result + color.contentHashCode()
        result = 31 * result + intensity.hashCode()
        result = 31 * result + range.hashCode()
        result = 31 * result + spotInnerAngleDeg.hashCode()
        result = 31 * result + spotOuterAngleDeg.hashCode()
        result = 31 * result + castShadows.hashCode()
        result = 31 * result + shadowBias.hashCode()
        result = 31 * result + shadowNormalBias.hashCode()
        result = 31 * result + shadowFar.hashCode()
        return result
    }
}

data class BoneData(
    val length: Float = 0.5f,
    val headOffset: Vec3 = Vec3.ZERO,
    val tailOffset: Vec3 = Vec3(0f, 0.5f, 0f),
    val rollDeg: Float = 0f,
    val restPosition: Vec3 = Vec3.ZERO,
    val restRotationDeg: Vec3 = Vec3.ZERO,
    val rigTag: String? = null
) {
    fun deepCopy(): BoneData = copy(
        headOffset = Vec3(headOffset.x, headOffset.y, headOffset.z),
        tailOffset = Vec3(tailOffset.x, tailOffset.y, tailOffset.z),
        restPosition = Vec3(restPosition.x, restPosition.y, restPosition.z),
        restRotationDeg = Vec3(restRotationDeg.x, restRotationDeg.y, restRotationDeg.z)
    )
}

data class SceneNode(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val type: NodeType = NodeType.MESH,
    val parentId: String? = null,
    val transform: Transform = Transform(),
    val visible: Boolean = true,
    val locked: Boolean = false,
    val mesh: MeshData? = null,
    val material: MaterialData = MaterialData(),
    val light: LightData? = null,
    val bone: BoneData? = null,
    val metadata: Map<String, String> = emptyMap()
) {
    fun deepCopy(newId: String = id): SceneNode = SceneNode(
        id = newId,
        name = name,
        type = type,
        parentId = parentId,
        transform = transform.deepCopy(),
        visible = visible,
        locked = locked,
        mesh = mesh?.deepCopy(),
        material = material.deepCopy(),
        light = light?.deepCopy(),
        bone = bone?.deepCopy(),
        metadata = metadata.toMap()
    )
}

data class Keyframe(
    val timeSec: Float,
    val value: Vec3,
    val easing: EasingType = EasingType.LINEAR
)

data class AnimationTrack(
    val nodeId: String,
    val property: String,
    val keyframes: List<Keyframe> = emptyList()
)

data class AnimationClip(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Clip_01",
    val durationSec: Float = 2.0f,
    val fps: Int = 30,
    val loop: Boolean = true,
    val tracks: List<AnimationTrack> = emptyList()
)

data class ProjectMetadata(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Untitled Scene",
    val author: String = "",
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val modifiedAtEpochMs: Long = System.currentTimeMillis(),
    val schemaVersion: Int = 2,
    val unitSystem: UnitSystem = UnitSystem.METERS,
    val objectCount: Int = 0
)

data class VfxEmitterRecord(
    val id: String,
    val presetName: String,
    val position: Vec3 = Vec3(0f, 0.5f, 0f),
    val attachedNodeId: String? = null,
    val isPlaying: Boolean = true
)

data class StudioScene(
    val metadata: ProjectMetadata = ProjectMetadata(),
    val nodes: List<SceneNode> = emptyList(),
    val clips: List<AnimationClip> = emptyList(),
    val activeClipId: String? = null,
    val ambientColor: FloatArray = floatArrayOf(0.18f, 0.20f, 0.24f),
    val backgroundColor: FloatArray = floatArrayOf(0.157f, 0.165f, 0.180f),
    val postProcess: PostProcessSettings = PostProcessSettings(),
    val vfxEmitters: List<VfxEmitterRecord> = emptyList()
) {
    fun findNode(id: String): SceneNode? = nodes.firstOrNull { it.id == id }

    fun getChildren(parentId: String?): List<SceneNode> = nodes.filter { it.parentId == parentId }

    fun getWorldMatrix(nodeId: String): Mat4 {
        val chain = ArrayList<SceneNode>()
        val visited = HashSet<String>()
        var current = findNode(nodeId)
        while (current != null && visited.add(current.id)) {
            chain.add(current)
            val pid = current.parentId
            current = if (pid != null) findNode(pid) else null
        }
        if (chain.isEmpty()) {
            return Mat4.identity()
        }
        var world = chain.last().transform.toMatrix()
        for (i in chain.size - 2 downTo 0) {
            world = world * chain[i].transform.toMatrix()
        }
        return world
    }

    fun deepCopy(): StudioScene = StudioScene(
        metadata = metadata.copy(),
        nodes = nodes.map { it.deepCopy() },
        clips = clips.map { clip ->
            clip.copy(
                tracks = clip.tracks.map { track ->
                    track.copy(keyframes = track.keyframes.map { it.copy(value = Vec3(it.value.x, it.value.y, it.value.z)) })
                }
            )
        },
        activeClipId = activeClipId,
        ambientColor = ambientColor.copyOf(),
        backgroundColor = backgroundColor.copyOf(),
        postProcess = postProcess.deepCopy(),
        vfxEmitters = vfxEmitters.map { it.copy(position = Vec3(it.position.x, it.position.y, it.position.z)) }
    )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is StudioScene) return false
        return metadata == other.metadata &&
            nodes == other.nodes &&
            clips == other.clips &&
            activeClipId == other.activeClipId &&
            ambientColor.contentEquals(other.ambientColor) &&
            backgroundColor.contentEquals(other.backgroundColor) &&
            postProcess == other.postProcess &&
            vfxEmitters == other.vfxEmitters
    }

    override fun hashCode(): Int {
        var result = metadata.hashCode()
        result = 31 * result + nodes.hashCode()
        result = 31 * result + clips.hashCode()
        result = 31 * result + (activeClipId?.hashCode() ?: 0)
        result = 31 * result + ambientColor.contentHashCode()
        result = 31 * result + backgroundColor.contentHashCode()
        result = 31 * result + postProcess.hashCode()
        result = 31 * result + vfxEmitters.hashCode()
        return result
    }
}

data class StudioSettings(
    val unitSystem: UnitSystem = UnitSystem.METERS,
    val themePreset: ThemePreset = ThemePreset.STUDIO_DARK,
    val shadingMode: ShadingMode = ShadingMode.PBR,
    val showGrid: Boolean = true,
    val showAxes: Boolean = true,
    val showWireframeOverlay: Boolean = false,
    val snapToGrid: Boolean = false,
    val gridStep: Float = 0.5f,
    val angleSnapDeg: Float = 15.0f,
    val autosaveIntervalSec: Int = 120,
    val undoHistoryLimit: Int = 50,
    val setupComplete: Boolean = false,
    val renderEngine: RenderEngine = RenderEngine.FILAMENT_AUTO,
    val targetFps: Int = 0,
    val gizmoSensitivity: Float = 1.0f,
    val orbitSensitivity: Float = 1.0f,
    val outlineColorHex: Long = 0xFFFF8A2BL,
    val outlineThickness: Float = 1.0f,
    val showStatsOverlay: Boolean = true,
    val renderScale: Float = 1.0f,
    val shadowMapSize: Int = 1024,
    val hdrQuality: FilamentQuality = FilamentQuality.MEDIUM,
    val shadowType: FilamentShadowType = FilamentShadowType.DPCF,
    val msaaSamples: Int = 0,
    val taaEnabled: Boolean = false,
    val fxaaEnabled: Boolean = true,
    val ditheringEnabled: Boolean = true,
    val aoQuality: FilamentQuality = FilamentQuality.MEDIUM,
    val ssrEnabled: Boolean = false,
    val guardBandEnabled: Boolean = false,
    val frustumCullingEnabled: Boolean = true
)
