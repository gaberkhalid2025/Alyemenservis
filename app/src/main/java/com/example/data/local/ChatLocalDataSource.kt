package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.data.models.*
import com.example.utils.ChatCryptoManager
import com.example.utils.SafeLog
import com.example.utils.SecurityCryptoUtils
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * 🔒 ChatLocalDataSource
 * طبقة التخزين المحلي المشفرة والسريعة للمحادثات (Offline-First Local Engine)
 * - توفر تخزيناً مشفراً للرسائل الحساسة باستخدام SecurityCryptoUtils
 * - تدعم استرجاع وتحديث قنوات المحادثات والرسائل محلياً
 * - تدير طابور الرسائل المعلقة للإرسال في وضع عدم الاتصال (Offline Queue)
 * - تزامن التغييرات وتطلق إشعارات التدفق (Flows) للتحديث الفوري للواجهات
 */
class ChatLocalDataSource(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = appContext.getSharedPreferences("YS_Chat_Encrypted_Cache_v2026", Context.MODE_PRIVATE)
    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val chatDao: ChatDao by lazy { AppDatabase.getInstance(appContext).chatDao() }

    // Moshi Adapters
    private val channelsListAdapter = moshi.adapter<List<ChatChannel>>(
        Types.newParameterizedType(List::class.java, ChatChannel::class.java)
    )
    private val messagesListAdapter = moshi.adapter<List<ChatMessage>>(
        Types.newParameterizedType(List::class.java, ChatMessage::class.java)
    )
    private val presenceAdapter = moshi.adapter(UserPresence::class.java)

    // Memory Cache for ultra-fast UI rendering
    private val dataSourceScope = CoroutineScope(kotlinx.coroutines.SupervisorJob() + ioDispatcher)
    private val channelsMemoryCache = MutableStateFlow<List<ChatChannel>>(emptyList())
    private val messagesMemoryCache = ConcurrentHashMap<String, MutableStateFlow<List<ChatMessage>>>()
    private val presenceMemoryCache = ConcurrentHashMap<String, MutableStateFlow<UserPresence?>>()
    private val channelsMutex = Mutex()
    private val messagesMutex = Mutex()

    init {
        migrateLegacyChatData()
        dataSourceScope.launch {
            val initialChannels = getCachedChannelsInternal()
            if (channelsMemoryCache.value.isEmpty() && initialChannels.isNotEmpty()) {
                channelsMemoryCache.value = initialChannels
            }
        }
    }

    private fun migrateLegacyChatData() {
        ChatLocalCacheMaintenance.migrateLegacyChatData(appContext, prefs)
    }

    companion object {
        private const val KEY_CHANNELS = "KEY_CACHED_CHANNELS"
        private const val KEY_PREFIX_MESSAGES = "KEY_CHANNEL_MSGS_"
        private const val KEY_PREFIX_SYNC_TIME = "KEY_CHANNEL_SYNC_TIME_"
        private const val KEY_OFFLINE_PENDING_MSGS = "KEY_OFFLINE_PENDING_MSGS"
        private const val KEY_PREFIX_PRESENCE = "KEY_PRESENCE_"
        private const val MAX_CACHE_AGE_MILLIS = 30L * 24 * 60 * 60 * 1000 // 30 Days

        @Volatile
        private var INSTANCE: ChatLocalDataSource? = null

        fun getInstance(context: Context): ChatLocalDataSource {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ChatLocalDataSource(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    // ==========================================
    // 1. CHANNELS LOCAL OPERATIONS
    // ==========================================

    fun observeChannels(): Flow<List<ChatChannel>> = channelsMemoryCache.asStateFlow()

    suspend fun getChannels(): List<ChatChannel> = withContext(ioDispatcher) {
        getCachedChannelsInternal()
    }

    suspend fun getChannelById(channelId: String): ChatChannel? = withContext(ioDispatcher) {
        getCachedChannelsInternal().firstOrNull { it.id == channelId }
    }

    suspend fun saveChannels(channels: List<ChatChannel>) = withContext(ioDispatcher) {
        channelsMutex.withLock {
            saveChannelsInternal(channels)
        }
    }

    private suspend fun saveChannelsInternal(channels: List<ChatChannel>) {
        try {
            val strListAdapter = moshi.adapter<List<String>>(Types.newParameterizedType(List::class.java, String::class.java))
            val mapAdapter = moshi.adapter<Map<String, Int>>(Types.newParameterizedType(Map::class.java, String::class.java, Int::class.javaObjectType))
            val roomChannels = channels.map { it.toEncryptedRoomEntity(strListAdapter, mapAdapter) }
            chatDao.replaceAllChannelsAtomic(roomChannels)
        } catch (e: Exception) {
            SafeLog.warnHandled("ChatLocalDataSource", e)
        }
        channelsMemoryCache.value = channels
    }

    suspend fun saveOrUpdateChannel(channel: ChatChannel) = withContext(ioDispatcher) {
        channelsMutex.withLock {
            val current = getCachedChannelsInternal().toMutableList()
            val index = current.indexOfFirst { it.id == channel.id }
            if (index >= 0) {
                current[index] = channel
            } else {
                current.add(0, channel)
            }
            val sorted = current.sortedByDescending { it.lastMessageTime }
            saveChannelsInternal(sorted)
        }
    }

    suspend fun deleteChannel(channelId: String) = withContext(ioDispatcher) {
        channelsMutex.withLock {
            messagesMutex.withLock {
                try {
                    chatDao.deleteChannel(channelId)
                    chatDao.deleteMessagesByChannel(channelId)
                } catch (e: Exception) {
                    SafeLog.warnHandled("ChatLocalDataSource", e)
                }
                val current = getCachedChannelsInternal().filter { it.id != channelId }
                channelsMemoryCache.value = current
                prefs.edit()
                    .remove(KEY_PREFIX_SYNC_TIME + channelId)
                    .remove(KEY_PREFIX_MESSAGES + channelId)
                    .apply()
                messagesMemoryCache.remove(channelId)
            }
        }
    }

    suspend fun clearAllChannels() = withContext(ioDispatcher) {
        channelsMutex.withLock {
            messagesMutex.withLock {
                try {
                    chatDao.deleteAllChannels()
                    chatDao.deleteAllMessages()
                } catch (e: Exception) {
                    SafeLog.warnHandled("ChatLocalDataSource", e)
                }
                prefs.edit().clear().apply()
                channelsMemoryCache.value = emptyList()
                messagesMemoryCache.clear()
                presenceMemoryCache.clear()
            }
        }
    }

    private suspend fun getCachedChannelsInternal(): List<ChatChannel> {
        return try {
            val roomChannels = chatDao.getAllChannelsList()
            if (roomChannels.isNotEmpty()) {
                val strListAdapter = moshi.adapter<List<String>>(Types.newParameterizedType(List::class.java, String::class.java))
                val mapAdapter = moshi.adapter<Map<String, Int>>(Types.newParameterizedType(Map::class.java, String::class.java, Int::class.javaObjectType))
                roomChannels.map { it.toDecryptedDomainModel(strListAdapter, mapAdapter) }
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    // ==========================================
    // 2. MESSAGES LOCAL OPERATIONS (WITH ENCRYPTION)
    // ==========================================

    fun observeMessages(channelId: String): Flow<List<ChatMessage>> {
        val flow = messagesMemoryCache.getOrPut(channelId) {
            val stateFlow = MutableStateFlow<List<ChatMessage>>(emptyList())
            dataSourceScope.launch {
                val initial = getCachedMessagesInternal(channelId)
                if (stateFlow.value.isEmpty() && initial.isNotEmpty()) {
                    stateFlow.value = initial
                }
            }
            stateFlow
        }
        return flow.asStateFlow()
    }

    suspend fun getMessages(channelId: String): List<ChatMessage> = withContext(ioDispatcher) {
        getCachedMessagesInternal(channelId)
    }

    suspend fun saveMessages(channelId: String, messages: List<ChatMessage>) = withContext(ioDispatcher) {
        messagesMutex.withLock {
            val sorted = messages.sortedBy { it.timestamp }
            try {
                val roomMessages = sorted.map { it.toEncryptedRoomEntity(channelId) }
                chatDao.replaceMessagesForChannel(channelId, roomMessages)
            } catch (e: Exception) {
                SafeLog.warnHandled("ChatLocalDataSource", e)
            }

            // Persist full message metadata (replies, attachments, reactions, pins, edits)
            persistMessagesPrefsSnapshot(channelId, sorted)

            // Update in-memory stream
            val flow = messagesMemoryCache.getOrPut(channelId) { MutableStateFlow(emptyList()) }
            flow.value = sorted
        }
    }

    private fun persistMessagesPrefsSnapshot(channelId: String, sorted: List<ChatMessage>) {
        try {
            val bounded = if (sorted.size > 300) sorted.takeLast(300) else sorted
            val rawJson = messagesListAdapter.toJson(bounded)
            val encrypted = SecurityCryptoUtils.encrypt(rawJson)
            if (encrypted.isNotBlank()) {
                prefs.edit()
                    .putString(KEY_PREFIX_MESSAGES + channelId, encrypted)
                    .apply()
            }
        } catch (e: Exception) {
            SafeLog.warnHandled("ChatLocalDataSource", e)
        }
    }

    suspend fun insertOrUpdateMessage(message: ChatMessage) = withContext(ioDispatcher) {
        messagesMutex.withLock {
            insertOrUpdateMessageInternal(message)
        }
    }

    private suspend fun insertOrUpdateMessageInternal(message: ChatMessage) {
        var roomSucceeded = false
        try {
            chatDao.insertMessage(message.toEncryptedRoomEntity())
            roomSucceeded = true
        } catch (e: Exception) {
            SafeLog.warnHandled("ChatLocalDataSource", e)
        }
        if (!roomSucceeded) return
        val current = (messagesMemoryCache[message.channelId]?.value ?: getCachedMessagesInternal(message.channelId)).toMutableList()
        val index = current.indexOfFirst { it.id == message.id }
        if (index >= 0) {
            current[index] = message
        } else {
            current.add(message)
        }
        val sorted = current.sortedBy { it.timestamp }
        persistMessagesPrefsSnapshot(message.channelId, sorted)
        val flow = messagesMemoryCache.getOrPut(message.channelId) { MutableStateFlow(emptyList()) }
        flow.value = sorted
    }

    suspend fun updateMessageStatus(channelId: String, messageId: String, status: MessageStatus) = withContext(ioDispatcher) {
        messagesMutex.withLock {
            try {
                chatDao.updateMessageStatus(messageId, status.name)
            } catch (e: Exception) {
                SafeLog.warnHandled("ChatLocalDataSource", e)
            }
            val current = (messagesMemoryCache[channelId]?.value ?: getCachedMessagesInternal(channelId)).toMutableList()
            val index = current.indexOfFirst { it.id == messageId }
            if (index >= 0) {
                current[index] = current[index].copy(status = status)
                persistMessagesPrefsSnapshot(channelId, current)
                val flow = messagesMemoryCache.getOrPut(channelId) { MutableStateFlow(emptyList()) }
                flow.value = current
            }
        }
    }

    // [إصلاح نهائي] تحديث رابط الوسائط والحالة محلياً في الكاش و Room
    suspend fun updateMessageMediaUrl(channelId: String, messageId: String, downloadUrl: String, status: MessageStatus) = withContext(ioDispatcher) {
        messagesMutex.withLock {
            val current = (messagesMemoryCache[channelId]?.value ?: getCachedMessagesInternal(channelId)).toMutableList()
            val index = current.indexOfFirst { it.id == messageId }
            if (index >= 0) {
                val updatedMsg = current[index].copy(mediaUrl = downloadUrl, status = status, syncStatus = SyncStatus.SYNCED)
                current[index] = updatedMsg
                val flow = messagesMemoryCache.getOrPut(channelId) { MutableStateFlow(emptyList()) }
                flow.value = current
                try {
                    insertOrUpdateMessageInternal(updatedMsg)
                } catch (e: Exception) {
                    SafeLog.warnHandled("ChatLocalDataSource", e)
                }
            }
        }
    }

    suspend fun deleteMessage(channelId: String, messageId: String) = withContext(ioDispatcher) {
        messagesMutex.withLock {
            var roomSucceeded = false
            try {
                chatDao.deleteMessage(messageId)
                roomSucceeded = true
            } catch (e: Exception) {
                SafeLog.warnHandled("ChatLocalDataSource", e)
            }
            if (!roomSucceeded) return@withContext
            val current = (messagesMemoryCache[channelId]?.value ?: getCachedMessagesInternal(channelId)).filter { it.id != messageId }
            persistMessagesPrefsSnapshot(channelId, current)
            val flow = messagesMemoryCache.getOrPut(channelId) { MutableStateFlow(emptyList()) }
            flow.value = current
        }
    }

    suspend fun markMessagesAsRead(channelId: String, currentUserId: String) = withContext(ioDispatcher) {
        messagesMutex.withLock {
            val current = getCachedMessagesInternal(channelId).toMutableList()
            var modified = false
            for (i in current.indices) {
                val msg = current[i]
                if (msg.senderId != currentUserId && msg.status != MessageStatus.READ) {
                    current[i] = msg.copy(status = MessageStatus.READ)
                    try {
                        chatDao.updateMessageStatus(msg.id, MessageStatus.READ.name)
                    } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("ChatLocalDataSource", ignoredErr) }
                    modified = true
                }
            }
            if (modified) {
                persistMessagesPrefsSnapshot(channelId, current)
                val flow = messagesMemoryCache.getOrPut(channelId) { MutableStateFlow(emptyList()) }
                flow.value = current
            }
        }
    }

    private suspend fun getCachedMessagesInternal(channelId: String): List<ChatMessage> {
        return try {
            val rawSnapshot = prefs.getString(KEY_PREFIX_MESSAGES + channelId, null)
            if (!rawSnapshot.isNullOrBlank()) {
                val jsonPayload = if (rawSnapshot.trimStart().startsWith("[")) {
                    rawSnapshot
                } else {
                    try {
                        SecurityCryptoUtils.decrypt(rawSnapshot)
                    } catch (_: Exception) {
                        rawSnapshot
                    }
                }
                val parsed = try {
                    messagesListAdapter.fromJson(jsonPayload)
                } catch (_: Exception) {
                    null
                }
                if (!parsed.isNullOrEmpty()) {
                    return parsed.sortedBy { it.timestamp }
                }
            }
            val roomList = chatDao.getMessagesList(channelId)
            if (roomList.isNotEmpty()) {
                roomList.map { it.toDecryptedDomainModel(MessageStatus.SENT, SyncStatus.SYNCED) }
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    // ==========================================
    // 3. OFFLINE PENDING QUEUE OPERATIONS
    // ==========================================

    suspend fun queuePendingMessage(message: ChatMessage) = withContext(ioDispatcher) {
        val pendingMsg = message.copy(status = MessageStatus.PENDING, syncStatus = SyncStatus.PENDING_UPLOAD)
        insertOrUpdateMessage(pendingMsg)
    }

    suspend fun getPendingMessages(): List<ChatMessage> = withContext(ioDispatcher) {
        getPendingMessagesInternal()
    }

    suspend fun removePendingMessage(messageId: String) = withContext(ioDispatcher) {
        messagesMutex.withLock {
            try {
                chatDao.updateMessageSyncStatus(messageId, SyncStatus.SYNCED.name)
                chatDao.updateMessageStatus(messageId, MessageStatus.SENT.name)
                messagesMemoryCache.forEach { (_, flow) ->
                    val list = flow.value
                    val idx = list.indexOfFirst { it.id == messageId }
                    if (idx >= 0) {
                        val updated = list.toMutableList()
                        updated[idx] = updated[idx].copy(
                            status = MessageStatus.SENT,
                            syncStatus = SyncStatus.SYNCED
                        )
                        flow.value = updated
                    }
                }
            } catch (e: Exception) {
                SafeLog.warnHandled("ChatLocalDataSource", e)
            }
        }
    }

    private suspend fun getPendingMessagesInternal(): List<ChatMessage> {
        return try {
            val roomPending = chatDao.getPendingMessagesList(SyncStatus.PENDING_UPLOAD.name, MessageStatus.PENDING.name)
            roomPending.map { it.toDecryptedDomainModel(MessageStatus.PENDING, SyncStatus.PENDING_UPLOAD) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    // ==========================================
    // 4. PRESENCE LOCAL OPERATIONS
    // ==========================================

    fun observeUserPresence(userId: String): Flow<UserPresence?> =
        ChatLocalCacheMaintenance.observeUserPresence(
            userId = userId,
            prefs = prefs,
            keyPrefixPresence = KEY_PREFIX_PRESENCE,
            presenceAdapter = presenceAdapter,
            presenceMemoryCache = presenceMemoryCache
        )

    suspend fun saveUserPresence(presence: UserPresence) = withContext(ioDispatcher) {
        ChatLocalCacheMaintenance.saveUserPresence(
            presence = presence,
            prefs = prefs,
            keyPrefixPresence = KEY_PREFIX_PRESENCE,
            presenceAdapter = presenceAdapter,
            presenceMemoryCache = presenceMemoryCache
        )
    }

    // ==========================================
    // 5. DELTA SYNC METADATA & CACHE MANAGEMENT
    // ==========================================

    suspend fun getLastSyncTimestamp(channelId: String): Long = withContext(ioDispatcher) {
        prefs.getLong(KEY_PREFIX_SYNC_TIME + channelId, 0L)
    }

    suspend fun setLastSyncTimestamp(channelId: String, timestamp: Long) = withContext(ioDispatcher) {
        prefs.edit().putLong(KEY_PREFIX_SYNC_TIME + channelId, timestamp).apply()
    }

    /**
     * تنظيف الكاش القديم (أقدم من 30 يوماً) لتوفير الذاكرة والمساحة
     */
    suspend fun pruneStaleCache() = withContext(ioDispatcher) {
        ChatLocalCacheMaintenance.pruneStaleCache(
            prefs = prefs,
            chatDao = chatDao,
            channels = getCachedChannelsInternal(),
            messagesMemoryCache = messagesMemoryCache,
            keyPrefixSyncTime = KEY_PREFIX_SYNC_TIME,
            keyPrefixMessages = KEY_PREFIX_MESSAGES,
            maxCacheAgeMillis = MAX_CACHE_AGE_MILLIS
        )
    }

    /**
     * Cleans up the coroutine scope when the data source is no longer required.
     */
    fun close() {
        dataSourceScope.cancel()
    }
}
