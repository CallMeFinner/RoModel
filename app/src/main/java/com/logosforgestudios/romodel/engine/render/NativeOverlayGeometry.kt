package com.logosforgestudios.romodel.engine.render

import com.logosforgestudios.romodel.engine.math.Mat4
import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.scene.GizmoTool
import com.logosforgestudios.romodel.engine.scene.MeshData
import com.logosforgestudios.romodel.engine.scene.NodeType
import com.logosforgestudios.romodel.engine.scene.SceneNode
import com.logosforgestudios.romodel.engine.scene.StudioScene
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tan

object OverlayColor {
    fun srgbToLinear(c: Float): Float {
        val clamped = c.coerceIn(0f, 1f)
        return if (clamped <= 0.04045f) clamped / 12.92f else ((clamped + 0.055f) / 1.055f).pow(2.4f)
    }

    fun argbToLinear(argb: Long): FloatArray {
        val r = ((argb shr 16) and 0xFFL).toFloat() / 255f
        val g = ((argb shr 8) and 0xFFL).toFloat() / 255f
        val b = (argb and 0xFFL).toFloat() / 255f
        return floatArrayOf(srgbToLinear(r), srgbToLinear(g), srgbToLinear(b), 1f)
    }
}

object OverlayMetrics {
    fun widthPxToWorld(widthPx: Float, distance: Float, fovDeg: Float, viewportHeightPx: Float): Float {
        if (!widthPx.isFinite() || widthPx <= 0f) return 0f
        val safeDistance = if (distance.isFinite()) max(distance, 0.01f) else 0.01f
        val safeFov = if (fovDeg.isFinite()) fovDeg.coerceIn(10f, 120f) else 52f
        val safeHeight = if (viewportHeightPx.isFinite()) max(viewportHeightPx, 1f) else 1f
        val halfFovRad = safeFov * 0.5f * (PI / 180.0).toFloat()
        return 2f * safeDistance * tan(halfFovRad) * widthPx / safeHeight
    }

    fun outlineStrokePx(outlineThickness: Float): Float =
        (2.4f * outlineThickness).coerceIn(1.2f, 6.0f)

    fun gizmoScale(eye: Vec3, origin: Vec3): Float =
        (eye.distanceTo(origin) * 0.16f).coerceIn(0.45f, 18.0f)
}

class RibbonBuilder(initialVertexCapacity: Int = 4096) {
    var vertices: FloatArray = FloatArray(max(initialVertexCapacity, 16) * FLOATS_PER_VERTEX)
        private set
    var indices: IntArray = IntArray(max(initialVertexCapacity, 16) * 2)
        private set
    var vertexCount: Int = 0
        private set
    var indexCount: Int = 0
        private set

    fun reset() {
        vertexCount = 0
        indexCount = 0
    }

    fun addVertex(position: Vec3, color: FloatArray): Int {
        ensureVertexCapacity(vertexCount + 1)
        val base = vertexCount * FLOATS_PER_VERTEX
        vertices[base] = position.x
        vertices[base + 1] = position.y
        vertices[base + 2] = position.z
        vertices[base + 3] = color.getOrElse(0) { 1f }
        vertices[base + 4] = color.getOrElse(1) { 1f }
        vertices[base + 5] = color.getOrElse(2) { 1f }
        vertices[base + 6] = color.getOrElse(3) { 1f }
        vertices[base + 7] = 0f
        vertices[base + 8] = 0f
        vertices[base + 9] = 0f
        vertices[base + 10] = 0f
        vertices[base + 11] = 1f
        vertices[base + 12] = 1f
        return vertexCount++
    }

    fun addTriangle(a: Int, b: Int, c: Int) {
        ensureIndexCapacity(indexCount + 3)
        indices[indexCount++] = a
        indices[indexCount++] = b
        indices[indexCount++] = c
    }

