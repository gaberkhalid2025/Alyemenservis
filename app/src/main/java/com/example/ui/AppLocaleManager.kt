package com.example.ui

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * LocaleManager: Centralized Localization System
 * Synchronizes selected language locally (SharedPreferences) and remotely (Firestore).
 * Uses cache-first + 24h TTL fetch for app_translations to minimize Firebase Spark free-tier reads.
 */
object LocaleManager {
    private const val PREFS_NAME = "yemen_service_prefs"
    private const val KEY_LANG = "app_language"
    private const val KEY_TRANS_SYNC_MS = "app_translations_last_sync_ms"
    private const val KEY_TRANS_CACHE_JSON = "app_translations_cache_json"
    private const val TRANS_TTL_MS = 24L * 60L * 60L * 1000L

    private val _currentLang = MutableStateFlow("ar")
    val currentLang: StateFlow<String> = _currentLang.asStateFlow()

    private val _dynamicTranslations = MutableStateFlow<Map<String, String>>(emptyMap())
    val dynamicTranslations: StateFlow<Map<String, String>> = _dynamicTranslations.asStateFlow()

    @Volatile
    private var translationsFetchedThisProcess = false

    fun init(context: Context) {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedLang = sp.getString(KEY_LANG, "ar") ?: "ar"
        _currentLang.value = if (savedLang == "en") "en" else "ar"

        // Hydrate cached dynamic translations immediately (0 Firestore reads)
        val cachedJson = sp.getString(KEY_TRANS_CACHE_JSON, null)
        if (!cachedJson.isNullOrBlank() && _dynamicTranslations.value.isEmpty()) {
            try {
                val obj = org.json.JSONObject(cachedJson)
                val map = mutableMapOf<String, String>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optString(k, "")
                    if (v.isNotEmpty()) map[k] = v
                }
                if (map.isNotEmpty()) _dynamicTranslations.value = map
            } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("AppLocaleManager", ignoredErr) }
        }

        fetchFirestoreTranslationsWithTtl(context, sp)
    }

    fun setLanguage(context: Context, langCode: String) {
        val cleanCode = if (langCode == "en") "en" else "ar"
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prevLang = sp.getString(KEY_LANG, "ar") ?: "ar"
        _currentLang.value = cleanCode
        sp.edit().putString(KEY_LANG, cleanCode).apply()

        try {
            val locale = java.util.Locale(cleanCode)
            java.util.Locale.setDefault(locale)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                val localeManager = context.getSystemService(android.app.LocaleManager::class.java)
                val currentTags = localeManager?.applicationLocales?.toLanguageTags().orEmpty()
                if (!currentTags.startsWith(cleanCode)) {
                    localeManager?.applicationLocales = android.os.LocaleList(locale)
                }
            }
            val res = context.resources
            val config = res.configuration
            config.setLocale(locale)
            @Suppress("DEPRECATION")
            res.updateConfiguration(config, res.displayMetrics)
        } catch (e: Throwable) {
            com.example.utils.SafeLog.error("AppLocalization", "Failed to apply system app locale: ${e.message}", e)
        }

        // Sync with Firestore only when changed by an authenticated non-guest user (Spark quota protection)
        if (cleanCode != prevLang) {
            try {
                val fbUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                val userId = sp.getString("user_id", "guest") ?: "guest"
                if (fbUser != null && !fbUser.isAnonymous && userId.isNotEmpty() && userId != "guest" && !userId.startsWith("USR_GUEST_")) {
                    val decId = try { com.example.utils.SecurityCryptoUtils.decrypt(userId) } catch (e: Exception) { userId }
                    if (decId.isNotBlank() && decId != "guest" && !decId.startsWith("USR_GUEST_")) {
                        FirebaseFirestore.getInstance()
                            .collection("registered_users").document(decId)
                            .update("preferredLanguage", cleanCode)
                    }
                }
            } catch (e: Exception) {
                com.example.utils.SafeLog.error("AppLocalization", "Failed to sync language to Firestore: ${e.message}", e)
            }
        }
    }

    fun toggleLanguage(context: Context): String {
        val newLang = if (_currentLang.value == "ar") "en" else "ar"
        setLanguage(context, newLang)
        return newLang
    }

    fun getString(key: String, fallback: String): String {
        val customMap = _dynamicTranslations.value
        val lang = _currentLang.value
        val fullKey = "${lang}_$key"
        return customMap[fullKey] ?: customMap[key] ?: fallback
    }

    private fun fetchFirestoreTranslationsWithTtl(context: Context, sp: android.content.SharedPreferences, force: Boolean = false) {
        if (!force && translationsFetchedThisProcess) return
        val lastSyncMs = sp.getLong(KEY_TRANS_SYNC_MS, 0L)
        val nowMs = System.currentTimeMillis()
        if (!force && lastSyncMs > 0L && (nowMs - lastSyncMs) < TRANS_TTL_MS) {
            translationsFetchedThisProcess = true
            return
        }
        translationsFetchedThisProcess = true
        try {
            val docRef = FirebaseFirestore.getInstance().collection("settings").document("app_translations")
            // Cache-first read (0 network reads on Spark)
            docRef.get(com.google.firebase.firestore.Source.CACHE).addOnSuccessListener { snap ->
                applyTranslationsSnapshot(snap, sp, persistTimestamp = false)
            }
            // One-time server refresh max once per 24h instead of permanent live listener
            docRef.get(com.google.firebase.firestore.Source.SERVER).addOnSuccessListener { snap ->
                applyTranslationsSnapshot(snap, sp, persistTimestamp = true)
            }.addOnFailureListener { error ->
                com.example.utils.SafeLog.warn("AppLocalization", "Translations TTL refresh skipped: ${error.message}")
            }
        } catch (e: Exception) {
            com.example.utils.SafeLog.error("AppLocalization", "Failed to fetch translations: ${e.message}", e)
        }
    }

    private fun applyTranslationsSnapshot(
        snapshot: com.google.firebase.firestore.DocumentSnapshot?,
        sp: android.content.SharedPreferences,
        persistTimestamp: Boolean
    ) {
        if (persistTimestamp) {
            sp.edit().putLong(KEY_TRANS_SYNC_MS, System.currentTimeMillis()).apply()
        }
        if (snapshot != null && snapshot.exists()) {
            val data = snapshot.data
            if (data != null) {
                val map = mutableMapOf<String, String>()
                val json = org.json.JSONObject()
                data.forEach { (k, v) ->
                    if (v is String) {
                        map[k] = v
                        json.put(k, v)
                    }
                }
                if (map.isNotEmpty()) {
                    _dynamicTranslations.value = map
                    sp.edit().putString(KEY_TRANS_CACHE_JSON, json.toString()).apply()
                }
            }
        }
    }

    fun updateFirestoreTranslations(translationsMap: Map<String, String>, onComplete: (Boolean) -> Unit) {
        try {
            val db = FirebaseFirestore.getInstance()
            db.collection("settings").document("app_translations")
                .set(translationsMap, com.google.firebase.firestore.SetOptions.merge())
                .addOnSuccessListener { onComplete(true) }
                .addOnFailureListener { onComplete(false) }
        } catch (e: Exception) {
            onComplete(false)
        }
    }

    fun close() {
        translationsFetchedThisProcess = false
    }

    fun stopListening() = close()
}
