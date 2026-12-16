package com.logosforgestudios.romodel.engine.io

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.scene.MaterialAlphaMode
import com.logosforgestudios.romodel.engine.scene.MeshData
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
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
    val doubleSided: Boolean = false,
    val alphaMode: MaterialAlphaMode = MaterialAlphaMode.OPAQUE,
    val alphaCutoff: Float = 0.5f
)

object ModelImporter {

    const val MAX_IMPORT_BYTES = 64 * 1024 * 1024
    const val MAX_VERTICES = 2_000_000
    const val MAX_TRIANGLES = 2_000_000
    const val MAX_INDICES = MAX_TRIANGLES * 3

    private val WHITESPACE_REGEX = Regex("\\s+")

    fun importFromUri(context: Context, uri: Uri): List<ImportedMesh> {
        val fileName = resolveFileName(context, uri)
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val baseName = fileName.substringBeforeLast('.').ifBlank { "ImportedModel" }
        val bytes = context.contentResolver.openInputStream(uri)?.use { readBoundedBytes(it, MAX_IMPORT_BYTES) }
            ?: error("Unable to read selected file")

        return importBytes(bytes, ext, baseName)
    }

    fun readBoundedBytes(input: InputStream, maxBytes: Int = MAX_IMPORT_BYTES): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                error("File exceeds maximum supported import size (${maxBytes / (1024 * 1024)} MB)")
            }
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    fun importBytes(bytes: ByteArray, extension: String, defaultName: String = "Imported"): List<ImportedMesh> {
        if (bytes.size > MAX_IMPORT_BYTES) {
            error("File exceeds maximum supported import size (${MAX_IMPORT_BYTES / (1024 * 1024)} MB)")
        }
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
            if (magic == 0x46546C67) return parseGlb(bytes, defaultName)
        }
        val head = String(bytes, 0, minOf(bytes.size, 512), Charsets.UTF_8).trimStart()
        return when {
            head.startsWith("<roblox") -> parseRobloxXml(bytes, defaultName)
            head.startsWith("solid") && head.contains("facet") -> listOf(parseStl(bytes, defaultName))
            head.contains("\nv ") || head.startsWith("v ") || head.startsWith("#") -> parseObj(bytes, defaultName)
            else -> listOf(parseStl(bytes, defaultName))
        }
    }

    private data class ObjVertKey(val vi: Int, val ti: Int, val ni: Int)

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
        var vertMap = HashMap<ObjVertKey, Int>()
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
                val trimmed = line!!.substringBefore('#').trim()
                if (trimmed.isEmpty()) continue
                val parts = trimmed.split(WHITESPACE_REGEX)
                when (parts[0]) {
                    "o", "g" -> {
                        if (outInds.isNotEmpty()) flushCurrent()
                        currentName = parts.drop(1).joinToString(" ").ifBlank { defaultName }
                    }
                    "v" -> if (parts.size >= 4) {
                        if (positions.size / 3 >= MAX_VERTICES) error("OBJ vertex count exceeds limit")
                        positions.add(safeFloat(parts[1]))
                        positions.add(safeFloat(parts[2]))
                        positions.add(safeFloat(parts[3]))
                    }
                    "vt" -> if (parts.size >= 3) {
                        uvs.add(safeFloat(parts[1]))
                        uvs.add(safeFloat(parts[2]))
                    }
                    "vn" -> if (parts.size >= 4) {
                        normals.add(safeFloat(parts[1]))
                        normals.add(safeFloat(parts[2]))
                        normals.add(safeFloat(parts[3]))
                    }
                    "f" -> if (parts.size >= 4) {
                        val posCount = positions.size / 3
                        val uvCount = uvs.size / 2
                        val normCount = normals.size / 3
                        val faceIndices = IntArray(parts.size - 1)

                        for (k in 1 until parts.size) {
                            val comps = parts[k].split("/")
                            val vi = resolveIndex(comps[0].toIntOrNull() ?: 1, posCount)
                            val ti = comps.getOrNull(1)?.takeIf { it.isNotEmpty() }?.toIntOrNull()
                                ?.let { resolveIndex(it, uvCount) } ?: -1
                            val ni = comps.getOrNull(2)?.takeIf { it.isNotEmpty() }?.toIntOrNull()
                                ?.let { resolveIndex(it, normCount) } ?: -1

                            val key = ObjVertKey(vi, ti, ni)
                            val existing = vertMap[key]
                            if (existing != null) {
                                faceIndices[k - 1] = existing
                                continue
                            }

                            val newIdx = outVerts.size / 3
                            if (newIdx >= MAX_VERTICES) error("OBJ output vertex count exceeds limit")
                            val vp = vi * 3
                            if (vi >= 0 && vp in 0 until positions.size - 2) {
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

                            vertMap[key] = newIdx
                            faceIndices[k - 1] = newIdx
                        }

                        for (i in 1 until faceIndices.size - 1) {
                            if (outInds.size + 3 > MAX_INDICES) error("OBJ triangle count exceeds limit")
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

    fun parseStl(bytes: ByteArray, defaultName: String): ImportedMesh {
        val head = String(bytes, 0, minOf(bytes.size, 512), Charsets.UTF_8).trimStart()
        val looksAscii = head.startsWith("solid") && head.contains("facet")
        if (!looksAscii && bytes.size >= 84) {
            val triCount = ByteBuffer.wrap(bytes, 80, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
            val expectedMin = 84L + triCount * 50L
            if (triCount in 1L..MAX_TRIANGLES.toLong() && expectedMin <= bytes.size.toLong()) {
                return parseBinaryStl(bytes, defaultName, triCount.toInt())
            }
        }
        return parseAsciiStl(bytes, defaultName)
    }

    private fun parseBinaryStl(bytes: ByteArray, name: String, triCount: Int): ImportedMesh {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        buf.position(84)
        val verts = FloatArray(triCount * 9)
        val norms = FloatArray(triCount * 9)
        val uvs = FloatArray(triCount * 6)
        val inds = IntArray(triCount * 3) { it }

        for (t in 0 until triCount) {
            val nx = finiteOrZero(buf.float)
            val ny = finiteOrZero(buf.float)
            val nz = finiteOrZero(buf.float)
            val base = t * 9
            for (v in 0 until 3) {
                val p = base + v * 3
                verts[p] = finiteOrZero(buf.float)
                verts[p + 1] = finiteOrZero(buf.float)
                verts[p + 2] = finiteOrZero(buf.float)
                norms[p] = nx
                norms[p + 1] = ny
                norms[p + 2] = nz
            }
            buf.short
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
                val parts = line!!.trim().split(WHITESPACE_REGEX)
                if (parts.size >= 5 && parts[0] == "facet" && parts[1] == "normal") {
                    nx = safeFloat(parts[2])
                    ny = safeFloat(parts[3], 1f)
                    nz = safeFloat(parts[4])
                } else if (parts.size >= 4 && parts[0] == "vertex") {
                    val idx = verts.size / 3
                    if (idx >= MAX_VERTICES) error("STL vertex count exceeds limit")
                    verts.add(safeFloat(parts[1]))
                    verts.add(safeFloat(parts[2]))
                    verts.add(safeFloat(parts[3]))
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

    fun parseGlb(bytes: ByteArray, defaultName: String): List<ImportedMesh> {
        if (bytes.size < 20) error("Invalid GLB file")
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = buf.int
        if (magic != 0x46546C67) error("Not a valid GLB header")
        buf.int
        val totalLen = (buf.int.toLong() and 0xFFFFFFFFL).coerceAtMost(bytes.size.toLong()).toInt()

        var jsonText: String? = null
        var binData: ByteArray? = null

        while (buf.position().toLong() + 8L <= totalLen.toLong()) {
            val chunkLen = buf.int.toLong() and 0xFFFFFFFFL
            val chunkType = buf.int
            if (chunkLen > totalLen.toLong() - buf.position().toLong()) break
            val chunkBytes = ByteArray(chunkLen.toInt())
            buf.get(chunkBytes)
            when (chunkType) {
                0x4E4F534A -> jsonText = String(chunkBytes, Charsets.UTF_8)
                0x004E4942 -> binData = chunkBytes
            }
        }

        val root = JSONObject(jsonText ?: error("Missing GLB JSON chunk"))
        val bin = binData ?: ByteArray(0)
        val bufferViews = root.optJSONArray("bufferViews") ?: return emptyList()
        val accessors = root.optJSONArray("accessors") ?: return emptyList()
        val meshes = root.optJSONArray("meshes") ?: return emptyList()
        val materials = root.optJSONArray("materials")

        fun readFloatAccessor(accIdx: Int, components: Int): FloatArray {
            if (accIdx !in 0 until accessors.length()) error("GLB accessor index out of bounds: $accIdx")
            val acc = accessors.getJSONObject(accIdx)
            val bvIdx = acc.optInt("bufferView", -1)
            if (bvIdx !in 0 until bufferViews.length()) error("GLB bufferView index out of bounds: $bvIdx")
            val bv = bufferViews.getJSONObject(bvIdx)
            val count = acc.optInt("count", 0)
            if (count !in 0..MAX_VERTICES) error("GLB vertex count out of bounds: $count")
            val bvOffset = bv.optLong("byteOffset", 0L)
            val accOffset = acc.optLong("byteOffset", 0L)
            if (bvOffset < 0L || accOffset < 0L) error("Negative GLB byteOffset")
            val baseOffset = bvOffset + accOffset
            val minStride = (components * 4).toLong()
            val stride = bv.optLong("byteStride", minStride).coerceAtLeast(minStride)
            val out = FloatArray(count * components)
            val bb = ByteBuffer.wrap(bin).order(ByteOrder.LITTLE_ENDIAN)
            val binSize = bin.size.toLong()
            for (i in 0 until count) {
                val pos = baseOffset + i.toLong() * stride
                if (pos < 0L || pos + minStride > binSize) error("GLB float accessor out of bounds")
                val pInt = pos.toInt()
                for (c in 0 until components) {
                    out[i * components + c] = finiteOrZero(bb.getFloat(pInt + c * 4))
                }
            }
            return out
        }

        fun readIndexAccessor(accIdx: Int, vertexCount: Int): IntArray {
            if (accIdx !in 0 until accessors.length()) error("GLB index accessor out of bounds: $accIdx")
            val acc = accessors.getJSONObject(accIdx)
            val bvIdx = acc.optInt("bufferView", -1)
            if (bvIdx !in 0 until bufferViews.length()) error("GLB bufferView index out of bounds: $bvIdx")
            val bv = bufferViews.getJSONObject(bvIdx)
            val count = acc.optInt("count", 0)
            if (count !in 0..MAX_INDICES) error("GLB index count out of bounds: $count")
            val compType = acc.optInt("componentType", 5123)
            val elemBytes = when (compType) {
                5121 -> 1L
                5123 -> 2L
                5125 -> 4L
                else -> error("Unsupported GLB index componentType: $compType")
            }
            val bvOffset = bv.optLong("byteOffset", 0L)
            val accOffset = acc.optLong("byteOffset", 0L)
            if (bvOffset < 0L || accOffset < 0L) error("Negative GLB index byteOffset")
            val baseOffset = bvOffset + accOffset
            val stride = bv.optLong("byteStride", elemBytes).coerceAtLeast(elemBytes)
            val out = IntArray(count)
            val bb = ByteBuffer.wrap(bin).order(ByteOrder.LITTLE_ENDIAN)
            val binSize = bin.size.toLong()
            for (i in 0 until count) {
                val pos = baseOffset + i.toLong() * stride
                if (pos < 0L || pos + elemBytes > binSize) error("GLB index accessor out of bounds")
                val pInt = pos.toInt()
                val idxVal = when (compType) {
                    5121 -> bb.get(pInt).toInt() and 0xFF
                    5123 -> bb.getShort(pInt).toInt() and 0xFFFF
                    else -> bb.getInt(pInt)
                }
                out[i] = if (vertexCount > 0) idxVal.coerceIn(0, vertexCount - 1) else 0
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
                val inds = if (prim.has("indices")) readIndexAccessor(prim.getInt("indices"), vCount) else IntArray(vCount) { it }

                var baseColor = floatArrayOf(0.78f, 0.80f, 0.84f, 1f)
                var doubleSided = false
                var importedOpacity = 1f
                var importedAlphaMode = MaterialAlphaMode.OPAQUE
                var importedAlphaCutoff = 0.5f
                if (prim.has("material") && materials != null) {
                    val mat = materials.optJSONObject(prim.getInt("material"))
                    if (mat != null) {
                        doubleSided = mat.optBoolean("doubleSided", false)
                        importedAlphaMode = when (mat.optString("alphaMode", "OPAQUE").uppercase()) {
                            "MASK" -> MaterialAlphaMode.MASK
                            "BLEND" -> MaterialAlphaMode.BLEND
                            else -> MaterialAlphaMode.OPAQUE
                        }
                        importedAlphaCutoff = mat.optDouble("alphaCutoff", 0.5).toFloat()
                            .let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0.5f }
                        val pbr = mat.optJSONObject("pbrMetallicRoughness")
                        val cf = pbr?.optJSONArray("baseColorFactor")
                        if (cf != null && cf.length() >= 3) {
                            baseColor = floatArrayOf(
                                finiteOrZero(cf.optDouble(0, 0.78).toFloat()),
                                finiteOrZero(cf.optDouble(1, 0.80).toFloat()),
                                finiteOrZero(cf.optDouble(2, 0.84).toFloat()),
                                1f
                            )
                            importedOpacity = if (importedAlphaMode == MaterialAlphaMode.OPAQUE) {
                                1f
                            } else {
                                finiteOrZero(cf.optDouble(3, 1.0).toFloat()).coerceIn(0f, 1f)
                            }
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
                        opacity = importedOpacity,
                        doubleSided = doubleSided,
                        alphaMode = importedAlphaMode,
                        alphaCutoff = importedAlphaCutoff
                    )
                )
            }
        }
        return results
    }

    private class RobloxItemState(
        val cls: String,
        var name: String,
        var meshDataB64: String? = null,
        var sizeX: Float = 2f,
        var sizeY: Float = 2f,
        var sizeZ: Float = 2f,
        var posX: Float = 0f,
        var posY: Float = 0f,
        var posZ: Float = 0f,
        var r: Float = 0.78f,
        var g: Float = 0.80f,
        var b: Float = 0.84f,
        var transparency: Float = 0f,
        var doubleSided: Boolean = false,
        var inProperties: Boolean = false,
        var currentVectorTarget: String? = null
    )

    fun parseRobloxXml(bytes: ByteArray, defaultName: String): List<ImportedMesh> {
        if (bytes.size >= 8) {
            val magic = String(bytes, 0, 8, Charsets.US_ASCII)
            if (magic == "<roblox!") {
                error("Binary .rbxm format is not supported yet; export as XML .rbxmx or .glb")
            }
        }

        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

        val results = ArrayList<ImportedMesh>()
        val itemStack = ArrayDeque<RobloxItemState?>()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name
                    when (tag) {
                        "Item" -> {
                            val cls = parser.getAttributeValue(null, "class")
                            if (cls == "MeshPart" || cls == "Part") {
                                itemStack.addLast(
                                    RobloxItemState(
                                        cls = cls,
                                        name = "${defaultName}_${results.size + 1}"
                                    )
                                )
                            } else {
                                itemStack.addLast(null)
                            }
                        }
                        "Properties" -> {
                            itemStack.lastOrNull()?.let { it.inProperties = true }
                        }
                        "Vector3", "CoordinateFrame" -> {
                            val top = itemStack.lastOrNull()
                            if (top != null && top.inProperties) {
                                top.currentVectorTarget = parser.getAttributeValue(null, "name")
                            }
                        }
                        else -> {
                            val top = itemStack.lastOrNull()
                            if (top != null && top.inProperties) {
                                val propName = parser.getAttributeValue(null, "name")
                                val text = runCatching { parser.nextText().trim() }.getOrNull() ?: ""
                                when {
                                    top.currentVectorTarget == "size" && tag == "X" -> top.sizeX = safeFloat(text, top.sizeX)
                                    top.currentVectorTarget == "size" && tag == "Y" -> top.sizeY = safeFloat(text, top.sizeY)
                                    top.currentVectorTarget == "size" && tag == "Z" -> top.sizeZ = safeFloat(text, top.sizeZ)
                                    top.currentVectorTarget == "CFrame" && tag == "X" -> top.posX = safeFloat(text, top.posX)
                                    top.currentVectorTarget == "CFrame" && tag == "Y" -> top.posY = safeFloat(text, top.posY)
                                    top.currentVectorTarget == "CFrame" && tag == "Z" -> top.posZ = safeFloat(text, top.posZ)
                                    propName == "Name" -> if (text.isNotEmpty()) top.name = text
                                    propName == "MeshData" -> top.meshDataB64 = text
                                    propName == "Transparency" -> top.transparency = safeFloat(text, 0f)
                                    propName == "DoubleSided" -> top.doubleSided = text.equals("true", ignoreCase = true)
                                    propName == "Color3uint8" -> {
                                        val c = text.toLongOrNull() ?: 0xFFC7CCD6L
                                        top.r = ((c shr 16) and 0xFFL) / 255f
                                        top.g = ((c shr 8) and 0xFFL) / 255f
                                        top.b = (c and 0xFFL) / 255f
                                    }
                                }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "Vector3", "CoordinateFrame" -> {
                            itemStack.lastOrNull()?.currentVectorTarget = null
                        }
                        "Properties" -> {
                            val top = itemStack.lastOrNull()
                            if (top != null && top.inProperties) {
                                top.inProperties = false
                                val mesh = top.meshDataB64?.let { decodeRobloxMeshV2(it) }
                                    ?: createBoxMesh(
                                        abs(top.sizeX).coerceAtLeast(0.05f),
                                        abs(top.sizeY).coerceAtLeast(0.05f),
                                        abs(top.sizeZ).coerceAtLeast(0.05f)
                                    )
                                results.add(
                                    ImportedMesh(
                                        name = top.name,
                                        mesh = mesh,
                                        position = Vec3(top.posX, top.posY, top.posZ),
                                        baseColor = floatArrayOf(top.r, top.g, top.b, 1f),
                                        opacity = (1f - top.transparency.coerceIn(0f, 1f)).coerceIn(0f, 1f),
                                        doubleSided = top.doubleSided,
                                        alphaMode = if (top.transparency.coerceIn(0f, 1f) > 0.001f) {
                                            MaterialAlphaMode.BLEND
                                        } else {
                                            MaterialAlphaMode.OPAQUE
                                        }
                                    )
                                )
                            }
                        }
                        "Item" -> {
                            if (itemStack.isNotEmpty()) {
                                itemStack.removeLast()
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }
        return results
    }

    fun decodeRobloxMeshV2(base64: String): MeshData? {
        val raw = runCatching { java.util.Base64.getMimeDecoder().decode(base64) }.getOrNull() ?: return null
        return decodeRobloxMeshV2Bytes(raw)
    }

    fun decodeRobloxMeshV2Bytes(raw: ByteArray): MeshData? {
        val header = "version 2.00\n".toByteArray(Charsets.US_ASCII)
        if (raw.size < header.size + 16) return null
        for (i in header.indices) {
            if (raw[i] != header[i]) return null
        }
        val buf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
        buf.position(header.size)
        val sizeofVert = buf.int
        val sizeofFace = buf.int
        val vCount = buf.int
        val fCount = buf.int
        if (sizeofVert !in 32..4096 || sizeofFace !in 12..4096) return null
        if (vCount !in 1..MAX_VERTICES || fCount !in 1..MAX_TRIANGLES) return null
        val requiredBytes = header.size.toLong() + 16L +
            vCount.toLong() * sizeofVert.toLong() +
            fCount.toLong() * sizeofFace.toLong()
        if (requiredBytes > raw.size.toLong()) return null

        val verts = FloatArray(vCount * 3)
        val norms = FloatArray(vCount * 3)
        val uvs = FloatArray(vCount * 2)
        val extraVertBytes = sizeofVert - 32

        for (v in 0 until vCount) {
            val p = v * 3
            verts[p] = finiteOrZero(buf.float)
            verts[p + 1] = finiteOrZero(buf.float)
            verts[p + 2] = finiteOrZero(buf.float)
            norms[p] = finiteOrZero(buf.float)
            norms[p + 1] = finiteOrZero(buf.float)
            norms[p + 2] = finiteOrZero(buf.float)
            val u = v * 2
            uvs[u] = finiteOrZero(buf.float)
            uvs[u + 1] = 1f - finiteOrZero(buf.float)
            if (extraVertBytes > 0) buf.position(buf.position() + extraVertBytes)
        }

        val inds = IntArray(fCount * 3)
        val extraFaceBytes = sizeofFace - 12
        for (f in 0 until fCount) {
            val base = f * 3
            val i0 = buf.int
            val i1 = buf.int
            val i2 = buf.int
            if (i0 !in 0 until vCount || i1 !in 0 until vCount || i2 !in 0 until vCount) return null
            inds[base] = i0
            inds[base + 1] = i1
            inds[base + 2] = i2
            if (extraFaceBytes > 0) buf.position(buf.position() + extraFaceBytes)
        }

        return MeshData(verts, norms, uvs, inds)
    }

    private fun safeFloat(raw: String, fallback: Float = 0f): Float {
        val v = raw.toFloatOrNull() ?: return fallback
        return if (v.isFinite()) v else fallback
    }

    private fun finiteOrZero(v: Float): Float = if (v.isFinite()) v else 0f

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
