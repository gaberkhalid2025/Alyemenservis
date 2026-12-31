package com.example.data.sync

import com.example.data.LocalAppCacheManager
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

/**
 * 🚀 FirestoreDeltaSyncManager
 * Spark Free-Tier Quota-Reduction Engine:
 * - Reads a single lightweight `meta/versions` document (1 read per session / refresh).
 * - Compares server counters (`<key>_v`, `<key>_full_v`) with `LocalAppCacheManager`.
 * - SKIP  -> 0 collection reads when versions match and local cache exists.
 * - DELTA -> `whereGreaterThan("updatedAt", lastSyncAt - 5_000L)` for incremental changes only.
 * - FULL  -> bounded `.limit(limit)` sync when cache is cold or a hard delete bumped `_full_v`.
 */
object FirestoreDeltaSyncManager {

    private const val TAG = "DeltaSync"
    const val META_COLLECTION = "meta"
    const val VERSIONS_DOC = "versions"
    private const val CLOCK_SKEW_MARGIN_MS = 5_000L

    enum class SyncStrategy { SKIP, DELTA, FULL }

    data class RemoteVersionInfo(
        val version: Long = 0L,
        val fullVersion: Long = 0L
    )

    private val fetchMutex = Mutex()
    @Volatile
    private var cachedMetaVersions: Map<String, Long> = emptyMap()
    @Volatile
    private var cachedMetaFetchedAt: Long = 0L

    fun versionField(key: String): String = "${key}_v"
    fun fullVersionField(key: String): String = "${key}_full_v"

    /**
     * Pure decision function (unit-tested) selecting SKIP / DELTA / FULL.
     */
    fun decideSyncStrategy(
        localVersion: Long,
        localFullVersion: Long,
        remoteVersion: Long,
        remoteFullVersion: Long,
        lastSyncAt: Long,
        isCacheEmpty: Boolean,
        forceFull: Boolean = false
    ): SyncStrategy {
        if (forceFull || isCacheEmpty || lastSyncAt <= 0L) return SyncStrategy.FULL
        if (localFullVersion != remoteFullVersion) return SyncStrategy.FULL
        if (remoteVersion < localVersion) return SyncStrategy.FULL
        if (remoteVersion > localVersion) return SyncStrategy.DELTA
        return SyncStrategy.SKIP
    }

    /**
     * Pure merge function combining existing cached records with delta-updated documents.
     */
    fun <T> mergeDeltaItems(
        existing: List<T>,
        deltas: List<T>,
        idSelector: (T) -> String,
        maxItems: Int? = null
    ): List<T> {
        if (deltas.isEmpty()) return existing
        val map = LinkedHashMap<String, T>(existing.size + deltas.size)
        existing.forEach { item ->
            val id = idSelector(item)
            if (id.isNotBlank()) map[id] = item
        }
        deltas.forEach { item ->
            val id = idSelector(item)
            if (id.isNotBlank()) map[id] = item
        }
        val merged = map.values.toList()
        return if (maxItems != null && maxItems > 0) merged.take(maxItems) else merged
    }

    fun invalidateInMemoryMeta() {
        cachedMetaFetchedAt = 0L
    }

