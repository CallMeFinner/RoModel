package com.logosforgestudios.romodel

import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.mesh.MeshOperations
import com.logosforgestudios.romodel.engine.mesh.PrimitiveGenerator
import com.logosforgestudios.romodel.engine.mesh.SculptTools
import com.logosforgestudios.romodel.engine.scene.MeshData
import com.logosforgestudios.romodel.engine.scene.SculptBrush
import com.logosforgestudios.romodel.engine.scene.SculptFalloff
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SculptToolsTest {

    @Test
    fun dabPositionsFillFastStrokeWithoutGaps() {
        val dabs = SculptTools.dabPositions(Vec3.ZERO, Vec3(2f, 0f, 0f), radius = 0.4f, maxDabs = 24)
        assertEquals(20, dabs.size)
        assertEquals(2f, dabs.last().x, 0.0001f)
        var previous = Vec3.ZERO
        for (dab in dabs) {
            assertTrue(previous.distanceTo(dab) <= 0.1001f)
            previous = dab
        }
    }

    @Test
    fun dabPositionsRespectCapAndFirstTouch() {
        assertEquals(6, SculptTools.dabPositions(Vec3.ZERO, Vec3(10f, 0f, 0f), 0.1f, 6).size)
        assertEquals(listOf(Vec3(1f, 2f, 3f)), SculptTools.dabPositions(null, Vec3(1f, 2f, 3f), 0.5f, 24))
        assertEquals(24, SculptTools.maxDabsForVertexCount(1000))
        assertEquals(12, SculptTools.maxDabsForVertexCount(30000))
        assertEquals(6, SculptTools.maxDabsForVertexCount(90000))
    }

    @Test
    fun stabilizedHitFollowsPartially() {
        val hit = SculptTools.stabilizedHit(Vec3.ZERO, Vec3(1f, 0f, 0f), 0.45f)
        assertEquals(0.55f, hit.x, 0.0001f)
        assertEquals(Vec3(1f, 0f, 0f), SculptTools.stabilizedHit(null, Vec3(1f, 0f, 0f), 0.45f))
    }

    @Test
    fun falloffCurvesAndDabStrength() {
        assertEquals(0f, SculptTools.falloff(0f, SculptFalloff.SMOOTH), 0.0001f)
        assertEquals(0.5f, SculptTools.falloff(0.5f, SculptFalloff.SMOOTH), 0.0001f)
        assertEquals(1f, SculptTools.falloff(1f, SculptFalloff.SHARP), 0.0001f)
        assertEquals(1f, SculptTools.falloff(0.2f, SculptFalloff.CONSTANT), 0.0001f)
        assertEquals(0.1f, SculptTools.dabStrength(0.4f, 4, SculptBrush.DRAW), 0.0001f)
        assertEquals(0.4f, SculptTools.dabStrength(0.4f, 4, SculptBrush.GRAB), 0.0001f)
    }

    @Test
    fun brushPresetsGiveSensibleDefaultsPerType() {
        val clay = SculptTools.presetFor(SculptBrush.CLAY)
        val crease = SculptTools.presetFor(SculptBrush.CREASE)
        val grab = SculptTools.presetFor(SculptBrush.GRAB)
        assertTrue(clay.radius > crease.radius)
        assertTrue(clay.strength < crease.strength)
        assertEquals(SculptFalloff.SHARP, crease.falloff)
        assertTrue(grab.radius > clay.radius)
        assertEquals(SculptFalloff.CONSTANT, SculptTools.presetFor(SculptBrush.FLATTEN).falloff)
        for (brush in SculptBrush.entries) {
            val preset = SculptTools.presetFor(brush)
            assertTrue(preset.radius in 0.05f..5.0f)
            assertTrue(preset.strength in 0.01f..2.0f)
        }
    }

    @Test
    fun lowPolyHintThreshold() {
        assertTrue(SculptTools.isLowPolyForSculpt(24))
        assertTrue(SculptTools.isLowPolyForSculpt(499))
        assertTrue(!SculptTools.isLowPolyForSculpt(500))
        assertTrue(!SculptTools.isLowPolyForSculpt(0))
    }

    @Test
    fun symmetryMirrorsAroundMeshCenterNotOrigin() {
        val mesh = MeshData(
            vertices = floatArrayOf(
                2f, 0f, 0f,
                4f, 0f, 0f,
                4f, 1f, 0f,
                2f, 1f, 0f
            ),
            normals = FloatArray(12) { i -> if (i % 3 == 2) 1f else 0f },
            uvs = FloatArray(8),
            indices = intArrayOf(0, 1, 2, 0, 2, 3),
            hairDensity = floatArrayOf(0.1f, 0.2f, 0.3f, 0.4f)
        )
        assertEquals(Vec3(3f, 0.5f, 0f), SculptTools.boundsCenter(mesh))
        assertEquals(
            Vec3(3.8f, 0.5f, 0f),
            SculptTools.mirroredHit(Vec3(2.2f, 0.5f, 0f), Vec3(3f, 0.5f, 0f), -1f, 1f, 1f)
        )
        val sculpted = MeshOperations.applySculptStroke(
            mesh = mesh,
            localHit = Vec3(2.2f, 0.5f, 0f),
            brush = SculptBrush.DRAW,
            radius = 0.8f,
            strength = 0.1f,
            symmetryX = true,
            symmetryCenter = SculptTools.boundsCenter(mesh)
        )
        assertTrue(sculpted.vertices[2] > 0f)
        assertEquals(sculpted.vertices[2], sculpted.vertices[5], 0.0001f)
        assertEquals(listOf(0.1f, 0.2f, 0.3f, 0.4f), sculpted.hairDensity!!.toList())
    }

    @Test
    fun frontFacePredicateRejectsBackSideAllowsSilhouette() {
        val ref = Vec3(0f, 0f, 1f)
        assertTrue(SculptTools.isFrontFacing(0f, 0f, 1f, ref))
        assertTrue(SculptTools.isFrontFacing(1f, 0f, 0f, ref))
        assertTrue(SculptTools.isFrontFacing(0.98f, 0f, -0.19f, ref))
        assertTrue(!SculptTools.isFrontFacing(0f, 0f, -1f, ref))
        assertTrue(SculptTools.isFrontFacing(0f, 0f, 0f, ref))
    }

    @Test
    fun projectedBrushRadiusMatchesPinholeMath() {
        assertEquals(50f, SculptTools.projectedBrushRadiusPx(1f, 10f, 90f, 1000f), 0.01f)
        assertEquals(100f, SculptTools.projectedBrushRadiusPx(1f, 5f, 90f, 1000f), 0.01f)
        assertEquals(0f, SculptTools.projectedBrushRadiusPx(0f, 10f, 90f, 1000f), 0.0001f)
        assertEquals(0f, SculptTools.projectedBrushRadiusPx(1f, 0f, 90f, 1000f), 0.0001f)
    }

    @Test
    fun sculptStrokeDoesNotMoveBackSideOfThinShell() {
        val mesh = thinShellMesh()
        val sculpted = MeshOperations.applySculptStroke(
            mesh = mesh,
            localHit = Vec3(0.5f, 0.5f, 0.05f),
            brush = SculptBrush.DRAW,
            radius = 1.5f,
            strength = 0.2f
        )
        assertTrue(sculpted.vertices[2] > 0.05f)
        for (v in 4 until 8) {
            assertEquals(-0.05f, sculpted.vertices[v * 3 + 2], 0.0001f)
        }
    }

    @Test
    fun sculptingSubdividedCubeKeepsCoincidentVerticesWeldedForAllBrushes() {
        val cube = MeshOperations.subdivideSimple(PrimitiveGenerator.createCube(1f))
        assertEquals(54, cube.vertexCount)
        val weldIds = SculptTools.weldGroupIds(cube.vertices)
        assertTrue(weldIds.toSet().size < cube.vertexCount)
        for (brush in SculptBrush.entries) {
            val sculpted = MeshOperations.applySculptStroke(
                mesh = cube,
                localHit = Vec3(0.3f, 0.3f, 0.5f),
                brush = brush,
                radius = 0.8f,
                strength = 0.4f,
                dragDelta = Vec3(0.2f, 0.1f, 0.3f)
            )
            assertWelded(cube, sculpted, weldIds)
            var moved = 0f
            for (i in cube.vertices.indices) {
                val d = sculpted.vertices[i] - cube.vertices[i]
                moved += d * d
            }
            assertTrue("brush $brush should move the mesh", moved > 1e-8f)
        }
    }

    @Test
    fun inflateAtCubeEdgeDoesNotTearFrontFaceFilteredCopies() {
        val cube = MeshOperations.subdivideSimple(PrimitiveGenerator.createCube(1f))
        val weldIds = SculptTools.weldGroupIds(cube.vertices)
        var sculpted = cube
        repeat(5) {
            sculpted = MeshOperations.applySculptStroke(
                mesh = sculpted,
                localHit = Vec3(0.5f, 0f, 0.5f),
                brush = SculptBrush.INFLATE,
                radius = 0.6f,
                strength = 0.5f
            )
            assertWelded(cube, sculpted, weldIds)
        }
    }

    @Test
    fun symmetryClayOnSubdividedCubeKeepsWeld() {
        val cube = MeshOperations.subdivideSimple(PrimitiveGenerator.createCube(1f))
        val weldIds = SculptTools.weldGroupIds(cube.vertices)
        val sculpted = MeshOperations.applySculptStroke(
            mesh = cube,
            localHit = Vec3(0.25f, 0.2f, 0.5f),
            brush = SculptBrush.CLAY,
            radius = 0.51f,
            strength = 0.18f,
            symmetryX = true,
            symmetryCenter = SculptTools.boundsCenter(cube)
        )
        assertWelded(cube, sculpted, weldIds)
    }

    private fun assertWelded(original: MeshData, sculpted: MeshData, weldIds: IntArray) {
        assertEquals(original.vertexCount, sculpted.vertexCount)
        for (v in 0 until sculpted.vertexCount) {
            val rep = weldIds[v]
            for (axis in 0 until 3) {
                assertEquals(
                    "vertex $v axis $axis tore from weld rep $rep",
                    sculpted.vertices[rep * 3 + axis],
                    sculpted.vertices[v * 3 + axis],
                    0.00001f
                )
            }
        }
    }

    private fun thinShellMesh(): MeshData = MeshData(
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
}
