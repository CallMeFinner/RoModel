package com.logosforgestudios.romodel.engine.mesh

import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.scene.MeshData
import com.logosforgestudios.romodel.engine.scene.SculptBrush
import com.logosforgestudios.romodel.engine.scene.SculptFalloff
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.math.tan

data class SculptBrushPreset(
    val radius: Float,
    val strength: Float,
    val falloff: SculptFalloff
)

object SculptTools {

    fun presetFor(brush: SculptBrush): SculptBrushPreset = when (brush) {
        SculptBrush.DRAW -> SculptBrushPreset(0.65f, 0.28f, SculptFalloff.SMOOTH)
        SculptBrush.CLAY -> SculptBrushPreset(0.8f, 0.18f, SculptFalloff.SMOOTH)
        SculptBrush.GRAB -> SculptBrushPreset(1.2f, 0.5f, SculptFalloff.SMOOTH)
        SculptBrush.INFLATE -> SculptBrushPreset(0.7f, 0.22f, SculptFalloff.SMOOTH)
        SculptBrush.PINCH -> SculptBrushPreset(0.5f, 0.3f, SculptFalloff.SHARP)
        SculptBrush.SMOOTH -> SculptBrushPreset(0.9f, 0.4f, SculptFalloff.SMOOTH)
        SculptBrush.CREASE -> SculptBrushPreset(0.45f, 0.35f, SculptFalloff.SHARP)
        SculptBrush.FLATTEN -> SculptBrushPreset(0.8f, 0.4f, SculptFalloff.CONSTANT)
    }

    fun isLowPolyForSculpt(vertexCount: Int): Boolean = vertexCount in 1 until 500

    const val FRONT_FACE_MIN_DOT = -0.2f

    fun isFrontFacing(nx: Float, ny: Float, nz: Float, ref: Vec3, minDot: Float = FRONT_FACE_MIN_DOT): Boolean {
        val nLen = sqrt(nx * nx + ny * ny + nz * nz)
        val rLen = ref.length()
        if (nLen <= 1e-8f || rLen <= 1e-8f || !nLen.isFinite() || !rLen.isFinite()) return true
        val dot = (nx * ref.x + ny * ref.y + nz * ref.z) / (nLen * rLen)
        return dot > minDot
    }

    fun projectedBrushRadiusPx(radiusWorld: Float, distance: Float, fovDeg: Float, viewportHeightPx: Float): Float {
        if (radiusWorld <= 0f || distance <= 1e-6f || viewportHeightPx <= 0f) return 0f
        val safeFov = fovDeg.coerceIn(10f, 120f)
        val halfFovRad = safeFov * 0.5f * (kotlin.math.PI.toFloat() / 180f)
        val denom = 2f * distance * tan(halfFovRad)
        if (denom <= 1e-6f || !denom.isFinite()) return 0f
        return radiusWorld * viewportHeightPx / denom
    }


    private data class WeldKey(val qx: Int, val qy: Int, val qz: Int)

    fun weldGroupIds(vertices: FloatArray): IntArray {
        val vCount = vertices.size / 3
        val ids = IntArray(vCount)
        val seen = HashMap<WeldKey, Int>(vCount * 2)
        for (v in 0 until vCount) {
            val p = v * 3
            val key = WeldKey(
                (vertices[p] * 10000f).roundToInt(),
                (vertices[p + 1] * 10000f).roundToInt(),
                (vertices[p + 2] * 10000f).roundToInt()
            )
            ids[v] = seen.getOrPut(key) { v }
        }
        return ids
    }

    fun syncCoincidentValues(vertices: FloatArray, values: FloatArray, mode: Int) {
        val vCount = minOf(vertices.size / 3, values.size)
        if (vCount <= 0) return
        val ids = weldGroupIds(vertices)
        val sums = HashMap<Int, Float>()
        val counts = HashMap<Int, Int>()
        for (v in 0 until vCount) {
            val g = ids[v]
            val cur = sums[g]
            sums[g] = when {
                cur == null -> values[v]
                mode > 0 -> max(cur, values[v])
                mode < 0 -> minOf(cur, values[v])
                else -> cur + values[v]
            }
            counts[g] = (counts[g] ?: 0) + 1
        }
        for (v in 0 until vCount) {
            val g = ids[v]
            val total = sums[g] ?: values[v]
            values[v] = if (mode == 0) total / (counts[g] ?: 1) else total
        }
    }

    fun falloff(t: Float, type: SculptFalloff): Float {
        val clamped = t.coerceIn(0f, 1f)
        return when (type) {
            SculptFalloff.SMOOTH -> clamped * clamped * (3f - 2f * clamped)
            SculptFalloff.SHARP -> clamped * clamped * clamped
            SculptFalloff.CONSTANT -> 1f
        }
    }

    fun stabilizedHit(previous: Vec3?, raw: Vec3, amount: Float): Vec3 {
        if (previous == null) return raw
        val follow = (1f - amount.coerceIn(0f, 0.9f)).coerceIn(0.1f, 1f)
        return previous.lerp(raw, follow)
    }

    fun dabPositions(from: Vec3?, to: Vec3, radius: Float, maxDabs: Int): List<Vec3> {
        if (from == null) return listOf(to)
        val distance = from.distanceTo(to)
        val spacing = max(radius * 0.25f, 0.001f)
        val steps = ceil(distance / spacing).toInt().coerceIn(1, maxDabs.coerceAtLeast(1))
        return (1..steps).map { step -> from.lerp(to, step.toFloat() / steps.toFloat()) }
    }

    fun dabStrength(strength: Float, dabCount: Int, brush: SculptBrush): Float {
        if (brush == SculptBrush.GRAB || dabCount <= 1) return strength
        return strength / dabCount.toFloat()
    }

    fun maxDabsForVertexCount(vertexCount: Int): Int = when {
        vertexCount > 60000 -> 6
        vertexCount > 25000 -> 12
        else -> 24
    }

    fun boundsCenter(mesh: MeshData): Vec3 {
        if (mesh.vertexCount == 0) return Vec3.ZERO
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY
        var i = 0
        while (i + 2 < mesh.vertices.size) {
            val x = mesh.vertices[i]
            val y = mesh.vertices[i + 1]
            val z = mesh.vertices[i + 2]
            if (x < minX) minX = x
            if (y < minY) minY = y
            if (z < minZ) minZ = z
            if (x > maxX) maxX = x
            if (y > maxY) maxY = y
            if (z > maxZ) maxZ = z
            i += 3
        }
        return Vec3((minX + maxX) * 0.5f, (minY + maxY) * 0.5f, (minZ + maxZ) * 0.5f)
    }

    fun mirroredHit(hit: Vec3, center: Vec3, signX: Float, signY: Float, signZ: Float): Vec3 = Vec3(
        center.x + (hit.x - center.x) * signX,
        center.y + (hit.y - center.y) * signY,
        center.z + (hit.z - center.z) * signZ
    )
}
