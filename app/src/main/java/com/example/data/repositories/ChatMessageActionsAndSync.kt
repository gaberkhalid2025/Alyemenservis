package com.example.data.repositories

import com.example.data.models.ChatMessage
import com.example.utils.AppError
import com.example.utils.AppResult
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

internal suspend fun ChatMessageDelegate.editMessageImpl(
    channelId: String,
    messageId: String,
    newText: String,
    currentUserId: String
): AppResult<Unit> = withContext(Dispatchers.IO) {
    if (channelId.isBlank() || messageId.isBlank() || newText.isBlank()) return@withContext AppResult.Success(Unit)
    val local = localProvider()
    try {
        val resolvedUserId = currentUserId.trim().ifBlank {
            try {
                com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: ""
            } catch (_: Exception) {
                ""
            }
        }
        if (resolvedUserId.isBlank()) {
            return@withContext AppResult.Error(AppError.ValidationError("currentUserId", "غير مصرح بتعديل الرسالة بدون معرف المستخدم"))
        }
        val msgRef = channelsCollection.document(channelId).collection("messages").document(messageId)
        val snapshot = msgRef.get().await()
        val message = snapshot.toObject(ChatMessage::class.java)
        if (message == null || message.senderId != resolvedUserId) {
            return@withContext AppResult.Error(AppError.ValidationError("senderId", "غير مصرح لك بتعديل هذه الرسالة (ليست من إرسالك)"))
        }
        val cleanText = newText.trim()
        val encryptedText = encryptForChannel(channelId, cleanText)
        val now = System.currentTimeMillis()
        msgRef.update(
            mapOf(
                "message" to encryptedText,
                "isEdited" to true,
                "editTimestamp" to now,
                "updatedAt" to now
            )
        ).await()
        local?.insertOrUpdateMessage(
            message.copy(
                id = messageId,
                message = cleanText,
                isEdited = true,
                editTimestamp = now,
                updatedAt = now
            )
        )
        AppResult.Success(Unit)
    } catch (e: Exception) {
        AppResult.Error(AppError.NetworkError(e))
    }
}

internal suspend fun ChatMessageDelegate.deleteMessageImpl(
    channelId: String,
    messageId: String,
    forEveryone: Boolean,
    currentUserId: String
): AppResult<Unit> = withContext(Dispatchers.IO) {
    if (channelId.isBlank() || messageId.isBlank()) return@withContext AppResult.Success(Unit)
    val local = localProvider()
    try {
        val resolvedAuthUid = try {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        } catch (_: Exception) {
            ""
        }
        val resolvedUserId = currentUserId.trim().ifBlank { resolvedAuthUid }
        val msgRef = channelsCollection.document(channelId).collection("messages").document(messageId)
        val now = System.currentTimeMillis()
        if (forEveryone) {
            if (resolvedUserId.isBlank()) {
                return@withContext AppResult.Error(AppError.ValidationError("currentUserId", "غير مصرح بحذف الرسالة بدون معرف المستخدم"))
            }
            val snapshot = msgRef.get().await()
            val existing = snapshot.toObject(ChatMessage::class.java)
            if (existing != null && existing.senderId.isNotBlank() &&
                existing.senderId != resolvedUserId && existing.senderId != resolvedAuthUid
            ) {
                return@withContext AppResult.Error(AppError.ValidationError("senderId", "غير مصرح لك بحذف هذه الرسالة للجميع"))
            }
            msgRef.update(
                mapOf(
                    "isDeleted" to true,
                    "message" to "تم حذف هذه الرسالة",
                    "deletedBy" to resolvedUserId,
                    "updatedAt" to now
                )
            ).await()
        } else {
            val targetUser = resolvedUserId.ifBlank { currentUserId.trim() }
            if (targetUser.isNotBlank()) {
                msgRef.update(
                    mapOf(
                        "deletedForUsers" to FieldValue.arrayUnion(targetUser),
                        "updatedAt" to now
                    )
                ).await()
            }
        }
        local?.deleteMessage(channelId, messageId)
        AppResult.Success(Unit)
    } catch (e: Exception) {
        AppResult.Error(AppError.NetworkError(e))
    }
}

internal suspend fun ChatMessageDelegate.toggleReactionImpl(
    channelId: String,
    messageId: String,
    userId: String,
    emoji: String
): AppResult<Unit> = withContext(Dispatchers.IO) {
    val cleanChannelId = channelId.trim()
    val cleanMessageId = messageId.trim()
    val cleanUserId = userId.trim()
    if (cleanChannelId.isBlank() || cleanMessageId.isBlank() || cleanUserId.isBlank()) {
        return@withContext AppResult.Success(Unit)
    }
    try {
        val msgRef = channelsCollection.document(cleanChannelId).collection("messages").document(cleanMessageId)
        val snapshot = msgRef.get().await()
        val currentReactions = snapshot.toObject(ChatMessage::class.java)?.reactions ?: emptyMap()

        val newValue: Any = if (currentReactions[cleanUserId] == emoji || emoji.isBlank()) {
            FieldValue.delete()
        } else {
            emoji
        }

        msgRef.update(
            FieldPath.of("reactions", cleanUserId), newValue,
            FieldPath.of("updatedAt"), System.currentTimeMillis()
        ).await()
        AppResult.Success(Unit)
    } catch (e: Exception) {
        AppResult.Error(AppError.NetworkError(e))
    }
}

