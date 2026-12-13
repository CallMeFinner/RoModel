package com.logosforgestudios.romodel.engine.io

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.scene.MeshData
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.InputStreamReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

data class ImportedMesh(
    val name: String,
    val mesh: MeshData,
    val position: Vec3 = Vec3.ZERO,
    val scale: Vec3 = Vec3(1f, 1f, 1f),
    val baseColor: FloatArray = floatArrayOf(0.78f, 0.80f, 0.84f, 1f),
    val opacity: Float = 1f,
    val doubleSided: Boolean = false
)

object ModelImporter {

    fun importFromUri(context: Context, uri: Uri): List<ImportedMesh> {
        val fileName = resolveFileName(context, uri)
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val baseName = fileName.substringBeforeLast('.').ifBlank { "ImportedModel" }
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to read selected file")

        return importBytes(bytes, ext, baseName)
    }

    fun importBytes(bytes: ByteArray, extension: String, defaultName: String = "Imported"): List<ImportedMesh> {
        return when (extension.lowercase()) {
            "obj" -> parseObj(bytes, defaultName)
            "stl" -> listOf(parseStl(bytes, defaultName))
            "glb" -> parseGlb(bytes, defaultName)
            "rbxm", "rbxmx" -> parseRobloxXml(bytes, defaultName)
            else -> detectAndParse(bytes, defaultName)
        }.filter { it.mesh.vertexCount > 0 && it.mesh.triangleCount > 0 }
    }

    private fun detectAndParse(bytes: ByteArray, defaultName: String): List<ImportedMesh> {
        if (bytes.size >= 4) {
            val magic = ByteBuffer.wrap(bytes, 0, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (magic == 0x46546C67) return parseGlb(bytes, defaultName) // "glTF"
        }
        val head = String(bytes, 0, minOf(bytes.size, 256), Charsets.UTF_8).trimStart()
        return when {
            head.startsWith("<roblox") -> parseRobloxXml(bytes, defaultName)
            head.startsWith("solid ") -> listOf(parseStl(bytes, defaultName))
            head.contains("\nv ") || head.startsWith("v ") || head.startsWith("#") -> parseObj(bytes, defaultName)
            else -> listOf(parseStl(bytes, defaultName))
        }
    }

    // =========================================================================
    // OBJ Importer (multi-object, negative indices, n-gon fan triangulation)
    // =========================================================================

    fun parseObj(bytes: ByteArray, defaultName: String): List<ImportedMesh> {
        val positions = ArrayList<Float>()
        val uvs = ArrayList<Float>()
        val normals = ArrayList<Float>()

        val results = ArrayList<ImportedMesh>()
        var currentName = defaultName
        var outVerts = ArrayList<Float>()
        var outNorms = ArrayList<Float>()
        var outUvs = ArrayList<Float>()
        var outInds = ArrayList<Int>()
        var vertMap = HashMap<String, Int>()
        var hasNormals = false

        fun flushCurrent() {
            if (outInds.isEmpty()) return
            val mesh = MeshData(
                vertices = outVerts.toFloatArray(),
                normals = outNorms.toFloatArray(),
                uvs = outUvs.toFloatArray(),
                indices = outInds.toIntArray()
            ).let { if (hasNormals) it else it.recomputeNormals() }
            results.add(ImportedMesh(name = currentName, mesh = mesh))
            outVerts = ArrayList()
            outNorms = ArrayList()
            outUvs = ArrayList()
            outInds = ArrayList()
            vertMap = HashMap()
            hasNormals = false
        }

        fun resolveIndex(raw: Int, count: Int): Int = if (raw < 0) count + raw else raw - 1

        BufferedReader(InputStreamReader(ByteArrayInputStream(bytes), Charsets.UTF_8)).use { reader ->
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                val trimmed = line!!.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
                val parts = trimmed.split(Regex("\\s+"))
                when (parts[0]) {
                    "o", "g" -> {
                        if (outInds.isNotEmpty()) flushCurrent()
                        currentName = parts.drop(1).joinToString(" ").ifBlank { defaultName }
                    }
                    "v" -> if (parts.size >= 4) {
                        positions.add(parts[1].toFloatOrNull() ?: 0f)
                        positions.add(parts[2].toFloatOrNull() ?: 0f)
                        positions.add(parts[3].toFloatOrNull() ?: 0f)
                    }
                    "vt" -> if (parts.size >= 3) {
                        uvs.add(parts[1].toFloatOrNull() ?: 0f)
                        uvs.add(parts[2].toFloatOrNull() ?: 0f)
                    }
                    "vn" -> if (parts.size >= 4) {
                        normals.add(parts[1].toFloatOrNull() ?: 0f)
                        normals.add(parts[2].toFloatOrNull() ?: 0f)
                        normals.add(parts[3].toFloatOrNull() ?: 0f)
                    }
                    "f" -> if (parts.size >= 4) {
                        val posCount = positions.size / 3
                        val uvCount = uvs.size / 2
                        val normCount = normals.size / 3
                        val faceIndices = IntArray(parts.size - 1)

                        for (k in 1 until parts.size) {
                            val token = parts[k]
                            val existing = vertMap[token]
                            if (existing != null) {
                                faceIndices[k - 1] = existing
                                continue
                            }
                            val comps = token.split("/")
                            val vi = resolveIndex(comps[0].toIntOrNull() ?: 1, posCount)
                            val ti = comps.getOrNull(1)?.takeIf { it.isNotEmpty() }?.toIntOrNull()
                                ?.let { resolveIndex(it, uvCount) } ?: -1
                            val ni = comps.getOrNull(2)?.takeIf { it.isNotEmpty() }?.toIntOrNull()
                                ?.let { resolveIndex(it, normCount) } ?: -1

                            val newIdx = outVerts.size / 3
                            val vp = vi * 3
                            if (vp in 0 until positions.size - 2) {
                                outVerts.add(positions[vp])
                                outVerts.add(positions[vp + 1])
                                outVerts.add(positions[vp + 2])
                            } else {
                                outVerts.add(0f); outVerts.add(0f); outVerts.add(0f)
                            }

                            val np = ni * 3
                            if (ni >= 0 && np in 0 until normals.size - 2) {
                                hasNormals = true
                                outNorms.add(normals[np])
                                outNorms.add(normals[np + 1])
                                outNorms.add(normals[np + 2])
                            } else {
                                outNorms.add(0f); outNorms.add(1f); outNorms.add(0f)
                            }

                            val tp = ti * 2
                            if (ti >= 0 && tp in 0 until uvs.size - 1) {
                                outUvs.add(uvs[tp])
                                outUvs.add(uvs[tp + 1])
                            } else {
                                outUvs.add(0f); outUvs.add(0f)
                            }

                            vertMap[token] = newIdx
                            faceIndices[k - 1] = newIdx
                        }

                        // Fan triangulate quads / n-gons
                        for (i in 1 until faceIndices.size - 1) {
                            outInds.add(faceIndices[0])
                            outInds.add(faceIndices[i])
                            outInds.add(faceIndices[i + 1])
                        }
                    }
                }
            }
        }
        flushCurrent()
        return results
    }

