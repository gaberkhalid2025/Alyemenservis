package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.data.models.ChatChannel
import com.example.data.models.ChatMessage
import com.example.data.models.UserPresence
import com.example.utils.SafeLog
import com.squareup.moshi.JsonAdapter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

internal object ChatLocalCacheMaintenance {

    fun migrateLegacyChatData(appContext: Context, prefs: SharedPreferences) {
        try {
            val legacyPrefs = appContext.getSharedPreferences("YS_Chat_Cache_Legacy", Context.MODE_PRIVATE)
            val legacyKeys = legacyPrefs.all
            if (legacyKeys.isNotEmpty()) {
                val editor = prefs.edit()
                for ((key, value) in legacyKeys) {
                    if (value is String && !prefs.contains(key)) {
                        editor.putString(key, value)
                    }
                }
                editor.apply()
                legacyPrefs.edit().clear().apply()
            }
        } catch (e: Exception) {
            SafeLog.warnHandled("ChatLocalDataSource", e)
        }
    }

    fun observeUserPresence(
        userId: String,
        prefs: SharedPreferences,
        keyPrefixPresence: String,
        presenceAdapter: JsonAdapter<UserPresence>,
        presenceMemoryCache: ConcurrentHashMap<String, MutableStateFlow<UserPresence?>>
    ): Flow<UserPresence?> {
        val flow = presenceMemoryCache.getOrPut(userId) {
            val cached = getCachedPresenceInternal(userId, prefs, keyPrefixPresence, presenceAdapter)
            MutableStateFlow(cached)
        }
        return flow.asStateFlow()
    }

    fun saveUserPresence(
        presence: UserPresence,
        prefs: SharedPreferences,
        keyPrefixPresence: String,
        presenceAdapter: JsonAdapter<UserPresence>,
        presenceMemoryCache: ConcurrentHashMap<String, MutableStateFlow<UserPresence?>>
    ) {
        val json = presenceAdapter.toJson(presence)
        prefs.edit().putString(keyPrefixPresence + presence.userId, json).apply()
        val flow = presenceMemoryCache.getOrPut(presence.userId) { MutableStateFlow(null) }
        flow.value = presence
    }

    private fun getCachedPresenceInternal(
        userId: String,
        prefs: SharedPreferences,
        keyPrefixPresence: String,
        presenceAdapter: JsonAdapter<UserPresence>
    ): UserPresence? {
        val raw = prefs.getString(keyPrefixPresence + userId, null) ?: return null
        return try {
            presenceAdapter.fromJson(raw)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun pruneStaleCache(
        prefs: SharedPreferences,
        chatDao: ChatDao,
        channels: List<ChatChannel>,
        messagesMemoryCache: ConcurrentHashMap<String, MutableStateFlow<List<ChatMessage>>>,
        keyPrefixSyncTime: String,
        keyPrefixMessages: String,
        maxCacheAgeMillis: Long
    ) {
        try {
            val now = System.currentTimeMillis()
            val activeChannelIds = channels.map { it.id }.toSet()

            val allKeys = prefs.all.keys
            val editor = prefs.edit()
            var modified = false

            for (key in allKeys) {
                if (key.startsWith(keyPrefixSyncTime)) {
                    val channelId = key.removePrefix(keyPrefixSyncTime)
                    val lastSync = prefs.getLong(key, 0L)
                    if (!activeChannelIds.contains(channelId) && (now - lastSync > maxCacheAgeMillis)) {
                        editor.remove(key)
                        editor.remove(keyPrefixMessages + channelId)
                        messagesMemoryCache.remove(channelId)
                        modified = true
                    }
                }
            }

            if (modified) {
                editor.apply()
            }
            chatDao.deleteStaleMessages(now - maxCacheAgeMillis)
        } catch (e: Exception) {
            SafeLog.warnHandled("ChatLocalDataSource", e)
        }
    }
}