internal suspend fun ChatMessageDelegate.togglePinMessageImpl(
    channelId: String,
    messageId: String,
    isPinned: Boolean
): AppResult<Unit> = withContext(Dispatchers.IO) {
    val cleanChannelId = channelId.trim()
    val cleanMessageId = messageId.trim()
    if (cleanChannelId.isBlank() || cleanMessageId.isBlank()) return@withContext AppResult.Success(Unit)
    val local = localProvider()
    try {
        val now = System.currentTimeMillis()
        val msgRef = channelsCollection.document(cleanChannelId).collection("messages").document(cleanMessageId)
        msgRef.update(
            mapOf(
                "isPinned" to isPinned,
                "updatedAt" to now
            )
        ).await()
        val cachedList = local?.getMessages(cleanChannelId)
        if (cachedList != null) {
            val updated = cachedList.map { if (it.id == cleanMessageId) it.copy(isPinned = isPinned, updatedAt = now) else it }
            local?.saveMessages(cleanChannelId, updated)
        }
        AppResult.Success(Unit)
    } catch (e: Exception) {
        AppResult.Error(AppError.NetworkError(e))
    }
}

internal suspend fun ChatMessageDelegate.syncChannelDeltaImpl(channelId: String): AppResult<Int> = withContext(Dispatchers.IO) {
    if (channelId.isBlank()) return@withContext AppResult.Success(0)
    val local = localProvider()
    try {
        val lastSync = local?.getLastSyncTimestamp(channelId) ?: 0L
        val messagesRef = channelsCollection.document(channelId).collection("messages")

        val snapshot = if (lastSync > 0) {
            messagesRef.whereGreaterThan("updatedAt", lastSync).limit(100).get().await()
        } else {
            messagesRef.orderBy("timestamp", Query.Direction.DESCENDING).limit(50).get().await()
        }

        val newMessages = snapshot.documents.mapNotNull { doc ->
            doc.toObject(ChatMessage::class.java)?.copy(id = doc.id)?.let {
                normalizeIncomingMessage(channelId, it)
            }
        }

        if (newMessages.isNotEmpty()) {
            mergeMutex.withLock {
                val current = local?.getMessages(channelId) ?: emptyList()
                val mergedMap = LinkedHashMap<String, ChatMessage>()
                current.forEach { mergedMap[it.id] = it }
                newMessages.forEach { mergedMap[it.id] = it }
                val merged = mergedMap.values.sortedBy { it.timestamp }
                local?.saveMessages(channelId, merged)
                local?.setLastSyncTimestamp(channelId, System.currentTimeMillis())
            }
        }

        AppResult.Success(newMessages.size)
    } catch (e: Exception) {
        AppResult.Error(AppError.NetworkError(e))
    }
}

internal suspend fun ChatMessageDelegate.loadOlderMessagesImpl(
    channelId: String,
    currentUserId: String,
    beforeTimestamp: Long,
    limit: Int = 30
): AppResult<List<ChatMessage>> = withContext(Dispatchers.IO) {
    if (channelId.isBlank() || beforeTimestamp <= 0L) {
        return@withContext AppResult.Success(emptyList())
    }
    val local = localProvider()
    try {
        val safeLimit = limit.coerceIn(1, 50).toLong()
        val snapshot = channelsCollection.document(channelId)
            .collection("messages")
            .whereLessThan("timestamp", beforeTimestamp)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(safeLimit)
            .get()
            .await()

        val olderMessages = snapshot.documents.mapNotNull { doc ->
            doc.toObject(ChatMessage::class.java)?.copy(id = doc.id)?.let {
                normalizeIncomingMessage(channelId, it)
            }
        }

        if (olderMessages.isEmpty()) {
            return@withContext AppResult.Success(emptyList())
        }

        val visibleMerged = mergeMutex.withLock {
            val current = local?.getMessages(channelId) ?: emptyList()
            val mergedMap = LinkedHashMap<String, ChatMessage>()
            olderMessages.sortedBy { it.timestamp }.forEach { mergedMap[it.id] = it }
            current.forEach { mergedMap[it.id] = it }
            val merged = mergedMap.values.sortedBy { it.timestamp }.takeLast(300)
            local?.saveMessages(channelId, merged)
            merged.filter { !it.isHiddenFor(currentUserId) }
        }
        AppResult.Success(visibleMerged)
    } catch (e: Exception) {
        AppResult.Error(AppError.NetworkError(e))
    }
}
