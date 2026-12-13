package com.logosforgestudios.romodel.engine.io

import com.logosforgestudios.romodel.engine.math.Mat4
import com.logosforgestudios.romodel.engine.math.Quat
import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.scene.AnimationClip
import com.logosforgestudios.romodel.engine.scene.EasingType
import com.logosforgestudios.romodel.engine.scene.LightKind
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.logosforgestudios.romodel.engine.scene.MaterialAlphaMode
import com.logosforgestudios.romodel.engine.scene.MaterialData
import com.logosforgestudios.romodel.engine.scene.MeshData
import com.logosforgestudios.romodel.engine.scene.NodeType
import com.logosforgestudios.romodel.engine.scene.SceneNode
import com.logosforgestudios.romodel.engine.scene.StudioScene
import com.logosforgestudios.romodel.engine.scene.Transform
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt


object ModelExchange {

    private const val GLB_MAGIC = 0x46546C67
    private const val GLB_VERSION = 2
    private const val GLB_CHUNK_JSON = 0x4E4F534A
    private const val GLB_CHUNK_BIN = 0x004E4942

    private const val GL_ARRAY_BUFFER = 34962
    private const val GL_ELEMENT_ARRAY_BUFFER = 34963
    private const val GL_UNSIGNED_INT = 5125
    private const val GL_FLOAT = 5126


    fun importObj(stream: InputStream, name: String): MeshData {
        val rawPositions = ArrayList<Float>(1024)
        val rawNormals = ArrayList<Float>(1024)
        val rawUvs = ArrayList<Float>(1024)

        val outPositions = ArrayList<Float>(1024)
        val outNormals = ArrayList<Float>(1024)
        val outUvs = ArrayList<Float>(1024)
        val outIndices = ArrayList<Int>(1024)

        val vertexCache = HashMap<Long, Int>(512)
        var anyNormalProvided = false

        val reader = BufferedReader(InputStreamReader(stream, Charsets.UTF_8))
        reader.forEachLine { rawLine ->
            val commentIdx = rawLine.indexOf('#')
            val line = (if (commentIdx >= 0) rawLine.substring(0, commentIdx) else rawLine).trim()
            if (line.isEmpty()) return@forEachLine

            val tokens = line.split(Regex("\\s+"))
            if (tokens.isEmpty()) return@forEachLine

            when (tokens[0]) {
                "v" -> {
                    if (tokens.size >= 4) {
                        val x = tokens[1].toFloatOrNull() ?: 0f
                        val y = tokens[2].toFloatOrNull() ?: 0f
                        val z = tokens[3].toFloatOrNull() ?: 0f
                        rawPositions.add(x)
                        rawPositions.add(y)
                        rawPositions.add(z)
                    }
                }
                "vn" -> {
                    if (tokens.size >= 4) {
                        val nx = tokens[1].toFloatOrNull() ?: 0f
                        val ny = tokens[2].toFloatOrNull() ?: 1f
                        val nz = tokens[3].toFloatOrNull() ?: 0f
                        rawNormals.add(nx)
                        rawNormals.add(ny)
                        rawNormals.add(nz)
                    }
                }
                "vt" -> {
                    if (tokens.size >= 3) {
                        val u = tokens[1].toFloatOrNull() ?: 0f
                        val v = tokens[2].toFloatOrNull() ?: 0f
                        rawUvs.add(u)
                        rawUvs.add(v)
                    }
                }
                "f" -> {
                    val cornerCount = tokens.size - 1
                    if (cornerCount < 3) return@forEachLine

                    val posCount = rawPositions.size / 3
                    val uvCount = rawUvs.size / 2
                    val normCount = rawNormals.size / 3
                    val faceIndices = IntArray(cornerCount)

                    for (c in 0 until cornerCount) {
                        val parts = tokens[c + 1].split('/')
                        val vIdx = resolveObjIndex(parts.getOrNull(0)?.toIntOrNull(), posCount)
                        val vtIdx = resolveObjIndex(parts.getOrNull(1)?.toIntOrNull(), uvCount)
                        val vnIdx = resolveObjIndex(parts.getOrNull(2)?.toIntOrNull(), normCount)

                        if (vnIdx >= 0) anyNormalProvided = true
                        if (vIdx < 0) {
                            faceIndices[c] = -1
                            continue
                        }

                        val key = packObjKey(vIdx, vtIdx, vnIdx)
                        val existing = vertexCache[key]
                        if (existing != null) {
                            faceIndices[c] = existing
                        } else {
                            val newIdx = outPositions.size / 3
                            val pBase = vIdx * 3
                            outPositions.add(rawPositions[pBase])
                            outPositions.add(rawPositions[pBase + 1])
                            outPositions.add(rawPositions[pBase + 2])

                            if (vnIdx >= 0) {
                                val nBase = vnIdx * 3
                                outNormals.add(rawNormals[nBase])
                                outNormals.add(rawNormals[nBase + 1])
                                outNormals.add(rawNormals[nBase + 2])
                            } else {
                                outNormals.add(0f)
                                outNormals.add(1f)
                                outNormals.add(0f)
                            }

                            if (vtIdx >= 0) {
                                val tBase = vtIdx * 2
                                outUvs.add(rawUvs[tBase])
                                outUvs.add(rawUvs[tBase + 1])
                            } else {
                                outUvs.add(0f)
                                outUvs.add(0f)
                            }

                            vertexCache[key] = newIdx
                            faceIndices[c] = newIdx
                        }
                    }


                    val anchor = faceIndices[0]
                    if (anchor >= 0) {
                        for (i in 1 until cornerCount - 1) {
                            val b = faceIndices[i]
                            val d = faceIndices[i + 1]
                            if (b >= 0 && d >= 0) {
                                outIndices.add(anchor)
                                outIndices.add(b)
                                outIndices.add(d)
                            }
                        }
                    }
                }
            }
        }

        val mesh = MeshData(
            vertices = outPositions.toFloatArray(),
            normals = outNormals.toFloatArray(),
            uvs = outUvs.toFloatArray(),
            indices = outIndices.toIntArray()
        )
        return if (!anyNormalProvided && mesh.vertexCount > 0 && mesh.triangleCount > 0) {
            mesh.recomputeNormals()
        } else {
            mesh
        }
    }


    fun exportObj(scene: StudioScene, outFile: File): File {
        ensureParentDir(outFile)
        val mtlFile = File(outFile.parentFile, "${outFile.nameWithoutExtension}.mtl")
        val meshNodes = collectExportableMeshNodes(scene)
        val worldMatrices = computeAllWorldMatrices(scene)

        val mtlBuilder = StringBuilder(1024)
        mtlBuilder.append("# RoModel 3D Studio Material Library\n")
        mtlBuilder.append("# Scene: ").append(scene.metadata.name).append('\n')

        val objBuilder = StringBuilder(4096)
        objBuilder.append("# RoModel 3D Studio Wavefront OBJ Export\n")
        objBuilder.append("# Scene: ").append(scene.metadata.name).append('\n')
        objBuilder.append("mtllib ").append(mtlFile.name).append('\n')

        val writtenMaterials = HashSet<String>()
        var vertexOffset = 1
        var uvOffset = 1
        var normalOffset = 1

        for ((nodeIdx, node) in meshNodes.withIndex()) {
            val mesh = node.mesh ?: continue
            val world = worldMatrices[node.id] ?: Mat4.identity()
            val normalMat = computeNormalMatrix(world)
            val matName = sanitizeObjIdentifier(node.material.name.ifBlank { "Material_$nodeIdx" })

            if (writtenMaterials.add(matName)) {
                appendMtlEntry(mtlBuilder, matName, node.material)
            }

            objBuilder.append("\no ").append(sanitizeObjIdentifier(node.name.ifBlank { "Mesh_$nodeIdx" })).append('\n')
            objBuilder.append("usemtl ").append(matName).append('\n')

            val vCount = mesh.vertexCount
            for (v in 0 until vCount) {
                val base = v * 3
                val wp = world.transformPoint(
                    Vec3(mesh.vertices[base], mesh.vertices[base + 1], mesh.vertices[base + 2])
                )
                objBuilder.append("v ")
                    .append(fmt(wp.x)).append(' ')
                    .append(fmt(wp.y)).append(' ')
                    .append(fmt(wp.z)).append('\n')
            }

            val hasUvs = mesh.uvs.size >= vCount * 2
            val uvCount = if (hasUvs) vCount else 0
            for (v in 0 until uvCount) {
                val base = v * 2
                objBuilder.append("vt ")
                    .append(fmt(mesh.uvs[base])).append(' ')
                    .append(fmt(mesh.uvs[base + 1])).append('\n')
            }

            val hasNormals = mesh.normals.size >= vCount * 3
            val normCount = if (hasNormals) vCount else 0
            for (v in 0 until normCount) {
                val base = v * 3
                val wn = normalMat.transformDir(
                    Vec3(mesh.normals[base], mesh.normals[base + 1], mesh.normals[base + 2])
                ).normalized()
                val safeN = if (wn.lengthSquared() > 1e-8f) wn else Vec3.UP
                objBuilder.append("vn ")
                    .append(fmt(safeN.x)).append(' ')
                    .append(fmt(safeN.y)).append(' ')
                    .append(fmt(safeN.z)).append('\n')
            }

            var t = 0
            while (t + 2 < mesh.indices.size) {
                val i0 = mesh.indices[t]
                val i1 = mesh.indices[t + 1]
                val i2 = mesh.indices[t + 2]
                t += 3
                if (i0 !in 0 until vCount || i1 !in 0 until vCount || i2 !in 0 until vCount) continue

                objBuilder.append("f ")
                appendObjFaceVertex(objBuilder, i0, vertexOffset, uvOffset, normalOffset, hasUvs, hasNormals)
                objBuilder.append(' ')
                appendObjFaceVertex(objBuilder, i1, vertexOffset, uvOffset, normalOffset, hasUvs, hasNormals)
                objBuilder.append(' ')
                appendObjFaceVertex(objBuilder, i2, vertexOffset, uvOffset, normalOffset, hasUvs, hasNormals)
                objBuilder.append('\n')
            }

            vertexOffset += vCount
            uvOffset += uvCount
            normalOffset += normCount
        }

        mtlFile.writeText(mtlBuilder.toString(), Charsets.UTF_8)
        outFile.writeText(objBuilder.toString(), Charsets.UTF_8)
        return outFile
    }