    // =========================================================================
    // STL Importer (Auto-detects Binary vs ASCII)
    // =========================================================================

    fun parseStl(bytes: ByteArray, defaultName: String): ImportedMesh {
        val isBinary = if (bytes.size >= 84) {
            val triCount = ByteBuffer.wrap(bytes, 80, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
            bytes.size.toLong() == 84L + triCount * 50L
        } else false

        return if (isBinary) parseBinaryStl(bytes, defaultName) else parseAsciiStl(bytes, defaultName)
    }

    private fun parseBinaryStl(bytes: ByteArray, name: String): ImportedMesh {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        buf.position(80)
        val triCount = buf.int.coerceAtLeast(0)
        val verts = FloatArray(triCount * 9)
        val norms = FloatArray(triCount * 9)
        val uvs = FloatArray(triCount * 6)
        val inds = IntArray(triCount * 3) { it }

        for (t in 0 until triCount) {
            val nx = buf.float; val ny = buf.float; val nz = buf.float
            val base = t * 9
            for (v in 0 until 3) {
                val p = base + v * 3
                verts[p] = buf.float
                verts[p + 1] = buf.float
                verts[p + 2] = buf.float
                norms[p] = nx
                norms[p + 1] = ny
                norms[p + 2] = nz
            }
            buf.short // attribute byte count
        }

        val mesh = MeshData(verts, norms, uvs, inds).recomputeNormals()
        return ImportedMesh(name = name, mesh = mesh)
    }

    private fun parseAsciiStl(bytes: ByteArray, name: String): ImportedMesh {
        val verts = ArrayList<Float>()
        val norms = ArrayList<Float>()
        val uvs = ArrayList<Float>()
        val inds = ArrayList<Int>()
        var nx = 0f; var ny = 1f; var nz = 0f

        BufferedReader(InputStreamReader(ByteArrayInputStream(bytes), Charsets.UTF_8)).use { reader ->
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                val parts = line!!.trim().split(Regex("\\s+"))
                if (parts.size >= 5 && parts[0] == "facet" && parts[1] == "normal") {
                    nx = parts[2].toFloatOrNull() ?: 0f
                    ny = parts[3].toFloatOrNull() ?: 1f
                    nz = parts[4].toFloatOrNull() ?: 0f
                } else if (parts.size >= 4 && parts[0] == "vertex") {
                    val idx = verts.size / 3
                    verts.add(parts[1].toFloatOrNull() ?: 0f)
                    verts.add(parts[2].toFloatOrNull() ?: 0f)
                    verts.add(parts[3].toFloatOrNull() ?: 0f)
                    norms.add(nx); norms.add(ny); norms.add(nz)
                    uvs.add(0f); uvs.add(0f)
                    inds.add(idx)
                }
            }
        }
        val mesh = MeshData(
            verts.toFloatArray(),
            norms.toFloatArray(),
            uvs.toFloatArray(),
            inds.toIntArray()
        ).recomputeNormals()
        return ImportedMesh(name = name, mesh = mesh)
    }

