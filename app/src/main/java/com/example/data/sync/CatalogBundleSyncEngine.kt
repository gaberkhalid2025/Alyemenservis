package com.example.data.sync

import android.util.Log
import com.example.data.LocalAppCacheManager
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * 🥈 الطبقة 2: CatalogBundleSyncEngine
 * مزامنة الحزم التجميعية (1 قراءة لـ ~1000 مستند من catalogs/{bundleId})
 * عند التشغيل البارد أو التحديث الكامل (_full_v)، مع دمج Delta للتحديثات الجزئية.
 */
object CatalogBundleSyncEngine {

    private const val TAG = "CatalogBundleSync"
    const val BUNDLES_COLLECTION = "catalogs"

    fun <T> parseBundleJson(moshi: Moshi, rawJson: String?, clazz: Class<T>): List<T> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return try {
            val type = Types.newParameterizedType(List::class.java, clazz)
            val adapter = moshi.adapter<List<T>>(type)
            adapter.fromJson(rawJson) ?: emptyList()
        } catch (e: Exception) {
            Log.w(TAG, "parseBundleJson(${clazz.simpleName}) failed: ${e.message}")
            emptyList()
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> parseBundleDocument(
        moshi: Moshi,
        doc: DocumentSnapshot,
        clazz: Class<T>
    ): List<T> {
        if (!doc.exists()) return emptyList()
        return try {
            val payloadJson = doc.getString("payloadJson")
            if (!payloadJson.isNullOrBlank()) {
                val parsed = parseBundleJson(moshi, payloadJson, clazz)
                if (parsed.isNotEmpty()) return parsed
            }
            val rawItems = doc.get("items")
            if (rawItems is List<*>) {
                val listType = Types.newParameterizedType(List::class.java, Any::class.java)
                val rawAdapter = moshi.adapter<List<Any>>(listType)
                val encoded = rawAdapter.toJson(rawItems.filterNotNull())
                return parseBundleJson(moshi, encoded, clazz)
            }
            emptyList()
        } catch (e: Exception) {
            Log.w(TAG, "parseBundleDocument(${doc.id}) failed: ${e.message}")
            emptyList()
        }
    }

    suspend fun <T : Any> syncWithBundleFallback(
        db: FirebaseFirestore,
        cache: LocalAppCacheManager?,
        cacheKey: String,
        bundleId: String = cacheKey,
        collectionName: String = cacheKey,
        clazz: Class<T>,
        limit: Long,
        metaVersions: Map<String, Long>,
        idSelector: (T) -> String,
        parser: (DocumentSnapshot) -> T?,
        sortAndFilter: (List<T>) -> List<T> = { it },
        forceFull: Boolean = false
    ): List<T> = withContext(Dispatchers.IO) {
        val cachedItems = cache?.readTypedCache(cacheKey, clazz) ?: emptyList()
        val localMeta = cache?.getVersionMeta(cacheKey) ?: LocalAppCacheManager.VersionMeta()
        val remoteMeta = FirestoreDeltaSyncManager.extractRemoteVersion(metaVersions, cacheKey)

        val strategy = FirestoreDeltaSyncManager.decideSyncStrategy(
            localVersion = localMeta.version,
            localFullVersion = localMeta.fullVersion,
            remoteVersion = remoteMeta.version,
            remoteFullVersion = remoteMeta.fullVersion,
            lastSyncAt = localMeta.lastSyncAt,
            isCacheEmpty = cachedItems.isEmpty(),
            forceFull = forceFull
        )

        if (strategy == FirestoreDeltaSyncManager.SyncStrategy.SKIP) {
            return@withContext sortAndFilter(cachedItems)
        }

        if (!forceFull && strategy == FirestoreDeltaSyncManager.SyncStrategy.FULL && cache != null) {
            val bundleItems = try {
                val bundleDoc = kotlinx.coroutines.withTimeoutOrNull(5_000L) {
                    db.collection(BUNDLES_COLLECTION).document(bundleId).get().await()
                } ?: throw java.util.concurrent.TimeoutException("bundle timeout for $bundleId")
                val bundleVersion = bundleDoc.getLong("version") ?: -1L
                val bundleFullVersion = bundleDoc.getLong("fullVersion") ?: -1L
                val isBundleFresh = bundleDoc.exists() &&
                    bundleFullVersion == remoteMeta.fullVersion &&
                    (remoteMeta.version <= 0L || bundleVersion >= remoteMeta.version)
                if (isBundleFresh) {
                    val chunkCount = (bundleDoc.getLong("chunkCount") ?: 1L).toInt()
                    if (chunkCount > 1) {
                        val chunksSnap = kotlinx.coroutines.withTimeoutOrNull(8_000L) {
                            db.collection(BUNDLES_COLLECTION).document(bundleId)
                                .collection("chunks")
                                .orderBy("index")
                                .get()
                                .await()
                        } ?: throw java.util.concurrent.TimeoutException("bundle chunks timeout for $bundleId")
                        if (chunksSnap.size() >= chunkCount) {
                            chunksSnap.documents.flatMap { chunkDoc ->
                                parseBundleDocument(cache.moshi, chunkDoc, clazz)
                            }
                        } else {
                            emptyList()
                        }
                    } else {
                        parseBundleDocument(cache.moshi, bundleDoc, clazz)
                    }
                } else {
                    com.example.utils.SafeLog.debug(
                        TAG,
                        "Skipping stale/unversioned bundle ($bundleId): bundle(v=$bundleVersion, full=$bundleFullVersion) vs remote(v=${remoteMeta.version}, full=${remoteMeta.fullVersion})"
                    )
                    emptyList()
                }
            } catch (e: Exception) {
                com.example.utils.SafeLog.warnHandled(TAG, e)
                emptyList()
            }
            if (bundleItems.isNotEmpty()) {
                val now = System.currentTimeMillis()
                cache.saveTypedCache(
                    key = cacheKey,
                    items = bundleItems,
                    clazz = clazz,
                    version = remoteMeta.version,
                    fullVersion = remoteMeta.fullVersion,
                    syncedAt = now
                )
                return@withContext sortAndFilter(bundleItems)
            }
        }

        FirestoreDeltaSyncManager.syncCollection(
            db = db,
            cache = cache,
            cacheKey = cacheKey,
            collectionName = collectionName,
            clazz = clazz,
            limit = limit,
            metaVersions = metaVersions,
            idSelector = idSelector,
            parser = parser,
            sortAndFilter = sortAndFilter,
            forceFull = forceFull
        )
    }
}