    fun importStl(bytes: ByteArray): MeshData {
        if (bytes.isEmpty()) {
            return MeshData(FloatArray(0), FloatArray(0), FloatArray(0), IntArray(0))
        }
        return if (isBinaryStl(bytes)) {
            importBinaryStl(bytes)
        } else {
            val ascii = importAsciiStl(bytes)
            if (ascii.triangleCount > 0) {
                ascii
            } else if (bytes.size >= 84) {
                importBinaryStl(bytes)
            } else {
                ascii
            }
        }
    }


    fun exportStl(scene: StudioScene, outFile: File): File {
        ensureParentDir(outFile)
        val meshNodes = collectExportableMeshNodes(scene)
        val worldMatrices = computeAllWorldMatrices(scene)

        var totalTriangles = 0
        for (node in meshNodes) {
            val mesh = node.mesh ?: continue
            totalTriangles += mesh.triangleCount
        }

        BufferedOutputStream(FileOutputStream(outFile)).use { out ->
            val header = ByteArray(80)
            val titleBytes = "RoModel 3D Studio Binary STL - ${scene.metadata.name}"
                .toByteArray(Charsets.US_ASCII)
            System.arraycopy(titleBytes, 0, header, 0, min(titleBytes.size, 80))
            out.write(header)

            val countBuf = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
            countBuf.putInt(totalTriangles)
            out.write(countBuf.array())

            val triBuf = ByteBuffer.allocate(50).order(ByteOrder.LITTLE_ENDIAN)
            for (node in meshNodes) {
                val mesh = node.mesh ?: continue
                val world = worldMatrices[node.id] ?: Mat4.identity()
                val vCount = mesh.vertexCount

                var t = 0
                while (t + 2 < mesh.indices.size) {
                    val i0 = mesh.indices[t]
                    val i1 = mesh.indices[t + 1]
                    val i2 = mesh.indices[t + 2]
                    t += 3
                    if (i0 !in 0 until vCount || i1 !in 0 until vCount || i2 !in 0 until vCount) {
                        triBuf.clear()
                        for (z in 0 until 50) triBuf.put(0)
                        out.write(triBuf.array())
                        continue
                    }

                    val p0 = world.transformPoint(readVec3(mesh.vertices, i0))
                    val p1 = world.transformPoint(readVec3(mesh.vertices, i1))
                    val p2 = world.transformPoint(readVec3(mesh.vertices, i2))
                    val n = (p1 - p0).cross(p2 - p0).normalized()

                    triBuf.clear()
                    triBuf.putFloat(n.x); triBuf.putFloat(n.y); triBuf.putFloat(n.z)
                    triBuf.putFloat(p0.x); triBuf.putFloat(p0.y); triBuf.putFloat(p0.z)
                    triBuf.putFloat(p1.x); triBuf.putFloat(p1.y); triBuf.putFloat(p1.z)
                    triBuf.putFloat(p2.x); triBuf.putFloat(p2.y); triBuf.putFloat(p2.z)
                    triBuf.putShort(0)
                    out.write(triBuf.array())
                }
            }
        }
        return outFile
    }


    fun exportGlb(scene: StudioScene, outFile: File): File {
        ensureParentDir(outFile)
        val bytes = exportGlbToBytes(scene, useNodeIdsAsNames = false, includeStudioGrid = false)
        BufferedOutputStream(FileOutputStream(outFile)).use { out ->
            out.write(bytes)
        }
        return outFile
    }


