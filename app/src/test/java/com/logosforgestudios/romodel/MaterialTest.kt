package com.logosforgestudios.romodel

import com.logosforgestudios.romodel.engine.io.ModelExchange
import com.logosforgestudios.romodel.engine.mesh.PrimitiveGenerator
import com.logosforgestudios.romodel.engine.mesh.ScalpTools
import com.logosforgestudios.romodel.engine.scene.MaterialAlphaMode
import com.logosforgestudios.romodel.engine.scene.MaterialData
import com.logosforgestudios.romodel.engine.scene.MaterialMath
import com.logosforgestudios.romodel.engine.scene.MaterialPresetKind
import com.logosforgestudios.romodel.engine.scene.NodeType
import com.logosforgestudios.romodel.engine.scene.ProjectMetadata
import com.logosforgestudios.romodel.engine.scene.SceneNode
import com.logosforgestudios.romodel.engine.scene.StudioScene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class MaterialTest {

    @Test
    fun sanitizeReplacesNonFiniteAndClampsRanges() {
        val clean = MaterialData(
            name = " ",
            baseColor = floatArrayOf(Float.NaN, 2f, -1f),
            metallic = Float.POSITIVE_INFINITY,
            roughness = Float.NaN,
            emissiveColor = floatArrayOf(Float.NaN, 0.5f),
            emissiveStrength = Float.NaN,
            opacity = 0.5f,
            uvScaleX = Float.NEGATIVE_INFINITY
        ).sanitized()
        assertEquals("DefaultMaterial", clean.name)
        assertEquals(4, clean.baseColor.size)
        assertTrue(clean.baseColor.all { it.isFinite() && it in 0f..1f })
        assertEquals(3, clean.emissiveColor.size)
        assertTrue(clean.metallic.isFinite() && clean.roughness.isFinite())
        assertEquals(0f, clean.emissiveStrength, 0.0001f)
        assertEquals(MaterialAlphaMode.BLEND, clean.alphaMode)
        assertTrue(clean.uvScaleX.isFinite())
    }

    @Test
    fun metallicRoughnessFactorsAreScalarsNotSquared() {
        val material = MaterialData(metallic = 0.5f, roughness = 0.25f)
        val (metallic, roughness) = MaterialMath.metallicRoughnessFactors(material)
        assertEquals(0.5f, metallic, 0.0001f)
        assertEquals(0.25f, roughness, 0.0001f)
    }

    @Test
    fun emissiveFactorKeepsTintAndStrengthSeparate() {
        val material = MaterialData(
            emissiveColor = floatArrayOf(1f, 0f, 0f),
            emissiveStrength = 2.2f
        )
        val factor = MaterialMath.emissiveFactor(material, hasEmissiveTexture = true)
        assertEquals(listOf(1f, 0f, 0f), factor.toList())
        assertEquals(2.2f, MaterialMath.emissiveStrength(material), 0.0001f)
        val textureOnly = MaterialMath.emissiveFactor(
            MaterialData(emissiveStrength = 2f),
            hasEmissiveTexture = true
        )
        assertEquals(listOf(0f, 0f, 0f), textureOnly.toList())
    }

    @Test
    fun presetsResetPreviousState() {
        val neon = MaterialMath.applyPreset(MaterialData(), MaterialPresetKind.NEON)
        val plastic = MaterialMath.applyPreset(
            neon.copy(albedoTextureUri = "content://texture", doubleSided = true),
            MaterialPresetKind.PLASTIC
        )
        assertEquals(0f, plastic.emissiveStrength, 0.0001f)
        assertTrue(plastic.emissiveColor.all { it == 0f })
        assertEquals(null, plastic.albedoTextureUri)
        assertEquals(false, plastic.doubleSided)
        assertEquals(MaterialAlphaMode.OPAQUE, plastic.alphaMode)
    }

    @Test
    fun hueShiftPreservesGreyAndPastelSaturation() {
        val grey = MaterialMath.hueShift(floatArrayOf(0.5f, 0.5f, 0.5f), 180f)
        assertEquals(listOf(0.5f, 0.5f, 0.5f), grey.toList())
        val pastel = MaterialMath.hueShift(floatArrayOf(0.9f, 0.7f, 0.7f), 120f)
        assertEquals(0.9f, pastel.max(), 0.0001f)
        assertEquals(0.7f, pastel.min(), 0.0001f)
    }

    @Test
    fun undoLabelSeparatesNodesAndFields() {
        val before = MaterialData()
        val metallic = MaterialMath.undoLabel("a", before, before.copy(metallic = 0.5f))
        val roughness = MaterialMath.undoLabel("a", before, before.copy(roughness = 0.5f))
        val otherNode = MaterialMath.undoLabel("b", before, before.copy(metallic = 0.5f))
        assertTrue(metallic != roughness)
        assertTrue(metallic != otherNode)
    }

    @Test
    fun separatePreservesPaintedMaskAndDefaultsOnlyWhenAbsent() {
        val cube = PrimitiveGenerator.createCube(1f)
        val painted = cube.copy(hairDensity = FloatArray(cube.vertexCount) { 0.25f })
        val part = ScalpTools.extractSubMesh(painted, setOf(0), 0.01f)
        assertTrue(part!!.hairDensity!!.all { it == 0.25f })
        val unpainted = ScalpTools.extractSubMesh(cube, setOf(0), 0.01f)
        assertTrue(unpainted!!.hairDensity!!.all { it == 1f })
    }

    @Test
    fun objExportDeduplicatesByMaterialContentNotName() {
        val dir = Files.createTempDirectory("romodel-material-test").toFile()
        try {
            val red = SceneNode(
                name = "Red",
                type = NodeType.MESH,
                mesh = PrimitiveGenerator.createCube(1f),
                material = MaterialData(baseColor = floatArrayOf(1f, 0f, 0f, 1f))
            )
            val blue = SceneNode(
                name = "Blue",
                type = NodeType.MESH,
                mesh = PrimitiveGenerator.createCube(1f),
                material = MaterialData(baseColor = floatArrayOf(0f, 0f, 1f, 1f))
            )
            val scene = StudioScene(
                metadata = ProjectMetadata(name = "ObjTest"),
                nodes = listOf(red, blue)
            )
            val out = File(dir, "scene.obj")
            ModelExchange.exportObj(scene, out)
            val mtl = File(dir, "scene.mtl").readText()
            assertEquals(2, Regex("newmtl ").findAll(mtl).count())
            assertTrue(mtl.contains("DefaultMaterial_2"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun glbExportIncludesVertexColorsAndEmissiveStrength() {
        val cube = PrimitiveGenerator.createCube(1f)
        val colored = cube.copy(vertexColors = FloatArray(cube.vertexCount * 4) { 0.5f })
        val node = SceneNode(
            name = "Colored",
            type = NodeType.MESH,
            mesh = colored,
            material = MaterialData(
                emissiveColor = floatArrayOf(1f, 0f, 0f),
                emissiveStrength = 2.2f
            )
        )
        val scene = StudioScene(
            metadata = ProjectMetadata(name = "GlbTest"),
            nodes = listOf(node)
        )
        val bytes = ModelExchange.exportGlbToBytes(scene)
        val text = String(bytes, Charsets.ISO_8859_1)
        assertTrue(text.contains("COLOR_0"))
        assertTrue(text.contains("KHR_materials_emissive_strength"))
    }
}