    // =========================================================================
    // GLB (glTF 2.0 Binary) Importer
    // =========================================================================

    fun parseGlb(bytes: ByteArray, defaultName: String): List<ImportedMesh> {
        if (bytes.size < 20) error("Invalid GLB file")
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = buf.int
        if (magic != 0x46546C67) error("Not a valid GLB header")
        buf.int // version
        val totalLen = buf.int.coerceAtMost(bytes.size)

        var jsonText: String? = null
        var binData: ByteArray? = null

        while (buf.position() + 8 <= totalLen) {
            val chunkLen = buf.int
            val chunkType = buf.int
            if (chunkLen < 0 || buf.position() + chunkLen > totalLen) break
            val chunkBytes = ByteArray(chunkLen)
            buf.get(chunkBytes)
            when (chunkType) {
                0x4E4F534A -> jsonText = String(chunkBytes, Charsets.UTF_8) // JSON
                0x004E4942 -> binData = chunkBytes                           // BIN
            }
        }

        val root = JSONObject(jsonText ?: error("Missing GLB JSON chunk"))
        val bin = binData ?: ByteArray(0)
        val bufferViews = root.optJSONArray("bufferViews") ?: return emptyList()
        val accessors = root.optJSONArray("accessors") ?: return emptyList()
        val meshes = root.optJSONArray("meshes") ?: return emptyList()
        val materials = root.optJSONArray("materials")

        fun readFloatAccessor(accIdx: Int, components: Int): FloatArray {
            val acc = accessors.getJSONObject(accIdx)
            val bv = bufferViews.getJSONObject(acc.getInt("bufferView"))
            val count = acc.getInt("count")
            val baseOffset = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
            val stride = bv.optInt("byteStride", components * 4).coerceAtLeast(components * 4)
            val out = FloatArray(count * components)
            val bb = ByteBuffer.wrap(bin).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until count) {
                val pos = baseOffset + i * stride
                for (c in 0 until components) {
                    out[i * components + c] = if (pos + c * 4 + 4 <= bin.size) bb.getFloat(pos + c * 4) else 0f
                }
            }
            return out
        }

