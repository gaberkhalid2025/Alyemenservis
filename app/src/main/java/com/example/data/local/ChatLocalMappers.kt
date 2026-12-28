package com.example.data.local

import com.example.data.models.ChannelType
import com.example.data.models.ChatChannel
import com.example.data.models.ChatMessage
import com.example.data.models.MediaType
import com.example.data.models.MessageStatus
import com.example.data.models.SyncStatus
import com.example.utils.SecurityCryptoUtils
import com.squareup.moshi.JsonAdapter

internal fun ChatChannel.toEncryptedRoomEntity(
    strListAdapter: JsonAdapter<List<String>>,
    mapAdapter: JsonAdapter<Map<String, Int>>
): ChatChannelRoomEntity {
    val encLastMsg = if (lastMessage.isNotBlank()) SecurityCryptoUtils.encrypt(lastMessage) else ""
    return ChatChannelRoomEntity(
        id = id,
        title = title,
        type = type.name,
        participantsJson = strListAdapter.toJson(participants),
        lastMessage = if (encLastMsg.isNotEmpty()) encLastMsg else lastMessage,
        lastMessageTime = lastMessageTime,
        lastMessageSenderId = lastMessageSenderId,
        unreadCountJson = mapAdapter.toJson(unreadCount),
        syncStatus = syncStatus.name,
        updatedAt = updatedAt
    )
}

internal fun ChatChannelRoomEntity.toDecryptedDomainModel(
    strListAdapter: JsonAdapter<List<String>>,
    mapAdapter: JsonAdapter<Map<String, Int>>
): ChatChannel {
    val decLastMsg = if (lastMessage.isNotBlank()) {
        try {
            SecurityCryptoUtils.decrypt(lastMessage)
        } catch (_: Exception) {
            lastMessage
        }
    } else ""
    return ChatChannel(
        id = id,
        title = title,
        type = try { ChannelType.valueOf(type) } catch (_: Exception) { ChannelType.PRIVATE },
        participants = try { strListAdapter.fromJson(participantsJson) ?: emptyList() } catch (_: Exception) { emptyList() },
        lastMessage = decLastMsg,
        lastMessageTime = lastMessageTime,
        lastMessageSenderId = lastMessageSenderId,
        unreadCount = try { mapAdapter.fromJson(unreadCountJson) ?: emptyMap() } catch (_: Exception) { emptyMap() },
        syncStatus = try { SyncStatus.valueOf(syncStatus) } catch (_: Exception) { SyncStatus.SYNCED },
        updatedAt = updatedAt
    )
}

internal fun ChatMessage.toEncryptedRoomEntity(defaultChannelId: String = channelId): ChatMessageRoomEntity {
    val encText = if (message.isNotBlank()) SecurityCryptoUtils.encrypt(message) else ""
    val hasCipher = encText.isNotEmpty()
    return ChatMessageRoomEntity(
        id = id,
        channelId = channelId.ifBlank { defaultChannelId },
        senderId = senderId,
        senderName = senderName,
        senderPhoto = senderPhoto,
        message = if (hasCipher) encText else message,
        mediaType = mediaType.name,
        mediaUrl = mediaUrl,
        status = status.name,
        isEncrypted = hasCipher,
        timestamp = timestamp,
        syncStatus = syncStatus.name
    )
}

internal fun ChatMessageRoomEntity.toDecryptedDomainModel(
    defaultStatus: MessageStatus = MessageStatus.SENT,
    defaultSyncStatus: SyncStatus = SyncStatus.SYNCED
): ChatMessage {
    val decText = if (isEncrypted && message.isNotBlank()) {
        try {
            SecurityCryptoUtils.decrypt(message)
        } catch (_: Exception) {
            message
        }
    } else {
        message
    }
    return ChatMessage(
        id = id,
        channelId = channelId,
        senderId = senderId,
        senderName = senderName,
        senderPhoto = senderPhoto,
        message = decText,
        mediaType = try { MediaType.valueOf(mediaType) } catch (_: Exception) { MediaType.TEXT },
        mediaUrl = mediaUrl,
        status = try { MessageStatus.valueOf(status) } catch (_: Exception) { defaultStatus },
        isEncrypted = isEncrypted,
        timestamp = timestamp,
        syncStatus = try { SyncStatus.valueOf(syncStatus) } catch (_: Exception) { defaultSyncStatus }
    )
}
