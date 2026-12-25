package com.example.data.lansync

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

/**
 * Pure-Kotlin RFC 6455 WebSocket & RFC 4648 Base64 helper.
 * Works identically on Android API 24+ and standard JVM unit tests without `java.util.Base64`.
 */
internal object LanWebSocketCodec {
    private const val WS_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
    private const val B64_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    const val MAX_FRAME_BYTES = 1 * 1024 * 1024 // 1 MB max WS event frame

    const val OPCODE_TEXT = 0x1
    const val OPCODE_CLOSE = 0x8
    const val OPCODE_PING = 0x9
    const val OPCODE_PONG = 0xA

    data class Frame(val opcode: Int, val payload: ByteArray)

    fun computeAcceptKey(secWebSocketKey: String): String {
        val digest = MessageDigest.getInstance("SHA-1")
            .digest((secWebSocketKey.trim() + WS_GUID).toByteArray(Charsets.UTF_8))
        return encodeBase64(digest)
    }

    fun encodeBase64(data: ByteArray): String {
        val out = StringBuilder(((data.size + 2) / 3) * 4)
        var i = 0
        while (i < data.size) {
            val b0 = data[i].toInt() and 0xFF
            val hasB1 = i + 1 < data.size
            val b1 = if (hasB1) data[i + 1].toInt() and 0xFF else 0
            val hasB2 = i + 2 < data.size
            val b2 = if (hasB2) data[i + 2].toInt() and 0xFF else 0

            out.append(B64_CHARS[b0 ushr 2])
            out.append(B64_CHARS[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            out.append(if (hasB1) B64_CHARS[((b1 and 0x0F) shl 2) or (b2 ushr 6)] else '=')
            out.append(if (hasB2) B64_CHARS[b2 and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }

    fun readFrame(input: InputStream): Frame? {
        val b0 = input.read()
        if (b0 == -1) return null
        val b1 = input.read()
        if (b1 == -1) return null

        val opcode = b0 and 0x0F
        val masked = (b1 and 0x80) != 0
        var length = (b1 and 0x7F).toLong()

        when (length) {
            126L -> {
                val hi = input.read()
                val lo = input.read()
                if (hi == -1 || lo == -1) return null
                length = ((hi shl 8) or lo).toLong()
            }
            127L -> {
                var acc = 0L
                for (i in 0 until 8) {
                    val b = input.read()
                    if (b == -1) return null
                    acc = (acc shl 8) or b.toLong()
                }
                length = acc
            }
        }

        if (length < 0L || length > MAX_FRAME_BYTES) {
            throw IllegalArgumentException("WebSocket frame exceeds limit.")
        }

        val maskKey = if (masked) readFully(input, 4) else null
        val payload = readFully(input, length.toInt())
        if (maskKey != null) {
            for (i in payload.indices) {
                payload[i] = (payload[i].toInt() xor maskKey[i and 3].toInt()).toByte()
            }
        }
        return Frame(opcode = opcode, payload = payload)
    }

    fun writeFrame(
        output: OutputStream,
        opcode: Int,
        payload: ByteArray,
        mask: Boolean,
        maskKey: ByteArray? = null,
    ) {
        val out = ByteArrayOutputStream(payload.size + 14)
        out.write(0x80 or (opcode and 0x0F)) // FIN=1
        val maskBit = if (mask) 0x80 else 0x00
        when {
            payload.size <= 125 -> out.write(maskBit or payload.size)
            payload.size <= 65535 -> {
                out.write(maskBit or 126)
                out.write((payload.size ushr 8) and 0xFF)
                out.write(payload.size and 0xFF)
            }
            else -> {
                out.write(maskBit or 127)
                val len = payload.size.toLong()
                for (shift in 56 downTo 0 step 8) {
                    out.write(((len ushr shift) and 0xFFL).toInt())
                }
            }
        }
        if (mask) {
            val key = maskKey ?: ByteArray(4)
            out.write(key)
            val maskedPayload = ByteArray(payload.size) { i ->
                (payload[i].toInt() xor key[i and 3].toInt()).toByte()
            }
            out.write(maskedPayload)
        } else {
            out.write(payload)
        }
        output.write(out.toByteArray())
        output.flush()
    }

    fun readFully(input: InputStream, count: Int): ByteArray {
        val buffer = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(buffer, offset, count - offset)
            if (read == -1) throw EOFException("Unexpected end of stream")
            offset += read
        }
        return buffer
    }

    fun readHttpHeaders(input: InputStream, maxBytes: Int = 8 * 1024): Pair<String, Map<String, String>>? {
        val raw = ByteArrayOutputStream()
        var prev3 = 0
        var prev2 = 0
        var prev1 = 0
        while (true) {
            val b = input.read()
            if (b == -1) return null
            raw.write(b)
            if (raw.size() > maxBytes) {
                throw IllegalArgumentException("HTTP header exceeds allowed limit.")
            }
            if (prev3 == '\r'.code && prev2 == '\n'.code && prev1 == '\r'.code && b == '\n'.code) {
                break
            }
            prev3 = prev2
            prev2 = prev1
            prev1 = b
        }
        val text = raw.toString(Charsets.ISO_8859_1.name())
        val lines = text.split("\r\n").filter { it.isNotEmpty() }
        if (lines.isEmpty()) return null
        val requestLine = lines.first()
        val headers = LinkedHashMap<String, String>()
        for (i in 1 until lines.size) {
            val idx = lines[i].indexOf(':')
            if (idx > 0) {
                val key = lines[i].substring(0, idx).trim().lowercase()
                val value = lines[i].substring(idx + 1).trim()
                headers[key] = value
            }
        }
        return requestLine to headers
    }

    fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val map = LinkedHashMap<String, String>()
        for (pair in rawQuery.split('&')) {
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val k = pair.substring(0, idx).trim()
                val v = pair.substring(idx + 1).trim()
                if (k.isNotEmpty()) map[k] = v
            }
        }
        return map
    }
}