    fun addSegment(
        start: Vec3,
        end: Vec3,
        color: FloatArray,
        widthPx: Float,
        eye: Vec3,
        fovDeg: Float,
        viewportHeightPx: Float
    ) {
        val direction = end - start
        val length = direction.length()
        if (!length.isFinite() || length < 1e-7f) return
        val axis = direction / length
        val halfStart = OverlayMetrics.widthPxToWorld(
            widthPx, eye.distanceTo(start), fovDeg, viewportHeightPx
        ) * 0.5f
        val halfEnd = OverlayMetrics.widthPxToWorld(
            widthPx, eye.distanceTo(end), fovDeg, viewportHeightPx
        ) * 0.5f
        if (halfStart <= 0f || halfEnd <= 0f) return
        val sideStart = ribbonSide(axis, start - eye)
        val sideEnd = ribbonSide(axis, end - eye)
        val extendedStart = start - axis * halfStart
        val extendedEnd = end + axis * halfEnd
        val v0 = addVertex(extendedStart + sideStart * halfStart, color)
        val v1 = addVertex(extendedStart - sideStart * halfStart, color)
        val v2 = addVertex(extendedEnd + sideEnd * halfEnd, color)
        val v3 = addVertex(extendedEnd - sideEnd * halfEnd, color)
        addTriangle(v0, v1, v2)
        addTriangle(v1, v3, v2)
    }

    fun addPolyline(
        points: List<Vec3>,
        closed: Boolean,
        color: FloatArray,
        widthPx: Float,
        eye: Vec3,
        fovDeg: Float,
        viewportHeightPx: Float
    ) {
        if (points.size < 2) return
        for (i in 0 until points.size - 1) {
            addSegment(points[i], points[i + 1], color, widthPx, eye, fovDeg, viewportHeightPx)
        }
        if (closed && points.size > 2) {
            addSegment(points.last(), points.first(), color, widthPx, eye, fovDeg, viewportHeightPx)
        }
    }

    fun addRing(
        center: Vec3,
        u: Vec3,
        v: Vec3,
        radius: Float,
        segments: Int,
        color: FloatArray,
        widthPx: Float,
        eye: Vec3,
        fovDeg: Float,
        viewportHeightPx: Float
    ) {
        if (!radius.isFinite() || radius <= 0f || segments < 3) return
        val points = ArrayList<Vec3>(segments)
        for (s in 0 until segments) {
            val angle = (2.0 * PI * s / segments).toFloat()
            points.add(center + u * (cos(angle) * radius) + v * (sin(angle) * radius))
        }
        addPolyline(points, true, color, widthPx, eye, fovDeg, viewportHeightPx)
    }

    fun addCameraFacingRing(
        center: Vec3,
        radiusPx: Float,
        segments: Int,
        color: FloatArray,
        widthPx: Float,
        eye: Vec3,
        fovDeg: Float,
        viewportHeightPx: Float
    ) {
        val viewDirection = center - eye
        val distance = viewDirection.length()
        if (!distance.isFinite() || distance < 1e-6f) return
        val forward = viewDirection / distance
        val helper = if (abs(forward.y) < 0.9f) Vec3.UP else Vec3.UNIT_X
        val right = forward.cross(helper).normalized()
        if (right.lengthSquared() < 1e-8f) return
        val up = right.cross(forward).normalized()
        val radius = OverlayMetrics.widthPxToWorld(radiusPx, distance, fovDeg, viewportHeightPx)
        addRing(center, right, up, radius, segments, color, widthPx, eye, fovDeg, viewportHeightPx)
    }

    fun addCone(tip: Vec3, axis: Vec3, length: Float, radius: Float, segments: Int, color: FloatArray) {
        if (!length.isFinite() || !radius.isFinite() || length <= 0f || radius <= 0f || segments < 3) return
        val direction = axis.normalized()
        if (direction.lengthSquared() < 1e-8f) return
        val helper = if (abs(direction.y) < 0.9f) Vec3.UP else Vec3.UNIT_X
        val u = direction.cross(helper).normalized()
        val v = direction.cross(u).normalized()
        val baseCenter = tip - direction * length
        val apex = addVertex(tip, color)
        val centerVertex = addVertex(baseCenter, color)
        val ring = IntArray(segments)
        for (s in 0 until segments) {
            val angle = (2.0 * PI * s / segments).toFloat()
            val point = baseCenter + u * (cos(angle) * radius) + v * (sin(angle) * radius)
            ring[s] = addVertex(point, color)
        }
        for (s in 0 until segments) {
            val next = (s + 1) % segments
            addTriangle(apex, ring[next], ring[s])
            addTriangle(centerVertex, ring[s], ring[next])
        }
    }

