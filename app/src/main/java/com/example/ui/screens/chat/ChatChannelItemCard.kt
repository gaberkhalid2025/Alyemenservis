package com.example.ui.screens.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.models.ChatChannel
import com.example.ui.isEnglish
import com.example.ui.tr
import com.example.ui.trText
import com.example.utils.DateFormatter
import com.example.utils.VisualThemePalette

@Composable
internal fun ChannelItemCard(
    channel: ChatChannel,
    otherUserId: String,
    otherName: String,
    otherPhoto: String,
    unreadCount: Int,
    chatListViewModel: ChatListViewModel,
    themeColors: VisualThemePalette,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val isEn = isEnglish()
    // ✨ م2-ج3: استخدام DateFormatter
    val formattedTime = if (channel.lastMessageTime > 0) DateFormatter.formatTime(channel.lastMessageTime) else ""

    // [إصلاح نهائي] مراقبة حالة التواجد الحقيقية للطرف الآخر
    val presence by remember(otherUserId) {
        chatListViewModel.getPresenceFlow(otherUserId)
    }.collectAsStateWithLifecycle(initialValue = null)

    val currentPresence = presence
    val isOnline = currentPresence?.isOnline == true
    val isAway = !isOnline && currentPresence != null && (System.currentTimeMillis() - currentPresence.lastSeen < 15 * 60 * 1000L)

    Card(
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, themeColors.border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // User Photo with presence badge
            Box(modifier = Modifier.size(52.dp)) {
                if (otherPhoto.isNotBlank()) {
                    com.example.ui.components.SmartAsyncImage(
                        model = otherPhoto,
                        contentDescription = otherName,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop,
                        fallbackEmoji = otherName.take(1).ifBlank { "👤" }
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(listOf(themeColors.primary, themeColors.accent)),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = otherName.take(1).ifBlank { "👤" },
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                // [إصلاح نهائي] نقطة التواجد تعكس الحالة الحقيقية (أخضر=متصل، برتقالي=نشط مؤخراً، لا تظهر إذا غير متصل)
                if (isOnline || isAway) {
                    val dotColor = if (isOnline) Color(0xFF00E676) else Color(0xFFFFB300)
                    Box(
                        modifier = Modifier
                            .size(13.dp)
                            .background(dotColor, CircleShape)
                            .border(2.dp, themeColors.surface, CircleShape)
                            .align(Alignment.BottomEnd)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Text(
                            text = otherName.ifBlank { tr("محادثة", "Chat") },
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = themeColors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        // [إصلاح نهائي] إظهار نص الحالة ديناميكياً (متصل / نشط مؤخراً)
                        if (isOnline) {
                            Text(
                                text = tr("• متصل", "• Online"),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF00E676)
                            )
                        } else if (isAway) {
                            Text(
                                text = tr("• نشط مؤخراً", "• Recently active"),
                                fontSize = 10.5.sp,
                                color = Color(0xFFFFB300)
                            )
                        }
                    }
                    Text(
                        text = formattedTime,
                        fontSize = 10.5.sp,
                        color = if (unreadCount > 0) themeColors.accent else themeColors.textSecondary
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                val previewText = remember(channel.lastMessage, isEn) {
                    val raw = channel.lastMessage.trim()
                    when {
                        raw.isBlank() -> trText("بدء محادثة جديدة ✨", "Start a new chat ✨", isEn)
                        raw.startsWith("[صوت]") || raw.contains("تسجيل") || raw.endsWith(".m4a") || raw.endsWith(".mp3") -> trText("🎤 تسجيل صوتي", "🎤 Voice note", isEn)
                        raw.startsWith("[صورة]") || raw.contains("صورة") || raw.endsWith(".jpg") || raw.endsWith(".png") -> trText("📷 صورة", "📷 Photo", isEn)
                        raw.startsWith("[موقع]") || raw.contains("موقع") -> trText("📍 موقع جغرافي", "📍 Location", isEn)
                        raw.startsWith("[ملف]") -> trText("📎 ملف مرفق", "📎 Attachment", isEn)
                        else -> raw
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = previewText,
                        fontSize = 12.5.sp,
                        color = if (unreadCount > 0) themeColors.textPrimary else themeColors.textSecondary,
                        fontWeight = if (unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (unreadCount > 0) {
                            Surface(
                                color = Color(0xFFEF4444),
                                shape = CircleShape,
                                modifier = Modifier.defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onDeleteClick,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = tr("حذف المحادثة", "Delete Chat"),
                                tint = themeColors.textSecondary.copy(alpha = 0.6f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
