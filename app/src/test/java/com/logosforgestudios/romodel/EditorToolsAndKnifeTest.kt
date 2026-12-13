package com.logosforgestudios.romodel

import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.mesh.KnifeTool
import com.logosforgestudios.romodel.engine.mesh.PrimitiveGenerator
import com.logosforgestudios.romodel.engine.rig.RiggingEngine
import com.logosforgestudios.romodel.engine.scene.BoneData
import com.logosforgestudios.romodel.engine.scene.MeshData
import com.logosforgestudios.romodel.engine.scene.NodeType
import com.logosforgestudios.romodel.engine.scene.SceneNode
import com.logosforgestudios.romodel.engine.scene.StudioScene
import com.logosforgestudios.romodel.engine.scene.Transform
import com.logosforgestudios.romodel.engine.vfx.VfxManager
import com.logosforgestudios.romodel.engine.vfx.VfxPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorToolsAndKnifeTest {

    @Test
    fun knifeCutPreservesPositiveWindingAndTotalAreaWithoutBowtieQuads() {
        val quad = MeshData(
            vertices = floatArrayOf(
                -1f, 0f, -1f,
                -1f, 0f, 1f,
                1f, 0f, 1f,
                1f, 0f, -1f
            ),
            normals = floatArrayOf(
                0f, 1f, 0f,
                0f, 1f, 0f,
                0f, 1f, 0f,
                0f, 1f, 0f
            ),
            uvs = floatArrayOf(
                0f, 0f,
                0f, 1f,
                1f, 1f,
                1f, 0f
            ),
            indices = intArrayOf(0, 1, 2, 0, 2, 3)
        )

        val cut = KnifeTool.cut(
            mesh = quad,
            start = Vec3(0f, 0f, -2f),
            end = Vec3(0f, 0f, 2f),
            planeUp = Vec3(0f, 1f, 0f)
        )

        assertTrue(cut.triangleCount >= 4)
        var totalArea = 0f
        for (f in 0 until cut.triangleCount) {
            val i0 = cut.indices[f * 3]
            val i1 = cut.indices[f * 3 + 1]
            val i2 = cut.indices[f * 3 + 2]
            assertTrue(i0 in 0 until cut.vertexCount)
            assertTrue(i1 in 0 until cut.vertexCount)
            assertTrue(i2 in 0 until cut.vertexCount)

            val p0 = Vec3(cut.vertices[i0 * 3], cut.vertices[i0 * 3 + 1], cut.vertices[i0 * 3 + 2])
            val p1 = Vec3(cut.vertices[i1 * 3], cut.vertices[i1 * 3 + 1], cut.vertices[i1 * 3 + 2])
            val p2 = Vec3(cut.vertices[i2 * 3], cut.vertices[i2 * 3 + 1], cut.vertices[i2 * 3 + 2])
            val cross = (p1 - p0).cross(p2 - p0)
            assertTrue("Expected positive Y winding for triangle $f, got ${cross.y}", cross.y > 0f)
            totalArea += cross.length() * 0.5f
        }
        assertEquals(4.0f, totalArea, 0.01f)
    }

    @Test
    fun vfxPauseAndResumePreservesActiveParticles() {
        val manager = VfxManager()
        val id = manager.createEmitter(VfxPresets.fire(), Vec3.ZERO)
        manager.play(id)
        manager.update(0.1f)
        manager.update(0.1f)

        val emitter = manager.getEmitter(id)!!
        val countBeforePause = emitter.particles.size
        assertTrue(countBeforePause > 0)

        manager.pause(id)
        assertFalse(emitter.isPlaying)
        manager.resume(id)
        assertTrue(emitter.isPlaying)
        assertEquals(countBeforePause, emitter.particles.size)
    }

    @Test
    fun riggingAutoBindReturnsUpdatedNodeWithSkinWeights() {
        val meshNode = SceneNode(
            id = "mesh-1",
            name = "Body",
            type = NodeType.MESH,
            mesh = PrimitiveGenerator.createCube(1f)
        )
        val bone = SceneNode(
            id = "bone-1",
            name = "Root",
            type = NodeType.BONE,
            transform = Transform(position = Vec3(0f, 0f, 0f)),
            bone = BoneData(length = 1f)
        )
        val scene = StudioScene(nodes = listOf(meshNode, bone))
        val bound = RiggingEngine.autoBindWeights(meshNode, listOf(bone), scene)

        assertTrue(bound.mesh!!.weights.isNotEmpty())
        assertEquals(meshNode.mesh!!.vertexCount, bound.mesh!!.weights.size)
    }
}
