package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import org.json.JSONArray
import org.json.JSONObject

/**
 * 📦 Local App Cache Manager & Offline Sync Storage Engine
 * Solves offline caching, fast local rendering, queued sync operations,
 * version-tracked delta sync metadata, and automatic cache pruning.
 */
@Singleton
class LocalAppCacheManager @Inject constructor(
    @ApplicationContext context: Context
) {

    val prefs: SharedPreferences = context.getSharedPreferences("YS_Local_App_Cache_v2026", Context.MODE_PRIVATE)
    val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    data class VersionMeta(
        val version: Long = 0L,
        val fullVersion: Long = 0L,
        val lastSyncAt: Long = 0L
    )

    companion object {
        private const val CACHE_TTL_MS = 12L * 60L * 60L * 1000L // 12 hours TTL for legacy time-based caches
        private const val META_PREFIX = "DELTA_META_"

        fun deterministicOfflineActionId(item: JSONObject): String {
            val rawId = item.optString("id").trim()
            if (rawId.isNotEmpty()) return rawId
            val fingerprint = "${item.optString("type")}|${item.optString("createdAt")}|${item.optString("payloadJson")}"
            val digest = java.security.MessageDigest.getInstance("SHA-256")
                .digest(fingerprint.toByteArray(Charsets.UTF_8))
            val hex = digest.take(8).joinToString("") { String.format(java.util.Locale.US, "%02x", it) }
            return "h_$hex"
        }
        private const val DATA_PREFIX = "DELTA_DATA_"

        @Volatile
        private var sharedInstance: LocalAppCacheManager? = null

        @Volatile
        private var sharedAppContextRef: Context? = null

        fun getShared(context: Context): LocalAppCacheManager {
            val appCtx = context.applicationContext ?: context
            val current = sharedInstance
            if (current != null && sharedAppContextRef === appCtx) {
                return current
            }
            return synchronized(this) {
                val rechecked = sharedInstance
                if (rechecked != null && sharedAppContextRef === appCtx) {
                    rechecked
                } else {
                    LocalAppCacheManager(appCtx).also {
                        sharedInstance = it
                        sharedAppContextRef = appCtx
                    }
                }
            }
        }
    }

    private fun saveWithTimestamp(dataKey: String, timeKey: String, rawJsonString: String) {
        if (rawJsonString.isBlank()) return
        prefs.edit()
            .putString(dataKey, rawJsonString)
            .putLong(timeKey, System.currentTimeMillis())
            .apply()
    }

    private fun readIfFresh(dataKey: String, timeKey: String): String {
        val savedAt = prefs.getLong(timeKey, 0L)
        if (savedAt <= 0L || System.currentTimeMillis() - savedAt > CACHE_TTL_MS) {
            return "[]"
        }
        return prefs.getString(dataKey, "[]") ?: "[]"
    }

    // =====================================================
    // Versioned Delta-Sync Typed Cache (0 reads on cache hit)
    // =====================================================

    fun getVersionMeta(key: String): VersionMeta {
        return VersionMeta(
            version = prefs.getLong("${META_PREFIX}${key}_v", 0L),
            fullVersion = prefs.getLong("${META_PREFIX}${key}_fv", 0L),
            lastSyncAt = prefs.getLong("${META_PREFIX}${key}_ts", 0L)
        )
    }

    fun <T> saveTypedCache(
        key: String,
        items: List<T>,
        clazz: Class<T>,
        version: Long,
        fullVersion: Long,
        syncedAt: Long = System.currentTimeMillis()
    ) {
        try {
            val type = Types.newParameterizedType(List::class.java, clazz)
            val adapter = moshi.adapter<List<T>>(type)
            val json = adapter.toJson(items) ?: "[]"
            prefs.edit()
                .putString("${DATA_PREFIX}$key", json)
                .putLong("${META_PREFIX}${key}_v", version)
                .putLong("${META_PREFIX}${key}_fv", fullVersion)
                .putLong("${META_PREFIX}${key}_ts", syncedAt)
                .apply()
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("LocalAppCacheManager", ignoredErr) }
    }

    fun <T> readTypedCache(key: String, clazz: Class<T>): List<T> {
        return try {
            val raw = prefs.getString("${DATA_PREFIX}$key", null)
            if (raw.isNullOrBlank() || raw == "[]") return emptyList()
            val type = Types.newParameterizedType(List::class.java, clazz)
            val adapter = moshi.adapter<List<T>>(type)
            adapter.fromJson(raw) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun <T> saveSingletonCache(
        key: String,
        value: T,
        clazz: Class<T>,
        version: Long,
        fullVersion: Long,
        syncedAt: Long = System.currentTimeMillis()
    ) {
        try {
            val adapter = moshi.adapter(clazz)
            val json = adapter.toJson(value) ?: return
            prefs.edit()
                .putString("${DATA_PREFIX}$key", json)
                .putLong("${META_PREFIX}${key}_v", version)
                .putLong("${META_PREFIX}${key}_fv", fullVersion)
                .putLong("${META_PREFIX}${key}_ts", syncedAt)
                .apply()
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("LocalAppCacheManager", ignoredErr) }
    }

    fun <T> readSingletonCache(key: String, clazz: Class<T>): T? {
        return try {
            val raw = prefs.getString("${DATA_PREFIX}$key", null)
            if (raw.isNullOrBlank()) return null
            moshi.adapter(clazz).fromJson(raw)
        } catch (_: Exception) {
            null
        }
    }

    fun saveRawStringCache(
        key: String,
        value: String,
        version: Long,
        fullVersion: Long,
        syncedAt: Long = System.currentTimeMillis()
    ) {
        prefs.edit()
            .putString("${DATA_PREFIX}$key", value)
            .putLong("${META_PREFIX}${key}_v", version)
            .putLong("${META_PREFIX}${key}_fv", fullVersion)
            .putLong("${META_PREFIX}${key}_ts", syncedAt)
            .apply()
    }

    fun readRawStringCache(key: String): String? = prefs.getString("${DATA_PREFIX}$key", null)

    fun invalidateVersionMeta(key: String) {
        prefs.edit()
            .putLong("${META_PREFIX}${key}_v", -1L)
            .putLong("${META_PREFIX}${key}_ts", 0L)
            .apply()
    }

    // 1. Save & Load Cached Providers (12h TTL, AES-GCM encrypted)
    fun saveProvidersCache(rawJsonString: String) {
        val payload = if (rawJsonString.isBlank() || com.example.utils.SecurityCryptoUtils.isEncryptedPayload(rawJsonString)) {
            rawJsonString
        } else {
            com.example.utils.SecurityCryptoUtils.encrypt(rawJsonString).ifBlank { rawJsonString }
        }
        saveWithTimestamp("KEY_PROVIDERS_CACHE", "KEY_PROVIDERS_TIME", payload)
    }

    fun getProvidersCacheRaw(): String {
        val raw = readIfFresh("KEY_PROVIDERS_CACHE", "KEY_PROVIDERS_TIME")
        if (raw.isBlank() || raw.trimStart().startsWith("[")) return raw
        return if (com.example.utils.SecurityCryptoUtils.isEncryptedPayload(raw)) {
            com.example.utils.SecurityCryptoUtils.decrypt(raw).ifBlank { "[]" }
        } else {
            raw
        }
    }

    // 2. Save & Load Cached Stores (12h TTL, AES-GCM encrypted)
    fun saveStoresCache(rawJsonString: String) {
        val payload = if (rawJsonString.isBlank() || com.example.utils.SecurityCryptoUtils.isEncryptedPayload(rawJsonString)) {
            rawJsonString
        } else {
            com.example.utils.SecurityCryptoUtils.encrypt(rawJsonString).ifBlank { rawJsonString }
        }
        saveWithTimestamp("KEY_STORES_CACHE", "KEY_STORES_TIME", payload)
    }

    fun getStoresCacheRaw(): String {
        val raw = readIfFresh("KEY_STORES_CACHE", "KEY_STORES_TIME")
        if (raw.isBlank() || raw.trimStart().startsWith("[")) return raw
        return if (com.example.utils.SecurityCryptoUtils.isEncryptedPayload(raw)) {
            com.example.utils.SecurityCryptoUtils.decrypt(raw).ifBlank { "[]" }
        } else {
            raw
        }
    }

    // 3. Bookings Cache -> Delegated exclusively to Room Database (AppDatabase.bookingDao())
    init {
        if (prefs.contains("KEY_BOOKINGS_CACHE") || prefs.contains("KEY_BOOKINGS_TIME")) {
            prefs.edit().remove("KEY_BOOKINGS_CACHE").remove("KEY_BOOKINGS_TIME").apply()
        }
    }

    fun saveOffersCache(rawJsonString: String) {
        saveWithTimestamp("KEY_OFFERS_CACHE", "KEY_OFFERS_TIME", rawJsonString)
    }

    fun getOffersCacheRaw(): String {
        return readIfFresh("KEY_OFFERS_CACHE", "KEY_OFFERS_TIME")
    }

    fun getOffersCacheTime(): Long {
        return prefs.getLong("KEY_OFFERS_TIME", 0L)
    }

    // 4. Save & Load Cached Categories (12h TTL)
    fun saveCategoriesCache(rawJsonString: String) {
        saveWithTimestamp("KEY_CATEGORIES_CACHE", "KEY_CATEGORIES_TIME", rawJsonString)
    }

    fun getCategoriesCacheRaw(): String {
        return readIfFresh("KEY_CATEGORIES_CACHE", "KEY_CATEGORIES_TIME")
    }

    // 4.1 Save & Load Cached Jobs (12h TTL)
    fun saveJobsCache(ownerId: String, rawJsonString: String) {
        val key = ownerId.trim()
        if (key.isBlank()) return
        saveWithTimestamp("KEY_JOBS_CACHE_$key", "KEY_JOBS_TIME_$key", rawJsonString)
    }

    fun getJobsCacheRaw(ownerId: String): String {
        val key = ownerId.trim()
        if (key.isBlank()) return "[]"
        return readIfFresh("KEY_JOBS_CACHE_$key", "KEY_JOBS_TIME_$key")
    }

    // 4.2 Save & Load Cached Doctors (12h TTL)
    fun saveDoctorsCache(ownerId: String, rawJsonString: String) {
        val key = ownerId.trim()
        if (key.isBlank()) return
        saveWithTimestamp("KEY_DOCTORS_CACHE_$key", "KEY_DOCTORS_TIME_$key", rawJsonString)
    }

    fun getDoctorsCacheRaw(ownerId: String): String {
        val key = ownerId.trim()
        if (key.isBlank()) return "[]"
        return readIfFresh("KEY_DOCTORS_CACHE_$key", "KEY_DOCTORS_TIME_$key")
    }

    // 5. Offline Queue Operations (When user creates booking or sends message offline)
    data class OfflineSyncAction(
        val id: String = java.util.UUID.randomUUID().toString(),
        val type: String, // "CREATE_BOOKING", "UPDATE_PROFILE", "SEND_MESSAGE"
        val payloadJson: String,
        val createdAt: Long = System.currentTimeMillis()
    )

    @Synchronized
    fun queueOfflineAction(action: OfflineSyncAction) {
        val currentQueue = getOfflineQueueRaw()
        try {
            val jsonArray = try {
                JSONArray(currentQueue)
            } catch (_: Exception) {
                JSONArray()
            }
            val obj = JSONObject().apply {
                put("id", action.id)
                put("type", action.type)
                put("payloadJson", action.payloadJson)
                put("createdAt", action.createdAt)
            }
            jsonArray.put(obj)
            prefs.edit().putString("KEY_OFFLINE_QUEUE", jsonArray.toString()).apply()
        } catch (e: Exception) {
            com.example.utils.SafeLog.warnHandled("LocalAppCacheManager", e)
        }
    }

    @Synchronized
    fun getOfflineQueueRaw(): String {
        return prefs.getString("KEY_OFFLINE_QUEUE", "[]") ?: "[]"
    }

    @Synchronized
    fun clearOfflineQueue() {
        prefs.edit().remove("KEY_OFFLINE_QUEUE").apply()
    }

    @Synchronized
    fun removeOfflineActions(processedIds: Set<String>) {
        if (processedIds.isEmpty()) return
        try {
            val arr = JSONArray(getOfflineQueueRaw())
            val remaining = JSONArray()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val fallbackId = deterministicOfflineActionId(obj)
                if (id !in processedIds && fallbackId !in processedIds) {
                    remaining.put(obj)
                }
            }
            if (remaining.length() == 0) {
                prefs.edit().remove("KEY_OFFLINE_QUEUE").apply()
            } else {
                prefs.edit().putString("KEY_OFFLINE_QUEUE", remaining.toString()).apply()
            }
        } catch (e: Exception) {
            // Leave queue intact on parse error
            com.example.utils.SafeLog.warnHandled("LocalAppCacheManager", e)
        }
    }

    // 6. Automatic Cache Pruning (Removes cached data older than 30 days)
    @Synchronized
    fun pruneStaleCache() {
        val now = System.currentTimeMillis()
        val thirtyDaysMs = 30L * 24 * 60 * 60 * 1000
        val editor = prefs.edit()
        var modified = false

        val cachePairs = listOf(
            "KEY_PROVIDERS_CACHE" to "KEY_PROVIDERS_TIME",
            "KEY_STORES_CACHE" to "KEY_STORES_TIME",
            "KEY_OFFERS_CACHE" to "KEY_OFFERS_TIME",
            "KEY_CATEGORIES_CACHE" to "KEY_CATEGORIES_TIME"
        )

        for ((cacheKey, timeKey) in cachePairs) {
            val savedTime = prefs.getLong(timeKey, 0L)
            if (savedTime > 0L && now - savedTime > thirtyDaysMs) {
                editor.remove(cacheKey).remove(timeKey)
                modified = true
            }
        }

        if (modified) {
            editor.apply()
        }
    }
}
