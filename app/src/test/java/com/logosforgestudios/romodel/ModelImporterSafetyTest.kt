package com.logosforgestudios.romodel

import com.logosforgestudios.romodel.engine.io.ModelImporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ModelImporterSafetyTest {

    @Test
    fun objStripsInlineCommentsAndResolvesNegativeIndices() {
        val obj = """
            o TestTri # inline comment
            v 0 0 0 # origin
            v 1 0 0
            v 0 1 0
            f 1 2 3 # first face
            v 1 1 0
            f -3 -1 -2
        """.trimIndent().toByteArray(Charsets.UTF_8)

        val meshes = ModelImporter.parseObj(obj, "Default")
        assertEquals(1, meshes.size)
        assertEquals("TestTri", meshes[0].name)
        assertEquals(2, meshes[0].mesh.triangleCount)
    }

    @Test
    fun binaryStlWithTrailingPaddingParsesCleanly() {
        val buf = ByteBuffer.allocate(84 + 50 + 16).order(ByteOrder.LITTLE_ENDIAN)
        buf.position(80)
        buf.putInt(1)
        buf.putFloat(0f); buf.putFloat(0f); buf.putFloat(1f)
        buf.putFloat(0f); buf.putFloat(0f); buf.putFloat(0f)
        buf.putFloat(1f); buf.putFloat(0f); buf.putFloat(0f)
        buf.putFloat(0f); buf.putFloat(1f); buf.putFloat(0f)
        buf.putShort(0)

        val imported = ModelImporter.parseStl(buf.array(), "PaddedStl")
        assertEquals(1, imported.mesh.triangleCount)
        assertEquals(3, imported.mesh.vertexCount)
    }

    @Test
    fun malformedRobloxMeshV2HugeCountsReturnNullWithoutOom() {
        val header = "version 2.00\n".toByteArray(Charsets.US_ASCII)
        val buf = ByteBuffer.allocate(header.size + 16).order(ByteOrder.LITTLE_ENDIAN)
        buf.put(header)
        buf.putInt(32)
        buf.putInt(12)
        buf.putInt(Int.MAX_VALUE)
        buf.putInt(Int.MAX_VALUE)
        assertNull(ModelImporter.decodeRobloxMeshV2Bytes(buf.array()))
    }

    @Test(expected = IllegalStateException::class)
    fun binaryRbxmThrowsClearError() {
        val binaryMagic = "<roblox!\u0089\u00ff\r\n\u001a\n".toByteArray(Charsets.ISO_8859_1)
        ModelImporter.parseRobloxXml(binaryMagic, "BinaryModel")
    }

    @Test(expected = IllegalStateException::class)
    fun boundedReadRejectsOversizedStream() {
        val data = ByteArray(1024)
        ModelImporter.readBoundedBytes(ByteArrayInputStream(data), maxBytes = 512)
    }

    @Test(expected = IllegalStateException::class)
    fun malformedGlbOutOfBoundsAccessorThrowsCleanly() {
        val json = """
            {"bufferViews":[{"buffer":0,"byteOffset":0,"byteLength":4}],
             "accessors":[{"bufferView":0,"componentType":5126,"count":1000,"type":"VEC3"}],
             "meshes":[{"primitives":[{"attributes":{"POSITION":0}}]}]}
        """.trimIndent().toByteArray(Charsets.UTF_8)
        val paddedJsonLen = (json.size + 3) and 3.inv()
        val totalLen = 12 + 8 + paddedJsonLen + 8 + 4
        val buf = ByteBuffer.allocate(totalLen).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(0x46546C67)
        buf.putInt(2)
        buf.putInt(totalLen)
        buf.putInt(paddedJsonLen)
        buf.putInt(0x4E4F534A)
        buf.put(json)
        repeat(paddedJsonLen - json.size) { buf.put(' '.code.toByte()) }
        buf.putInt(4)
        buf.putInt(0x004E4942)
        buf.putInt(0)

        ModelImporter.parseGlb(buf.array(), "BadGlb")
    }
}