    fun exportGlbToBytes(
        scene: StudioScene,
        useNodeIdsAsNames: Boolean = false,
        includeStudioGrid: Boolean = false,
        context: Context? = null
    ): ByteArray {
        val binStream = ByteArrayOutputStream(8192)
        val bufferViews = JSONArray()
        val accessors = JSONArray()
        val imagesJson = JSONArray()
        val texturesJson = JSONArray()
        val samplersJson = JSONArray()
        val materials = JSONArray()
        val meshes = JSONArray()
        val nodesJson = JSONArray()
        val textureCache = HashMap<String, Int>()
        var usesUnlit = includeStudioGrid

        fun appendBufferView(rawBytes: ByteArray, target: Int?): Int {

            val pad = (4 - (binStream.size() % 4)) % 4
            for (i in 0 until pad) binStream.write(0)
            val byteOffset = binStream.size()
            binStream.write(rawBytes)
            val bvIndex = bufferViews.length()
            bufferViews.put(JSONObject().apply {
                put("buffer", 0)
                put("byteOffset", byteOffset)
                put("byteLength", rawBytes.size)
                if (target != null) {
                    put("target", target)
                }
            })
            return bvIndex
        }

        fun appendAccessor(
            bufferView: Int,
            componentType: Int,
            count: Int,
            type: String,
            minVals: FloatArray? = null,
            maxVals: FloatArray? = null
        ): Int {
            val accIndex = accessors.length()
            accessors.put(JSONObject().apply {
                put("bufferView", bufferView)
                put("byteOffset", 0)
                put("componentType", componentType)
                put("count", count)
                put("type", type)
                if (minVals != null) {
                    put("min", JSONArray().apply { for (v in minVals) put(v.toDouble()) })
                }
                if (maxVals != null) {
                    put("max", JSONArray().apply { for (v in maxVals) put(v.toDouble()) })
                }
            })
            return accIndex
        }

        fun ensureSampler(): Int {
            if (samplersJson.length() == 0) {
                samplersJson.put(JSONObject().apply {
                    put("magFilter", 9729)
                    put("minFilter", 9987)
                    put("wrapS", 10497)
                    put("wrapT", 10497)
                })
            }
            return 0
        }

        fun loadImagePngBytes(uriStr: String?, maxDim: Int = 1024): Pair<ByteArray, String>? {
            if (uriStr.isNullOrBlank() || context == null) return null
            return runCatching {
                val uri = Uri.parse(uriStr)
                val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@runCatching null
                if (raw.isEmpty()) return@runCatching null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                var sample = 1
                while ((bounds.outWidth / sample) > maxDim * 2 || (bounds.outHeight / sample) > maxDim * 2) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size, opts) ?: return@runCatching null
                val scaled = if (bmp.width > maxDim || bmp.height > maxDim) {
                    val scale = maxDim.toFloat() / maxOf(bmp.width, bmp.height).toFloat()
                    val nw = (bmp.width * scale).toInt().coerceAtLeast(1)
                    val nh = (bmp.height * scale).toInt().coerceAtLeast(1)
                    Bitmap.createScaledBitmap(bmp, nw, nh, true).also { if (it !== bmp) bmp.recycle() }
                } else bmp
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.PNG, 92, baos)
                scaled.recycle()
                baos.toByteArray() to "image/png"
            }.getOrNull()
        }

        fun embedTextureFromUri(uriStr: String?): Int? {
            if (uriStr.isNullOrBlank()) return null
            textureCache[uriStr]?.let { return it }
            val loaded = loadImagePngBytes(uriStr) ?: return null
            val bvIdx = appendBufferView(loaded.first, null)
            val imgIdx = imagesJson.length()
            imagesJson.put(JSONObject().apply {
                put("bufferView", bvIdx)
                put("mimeType", loaded.second)
            })
            val texIdx = texturesJson.length()
            texturesJson.put(JSONObject().apply {
                put("sampler", ensureSampler())
                put("source", imgIdx)
            })
            textureCache[uriStr] = texIdx
            return texIdx
        }

        fun embedMetallicRoughnessPacked(roughUri: String?, metalUri: String?, baseRough: Float, baseMetal: Float): Int? {
            if (roughUri.isNullOrBlank() && metalUri.isNullOrBlank()) return null
            if (context == null) return null
            val key = "MR|${roughUri.orEmpty()}|${metalUri.orEmpty()}|$baseRough|$baseMetal"
            textureCache[key]?.let { return it }
            val packedBytes = runCatching {
                fun decodeBmp(uriStr: String?): Bitmap? {
                    if (uriStr.isNullOrBlank()) return null
                    val raw = context.contentResolver.openInputStream(Uri.parse(uriStr))?.use { it.readBytes() } ?: return null
                    val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
                    return BitmapFactory.decodeByteArray(raw, 0, raw.size, opts)
                }
                val rBmp = decodeBmp(roughUri)
                val mBmp = decodeBmp(metalUri)
                if (rBmp == null && mBmp == null) return@runCatching null
                val targetW = (rBmp?.width ?: mBmp!!.width).coerceAtMost(1024).coerceAtLeast(1)
                val targetH = (rBmp?.height ?: mBmp!!.height).coerceAtMost(1024).coerceAtLeast(1)
                val rScaled = rBmp?.let { if (it.width != targetW || it.height != targetH) Bitmap.createScaledBitmap(it, targetW, targetH, true).also { s -> if (s !== it) it.recycle() } else it }
                val mScaled = mBmp?.let { if (it.width != targetW || it.height != targetH) Bitmap.createScaledBitmap(it, targetW, targetH, true).also { s -> if (s !== it) it.recycle() } else it }
                val n = targetW * targetH
                val rPx = if (rScaled != null) IntArray(n).also { rScaled.getPixels(it, 0, targetW, 0, 0, targetW, targetH); rScaled.recycle() } else null
                val mPx = if (mScaled != null) IntArray(n).also { mScaled.getPixels(it, 0, targetW, 0, 0, targetW, targetH); mScaled.recycle() } else null
                val outPx = IntArray(n)
                val defG = (baseRough.coerceIn(0f, 1f) * 255f).toInt()
                val defB = (baseMetal.coerceIn(0f, 1f) * 255f).toInt()
                for (i in 0 until n) {
                    val g = if (rPx != null) ((rPx[i] shr 8) and 0xFF) else defG
                    val b = if (mPx != null) (mPx[i] and 0xFF) else defB
                    outPx[i] = (0xFF shl 24) or (255 shl 16) or (g shl 8) or b
                }
                val outBmp = Bitmap.createBitmap(outPx, targetW, targetH, Bitmap.Config.ARGB_8888)
                val baos = ByteArrayOutputStream()
                outBmp.compress(Bitmap.CompressFormat.PNG, 92, baos)
                outBmp.recycle()
                baos.toByteArray()
            }.getOrNull() ?: return null
            val bvIdx = appendBufferView(packedBytes, null)
            val imgIdx = imagesJson.length()
            imagesJson.put(JSONObject().apply {
                put("bufferView", bvIdx)
                put("mimeType", "image/png")
            })
            val texIdx = texturesJson.length()
            texturesJson.put(JSONObject().apply {
                put("sampler", ensureSampler())
                put("source", imgIdx)
            })
            textureCache[key] = texIdx
            return texIdx
        }

        val exportNodes = scene.nodes.filter { it.visible }
        val nodeIndexById = LinkedHashMap<String, Int>(exportNodes.size)
        for ((idx, node) in exportNodes.withIndex()) {
            nodeIndexById[node.id] = idx
        }

        val childrenByParentIdx = HashMap<Int, ArrayList<Int>>()
        val rootNodeIndices = ArrayList<Int>()
        for ((idx, node) in exportNodes.withIndex()) {
            val parentIdx = node.parentId?.let { nodeIndexById[it] }
            if (parentIdx != null && parentIdx != idx) {
                childrenByParentIdx.getOrPut(parentIdx) { ArrayList() }.add(idx)
            } else {
                rootNodeIndices.add(idx)
            }
        }

        for ((idx, node) in exportNodes.withIndex()) {
            var gltfMeshIndex: Int? = null
            val mesh = node.mesh
            if (node.type == NodeType.MESH && mesh != null && mesh.vertexCount > 0 && mesh.triangleCount > 0) {
                val mat = node.material
                if (mat.unshaded) usesUnlit = true
                val albedoTexIdx = embedTextureFromUri(mat.albedoTextureUri)
                val mrTexIdx = embedMetallicRoughnessPacked(mat.roughnessTextureUri, mat.metallicTextureUri, mat.roughness, mat.metallic)
                val normalTexIdx = embedTextureFromUri(mat.normalTextureUri)
                val aoTexIdx = embedTextureFromUri(mat.aoTextureUri)
                val emissiveTexIdx = embedTextureFromUri(mat.emissiveTextureUri)
                val matIndex = materials.length()
                materials.put(
                    buildGltfMaterial(
                        mat = mat,
                        albedoTexIdx = albedoTexIdx,
                        metallicRoughnessTexIdx = mrTexIdx,
                        normalTexIdx = normalTexIdx,
                        aoTexIdx = aoTexIdx,
                        emissiveTexIdx = emissiveTexIdx
                    )
                )

                val vCount = mesh.vertexCount
                val posBytes = floatsToLittleEndianBytes(mesh.vertices)
                val (minPos, maxPos) = computeVec3MinMax(mesh.vertices)
                val posBv = appendBufferView(posBytes, GL_ARRAY_BUFFER)
                val posAcc = appendAccessor(posBv, GL_FLOAT, vCount, "VEC3", minPos, maxPos)

                val normalsArray = if (mesh.normals.size == vCount * 3) {
                    mesh.normals
                } else {
                    mesh.recomputeNormals().normals
                }
                val normBv = appendBufferView(floatsToLittleEndianBytes(normalsArray), GL_ARRAY_BUFFER)
                val normAcc = appendAccessor(normBv, GL_FLOAT, vCount, "VEC3")

                val rawUvs = if (mesh.uvs.size == vCount * 2) {
                    mesh.uvs
                } else {
                    FloatArray(vCount * 2)
                }
                val hasUvTransform = mat.uvScaleX != 1.0f || mat.uvScaleY != 1.0f || mat.uvOffsetX != 0.0f || mat.uvOffsetY != 0.0f
                val uvArray = if (hasUvTransform) {
                    FloatArray(vCount * 2).also { out ->
                        var ui = 0
                        while (ui + 1 < out.size) {
                            out[ui] = rawUvs[ui] * mat.uvScaleX + mat.uvOffsetX
                            out[ui + 1] = rawUvs[ui + 1] * mat.uvScaleY + mat.uvOffsetY
                            ui += 2
                        }
                    }
                } else rawUvs
                val uvBv = appendBufferView(floatsToLittleEndianBytes(uvArray), GL_ARRAY_BUFFER)
                val uvAcc = appendAccessor(uvBv, GL_FLOAT, vCount, "VEC2")

                val idxBv = appendBufferView(intsToLittleEndianBytes(mesh.indices), GL_ELEMENT_ARRAY_BUFFER)
                val idxAcc = appendAccessor(idxBv, GL_UNSIGNED_INT, mesh.indices.size, "SCALAR")

                val primitive = JSONObject().apply {
                    put("attributes", JSONObject().apply {
                        put("POSITION", posAcc)
                        put("NORMAL", normAcc)
                        put("TEXCOORD_0", uvAcc)
                    })
                    put("indices", idxAcc)
                    put("material", matIndex)
                    put("mode", 4)
                }

                gltfMeshIndex = meshes.length()
                meshes.put(JSONObject().apply {
                    put("name", if (useNodeIdsAsNames) node.id else node.name)
                    put("primitives", JSONArray().put(primitive))
                })
            }

            val q = Quat.fromEulerDegrees(
                node.transform.rotationDeg.x,
                node.transform.rotationDeg.y,
                node.transform.rotationDeg.z
            ).normalized()

            nodesJson.put(JSONObject().apply {
                put("name", if (useNodeIdsAsNames) node.id else node.name)
                put("translation", JSONArray().apply {
                    put(node.transform.position.x.toDouble())
                    put(node.transform.position.y.toDouble())
                    put(node.transform.position.z.toDouble())
                })
                put("rotation", JSONArray().apply {
                    put(q.x.toDouble())
                    put(q.y.toDouble())
                    put(q.z.toDouble())
                    put(q.w.toDouble())
                })
                put("scale", JSONArray().apply {
                    put(node.transform.scale.x.toDouble())
                    put(node.transform.scale.y.toDouble())
                    put(node.transform.scale.z.toDouble())
                })
                if (gltfMeshIndex != null) {
                    put("mesh", gltfMeshIndex)
                }
                val childList = childrenByParentIdx[idx]
                if (!childList.isNullOrEmpty()) {
                    put("children", JSONArray().apply {
                        for (c in childList) put(c)
                    })
                }
            })
        }

        if (includeStudioGrid) {
            appendStudioFloorGrid(
                materials = materials,
                meshes = meshes,
                nodesJson = nodesJson,
                rootNodeIndices = rootNodeIndices,
                appendBufferView = ::appendBufferView,
                appendAccessor = ::appendAccessor
            )
        }


        val animationsJson = JSONArray()
        for (clip in scene.clips) {
            val samplers = JSONArray()
            val channels = JSONArray()

            for (track in clip.tracks) {
                val targetNodeIdx = nodeIndexById[track.nodeId] ?: continue
                val sortedKeys = track.keyframes.sortedBy { it.timeSec }
                if (sortedKeys.isEmpty()) continue

                val path = when (track.property.lowercase()) {
                    "position", "translation" -> "translation"
                    "rotation", "rotationdeg" -> "rotation"
                    "scale" -> "scale"
                    else -> continue
                }

                val times = FloatArray(sortedKeys.size) { sortedKeys[it].timeSec }
                val minT = floatArrayOf(times.first())
                val maxT = floatArrayOf(times.last())
                val timeBv = appendBufferView(floatsToLittleEndianBytes(times), null)
                val timeAcc = appendAccessor(timeBv, GL_FLOAT, times.size, "SCALAR", minT, maxT)

                val valAcc = if (path == "rotation") {
                    val quatFloats = FloatArray(sortedKeys.size * 4)
                    for ((kIdx, kf) in sortedKeys.withIndex()) {
                        val q = Quat.fromEulerDegrees(kf.value.x, kf.value.y, kf.value.z).normalized()
                        quatFloats[kIdx * 4] = q.x
                        quatFloats[kIdx * 4 + 1] = q.y
                        quatFloats[kIdx * 4 + 2] = q.z
                        quatFloats[kIdx * 4 + 3] = q.w
                    }
                    val bv = appendBufferView(floatsToLittleEndianBytes(quatFloats), null)
                    appendAccessor(bv, GL_FLOAT, sortedKeys.size, "VEC4")
                } else {
                    val vecFloats = FloatArray(sortedKeys.size * 3)
                    for ((kIdx, kf) in sortedKeys.withIndex()) {
                        vecFloats[kIdx * 3] = kf.value.x
                        vecFloats[kIdx * 3 + 1] = kf.value.y
                        vecFloats[kIdx * 3 + 2] = kf.value.z
                    }
                    val bv = appendBufferView(floatsToLittleEndianBytes(vecFloats), null)
                    appendAccessor(bv, GL_FLOAT, sortedKeys.size, "VEC3")
                }

                val interpolation = if (sortedKeys.all { it.easing == EasingType.STEP }) "STEP" else "LINEAR"
                val samplerIdx = samplers.length()
                samplers.put(JSONObject().apply {
                    put("input", timeAcc)
                    put("output", valAcc)
                    put("interpolation", interpolation)
                })
                channels.put(JSONObject().apply {
                    put("sampler", samplerIdx)
                    put("target", JSONObject().apply {
                        put("node", targetNodeIdx)
                        put("path", path)
                    })
                })
            }

            if (channels.length() > 0) {
                animationsJson.put(JSONObject().apply {
                    put("name", clip.name)
                    put("samplers", samplers)
                    put("channels", channels)
                })
            }
        }


        val binPad = (4 - (binStream.size() % 4)) % 4
        for (i in 0 until binPad) binStream.write(0)
        val binBytes = binStream.toByteArray()

        val gltfRoot = JSONObject().apply {
            put("asset", JSONObject().apply {
                put("version", "2.0")
                put("generator", "RoModel 3D Studio")
            })
            put("scene", 0)
            put("scenes", JSONArray().put(JSONObject().apply {
                put("name", scene.metadata.name)
                put("nodes", JSONArray().apply {
                    for (r in rootNodeIndices) put(r)
                })
            }))
            if (nodesJson.length() > 0) put("nodes", nodesJson)
            if (meshes.length() > 0) put("meshes", meshes)
            if (materials.length() > 0) put("materials", materials)
            if (texturesJson.length() > 0) put("textures", texturesJson)
            if (imagesJson.length() > 0) put("images", imagesJson)
            if (samplersJson.length() > 0) put("samplers", samplersJson)
            if (accessors.length() > 0) put("accessors", accessors)
            if (bufferViews.length() > 0) put("bufferViews", bufferViews)
            if (binBytes.isNotEmpty()) {
                put("buffers", JSONArray().put(JSONObject().apply {
                    put("byteLength", binBytes.size)
                }))
            }
            if (animationsJson.length() > 0) put("animations", animationsJson)
            if (usesUnlit) {
                put("extensionsUsed", JSONArray().put("KHR_materials_unlit"))
            }
        }

        val rawJsonBytes = gltfRoot.toString().toByteArray(Charsets.UTF_8)
        val jsonPad = (4 - (rawJsonBytes.size % 4)) % 4
        val paddedJsonLen = rawJsonBytes.size + jsonPad

        val hasBinChunk = binBytes.isNotEmpty()
        val totalLength = 12 + 8 + paddedJsonLen + if (hasBinChunk) (8 + binBytes.size) else 0

        val out = ByteArrayOutputStream(totalLength)
        val headerBuf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
        headerBuf.putInt(GLB_MAGIC)
        headerBuf.putInt(GLB_VERSION)
        headerBuf.putInt(totalLength)
        out.write(headerBuf.array())

        val jsonChunkHeader = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        jsonChunkHeader.putInt(paddedJsonLen)
        jsonChunkHeader.putInt(GLB_CHUNK_JSON)
        out.write(jsonChunkHeader.array())
        out.write(rawJsonBytes)
        for (i in 0 until jsonPad) out.write(0x20)

        if (hasBinChunk) {
            val binChunkHeader = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
            binChunkHeader.putInt(binBytes.size)
            binChunkHeader.putInt(GLB_CHUNK_BIN)
            out.write(binChunkHeader.array())
            out.write(binBytes)
        }

        return out.toByteArray()
    }

    private fun appendStudioFloorGrid(
        materials: JSONArray,
        meshes: JSONArray,
        nodesJson: JSONArray,
        rootNodeIndices: MutableList<Int>,
        appendBufferView: (ByteArray, Int?) -> Int,
        appendAccessor: (Int, Int, Int, String, FloatArray?, FloatArray?) -> Int
    ) {
        val halfExtent = 12f
        val minorHalfW = 0.012f
        val majorHalfW = 0.020f
        val axisHalfW = 0.026f

        class GridBatch(
            val name: String,
            val r: Float,
            val g: Float,
            val b: Float
        ) {
            val pos = ArrayList<Float>(512)
            val norm = ArrayList<Float>(512)
            val uv = ArrayList<Float>(256)
            val idx = ArrayList<Int>(256)

            fun addQuadStrip(minX: Float, maxX: Float, minZ: Float, maxZ: Float, y: Float) {
                val baseV = pos.size / 3

                pos.add(minX); pos.add(y); pos.add(minZ)
                pos.add(minX); pos.add(y); pos.add(maxZ)
                pos.add(maxX); pos.add(y); pos.add(maxZ)
                pos.add(maxX); pos.add(y); pos.add(minZ)
                for (k in 0 until 4) {
                    norm.add(0f); norm.add(1f); norm.add(0f)
                    uv.add(0f); uv.add(0f)
                }
                idx.add(baseV); idx.add(baseV + 1); idx.add(baseV + 2)
                idx.add(baseV); idx.add(baseV + 2); idx.add(baseV + 3)
            }
        }

        val minor = GridBatch("__ROMODEL_GRID_MINOR__", 0.048f, 0.054f, 0.065f)
        val major = GridBatch("__ROMODEL_GRID_MAJOR__", 0.095f, 0.106f, 0.128f)
        val xAxis = GridBatch("__ROMODEL_GRID_X_AXIS__", 0.68f, 0.075f, 0.075f)
        val zAxis = GridBatch("__ROMODEL_GRID_Z_AXIS__", 0.065f, 0.22f, 0.72f)

        for (i in -12..12) {
            val coord = i.toFloat()
            val isMajor = (i % 5 == 0)

            when {
                i == 0 -> zAxis.addQuadStrip(-axisHalfW, axisHalfW, -halfExtent, halfExtent, -0.0032f)
                isMajor -> major.addQuadStrip(coord - majorHalfW, coord + majorHalfW, -halfExtent, halfExtent, -0.0036f)
                else -> minor.addQuadStrip(coord - minorHalfW, coord + minorHalfW, -halfExtent, halfExtent, -0.0040f)
            }
            when {
                i == 0 -> xAxis.addQuadStrip(-halfExtent, halfExtent, -axisHalfW, axisHalfW, -0.0028f)
                isMajor -> major.addQuadStrip(-halfExtent, halfExtent, coord - majorHalfW, coord + majorHalfW, -0.0036f)
                else -> minor.addQuadStrip(-halfExtent, halfExtent, coord - minorHalfW, coord + minorHalfW, -0.0040f)
            }
        }

        val primitives = JSONArray()
        for (batch in listOf(minor, major, xAxis, zAxis)) {
            if (batch.idx.isEmpty()) continue
            val matIdx = materials.length()
            materials.put(JSONObject().apply {
                put("name", batch.name)
                put("doubleSided", true)
                put("alphaMode", "OPAQUE")
                put("pbrMetallicRoughness", JSONObject().apply {
                    put("baseColorFactor", JSONArray().apply {
                        put(batch.r.toDouble()); put(batch.g.toDouble()); put(batch.b.toDouble()); put(1.0)
                    })
                    put("metallicFactor", 0.0)
                    put("roughnessFactor", 1.0)
                })
                put("extensions", JSONObject().put("KHR_materials_unlit", JSONObject()))
            })

            val posArr = batch.pos.toFloatArray()
            val normArr = batch.norm.toFloatArray()
            val uvArr = batch.uv.toFloatArray()
            val idxArr = batch.idx.toIntArray()
            val vCount = posArr.size / 3
            val (minPos, maxPos) = computeVec3MinMax(posArr)

            val posBv = appendBufferView(floatsToLittleEndianBytes(posArr), GL_ARRAY_BUFFER)
            val posAcc = appendAccessor(posBv, GL_FLOAT, vCount, "VEC3", minPos, maxPos)
            val normBv = appendBufferView(floatsToLittleEndianBytes(normArr), GL_ARRAY_BUFFER)
            val normAcc = appendAccessor(normBv, GL_FLOAT, vCount, "VEC3", null, null)
            val uvBv = appendBufferView(floatsToLittleEndianBytes(uvArr), GL_ARRAY_BUFFER)
            val uvAcc = appendAccessor(uvBv, GL_FLOAT, vCount, "VEC2", null, null)
            val idxBv = appendBufferView(intsToLittleEndianBytes(idxArr), GL_ELEMENT_ARRAY_BUFFER)
            val idxAcc = appendAccessor(idxBv, GL_UNSIGNED_INT, idxArr.size, "SCALAR", null, null)

            primitives.put(JSONObject().apply {
                put("attributes", JSONObject().apply {
                    put("POSITION", posAcc)
                    put("NORMAL", normAcc)
                    put("TEXCOORD_0", uvAcc)
                })
                put("indices", idxAcc)
                put("material", matIdx)
                put("mode", 4)
            })
        }

        if (primitives.length() > 0) {
            val gridMeshIdx = meshes.length()
            meshes.put(JSONObject().apply {
                put("name", "__ROMODEL_FLOOR_GRID__")
                put("primitives", primitives)
            })
            val gridNodeIdx = nodesJson.length()
            nodesJson.put(JSONObject().apply {
                put("name", "__ROMODEL_FLOOR_GRID__")
                put("mesh", gridMeshIdx)
            })
            rootNodeIndices.add(gridNodeIdx)
        }
    }


    fun exportRbxmx(scene: StudioScene, outFile: File): File {
        ensureParentDir(outFile)
        val worldMatrices = computeAllWorldMatrices(scene)
        var referentCounter = 1
        fun nextRef(): String = "RBX${referentCounter++}"

        val sb = StringBuilder(8192)
        sb.append("<roblox xmlns:xmime=\"http://www.w3.org/2005/05/xmlmime\" ")
            .append("xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" ")
            .append("xsi:noNamespaceSchemaLocation=\"http://www.roblox.com/roblox.xsd\" version=\"4\">\n")
        sb.append("  <External>null</External>\n")
        sb.append("  <External>nil</External>\n")
        sb.append("  <Item class=\"Model\" referent=\"").append(nextRef()).append("\">\n")
        sb.append("    <Properties>\n")
        sb.append("      <string name=\"Name\">").append(xmlEscape(scene.metadata.name)).append("</string>\n")
        sb.append("    </Properties>\n")

        for (node in scene.nodes) {
            if (!node.visible) continue
            val world = worldMatrices[node.id] ?: Mat4.identity()

            when (node.type) {
                NodeType.MESH -> {
                    val mesh = node.mesh ?: continue
                    val localAabb = mesh.computeAABB()
                    val localSize = localAabb.size
                    val localCenter = localAabb.center
                    val worldCenter = world.transformPoint(localCenter)

                    val sx = abs(node.transform.scale.x).coerceAtLeast(0.05f)
                    val sy = abs(node.transform.scale.y).coerceAtLeast(0.05f)
                    val sz = abs(node.transform.scale.z).coerceAtLeast(0.05f)
                    val sizeX = (localSize.x * sx).coerceAtLeast(0.05f)
                    val sizeY = (localSize.y * sy).coerceAtLeast(0.05f)
                    val sizeZ = (localSize.z * sz).coerceAtLeast(0.05f)

                    val rotOnly = extractNormalizedRotation3x3(world)
                    val r = node.material.baseColor.getOrElse(0) { 0.78f }.coerceIn(0f, 1f)
                    val g = node.material.baseColor.getOrElse(1) { 0.80f }.coerceIn(0f, 1f)
                    val b = node.material.baseColor.getOrElse(2) { 0.84f }.coerceIn(0f, 1f)
                    val colorUint8 = (0xFF shl 24) or
                        ((r * 255f).roundToInt() shl 16) or
                        ((g * 255f).roundToInt() shl 8) or
                        (b * 255f).roundToInt()
                    val transparency = (1.0f - node.material.opacity).coerceIn(0f, 1f)
                    val reflectance = (node.material.metallic * 0.5f).coerceIn(0f, 1f)
                    val materialEnum = mapMaterialToRobloxEnum(node.material)

                    sb.append("    <Item class=\"Part\" referent=\"").append(nextRef()).append("\">\n")
                    sb.append("      <Properties>\n")
                    sb.append("        <string name=\"Name\">").append(xmlEscape(node.name)).append("</string>\n")
                    sb.append("        <bool name=\"Anchored\">true</bool>\n")
                    sb.append("        <bool name=\"CanCollide\">true</bool>\n")
                    sb.append("        <Color3uint8 name=\"Color3uint8\">").append(colorUint8.toUInt()).append("</Color3uint8>\n")
                    sb.append("        <float name=\"Transparency\">").append(fmt(transparency)).append("</float>\n")
                    sb.append("        <float name=\"Reflectance\">").append(fmt(reflectance)).append("</float>\n")
                    sb.append("        <token name=\"Material\">").append(materialEnum).append("</token>\n")
                    sb.append("        <Vector3 name=\"size\">\n")
                    sb.append("          <X>").append(fmt(sizeX)).append("</X>\n")
                    sb.append("          <Y>").append(fmt(sizeY)).append("</Y>\n")
                    sb.append("          <Z>").append(fmt(sizeZ)).append("</Z>\n")
                    sb.append("        </Vector3>\n")
                    appendRbxCFrame(sb, "        ", "CFrame", worldCenter, rotOnly)
                    sb.append("      </Properties>\n")
                    sb.append("    </Item>\n")
                }

                NodeType.LIGHT -> {
                    val light = node.light ?: continue
                    val pos = world.transformPoint(Vec3.ZERO)
                    val rotOnly = extractNormalizedRotation3x3(world)
                    val lightClass = when (light.kind) {
                        LightKind.SPOT -> "SpotLight"
                        else -> "PointLight"
                    }
                    val lr = light.color.getOrElse(0) { 1f }.coerceIn(0f, 1f)
                    val lg = light.color.getOrElse(1) { 1f }.coerceIn(0f, 1f)
                    val lb = light.color.getOrElse(2) { 1f }.coerceIn(0f, 1f)

                    sb.append("    <Item class=\"Part\" referent=\"").append(nextRef()).append("\">\n")
                    sb.append("      <Properties>\n")
                    sb.append("        <string name=\"Name\">").append(xmlEscape("${node.name}_Anchor")).append("</string>\n")
                    sb.append("        <bool name=\"Anchored\">true</bool>\n")
                    sb.append("        <bool name=\"CanCollide\">false</bool>\n")
                    sb.append("        <float name=\"Transparency\">1</float>\n")
                    sb.append("        <Vector3 name=\"size\"><X>0.2</X><Y>0.2</Y><Z>0.2</Z></Vector3>\n")
                    appendRbxCFrame(sb, "        ", "CFrame", pos, rotOnly)
                    sb.append("      </Properties>\n")
                    sb.append("      <Item class=\"").append(lightClass).append("\" referent=\"").append(nextRef()).append("\">\n")
                    sb.append("        <Properties>\n")
                    sb.append("          <string name=\"Name\">").append(xmlEscape(node.name)).append("</string>\n")
                    sb.append("          <float name=\"Brightness\">").append(fmt(light.intensity)).append("</float>\n")
                    sb.append("          <float name=\"Range\">").append(fmt(light.range.coerceIn(1f, 60f))).append("</float>\n")
                    sb.append("          <bool name=\"Shadows\">").append(light.castShadows).append("</bool>\n")
                    sb.append("          <Color3 name=\"Color\"><R>").append(fmt(lr))
                        .append("</R><G>").append(fmt(lg))
                        .append("</G><B>").append(fmt(lb)).append("</B></Color3>\n")
                    if (light.kind == LightKind.SPOT) {
                        sb.append("          <float name=\"Angle\">")
                            .append(fmt(light.spotOuterAngleDeg.coerceIn(1f, 180f)))
                            .append("</float>\n")
                    }
                    sb.append("        </Properties>\n")
                    sb.append("      </Item>\n")
                    sb.append("    </Item>\n")
                }

                else -> Unit
            }
        }


        for (clip in scene.clips) {
            appendRbxKeyframeSequence(sb, scene, clip, ::nextRef)
        }

        sb.append("  </Item>\n")
        sb.append("</roblox>\n")

        outFile.writeText(sb.toString(), Charsets.UTF_8)
        return outFile
    }


    fun exportRbxm(scene: StudioScene, outFile: File): File {
        ensureParentDir(outFile)
        val worldMatrices = computeAllWorldMatrices(scene)
        var referentCounter = 1
        fun nextRef(): String = "RBXM${referentCounter++}"

        val sb = StringBuilder(16384)
        sb.append("<roblox xmlns:xmime=\"http://www.w3.org/2005/05/xmlmime\" ")
            .append("xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" ")
            .append("xsi:noNamespaceSchemaLocation=\"http://www.roblox.com/roblox.xsd\" version=\"4\">\n")
        sb.append("  <External>null</External>\n")
        sb.append("  <External>nil</External>\n")
        sb.append("  <Item class=\"Model\" referent=\"").append(nextRef()).append("\">\n")
        sb.append("    <Properties>\n")
        sb.append("      <string name=\"Name\">").append(xmlEscape(scene.metadata.name)).append("</string>\n")
        sb.append("    </Properties>\n")

        for (node in scene.nodes) {
            if (!node.visible) continue
            val world = worldMatrices[node.id] ?: Mat4.identity()

            when (node.type) {
                NodeType.MESH -> {
                    val mesh = node.mesh ?: continue
                    val aabb = mesh.computeAABB()
                    val localCenter = aabb.center
                    val worldCenter = world.transformPoint(localCenter)
                    val rotOnly = extractNormalizedRotation3x3(world)

                    val sx = abs(node.transform.scale.x).coerceAtLeast(0.05f)
                    val sy = abs(node.transform.scale.y).coerceAtLeast(0.05f)
                    val sz = abs(node.transform.scale.z).coerceAtLeast(0.05f)
                    val sizeX = (aabb.size.x * sx).coerceAtLeast(0.05f)
                    val sizeY = (aabb.size.y * sy).coerceAtLeast(0.05f)
                    val sizeZ = (aabb.size.z * sz).coerceAtLeast(0.05f)

                    val r = node.material.baseColor.getOrElse(0) { 0.78f }.coerceIn(0f, 1f)
                    val g = node.material.baseColor.getOrElse(1) { 0.80f }.coerceIn(0f, 1f)
                    val b = node.material.baseColor.getOrElse(2) { 0.84f }.coerceIn(0f, 1f)
                    val transparency = (1f - node.material.opacity).coerceIn(0f, 1f)
                    val colorUint8 = (0xFF shl 24) or
                            ((r * 255f).roundToInt() shl 16) or
                            ((g * 255f).roundToInt() shl 8) or
                            (b * 255f).roundToInt()


                    val meshBase64 = encodeRobloxMeshV2(mesh)

                    sb.append("    <Item class=\"MeshPart\" referent=\"").append(nextRef()).append("\">\n")
                    sb.append("      <Properties>\n")
                    sb.append("        <string name=\"Name\">").append(xmlEscape(node.name)).append("</string>\n")
                    sb.append("        <bool name=\"Anchored\">true</bool>\n")
                    sb.append("        <bool name=\"CanCollide\">true</bool>\n")
                    sb.append("        <Color3uint8 name=\"Color3uint8\">").append(colorUint8.toUInt()).append("</Color3uint8>\n")
                    sb.append("        <float name=\"Transparency\">").append(fmt(transparency)).append("</float>\n")
                    sb.append("        <token name=\"Material\">").append(mapMaterialToRobloxEnum(node.material)).append("</token>\n")
                    sb.append("        <Vector3 name=\"size\">\n")
                    sb.append("          <X>").append(fmt(sizeX)).append("</X>\n")
                    sb.append("          <Y>").append(fmt(sizeY)).append("</Y>\n")
                    sb.append("          <Z>").append(fmt(sizeZ)).append("</Z>\n")
                    sb.append("        </Vector3>\n")
                    appendRbxCFrame(sb, "        ", "CFrame", worldCenter, rotOnly)
                    sb.append("        <BinaryString name=\"MeshData\">").append(meshBase64).append("</BinaryString>\n")
                    sb.append("        <int name=\"LODLevel\">0</int>\n")
                    sb.append("        <bool name=\"DoubleSided\">").append(node.material.doubleSided).append("</bool>\n")
                    sb.append("      </Properties>\n")
                    sb.append("    </Item>\n")
                }

                NodeType.LIGHT -> {

                    val light = node.light ?: continue
                    val pos = world.transformPoint(Vec3.ZERO)
                    val rotOnly = extractNormalizedRotation3x3(world)
                    val lightClass = when (light.kind) {
                        LightKind.SPOT -> "SpotLight"
                        else -> "PointLight"
                    }
                    val lr = light.color.getOrElse(0) { 1f }.coerceIn(0f, 1f)
                    val lg = light.color.getOrElse(1) { 1f }.coerceIn(0f, 1f)
                    val lb = light.color.getOrElse(2) { 1f }.coerceIn(0f, 1f)

                    sb.append("    <Item class=\"Part\" referent=\"").append(nextRef()).append("\">\n")
                    sb.append("      <Properties>\n")
                    sb.append("        <string name=\"Name\">").append(xmlEscape("${node.name}_Anchor")).append("</string>\n")
                    sb.append("        <bool name=\"Anchored\">true</bool>\n")
                    sb.append("        <bool name=\"CanCollide\">false</bool>\n")
                    sb.append("        <float name=\"Transparency\">1</float>\n")
                    sb.append("        <Vector3 name=\"size\"><X>0.2</X><Y>0.2</Y><Z>0.2</Z></Vector3>\n")
                    appendRbxCFrame(sb, "        ", "CFrame", pos, rotOnly)
                    sb.append("      </Properties>\n")
                    sb.append("      <Item class=\"").append(lightClass).append("\" referent=\"").append(nextRef()).append("\">\n")
                    sb.append("        <Properties>\n")
                    sb.append("          <string name=\"Name\">").append(xmlEscape(node.name)).append("</string>\n")
                    sb.append("          <float name=\"Brightness\">").append(fmt(light.intensity)).append("</float>\n")
                    sb.append("          <float name=\"Range\">").append(fmt(light.range.coerceIn(1f, 60f))).append("</float>\n")
                    sb.append("          <bool name=\"Shadows\">").append(light.castShadows).append("</bool>\n")
                    sb.append("          <Color3 name=\"Color\"><R>").append(fmt(lr))
                        .append("</R><G>").append(fmt(lg))
                        .append("</G><B>").append(fmt(lb)).append("</B></Color3>\n")
                    if (light.kind == LightKind.SPOT) {
                        sb.append("          <float name=\"Angle\">")
                            .append(fmt(light.spotOuterAngleDeg.coerceIn(1f, 180f)))
                            .append("</float>\n")
                    }
                    sb.append("        </Properties>\n")
                    sb.append("      </Item>\n")
                    sb.append("    </Item>\n")
                }

                else -> Unit
            }
        }


        for (clip in scene.clips) {
            appendRbxKeyframeSequence(sb, scene, clip, ::nextRef)
        }

        sb.append("  </Item>\n")
        sb.append("</roblox>\n")

        outFile.writeText(sb.toString(), Charsets.UTF_8)
        return outFile
    }


    private fun encodeRobloxMeshV2(mesh: MeshData): String {
        val vCount = mesh.vertexCount
        val fCount = mesh.triangleCount

        val header = "version 2.00\n".toByteArray(Charsets.US_ASCII)
        val totalBytes = header.size + 4 + 4 + 4 + 4 + vCount * 32 + fCount * 12
        val buf = ByteBuffer.allocate(totalBytes).order(ByteOrder.LITTLE_ENDIAN)
        buf.put(header)
        buf.putInt(32)
        buf.putInt(12)
        buf.putInt(vCount)
        buf.putInt(fCount)

        for (v in 0 until vCount) {
            val p = v * 3

            buf.putFloat(if (p     < mesh.vertices.size) mesh.vertices[p]     else 0f)
            buf.putFloat(if (p + 1 < mesh.vertices.size) mesh.vertices[p + 1] else 0f)
            buf.putFloat(if (p + 2 < mesh.vertices.size) mesh.vertices[p + 2] else 0f)

            buf.putFloat(if (p     < mesh.normals.size) mesh.normals[p]     else 0f)
            buf.putFloat(if (p + 1 < mesh.normals.size) mesh.normals[p + 1] else 1f)
            buf.putFloat(if (p + 2 < mesh.normals.size) mesh.normals[p + 2] else 0f)

            val u = v * 2
            buf.putFloat(if (u     < mesh.uvs.size) mesh.uvs[u]     else 0f)
            buf.putFloat(if (u + 1 < mesh.uvs.size) 1f - mesh.uvs[u + 1] else 0f)
        }

        var t = 0
        while (t + 2 < mesh.indices.size) {
            buf.putInt(mesh.indices[t])
            buf.putInt(mesh.indices[t + 1])
            buf.putInt(mesh.indices[t + 2])
            t += 3
        }

        return android.util.Base64.encodeToString(buf.array(), android.util.Base64.NO_WRAP)
    }

    private fun collectExportableMeshNodes(scene: StudioScene): List<SceneNode> {
        val visible = scene.nodes.filter {
            it.visible && it.type == NodeType.MESH && it.mesh != null && it.mesh.vertexCount > 0
        }
        if (visible.isNotEmpty()) return visible
        return scene.nodes.filter { it.type == NodeType.MESH && it.mesh != null && it.mesh.vertexCount > 0 }
    }

    private fun computeAllWorldMatrices(scene: StudioScene): Map<String, Mat4> {
        val nodeById = scene.nodes.associateBy { it.id }
        val cache = HashMap<String, Mat4>(scene.nodes.size)

        fun resolve(nodeId: String, visiting: MutableSet<String>): Mat4 {
            cache[nodeId]?.let { return it }
            val node = nodeById[nodeId] ?: return Mat4.identity()
            val local = transformToMat4(node.transform)
            val parentId = node.parentId
            val world = if (parentId != null && nodeById.containsKey(parentId) && visiting.add(nodeId)) {
                val parentMat = resolve(parentId, visiting)
                visiting.remove(nodeId)
                parentMat * local
            } else {
                local
            }
            cache[nodeId] = world
            return world
        }

        for (node in scene.nodes) {
            resolve(node.id, HashSet())
        }
        return cache
    }

    private fun transformToMat4(t: Transform): Mat4 {
        val q = Quat.fromEulerDegrees(t.rotationDeg.x, t.rotationDeg.y, t.rotationDeg.z)
        return Mat4.fromTRS(t.position, q, t.scale)
    }

    private fun computeNormalMatrix(world: Mat4): Mat4 = world.inverse().transpose()

    private fun readVec3(vertices: FloatArray, vertexIndex: Int): Vec3 {
        val base = vertexIndex * 3
        return Vec3(vertices[base], vertices[base + 1], vertices[base + 2])
    }

    private fun resolveObjIndex(raw: Int?, count: Int): Int {
        if (raw == null || raw == 0 || count <= 0) return -1
        val idx = if (raw > 0) raw - 1 else count + raw
        return if (idx in 0 until count) idx else -1
    }

    private fun packObjKey(v: Int, vt: Int, vn: Int): Long {
        val a = (v.toLong() and 0x1FFFFFL)
        val b = ((vt + 1).toLong() and 0x1FFFFFL)
        val c = ((vn + 1).toLong() and 0x1FFFFFL)
        return (a shl 42) or (b shl 21) or c
    }

    private fun appendObjFaceVertex(
        sb: StringBuilder,
        idx: Int,
        vOff: Int,
        vtOff: Int,
        vnOff: Int,
        hasUvs: Boolean,
        hasNormals: Boolean
    ) {
        sb.append(idx + vOff)
        when {
            hasUvs && hasNormals -> sb.append('/').append(idx + vtOff).append('/').append(idx + vnOff)
            hasUvs -> sb.append('/').append(idx + vtOff)
            hasNormals -> sb.append("//").append(idx + vnOff)
        }
    }

    private fun appendMtlEntry(sb: StringBuilder, matName: String, mat: MaterialData) {
        val r = mat.baseColor.getOrElse(0) { 0.8f }.coerceIn(0f, 1f)
        val g = mat.baseColor.getOrElse(1) { 0.8f }.coerceIn(0f, 1f)
        val b = mat.baseColor.getOrElse(2) { 0.8f }.coerceIn(0f, 1f)
        val er = (mat.emissiveColor.getOrElse(0) { 0f } * mat.emissiveStrength).coerceAtLeast(0f)
        val eg = (mat.emissiveColor.getOrElse(1) { 0f } * mat.emissiveStrength).coerceAtLeast(0f)
        val eb = (mat.emissiveColor.getOrElse(2) { 0f } * mat.emissiveStrength).coerceAtLeast(0f)
        val shininess = ((1f - mat.roughness.coerceIn(0f, 1f)) * 96f).coerceIn(1f, 1000f)

        sb.append("\nnewmtl ").append(matName).append('\n')
        sb.append("Ka ").append(fmt(r * 0.2f)).append(' ').append(fmt(g * 0.2f)).append(' ').append(fmt(b * 0.2f)).append('\n')
        sb.append("Kd ").append(fmt(r)).append(' ').append(fmt(g)).append(' ').append(fmt(b)).append('\n')
        sb.append("Ks ").append(fmt(mat.metallic)).append(' ').append(fmt(mat.metallic)).append(' ').append(fmt(mat.metallic)).append('\n')
        sb.append("Ke ").append(fmt(er)).append(' ').append(fmt(eg)).append(' ').append(fmt(eb)).append('\n')
        sb.append("Ns ").append(fmt(shininess)).append('\n')
        sb.append("d ").append(fmt(mat.opacity.coerceIn(0f, 1f))).append('\n')
        sb.append("Pr ").append(fmt(mat.roughness.coerceIn(0f, 1f))).append('\n')
        sb.append("Pm ").append(fmt(mat.metallic.coerceIn(0f, 1f))).append('\n')
        sb.append("illum 2\n")
    }

    private fun sanitizeObjIdentifier(raw: String): String =
        raw.trim().replace(Regex("[^A-Za-z0-9_.-]"), "_").ifBlank { "Object" }

    private fun isBinaryStl(bytes: ByteArray): Boolean {
        if (bytes.size < 84) return false
        val bb = ByteBuffer.wrap(bytes, 80, 4).order(ByteOrder.LITTLE_ENDIAN)
        val triCount = bb.int.toLong() and 0xFFFFFFFFL
        val expectedSize = 84L + triCount * 50L
        return expectedSize == bytes.size.toLong()
    }

    private fun importBinaryStl(bytes: ByteArray): MeshData {
        if (bytes.size < 84) {
            return MeshData(FloatArray(0), FloatArray(0), FloatArray(0), IntArray(0))
        }
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        bb.position(80)
        val rawTriCount = bb.int
        val maxPossible = (bytes.size - 84) / 50
        val triCount = min(max(0, rawTriCount), maxPossible)

        val vertices = FloatArray(triCount * 9)
        val normals = FloatArray(triCount * 9)
        val uvs = FloatArray(triCount * 6)
        val indices = IntArray(triCount * 3)

        for (t in 0 until triCount) {
            var nx = bb.float
            var ny = bb.float
            var nz = bb.float

            val v0x = bb.float; val v0y = bb.float; val v0z = bb.float
            val v1x = bb.float; val v1y = bb.float; val v1z = bb.float
            val v2x = bb.float; val v2y = bb.float; val v2z = bb.float
            bb.short

            val nLen = sqrt(nx * nx + ny * ny + nz * nz)
            if (nLen <= 1e-6f) {
                val calc = Vec3(v1x - v0x, v1y - v0y, v1z - v0z)
                    .cross(Vec3(v2x - v0x, v2y - v0y, v2z - v0z))
                    .normalized()
                nx = calc.x; ny = calc.y; nz = calc.z
            } else {
                nx /= nLen; ny /= nLen; nz /= nLen
            }

            val vBase = t * 9
            vertices[vBase] = v0x; vertices[vBase + 1] = v0y; vertices[vBase + 2] = v0z
            vertices[vBase + 3] = v1x; vertices[vBase + 4] = v1y; vertices[vBase + 5] = v1z
            vertices[vBase + 6] = v2x; vertices[vBase + 7] = v2y; vertices[vBase + 8] = v2z

            normals[vBase] = nx; normals[vBase + 1] = ny; normals[vBase + 2] = nz
            normals[vBase + 3] = nx; normals[vBase + 4] = ny; normals[vBase + 5] = nz
            normals[vBase + 6] = nx; normals[vBase + 7] = ny; normals[vBase + 8] = nz

            val iBase = t * 3
            indices[iBase] = iBase
            indices[iBase + 1] = iBase + 1
            indices[iBase + 2] = iBase + 2
        }

        return MeshData(vertices = vertices, normals = normals, uvs = uvs, indices = indices)
    }

    private fun importAsciiStl(bytes: ByteArray): MeshData {
        val text = String(bytes, Charsets.UTF_8)
        val verts = ArrayList<Float>(1024)
        val norms = ArrayList<Float>(1024)
        val triVerts = ArrayList<Vec3>(3)
        var currentNormal = Vec3.UP

        text.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            when {
                line.startsWith("facet normal", ignoreCase = true) -> {
                    val parts = line.split(Regex("\\s+"))
                    if (parts.size >= 5) {
                        currentNormal = Vec3(
                            parts[2].toFloatOrNull() ?: 0f,
                            parts[3].toFloatOrNull() ?: 1f,
                            parts[4].toFloatOrNull() ?: 0f
                        ).normalized()
                    }
                    triVerts.clear()
                }
                line.startsWith("vertex", ignoreCase = true) -> {
                    val parts = line.split(Regex("\\s+"))
                    if (parts.size >= 4) {
                        triVerts.add(
                            Vec3(
                                parts[1].toFloatOrNull() ?: 0f,
                                parts[2].toFloatOrNull() ?: 0f,
                                parts[3].toFloatOrNull() ?: 0f
                            )
                        )
                    }
                }
                line.startsWith("endfacet", ignoreCase = true) -> {
                    if (triVerts.size >= 3) {
                        val p0 = triVerts[0]
                        val p1 = triVerts[1]
                        val p2 = triVerts[2]
                        val n = if (currentNormal.lengthSquared() > 1e-6f) {
                            currentNormal
                        } else {
                            (p1 - p0).cross(p2 - p0).normalized()
                        }
                        for (p in listOf(p0, p1, p2)) {
                            verts.add(p.x); verts.add(p.y); verts.add(p.z)
                            norms.add(n.x); norms.add(n.y); norms.add(n.z)
                        }
                    }
                    triVerts.clear()
                }
            }
        }

        val vCount = verts.size / 3
        val indices = IntArray(vCount) { it }
        val uvs = FloatArray(vCount * 2)
        return MeshData(
            vertices = verts.toFloatArray(),
            normals = norms.toFloatArray(),
            uvs = uvs,
            indices = indices
        )
    }

    private fun buildGltfMaterial(
        mat: MaterialData,
        albedoTexIdx: Int? = null,
        metallicRoughnessTexIdx: Int? = null,
        normalTexIdx: Int? = null,
        aoTexIdx: Int? = null,
        emissiveTexIdx: Int? = null
    ): JSONObject {
        val r = mat.baseColor.getOrElse(0) { 0.8f }.coerceIn(0f, 1f)
        val g = mat.baseColor.getOrElse(1) { 0.8f }.coerceIn(0f, 1f)
        val b = mat.baseColor.getOrElse(2) { 0.8f }.coerceIn(0f, 1f)
        val a = (mat.baseColor.getOrElse(3) { 1.0f } * mat.opacity).coerceIn(0f, 1f)
        val er = (mat.emissiveColor.getOrElse(0) { 0f } * mat.emissiveStrength).coerceIn(0f, 1f)
        val eg = (mat.emissiveColor.getOrElse(1) { 0f } * mat.emissiveStrength).coerceIn(0f, 1f)
        val eb = (mat.emissiveColor.getOrElse(2) { 0f } * mat.emissiveStrength).coerceIn(0f, 1f)

        val resolvedAlphaMode = when {
            mat.alphaMode == MaterialAlphaMode.MASK -> "MASK"
            mat.alphaMode == MaterialAlphaMode.BLEND || a < 0.999f -> "BLEND"
            else -> "OPAQUE"
        }

        return JSONObject().apply {
            put("name", mat.name)
            put("doubleSided", mat.doubleSided)
            put("alphaMode", resolvedAlphaMode)
            if (resolvedAlphaMode == "MASK") {
                put("alphaCutoff", mat.alphaCutoff.coerceIn(0f, 1f).toDouble())
            }
            put("pbrMetallicRoughness", JSONObject().apply {
                put("baseColorFactor", JSONArray().apply {
                    put(r.toDouble()); put(g.toDouble()); put(b.toDouble()); put(a.toDouble())
                })
                if (albedoTexIdx != null) {
                    put("baseColorTexture", JSONObject().put("index", albedoTexIdx))
                }
                put("metallicFactor", if (metallicRoughnessTexIdx != null && !mat.metallicTextureUri.isNullOrBlank()) 1.0 else mat.metallic.coerceIn(0f, 1f).toDouble())
                put("roughnessFactor", if (metallicRoughnessTexIdx != null && !mat.roughnessTextureUri.isNullOrBlank()) 1.0 else mat.roughness.coerceIn(0f, 1f).toDouble())
                if (metallicRoughnessTexIdx != null) {
                    put("metallicRoughnessTexture", JSONObject().put("index", metallicRoughnessTexIdx))
                }
            })
            if (normalTexIdx != null) {
                put("normalTexture", JSONObject().apply {
                    put("index", normalTexIdx)
                    put("scale", mat.normalScale.coerceIn(0f, 4f).toDouble())
                })
            }
            if (aoTexIdx != null) {
                put("occlusionTexture", JSONObject().apply {
                    put("index", aoTexIdx)
                    put("strength", mat.aoStrength.coerceIn(0f, 1f).toDouble())
                })
            }
            if (emissiveTexIdx != null) {
                put("emissiveTexture", JSONObject().put("index", emissiveTexIdx))
                val f = mat.emissiveStrength.coerceIn(0.05f, 1f).toDouble()
                put("emissiveFactor", JSONArray().apply {
                    put(if (er > 0f) er.toDouble() else f)
                    put(if (eg > 0f) eg.toDouble() else f)
                    put(if (eb > 0f) eb.toDouble() else f)
                })
            } else if (er > 0f || eg > 0f || eb > 0f) {
                put("emissiveFactor", JSONArray().apply {
                    put(er.toDouble()); put(eg.toDouble()); put(eb.toDouble())
                })
            }
            if (mat.unshaded) {
                put("extensions", JSONObject().put("KHR_materials_unlit", JSONObject()))
            }
        }
    }

    private fun computeVec3MinMax(data: FloatArray): Pair<FloatArray, FloatArray> {
        if (data.size < 3) {
            return floatArrayOf(0f, 0f, 0f) to floatArrayOf(0f, 0f, 0f)
        }
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY
        var i = 0
        while (i + 2 < data.size) {
            val x = data[i]; val y = data[i + 1]; val z = data[i + 2]
            if (x < minX) minX = x; if (x > maxX) maxX = x
            if (y < minY) minY = y; if (y > maxY) maxY = y
            if (z < minZ) minZ = z; if (z > maxZ) maxZ = z
            i += 3
        }
        return floatArrayOf(minX, minY, minZ) to floatArrayOf(maxX, maxY, maxZ)
    }

    private fun floatsToLittleEndianBytes(values: FloatArray): ByteArray {
        val buf = ByteBuffer.allocate(values.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (v in values) {
            buf.putFloat(if (v.isFinite()) v else 0f)
        }
        return buf.array()
    }

    private fun intsToLittleEndianBytes(values: IntArray): ByteArray {
        val buf = ByteBuffer.allocate(values.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (v in values) {
            buf.putInt(v)
        }
        return buf.array()
    }

    private fun extractNormalizedRotation3x3(world: Mat4): FloatArray {
        val m = world.m
        val c0 = Vec3(m[0], m[1], m[2]).normalized().let { if (it.lengthSquared() > 1e-8f) it else Vec3.UNIT_X }
        val c1 = Vec3(m[4], m[5], m[6]).normalized().let { if (it.lengthSquared() > 1e-8f) it else Vec3.UNIT_Y }
        val c2 = Vec3(m[8], m[9], m[10]).normalized().let { if (it.lengthSquared() > 1e-8f) it else Vec3.UNIT_Z }

        return floatArrayOf(
            c0.x, c1.x, c2.x,
            c0.y, c1.y, c2.y,
            c0.z, c1.z, c2.z
        )
    }

    private fun appendRbxCFrame(
        sb: StringBuilder,
        indent: String,
        propName: String,
        pos: Vec3,
        rot3x3: FloatArray
    ) {
        sb.append(indent).append("<CoordinateFrame name=\"").append(propName).append("\">\n")
        sb.append(indent).append("  <X>").append(fmt(pos.x)).append("</X>\n")
        sb.append(indent).append("  <Y>").append(fmt(pos.y)).append("</Y>\n")
        sb.append(indent).append("  <Z>").append(fmt(pos.z)).append("</Z>\n")
        sb.append(indent).append("  <R00>").append(fmt(rot3x3[0])).append("</R00>\n")
        sb.append(indent).append("  <R01>").append(fmt(rot3x3[1])).append("</R01>\n")
        sb.append(indent).append("  <R02>").append(fmt(rot3x3[2])).append("</R02>\n")
        sb.append(indent).append("  <R10>").append(fmt(rot3x3[3])).append("</R10>\n")
        sb.append(indent).append("  <R11>").append(fmt(rot3x3[4])).append("</R11>\n")
        sb.append(indent).append("  <R12>").append(fmt(rot3x3[5])).append("</R12>\n")
        sb.append(indent).append("  <R20>").append(fmt(rot3x3[6])).append("</R20>\n")
        sb.append(indent).append("  <R21>").append(fmt(rot3x3[7])).append("</R21>\n")
        sb.append(indent).append("  <R22>").append(fmt(rot3x3[8])).append("</R22>\n")
        sb.append(indent).append("</CoordinateFrame>\n")
    }

    private fun appendRbxKeyframeSequence(
        sb: StringBuilder,
        scene: StudioScene,
        clip: AnimationClip,
        nextRef: () -> String
    ) {
        val nodeById = scene.nodes.associateBy { it.id }
        val timeSet = sortedSetOf<Float>()
        for (track in clip.tracks) {
            for (kf in track.keyframes) {
                timeSet.add(kf.timeSec)
            }
        }
        if (timeSet.isEmpty()) timeSet.add(0f)

        sb.append("    <Item class=\"KeyframeSequence\" referent=\"").append(nextRef()).append("\">\n")
        sb.append("      <Properties>\n")
        sb.append("        <string name=\"Name\">").append(xmlEscape(clip.name)).append("</string>\n")
        sb.append("        <bool name=\"Loop\">").append(clip.loop).append("</bool>\n")
        sb.append("        <token name=\"Priority\">2</token>\n")
        sb.append("      </Properties>\n")

        for (timeSec in timeSet) {
            sb.append("      <Item class=\"Keyframe\" referent=\"").append(nextRef()).append("\">\n")
            sb.append("        <Properties>\n")
            sb.append("          <string name=\"Name\">Keyframe</string>\n")
            sb.append("          <float name=\"Time\">").append(fmt(timeSec)).append("</float>\n")
            sb.append("        </Properties>\n")

            val tracksByNode = clip.tracks.groupBy { it.nodeId }
            for ((nodeId, nodeTracks) in tracksByNode) {
                val nodeName = nodeById[nodeId]?.name ?: nodeId
                var pos = Vec3.ZERO
                var rotDeg = Vec3.ZERO
                var easing = EasingType.LINEAR

                for (track in nodeTracks) {
                    val kf = track.keyframes.minByOrNull { abs(it.timeSec - timeSec) } ?: continue
                    easing = kf.easing
                    when (track.property.lowercase()) {
                        "position", "translation" -> pos = kf.value
                        "rotation", "rotationdeg" -> rotDeg = kf.value
                    }
                }

                val rotMat = Quat.fromEulerDegrees(rotDeg.x, rotDeg.y, rotDeg.z).toMat4()
                val rot3x3 = extractNormalizedRotation3x3(rotMat)
                val (easingStyle, easingDir) = mapEasingToRobloxTokens(easing)

                sb.append("        <Item class=\"Pose\" referent=\"").append(nextRef()).append("\">\n")
                sb.append("          <Properties>\n")
                sb.append("            <string name=\"Name\">").append(xmlEscape(nodeName)).append("</string>\n")
                sb.append("            <float name=\"Weight\">1</float>\n")
                sb.append("            <token name=\"EasingStyle\">").append(easingStyle).append("</token>\n")
                sb.append("            <token name=\"EasingDirection\">").append(easingDir).append("</token>\n")
                appendRbxCFrame(sb, "            ", "CFrame", pos, rot3x3)
                sb.append("          </Properties>\n")
                sb.append("        </Item>\n")
            }

            sb.append("      </Item>\n")
        }

        sb.append("    </Item>\n")
    }

    private fun mapMaterialToRobloxEnum(mat: MaterialData): Int = when {
        mat.emissiveStrength > 0.25f -> 288
        mat.opacity < 0.85f -> 1568
        mat.metallic >= 0.55f -> 1088
        mat.roughness <= 0.35f -> 272
        else -> 256
    }

    private fun mapEasingToRobloxTokens(easing: EasingType): Pair<Int, Int> = when (easing) {
        EasingType.LINEAR -> 0 to 0
        EasingType.STEP -> 1 to 0
        EasingType.EASE_IN -> 4 to 0
        EasingType.EASE_OUT -> 4 to 1
        EasingType.EASE_IN_OUT -> 4 to 2
    }

    private fun xmlEscape(text: String): String = buildString(text.length) {
        for (ch in text) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    private fun fmt(v: Float): String {
        val safe = if (v.isFinite()) v else 0f
        return String.format(Locale.US, "%.6f", safe).trimEnd('0').trimEnd('.')
            .ifEmpty { "0" }
    }

    private fun ensureParentDir(file: File) {
        val parent = file.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
    }
}
