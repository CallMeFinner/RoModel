package com.logosforgestudios.romodel

import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.render.MotionQualityPolicy
import com.logosforgestudios.romodel.engine.render.OverlayDelayQueue
import com.logosforgestudios.romodel.engine.render.TransformOnlyChange
import com.logosforgestudios.romodel.engine.scene.NodeType
import com.logosforgestudios.romodel.engine.scene.SceneNode
import com.logosforgestudios.romodel.engine.scene.StudioScene
import com.logosforgestudios.romodel.engine.scene.Transform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DragPerfPolicyTest {

    @Test
    fun motionWindowAndScales() {
        assertTrue(MotionQualityPolicy.isMotionActive(1000L, 900L))
        assertFalse(MotionQualityPolicy.isMotionActive(1000L, 700L))
        assertFalse(MotionQualityPolicy.isMotionActive(1000L, 0L))
        assertEquals(0.85f, MotionQualityPolicy.dynamicMaxScale(true), 0.001f)
        assertEquals(0.6f, MotionQualityPolicy.dynamicMinScale(true), 0.001f)
        assertEquals(1.0f, MotionQualityPolicy.dynamicMaxScale(false), 0.001f)
        assertEquals(1.0f, MotionQualityPolicy.dynamicMinScale(false), 0.001f)
        assertEquals(1.0f, MotionQualityPolicy.absoluteScale(1.0f, MotionQualityPolicy.dynamicMaxScale(false)), 0.001f)
        assertEquals(0.75f, MotionQualityPolicy.absoluteScale(0.75f, MotionQualityPolicy.dynamicMinScale(false)), 0.001f)
        assertEquals(0.5f, MotionQualityPolicy.absoluteScale(0.5f, MotionQualityPolicy.dynamicMaxScale(false)), 0.001f)
        assertEquals(0.6375f, MotionQualityPolicy.absoluteScale(0.75f, MotionQualityPolicy.dynamicMaxScale(true)), 0.001f)
        assertEquals(0.3f, MotionQualityPolicy.absoluteScale(0.5f, MotionQualityPolicy.dynamicMinScale(true)), 0.001f)
        assertEquals(2, MotionQualityPolicy.overlayDelayFrames(true))
        assertEquals(1, MotionQualityPolicy.overlayDelayFrames(false))
    }

    @Test
    fun overlayDelayPublishesTwoFramesBehindDuringMotion() {
        val queue = OverlayDelayQueue<String>()
        assertNull(queue.submit("a", 2))
        assertNull(queue.submit("b", 2))
        assertEquals("a", queue.submit("c", 2))
        assertEquals("b", queue.submit("d", 2))
        assertEquals("d", queue.flush())
        assertEquals("d", queue.published)
    }

    @Test
    fun overlayDelayAgesStaticSnapshotAndFlushesFinal() {
        val queue = OverlayDelayQueue<String>()
        assertNull(queue.submit("a", 1))
        assertEquals("a", queue.submit("a", 1))
        assertNull(queue.submit("b", 1))
        assertEquals("b", queue.submit("b", 1))
    }

    @Test
    fun transformOnlyAcrossMeshGroupAndLight() {
        val mesh = SceneNode(id = "m", name = "Cube", type = NodeType.MESH)
        val group = SceneNode(id = "g", name = "Group", type = NodeType.EMPTY)
        val light = SceneNode(id = "l", name = "Light", type = NodeType.LIGHT)
        val scene = StudioScene(nodes = listOf(mesh, group, light))
        val moved = scene.copy(
            nodes = listOf(
                mesh.copy(transform = Transform(position = Vec3(1f, 0f, 0f))),
                group.copy(transform = Transform(rotationDeg = Vec3(0f, 45f, 0f))),
                light.copy(transform = Transform(scale = Vec3(2f, 2f, 2f)))
            )
        )
        assertTrue(TransformOnlyChange.isTransformOnly(scene, moved))
        assertTrue(TransformOnlyChange.lightTransformChanged(scene, moved))
        val renamed = scene.copy(nodes = listOf(mesh.copy(name = "Other"), group, light))
        assertFalse(TransformOnlyChange.isTransformOnly(scene, renamed))
        val hidden = scene.copy(nodes = listOf(mesh.copy(visible = false), group, light))
        assertFalse(TransformOnlyChange.isTransformOnly(scene, hidden))
        assertFalse(TransformOnlyChange.isTransformOnly(scene, scene))
        assertFalse(TransformOnlyChange.isTransformOnly(null, moved))
    }
}
