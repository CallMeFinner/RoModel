package com.logosforgestudios.romodel.engine.mesh

import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.scene.MeshData
import com.logosforgestudios.romodel.engine.scene.SculptBrush
import com.logosforgestudios.romodel.engine.scene.SculptFalloff
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class Axis {
    X,
    Y,
    Z
}

enum class UvProjectionMode {
    BOX,
    PLANAR,
    SPHERICAL
}

object MeshOperations {

    private const val TWO_PI = (PI * 2.0).toFloat()

    private data class PosKey(val qx: Int, val qy: Int, val qz: Int)

    private fun posKeyOf(vertices: FloatArray, vIdx: Int, quant: Float = 10000f): PosKey {
        val p = vIdx * 3
        return PosKey(
            (vertices[p] * quant).roundToInt(),
            (vertices[p + 1] * quant).roundToInt(),
            (vertices[p + 2] * quant).roundToInt()
        )
    }

    private fun faceNormal(vertices: FloatArray, i0: Int, i1: Int, i2: Int): FloatArray {
        val p0 = i0 * 3; val p1 = i1 * 3; val p2 = i2 * 3
        val e1x = vertices[p1] - vertices[p0]
        val e1y = vertices[p1 + 1] - vertices[p0 + 1]
        val e1z = vertices[p1 + 2] - vertices[p0 + 2]
        val e2x = vertices[p2] - vertices[p0]
        val e2y = vertices[p2 + 1] - vertices[p0 + 1]
        val e2z = vertices[p2 + 2] - vertices[p0 + 2]
        val nx = e1y * e2z - e1z * e2y
        val ny = e1z * e2x - e1x * e2z
        val nz = e1x * e2y - e1y * e2x
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        return if (len > 1e-8f) floatArrayOf(nx / len, ny / len, nz / len) else floatArrayOf(0f, 1f, 0f)
    }

    /**
     * Extrudes the selected triangle faces along their averaged outward normal by [distance],
     * creating boundary side walls to keep the mesh closed.
     */
    fun extrudeFaces(mesh: MeshData, faceIndices: Set<Int>, distance: Float): MeshData {
        val triCount = mesh.triangleCount
        val validFaces = faceIndices.filter { it in 0 until triCount }.toSet()
        if (validFaces.isEmpty()) return mesh.deepCopy()

        // Compute averaged outward normal across selected faces
        var avgNx = 0f; var avgNy = 0f; var avgNz = 0f
        for (f in validFaces) {
            val base = f * 3
            val n = faceNormal(mesh.vertices, mesh.indices[base], mesh.indices[base + 1], mesh.indices[base + 2])
            avgNx += n[0]; avgNy += n[1]; avgNz += n[2]
        }
        val nLen = sqrt(avgNx * avgNx + avgNy * avgNy + avgNz * avgNz)
        if (nLen > 1e-8f) {
            avgNx /= nLen; avgNy /= nLen; avgNz /= nLen
        } else {
            avgNx = 0f; avgNy = 1f; avgNz = 0f
        }

        val dx = avgNx * distance
        val dy = avgNy * distance
        val dz = avgNz * distance

        val verts = mesh.vertices.toMutableList()
        val norms = mesh.normals.toMutableList()
        val uvs = mesh.uvs.toMutableList()
        val inds = mesh.indices.copyOf().toMutableList()

        // Track directed edges within selected faces by quantized position so split-UV seams still cancel internally
        data class DirEdge(val a: Int, val b: Int, val ka: PosKey, val kb: PosKey)
        val selectedEdges = ArrayList<DirEdge>(validFaces.size * 3)
        val edgeCounts = HashMap<Pair<PosKey, PosKey>, Int>()

        val origToNew = HashMap<Int, Int>()
        fun getExtrudedVertex(origIdx: Int): Int = origToNew.getOrPut(origIdx) {
            val newIdx = verts.size / 3
            val p3 = origIdx * 3
            val p2 = origIdx * 2
            verts.add(mesh.vertices[p3] + dx)
            verts.add(mesh.vertices[p3 + 1] + dy)
            verts.add(mesh.vertices[p3 + 2] + dz)
            norms.add(mesh.normals[p3])
            norms.add(mesh.normals[p3 + 1])
            norms.add(mesh.normals[p3 + 2])
            uvs.add(if (p2 < mesh.uvs.size) mesh.uvs[p2] else 0f)
            uvs.add(if (p2 + 1 < mesh.uvs.size) mesh.uvs[p2 + 1] else 0f)
            newIdx
        }

        for (f in validFaces) {
            val base = f * 3
            val i0 = mesh.indices[base]
            val i1 = mesh.indices[base + 1]
            val i2 = mesh.indices[base + 2]
            val k0 = posKeyOf(mesh.vertices, i0)
            val k1 = posKeyOf(mesh.vertices, i1)
            val k2 = posKeyOf(mesh.vertices, i2)

            selectedEdges.add(DirEdge(i0, i1, k0, k1))
            selectedEdges.add(DirEdge(i1, i2, k1, k2))
            selectedEdges.add(DirEdge(i2, i0, k2, k0))

            edgeCounts[k0 to k1] = (edgeCounts[k0 to k1] ?: 0) + 1
            edgeCounts[k1 to k2] = (edgeCounts[k1 to k2] ?: 0) + 1
            edgeCounts[k2 to k0] = (edgeCounts[k2 to k0] ?: 0) + 1

            inds[base] = getExtrudedVertex(i0)
            inds[base + 1] = getExtrudedVertex(i1)
            inds[base + 2] = getExtrudedVertex(i2)
        }

        // Build side-wall quads on boundary edges (where reverse edge is absent from selection)
        for (e in selectedEdges) {
            if ((edgeCounts[e.kb to e.ka] ?: 0) > 0) continue
            val a = e.a
            val b = e.b
            val aExt = getExtrudedVertex(a)
            val bExt = getExtrudedVertex(b)

            // Create dedicated side-wall vertices for crisp shading
            val baseV = verts.size / 3
            val quadVerts = intArrayOf(a, b, bExt, aExt)
            val wallUvs = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)
            for (q in 0 until 4) {
                val src = quadVerts[q] * 3
                verts.add(verts[src]); verts.add(verts[src + 1]); verts.add(verts[src + 2])
                norms.add(0f); norms.add(1f); norms.add(0f)
                uvs.add(wallUvs[q * 2]); uvs.add(wallUvs[q * 2 + 1])
            }
            inds.add(baseV); inds.add(baseV + 1); inds.add(baseV + 2)
            inds.add(baseV); inds.add(baseV + 2); inds.add(baseV + 3)
        }