    fun addCube(center: Vec3, halfExtent: Float, color: FloatArray) {
        if (!halfExtent.isFinite() || halfExtent <= 0f) return
        val h = halfExtent
        val corners = arrayOf(
            Vec3(center.x - h, center.y - h, center.z - h),
            Vec3(center.x + h, center.y - h, center.z - h),
            Vec3(center.x + h, center.y + h, center.z - h),
            Vec3(center.x - h, center.y + h, center.z - h),
            Vec3(center.x - h, center.y - h, center.z + h),
            Vec3(center.x + h, center.y - h, center.z + h),
            Vec3(center.x + h, center.y + h, center.z + h),
            Vec3(center.x - h, center.y + h, center.z + h)
        )
        val vertexIds = IntArray(corners.size) { addVertex(corners[it], color) }
        val faces = intArrayOf(
            0, 1, 2, 0, 2, 3,
            5, 4, 7, 5, 7, 6,
            4, 0, 3, 4, 3, 7,
            1, 5, 6, 1, 6, 2,
            3, 2, 6, 3, 6, 7,
            4, 5, 1, 4, 1, 0
        )
        var i = 0
        while (i + 2 < faces.size) {
            addTriangle(vertexIds[faces[i]], vertexIds[faces[i + 1]], vertexIds[faces[i + 2]])
            i += 3
        }
    }

    private fun ribbonSide(axis: Vec3, viewDirection: Vec3): Vec3 {
        val side = axis.cross(viewDirection)
        if (side.lengthSquared() > 1e-10f) return side.normalized()
        val helper = if (abs(axis.y) < 0.9f) Vec3.UP else Vec3.UNIT_X
        val fallback = axis.cross(helper)
        return if (fallback.lengthSquared() > 1e-10f) fallback.normalized() else Vec3.UNIT_X
    }

    private fun ensureVertexCapacity(required: Int) {
        if (required * FLOATS_PER_VERTEX <= vertices.size) return
        var next = max(vertices.size, FLOATS_PER_VERTEX)
        while (next < required * FLOATS_PER_VERTEX) next *= 2
        vertices = vertices.copyOf(next)
    }

    private fun ensureIndexCapacity(required: Int) {
        if (required <= indices.size) return
        var next = max(indices.size, 16)
        while (next < required) next *= 2
        indices = indices.copyOf(next)
    }

    companion object {
        const val FLOATS_PER_VERTEX: Int = 13
        const val STRIDE_BYTES: Int = FLOATS_PER_VERTEX * 4
        const val POSITION_OFFSET_BYTES: Int = 0
        const val COLOR_OFFSET_BYTES: Int = 12
        const val UV_OFFSET_BYTES: Int = 28
        const val TANGENTS_OFFSET_BYTES: Int = 36
    }
}

val AABB_EDGE_INDICES = intArrayOf(
    0, 1, 1, 2, 2, 3, 3, 0,
    4, 5, 5, 6, 6, 7, 7, 4,
    0, 4, 1, 5, 2, 6, 3, 7
)

class SelectedOutlineCache(
    val vertices: FloatArray,
    val indices: IntArray,
    val localAabbCorners: FloatArray,
    val edgeV0: IntArray,
    val edgeV1: IntArray,
    val edgeTri0: IntArray,
    val edgeTri1: IntArray,
    val triNormals: FloatArray,
    val triCenters: FloatArray,
    val triFrontFacing: BooleanArray
) {
    val edgeCount: Int get() = edgeV0.size
    val triCount: Int get() = triFrontFacing.size
}