    /**
     * Fetches `meta/versions` with a 60s coalesce window + Source.CACHE fallback
     * so concurrent startup/refresh calls consume only 1 Firestore document read.
     */
    suspend fun fetchMetaVersions(
        db: FirebaseFirestore,
        ttlCacheMs: Long = 60_000L,
        forceServer: Boolean = false
    ): Map<String, Long> = fetchMutex.withLock {
        val now = System.currentTimeMillis()
        if (!forceServer && cachedMetaVersions.isNotEmpty() && (now - cachedMetaFetchedAt) <= ttlCacheMs) {
            return cachedMetaVersions
        }
        return try {
            val snap = kotlinx.coroutines.withTimeoutOrNull(4_500L) {
                db.collection(META_COLLECTION).document(VERSIONS_DOC).get().await()
            } ?: throw java.util.concurrent.TimeoutException("meta/versions timeout")
            val result = mutableMapOf<String, Long>()
            snap.data?.forEach { (k, v) ->
                if (v is Number) result[k] = v.toLong()
            }
            cachedMetaVersions = result
            cachedMetaFetchedAt = System.currentTimeMillis()
            result
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn(TAG, "fetchMetaVersions failed, trying local Firestore cache: ${e.message}")
            try {
                val cachedSnap = kotlinx.coroutines.withTimeoutOrNull(2_000L) {
                    db.collection(META_COLLECTION).document(VERSIONS_DOC)
                        .get(Source.CACHE).await()
                }
                if (cachedSnap != null) {
                    val fallback = mutableMapOf<String, Long>()
                    cachedSnap.data?.forEach { (k, v) ->
                        if (v is Number) fallback[k] = v.toLong()
                    }
                    if (fallback.isNotEmpty()) {
                        cachedMetaVersions = fallback
                        return fallback
                    }
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (ignoredErr: Exception) {
                com.example.utils.SafeLog.warnHandled("FirestoreDeltaSyncManager", ignoredErr)
            }
            cachedMetaVersions
        }
    }

    suspend fun getDocumentCacheFirst(
        ref: DocumentReference,
        forceServer: Boolean = false
    ): DocumentSnapshot? {
        if (!forceServer) {
            val local = runCatching { ref.get(Source.CACHE).await() }.getOrNull()
            if (local != null && local.exists()) return local
        }
        return runCatching { ref.get().await() }.getOrNull()
    }

    suspend fun getQueryCacheFirst(
        query: Query,
        forceServer: Boolean = false
    ): QuerySnapshot? {
        if (!forceServer) {
            val local = runCatching { query.get(Source.CACHE).await() }.getOrNull()
            if (local != null && !local.isEmpty) return local
        }
        return runCatching { query.get().await() }.getOrNull()
    }

    fun extractRemoteVersion(meta: Map<String, Long>, key: String): RemoteVersionInfo {
        return RemoteVersionInfo(
            version = meta[versionField(key)] ?: 0L,
            fullVersion = meta[fullVersionField(key)] ?: 0L
        )
    }

    /**
     * Non-blocking counter increment on `meta/versions` using FieldValue.increment(1) + merge,
     * safe even if `meta/versions` does not exist yet or offline queued.
     */
    fun bumpVersion(
        db: FirebaseFirestore,
        key: String,
        includeFullRefresh: Boolean = false
    ) {
        if (key.isBlank()) return
        invalidateInMemoryMeta()
        val payload = hashMapOf<String, Any>(
            versionField(key) to FieldValue.increment(1L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeFullRefresh) {
            payload[fullVersionField(key)] = FieldValue.increment(1L)
        }
        db.collection(META_COLLECTION)
            .document(VERSIONS_DOC)
            .set(payload, SetOptions.merge())
            .addOnFailureListener { e ->
                com.example.utils.SafeLog.warn(TAG, "bumpVersion($key) failed: ${e.message}")
            }
    }

    fun mapCollectionToVersionKey(collection: String): String? = when (collection.trim()) {
        "categories" -> "categories"
        "cities" -> "cities"
        "providers" -> "providers"
        "stores" -> "stores"
        "properties" -> "properties"
        "banners" -> "banners"
        "custom_profile_tabs" -> "custom_profile_tabs"
        "color_themes" -> "color_themes"
        "products" -> "products"
        "job_listings" -> "job_listings"
        "jobs" -> "jobs"
        "ai_guides" -> "ai_guides"
        else -> null
    }

    fun bumpVersionForCollection(
        db: FirebaseFirestore,
        collection: String,
        includeFullRefresh: Boolean = false
    ) {
        mapCollectionToVersionKey(collection)?.let { key ->
            bumpVersion(db, key, includeFullRefresh)
        }
    }

    /**
     * Synchronizes a catalog collection using meta/versions + local cache + delta `updatedAt` query.
     */
    suspend fun <T : Any> syncCollection(
        db: FirebaseFirestore,
        cache: LocalAppCacheManager?,
        cacheKey: String,
        collectionName: String,
        clazz: Class<T>,
        limit: Long,
        metaVersions: Map<String, Long>,
        idSelector: (T) -> String,
        parser: (DocumentSnapshot) -> T?,
        sortAndFilter: (List<T>) -> List<T> = { it },
        forceFull: Boolean = false
    ): List<T> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val cachedItems = cache?.readTypedCache(cacheKey, clazz) ?: emptyList()
        val localMeta = cache?.getVersionMeta(cacheKey) ?: LocalAppCacheManager.VersionMeta()
        val remoteMeta = extractRemoteVersion(metaVersions, cacheKey)

        val strategy = decideSyncStrategy(
            localVersion = localMeta.version,
            localFullVersion = localMeta.fullVersion,
            remoteVersion = remoteMeta.version,
            remoteFullVersion = remoteMeta.fullVersion,
            lastSyncAt = localMeta.lastSyncAt,
            isCacheEmpty = cachedItems.isEmpty(),
            forceFull = forceFull
        )

        if (strategy == SyncStrategy.SKIP) {
            return@withContext sortAndFilter(cachedItems)
        }

        try {
            val now = System.currentTimeMillis()
            val finalList: List<T> = if (strategy == SyncStrategy.DELTA) {
                val threshold = (localMeta.lastSyncAt - CLOCK_SKEW_MARGIN_MS).coerceAtLeast(0L)
                val deltaSnap = kotlinx.coroutines.withTimeoutOrNull(7_000L) {
                    db.collection(collectionName)
                        .whereGreaterThan("updatedAt", threshold)
                        .limit(limit)
                        .get()
                        .await()
                } ?: throw java.util.concurrent.TimeoutException("delta sync timeout for $collectionName")
                val deltas = deltaSnap.documents.mapNotNull(parser)
                if (deltas.isEmpty() && remoteMeta.version > localMeta.version) {
                    // Version bumped on server but delta query returned 0 docs (missing updatedAt / clock skew):
                    // fetch full collection immediately so updates are never silently lost.
                    val fullSnap = kotlinx.coroutines.withTimeoutOrNull(8_000L) {
                        db.collection(collectionName).limit(limit).get().await()
                    } ?: throw java.util.concurrent.TimeoutException("full fallback timeout for $collectionName")
                    fullSnap.documents.mapNotNull(parser)
                } else {
                    mergeDeltaItems(cachedItems, deltas, idSelector, maxItems = limit.toInt().coerceAtLeast(1))
                }
            } else {
                val fullSnap = kotlinx.coroutines.withTimeoutOrNull(8_000L) {
                    db.collection(collectionName).limit(limit).get().await()
                } ?: throw java.util.concurrent.TimeoutException("full sync timeout for $collectionName")
                fullSnap.documents.mapNotNull(parser)
            }

            cache?.saveTypedCache(
                key = cacheKey,
                items = finalList,
                clazz = clazz,
                version = remoteMeta.version,
                fullVersion = remoteMeta.fullVersion,
                syncedAt = now
            )
            sortAndFilter(finalList)
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn(TAG, "syncCollection($collectionName, $strategy) failed, returning cache: ${e.message}")
            sortAndFilter(cachedItems)
        }
    }
}
