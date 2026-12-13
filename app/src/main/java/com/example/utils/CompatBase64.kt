package com.example.utils

import android.util.Base64
import java.io.ByteArrayOutputStream

/**
 * Pure API-1+ compatible Base64 encoder/decoder.
 * Uses android.util.Base64 on Android devices & Robolectric, and falls back
 * cleanly to pure-Kotlin RFC 4648 Base64 on plain JVM unit tests without
 * referencing API 26+ java.util.Base64.
 */
internal object CompatBase64 {

    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    private val DECODE_TABLE = IntArray(128) { -1 }.apply {
        ALPHABET.forEachIndexed { index, ch -> this[ch.code] = index }
    }

    fun encodeNoWrap(bytes: ByteArray): String {
        return try {
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Throwable) {
            encodePureKotlin(bytes)
        }
    }

    fun decode(input: String): ByteArray {
        val clean = input.trim()
        return try {
            Base64.decode(clean, Base64.NO_WRAP)
        } catch (_: Throwable) {
            try {
                Base64.decode(clean, Base64.DEFAULT)
            } catch (_: Throwable) {
                decodePureKotlin(clean)
            }
        }
    }

    private fun encodePureKotlin(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val out = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val hasB2 = i + 2 < bytes.size
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0

            val triple = (b0 shl 16) or (b1 shl 8) or b2
            out.append(ALPHABET[(triple ushr 18) and 0x3F])
            out.append(ALPHABET[(triple ushr 12) and 0x3F])
            out.append(if (hasB1) ALPHABET[(triple ushr 6) and 0x3F] else '=')
            out.append(if (hasB2) ALPHABET[triple and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }

    private fun decodePureKotlin(input: String): ByteArray {
        val filtered = buildString(input.length) {
            for (ch in input) {
                if (!ch.isWhitespace()) append(ch)
            }
        }
        if (filtered.isEmpty()) return ByteArray(0)
        val out = ByteArrayOutputStream((filtered.length * 3) / 4)
        var buffer = 0
        var bitsCollected = 0
        for (ch in filtered) {
            if (ch == '=') break
            val mapped = when {
                ch == '-' -> 62
                ch == '_' -> 63
                ch.code < 128 -> DECODE_TABLE[ch.code]
                else -> -1
            }
            if (mapped < 0) {
                throw IllegalArgumentException("Invalid Base64 character: $ch")
            }
            buffer = (buffer shl 6) or mapped
            bitsCollected += 6
            if (bitsCollected >= 8) {
                bitsCollected -= 8
                out.write((buffer ushr bitsCollected) and 0xFF)
            }
        }
        return out.toByteArray()
    }
}