fun buildSelectedOutlineCache(mesh: MeshData): SelectedOutlineCache {
    val aabb = mesh.computeAABB()
    val mn = aabb.min
    val mx = aabb.max
    val corners = floatArrayOf(
        mn.x, mn.y, mn.z,
        mx.x, mn.y, mn.z,
        mx.x, mx.y, mn.z,
        mn.x, mx.y, mn.z,
        mn.x, mn.y, mx.z,
        mx.x, mn.y, mx.z,
        mx.x, mx.y, mx.z,
        mn.x, mx.y, mx.z
    )
    val vCount = mesh.vertexCount
    val triCount = mesh.triangleCount
    if (vCount <= 0 || triCount <= 0 || triCount > 6000) {
        return SelectedOutlineCache(
            vertices = mesh.vertices,
            indices = mesh.indices,
            localAabbCorners = corners,
            edgeV0 = IntArray(0),
            edgeV1 = IntArray(0),
            edgeTri0 = IntArray(0),
            edgeTri1 = IntArray(0),
            triNormals = FloatArray(0),
            triCenters = FloatArray(0),
            triFrontFacing = BooleanArray(0)
        )
    }
    val verts = mesh.vertices
    val indices = mesh.indices
    val triNormals = FloatArray(triCount * 3)
    val triCenters = FloatArray(triCount * 3)
    val edgeMap = HashMap<Long, Int>(triCount * 2)
    val eV0 = ArrayList<Int>(triCount * 2)
    val eV1 = ArrayList<Int>(triCount * 2)
    val eT0 = ArrayList<Int>(triCount * 2)
    val eT1 = ArrayList<Int>(triCount * 2)

    fun addEdge(a: Int, b: Int, triIdx: Int) {
        val lo = min(a, b)
        val hi = max(a, b)
        val key = (lo.toLong() shl 32) or (hi.toLong() and 0xFFFFFFFFL)
        val existingIdx = edgeMap[key]
        if (existingIdx == null) {
            edgeMap[key] = eV0.size
            eV0.add(lo)
            eV1.add(hi)
            eT0.add(triIdx)
            eT1.add(-1)
        } else if (eT1[existingIdx] < 0) {
            eT1[existingIdx] = triIdx
        }
    }

    var validTris = 0
    var idxPos = 0
    while (idxPos + 2 < indices.size && validTris < triCount) {
        val i0 = indices[idxPos]
        val i1 = indices[idxPos + 1]
        val i2 = indices[idxPos + 2]
        idxPos += 3
        if (i0 !in 0 until vCount || i1 !in 0 until vCount || i2 !in 0 until vCount) continue
        val b0 = i0 * 3
        val b1 = i1 * 3
        val b2 = i2 * 3
        val x0 = verts[b0]
        val y0 = verts[b0 + 1]
        val z0 = verts[b0 + 2]
        val x1 = verts[b1]
        val y1 = verts[b1 + 1]
        val z1 = verts[b1 + 2]
        val x2 = verts[b2]
        val y2 = verts[b2 + 1]
        val z2 = verts[b2 + 2]
        val e1x = x1 - x0
        val e1y = y1 - y0
        val e1z = z1 - z0
        val e2x = x2 - x0
        val e2y = y2 - y0
        val e2z = z2 - z0
        val tb = validTris * 3
        triNormals[tb] = e1y * e2z - e1z * e2y
        triNormals[tb + 1] = e1z * e2x - e1x * e2z
        triNormals[tb + 2] = e1x * e2y - e1y * e2x
        triCenters[tb] = (x0 + x1 + x2) * (1f / 3f)
        triCenters[tb + 1] = (y0 + y1 + y2) * (1f / 3f)
        triCenters[tb + 2] = (z0 + z1 + z2) * (1f / 3f)
        addEdge(i0, i1, validTris)
        addEdge(i1, i2, validTris)
        addEdge(i2, i0, validTris)
        validTris++
    }

    return SelectedOutlineCache(
        vertices = mesh.vertices,
        indices = mesh.indices,
        localAabbCorners = corners,
        edgeV0 = eV0.toIntArray(),
        edgeV1 = eV1.toIntArray(),
        edgeTri0 = eT0.toIntArray(),
        edgeTri1 = eT1.toIntArray(),
        triNormals = triNormals,
        triCenters = triCenters,
        triFrontFacing = BooleanArray(validTris)
    )
}

fun worldUpper3x3Determinant(world: Mat4): Float {
    val m = world.m
    return m[0] * (m[5] * m[10] - m[9] * m[6]) -
        m[4] * (m[1] * m[10] - m[9] * m[2]) +
        m[8] * (m[1] * m[6] - m[5] * m[2])
}

object SilhouetteEdges {
    fun computeFrontFacing(
        triNormals: FloatArray,
        triCenters: FloatArray,
        triCount: Int,
        localEye: Vec3,
        determinantSign: Float,
        out: BooleanArray
    ) {
        val count = min(triCount, out.size)
        for (t in 0 until count) {
            val tb = t * 3
            if (tb + 2 >= triNormals.size || tb + 2 >= triCenters.size) {
                out[t] = false
                continue
            }
            val dot = triNormals[tb] * (localEye.x - triCenters[tb]) +
                triNormals[tb + 1] * (localEye.y - triCenters[tb + 1]) +
                triNormals[tb + 2] * (localEye.z - triCenters[tb + 2])
            out[t] = (dot * determinantSign) >= 0f
        }
    }

