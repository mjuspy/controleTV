package com.mjuspy.controletv.tv.google

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream

class ProtoWriter {
    private val out = ByteArrayOutputStream()

    fun int(field: Int, value: Long): ProtoWriter {
        tag(field, 0)
        varint(value)
        return this
    }

    fun int(field: Int, value: Int): ProtoWriter = int(field, value.toLong())

    fun bool(field: Int, value: Boolean): ProtoWriter = int(field, if (value) 1L else 0L)

    fun bytes(field: Int, value: ByteArray): ProtoWriter {
        tag(field, 2)
        varint(value.size.toLong())
        out.write(value)
        return this
    }

    fun string(field: Int, value: String): ProtoWriter = bytes(field, value.toByteArray(Charsets.UTF_8))

    fun message(field: Int, value: ProtoWriter): ProtoWriter = bytes(field, value.toBytes())

    fun toBytes(): ByteArray = out.toByteArray()

    private fun tag(field: Int, wire: Int) = varint(((field shl 3) or wire).toLong())

    private fun varint(value: Long) {
        var rest = value
        while (rest and 0x7FL.inv() != 0L) {
            out.write(((rest and 0x7F) or 0x80).toInt())
            rest = rest ushr 7
        }
        out.write(rest.toInt())
    }
}

class ProtoReader private constructor(private val numbers: IntArray, private val varints: LongArray, private val blobs: Array<ByteArray?>) {

    fun has(field: Int): Boolean = numbers.contains(field)

    fun long(field: Int): Long? {
        val index = numbers.indexOf(field)
        return if (index >= 0 && blobs[index] == null) varints[index] else null
    }

    fun int(field: Int): Int? = long(field)?.toInt()

    fun bool(field: Int): Boolean? = long(field)?.let { it != 0L }

    fun bytes(field: Int): ByteArray? {
        val index = numbers.indexOf(field)
        return if (index >= 0) blobs[index] else null
    }

    fun string(field: Int): String? = bytes(field)?.toString(Charsets.UTF_8)

    fun message(field: Int): ProtoReader? = bytes(field)?.let { parse(it) }

    companion object {
        fun parse(data: ByteArray): ProtoReader? {
            val numbers = ArrayList<Int>()
            val varints = ArrayList<Long>()
            val blobs = ArrayList<ByteArray?>()
            var pos = 0
            fun readVarint(): Long? {
                var result = 0L
                var shift = 0
                while (pos < data.size && shift < 64) {
                    val b = data[pos++].toInt() and 0xFF
                    result = result or ((b and 0x7F).toLong() shl shift)
                    if (b and 0x80 == 0) return result
                    shift += 7
                }
                return null
            }
            while (pos < data.size) {
                val tag = readVarint() ?: return null
                val field = (tag ushr 3).toInt()
                when ((tag and 7).toInt()) {
                    0 -> {
                        val value = readVarint() ?: return null
                        numbers.add(field)
                        varints.add(value)
                        blobs.add(null)
                    }
                    1 -> {
                        if (pos + 8 > data.size) return null
                        pos += 8
                    }
                    2 -> {
                        val length = readVarint() ?: return null
                        if (length < 0 || pos + length > data.size) return null
                        numbers.add(field)
                        varints.add(0)
                        blobs.add(data.copyOfRange(pos, pos + length.toInt()))
                        pos += length.toInt()
                    }
                    5 -> {
                        if (pos + 4 > data.size) return null
                        pos += 4
                    }
                    else -> return null
                }
            }
            return ProtoReader(numbers.toIntArray(), varints.toLongArray(), blobs.toTypedArray())
        }
    }
}

object Frames {
    fun encode(payload: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        var rest = payload.size
        while (rest and 0x7F.inv() != 0) {
            out.write((rest and 0x7F) or 0x80)
            rest = rest ushr 7
        }
        out.write(rest)
        out.write(payload)
        return out.toByteArray()
    }

    fun read(input: InputStream): ByteArray {
        var length = 0
        var shift = 0
        while (true) {
            val b = input.read()
            if (b < 0) throw EOFException("Conexão encerrada")
            length = length or ((b and 0x7F) shl shift)
            if (b and 0x80 == 0) break
            shift += 7
            if (shift > 28) throw EOFException("Tamanho inválido")
        }
        if (length < 0 || length > MAX_FRAME) throw EOFException("Mensagem grande demais")
        val data = ByteArray(length)
        var done = 0
        while (done < length) {
            val n = input.read(data, done, length - done)
            if (n < 0) throw EOFException("Conexão encerrada")
            done += n
        }
        return data
    }

    private const val MAX_FRAME = 1 shl 20
}