        return MeshData(
            vertices = verts.toFloatArray(),
            normals = norms.toFloatArray(),
            uvs = uvs.toFloatArray(),
            indices = inds.toIntArray()
        ).recomputeNormals()
    }

    /**
     * Insets each selected triangle face toward its centroid by [factor] in (0, 1),
     * adding border quads around the inset triangle.
     */
    fun insetFaces(mesh: MeshData, faceIndices: Set<Int>, factor: Float): MeshData {
        val triCount = mesh.triangleCount
        val validFaces = faceIndices.filter { it in 0 until triCount }.toSet()
        if (validFaces.isEmpty()) return mesh.deepCopy()

        val t = factor.coerceIn(0.01f, 0.95f)
        val verts = mesh.vertices.toMutableList()
        val norms = mesh.normals.toMutableList()
        val uvs = mesh.uvs.toMutableList()
        val inds = ArrayList<Int>(mesh.indices.size + validFaces.size * 18)

        for (f in 0 until triCount) {
            val base = f * 3
            val i0 = mesh.indices[base]
            val i1 = mesh.indices[base + 1]
            val i2 = mesh.indices[base + 2]
            if (f !in validFaces) {
                inds.add(i0); inds.add(i1); inds.add(i2)
                continue
            }

            val p0 = i0 * 3; val p1 = i1 * 3; val p2 = i2 * 3
            val cx = (mesh.vertices[p0] + mesh.vertices[p1] + mesh.vertices[p2]) / 3f
            val cy = (mesh.vertices[p0 + 1] + mesh.vertices[p1 + 1] + mesh.vertices[p2 + 1]) / 3f
            val cz = (mesh.vertices[p0 + 2] + mesh.vertices[p1 + 2] + mesh.vertices[p2 + 2]) / 3f

            val u0 = if (i0 * 2 + 1 < mesh.uvs.size) mesh.uvs[i0 * 2] else 0f
            val v0 = if (i0 * 2 + 1 < mesh.uvs.size) mesh.uvs[i0 * 2 + 1] else 0f
            val u1 = if (i1 * 2 + 1 < mesh.uvs.size) mesh.uvs[i1 * 2] else 0f
            val v1 = if (i1 * 2 + 1 < mesh.uvs.size) mesh.uvs[i1 * 2 + 1] else 0f
            val u2 = if (i2 * 2 + 1 < mesh.uvs.size) mesh.uvs[i2 * 2] else 0f
            val v2 = if (i2 * 2 + 1 < mesh.uvs.size) mesh.uvs[i2 * 2 + 1] else 0f
            val cu = (u0 + u1 + u2) / 3f
            val cv = (v0 + v1 + v2) / 3f

            fun addInsetVert(orig: Int, u: Float, v: Float): Int {
                val idx = verts.size / 3
                val p = orig * 3
                verts.add(mesh.vertices[p] + (cx - mesh.vertices[p]) * t)
                verts.add(mesh.vertices[p + 1] + (cy - mesh.vertices[p + 1]) * t)
                verts.add(mesh.vertices[p + 2] + (cz - mesh.vertices[p + 2]) * t)
                norms.add(mesh.normals[p]); norms.add(mesh.normals[p + 1]); norms.add(mesh.normals[p + 2])
                uvs.add(u + (cu - u) * t)
                uvs.add(v + (cv - v) * t)
                return idx
            }

            val n0 = addInsetVert(i0, u0, v0)
            val n1 = addInsetVert(i1, u1, v1)
            val n2 = addInsetVert(i2, u2, v2)

            // Inner triangle
            inds.add(n0); inds.add(n1); inds.add(n2)
            // Three border quads
            inds.add(i0); inds.add(i1); inds.add(n1)
            inds.add(i0); inds.add(n1); inds.add(n0)

            inds.add(i1); inds.add(i2); inds.add(n2)
            inds.add(i1); inds.add(n2); inds.add(n1)

            inds.add(i2); inds.add(i0); inds.add(n0)
            inds.add(i2); inds.add(n0); inds.add(n2)
        }

        return MeshData(
            vertices = verts.toFloatArray(),
            normals = norms.toFloatArray(),
            uvs = uvs.toFloatArray(),
            indices = inds.toIntArray()
        ).recomputeNormals()
    }

    /**
     * Performs 1-to-4 midpoint triangle subdivision, with optional Laplacian vertex smoothing.
     */
    fun subdivideSimple(mesh: MeshData, smooth: Boolean = false): MeshData {
        if (mesh.triangleCount == 0) return mesh.deepCopy()

        val verts = mesh.vertices.toMutableList()
        val norms = mesh.normals.toMutableList()
        val uvs = mesh.uvs.toMutableList()
        val srcDensity = mesh.hairDensity
        val density: MutableList<Float>? = srcDensity?.let { src ->
            MutableList(mesh.vertexCount) { i -> (src.getOrNull(i) ?: 0f).coerceIn(0f, 1f) }
        }
        val newIndices = IntArray(mesh.indices.size * 4)
        val edgeMidCache = HashMap<Long, Int>()

        fun midpoint(a: Int, b: Int): Int {
            val lo = min(a, b).toLong()
            val hi = max(a, b).toLong()
            val key = (lo shl 32) or hi
            return edgeMidCache.getOrPut(key) {
                val idx = verts.size / 3
                val pa = a * 3; val pb = b * 3
                verts.add((verts[pa] + verts[pb]) * 0.5f)
                verts.add((verts[pa + 1] + verts[pb + 1]) * 0.5f)
                verts.add((verts[pa + 2] + verts[pb + 2]) * 0.5f)

                var nx = norms[pa] + norms[pb]
                var ny = norms[pa + 1] + norms[pb + 1]
                var nz = norms[pa + 2] + norms[pb + 2]
                val len = sqrt(nx * nx + ny * ny + nz * nz)
                if (len > 1e-8f) { nx /= len; ny /= len; nz /= len } else { nx = 0f; ny = 1f; nz = 0f }
                norms.add(nx); norms.add(ny); norms.add(nz)

                val ua = if (a * 2 + 1 < uvs.size) uvs[a * 2] else 0f
                val va = if (a * 2 + 1 < uvs.size) uvs[a * 2 + 1] else 0f
                val ub = if (b * 2 + 1 < uvs.size) uvs[b * 2] else 0f
                val vb = if (b * 2 + 1 < uvs.size) uvs[b * 2 + 1] else 0f
                uvs.add((ua + ub) * 0.5f)
                uvs.add((va + vb) * 0.5f)
                if (density != null) {
                    val da = density.getOrNull(a) ?: 0f
                    val db = density.getOrNull(b) ?: 0f
                    density.add(((da + db) * 0.5f).coerceIn(0f, 1f))
                }
                idx
            }
        }

        var outIdx = 0
        var t = 0
        while (t + 2 < mesh.indices.size) {
            val a = mesh.indices[t]
            val b = mesh.indices[t + 1]
            val c = mesh.indices[t + 2]
            t += 3

            val ab = midpoint(a, b)
            val bc = midpoint(b, c)
            val ca = midpoint(c, a)

            newIndices[outIdx++] = a; newIndices[outIdx++] = ab; newIndices[outIdx++] = ca
            newIndices[outIdx++] = ab; newIndices[outIdx++] = b; newIndices[outIdx++] = bc
            newIndices[outIdx++] = ca; newIndices[outIdx++] = bc; newIndices[outIdx++] = c
            newIndices[outIdx++] = ab; newIndices[outIdx++] = bc; newIndices[outIdx++] = ca
        }

        val outVerts = verts.toFloatArray()
        if (smooth) {
            // Position-grouped 1-ring Laplacian relaxation so UV seams stay welded during smoothing
            val vCount = outVerts.size / 3
            val keyToVerts = HashMap<PosKey, MutableList<Int>>()
            val vertKeys = Array(vCount) { v ->
                val k = posKeyOf(outVerts, v)
                keyToVerts.getOrPut(k) { ArrayList(2) }.add(v)
                k
            }
            val neighbors = HashMap<PosKey, HashSet<PosKey>>()
            var i = 0
            while (i + 2 < newIndices.size) {
                val ka = vertKeys[newIndices[i]]
                val kb = vertKeys[newIndices[i + 1]]
                val kc = vertKeys[newIndices[i + 2]]
                i += 3
                neighbors.getOrPut(ka) { HashSet() }.apply { add(kb); add(kc) }
                neighbors.getOrPut(kb) { HashSet() }.apply { add(ka); add(kc) }
                neighbors.getOrPut(kc) { HashSet() }.apply { add(ka); add(kb) }
            }

            val smoothedByKey = HashMap<PosKey, FloatArray>(keyToVerts.size)
            val alpha = 0.35f
            for ((k, group) in keyToVerts) {
                val p = group[0] * 3
                val px = outVerts[p]; val py = outVerts[p + 1]; val pz = outVerts[p + 2]
                val nbs = neighbors[k]
                if (nbs.isNullOrEmpty()) {
                    smoothedByKey[k] = floatArrayOf(px, py, pz)
                    continue
                }
                var sx = 0f; var sy = 0f; var sz = 0f
                for (nk in nbs) {
                    val np = keyToVerts[nk]!![0] * 3
                    sx += outVerts[np]; sy += outVerts[np + 1]; sz += outVerts[np + 2]
                }
                val inv = 1f / nbs.size
                smoothedByKey[k] = floatArrayOf(
                    px + (sx * inv - px) * alpha,
                    py + (sy * inv - py) * alpha,
                    pz + (sz * inv - pz) * alpha
                )
            }
            for ((k, group) in keyToVerts) {
                val s = smoothedByKey[k]!!
                for (v in group) {
                    val p = v * 3
                    outVerts[p] = s[0]; outVerts[p + 1] = s[1]; outVerts[p + 2] = s[2]
                }
            }
        }

        val outDensity = density?.toFloatArray()
        if (outDensity != null) SculptTools.syncCoincidentValues(outVerts, outDensity, 0)
        return MeshData(
            vertices = outVerts,
            normals = norms.toFloatArray(),
            uvs = uvs.toFloatArray(),
            indices = newIndices,
            hairDensity = outDensity
        ).recomputeNormals()
    }

    /**
     * Bevels all shared edges of [mesh] by shrinking each face inward by [amount]
     * and stitching bevel strips across adjacent edges and corner polygons.
     */
    fun bevelMesh(mesh: MeshData, amount: Float): MeshData {
        val triCount = mesh.triangleCount
        if (triCount == 0) return mesh.deepCopy()
        val f = amount.coerceIn(0.001f, 0.45f)

        val outVerts = ArrayList<Float>(triCount * 9)
        val outNorms = ArrayList<Float>(triCount * 9)
        val outUvs = ArrayList<Float>(triCount * 6)
        val outInds = ArrayList<Int>(triCount * 12)

        // For each triangle, create 3 shrunk vertices
        val shrunkIndices = IntArray(triCount * 3)
        // Map directed geometric edge (ka -> kb) to list of (shrunkA, shrunkB)
        val edgeMap = HashMap<Pair<PosKey, PosKey>, Pair<Int, Int>>()
        // Map geometric corner key -> list of shrunk vertex indices touching that corner
        val cornerVerts = HashMap<PosKey, MutableList<Int>>()

        for (t in 0 until triCount) {
            val base = t * 3
            val i0 = mesh.indices[base]
            val i1 = mesh.indices[base + 1]
            val i2 = mesh.indices[base + 2]
            val orig = intArrayOf(i0, i1, i2)
            val keys = Array(3) { posKeyOf(mesh.vertices, orig[it]) }

            var cx = 0f; var cy = 0f; var cz = 0f
            var cu = 0f; var cv = 0f
            for (k in 0 until 3) {
                val p = orig[k] * 3
                cx += mesh.vertices[p]; cy += mesh.vertices[p + 1]; cz += mesh.vertices[p + 2]
                val up = orig[k] * 2
                if (up + 1 < mesh.uvs.size) {
                    cu += mesh.uvs[up]; cv += mesh.uvs[up + 1]
                }
            }
            cx /= 3f; cy /= 3f; cz /= 3f; cu /= 3f; cv /= 3f
            val fn = faceNormal(mesh.vertices, i0, i1, i2)

            for (k in 0 until 3) {
                val p = orig[k] * 3
                val up = orig[k] * 2
                val u = if (up + 1 < mesh.uvs.size) mesh.uvs[up] else 0f
                val v = if (up + 1 < mesh.uvs.size) mesh.uvs[up + 1] else 0f

                val newIdx = outVerts.size / 3
                outVerts.add(mesh.vertices[p] + (cx - mesh.vertices[p]) * f)
                outVerts.add(mesh.vertices[p + 1] + (cy - mesh.vertices[p + 1]) * f)
                outVerts.add(mesh.vertices[p + 2] + (cz - mesh.vertices[p + 2]) * f)
                outNorms.add(fn[0]); outNorms.add(fn[1]); outNorms.add(fn[2])
                outUvs.add(u + (cu - u) * f); outUvs.add(v + (cv - v) * f)

                shrunkIndices[base + k] = newIdx
                cornerVerts.getOrPut(keys[k]) { ArrayList() }.add(newIdx)
            }

            val s0 = shrunkIndices[base]
            val s1 = shrunkIndices[base + 1]
            val s2 = shrunkIndices[base + 2]
            outInds.add(s0); outInds.add(s1); outInds.add(s2)

            // Record directed edges for bevel bridge stitching
            val pairs = arrayOf(
                Triple(keys[0], keys[1], s0 to s1),
                Triple(keys[1], keys[2], s1 to s2),
                Triple(keys[2], keys[0], s2 to s0)
            )
            for ((ka, kb, svPair) in pairs) {
                val opposite = edgeMap.remove(kb to ka)
                if (opposite != null) {
                    // Stitch quad between (svPair.first, svPair.second) and (opposite.first, opposite.second)
                    // opposite runs kb -> ka, so opposite.second corresponds to ka and opposite.first to kb
                    val a1 = svPair.first
                    val b1 = svPair.second
                    val b2 = opposite.first
                    val a2 = opposite.second
                    outInds.add(a1); outInds.add(a2); outInds.add(b2)
                    outInds.add(a1); outInds.add(b2); outInds.add(b1)
                } else {
                    edgeMap[ka to kb] = svPair
                }
            }
        }

        // Fill corner polygons where 3+ shrunk vertices meet
        for ((_, list) in cornerVerts) {
            if (list.size < 3) continue
            // Compute corner centroid and average normal
            var cx = 0f; var cy = 0f; var cz = 0f
            var nx = 0f; var ny = 0f; var nz = 0f
            for (vi in list) {
                val p = vi * 3
                cx += outVerts[p]; cy += outVerts[p + 1]; cz += outVerts[p + 2]
                nx += outNorms[p]; ny += outNorms[p + 1]; nz += outNorms[p + 2]
            }
            val inv = 1f / list.size
            cx *= inv; cy *= inv; cz *= inv
            val nLen = sqrt(nx * nx + ny * ny + nz * nz)
            if (nLen > 1e-8f) { nx /= nLen; ny /= nLen; nz /= nLen } else { nx = 0f; ny = 1f; nz = 0f }

            // Build orthonormal tangent basis around corner normal to sort corner vertices cyclically
            val upX = if (abs(ny) < 0.9f) 0f else 1f
            val upY = if (abs(ny) < 0.9f) 1f else 0f
            val upZ = 0f
            var tx = upY * nz - upZ * ny
            var ty = upZ * nx - upX * nz
            var tz = upX * ny - upY * nx
            val tLen = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(1e-6f)
            tx /= tLen; ty /= tLen; tz /= tLen
            val bx = ny * tz - nz * ty
            val by = nz * tx - nx * tz
            val bz = nx * ty - ny * tx

            val sorted = list.sortedBy { vi ->
                val p = vi * 3
                val dx = outVerts[p] - cx
                val dy = outVerts[p + 1] - cy
                val dz = outVerts[p + 2] - cz
                val u = dx * tx + dy * ty + dz * tz
                val v = dx * bx + dy * by + dz * bz
                atan2(v, u)
            }
            val anchor = sorted[0]
            for (k in 1 until sorted.size - 1) {
                outInds.add(anchor)
                outInds.add(sorted[k])
                outInds.add(sorted[k + 1])
            }
        }

        return MeshData(
            vertices = outVerts.toFloatArray(),
            normals = outNorms.toFloatArray(),
            uvs = outUvs.toFloatArray(),
            indices = outInds.toIntArray()
        ).recomputeNormals()
    }

    /**
     * Welds vertices within Euclidean [threshold] using a 3D spatial hash grid,
     * removes degenerate triangles, and recomputes normals.
     */
    fun mergeByDistance(mesh: MeshData, threshold: Float = 0.001f): MeshData {
        val vCount = mesh.vertexCount
        if (vCount == 0) return mesh.deepCopy()
        val eps = max(threshold, 1e-6f)
        val epsSq = eps * eps
        val invCell = 1f / eps

        data class Cell(val x: Int, val y: Int, val z: Int)
        val grid = HashMap<Cell, MutableList<Int>>()

        val clusterSumPos = ArrayList<FloatArray>()
        val clusterSumUv = ArrayList<FloatArray>()
        val clusterCount = ArrayList<Int>()
        val remap = IntArray(vCount)

        for (v in 0 until vCount) {
            val p = v * 3
            val vx = mesh.vertices[p]
            val vy = mesh.vertices[p + 1]
            val vz = mesh.vertices[p + 2]
            val u = if (v * 2 + 1 < mesh.uvs.size) mesh.uvs[v * 2] else 0f
            val uv = if (v * 2 + 1 < mesh.uvs.size) mesh.uvs[v * 2 + 1] else 0f

            val cx = floor(vx * invCell).toInt()
            val cy = floor(vy * invCell).toInt()
            val cz = floor(vz * invCell).toInt()

            var foundCluster = -1
            outer@ for (ox in -1..1) {
                for (oy in -1..1) {
                    for (oz in -1..1) {
                        val bucket = grid[Cell(cx + ox, cy + oy, cz + oz)] ?: continue
                        for (cid in bucket) {
                            val cnt = clusterCount[cid].toFloat()
                            val sum = clusterSumPos[cid]
                            val dx = vx - sum[0] / cnt
                            val dy = vy - sum[1] / cnt
                            val dz = vz - sum[2] / cnt
                            if (dx * dx + dy * dy + dz * dz <= epsSq) {
                                foundCluster = cid
                                break@outer
                            }
                        }
                    }
                }
            }

            if (foundCluster >= 0) {
                val sum = clusterSumPos[foundCluster]
                sum[0] += vx; sum[1] += vy; sum[2] += vz
                val uSum = clusterSumUv[foundCluster]
                uSum[0] += u; uSum[1] += uv
                clusterCount[foundCluster] += 1
                remap[v] = foundCluster
            } else {
                val cid = clusterCount.size
                clusterSumPos.add(floatArrayOf(vx, vy, vz))
                clusterSumUv.add(floatArrayOf(u, uv))
                clusterCount.add(1)
                grid.getOrPut(Cell(cx, cy, cz)) { ArrayList(2) }.add(cid)
                remap[v] = cid
            }
        }

        val newVCount = clusterCount.size
        val outVerts = FloatArray(newVCount * 3)
        val outNorms = FloatArray(newVCount * 3)
        val outUvs = FloatArray(newVCount * 2)
        for (cid in 0 until newVCount) {
            val inv = 1f / clusterCount[cid]
            val sp = clusterSumPos[cid]
            outVerts[cid * 3] = sp[0] * inv
            outVerts[cid * 3 + 1] = sp[1] * inv
            outVerts[cid * 3 + 2] = sp[2] * inv
            val su = clusterSumUv[cid]
            outUvs[cid * 2] = su[0] * inv
            outUvs[cid * 2 + 1] = su[1] * inv
        }

        val outInds = ArrayList<Int>(mesh.indices.size)
        var i = 0
        while (i + 2 < mesh.indices.size) {
            val a = remap[mesh.indices[i]]
            val b = remap[mesh.indices[i + 1]]
            val c = remap[mesh.indices[i + 2]]
            i += 3
            if (a != b && b != c && c != a) {
                outInds.add(a); outInds.add(b); outInds.add(c)
            }
        }

        return MeshData(
            vertices = outVerts,
            normals = outNorms,
            uvs = outUvs,
            indices = outInds.toIntArray()
        ).recomputeNormals()
    }

    /**
     * Reverses triangle winding order and negates all vertex normals.
     */
    fun flipNormals(mesh: MeshData): MeshData {
        val outInds = mesh.indices.copyOf()
        var i = 0
        while (i + 2 < outInds.size) {
            val tmp = outInds[i + 1]
            outInds[i + 1] = outInds[i + 2]
            outInds[i + 2] = tmp
            i += 3
        }
        val outNorms = FloatArray(mesh.normals.size) { idx -> -mesh.normals[idx] }
        return mesh.copy(normals = outNorms, indices = outInds)
    }

    /**
     * Mirrors [mesh] across [axis] with corrected winding. When [mergeOriginal] is true,
     * combines the original mesh and its mirrored counterpart into a single mesh.
     */
    fun mirrorMesh(mesh: MeshData, axis: Axis, mergeOriginal: Boolean = true): MeshData {
        val vCount = mesh.vertexCount
        val iCount = mesh.indices.size

        val mirroredVerts = mesh.vertices.copyOf()
        val mirroredNorms = mesh.normals.copyOf()
        val axisOffset = when (axis) {
            Axis.X -> 0
            Axis.Y -> 1
            Axis.Z -> 2
        }
        for (v in 0 until vCount) {
            val p = v * 3 + axisOffset
            mirroredVerts[p] = -mirroredVerts[p]
            mirroredNorms[p] = -mirroredNorms[p]
        }

        val mirroredInds = mesh.indices.copyOf()
        var i = 0
        while (i + 2 < iCount) {
            val tmp = mirroredInds[i + 1]
            mirroredInds[i + 1] = mirroredInds[i + 2]
            mirroredInds[i + 2] = tmp
            i += 3
        }

        if (!mergeOriginal) {
            return MeshData(
                vertices = mirroredVerts,
                normals = mirroredNorms,
                uvs = mesh.uvs.copyOf(),
                indices = mirroredInds
            ).recomputeNormals()
        }

        val combinedVerts = FloatArray(mesh.vertices.size * 2)
        mesh.vertices.copyInto(combinedVerts, 0)
        mirroredVerts.copyInto(combinedVerts, mesh.vertices.size)

        val combinedNorms = FloatArray(mesh.normals.size * 2)
        mesh.normals.copyInto(combinedNorms, 0)
        mirroredNorms.copyInto(combinedNorms, mesh.normals.size)

        val combinedUvs = FloatArray(mesh.uvs.size * 2)
        mesh.uvs.copyInto(combinedUvs, 0)
        mesh.uvs.copyInto(combinedUvs, mesh.uvs.size)

        val combinedInds = IntArray(iCount * 2)
        mesh.indices.copyInto(combinedInds, 0)
        for (k in 0 until iCount) {
            combinedInds[iCount + k] = mirroredInds[k] + vCount
        }

        return MeshData(
            vertices = combinedVerts,
            normals = combinedNorms,
            uvs = combinedUvs,
            indices = combinedInds
        ).recomputeNormals()
    }

    /**
     * Duplicates [mesh] [count] times, translating copy k by k * [offset].
     */
    fun arrayDuplicate(mesh: MeshData, count: Int, offset: Vec3): MeshData {
        val copies = max(1, count)
        if (copies == 1) return mesh.deepCopy()

        val vCount = mesh.vertexCount
        val iCount = mesh.indices.size
        val outVerts = FloatArray(mesh.vertices.size * copies)
        val outNorms = FloatArray(mesh.normals.size * copies)
        val outUvs = FloatArray(mesh.uvs.size * copies)
        val outInds = IntArray(iCount * copies)

        for (c in 0 until copies) {
            val dx = offset.x * c
            val dy = offset.y * c
            val dz = offset.z * c
            val vBase = c * mesh.vertices.size
            for (v in 0 until vCount) {
                val src = v * 3
                val dst = vBase + src
                outVerts[dst] = mesh.vertices[src] + dx
                outVerts[dst + 1] = mesh.vertices[src + 1] + dy
                outVerts[dst + 2] = mesh.vertices[src + 2] + dz
            }
            mesh.normals.copyInto(outNorms, c * mesh.normals.size)
            mesh.uvs.copyInto(outUvs, c * mesh.uvs.size)

            val iBase = c * iCount
            val vOffset = c * vCount
            for (k in 0 until iCount) {
                outInds[iBase + k] = mesh.indices[k] + vOffset
            }
        }

        return MeshData(
            vertices = outVerts,
            normals = outNorms,
            uvs = outUvs,
            indices = outInds
        )
    }

    /**
     * Generates UV coordinates using BOX (tri-planar), PLANAR (top-down XZ), or SPHERICAL projection.
     */
    fun applyUvProjection(mesh: MeshData, mode: UvProjectionMode): MeshData {
        val vCount = mesh.vertexCount
        if (vCount == 0) return mesh.deepCopy()

        val aabb = mesh.computeAABB()
        val sizeX = max(aabb.max.x - aabb.min.x, 1e-5f)
        val sizeY = max(aabb.max.y - aabb.min.y, 1e-5f)
        val sizeZ = max(aabb.max.z - aabb.min.z, 1e-5f)
        val centerX = (aabb.min.x + aabb.max.x) * 0.5f
        val centerY = (aabb.min.y + aabb.max.y) * 0.5f
        val centerZ = (aabb.min.z + aabb.max.z) * 0.5f

        val outUvs = FloatArray(vCount * 2)
        for (v in 0 until vCount) {
            val p = v * 3
            val x = mesh.vertices[p]
            val y = mesh.vertices[p + 1]
            val z = mesh.vertices[p + 2]

            when (mode) {
                UvProjectionMode.PLANAR -> {
                    outUvs[v * 2] = (x - aabb.min.x) / sizeX
                    outUvs[v * 2 + 1] = (z - aabb.min.z) / sizeZ
                }
                UvProjectionMode.BOX -> {
                    val ax = abs(mesh.normals[p])
                    val ay = abs(mesh.normals[p + 1])
                    val az = abs(mesh.normals[p + 2])
                    when {
                        ax >= ay && ax >= az -> {
                            outUvs[v * 2] = (z - aabb.min.z) / sizeZ
                            outUvs[v * 2 + 1] = (y - aabb.min.y) / sizeY
                        }
                        ay >= ax && ay >= az -> {
                            outUvs[v * 2] = (x - aabb.min.x) / sizeX
                            outUvs[v * 2 + 1] = (z - aabb.min.z) / sizeZ
                        }
                        else -> {
                            outUvs[v * 2] = (x - aabb.min.x) / sizeX
                            outUvs[v * 2 + 1] = (y - aabb.min.y) / sizeY
                        }
                    }
                }
                UvProjectionMode.SPHERICAL -> {
                    val dx = x - centerX
                    val dy = y - centerY
                    val dz = z - centerZ
                    val r = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-6f)
                    outUvs[v * 2] = 0.5f + atan2(dz, dx) / TWO_PI
                    outUvs[v * 2 + 1] = 0.5f - asin((dy / r).coerceIn(-1f, 1f)) / PI.toFloat()
                }
            }
        }
        return mesh.copy(uvs = outUvs)
    }

    private class WeldGroups(
        val reps: IntArray,
        val members: Array<IntArray>,
        val ordinalOf: IntArray,
        val normals: FloatArray
    )

    private fun buildWeldGroups(mesh: MeshData): WeldGroups {
        val vCount = mesh.vertexCount
        val groupOf = SculptTools.weldGroupIds(mesh.vertices)
        val ordinalByRep = HashMap<Int, Int>()
        val repList = ArrayList<Int>()
        val memberLists = ArrayList<MutableList<Int>>()
        val ordinalOf = IntArray(vCount)
        for (v in 0 until vCount) {
            val rep = groupOf[v]
            var ordinal = ordinalByRep[rep]
            if (ordinal == null) {
                ordinal = repList.size
                ordinalByRep[rep] = ordinal
                repList.add(rep)
                memberLists.add(ArrayList(2))
            }
            ordinalOf[v] = ordinal
            memberLists[ordinal].add(v)
        }
        val groupNormals = FloatArray(repList.size * 3)
        for (ordinal in repList.indices) {
            var nx = 0f; var ny = 0f; var nz = 0f
            var fx = 0f; var fy = 0f; var fz = 0f
            for (v in memberLists[ordinal]) {
                val p = v * 3
                if (p + 2 >= mesh.normals.size) continue
                val cx = mesh.normals[p]; val cy = mesh.normals[p + 1]; val cz = mesh.normals[p + 2]
                if (!cx.isFinite() || !cy.isFinite() || !cz.isFinite()) continue
                nx += cx; ny += cy; nz += cz
                if (fx == 0f && fy == 0f && fz == 0f && (cx != 0f || cy != 0f || cz != 0f)) {
                    fx = cx; fy = cy; fz = cz
                }
            }
            var len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len <= 1e-8f || !len.isFinite()) {
                nx = fx; ny = fy; nz = fz
                len = sqrt(nx * nx + ny * ny + nz * nz)
            }
            val gp = ordinal * 3
            if (len > 1e-8f && len.isFinite()) {
                groupNormals[gp] = nx / len
                groupNormals[gp + 1] = ny / len
                groupNormals[gp + 2] = nz / len
            } else {
                groupNormals[gp + 1] = 1f
            }
        }
        return WeldGroups(
            reps = repList.toIntArray(),
            members = Array(memberLists.size) { memberLists[it].toIntArray() },
            ordinalOf = ordinalOf,
            normals = groupNormals
        )
    }

    fun applySculptStroke(
        mesh: MeshData,
        localHit: Vec3,
        brush: SculptBrush,
        radius: Float,
        strength: Float,
        invert: Boolean = false,
        symmetryX: Boolean = false,
        symmetryY: Boolean = false,
        symmetryZ: Boolean = false,
        falloff: SculptFalloff = SculptFalloff.SMOOTH,
        dragDelta: Vec3 = Vec3.ZERO,
        symmetryCenter: Vec3 = Vec3.ZERO
    ): MeshData {
        val vCount = mesh.vertexCount
        if (vCount == 0 || radius <= 1e-6f || abs(strength) <= 1e-6f) return mesh.deepCopy()

        val outVerts = mesh.vertices.copyOf()
        val signedStrength = if (invert) -strength else strength
        val weld = buildWeldGroups(mesh)

        val hits = ArrayList<Pair<Vec3, Vec3>>(8)
        val xSigns = if (symmetryX) floatArrayOf(1f, -1f) else floatArrayOf(1f)
        val ySigns = if (symmetryY) floatArrayOf(1f, -1f) else floatArrayOf(1f)
        val zSigns = if (symmetryZ) floatArrayOf(1f, -1f) else floatArrayOf(1f)
        for (sx in xSigns) {
            for (sy in ySigns) {
                for (sz in zSigns) {
                    hits.add(
                        SculptTools.mirroredHit(localHit, symmetryCenter, sx, sy, sz) to
                            Vec3(dragDelta.x * sx, dragDelta.y * sy, dragDelta.z * sz)
                    )
                }
            }
        }

        val adj: Array<IntArray>? = if (brush == SculptBrush.SMOOTH) {
            val sets = Array(weld.reps.size) { HashSet<Int>() }
            var i = 0
            while (i + 2 < mesh.indices.size) {
                val a = mesh.indices[i]; val b = mesh.indices[i + 1]; val c = mesh.indices[i + 2]
                i += 3
                if (a !in 0 until vCount || b !in 0 until vCount || c !in 0 until vCount) continue
                val ga = weld.ordinalOf[a]; val gb = weld.ordinalOf[b]; val gc = weld.ordinalOf[c]
                if (ga != gb) { sets[ga].add(gb); sets[gb].add(ga) }
                if (gb != gc) { sets[gb].add(gc); sets[gc].add(gb) }
                if (ga != gc) { sets[ga].add(gc); sets[gc].add(ga) }
            }
            Array(sets.size) { sets[it].toIntArray() }
        } else null

        for ((hit, dDelta) in hits) {
            applySculptPass(
                mesh = mesh,
                outVerts = outVerts,
                weld = weld,
                hit = hit,
                dragDelta = dDelta,
                brush = brush,
                radius = radius,
                strength = signedStrength,
                falloffType = falloff,
                adj = adj
            )
        }

        return mesh.copy(vertices = outVerts).recomputeNormals()
    }

    private fun applySculptPass(
        mesh: MeshData,
        outVerts: FloatArray,
        weld: WeldGroups,
        hit: Vec3,
        dragDelta: Vec3,
        brush: SculptBrush,
        radius: Float,
        strength: Float,
        falloffType: SculptFalloff,
        adj: Array<IntArray>?
    ) {
        val rSq = radius * radius
        val groupCount = weld.reps.size

        var refOrdinal = -1
        var refDistSq = Float.MAX_VALUE
        for (g in 0 until groupCount) {
            val p = weld.reps[g] * 3
            val dx = outVerts[p] - hit.x
            val dy = outVerts[p + 1] - hit.y
            val dz = outVerts[p + 2] - hit.z
            val dSq = dx * dx + dy * dy + dz * dz
            if (dSq < refDistSq) {
                refDistSq = dSq
                refOrdinal = g
            }
        }
        if (refOrdinal < 0) return
        val rp = refOrdinal * 3
        val refNormal = Vec3(weld.normals[rp], weld.normals[rp + 1], weld.normals[rp + 2])

        val frontFacing = BooleanArray(groupCount)
        for (g in 0 until groupCount) {
            var front = false
            for (v in weld.members[g]) {
                val p = v * 3
                if (p + 2 >= mesh.normals.size) { front = true; break }
                if (SculptTools.isFrontFacing(mesh.normals[p], mesh.normals[p + 1], mesh.normals[p + 2], refNormal)) {
                    front = true
                    break
                }
            }
            frontFacing[g] = front
        }

        var avgNx = 0f; var avgNy = 0f; var avgNz = 0f
        var avgPx = 0f; var avgPy = 0f; var avgPz = 0f
        var weightSum = 0f
        for (g in 0 until groupCount) {
            if (!frontFacing[g]) continue
            val p = weld.reps[g] * 3
            val dx = outVerts[p] - hit.x
            val dy = outVerts[p + 1] - hit.y
            val dz = outVerts[p + 2] - hit.z
            val dSq = dx * dx + dy * dy + dz * dz
            if (dSq >= rSq) continue
            val t = 1f - sqrt(dSq) / radius
            val w = SculptTools.falloff(t, falloffType)
            val gp = g * 3
            avgNx += weld.normals[gp] * w
            avgNy += weld.normals[gp + 1] * w
            avgNz += weld.normals[gp + 2] * w
            avgPx += outVerts[p] * w
            avgPy += outVerts[p + 1] * w
            avgPz += outVerts[p + 2] * w
            weightSum += w
        }
        if (weightSum <= 1e-6f) return
        val nLen = sqrt(avgNx * avgNx + avgNy * avgNy + avgNz * avgNz)
        if (nLen > 1e-8f) { avgNx /= nLen; avgNy /= nLen; avgNz /= nLen } else { avgNx = 0f; avgNy = 1f; avgNz = 0f }
        avgPx /= weightSum; avgPy /= weightSum; avgPz /= weightSum

        val snapVerts = if (brush == SculptBrush.SMOOTH) outVerts.copyOf() else outVerts
        val dispUnit = radius.coerceIn(0.1f, 1.5f) * 0.5f
        val dispCap = radius * 0.15f

        for (g in 0 until groupCount) {
            if (!frontFacing[g]) continue
            val p = weld.reps[g] * 3
            val vx = snapVerts[p]
            val vy = snapVerts[p + 1]
            val vz = snapVerts[p + 2]
            val dx = vx - hit.x
            val dy = vy - hit.y
            val dz = vz - hit.z
            val dSq = dx * dx + dy * dy + dz * dz
            if (dSq >= rSq) continue

            val dist = sqrt(dSq)
            val t = 1f - dist / radius
            val falloff = SculptTools.falloff(t, falloffType)
            val s = (falloff * strength * dispUnit).coerceIn(-dispCap, dispCap)
            val gp = g * 3
            val gnx = weld.normals[gp]
            val gny = weld.normals[gp + 1]
            val gnz = weld.normals[gp + 2]

            when (brush) {
                SculptBrush.DRAW -> {
                    outVerts[p] = vx + avgNx * s
                    outVerts[p + 1] = vy + avgNy * s
                    outVerts[p + 2] = vz + avgNz * s
                }
                SculptBrush.CLAY -> {
                    val targetPlane = (vx - avgPx) * avgNx + (vy - avgPy) * avgNy + (vz - avgPz) * avgNz
                    val offset = strength * 0.65f * dispUnit
                    val delta = ((offset - targetPlane) * falloff * 0.55f).coerceIn(-dispCap, dispCap)
                    outVerts[p] = vx + avgNx * delta
                    outVerts[p + 1] = vy + avgNy * delta
                    outVerts[p + 2] = vz + avgNz * delta
                }
                SculptBrush.INFLATE -> {
                    outVerts[p] = vx + gnx * s
                    outVerts[p + 1] = vy + gny * s
                    outVerts[p + 2] = vz + gnz * s
                }
                SculptBrush.GRAB -> {
                    val hasDrag = dragDelta.lengthSquared() > 1e-6f
                    if (hasDrag) {
                        val w = falloff * abs(strength).coerceIn(0.1f, 2f)
                        outVerts[p] = vx + dragDelta.x * w
                        outVerts[p + 1] = vy + dragDelta.y * w
                        outVerts[p + 2] = vz + dragDelta.z * w
                    } else {
                        outVerts[p] = vx + avgNx * s
                        outVerts[p + 1] = vy + avgNy * s
                        outVerts[p + 2] = vz + avgNz * s
                    }
                }
                SculptBrush.PINCH -> {
                    val pull = (falloff * strength * 0.45f).coerceIn(-0.6f, 0.6f)
                    outVerts[p] = vx - dx * pull
                    outVerts[p + 1] = vy - dy * pull
                    outVerts[p + 2] = vz - dz * pull
                }
                SculptBrush.CREASE -> {
                    val pinch = (falloff * 0.35f).coerceAtMost(0.5f)
                    val indent = (falloff * falloff * strength * dispUnit).coerceIn(-dispCap, dispCap)
                    outVerts[p] = vx - dx * pinch - gnx * indent
                    outVerts[p + 1] = vy - dy * pinch - gny * indent
                    outVerts[p + 2] = vz - dz * pinch - gnz * indent
                }
                SculptBrush.FLATTEN -> {
                    val signedDist = (vx - avgPx) * avgNx + (vy - avgPy) * avgNy + (vz - avgPz) * avgNz
                    val blend = (falloff * abs(strength)).coerceIn(0f, 1f)
                    outVerts[p] = vx - avgNx * signedDist * blend
                    outVerts[p + 1] = vy - avgNy * signedDist * blend
                    outVerts[p + 2] = vz - avgNz * signedDist * blend
                }
                SculptBrush.SMOOTH -> {
                    val nbs = adj!![g]
                    if (nbs.isNotEmpty()) {
                        var sx = 0f; var sy = 0f; var sz = 0f
                        var kept = 0
                        for (nb in nbs) {
                            if (!frontFacing[nb]) continue
                            val np = weld.reps[nb] * 3
                            sx += snapVerts[np]
                            sy += snapVerts[np + 1]
                            sz += snapVerts[np + 2]
                            kept++
                        }
                        if (kept > 0) {
                            val inv = 1f / kept
                            val blend = (falloff * abs(strength)).coerceIn(0f, 1f)
                            outVerts[p] = vx + (sx * inv - vx) * blend
                            outVerts[p + 1] = vy + (sy * inv - vy) * blend
                            outVerts[p + 2] = vz + (sz * inv - vz) * blend
                        }
                    }
                }
            }
        }

        for (g in 0 until groupCount) {
            val members = weld.members[g]
            if (members.size <= 1) continue
            val p = weld.reps[g] * 3
            val x = outVerts[p]; val y = outVerts[p + 1]; val z = outVerts[p + 2]
            for (v in members) {
                val mp = v * 3
                outVerts[mp] = x
                outVerts[mp + 1] = y
                outVerts[mp + 2] = z
            }
        }
    }
}
