package com.logosforgestudios.romodel.engine.io

import com.logosforgestudios.romodel.engine.math.Vec3
import java.io.ByteArrayOutputStream

sealed class RbxBinaryValue {
    data class Text(val value: String) : RbxBinaryValue()
    data class Binary(val value: ByteArray) : RbxBinaryValue()
    data class Bool(val value: Boolean) : RbxBinaryValue()
    data class Int32(val value: Int) : RbxBinaryValue()
    data class Float32(val value: Float) : RbxBinaryValue()
    data class EnumToken(val value: Int) : RbxBinaryValue()
    data class Vector3Value(val value: Vec3) : RbxBinaryValue()
    data class CFrameValue(val position: Vec3, val rotation: FloatArray) : RbxBinaryValue()
    data class Color3Value(val r: Float, val g: Float, val b: Float) : RbxBinaryValue()
    data class Color3Uint8Value(val r: Int, val g: Int, val b: Int) : RbxBinaryValue()
}

data class RbxBinaryInstance(
    val className: String,
    val parentIndex: Int,
    val properties: List<Pair<String, RbxBinaryValue>>
)

object RbxBinaryWriter {

    private const val TYPE_STRING = 0x01
    private const val TYPE_BOOL = 0x02
    private const val TYPE_INT32 = 0x03
    private const val TYPE_FLOAT32 = 0x04
    private const val TYPE_COLOR3 = 0x0C
    private const val TYPE_VECTOR3 = 0x0E
    private const val TYPE_CFRAME = 0x10
    private const val TYPE_ENUM = 0x12
    private const val TYPE_COLOR3UINT8 = 0x1A

    fun encode(instances: List<RbxBinaryInstance>): ByteArray {
        require(instances.isNotEmpty()) { "RBXM export needs at least one instance" }
        val classNames = LinkedHashSet<String>()
        for (instance in instances) classNames.add(instance.className)
        val classIds = classNames.withIndex().associate { it.value to it.index }
        val byClass = classNames.associateWith { name ->
            instances.withIndex().filter { it.value.className == name }
        }

        val out = ByteArrayOutputStream()
        out.write("<roblox!".toByteArray(Charsets.US_ASCII))
        out.write(byteArrayOf(0x89.toByte(), 0xFF.toByte(), 0x0D, 0x0A, 0x1A, 0x0A))
        writeU16(out, 0)
        writeI32(out, classNames.size)
        writeI32(out, instances.size)
        out.write(ByteArray(8))

        for (className in classNames) {
            val members = byClass.getValue(className)
            val chunk = ByteArrayOutputStream()
            writeI32(chunk, classIds.getValue(className))
            writeString(chunk, className)
            chunk.write(0)
            writeI32(chunk, members.size)
            writeReferents(chunk, members.map { it.index })
            writeChunk(out, "INST", chunk.toByteArray())
        }

        for (className in classNames) {
            val members = byClass.getValue(className)
            val propertyNames = LinkedHashSet<String>()
            for (member in members) {
                for ((name, _) in member.value.properties) propertyNames.add(name)
            }
            for (propertyName in propertyNames) {
                val values = members.map { member ->
                    member.value.properties.firstOrNull { it.first == propertyName }?.second
                        ?: defaultValueFor(members, propertyName)
                }
                val chunk = ByteArrayOutputStream()
                writeI32(chunk, classIds.getValue(className))
                writeString(chunk, propertyName)
                chunk.write(typeIdOf(values.first()))
                writeValues(chunk, values)
                writeChunk(out, "PROP", chunk.toByteArray())
            }
        }

        val prntOrder = ArrayList<Int>(instances.size)
        fun visitPrnt(index: Int) {
            for (child in instances.indices) {
                if (instances[child].parentIndex == index) visitPrnt(child)
            }
            prntOrder.add(index)
        }
        for (index in instances.indices) {
            if (instances[index].parentIndex < 0) visitPrnt(index)
        }
        for (index in instances.indices) {
            if (index !in prntOrder) prntOrder.add(index)
        }
        val prnt = ByteArrayOutputStream()
        prnt.write(0)
        writeI32(prnt, instances.size)
        writeReferents(prnt, prntOrder)
        writeReferents(prnt, prntOrder.map { instances[it].parentIndex })
        writeChunk(out, "PRNT", prnt.toByteArray())

        writeChunk(out, "END\u0000", "</roblox>".toByteArray(Charsets.US_ASCII))
        return out.toByteArray()
    }

