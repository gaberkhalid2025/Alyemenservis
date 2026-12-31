package com.example.ui.screens.notifications.components

import androidx.compose.foundation.BorderStroke
import com.example.ui.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.NotificationEntity
import com.example.ui.theme.StatusAccentCyan
import com.example.ui.theme.StatusAccentPurple
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusVipGold
import com.example.ui.theme.StatusWarning
import com.example.utils.NotificationDateFormatter
import com.example.utils.VisualThemePalette

/**
 * 🔔 NotificationItemCard
 * Reusable Card component for single notification display with actions, badges, and RTL formatting.
 */
@Composable
fun NotificationItemCard(
    notification: NotificationEntity,
    isUnread: Boolean,
    onCardClick: () -> Unit,
    onDeleteClick: () -> Unit,
    themeColors: VisualThemePalette,
    modifier: Modifier = Modifier
) {
    val (iconText, badgeColor) = when {
        // Priority 1: Direct Type Match
        notification.notificationType == "BOOKING" -> "📅" to StatusInfo
        notification.notificationType == "MESSAGE" -> "💬" to StatusAccentCyan
        notification.notificationType == "SPECIAL_OFFER" -> "🔥" to StatusWarning
        notification.notificationType == "ADMIN" || notification.notificationType == "SYSTEM" -> "🛡️" to StatusVipGold
        notification.notificationType == "JOIN_REQUEST" -> "👷" to StatusAccentPurple
        notification.notificationType == "JOIN_APPROVED" || notification.notificationType == "REGISTRATION_APPROVED" -> "🎉" to StatusSuccess
        notification.notificationType == "JOIN_REJECTED" -> "❌" to StatusError

        // Priority 2: Title/Message Content Fallback (Heuristics)
        notification.title.contains("حجز") || notification.message.contains("حجز") -> "📅" to StatusInfo
        notification.title.contains("دردشة") || notification.title.contains("رسالة") -> "💬" to StatusAccentCyan
        notification.title.contains("عرض") -> "🔥" to StatusWarning
        notification.title.contains("طلب") || notification.title.contains("انضمام") -> "👷" to StatusAccentPurple
        notification.title.contains("تفعيل") || notification.title.contains("قبول") -> "🎉" to StatusSuccess
        notification.title.contains("رفض") || notification.title.contains("إلغاء") -> "❌" to StatusError

        else -> "🔔" to themeColors.accent
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isUnread) themeColors.surface else themeColors.surface.copy(alpha = 0.85f)
        ),
        border = BorderStroke(
            1.dp,
            if (isUnread) badgeColor.copy(alpha = 0.6f) else themeColors.border.copy(alpha = 0.35f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isUnread) 4.dp else 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onCardClick() }
            .testTag("notification_item_${notification.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Icon Badge
            Surface(
                shape = CircleShape,
                color = if (isUnread) badgeColor.copy(alpha = 0.2f) else themeColors.secondary,
                border = BorderStroke(0.8.dp, if (isUnread) badgeColor else themeColors.border.copy(alpha = 0.45f)),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(iconText, fontSize = 18.sp)
                }
            }

            // Body
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = notification.title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = themeColors.textPrimary,
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isUnread) {
                        Surface(
                            shape = CircleShape,
                            color = badgeColor,
                            modifier = Modifier.size(8.dp)
                        ) {}
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = notification.message,
                    fontSize = 12.sp,
                    color = if (isUnread) themeColors.textPrimary else themeColors.textSecondary,
                    lineHeight = 17.sp
                )

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🕒 ${NotificationDateFormatter.format(notification.timestamp)}",
                        fontSize = 10.5.sp,
                        color = themeColors.textSecondary
                    )

                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("delete_notif_btn_${notification.id}")
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = tr("حذف الإشعار", "Delete notification"),
                            tint = StatusError.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
