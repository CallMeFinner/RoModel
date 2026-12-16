package com.logosforgestudios.romodel.engine.mesh

import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.scene.MeshData
import com.logosforgestudios.romodel.engine.scene.VertexWeight
import kotlin.math.sqrt

enum class ScalpPaintMode {
    SELECT,
    DENSITY
}

enum class PartPreset(val label: String, val nodeName: String, val partType: String, val defaultOffsetScale: Float) {
    SCALP("Scalp", "Scalp", "scalp", 1f),
    SHIRT("Shirt", "Shirt", "shirt", 2f),
    ARMOR("Armor", "Armor", "armor", 4f),
    HAT("Hat", "Hat", "hat", 2f),
    MASK("Mask", "Mask", "mask", 1.5f),
    SHOES("Shoes", "Shoes", "shoes", 2f),
    CUSTOM("Custom", "Part", "custom", 1f)
}

object ScalpTools {

    fun partOffset(meshDiagonal: Float, offsetScale: Float): Float {
        if (!meshDiagonal.isFinite()) return 0f
        val safeDiagonal = meshDiagonal
        val safeScale = if (offsetScale.isFinite()) offsetScale else 0f
        val base = (safeDiagonal * 0.005f).coerceIn(0.002f, 0.03f)
        return base * safeScale.coerceIn(0f, 8f)
    }

    fun partMetadata(preset: PartPreset, sourceNodeId: String): Map<String, String> = mapOf(
        "romodel.role" to "part",
        "romodel.partType" to preset.partType,
        "romodel.sourceNodeId" to sourceNodeId
    )

    fun partTypeOf(metadata: Map<String, String>): String? = when (metadata["romodel.role"]) {
        "part" -> metadata["romodel.partType"] ?: "custom"
        "scalp" -> "scalp"
        else -> null
    }

    fun isPartNode(metadata: Map<String, String>): Boolean =
        metadata["romodel.role"] == "part" || metadata["romodel.role"] == "scalp"

    fun facesWithinBrush(mesh: MeshData, localHit: Vec3, radius: Float): Set<Int> {
        if (radius <= 0f || mesh.triangleCount <= 0) return emptySet()
        val radiusSq = radius * radius
        val result = HashSet<Int>()
        val vCount = mesh.vertexCount
        val refNormal = referenceNormal(mesh, localHit)
        var face = 0
        var t = 0
        while (t + 2 < mesh.indices.size) {
            val i0 = mesh.indices[t]
            val i1 = mesh.indices[t + 1]
            val i2 = mesh.indices[t + 2]
            t += 3
            if (i0 in 0 until vCount && i1 in 0 until vCount && i2 in 0 until vCount) {
                val p0 = vertexAt(mesh, i0)
                val p1 = vertexAt(mesh, i1)
                val p2 = vertexAt(mesh, i2)
                val center = Vec3(
                    (p0.x + p1.x + p2.x) / 3f,
                    (p0.y + p1.y + p2.y) / 3f,
                    (p0.z + p1.z + p2.z) / 3f
                )
                val fn = faceNormal(p0, p1, p2)
                if (SculptTools.isFrontFacing(fn.x, fn.y, fn.z, refNormal) &&
                    (center.distanceSquaredTo(localHit) <= radiusSq ||
                    p0.distanceSquaredTo(localHit) <= radiusSq ||
                    p1.distanceSquaredTo(localHit) <= radiusSq ||
                    p2.distanceSquaredTo(localHit) <= radiusSq)
                ) {
                    result.add(face)
                }
            }
            face++
        }
        return result
    }

    fun applyFaceSelection(current: Set<Int>, faces: Set<Int>, subtract: Boolean): Set<Int> {
        if (faces.isEmpty()) return current
        return if (subtract) current - faces else current + faces
    }

    fun invertSelection(current: Set<Int>, triangleCount: Int): Set<Int> {
        if (triangleCount <= 0) return emptySet()
        val result = HashSet<Int>()
        for (face in 0 until triangleCount) {
            if (face !in current) result.add(face)
        }
        return result
    }

