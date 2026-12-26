package com.example.ui.screens.chat

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.widget.Toast
import com.example.ui.*
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import com.example.ui.screens.chat.managers.ChatSmartSuggestionsEngine
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.data.models.ChatChannel
import com.example.data.models.ChatMessage
import com.example.data.models.MediaType
import com.example.data.models.MessageStatus
import com.example.ui.screens.chat.components.ChatBubbleItem
import com.example.ui.screens.chat.components.ChatHeaderBar
import com.example.ui.screens.chat.components.ChatInputBar
import com.example.ui.screens.chat.components.ChatMediaGalleryDialog
import com.example.ui.screens.chat.components.TypingIndicator
import com.example.utils.AudioPlayerManager
import com.example.utils.DateFormatter
import com.example.utils.VisualThemePalette
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.launch
import java.util.*

@Composable
fun ChatScreen(
    currentUserId: String,
    currentUserName: String,
    currentUserPhoto: String = "",
    channel: ChatChannel? = null,
    channelId: String? = null,
    targetUserId: String? = null,
    targetUserName: String? = null,
    targetUserPhoto: String? = null,
    relatedEntityId: String? = null,
    relatedEntityType: String? = null,
    showClientIdentityToProviders: Boolean = true,
    themeColors: VisualThemePalette,
    chatViewModel: ChatViewModel = hiltViewModel(),
    onOpenLocationInApp: ((lat: Double, lng: Double, label: String, startNavigation: Boolean) -> Unit)? = null,
    onBackClick: () -> Unit
) {
    val effectiveUserId = currentUserId.ifBlank { "guest_user" }
    val effectiveUserName = currentUserName.ifBlank { "أنا" }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val currentChannel by chatViewModel.currentChannel.collectAsStateWithLifecycle()
    val messages by chatViewModel.messages.collectAsStateWithLifecycle()
    val presence by chatViewModel.otherUserPresence.collectAsStateWithLifecycle()
    val isTypingOther by chatViewModel.isTypingOther.collectAsStateWithLifecycle()
    val replyingTo by chatViewModel.replyingToMessage.collectAsStateWithLifecycle()
    val searchQuery by chatViewModel.searchQuery.collectAsStateWithLifecycle()

    var isSearchOpen by remember { mutableStateOf(false) }
    var selectedMessageForAction by remember { mutableStateOf<ChatMessage?>(null) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var showDeleteChannelDialog by remember { mutableStateOf(false) }
    var showMediaGallery by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    BackHandler {
        if (isSearchOpen) {
            isSearchOpen = false
            chatViewModel.setSearchQuery("")
        } else if (selectedMessageForAction != null) {
            selectedMessageForAction = null
        } else if (editingMessage != null) {
            editingMessage = null
        } else {
            onBackClick()
        }
    }

    LaunchedEffect(Unit) {
        chatViewModel.eventFlow.collect { event ->
            when (event) {
                is ChatEvent.ShowError -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is ChatEvent.MessageSent -> {
                    // Success
                }
            }
        }
    }

    // Initialize Channel
    LaunchedEffect(channel, channelId, targetUserId, relatedEntityId, relatedEntityType) {
        if (channel != null) {
            chatViewModel.openChannel(channel, effectiveUserId)
        } else if (!channelId.isNullOrBlank()) {
            chatViewModel.openChannelById(
                channelId = channelId,
                currentUserId = effectiveUserId,
                currentUserName = effectiveUserName,
                fallbackTargetUserId = targetUserId,
                fallbackUserName = targetUserName,
                relatedEntityId = relatedEntityId,
                relatedEntityType = relatedEntityType
            )
        } else if (!targetUserId.isNullOrBlank()) {
            chatViewModel.startDirectChat(
                currentUserId = effectiveUserId,
                currentUserName = effectiveUserName,
                currentUserPhoto = currentUserPhoto,
                otherUserId = targetUserId,
                otherUserName = targetUserName ?: "مستخدم",
                otherUserPhoto = targetUserPhoto ?: "",
                relatedEntityId = relatedEntityId,
                relatedEntityType = relatedEntityType
            )
        }
    }

    val activeChannel = currentChannel

    // Mark as read only when opening or closing the chat, not on every single message
    DisposableEffect(activeChannel) {
        val chId = activeChannel?.id ?: channelId
        if (!chId.isNullOrBlank()) {
            chatViewModel.markAsRead(chId, effectiveUserId)
        }
        onDispose {
            if (!chId.isNullOrBlank()) {
                chatViewModel.markAsRead(chId, effectiveUserId)
            }
        }
    }

    // Auto-scroll to bottom on new messages
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    // Stop active audio on screen exit and attach consecutive voice playback
    DisposableEffect(Unit) {
        onDispose {
            AudioPlayerManager.stop()
            AudioPlayerManager.onAudioFinished = null
        }
    }

    val latestMessages by rememberUpdatedState(messages)
    LaunchedEffect(Unit) {
        AudioPlayerManager.onAudioFinished = { completedId ->
            val audioMsgs = latestMessages.filter { it.mediaType == MediaType.AUDIO && it.mediaUrl.isNotBlank() }
            val idx = audioMsgs.indexOfFirst { it.id == completedId }
            if (idx in 0 until audioMsgs.size - 1) {
                val nextMsg = audioMsgs[idx + 1]
                AudioPlayerManager.play(nextMsg.id, nextMsg.mediaUrl, context)
            }
        }
    }

    val otherUserId = remember(activeChannel, effectiveUserId, targetUserId) {
        activeChannel?.participants?.firstOrNull { it != effectiveUserId } ?: targetUserId ?: ""
    }
    val otherUserName = remember(activeChannel, otherUserId, targetUserName, showClientIdentityToProviders, effectiveUserId, relatedEntityId) {
        resolveChatOtherUserName(
            activeChannel = activeChannel,
            otherUserId = otherUserId,
            targetUserName = targetUserName,
            showClientIdentityToProviders = showClientIdentityToProviders,
            effectiveUserId = effectiveUserId,
            relatedEntityId = relatedEntityId,
            relatedEntityType = relatedEntityType
        )
    }
    val otherUserPhoto = remember(activeChannel, otherUserId, targetUserPhoto) {
        activeChannel?.participantPhotos?.get(otherUserId) ?: targetUserPhoto ?: ""
    }

    val filteredMessages = remember(messages, searchQuery, effectiveUserId) {
        val visible = messages.filter { !it.isHiddenFor(effectiveUserId) }
        if (searchQuery.isBlank()) visible
        else visible.filter { it.message.contains(searchQuery, ignoreCase = true) }
    }

    val showScrollToBottom by remember {
        derivedStateOf {
            val totalItems = listState.layoutInfo.totalItemsCount
            val lastVisibleItemIndex = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 3 && lastVisibleItemIndex < totalItems - 2
        }
    }

    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        scheme.background,
                        scheme.surface
                    )
                )
            )
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize() // FIXED: Removed root imePadding to prevent screen distortion when keyboard opens
        ) {
            // 1. Fixed Top Header Bar
            Column(modifier = Modifier.fillMaxWidth()) {
                ChatHeaderBar(
                    name = otherUserName,
                    photoUrl = otherUserPhoto,
                    presence = presence,
                    isTyping = isTypingOther,
                    relatedEntityId = activeChannel?.relatedEntityId ?: relatedEntityId,
                    relatedEntityType = activeChannel?.relatedEntityType ?: relatedEntityType,
                    relatedEntityStatus = "قيد التنفيذ والمتابعة",
                    onBackClick = onBackClick,
                    onSearchToggle = {
                        isSearchOpen = !isSearchOpen
                        if (!isSearchOpen) chatViewModel.setSearchQuery("")
                    },
                    onBlockClick = {
                        if (otherUserId.isNotBlank()) {
                            chatViewModel.toggleBlock(otherUserId, true)
                            Toast.makeText(context, "تم حظر المستخدم", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDeleteChannelClick = {
                        showDeleteChannelDialog = true
                    },
                    onMediaGalleryClick = {
                        showMediaGallery = true
                    },
                    onContextClick = {
                        val refId = (activeChannel?.relatedEntityId ?: relatedEntityId)?.takeLast(6) ?: ""
                        Toast.makeText(context, "الخدمة مرتبطة بالسجل #$refId", Toast.LENGTH_SHORT).show()
                    },
                    themeColors = themeColors
                )

                // Pinned Message Banner
                val pinnedMessage = remember(messages) { messages.findLast { it.isPinned } }
                if (pinnedMessage != null) {
                    ChatPinnedMessageBanner(
                        pinnedMessage = pinnedMessage,
                        onJumpToMessage = {
                            val idx = filteredMessages.indexOfFirst { it.id == pinnedMessage.id }
                            if (idx >= 0) {
                                scope.launch { listState.animateScrollToItem(idx) }
                            }
                        },
                        onUnpin = { chatViewModel.togglePinMessage(pinnedMessage.id, false) }
                    )
                }

                ChatSearchBarRow(
                    visible = isSearchOpen,
                    searchQuery = searchQuery,
                    themeColors = themeColors,
                    onQueryChange = { chatViewModel.setSearchQuery(it) },
                    onClose = {
                        isSearchOpen = false
                        chatViewModel.setSearchQuery("")
                    }
                )
            }

            // 2. Messages List (takes available vertical space)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (filteredMessages.isEmpty()) {
                    ChatEmptyMessagesState(searchQuery = searchQuery, themeColors = themeColors)
                } else {
                    val smartSummary = remember(filteredMessages) {
                        ChatSmartSuggestionsEngine.summarizeMessages(filteredMessages)
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        item(key = "load_more_header") {
                            ChatLoadMoreHeader(
                                themeColors = themeColors,
                                onLoadMore = { chatViewModel.loadMoreMessages() }
                            )
                        }

                        // Smart conversation summary card when opening a busy chat
                        if (smartSummary != null) {
                            item(key = "conversation_summary_card") {
                                ChatConversationSummaryCard(
                                    summaryTitle = smartSummary.summaryTitle,
                                    summaryDetails = smartSummary.summaryDetails
                                )
                            }
                        }

                        itemsIndexed(filteredMessages, key = { _, msg -> msg.id }) { index, msg ->
                            val showDateSeparator = index == 0 || !isSameDay(filteredMessages[index - 1].timestamp, msg.timestamp)
                            if (showDateSeparator && msg.timestamp > 0) {
                                DateSeparatorChip(dateMillis = msg.timestamp)
                            }

                            val isMe = msg.senderId == effectiveUserId
                            val isPreviousSame = index > 0 &&
                                    filteredMessages[index - 1].senderId == msg.senderId &&
                                    !showDateSeparator
                            val isNextSame = index < filteredMessages.size - 1 &&
                                    filteredMessages[index + 1].senderId == msg.senderId &&
                                    isSameDay(filteredMessages[index + 1].timestamp, msg.timestamp)

                            ChatBubbleItem(
                                message = msg,
                                isMe = isMe,
                                isPreviousSameSender = isPreviousSame,
                                isNextSameSender = isNextSame,
                                relatedEntityType = activeChannel?.relatedEntityType ?: relatedEntityType,
                                onReplyClick = { chatViewModel.setReplyingTo(msg) },
                                onLongClick = { selectedMessageForAction = msg },
                                onReactionClick = { emoji -> chatViewModel.toggleReaction(msg.id, emoji) },
                                onRetryClick = { chatViewModel.resendMessage(msg.id) },
                                onQuoteClick = { replyId, replyText ->
                                    val targetIdx = filteredMessages.indexOfFirst { cand ->
                                        (!replyId.isNullOrBlank() && cand.id == replyId) ||
                                            (replyText.isNotBlank() && cand.message == replyText)
                                    }
                                    if (targetIdx >= 0) {
                                        scope.launch { listState.animateScrollToItem(targetIdx) }
                                    }
                                },
                                onOpenLocationInApp = onOpenLocationInApp,
                                themeColors = themeColors
                            )
                        }
                    }
                }

                // Floating Scroll to Bottom button
                ChatScrollToBottomFab(
                    visible = showScrollToBottom,
                    themeColors = themeColors,
                    onClick = {
                        scope.launch {
                            if (filteredMessages.isNotEmpty()) {
                                listState.animateScrollToItem(filteredMessages.size - 1)
                            }
                        }
                    }
                )
            }

            // 3. Bottom Chat Input (Anchored directly above keyboard)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                if (isTypingOther) {
                    TypingIndicator(
                        userName = activeChannel?.participantNames?.get(otherUserId) ?: otherUserName
                    )
                }

                // 🧠 Smart Quick Reply Suggestions (اقتراحات الردود الذكية فوق شريط الإدخال)
                val lastMsg = messages.lastOrNull()
                val isLastMsgMine = lastMsg?.senderId == effectiveUserId
                val smartSuggestions = remember(lastMsg?.id, lastMsg?.message, isLastMsgMine) {
                    ChatSmartSuggestionsEngine.generateSuggestions(
                        lastMessage = lastMsg,
                        isLastMessageMine = isLastMsgMine,
                        relatedEntityType = activeChannel?.relatedEntityType ?: relatedEntityType
                    )
                }

                if (smartSuggestions.isNotEmpty() && !isTypingOther && editingMessage == null) {
                    ChatSmartQuickRepliesRow(
                        suggestions = smartSuggestions,
                        onSelectSuggestion = { suggestion ->
                            chatViewModel.sendMessage(
                                senderId = effectiveUserId,
                                senderName = effectiveUserName,
                                text = suggestion,
                                mediaType = MediaType.TEXT
                            )
                        }
                    )
                }

                ChatInputBar(
                    channelId = activeChannel?.id ?: channelId ?: "direct_chat",
                    replyingTo = replyingTo,
                    editingMessage = editingMessage,
                    onCancelReply = { chatViewModel.setReplyingTo(null) },
                    onCancelEdit = { editingMessage = null },
                    onSendMessage = { text, mediaType, mediaUrl ->
                        chatViewModel.sendMessage(
                            senderId = effectiveUserId,
                            senderName = effectiveUserName,
                            text = text,
                            mediaType = mediaType,
                            mediaUrl = mediaUrl
                        )
                    },
                    onSendAudioMessage = { text, mediaUrl, waveform ->
                        chatViewModel.sendMessage(
                            senderId = effectiveUserId,
                            senderName = effectiveUserName,
                            text = text,
                            mediaType = MediaType.AUDIO,
                            mediaUrl = mediaUrl,
                            audioWaveform = waveform
                        )
                    },
                    // [إصلاح نهائي] تحديث نفس الرسالة برابط الرفع النهائي وتغيير الحالة إلى DELIVERED، أو FAILED عند الفشل
                    onMediaUploaded = { localUri, downloadUrl ->
                        chatViewModel.onMediaUploaded(localUri, downloadUrl)
                    },
                    onMediaUploadFailed = { localUri, error ->
                        chatViewModel.onMediaUploadFailed(localUri, error)
                    },
                    onEditMessage = { messageId, newText ->
                        chatViewModel.editMessage(messageId, newText)
                        editingMessage = null
                    },
                    onTyping = { text ->
                        chatViewModel.onUserTyping(effectiveUserId, text)
                    },
                    themeColors = themeColors
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    ChatDialogsHost(
        effectiveUserId = effectiveUserId,
        messages = messages,
        selectedMessageForAction = selectedMessageForAction,
        showDeleteChannelDialog = showDeleteChannelDialog,
        showMediaGallery = showMediaGallery,
        themeColors = themeColors,
        chatViewModel = chatViewModel,
        onOpenLocationInApp = onOpenLocationInApp,
        onDismissMessageAction = { selectedMessageForAction = null },
        onEditMessage = { editingMessage = it },
        onDismissDeleteChannel = { showDeleteChannelDialog = false },
        onBackClick = onBackClick,
        onDismissMediaGallery = { showMediaGallery = false }
    )
}