    private fun defaultValueFor(
        members: List<IndexedValue<RbxBinaryInstance>>,
        propertyName: String
    ): RbxBinaryValue {
        for (member in members) {
            val found = member.value.properties.firstOrNull { it.first == propertyName }?.second
            if (found != null) {
                return when (found) {
                    is RbxBinaryValue.Text -> RbxBinaryValue.Text("")
                    is RbxBinaryValue.Binary -> RbxBinaryValue.Binary(ByteArray(0))
                    is RbxBinaryValue.Bool -> RbxBinaryValue.Bool(false)
                    is RbxBinaryValue.Int32 -> RbxBinaryValue.Int32(0)
                    is RbxBinaryValue.Float32 -> RbxBinaryValue.Float32(0f)
                    is RbxBinaryValue.EnumToken -> RbxBinaryValue.EnumToken(0)
                    is RbxBinaryValue.Vector3Value -> RbxBinaryValue.Vector3Value(Vec3.ZERO)
                    is RbxBinaryValue.CFrameValue -> RbxBinaryValue.CFrameValue(
                        Vec3.ZERO,
                        floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)
                    )
                    is RbxBinaryValue.Color3Value -> RbxBinaryValue.Color3Value(0f, 0f, 0f)
                    is RbxBinaryValue.Color3Uint8Value -> RbxBinaryValue.Color3Uint8Value(0, 0, 0)
                }
            }
        }
        return RbxBinaryValue.Text("")
    }

    private fun typeIdOf(value: RbxBinaryValue): Int = when (value) {
        is RbxBinaryValue.Text -> TYPE_STRING
        is RbxBinaryValue.Binary -> TYPE_STRING
        is RbxBinaryValue.Bool -> TYPE_BOOL
        is RbxBinaryValue.Int32 -> TYPE_INT32
        is RbxBinaryValue.Float32 -> TYPE_FLOAT32
        is RbxBinaryValue.EnumToken -> TYPE_ENUM
        is RbxBinaryValue.Vector3Value -> TYPE_VECTOR3
        is RbxBinaryValue.CFrameValue -> TYPE_CFRAME
        is RbxBinaryValue.Color3Value -> TYPE_COLOR3
        is RbxBinaryValue.Color3Uint8Value -> TYPE_COLOR3UINT8
    }

    private fun writeValues(out: ByteArrayOutputStream, values: List<RbxBinaryValue>) {
        when (values.first()) {
            is RbxBinaryValue.Text -> for (value in values) {
                writeString(out, (value as RbxBinaryValue.Text).value)
            }
            is RbxBinaryValue.Binary -> for (value in values) {
                val bytes = (value as RbxBinaryValue.Binary).value
                writeI32(out, bytes.size)
                out.write(bytes)
            }
            is RbxBinaryValue.Bool -> for (value in values) {
                out.write(if ((value as RbxBinaryValue.Bool).value) 1 else 0)
            }
            is RbxBinaryValue.Int32 -> writeInterleavedI32(
                out,
                values.map { zigzag((it as RbxBinaryValue.Int32).value) }
            )
            is RbxBinaryValue.Float32 -> writeInterleavedFloats(
                out,
                values.map { (it as RbxBinaryValue.Float32).value }
            )
            is RbxBinaryValue.EnumToken -> writeInterleavedI32(
                out,
                values.map { (it as RbxBinaryValue.EnumToken).value }
            )
            is RbxBinaryValue.Vector3Value -> {
                val vectors = values.map { (it as RbxBinaryValue.Vector3Value).value }
                writeInterleavedFloats(out, vectors.map { it.x })
                writeInterleavedFloats(out, vectors.map { it.y })
                writeInterleavedFloats(out, vectors.map { it.z })
            }
            is RbxBinaryValue.CFrameValue -> {
                val frames = values.map { it as RbxBinaryValue.CFrameValue }
                for (frame in frames) {
                    out.write(0)
                    for (component in frame.rotation) writeFloat(out, component)
                }
                writeInterleavedFloats(out, frames.map { it.position.x })
                writeInterleavedFloats(out, frames.map { it.position.y })
                writeInterleavedFloats(out, frames.map { it.position.z })
            }
            is RbxBinaryValue.Color3Value -> {
                val colors = values.map { it as RbxBinaryValue.Color3Value }
                writeInterleavedFloats(out, colors.map { it.r })
                writeInterleavedFloats(out, colors.map { it.g })
                writeInterleavedFloats(out, colors.map { it.b })
            }
            is RbxBinaryValue.Color3Uint8Value -> {
                val colors = values.map { it as RbxBinaryValue.Color3Uint8Value }
                for (color in colors) out.write(color.r.coerceIn(0, 255))
                for (color in colors) out.write(color.g.coerceIn(0, 255))
                for (color in colors) out.write(color.b.coerceIn(0, 255))
            }
        }
    }

    private fun writeChunk(out: ByteArrayOutputStream, name: String, data: ByteArray) {
        val nameBytes = name.toByteArray(Charsets.US_ASCII)
        require(nameBytes.size == 4) { "Chunk name must be 4 bytes: $name" }
        out.write(nameBytes)
        writeI32(out, 0)
        writeI32(out, data.size)
        writeI32(out, 0)
        out.write(data)
    }

    private fun writeReferents(out: ByteArrayOutputStream, referents: List<Int>) {
        var previous = 0
        val deltas = referents.map { referent ->
            val delta = referent - previous
            previous = referent
            zigzag(delta)
        }
        writeInterleavedI32(out, deltas)
    }

    private fun zigzag(value: Int): Int = (value shl 1) xor (value shr 31)

    private fun writeInterleavedI32(out: ByteArrayOutputStream, values: List<Int>) {
        for (byteIndex in 0 until 4) {
            val shift = (3 - byteIndex) * 8
            for (value in values) {
                out.write((value ushr shift) and 0xFF)
            }
        }
    }

    private fun writeInterleavedFloats(out: ByteArrayOutputStream, values: List<Float>) {
        val transformed = values.map { value ->
            val safe = if (value.isFinite()) value else 0f
            val bits = safe.toRawBits()
            (bits shl 1) or (bits ushr 31)
        }
        writeInterleavedI32(out, transformed)
    }

    private fun writeString(out: ByteArrayOutputStream, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        writeI32(out, bytes.size)
        out.write(bytes)
    }

    private fun writeFloat(out: ByteArrayOutputStream, value: Float) {
        val safe = if (value.isFinite()) value else 0f
        writeI32(out, safe.toRawBits())
    }

    private fun writeU16(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }

    private fun writeI32(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 24) and 0xFF)
    }
}