    fun isSilhouetteEdge(
        tri0: Int,
        tri1: Int,
        frontFacing: BooleanArray,
        drawAllFrontBoundary: Boolean
    ): Boolean {
        if (tri0 !in frontFacing.indices) return false
        if (tri1 < 0) return frontFacing[tri0] || drawAllFrontBoundary
        if (tri1 !in frontFacing.indices) return frontFacing[tri0]
        return frontFacing[tri0] != frontFacing[tri1]
    }
}

object NativeOverlayGeometry {
    private val axisVectors = arrayOf(Vec3.UNIT_X, Vec3.UNIT_Y, Vec3.UNIT_Z)
    private val axisColors = arrayOf(
        OverlayColor.argbToLinear(0xFFF23D3DL),
        OverlayColor.argbToLinear(0xFF3DE057L),
        OverlayColor.argbToLinear(0xFF3D8AFAL)
    )
    private val highlightColor = OverlayColor.argbToLinear(0xFFFFEB3DL)

    fun addSelectionOutline(
        builder: RibbonBuilder,
        scene: StudioScene,
        node: SceneNode,
        outlineCache: SelectedOutlineCache?,
        eye: Vec3,
        outlineColorHex: Long,
        outlineThickness: Float,
        fovDeg: Float,
        viewportHeightPx: Float
    ) {
        val world = scene.getWorldMatrix(node.id)
        val color = OverlayColor.argbToLinear(outlineColorHex)
        val strokePx = OverlayMetrics.outlineStrokePx(outlineThickness)
        val mesh = node.mesh
        if (node.type != NodeType.MESH || mesh == null || mesh.vertexCount <= 0 || mesh.triangleCount <= 0) {
            val position = Vec3(world.m[12], world.m[13], world.m[14])
            builder.addCameraFacingRing(
                position, 22f, 36, color, strokePx, eye, fovDeg, viewportHeightPx
            )
            return
        }
        if (outlineCache != null && outlineCache.edgeCount > 0 && outlineCache.triCount > 0) {
            val determinant = worldUpper3x3Determinant(world)
            if (abs(determinant) > 1e-8f) {
                val determinantSign = if (determinant < 0f) -1f else 1f
                val localEye = world.inverse().transformPoint(eye)
                SilhouetteEdges.computeFrontFacing(
                    outlineCache.triNormals,
                    outlineCache.triCenters,
                    outlineCache.triCount,
                    localEye,
                    determinantSign,
                    outlineCache.triFrontFacing
                )
                val verts = mesh.vertices
                val drawAllFrontBoundary = outlineCache.edgeCount < 24
                var drawn = 0
                for (e in 0 until outlineCache.edgeCount) {
                    val isSilhouette = SilhouetteEdges.isSilhouetteEdge(
                        outlineCache.edgeTri0[e],
                        outlineCache.edgeTri1[e],
                        outlineCache.triFrontFacing,
                        drawAllFrontBoundary
                    )
                    if (!isSilhouette) continue
                    val b0 = outlineCache.edgeV0[e] * 3
                    val b1 = outlineCache.edgeV1[e] * 3
                    if (b0 + 2 >= verts.size || b1 + 2 >= verts.size) continue
                    val start = world.transformPoint(Vec3(verts[b0], verts[b0 + 1], verts[b0 + 2]))
                    val end = world.transformPoint(Vec3(verts[b1], verts[b1 + 1], verts[b1 + 2]))
                    builder.addSegment(start, end, color, strokePx, eye, fovDeg, viewportHeightPx)
                    drawn++
                }
                if (drawn > 0) return
            }
        }
        val corners = outlineCache?.localAabbCorners ?: run {
            val aabb = mesh.computeAABB()
            val mn = aabb.min
            val mx = aabb.max
            floatArrayOf(
                mn.x, mn.y, mn.z, mx.x, mn.y, mn.z, mx.x, mx.y, mn.z, mn.x, mx.y, mn.z,
                mn.x, mn.y, mx.z, mx.x, mn.y, mx.z, mx.x, mx.y, mx.z, mn.x, mx.y, mx.z
            )
        }
        var idx = 0
        while (idx + 1 < AABB_EDGE_INDICES.size) {
            val a = AABB_EDGE_INDICES[idx] * 3
            val b = AABB_EDGE_INDICES[idx + 1] * 3
            idx += 2
            if (a + 2 >= corners.size || b + 2 >= corners.size) continue
            val start = world.transformPoint(Vec3(corners[a], corners[a + 1], corners[a + 2]))
            val end = world.transformPoint(Vec3(corners[b], corners[b + 1], corners[b + 2]))
            builder.addSegment(start, end, color, strokePx, eye, fovDeg, viewportHeightPx)
        }
    }