    fun extractSubMesh(mesh: MeshData, selectedFaces: Set<Int>, normalOffset: Float): MeshData? {
        val vCount = mesh.vertexCount
        val faces = selectedFaces.filter { it in 0 until mesh.triangleCount }.sorted()
        if (faces.isEmpty() || vCount <= 0) return null
        val remap = HashMap<Int, Int>()
        val order = ArrayList<Int>()
        val outIndices = IntArray(faces.size * 3)
        var outPos = 0
        var validFaces = 0
        for (face in faces) {
            val base = face * 3
            val i0 = mesh.indices[base]
            val i1 = mesh.indices[base + 1]
            val i2 = mesh.indices[base + 2]
            if (i0 !in 0 until vCount || i1 !in 0 until vCount || i2 !in 0 until vCount) continue
            for (src in intArrayOf(i0, i1, i2)) {
                val existing = remap[src]
                if (existing == null) {
                    remap[src] = order.size
                    order.add(src)
                    outIndices[outPos++] = order.size - 1
                } else {
                    outIndices[outPos++] = existing
                }
            }
            validFaces++
        }
        if (validFaces <= 0 || order.isEmpty()) return null
        val outCount = order.size
        val outVertices = FloatArray(outCount * 3)
        val outNormals = FloatArray(outCount * 3)
        val outUvs = FloatArray(outCount * 2)
        val colorComps = when {
            mesh.vertexColors == null -> 0
            vCount > 0 && mesh.vertexColors.size >= vCount * 4 -> 4
            vCount > 0 && mesh.vertexColors.size >= vCount * 3 -> 3
            else -> 0
        }
        val outColors = if (colorComps > 0) FloatArray(outCount * colorComps) else null
        val outDensity = FloatArray(outCount)
        val outWeights = LinkedHashMap<Int, List<VertexWeight>>()
        for ((newIdx, src) in order.withIndex()) {
            val sp = src * 3
            val dp = newIdx * 3
            val hasNormal = mesh.normals.size >= sp + 3
            val nx = if (hasNormal) mesh.normals[sp] else 0f
            val ny = if (hasNormal) mesh.normals[sp + 1] else 1f
            val nz = if (hasNormal) mesh.normals[sp + 2] else 0f
            val nLen = sqrt(nx * nx + ny * ny + nz * nz)
            val useFallback = nLen <= 1e-8f || !nLen.isFinite()
            val inv = if (useFallback) 0f else 1f / nLen
            val unitX = if (useFallback) 0f else nx * inv
            val unitY = if (useFallback) 1f else ny * inv
            val unitZ = if (useFallback) 0f else nz * inv
            outVertices[dp] = mesh.vertices[sp] + unitX * normalOffset
            outVertices[dp + 1] = mesh.vertices[sp + 1] + unitY * normalOffset
            outVertices[dp + 2] = mesh.vertices[sp + 2] + unitZ * normalOffset
            outNormals[dp] = unitX
            outNormals[dp + 1] = unitY
            outNormals[dp + 2] = unitZ
            if (mesh.uvs.size >= src * 2 + 2) {
                outUvs[newIdx * 2] = mesh.uvs[src * 2]
                outUvs[newIdx * 2 + 1] = mesh.uvs[src * 2 + 1]
            }
            if (outColors != null && mesh.vertexColors != null) {
                for (c in 0 until colorComps) {
                    outColors[newIdx * colorComps + c] = mesh.vertexColors[src * colorComps + c]
                }
            }
            outDensity[newIdx] = if (mesh.hairDensity == null) {
                1f
            } else {
                mesh.hairDensity.getOrNull(src)?.let {
                    if (it.isFinite()) it.coerceIn(0f, 1f) else 0f
                } ?: 0f
            }
            mesh.weights[src]?.let { list ->
                if (list.isNotEmpty()) outWeights[newIdx] = list.map { it.copy() }
            }
        }
        SculptTools.syncCoincidentValues(outVertices, outDensity, 0)
        return MeshData(
            vertices = outVertices,
            normals = outNormals,
            uvs = outUvs,
            indices = outIndices.copyOf(validFaces * 3),
            vertexColors = outColors,
            weights = outWeights,
            hairDensity = outDensity
        )
    }

