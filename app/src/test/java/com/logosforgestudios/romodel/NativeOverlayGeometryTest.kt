package com.logosforgestudios.romodel

import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.render.IdleFramePolicy
import com.logosforgestudios.romodel.engine.render.NativeOverlayGeometry
import com.logosforgestudios.romodel.engine.render.OverlayColor
import com.logosforgestudios.romodel.engine.render.OverlayMetrics
import com.logosforgestudios.romodel.engine.render.RibbonBuilder
import com.logosforgestudios.romodel.engine.render.SilhouetteEdges
import com.logosforgestudios.romodel.engine.scene.GizmoTool
import com.logosforgestudios.romodel.engine.scene.MeshData
import com.logosforgestudios.romodel.engine.scene.NodeType
import com.logosforgestudios.romodel.engine.scene.SceneNode
import com.logosforgestudios.romodel.engine.scene.StudioScene
import com.logosforgestudios.romodel.engine.scene.Transform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class NativeOverlayGeometryTest {

    @Test
    fun segmentRibbonHasScreenSpaceWidthAndSquareCaps() {
        val builder = RibbonBuilder()
        val eye = Vec3(0f, 0f, 10f)
        builder.addSegment(
            Vec3(-1f, 0f, 0f),
            Vec3(1f, 0f, 0f),
            floatArrayOf(1f, 0f, 0f, 1f),
            10f,
            eye,
            90f,
            1000f
        )
        assertEquals(4, builder.vertexCount)
        assertEquals(6, builder.indexCount)
        val expectedHalf = OverlayMetrics.widthPxToWorld(10f, eye.distanceTo(Vec3(-1f, 0f, 0f)), 90f, 1000f) * 0.5f
        val firstY = builder.vertices[1]
        val secondY = builder.vertices[RibbonBuilder.FLOATS_PER_VERTEX + 1]
        assertEquals(expectedHalf * 2f, abs(firstY - secondY), 0.0001f)
        assertEquals(-1f, builder.vertices[0], 0.0001f)
        assertEquals(15, RibbonBuilder.FLOATS_PER_VERTEX)
        assertEquals(60, RibbonBuilder.STRIDE_BYTES)
        assertEquals(28, RibbonBuilder.UV_OFFSET_BYTES)
        assertEquals(36, RibbonBuilder.UV1_OFFSET_BYTES)
        assertEquals(44, RibbonBuilder.TANGENTS_OFFSET_BYTES)
        assertTrue(builder.indices.all { it in 0 until builder.vertexCount })
    }

    @Test
    fun widthPxToWorldScalesWithDistanceAndInverseHeight() {
        val near = OverlayMetrics.widthPxToWorld(4.5f, 5f, 52f, 1604f)
        val far = OverlayMetrics.widthPxToWorld(4.5f, 10f, 52f, 1604f)
        val halfHeight = OverlayMetrics.widthPxToWorld(4.5f, 5f, 52f, 802f)
        assertEquals(near * 2f, far, 0.0001f)
        assertEquals(near * 2f, halfHeight, 0.0001f)
        assertEquals(0f, OverlayMetrics.widthPxToWorld(0f, 5f, 52f, 1604f), 0.0001f)
        assertTrue(OverlayMetrics.widthPxToWorld(4.5f, Float.NaN, Float.NaN, Float.NaN) > 0f)
    }

    @Test
    fun srgbColorsConvertToLinear() {
        assertEquals(0f, OverlayColor.srgbToLinear(0f), 0.0001f)
        assertEquals(1f, OverlayColor.srgbToLinear(1f), 0.0001f)
        assertEquals(0.2140f, OverlayColor.srgbToLinear(0.5f), 0.001f)
        val orange = OverlayColor.argbToLinear(0xFFFF8A2BL)
        assertEquals(1f, orange[0], 0.0001f)
        assertTrue(orange[1] in 0.25f..0.28f)
        assertTrue(orange[2] in 0.02f..0.03f)
        assertEquals(1f, orange[3], 0.0001f)
    }

    @Test
    fun silhouetteEdgeSelectionMatchesFacingLogic() {
        val normals = floatArrayOf(
            0f, 0f, 1f,
            0f, 0f, -1f,
            0f, 0f, 1f
        )
        val centers = FloatArray(9)
        val front = BooleanArray(3)
        SilhouetteEdges.computeFrontFacing(normals, centers, 3, Vec3(0f, 0f, 5f), 1f, front)
        assertTrue(front[0])
        assertFalse(front[1])
        assertTrue(front[2])
        assertTrue(SilhouetteEdges.isSilhouetteEdge(0, 1, front, false))
        assertFalse(SilhouetteEdges.isSilhouetteEdge(0, 2, front, false))
        assertTrue(SilhouetteEdges.isSilhouetteEdge(0, -1, front, false))
        assertFalse(SilhouetteEdges.isSilhouetteEdge(1, -1, front, false))
        assertTrue(SilhouetteEdges.isSilhouetteEdge(1, -1, front, true))
        SilhouetteEdges.computeFrontFacing(normals, centers, 3, Vec3(0f, 0f, 5f), -1f, front)
        assertFalse(front[0])
        assertTrue(front[1])
    }

    @Test
    fun gizmoGeometryCoversMoveScaleAndRotate() {
        val node = SceneNode(id = "n", name = "Cube", type = NodeType.MESH)
        val scene = StudioScene(nodes = listOf(node))
        val eye = Vec3(4f, 3f, 6f)
        for (tool in listOf(GizmoTool.MOVE, GizmoTool.SCALE, GizmoTool.ROTATE)) {
            val builder = RibbonBuilder()
            NativeOverlayGeometry.addTransformGizmo(builder, scene, node, tool, 1, eye, 52f, 1604f)
            assertTrue(builder.vertexCount > 0)
            assertTrue(builder.indexCount > 0)
            assertEquals(0, builder.indexCount % 3)
            assertTrue(builder.indices.take(builder.indexCount).all { it in 0 until builder.vertexCount })
        }
        val selectBuilder = RibbonBuilder()
        NativeOverlayGeometry.addTransformGizmo(
            selectBuilder, scene, node, GizmoTool.SELECT, -1, eye, 52f, 1604f
        )
        assertEquals(0, selectBuilder.vertexCount)
    }

    @Test
    fun outlineGeometryCoversMeshGroupAndLightNodes() {
        val mesh = MeshData(
            vertices = floatArrayOf(
                -0.5f, -0.5f, 0f,
                0.5f, -0.5f, 0f,
                0.5f, 0.5f, 0f,
                -0.5f, 0.5f, 0f
            ),
            normals = FloatArray(12) { if (it % 3 == 2) 1f else 0f },
            uvs = FloatArray(8),
            indices = intArrayOf(0, 1, 2, 0, 2, 3)
        )
        val meshNode = SceneNode(id = "m", name = "Mesh", type = NodeType.MESH, mesh = mesh)
        val groupNode = SceneNode(
            id = "g",
            name = "Group",
            type = NodeType.EMPTY,
            transform = Transform(position = Vec3(2f, 0f, 0f))
        )
        val lightNode = SceneNode(
            id = "l",
            name = "Light",
            type = NodeType.LIGHT,
            transform = Transform(position = Vec3(-2f, 1f, 0f))
        )
        val scene = StudioScene(nodes = listOf(meshNode, groupNode, lightNode))
        val eye = Vec3(0f, 2f, 8f)
        for (node in listOf(meshNode, groupNode, lightNode)) {
            val builder = RibbonBuilder()
            NativeOverlayGeometry.addSelectionOutline(
                builder, scene, node, null, eye, 0xFFFF8A2BL, 1f, 52f, 1604f
            )
            assertTrue(builder.vertexCount > 0)
            assertTrue(builder.indexCount > 0)
        }
    }

    @Test
    fun idlePolicySkipsCleanFramesAndKeepsHeartbeat() {
        assertFalse(
            IdleFramePolicy.shouldRender(
                inputsChanged = false,
                motionActive = false,
                hasPendingWork = false,
                hasPresentedFrame = true,
                surfaceReady = true,
                nowMs = 1050L,
                lastRenderMs = 1000L
            )
        )
        assertTrue(
            IdleFramePolicy.shouldRender(
                inputsChanged = false,
                motionActive = false,
                hasPendingWork = false,
                hasPresentedFrame = true,
                surfaceReady = true,
                nowMs = 1100L,
                lastRenderMs = 1000L
            )
        )
        assertTrue(
            IdleFramePolicy.isHeartbeatRender(
                inputsChanged = false,
                motionActive = false,
                hasPendingWork = false,
                hasPresentedFrame = true
            )
        )
    }

    @Test
    fun idlePolicyAlwaysRendersDirtyMotionPendingAndFirstFrame() {
        assertTrue(
            IdleFramePolicy.shouldRender(true, false, false, true, true, 1001L, 1000L)
        )
        assertTrue(
            IdleFramePolicy.shouldRender(false, true, false, true, true, 1001L, 1000L)
        )
        assertTrue(
            IdleFramePolicy.shouldRender(false, false, true, true, true, 1001L, 1000L)
        )
        assertTrue(
            IdleFramePolicy.shouldRender(false, false, false, false, true, 1001L, 1000L)
        )
        assertFalse(
            IdleFramePolicy.shouldRender(true, true, true, false, false, 1001L, 1000L)
        )
        assertFalse(
            IdleFramePolicy.isHeartbeatRender(true, false, false, true)
        )
    }

    @Test
    fun ribbonBuilderGrowsBeyondInitialCapacity() {
        val builder = RibbonBuilder(4)
        val eye = Vec3(0f, 0f, 10f)
        repeat(200) { i ->
            builder.addSegment(
                Vec3(i.toFloat(), 0f, 0f),
                Vec3(i.toFloat() + 0.5f, 1f, 0f),
                floatArrayOf(1f, 1f, 1f, 1f),
                3f,
                eye,
                52f,
                1000f
            )
        }
        assertEquals(800, builder.vertexCount)
        assertEquals(1200, builder.indexCount)
        builder.reset()
        assertEquals(0, builder.vertexCount)
        assertEquals(0, builder.indexCount)
    }
}
