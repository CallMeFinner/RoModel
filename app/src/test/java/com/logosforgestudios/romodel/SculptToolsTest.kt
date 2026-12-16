package com.logosforgestudios.romodel

import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.mesh.MeshOperations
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
}
