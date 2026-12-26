package com.example.ui.screens.chat.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.ChatMessage
import com.example.data.models.MessageStatus

@Composable
internal fun RowScope.ChatBubbleStatusIndicators(
    message: ChatMessage,
    isMe: Boolean,
    formattedTime: String,
    onRetryClick: ((String) -> Unit)?
) {
    if (message.isEdited) {
        Text(
            text = "معدلة",
            fontSize = 9.sp,
            color = Color.White.copy(alpha = 0.6f),
            fontWeight = FontWeight.Light
        )
    }

    Text(
        text = formattedTime,
        fontSize = 10.sp,
        color = Color.White.copy(alpha = 0.7f)
    )

    if (isMe) {
        val isRead = message.status == MessageStatus.READ
        when {
            message.status == MessageStatus.FAILED -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { onRetryClick?.invoke(message.id) }
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "إعادة المحاولة",
                        tint = Color(0xFFFF8A80),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "إعادة الإرسال",
                        fontSize = 9.sp,
                        color = Color(0xFFFF8A80),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            message.status == MessageStatus.PENDING || message.status == MessageStatus.SENDING -> {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "قيد الإرسال",
                    tint = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.size(13.dp)
                )
            }
            isRead -> {
                Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "تمت القراءة",
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(14.dp)
                    )
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "تمت القراءة",
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            message.status == MessageStatus.DELIVERED -> {
                Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "تم الاستلام",
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(13.dp)
                    )
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "تم الاستلام",
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            else -> {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "تم الإرسال",
                    tint = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
internal fun ChatBubbleReactionsOverlay(
    message: ChatMessage,
    showQuickReactionOverlay: Boolean,
    onDismissQuickReaction: () -> Unit,
    onLongClick: () -> Unit,
    onReactionClick: ((emoji: String) -> Unit)?
) {
    val hapticFeedback = LocalHapticFeedback.current

    // Quick Circular Reactions Floating Bar
    AnimatedVisibility(
        visible = showQuickReactionOverlay,
        enter = fadeIn() + scaleIn(spring(dampingRatio = 0.6f)),
        exit = fadeOut() + scaleOut()
    ) {
        Surface(
            color = androidx.compose.material3.MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, androidx.compose.material3.MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            shadowElevation = 6.dp,
            modifier = Modifier
                .offset(y = (-4).dp)
                .padding(horizontal = 6.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("❤️", "👍", "🔧", "✅", "⭐️", "👏").forEach { emoji ->
                    Text(
                        text = emoji,
                        fontSize = 20.sp,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                onReactionClick?.invoke(emoji)
                                onDismissQuickReaction()
                            }
                            .padding(4.dp)
                    )
                }
                IconButton(
                    onClick = {
                        onDismissQuickReaction()
                        onLongClick()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = Color.Gray, modifier = Modifier.size(16.dp))
                }
            }
        }
    }

    // Reactions Pill (if any reacted)
    if (message.reactions.isNotEmpty()) {
        val reactionCounts = remember(message.reactions) {
            message.reactions.values.groupingBy { it }.eachCount()
        }
        Row(
            modifier = Modifier
                .offset(y = (-6).dp)
                .padding(horizontal = 6.dp)
                .background(androidx.compose.material3.MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
                .border(1.dp, androidx.compose.material3.MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            reactionCounts.forEach { (emoji, count) ->
                Text(
                    text = if (count > 1) "$emoji $count" else emoji,
                    fontSize = 11.sp,
                    modifier = Modifier.clickable { onReactionClick?.invoke(emoji) }
                )
            }
        }
    }
}
