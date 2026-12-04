package com.example.utils

import android.os.SystemClock
import android.webkit.WebResourceResponse
import okhttp3.Request
import okhttp3.Response
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

object HostHealth {
    private const val THRESHOLD = 5
    private const val COOLDOWN_MS = 60_000L
    private val fails = ConcurrentHashMap<String, AtomicInteger>()
    private val blockedUntil = ConcurrentHashMap<String, Long>()

    fun allow(host: String): Boolean {
        if (host.isBlank()) return false
        val until = blockedUntil[host] ?: return true
        if (SystemClock.elapsedRealtime() >= until) {
            blockedUntil.remove(host)
            fails.remove(host)
            return true
        }
        return false
    }

    fun ok(host: String) {
        if (host.isBlank()) return
        fails.remove(host)
        blockedUntil.remove(host)
    }

    fun fail(host: String) {
        if (host.isBlank()) return
        val n = fails.computeIfAbsent(host) { AtomicInteger(0) }.incrementAndGet()
        if (n >= THRESHOLD) {
            blockedUntil[host] = SystemClock.elapsedRealtime() + COOLDOWN_MS
        }
    }
}

private class CachingStream(
    private val src: InputStream,
    private val resp: Response,
    private val target: File,
    private val host: String,
    private val onCommit: ((ByteArray) -> Boolean)? = null
) : InputStream() {
    private val part = File(target.parentFile, "${target.name}.part")
    private val fout: FileOutputStream? = runCatching {
        target.parentFile?.mkdirs()
        FileOutputStream(part)
    }.getOrNull()
    private val capture = if (onCommit != null) ByteArrayOutputStream(8192) else null
    private var completed = false
    private var failed = false

    override fun read(): Int {
        val b = src.read()
        if (b == -1) {
            completed = true
        } else {
            fout?.let { runCatching { it.write(b) }.onFailure { failed = true } }
            capture?.let { if (it.size() <= 650_000) it.write(b) }
        }
        return b
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val n = src.read(b, off, len)
        if (n == -1) {
            completed = true
        } else {
            fout?.let { runCatching { it.write(b, off, n) }.onFailure { failed = true } }
            capture?.let { if (it.size() + n <= 650_000) it.write(b, off, n) }
        }
        return n
    }

    override fun close() {
        try {
            fout?.close()
            if (completed && !failed && part.exists() && part.length() in 300L..600_000L) {
                val valid = if (onCommit != null) {
                    val bytes = capture?.toByteArray() ?: runCatching { part.readBytes() }.getOrNull()
                    bytes != null && onCommit.invoke(bytes)
                } else {
                    true
                }
                if (valid) {
                    if (!part.renameTo(target)) part.delete()
                } else {
                    part.delete()
                }
                HostHealth.ok(host)
            } else {
                part.delete()
                if (!completed) HostHealth.fail(host)
            }
        } catch (_: Throwable) {
            runCatching { part.delete() }
        } finally {
            runCatching { src.close() }
            runCatching { resp.close() }
        }
    }
}

object TileStreaming {
    private val HEADER_CORS = mapOf(
        "Access-Control-Allow-Origin" to "*",
        "Access-Control-Allow-Methods" to "GET, HEAD, OPTIONS",
        "Access-Control-Allow-Headers" to "*",
        "Cache-Control" to "public, max-age=2592000"
    )

    fun fetch(
        url: String,
        host: String,
        target: File,
        userAgent: String = "AlYemenServicesApp/1.0 (Android)",
        cacheableCheck: ((contentType: String?, bytes: ByteArray) -> Boolean)? = null
    ): WebResourceResponse? {
        if (!HostHealth.allow(host)) return null
        val resp: Response = try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .build()
            TileHttp.client.newCall(req).execute()
        } catch (_: Throwable) {
            HostHealth.fail(host)
            return null
        }

        val ct = resp.header("Content-Type")
        if (!resp.isSuccessful || (ct != null && !ct.startsWith("image/", ignoreCase = true))) {
            resp.close()
            HostHealth.fail(host)
            return null
        }
        val body = resp.body
        if (body == null) {
            resp.close()
            HostHealth.fail(host)
            return null
        }
        val mime = ct?.substringBefore(';')?.trim()?.ifBlank { "image/png" } ?: "image/png"
        val stream = CachingStream(
            src = body.byteStream(),
            resp = resp,
            target = target,
            host = host,
            onCommit = cacheableCheck?.let { check -> { bytes -> check(mime, bytes) } }
        )
        return WebResourceResponse(mime, null, 200, "OK", HEADER_CORS, stream)
    }

    fun empty(code: Int = 504): WebResourceResponse =
        WebResourceResponse("text/plain", "utf-8", code, "Empty", HEADER_CORS, ByteArrayInputStream(ByteArray(0)))
}
