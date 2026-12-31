package com.example.ui.screens.chat.components

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.models.ChatMessage
import com.example.data.models.MediaType
import com.example.data.models.MessageStatus
import com.example.ui.theme.OnColorLight
import com.example.ui.theme.StatusInfoStrong
import com.example.ui.theme.StatusPriceSky
import com.example.ui.theme.StatusRose
import com.example.ui.theme.StatusSelectedGreenContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusVioletStrong
import com.example.ui.theme.StatusVipGold
import com.example.ui.theme.StatusWarningBright
import com.example.ui.tr
import com.example.utils.AudioPlayerManager
import com.example.utils.ChatIcons
import com.example.utils.DateFormatter
import com.example.utils.OfflineYemenGazetteer
import com.example.utils.VisualThemePalette
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ChatBubbleItem(
    message: ChatMessage,
    isMe: Boolean,
    isPreviousSameSender: Boolean = false,
    isNextSameSender: Boolean = false,
    relatedEntityType: String? = null,
    onReplyClick: () -> Unit,
    onLongClick: () -> Unit,
    onReactionClick: ((emoji: String) -> Unit)? = null,
    onRetryClick: ((String) -> Unit)? = null,
    onQuoteClick: ((replyToId: String?, replyToText: String) -> Unit)? = null,
    onOpenLocationInApp: ((lat: Double, lng: Double, label: String, startNavigation: Boolean) -> Unit)? = null,
    themeColors: VisualThemePalette? = null
) {
    val hapticFeedback = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val formattedTime = DateFormatter.formatTime(message.timestamp)

    // =========================================================================
    // 1. SYSTEM / CONTEXTUAL MESSAGES (الرسائل السياقية التلقائية الذكية)
    // =========================================================================
    val isSystem = message.senderId == "system" ||
            message.senderName == "النظام" ||
            message.message.startsWith("[SYSTEM]") ||
            message.message.startsWith("[نظام]")

    if (isSystem) {
        val cleanText = message.message
            .removePrefix("[SYSTEM]")
            .removePrefix("[نظام]")
            .trim()

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = (themeColors?.surface ?: MaterialTheme.colorScheme.surface).copy(alpha = 0.95f),
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, StatusPriceSky.copy(alpha = 0.35f)),
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = cleanText,
                        color = themeColors?.textPrimary ?: MaterialTheme.colorScheme.onSurface,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = formattedTime,
                        color = themeColors?.textSecondary ?: MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 9.5.sp
                    )
                }
            }
        }
        return
    }

    // =========================================================================
    // 2. STYLING & DYNAMIC ENTITY PALETTE
    // =========================================================================
    val isSupport = !isMe && (
            message.senderId.contains("admin", ignoreCase = true) ||
            message.senderId.contains("support", ignoreCase = true) ||
            message.senderName.contains("الدعم", ignoreCase = true) ||
            message.senderName.contains("إدارة", ignoreCase = true) ||
            message.senderName.contains("الادارة", ignoreCase = true)
    )

    val primaryColor = themeColors?.primary ?: MaterialTheme.colorScheme.primary
    val surfaceColor = themeColors?.surface ?: MaterialTheme.colorScheme.surface
    val bubbleTextColor = when {
        isMe || isSupport -> OnColorLight
        else -> themeColors?.textPrimary ?: MaterialTheme.colorScheme.onSurface
    }
    val bubbleSecondaryTextColor = when {
        isMe || isSupport -> OnColorLight.copy(alpha = 0.85f)
        else -> themeColors?.textSecondary ?: MaterialTheme.colorScheme.onSurfaceVariant
    }

    // Dynamic gradient by entity type for the sender bubble
    val bubbleBrush = if (isMe) {
        when (relatedEntityType?.uppercase()) {
            "PROVIDER" -> Brush.horizontalGradient(listOf(StatusInfoStrong, StatusInfoStrong.copy(alpha = 0.88f)))
            "STORE", "RESTAURANT" -> Brush.horizontalGradient(listOf(StatusSuccess, StatusSelectedGreenContainer))
            "MEDICAL" -> Brush.horizontalGradient(listOf(StatusRose, StatusRose.copy(alpha = 0.85f)))
            "PROPERTY" -> Brush.horizontalGradient(listOf(StatusVioletStrong, StatusVioletStrong.copy(alpha = 0.85f)))
            else -> Brush.horizontalGradient(listOf(primaryColor, primaryColor.copy(alpha = 0.9f)))
        }
    } else if (isSupport) {
        Brush.horizontalGradient(listOf(StatusSelectedGreenContainer, StatusSelectedGreenContainer.copy(alpha = 0.9f)))
    } else {
        Brush.horizontalGradient(listOf(surfaceColor, surfaceColor))
    }

    // Asymmetric corners with consecutive message grouping (Telegram / Signal style)
    val topStartRadius = if (isMe || !isPreviousSameSender) 16.dp else 4.dp
    val topEndRadius = if (!isMe || !isPreviousSameSender) 16.dp else 4.dp
    val bottomStartRadius = if (isMe) 16.dp else if (!isNextSameSender) 4.dp else 14.dp
    val bottomEndRadius = if (!isMe) 16.dp else if (!isNextSameSender) 4.dp else 14.dp
    val bubbleShape = RoundedCornerShape(
        topStart = topStartRadius,
        topEnd = topEndRadius,
        bottomStart = bottomStartRadius,
        bottomEnd = bottomEndRadius
    )

    // =========================================================================
    // 3. SWIPE TO REPLY GESTURE (السحب السريع للرد)
    // =========================================================================
    val offsetX = remember { Animatable(0f) }
    var showQuickReactionOverlay by remember { mutableStateOf(false) }

    val swipeThresholdPx = 140f
    val isSwipingToReply = abs(offsetX.value) > 70f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 8.dp,
                end = 8.dp,
                top = if (isPreviousSameSender) 1.5.dp else 4.dp,
                bottom = if (isNextSameSender) 1.5.dp else 4.dp
            )
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = {},
                    onDragEnd = {
                        if (abs(offsetX.value) >= swipeThresholdPx) {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                            onReplyClick()
                        }
                        scope.launch {
                            offsetX.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 400f))
                        }
                    },
                    onDragCancel = {
                        scope.launch { offsetX.animateTo(0f) }
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        val target = offsetX.value + (dragAmount * 0.6f)
                        val clamped = if (isMe) {
                            target.coerceIn(-200f, 0f)
                        } else {
                            target.coerceIn(0f, 200f)
                        }
                        scope.launch { offsetX.snapTo(clamped) }
                    }
                )
            }
    ) {
        // Reply icon indicator revealed during horizontal swipe
        AnimatedVisibility(
            visible = isSwipingToReply,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier
                .align(if (isMe) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(horizontal = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(StatusPriceSky, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Reply,
                    contentDescription = tr("رد", "Reply"),
                    tint = OnColorLight,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Main Bubble Column with horizontal offset
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) },
            horizontalAlignment = if (isMe) Alignment.End else Alignment.Start
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 295.dp)
                    .clip(bubbleShape)
                    .then(
                        if (isSupport) {
                            Modifier.border(
                                width = 1.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(StatusVipGold, StatusSuccess)
                                ),
                                shape = bubbleShape
                            )
                        } else Modifier
                    )
                    .background(bubbleBrush)
                    .clickable {
                        showQuickReactionOverlay = !showQuickReactionOverlay
                    }
                    .padding(10.dp)
            ) {
                // Support badge
                if (isSupport) {
                    Text(
                        text = tr("🛠️ الدعم الفني والإدارة", "🛠️ Support & Admin"),
                        fontSize = 10.sp,
                        color = StatusVipGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                // Pinned indicator
                if (message.isPinned) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp)
                    ) {
                        Text(
                            text = tr("📌 مثبتة", "📌 Pinned"),
                            fontSize = 10.sp,
                            color = StatusWarningBright,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Replying quote preview
                if (!message.replyToText.isNullOrBlank()) {
                    Surface(
                        color = if (isMe || isSupport) {
                            Color.Black.copy(alpha = 0.22f)
                        } else {
                            (themeColors?.secondary ?: MaterialTheme.colorScheme.surfaceVariant).copy(alpha = 0.7f)
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .clickable {
                                if (onQuoteClick != null) {
                                    onQuoteClick(message.replyToId, message.replyToText)
                                } else {
                                    onReplyClick()
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(28.dp)
                                    .background(StatusPriceSky, RoundedCornerShape(2.dp))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = message.replyToText,
                                fontSize = 11.sp,
                                color = bubbleSecondaryTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Media attachment
                when (message.mediaType) {
                    MediaType.IMAGE -> {
                        if (message.mediaUrl.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.Black.copy(alpha = 0.2f))
                            ) {
                                com.example.ui.components.SmartAsyncImage(
                                    model = message.mediaUrl,
                                    contentDescription = tr("صورة مرفقة", "Attached image"),
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                    fallbackEmoji = "🖼️"
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                    MediaType.AUDIO -> ChatBubbleAudioPlayer(message = message)
                    MediaType.LOCATION -> ChatBubbleLocationCard(
                        message = message,
                        onOpenLocationInApp = onOpenLocationInApp
                    )
                    MediaType.VIDEO -> ChatBubbleVideoCard(message = message)
                    MediaType.FILE -> ChatBubbleFileCard(message = message)
                    else -> {}
                }

                // Message text
                if (message.message.isNotBlank() && message.mediaType != MediaType.FILE && message.mediaType != MediaType.LOCATION && message.mediaType != MediaType.AUDIO) {
                    Text(
                        text = message.message,
                        color = bubbleTextColor,
                        fontSize = 13.5.sp,
                        lineHeight = 18.sp
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Time & Status Indicators
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ChatBubbleStatusIndicators(
                        message = message,
                        isMe = isMe,
                        formattedTime = formattedTime,
                        onRetryClick = onRetryClick
                    )
                }
            }

            ChatBubbleReactionsOverlay(
                message = message,
                showQuickReactionOverlay = showQuickReactionOverlay,
                onDismissQuickReaction = { showQuickReactionOverlay = false },
                onLongClick = onLongClick,
                onReactionClick = onReactionClick
            )
        }
    }
}