        fun readIndexAccessor(accIdx: Int): IntArray {
            val acc = accessors.getJSONObject(accIdx)
            val bv = bufferViews.getJSONObject(acc.getInt("bufferView"))
            val count = acc.getInt("count")
            val compType = acc.getInt("componentType")
            val elemBytes = when (compType) {
                5121 -> 1 // UNSIGNED_BYTE
                5123 -> 2 // UNSIGNED_SHORT
                else -> 4 // UNSIGNED_INT
            }
            val baseOffset = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
            val stride = bv.optInt("byteStride", elemBytes).coerceAtLeast(elemBytes)
            val out = IntArray(count)
            val bb = ByteBuffer.wrap(bin).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until count) {
                val pos = baseOffset + i * stride
                out[i] = when (compType) {
                    5121 -> bb.get(pos).toInt() and 0xFF
                    5123 -> bb.getShort(pos).toInt() and 0xFFFF
                    else -> bb.getInt(pos)
                }
            }
            return out
        }

        val results = ArrayList<ImportedMesh>()
        for (m in 0 until meshes.length()) {
            val meshObj = meshes.getJSONObject(m)
            val meshName = meshObj.optString("name").ifBlank { "${defaultName}_$m" }
            val primitives = meshObj.optJSONArray("primitives") ?: continue

            for (p in 0 until primitives.length()) {
                val prim = primitives.getJSONObject(p)
                val attrs = prim.optJSONObject("attributes") ?: continue
                if (!attrs.has("POSITION")) continue

                val verts = readFloatAccessor(attrs.getInt("POSITION"), 3)
                val vCount = verts.size / 3
                val hasNorm = attrs.has("NORMAL")
                val norms = if (hasNorm) readFloatAccessor(attrs.getInt("NORMAL"), 3) else FloatArray(vCount * 3)
                val uvs = if (attrs.has("TEXCOORD_0")) readFloatAccessor(attrs.getInt("TEXCOORD_0"), 2) else FloatArray(vCount * 2)
                val inds = if (prim.has("indices")) readIndexAccessor(prim.getInt("indices")) else IntArray(vCount) { it }

                var baseColor = floatArrayOf(0.78f, 0.80f, 0.84f, 1f)
                var doubleSided = false
                if (prim.has("material") && materials != null) {
                    val mat = materials.optJSONObject(prim.getInt("material"))
                    if (mat != null) {
                        doubleSided = mat.optBoolean("doubleSided", false)
                        val pbr = mat.optJSONObject("pbrMetallicRoughness")
                        val cf = pbr?.optJSONArray("baseColorFactor")
                        if (cf != null && cf.length() >= 3) {
                            baseColor = floatArrayOf(
                                cf.optDouble(0, 0.78).toFloat(),
                                cf.optDouble(1, 0.80).toFloat(),
                                cf.optDouble(2, 0.84).toFloat(),
                                cf.optDouble(3, 1.0).toFloat()
                            )
                        }
                    }
                }

                val mesh = MeshData(verts, norms, uvs, inds).let { if (hasNorm) it else it.recomputeNormals() }
                val primName = if (primitives.length() > 1) "${meshName}_$p" else meshName
                results.add(
                    ImportedMesh(
                        name = primName,
                        mesh = mesh,
                        baseColor = baseColor,
                        opacity = baseColor[3],
                        doubleSided = doubleSided
                    )
                )
            }
        }
        return results
    }

    // =========================================================================
    // Roblox XML (.rbxmx / .rbxm) Importer (MeshPart v2.00 + Part boxes)
    // =========================================================================

    fun parseRobloxXml(bytes: ByteArray, defaultName: String): List<ImportedMesh> {
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

        val results = ArrayList<ImportedMesh>()
        var currentClass: String? = null
        var inProperties = false
        var name = defaultName
        var meshDataB64: String? = null
        var sizeX = 2f; var sizeY = 2f; var sizeZ = 2f
        var posX = 0f; var posY = 0f; var posZ = 0f
        var r = 0.78f; var g = 0.80f; var b = 0.84f
        var transparency = 0f
        var doubleSided = false
        var currentPropName: String? = null
        var currentVectorTarget: String? = null

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name
                    when (tag) {
                        "Item" -> {
                            val cls = parser.getAttributeValue(null, "class")
                            if (cls == "MeshPart" || cls == "Part") {
                                currentClass = cls
                                name = "${defaultName}_${results.size + 1}"
                                meshDataB64 = null
                                sizeX = 2f; sizeY = 2f; sizeZ = 2f
                                posX = 0f; posY = 0f; posZ = 0f
                                r = 0.78f; g = 0.80f; b = 0.84f
                                transparency = 0f
                                doubleSided = false
                            }
                        }
                        "Properties" -> if (currentClass != null) inProperties = true
                        "Vector3", "CoordinateFrame" -> if (inProperties) {
                            currentVectorTarget = parser.getAttributeValue(null, "name")
                        }
                        else -> if (inProperties) {
                            currentPropName = parser.getAttributeValue(null, "name")
                            val text = runCatching { parser.nextText().trim() }.getOrNull() ?: ""
                            when {
                                currentVectorTarget == "size" && tag == "X" -> sizeX = text.toFloatOrNull() ?: sizeX
                                currentVectorTarget == "size" && tag == "Y" -> sizeY = text.toFloatOrNull() ?: sizeY
                                currentVectorTarget == "size" && tag == "Z" -> sizeZ = text.toFloatOrNull() ?: sizeZ
                                currentVectorTarget == "CFrame" && tag == "X" -> posX = text.toFloatOrNull() ?: posX
                                currentVectorTarget == "CFrame" && tag == "Y" -> posY = text.toFloatOrNull() ?: posY
                                currentVectorTarget == "CFrame" && tag == "Z" -> posZ = text.toFloatOrNull() ?: posZ
                                currentPropName == "Name" -> if (text.isNotEmpty()) name = text
                                currentPropName == "MeshData" -> meshDataB64 = text
                                currentPropName == "Transparency" -> transparency = text.toFloatOrNull() ?: 0f
                                currentPropName == "DoubleSided" -> doubleSided = text.equals("true", ignoreCase = true)
                                currentPropName == "Color3uint8" -> {
                                    val c = text.toLongOrNull() ?: 0xFFC7CCD6L
                                    r = ((c shr 16) and 0xFFL) / 255f
                                    g = ((c shr 8) and 0xFFL) / 255f
                                    b = (c and 0xFFL) / 255f
                                }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "Vector3", "CoordinateFrame" -> currentVectorTarget = null
                        "Properties" -> if (inProperties && currentClass != null) {
                            inProperties = false
                            val mesh = meshDataB64?.let { decodeRobloxMeshV2(it) }
                                ?: createBoxMesh(
                                    abs(sizeX).coerceAtLeast(0.05f),
                                    abs(sizeY).coerceAtLeast(0.05f),
                                    abs(sizeZ).coerceAtLeast(0.05f)
                                )
                            results.add(
                                ImportedMesh(
                                    name = name,
                                    mesh = mesh,
                                    position = Vec3(posX, posY, posZ),
                                    baseColor = floatArrayOf(r, g, b, 1f - transparency.coerceIn(0f, 1f)),
                                    opacity = (1f - transparency).coerceIn(0f, 1f),
                                    doubleSided = doubleSided
                                )
                            )
                            currentClass = null
                        }
                    }
                }
            }
            event = parser.next()
        }
        return results
    }

    private fun decodeRobloxMeshV2(base64: String): MeshData? {
        val raw = runCatching { Base64.decode(base64, Base64.DEFAULT) }.getOrNull() ?: return null
        val header = "version 2.00\n".toByteArray(Charsets.US_ASCII)
        if (raw.size < header.size + 16) return null
        val buf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
        buf.position(header.size)
        val sizeofVert = buf.int
        val sizeofFace = buf.int
        val vCount = buf.int
        val fCount = buf.int
        if (sizeofVert < 32 || sizeofFace < 12 || vCount <= 0 || fCount <= 0) return null

        val verts = FloatArray(vCount * 3)
        val norms = FloatArray(vCount * 3)
        val uvs = FloatArray(vCount * 2)
        val extraVertBytes = sizeofVert - 32

        for (v in 0 until vCount) {
            val p = v * 3
            verts[p] = buf.float; verts[p + 1] = buf.float; verts[p + 2] = buf.float
            norms[p] = buf.float; norms[p + 1] = buf.float; norms[p + 2] = buf.float
            val u = v * 2
            uvs[u] = buf.float
            uvs[u + 1] = 1f - buf.float
            if (extraVertBytes > 0) buf.position(buf.position() + extraVertBytes)
        }

        val inds = IntArray(fCount * 3)
        val extraFaceBytes = sizeofFace - 12
        for (f in 0 until fCount) {
            val base = f * 3
            inds[base] = buf.int
            inds[base + 1] = buf.int
            inds[base + 2] = buf.int
            if (extraFaceBytes > 0) buf.position(buf.position() + extraFaceBytes)
        }

        return MeshData(verts, norms, uvs, inds)
    }

    private fun createBoxMesh(sx: Float, sy: Float, sz: Float): MeshData {
        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
        val verts = floatArrayOf(
            -hx,-hy, hz,  hx,-hy, hz,  hx, hy, hz, -hx, hy, hz,
             hx,-hy,-hz, -hx,-hy,-hz, -hx, hy,-hz,  hx, hy,-hz,
            -hx, hy, hz,  hx, hy, hz,  hx, hy,-hz, -hx, hy,-hz,
            -hx,-hy,-hz,  hx,-hy,-hz,  hx,-hy, hz, -hx,-hy, hz,
             hx,-hy, hz,  hx,-hy,-hz,  hx, hy,-hz,  hx, hy, hz,
            -hx,-hy,-hz, -hx,-hy, hz, -hx, hy, hz, -hx, hy,-hz
        )
        val uvs = FloatArray(48) { i ->
            when ((i / 2) % 4) {
                0 -> if (i % 2 == 0) 0f else 0f
                1 -> if (i % 2 == 0) 1f else 0f
                2 -> if (i % 2 == 0) 1f else 1f
                else -> if (i % 2 == 0) 0f else 1f
            }
        }
        val inds = intArrayOf(
            0,1,2, 0,2,3,   4,5,6, 4,6,7,   8,9,10, 8,10,11,
            12,13,14, 12,14,15,  16,17,18, 16,18,19,  20,21,22, 20,22,23
        )
        return MeshData(verts, FloatArray(verts.size), uvs, inds).recomputeNormals()
    }

    private fun resolveFileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) return c.getString(0) ?: "model"
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "model"
    }
}