    fun paintDensity(
        mesh: MeshData,
        localHit: Vec3,
        radius: Float,
        strength: Float,
        subtract: Boolean
    ): MeshData {
        val vCount = mesh.vertexCount
        if (vCount <= 0 || radius <= 0f || strength <= 0f) return mesh
        val density = FloatArray(vCount) { i ->
            mesh.hairDensity?.getOrNull(i)?.coerceIn(0f, 1f) ?: 0f
        }
        val sign = if (subtract) -1f else 1f
        val refNormal = referenceNormal(mesh, localHit)
        var changed = false
        for (v in 0 until vCount) {
            val dist = vertexAt(mesh, v).distanceTo(localHit)
            if (dist > radius) continue
            if (!isVertexFrontFacing(mesh, v, refNormal)) continue
            val falloff = 1f - dist / radius
            val delta = sign * strength * falloff * falloff
            val next = (density[v] + delta).coerceIn(0f, 1f)
            if (next != density[v]) changed = true
            density[v] = next
        }
        if (changed) SculptTools.syncCoincidentValues(mesh.vertices, density, if (subtract) -1 else 1)
        return if (changed) mesh.copy(hairDensity = density) else mesh
    }

    fun blurDensity(
        mesh: MeshData,
        localHit: Vec3,
        radius: Float,
        strength: Float
    ): MeshData {
        val vCount = mesh.vertexCount
        val source = mesh.hairDensity ?: return mesh
        if (vCount <= 0 || radius <= 0f || strength <= 0f) return mesh
        val neighbors = Array(vCount) { HashSet<Int>() }
        var t = 0
        while (t + 2 < mesh.indices.size) {
            val i0 = mesh.indices[t]
            val i1 = mesh.indices[t + 1]
            val i2 = mesh.indices[t + 2]
            t += 3
            if (i0 !in 0 until vCount || i1 !in 0 until vCount || i2 !in 0 until vCount) continue
            neighbors[i0].add(i1); neighbors[i0].add(i2)
            neighbors[i1].add(i0); neighbors[i1].add(i2)
            neighbors[i2].add(i0); neighbors[i2].add(i1)
        }
        val density = FloatArray(vCount) { i -> source.getOrNull(i)?.coerceIn(0f, 1f) ?: 0f }
        val blend = strength.coerceIn(0f, 1f)
        val refNormal = referenceNormal(mesh, localHit)
        var changed = false
        for (v in 0 until vCount) {
            if (neighbors[v].isEmpty()) continue
            val dist = vertexAt(mesh, v).distanceTo(localHit)
            if (dist > radius) continue
            if (!isVertexFrontFacing(mesh, v, refNormal)) continue
            val falloff = 1f - dist / radius
            var sum = density[v]
            var count = 1
            for (n in neighbors[v]) {
                if (!isVertexFrontFacing(mesh, n, refNormal)) continue
                sum += source.getOrNull(n)?.coerceIn(0f, 1f) ?: 0f
                count++
            }
            val avg = sum / count
            val next = (density[v] + (avg - density[v]) * blend * falloff).coerceIn(0f, 1f)
            if (next != density[v]) changed = true
            density[v] = next
        }
        if (changed) SculptTools.syncCoincidentValues(mesh.vertices, density, 0)
        return if (changed) mesh.copy(hairDensity = density) else mesh
    }

    private fun referenceNormal(mesh: MeshData, localHit: Vec3): Vec3 {
        var best = Vec3(0f, 1f, 0f)
        var bestDistSq = Float.MAX_VALUE
        for (v in 0 until mesh.vertexCount) {
            val p = v * 3
            if (p + 2 >= mesh.normals.size || p + 2 >= mesh.vertices.size) break
            val dx = mesh.vertices[p] - localHit.x
            val dy = mesh.vertices[p + 1] - localHit.y
            val dz = mesh.vertices[p + 2] - localHit.z
            val dSq = dx * dx + dy * dy + dz * dz
            if (dSq < bestDistSq) {
                bestDistSq = dSq
                best = Vec3(mesh.normals[p], mesh.normals[p + 1], mesh.normals[p + 2])
            }
        }
        return best
    }

    private fun isVertexFrontFacing(mesh: MeshData, index: Int, refNormal: Vec3): Boolean {
        val p = index * 3
        if (p + 2 >= mesh.normals.size) return true
        return SculptTools.isFrontFacing(mesh.normals[p], mesh.normals[p + 1], mesh.normals[p + 2], refNormal)
    }

    private fun faceNormal(p0: Vec3, p1: Vec3, p2: Vec3): Vec3 {
        val e1 = p1 - p0
        val e2 = p2 - p0
        return e1.cross(e2)
    }

    private fun vertexAt(mesh: MeshData, index: Int): Vec3 {
        val b = index * 3
        return Vec3(mesh.vertices[b], mesh.vertices[b + 1], mesh.vertices[b + 2])
    }
}
