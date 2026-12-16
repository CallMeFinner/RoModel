package com.logosforgestudios.romodel

import com.logosforgestudios.romodel.engine.io.ModelExchange
import com.logosforgestudios.romodel.engine.io.ProjectStorage
import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.mesh.PrimitiveGenerator
import com.logosforgestudios.romodel.engine.scene.LightData
import com.logosforgestudios.romodel.engine.scene.LightKind
import com.logosforgestudios.romodel.engine.scene.MaterialData
import com.logosforgestudios.romodel.engine.scene.NodeType
import com.logosforgestudios.romodel.engine.scene.ProjectMetadata
import com.logosforgestudios.romodel.engine.scene.SceneNode
import com.logosforgestudios.romodel.engine.scene.StudioScene
import com.logosforgestudios.romodel.engine.scene.Transform
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class RbxBinaryAndMigrationTest {

    @Test
    fun legacyMrMapZeroScalarsMigrateToOne() {
        val scene = StudioScene(
            metadata = ProjectMetadata(name = "Legacy", schemaVersion = 1),
            nodes = listOf(
                SceneNode(
                    name = "Part",
                    type = NodeType.MESH,
                    mesh = PrimitiveGenerator.createCube(1f),
                    material = MaterialData(
                        metallic = 0f,
                        roughness = 0f,
                        metallicTextureUri = "content://metal",
                        roughnessTextureUri = "content://rough"
                    )
                )
            )
        )
        val restored = ProjectStorage.deserializeSceneFromJson(
            ProjectStorage.serializeSceneToJson(scene),
            fallbackId = "legacy"
        )
        assertEquals(2, restored.metadata.schemaVersion)
        assertEquals(1f, restored.nodes[0].material.metallic, 0.0001f)
        assertEquals(1f, restored.nodes[0].material.roughness, 0.0001f)
    }

    @Test
    fun intentionalMrZeroAfterMigrationIsPreserved() {
        val scene = StudioScene(
            metadata = ProjectMetadata(name = "Current", schemaVersion = 2),
            nodes = listOf(
                SceneNode(
                    name = "Part",
                    type = NodeType.MESH,
                    mesh = PrimitiveGenerator.createCube(1f),
                    material = MaterialData(
                        metallic = 0f,
                        roughness = 0f,
                        metallicTextureUri = "content://metal",
                        roughnessTextureUri = "content://rough"
                    )
                )
            )
        )
        val restored = ProjectStorage.deserializeSceneFromJson(
            ProjectStorage.serializeSceneToJson(scene),
            fallbackId = "current"
        )
        assertEquals(0f, restored.nodes[0].material.metallic, 0.0001f)
        assertEquals(0f, restored.nodes[0].material.roughness, 0.0001f)
    }

    @Test
    fun legacyMrMigrationLeavesNoMapAndNonzeroScalarsAlone() {
        val scene = StudioScene(
            metadata = ProjectMetadata(name = "Legacy", schemaVersion = 1),
            nodes = listOf(
                SceneNode(
                    name = "NoMap",
                    type = NodeType.MESH,
                    mesh = PrimitiveGenerator.createCube(1f),
                    material = MaterialData(metallic = 0f, roughness = 0f)
                ),
                SceneNode(
                    name = "Nonzero",
                    type = NodeType.MESH,
                    mesh = PrimitiveGenerator.createCube(1f),
                    material = MaterialData(
                        metallic = 0.25f,
                        roughness = 0.5f,
                        metallicTextureUri = "content://metal",
                        roughnessTextureUri = "content://rough"
                    )
                )
            )
        )
        val restored = ProjectStorage.deserializeSceneFromJson(
            ProjectStorage.serializeSceneToJson(scene),
            fallbackId = "legacy2"
        )
        assertEquals(0f, restored.nodes[0].material.metallic, 0.0001f)
        assertEquals(0f, restored.nodes[0].material.roughness, 0.0001f)
        assertEquals(0.25f, restored.nodes[1].material.metallic, 0.0001f)
        assertEquals(0.5f, restored.nodes[1].material.roughness, 0.0001f)
    }

    @Test
    fun rbxmExportIsBinaryWithValidChunksAndProperties() {
        val dir = Files.createTempDirectory("romodel-rbxm-test").toFile()
        try {
            val scene = StudioScene(
                metadata = ProjectMetadata(name = "BinaryScene"),
                nodes = listOf(
                    SceneNode(
                        name = "Cube",
                        type = NodeType.MESH,
                        transform = Transform(position = Vec3(1f, 2f, 3f)),
                        mesh = PrimitiveGenerator.createCube(2f),
                        material = MaterialData(
                            baseColor = floatArrayOf(1f, 0f, 0f, 1f),
                            metallic = 0.8f,
                            opacity = 0.75f,
                            doubleSided = true
                        )
                    ),
                    SceneNode(
                        name = "Lamp",
                        type = NodeType.LIGHT,
                        transform = Transform(position = Vec3(0f, 5f, 0f)),
                        light = LightData(
                            kind = LightKind.POINT,
                            color = floatArrayOf(0f, 1f, 0f),
                            intensity = 3f,
                            range = 12f
                        )
                    )
                )
            )
            val out = File(dir, "scene.rbxm")
            ModelExchange.exportRbxm(scene, out)
            val bytes = out.readBytes()
            assertTrue(bytes.size > 32)
            assertEquals("<roblox!", String(bytes, 0, 8, Charsets.US_ASCII))
            assertArrayEquals(
                byteArrayOf(0x89.toByte(), 0xFF.toByte(), 0x0D, 0x0A, 0x1A, 0x0A),
                bytes.copyOfRange(8, 14)
            )
            val parsed = RbxTestParser(bytes)
            assertEquals(0, parsed.version)
            assertEquals(4, parsed.instanceCount)
            assertEquals(listOf("Model", "MeshPart", "Part", "PointLight"), parsed.classNames)
            assertEquals("INST", parsed.chunkNames.first())
            assertEquals("PRNT", parsed.chunkNames[parsed.chunkNames.size - 2])
            assertEquals("END\u0000", parsed.chunkNames.last())
            assertEquals(listOf(1, 3, 2, 0), parsed.children)
            assertEquals(listOf(0, 2, 0, -1), parsed.parents)
            assertEquals("BinaryScene", parsed.stringProp("Model", "Name", 0))
            assertEquals("Cube", parsed.stringProp("MeshPart", "Name", 0))
            assertEquals(0.25f, parsed.floatProp("MeshPart", "Transparency", 0), 0.0001f)
            assertEquals(0.4f, parsed.floatProp("MeshPart", "Reflectance", 0), 0.0001f)
            assertEquals(true, parsed.boolProp("MeshPart", "DoubleSided", 0))
            assertEquals(0, parsed.intProp("MeshPart", "LODLevel", 0))
            assertTrue(parsed.enumProp("MeshPart", "Material", 0) > 0)
            assertArrayEquals(
                intArrayOf(255, 0, 0),
                parsed.color3uint8Prop("MeshPart", "Color3uint8", 0)
            )
            val size = parsed.vector3Prop("MeshPart", "Size", 0)
            assertEquals(2f, size[0], 0.001f)
            assertEquals(2f, size[1], 0.001f)
            assertEquals(2f, size[2], 0.001f)
            val cframe = parsed.cframeProp("MeshPart", "CFrame", 0)
            assertEquals(1f, cframe[0], 0.001f)
            assertEquals(2f, cframe[1], 0.001f)
            assertEquals(3f, cframe[2], 0.001f)
            assertEquals(1f, cframe[3], 0.001f)
            val meshData = parsed.binaryProp("MeshPart", "MeshData", 0)
            assertEquals("version 2.00\n", String(meshData, 0, 13, Charsets.US_ASCII))
            assertEquals(3f, parsed.floatProp("PointLight", "Brightness", 0), 0.0001f)
            assertEquals(12f, parsed.floatProp("PointLight", "Range", 0), 0.0001f)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun rbxmxExportStaysXml() {
        val dir = Files.createTempDirectory("romodel-rbxmx-test").toFile()
        try {
            val scene = StudioScene(
                metadata = ProjectMetadata(name = "XmlScene"),
                nodes = listOf(
                    SceneNode(
                        name = "Cube",
                        type = NodeType.MESH,
                        mesh = PrimitiveGenerator.createCube(1f)
                    )
                )
            )
            val out = File(dir, "scene.rbxmx")
            ModelExchange.exportRbxmx(scene, out)
            assertTrue(out.readText().startsWith("<roblox "))
        } finally {
            dir.deleteRecursively()
        }
    }
}

private class RbxTestParser(private val bytes: ByteArray) {
    var version: Int = -1
    var instanceCount: Int = -1
    val chunkNames = ArrayList<String>()
    val classNames = ArrayList<String>()
    var parents: List<Int> = emptyList()
    var children: List<Int> = emptyList()
    private val classMembers = LinkedHashMap<String, List<Int>>()
    private val props = HashMap<String, List<Any>>()

    init {
        var pos = 14
        version = readU16(pos)
        pos += 2
        val classCount = readI32(pos)
        pos += 4
        instanceCount = readI32(pos)
        pos += 4
        pos += 8
        val classNameById = HashMap<Int, String>()
        while (pos < bytes.size) {
            val name = String(bytes, pos, 4, Charsets.US_ASCII)
            pos += 4
            val compressedLength = readI32(pos)
            pos += 4
            val length = readI32(pos)
            pos += 4
            pos += 4
            assertEquals(0, compressedLength)
            val data = bytes.copyOfRange(pos, pos + length)
            pos += length
            chunkNames.add(name)
            when (name) {
                "INST" -> {
                    val cursor = Cursor(data)
                    val classId = cursor.i32()
                    val className = cursor.string()
                    cursor.u8()
                    val count = cursor.i32()
                    val referents = cursor.referents(count)
                    classNameById[classId] = className
                    classNames.add(className)
                    classMembers[className] = referents
                }
                "PROP" -> {
                    val cursor = Cursor(data)
                    val classId = cursor.i32()
                    val className = classNameById.getValue(classId)
                    val propertyName = cursor.string()
                    val typeId = cursor.u8()
                    val count = classMembers.getValue(className).size
                    props["$className.$propertyName"] = cursor.values(typeId, count)
                }
                "PRNT" -> {
                    val cursor = Cursor(data)
                    assertEquals(0, cursor.u8())
                    val count = cursor.i32()
                    children = cursor.referents(count)
                    parents = cursor.referents(count)
                }
                "END\u0000" -> {
                    assertEquals("</roblox>", String(data, Charsets.US_ASCII))
                }
            }
        }
        assertEquals(classCount, classNames.size)
        assertEquals(bytes.size, pos)
    }

    fun stringProp(className: String, name: String, index: Int): String =
        props.getValue("$className.$name")[index] as String

    fun binaryProp(className: String, name: String, index: Int): ByteArray =
        props.getValue("$className.$name")[index] as ByteArray

    fun boolProp(className: String, name: String, index: Int): Boolean =
        props.getValue("$className.$name")[index] as Boolean

    fun intProp(className: String, name: String, index: Int): Int =
        props.getValue("$className.$name")[index] as Int

    fun enumProp(className: String, name: String, index: Int): Int =
        props.getValue("$className.$name")[index] as Int

    fun floatProp(className: String, name: String, index: Int): Float =
        props.getValue("$className.$name")[index] as Float

    fun vector3Prop(className: String, name: String, index: Int): FloatArray =
        props.getValue("$className.$name")[index] as FloatArray

    fun cframeProp(className: String, name: String, index: Int): FloatArray =
        props.getValue("$className.$name")[index] as FloatArray

    fun color3uint8Prop(className: String, name: String, index: Int): IntArray =
        props.getValue("$className.$name")[index] as IntArray

    private fun readU16(pos: Int): Int =
        (bytes[pos].toInt() and 0xFF) or ((bytes[pos + 1].toInt() and 0xFF) shl 8)

    private fun readI32(pos: Int): Int =
        (bytes[pos].toInt() and 0xFF) or
            ((bytes[pos + 1].toInt() and 0xFF) shl 8) or
            ((bytes[pos + 2].toInt() and 0xFF) shl 16) or
            ((bytes[pos + 3].toInt() and 0xFF) shl 24)
}

private class Cursor(private val data: ByteArray) {
    private var pos = 0

    fun u8(): Int = data[pos++].toInt() and 0xFF

    fun i32(): Int {
        val value = (data[pos].toInt() and 0xFF) or
            ((data[pos + 1].toInt() and 0xFF) shl 8) or
            ((data[pos + 2].toInt() and 0xFF) shl 16) or
            ((data[pos + 3].toInt() and 0xFF) shl 24)
        pos += 4
        return value
    }

    fun string(): String {
        val length = i32()
        val value = String(data, pos, length, Charsets.UTF_8)
        pos += length
        return value
    }

    fun referents(count: Int): List<Int> {
        val deltas = interleavedI32(count).map { unzigzag(it) }
        var previous = 0
        return deltas.map { delta ->
            previous += delta
            previous
        }
    }

    fun values(typeId: Int, count: Int): List<Any> = when (typeId) {
        0x01 -> List(count) {
            val length = i32()
            val isMeshData = length > 13 &&
                String(data, pos, 13, Charsets.US_ASCII) == "version 2.00\n"
            if (isMeshData) {
                val value = data.copyOfRange(pos, pos + length)
                pos += length
                value
            } else {
                val value = String(data, pos, length, Charsets.UTF_8)
                pos += length
                value
            }
        }
        0x02 -> List(count) { u8() != 0 }
        0x03 -> interleavedI32(count).map { unzigzag(it) }
        0x04 -> interleavedFloats(count)
        0x0C -> {
            val r = interleavedFloats(count)
            val g = interleavedFloats(count)
            val b = interleavedFloats(count)
            List(count) { floatArrayOf(r[it], g[it], b[it]) }
        }
        0x0E -> {
            val x = interleavedFloats(count)
            val y = interleavedFloats(count)
            val z = interleavedFloats(count)
            List(count) { floatArrayOf(x[it], y[it], z[it]) }
        }
        0x10 -> {
            val rotations = List(count) {
                assertEquals(0, u8())
                FloatArray(9) { Float.fromBits(i32()) }
            }
            val x = interleavedFloats(count)
            val y = interleavedFloats(count)
            val z = interleavedFloats(count)
            List(count) { index ->
                floatArrayOf(x[index], y[index], z[index]) + rotations[index]
            }
        }
        0x12 -> interleavedI32(count)
        0x1A -> {
            val r = List(count) { u8() }
            val g = List(count) { u8() }
            val b = List(count) { u8() }
            List(count) { intArrayOf(r[it], g[it], b[it]) }
        }
        else -> error("Unknown type $typeId")
    }

    private fun interleavedI32(count: Int): List<Int> {
        val values = IntArray(count)
        for (byteIndex in 0 until 4) {
            val shift = (3 - byteIndex) * 8
            for (index in 0 until count) {
                values[index] = values[index] or (u8() shl shift)
            }
        }
        return values.toList()
    }

    private fun interleavedFloats(count: Int): List<Float> =
        interleavedI32(count).map { transformed ->
            val bits = (transformed ushr 1) or (transformed shl 31)
            Float.fromBits(bits)
        }

    private fun unzigzag(value: Int): Int = (value ushr 1) xor -(value and 1)
}
