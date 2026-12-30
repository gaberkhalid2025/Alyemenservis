package com.example.data.sync

import com.example.BuildConfig
import com.example.data.LocalAppCacheManager
import com.example.data.ProductEntity
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

/**
 * 🥉 الطبقة 3: CdnCatalogSyncManager
 * مزامنة كتالوج المنتجات عبر CDN (JSON مضغوط بـ Gzip) عند توفر CDN_PRODUCTS_URL
 * لتفادي قراءات Firestore أثناء تصفح المنتجات، مع رجوع تلقائي إلى CatalogBundle ثم Delta Sync.
 */
object CdnCatalogSyncManager {

    private const val TAG = "CdnCatalogSync"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    private const val MAX_CDN_BYTES = 5 * 1024 * 1024

    private fun readStreamBounded(stream: java.io.InputStream, maxBytes: Int): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val n = stream.read(buf)
            if (n == -1) break
            total += n
            if (total > maxBytes) return null
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    fun decodeCdnPayload(bytes: ByteArray): String {
        if (bytes.isEmpty() || bytes.size > MAX_CDN_BYTES) return ""
        val isGzip = bytes.size >= 2 &&
            bytes[0] == 0x1f.toByte() &&
            bytes[1] == 0x8b.toByte()
        return if (isGzip) {
            GZIPInputStream(ByteArrayInputStream(bytes)).use { gz ->
                readStreamBounded(gz, MAX_CDN_BYTES * 2)?.toString(Charsets.UTF_8).orEmpty()
            }
        } else {
            bytes.toString(Charsets.UTF_8)
        }
    }

    suspend fun syncProductsWithCdnFallback(
        db: FirebaseFirestore,
        cache: LocalAppCacheManager?,
        metaVersions: Map<String, Long>,
        limit: Long,
        cdnUrl: String = BuildConfig.CDN_PRODUCTS_URL,
        forceFull: Boolean = false
    ): List<ProductEntity> = withContext(Dispatchers.IO) {
        val cached = cache?.readTypedCache("products", ProductEntity::class.java) ?: emptyList()
        val localMeta = cache?.getVersionMeta("products") ?: LocalAppCacheManager.VersionMeta()
        val remoteMeta = FirestoreDeltaSyncManager.extractRemoteVersion(metaVersions, "products")

        val strategy = FirestoreDeltaSyncManager.decideSyncStrategy(
            localVersion = localMeta.version,
            localFullVersion = localMeta.fullVersion,
            remoteVersion = remoteMeta.version,
            remoteFullVersion = remoteMeta.fullVersion,
            lastSyncAt = localMeta.lastSyncAt,
            isCacheEmpty = cached.isEmpty(),
            forceFull = forceFull
        )

        if (strategy == FirestoreDeltaSyncManager.SyncStrategy.SKIP) {
            return@withContext cached.filter { !it.isDeleted }
        }

        if (cdnUrl.isNotBlank() && cdnUrl.startsWith("https://", ignoreCase = true) && cache != null && strategy == FirestoreDeltaSyncManager.SyncStrategy.FULL) {
            val cdnItems = withTimeoutOrNull(8_000L) {
                try {
                    val req = Request.Builder()
                        .url(cdnUrl.trim())
                        .header("Accept-Encoding", "gzip")
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use emptyList()
                        val rawBytes = resp.body?.byteStream()?.use { readStreamBounded(it, MAX_CDN_BYTES) }
                            ?: return@use emptyList()
                        val jsonText = decodeCdnPayload(rawBytes)
                        if (jsonText.isBlank()) return@use emptyList()
                        CatalogBundleSyncEngine.parseBundleJson(cache.moshi, jsonText, ProductEntity::class.java)
                    }
                } catch (e: Exception) {
                    com.example.utils.SafeLog.warn(TAG, "CDN fetch failed, falling back to bundle/Firestore: ${e.message}")
                    emptyList()
                }
            }.orEmpty()

            if (cdnItems.isNotEmpty()) {
                val filtered = cdnItems.filter { !it.isDeleted }
                cache.saveTypedCache(
                    key = "products",
                    items = filtered,
                    clazz = ProductEntity::class.java,
                    version = remoteMeta.version,
                    fullVersion = remoteMeta.fullVersion,
                    syncedAt = System.currentTimeMillis()
                )
                return@withContext filtered
            }
        }

        CatalogBundleSyncEngine.syncWithBundleFallback(
            db = db,
            cache = cache,
            cacheKey = "products",
            bundleId = "products",
            collectionName = "products",
            clazz = ProductEntity::class.java,
            limit = limit,
            metaVersions = metaVersions,
            idSelector = { it.id },
            parser = { doc: DocumentSnapshot ->
                runCatching {
                    doc.toObject(ProductEntity::class.java)?.let {
                        val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
                        it.copy(id = doc.id, isDeleted = isDel)
                    }
                }.getOrNull()
            },
            sortAndFilter = { list -> list.filter { !it.isDeleted } },
            forceFull = forceFull
        )
    }
}
