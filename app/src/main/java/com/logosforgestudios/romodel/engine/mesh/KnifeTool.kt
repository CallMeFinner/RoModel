package com.logosforgestudios.romodel.engine.mesh

import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.scene.MeshData
import kotlin.math.abs
import kotlin.math.sqrt

object KnifeTool {

    fun cut(
        mesh: MeshData,
        start: Vec3,
        end: Vec3,
        planeUp: Vec3 = Vec3(0f, 1f, 0f)
    ): MeshData {
        val dir = (end - start).normalized()
        if (dir.lengthSquared() < 1e-10f) return mesh.deepCopy()

        var nx = dir.y * planeUp.z - dir.z * planeUp.y
        var ny = dir.z * planeUp.x - dir.x * planeUp.z
        var nz = dir.x * planeUp.y - dir.y * planeUp.x
        val nLen = sqrt(nx * nx + ny * ny + nz * nz)
        if (nLen < 1e-8f) return mesh.deepCopy()
        nx /= nLen
        ny /= nLen
        nz /= nLen

        val pd = nx * start.x + ny * start.y + nz * start.z

        fun signedDist(vIdx: Int): Float {
            val b = vIdx * 3
            return nx * mesh.vertices[b] + ny * mesh.vertices[b + 1] + nz * mesh.vertices[b + 2] - pd
        }

        val outVerts = mesh.vertices.toMutableList()
        val outNorms = mesh.normals.toMutableList()
        val outUvs = mesh.uvs.toMutableList()
        val outInds = ArrayList<Int>(mesh.indices.size + 128)

        val edgeCache = HashMap<Long, Int>()

        fun edgeKey(a: Int, b: Int): Long {
            val lo = minOf(a, b).toLong()
            val hi = maxOf(a, b).toLong()
            return (lo shl 32) or hi
        }

        fun interpolatedVertex(aIdx: Int, bIdx: Int): Int {
            val key = edgeKey(aIdx, bIdx)
            edgeCache[key]?.let { return it }

            val da = signedDist(aIdx)
            val db = signedDist(bIdx)
            val denom = db - da
            val t = if (abs(denom) < 1e-8f) 0.5f else (-da / denom).coerceIn(0f, 1f)

            val newIdx = outVerts.size / 3
            val pa = aIdx * 3
            val pb = bIdx * 3
            outVerts.add(outVerts[pa] + (outVerts[pb] - outVerts[pa]) * t)
            outVerts.add(outVerts[pa + 1] + (outVerts[pb + 1] - outVerts[pa + 1]) * t)
            outVerts.add(outVerts[pa + 2] + (outVerts[pb + 2] - outVerts[pa + 2]) * t)

            if (pa + 2 < outNorms.size && pb + 2 < outNorms.size) {
                outNorms.add(outNorms[pa] + (outNorms[pb] - outNorms[pa]) * t)
                outNorms.add(outNorms[pa + 1] + (outNorms[pb + 1] - outNorms[pa + 1]) * t)
                outNorms.add(outNorms[pa + 2] + (outNorms[pb + 2] - outNorms[pa + 2]) * t)
            } else {
                outNorms.add(0f)
                outNorms.add(1f)
                outNorms.add(0f)
            }

            val ua = aIdx * 2
            val ub = bIdx * 2
            if (ua + 1 < outUvs.size && ub + 1 < outUvs.size) {
                outUvs.add(outUvs[ua] + (outUvs[ub] - outUvs[ua]) * t)
                outUvs.add(outUvs[ua + 1] + (outUvs[ub + 1] - outUvs[ua + 1]) * t)
            } else {
                outUvs.add(0f)
                outUvs.add(0f)
            }

            edgeCache[key] = newIdx
            return newIdx
        }

        val triCount = mesh.triangleCount
        val vCount = mesh.vertexCount
        val eps = 1e-5f

        for (f in 0 until triCount) {
            val base = f * 3
            val i0 = mesh.indices[base]
            val i1 = mesh.indices[base + 1]
            val i2 = mesh.indices[base + 2]
            if (i0 !in 0 until vCount || i1 !in 0 until vCount || i2 !in 0 until vCount) continue

            val d0 = signedDist(i0)
            val d1 = signedDist(i1)
            val d2 = signedDist(i2)

            val s0 = if (d0 > eps) 1 else if (d0 < -eps) -1 else 0
            val s1 = if (d1 > eps) 1 else if (d1 < -eps) -1 else 0
            val s2 = if (d2 > eps) 1 else if (d2 < -eps) -1 else 0

            if (s0 >= 0 && s1 >= 0 && s2 >= 0) {
                outInds.add(i0)
                outInds.add(i1)
                outInds.add(i2)
                continue
            }
            if (s0 <= 0 && s1 <= 0 && s2 <= 0) {
                outInds.add(i0)
                outInds.add(i1)
                outInds.add(i2)
                continue
            }

            val ring = arrayOf(i0 to d0, i1 to d1, i2 to d2)
            emitClippedHalf(ring, keepPositive = true, outInds = outInds, interpolate = ::interpolatedVertex, eps = eps)
            emitClippedHalf(ring, keepPositive = false, outInds = outInds, interpolate = ::interpolatedVertex, eps = eps)
        }

        return MeshData(
            vertices = outVerts.toFloatArray(),
            normals = outNorms.toFloatArray(),
            uvs = outUvs.toFloatArray(),
            indices = outInds.toIntArray()
        ).recomputeNormals()
    }

    private fun emitClippedHalf(
        ring: Array<Pair<Int, Float>>,
        keepPositive: Boolean,
        outInds: MutableList<Int>,
        interpolate: (Int, Int) -> Int,
        eps: Float
    ) {
        val poly = ArrayList<Int>(4)
        fun isInside(d: Float): Boolean = if (keepPositive) d >= -eps else d <= eps
        fun isStrictlyOutside(d: Float): Boolean = if (keepPositive) d < -eps else d > eps
        fun isStrictlyInside(d: Float): Boolean = if (keepPositive) d > eps else d < -eps

        fun appendUnique(v: Int) {
            if (poly.isEmpty() || poly.last() != v) {
                poly.add(v)
            }
        }

        for (i in 0 until 3) {
            val (aIdx, da) = ring[i]
            val (bIdx, db) = ring[(i + 1) % 3]
            val aIn = isInside(da)
            val bIn = isInside(db)

            if (aIn && bIn) {
                appendUnique(bIdx)
            } else if (aIn && !bIn) {
                if (isStrictlyInside(da) && isStrictlyOutside(db)) {
                    appendUnique(interpolate(aIdx, bIdx))
                }
            } else if (!aIn && bIn) {
                if (isStrictlyOutside(da) && isStrictlyInside(db)) {
                    appendUnique(interpolate(aIdx, bIdx))
                }
                appendUnique(bIdx)
            }
        }

        if (poly.size > 1 && poly.first() == poly.last()) {
            poly.removeAt(poly.lastIndex)
        }
        if (poly.size < 3) return

        val anchor = poly[0]
        for (k in 1 until poly.size - 1) {
            val b = poly[k]
            val c = poly[k + 1]
            if (anchor != b && b != c && c != anchor) {
                outInds.add(anchor)
                outInds.add(b)
                outInds.add(c)
            }
        }
    }
}
