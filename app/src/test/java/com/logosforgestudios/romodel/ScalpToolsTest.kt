package com.logosforgestudios.romodel

import com.logosforgestudios.romodel.engine.io.ProjectStorage
import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.mesh.PartPreset
import com.logosforgestudios.romodel.engine.mesh.MeshOperations
import com.logosforgestudios.romodel.engine.mesh.ScalpTools
import com.logosforgestudios.romodel.engine.scene.MeshData
import com.logosforgestudios.romodel.engine.scene.ProjectMetadata
import com.logosforgestudios.romodel.engine.scene.SceneNode
import com.logosforgestudios.romodel.engine.scene.StudioScene
import com.logosforgestudios.romodel.engine.scene.VertexWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScalpToolsTest {

    private fun quadMesh(): MeshData = MeshData(
        vertices = floatArrayOf(
            0f, 0f, 0f,
            1f, 0f, 0f,
            1f, 1f, 0f,
            0f, 1f, 0f,
            3f, 0f, 0f,
            4f, 0f, 0f,
            4f, 1f, 0f
        ),
        normals = FloatArray(21) { i -> if (i % 3 == 2) 1f else 0f },
        uvs = floatArrayOf(
            0f, 0f,
            1f, 0f,
            1f, 1f,
            0f, 1f,
            0f, 0f,
            1f, 0f,
            1f, 1f
        ),
        indices = intArrayOf(0, 1, 2, 0, 2, 3, 4, 5, 6),
        weights = mapOf(2 to listOf(VertexWeight("bone-1", 0.75f)))
    )

    @Test
    fun facesWithinBrushSelectsNearbyFacesOnly() {
        val faces = ScalpTools.facesWithinBrush(quadMesh(), Vec3(0.5f, 0.5f, 0f), 0.4f)
        assertEquals(setOf(0, 1), faces)
    }

    @Test
    fun selectionAddSubtractInvert() {
        var selection = ScalpTools.applyFaceSelection(emptySet(), setOf(0, 1), subtract = false)
        selection = ScalpTools.applyFaceSelection(selection, setOf(1, 2), subtract = false)
        assertEquals(setOf(0, 1, 2), selection)
        selection = ScalpTools.applyFaceSelection(selection, setOf(1), subtract = true)
        assertEquals(setOf(0, 2), selection)
        assertEquals(setOf(1), ScalpTools.invertSelection(selection, 3))
        assertEquals(emptySet<Int>(), ScalpTools.invertSelection(setOf(0, 1, 2), 3))
    }

    @Test
    fun extractSubMeshRemapsAndOffsetsAlongNormals() {
        val mesh = quadMesh()
        val scalp = ScalpTools.extractSubMesh(mesh, setOf(1, 0), normalOffset = 0.01f)
        assertNotNull(scalp)
        scalp!!
        assertEquals(4, scalp.vertexCount)
        assertEquals(2, scalp.triangleCount)
        assertEquals(listOf(0, 1, 2, 0, 2, 3), scalp.indices.toList())
        assertEquals(0.01f, scalp.vertices[2], 0.0001f)
        assertEquals(1f, scalp.uvs[4], 0.0001f)
        assertEquals(1f, scalp.uvs[5], 0.0001f)
        assertTrue(scalp.hairDensity!!.all { it == 1f })
        assertEquals(0.75f, scalp.weights[2]!!.first().weight, 0.0001f)
        assertEquals(0f, mesh.vertices[2], 0.0001f)
    }

    @Test
    fun extractSubMeshEmptySelectionReturnsNull() {
        assertNull(ScalpTools.extractSubMesh(quadMesh(), emptySet(), 0.01f))
        assertNull(ScalpTools.extractSubMesh(quadMesh(), setOf(99), 0.01f))
    }

    @Test
    fun paintDensityAddsSubtractsAndClamps() {
        val mesh = quadMesh()
        val painted = ScalpTools.paintDensity(mesh, Vec3(0f, 0f, 0f), 1.5f, 2f, subtract = false)
        assertEquals(1f, painted.hairDensity!![0], 0.0001f)
        assertTrue(painted.hairDensity!![4] == 0f)
        val erased = ScalpTools.paintDensity(painted, Vec3(0f, 0f, 0f), 1.5f, 2f, subtract = true)
        assertEquals(0f, erased.hairDensity!![0], 0.0001f)
        assertTrue(erased.hairDensity!!.all { it in 0f..1f })
    }

    @Test
    fun blurDensitySpreadsToNeighbors() {
        val mesh = quadMesh().copy(
            hairDensity = floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 0f)
        )
        val blurred = ScalpTools.blurDensity(mesh, Vec3(0.5f, 0.5f, 0f), 2f, 1f)
        assertTrue(blurred.hairDensity!![0] < 1f)
        assertTrue(blurred.hairDensity!![1] > 0f)
        assertTrue(blurred.hairDensity!!.all { it in 0f..1f })
    }

    @Test
    fun hairDensitySurvivesDeepCopyAndProjectRoundTrip() {
        val mesh = quadMesh().copy(
            hairDensity = floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f, 0.1f, 0.9f)
        )
        val copy = mesh.deepCopy()
        copy.hairDensity!![0] = 0.99f
        assertEquals(0f, mesh.hairDensity!![0], 0.0001f)

        val scene = StudioScene(
            metadata = ProjectMetadata(id = "scalp_test", name = "Scalp Test"),
            nodes = listOf(SceneNode(id = "head", name = "Head", mesh = mesh))
        )
        val restored = ProjectStorage.deserializeSceneFromJson(
            ProjectStorage.serializeSceneToJson(scene),
            fallbackId = "scalp_test"
        )
        val restoredDensity = restored.nodes.first().mesh!!.hairDensity
        assertNotNull(restoredDensity)
        assertEquals(mesh.hairDensity!!.toList(), restoredDensity!!.toList())
    }

    @Test
    fun partPresetsCoverModelPartsWithScalpUnchanged() {
        assertEquals(listOf("scalp", "shirt", "armor", "hat", "mask", "shoes", "custom"), PartPreset.entries.map { it.partType })
        assertEquals("Scalp", PartPreset.SCALP.nodeName)
        assertEquals(1f, PartPreset.SCALP.defaultOffsetScale, 0.0001f)
        assertEquals("Part", PartPreset.CUSTOM.nodeName)
        assertTrue(PartPreset.ARMOR.defaultOffsetScale > PartPreset.SHIRT.defaultOffsetScale)
    }

    @Test
    fun partOffsetScalesFromZeroAndClamps() {
        assertEquals(0f, ScalpTools.partOffset(4f, 0f), 0.0001f)
        assertEquals(0.02f, ScalpTools.partOffset(4f, 1f), 0.0001f)
        assertEquals(0.08f, ScalpTools.partOffset(4f, 4f), 0.0001f)
        assertEquals(0.16f, ScalpTools.partOffset(4f, 8f), 0.0001f)
        assertEquals(0.16f, ScalpTools.partOffset(4f, 99f), 0.0001f)
        assertEquals(0f, ScalpTools.partOffset(Float.NaN, 1f), 0.0001f)
        assertEquals(0.002f, ScalpTools.partOffset(0.01f, 1f), 0.0001f)
    }

    @Test
    fun maskPaintWithoutChangeReturnsSameMesh() {
        val mesh = quadMesh()
        assertSame(mesh, ScalpTools.paintDensity(mesh, Vec3(100f, 100f, 100f), 0.5f, 0.35f, subtract = false))
        val saturated = mesh.copy(hairDensity = FloatArray(mesh.vertexCount) { 1f })
        assertSame(saturated, ScalpTools.paintDensity(saturated, Vec3(0.5f, 0.5f, 0f), 2f, 0.35f, subtract = false))
        assertSame(saturated, ScalpTools.blurDensity(saturated, Vec3(0.5f, 0.5f, 0f), 2f, 0.55f))
    }

    @Test
    fun extractPreservesZeroMaskAndFixesZeroNormals() {
        val base = quadMesh()
        val mesh = base.copy(
            normals = FloatArray(base.normals.size),
            hairDensity = FloatArray(base.vertexCount)
        )
        val extracted = ScalpTools.extractSubMesh(mesh, setOf(0), 0.1f)
        assertNotNull(extracted)
        assertEquals(listOf(0f, 0f, 0f), extracted!!.hairDensity!!.toList())
        assertEquals(0.1f, extracted.vertices[1], 0.0001f)
        assertEquals(1f, extracted.normals[1], 0.0001f)
    }

    @Test
    fun partMetadataAndLegacyScalpRole() {
        val meta = ScalpTools.partMetadata(PartPreset.SHIRT, "torso-1")
        assertEquals("part", meta["romodel.role"])
        assertEquals("shirt", ScalpTools.partTypeOf(meta))
        assertTrue(ScalpTools.isPartNode(meta))
        val legacy = mapOf("romodel.role" to "scalp", "romodel.sourceNodeId" to "head-1")
        assertEquals("scalp", ScalpTools.partTypeOf(legacy))
        assertTrue(ScalpTools.isPartNode(legacy))
        assertEquals(null, ScalpTools.partTypeOf(emptyMap()))
        assertEquals("custom", ScalpTools.partTypeOf(mapOf("romodel.role" to "part")))
        assertEquals(null, ScalpTools.partTypeOf(mapOf("romodel.partType" to "shirt")))
    }

    @Test
    fun brushIgnoresBackSideOfThinShell() {
        val mesh = MeshData(
            vertices = floatArrayOf(
                0f, 0f, 0.05f, 1f, 0f, 0.05f, 1f, 1f, 0.05f, 0f, 1f, 0.05f,
                0f, 0f, -0.05f, 1f, 0f, -0.05f, 1f, 1f, -0.05f, 0f, 1f, -0.05f
            ),
            normals = floatArrayOf(
                0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f,
                0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f
            ),
            uvs = FloatArray(16),
            indices = intArrayOf(0, 1, 2, 0, 2, 3, 4, 6, 5, 4, 7, 6)
        )
        val faces = ScalpTools.facesWithinBrush(mesh, Vec3(0.5f, 0.5f, 0.05f), 1.5f)
        assertEquals(setOf(0, 1), faces)
        val painted = ScalpTools.paintDensity(mesh, Vec3(0.5f, 0.5f, 0.05f), 1.5f, 1f, subtract = false)
        assertTrue(painted.hairDensity!!.take(4).all { it > 0f })
        assertTrue(painted.hairDensity!!.drop(4).all { it == 0f })
    }

    @Test
    fun subdivideInterpolatesMaskToMidpoints() {
        val mesh = MeshData(
            vertices = floatArrayOf(0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f, 0f),
            normals = floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f),
            uvs = FloatArray(6),
            indices = intArrayOf(0, 1, 2),
            hairDensity = floatArrayOf(0f, 1f, 0.5f)
        )
        val subdivided = MeshOperations.subdivideSimple(mesh)
        assertEquals(6, subdivided.vertexCount)
        assertEquals(4, subdivided.triangleCount)
        assertNotNull(subdivided.hairDensity)
        assertEquals(subdivided.vertexCount, subdivided.hairDensity!!.size)
        assertEquals(0f, subdivided.hairDensity!![0], 0.0001f)
        assertEquals(1f, subdivided.hairDensity!![1], 0.0001f)
        assertEquals(0.5f, subdivided.hairDensity!![2], 0.0001f)
        val midpoints = subdivided.hairDensity!!.drop(3).sorted()
        assertEquals(0.25f, midpoints[0], 0.0001f)
        assertEquals(0.5f, midpoints[1], 0.0001f)
        assertEquals(0.75f, midpoints[2], 0.0001f)
        val smooth = MeshOperations.subdivideSimple(mesh, smooth = true)
        assertEquals(smooth.vertexCount, smooth.hairDensity!!.size)
        val noMask = MeshOperations.subdivideSimple(mesh.copy(hairDensity = null))
        assertNull(noMask.hairDensity)
    }
}