    fun addTransformGizmo(
        builder: RibbonBuilder,
        scene: StudioScene,
        node: SceneNode,
        tool: GizmoTool,
        activeAxis: Int,
        eye: Vec3,
        fovDeg: Float,
        viewportHeightPx: Float
    ) {
        if (tool == GizmoTool.SELECT) return
        val world = scene.getWorldMatrix(node.id)
        val origin = Vec3(world.m[12], world.m[13], world.m[14])
        val scale = OverlayMetrics.gizmoScale(eye, origin)
        for (axis in 0..2) {
            val color = if (axis == activeAxis) highlightColor else axisColors[axis]
            when (tool) {
                GizmoTool.MOVE -> {
                    val tip = origin + axisVectors[axis] * (scale * 1.15f)
                    val coneLength = OverlayMetrics.widthPxToWorld(
                        18f, eye.distanceTo(tip), fovDeg, viewportHeightPx
                    ).coerceAtMost(scale * 0.45f)
                    val coneRadius = OverlayMetrics.widthPxToWorld(
                        8.5f, eye.distanceTo(tip), fovDeg, viewportHeightPx
                    )
                    val lineEnd = tip - axisVectors[axis] * coneLength
                    builder.addSegment(
                        origin, lineEnd, color,
                        if (axis == activeAxis) 5.5f else 4.2f,
                        eye, fovDeg, viewportHeightPx
                    )
                    builder.addCone(tip, axisVectors[axis], coneLength, coneRadius, 14, color)
                }
                GizmoTool.SCALE -> {
                    val tip = origin + axisVectors[axis] * (scale * 1.08f)
                    builder.addSegment(
                        origin, tip, color,
                        if (axis == activeAxis) 5.5f else 4.2f,
                        eye, fovDeg, viewportHeightPx
                    )
                    val halfExtent = OverlayMetrics.widthPxToWorld(
                        8f, eye.distanceTo(tip), fovDeg, viewportHeightPx
                    )
                    builder.addCube(tip, halfExtent, color)
                }
                GizmoTool.ROTATE -> {
                    val u = when (axis) {
                        0 -> Vec3.UNIT_Y
                        else -> Vec3.UNIT_X
                    }
                    val v = when (axis) {
                        0 -> Vec3.UNIT_Z
                        1 -> Vec3.UNIT_Z
                        else -> Vec3.UNIT_Y
                    }
                    builder.addRing(
                        origin, u, v, scale, 36, color,
                        if (axis == activeAxis) 4.8f else 3.2f,
                        eye, fovDeg, viewportHeightPx
                    )
                }
                GizmoTool.SELECT -> Unit
            }
        }
    }
}

object IdleFramePolicy {
    const val HEARTBEAT_INTERVAL_MS: Long = 100L

    fun shouldRender(
        inputsChanged: Boolean,
        motionActive: Boolean,
        hasPendingWork: Boolean,
        hasPresentedFrame: Boolean,
        surfaceReady: Boolean,
        nowMs: Long,
        lastRenderMs: Long
    ): Boolean {
        if (!surfaceReady) return false
        if (!hasPresentedFrame) return true
        if (inputsChanged || motionActive || hasPendingWork) return true
        if (lastRenderMs <= 0L) return true
        return nowMs - lastRenderMs >= HEARTBEAT_INTERVAL_MS
    }

    fun isHeartbeatRender(
        inputsChanged: Boolean,
        motionActive: Boolean,
        hasPendingWork: Boolean,
        hasPresentedFrame: Boolean
    ): Boolean = hasPresentedFrame && !inputsChanged && !motionActive && !hasPendingWork
}
