package com.example.utils

import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.InetAddress
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * 🌐 ResilientImageDns
 * Zero-dependency OkHttp DNS resolver with encrypted DNS-over-HTTPS (DoH) fallback.
 *
 * Why: Some regional ISPs (including YemenNet) fail to resolve `*.workers.dev`
 * (returning `ERR_NAME_NOT_RESOLVED`) or return poisoned private/loopback IPs.
 *
 * How:
 * 1. Tries normal system DNS first (zero latency overhead on healthy networks).
 * 2. If system DNS fails or returns a loopback/private IP for a public CDN/worker host,
 *    queries Cloudflare (`1.1.1.1`) then Google (`8.8.8.8`) directly over HTTPS by IP.
 * 3. Keeps full TLS certificate validation & SNI on the original hostname.
 */
object ResilientImageDns : Dns {

    private const val TAG = "ResilientImageDns"
    private const val CACHE_TTL_MS = 10 * 60 * 1000L // 10 minutes
    private const val SYSTEM_DNS_TIMEOUT_MS = 2_500L
    private val IPV4_REGEX = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")

    private val DOH_ENDPOINTS = listOf(
        "https://1.1.1.1/dns-query?name=%s&type=A",
        "https://8.8.8.8/resolve?name=%s&type=A",
        "https://1.0.0.1/dns-query?name=%s&type=A",
        "https://8.8.4.4/resolve?name=%s&type=A"
    )

    private data class CacheEntry(
        val addresses: List<InetAddress>,
        val expiresAtMs: Long
    )

    private val cache = ConcurrentHashMap<String, CacheEntry>()

    private val dnsExecutor by lazy {
        java.util.concurrent.Executors.newFixedThreadPool(4) { r ->
            Thread(r, "resilient-sys-dns").apply { isDaemon = true }
        }
    }

    private val bootstrapClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(Dns.SYSTEM)
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .build()
    }

    override fun lookup(hostname: String): List<InetAddress> {
        val cleanHost = hostname.trim().lowercase()
        if (cleanHost.isBlank()) throw UnknownHostException("Empty hostname")
        if (isLiteralIp(cleanHost)) return Dns.SYSTEM.lookup(cleanHost)

        val now = System.currentTimeMillis()
        cache[cleanHost]?.let { entry ->
            if (entry.expiresAtMs > now && entry.addresses.isNotEmpty()) {
                return entry.addresses
            }
        }

        val checkPoison = isPublicServiceHost(cleanHost)
        val systemError: UnknownHostException? = try {
            val sysAddrs = lookupSystemBounded(cleanHost)
            val usable = if (checkPoison) {
                sysAddrs.filterNot { isSuspiciousPublicIp(it) }
            } else {
                sysAddrs
            }
            if (usable.isNotEmpty()) {
                putCache(cleanHost, usable, now)
                return usable
            }
            null
        } catch (e: UnknownHostException) {
            e
        }

        // System DNS failed, timed out, or looked poisoned — try encrypted DoH directly by IP
        val dohAddresses = resolveViaDoh(cleanHost)
        if (dohAddresses.isNotEmpty()) {
            putCache(cleanHost, dohAddresses, now)
            return dohAddresses
        }

        throw systemError ?: UnknownHostException("Unable to resolve $cleanHost via system DNS or DoH")
    }

    private fun lookupSystemBounded(hostname: String): List<InetAddress> {
        val future = dnsExecutor.submit<List<InetAddress>> { Dns.SYSTEM.lookup(hostname) }
        return try {
            future.get(SYSTEM_DNS_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        } catch (e: java.util.concurrent.TimeoutException) {
            future.cancel(true)
            throw UnknownHostException("System DNS timeout for $hostname")
        } catch (e: java.util.concurrent.ExecutionException) {
            val cause = e.cause
            if (cause is UnknownHostException) throw cause
            throw UnknownHostException(cause?.message ?: "System DNS error for $hostname")
        }
    }

    private fun resolveViaDoh(hostname: String): List<InetAddress> {
        val encoded = URLEncoder.encode(hostname, "UTF-8")
        for (template in DOH_ENDPOINTS) {
            val url = String.format(java.util.Locale.US, template, encoded)
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/dns-json")
                    .get()
                    .build()
                bootstrapClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) continue
                    val body = response.body?.string().orEmpty()
                    val ips = parseDnsJsonAddresses(body)
                    if (ips.isNotEmpty()) {
                        val resolved = ips.mapNotNull { ip ->
                            runCatching { InetAddress.getByName(ip) }.getOrNull()
                        }.filterNot { isSuspiciousPublicIp(it) }
                        if (resolved.isNotEmpty()) {
                            return resolved
                        }
                    }
                }
            } catch (e: Exception) {
                com.example.utils.SafeLog.warn(TAG, "DoH lookup failed for $hostname via $url: ${e.message}")
            }
        }
        return emptyList()
    }

    private fun putCache(hostname: String, addresses: List<InetAddress>, nowMs: Long) {
        if (cache.size > 128) {
            cache.entries.removeIf { it.value.expiresAtMs <= nowMs }
        }
        cache[hostname] = CacheEntry(addresses = addresses, expiresAtMs = nowMs + CACHE_TTL_MS)
    }

    internal fun parseDnsJsonAddresses(rawJson: String): List<String> {
        return try {
            val json = JSONObject(rawJson)
            if (json.optInt("Status", -1) != 0) return emptyList()
            val answers = json.optJSONArray("Answer") ?: return emptyList()
            val result = ArrayList<String>(answers.length())
            for (i in 0 until answers.length()) {
                val obj = answers.optJSONObject(i) ?: continue
                if (obj.optInt("type", -1) != 1) continue // IPv4 A record only
                val data = obj.optString("data").trim()
                if (IPV4_REGEX.matches(data)) {
                    val octets = data.split('.').mapNotNull { it.toIntOrNull() }
                    if (octets.size == 4 && octets.all { it in 0..255 }) {
                        result.add(data)
                    }
                }
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    internal fun isPublicServiceHost(hostname: String): Boolean {
        val h = hostname.lowercase()
        return h.endsWith(".workers.dev") ||
            h.endsWith(".appwrite.io") ||
            h.endsWith(".appwrite.run") ||
            h.endsWith(".imagekit.io") ||
            h == "imagekit.io" ||
            h.endsWith(".cloudfront.net") ||
            h.endsWith(".googleapis.com")
    }

    internal fun isLiteralIp(hostname: String): Boolean {
        val h = hostname.trim()
        return IPV4_REGEX.matches(h) || h.contains(':')
    }

    internal fun isSuspiciousPublicIp(address: InetAddress): Boolean {
        return address.isAnyLocalAddress ||
            address.isLoopbackAddress ||
            address.isLinkLocalAddress ||
            address.isSiteLocalAddress ||
            address.isMulticastAddress
    }

    fun clearCache() {
        cache.clear()
    }
}
