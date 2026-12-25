package com.example.ui.screens.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.ChatMessage
import com.example.data.models.MediaType
import com.example.utils.DateFormatter
import com.example.utils.VisualThemePalette
import java.util.Calendar

@Composable
internal fun ChatPinnedMessageBanner(
    pinnedMessage: ChatMessage,
    onJumpToMessage: () -> Unit,
    onUnpin: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(androidx.compose.material3.MaterialTheme.colorScheme.surface)
            .border(1.dp, Color(0xFFFFD54F).copy(alpha = 0.25f))
            .clickable(onClick = onJumpToMessage)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("📌", fontSize = 13.sp)
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(
                    text = "رسالة مثبتة",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFFD54F)
                )
                Text(
                    text = pinnedMessage.message.ifBlank { "مرفق وسائط" },
                    fontSize = 12.sp,
                    color = Color.LightGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(
            onClick = onUnpin,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(Icons.Default.Close, contentDescription = "إلغاء التثبيت", tint = Color.Gray, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
internal fun ChatSearchBarRow(
    visible: Boolean,
    searchQuery: String,
    themeColors: VisualThemePalette,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit
) {
    AnimatedVisibility(visible = visible) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(themeColors.surface)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onQueryChange,
                placeholder = { Text("بحث في المحادثة...", fontSize = 12.sp, color = themeColors.textSecondary) },
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = themeColors.textPrimary,
                    unfocusedTextColor = themeColors.textPrimary,
                    focusedBorderColor = themeColors.accent
                )
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = themeColors.textPrimary)
            }
        }
    }
}

@Composable
internal fun ChatConversationSummaryCard(
    summaryTitle: String,
    summaryDetails: String
) {
    Surface(
        color = androidx.compose.material3.MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("📋", fontSize = 16.sp)
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summaryTitle,
                    color = Color(0xFF38BDF8),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = summaryDetails,
                    color = Color(0xFF94A3B8),
                    fontSize = 10.5.sp
                )
            }
        }
    }
}

@Composable
internal fun ChatSmartQuickRepliesRow(
    suggestions: List<String>,
    onSelectSuggestion: (String) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(suggestions, key = { it }) { suggestion ->
            Surface(
                color = androidx.compose.material3.MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f)),
                shadowElevation = 1.dp,
                modifier = Modifier.clickable { onSelectSuggestion(suggestion) }
            ) {
                Text(
                    text = suggestion,
                    color = Color(0xFFF1F5F9),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}


@Composable
internal fun DateSeparatorChip(dateMillis: Long) {
    val dateText = remember(dateMillis) {
        formatChatDateHeader(dateMillis)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = androidx.compose.material3.MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
            shadowElevation = 2.dp
        ) {
            Text(
                text = dateText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF94A3B8),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
            )
        }
    }
}

internal fun isSameDay(time1: Long, time2: Long): Boolean {
    if (time1 <= 0 || time2 <= 0) return false
    val cal1 = Calendar.getInstance().apply { timeInMillis = time1 }
    val cal2 = Calendar.getInstance().apply { timeInMillis = time2 }
    return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
            cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
}

internal fun formatChatDateHeader(timeMillis: Long): String {
    val now = Calendar.getInstance()
    val msgCal = Calendar.getInstance().apply { timeInMillis = timeMillis }

    val currentYear = now.get(Calendar.YEAR)
    val msgYear = msgCal.get(Calendar.YEAR)
    val currentDay = now.get(Calendar.DAY_OF_YEAR)
    val msgDay = msgCal.get(Calendar.DAY_OF_YEAR)

    return when {
        currentYear == msgYear && currentDay == msgDay -> "اليوم"
        currentYear == msgYear && (currentDay - msgDay == 1) -> "أمس"
        currentYear == msgYear -> DateFormatter.formatCustom(timeMillis, "EEEE، d MMMM")
        else -> DateFormatter.formatCustom(timeMillis, "d MMMM yyyy")
    }
}

internal fun resolveChatOtherUserName(
    activeChannel: com.example.data.models.ChatChannel?,
    otherUserId: String,
    targetUserName: String?,
    showClientIdentityToProviders: Boolean,
    effectiveUserId: String,
    relatedEntityId: String?,
    relatedEntityType: String?
): String {
    val rawName = activeChannel?.participantNames?.get(otherUserId)
        ?: targetUserName
        ?: activeChannel?.title?.takeIf { it.isNotBlank() }
        ?: "محادثة"

    if (!showClientIdentityToProviders && (
            activeChannel?.relatedEntityType == "PROVIDER" ||
                relatedEntityType == "PROVIDER" ||
                activeChannel?.type == com.example.data.models.ChannelType.PROVIDER
            )
    ) {
        val entityId = activeChannel?.relatedEntityId ?: relatedEntityId.orEmpty()
        val normViewer = com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(effectiveUserId)
        val normEntity = com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(entityId)
        val isCurrentViewerProvider = (entityId.isNotBlank() && effectiveUserId == entityId) ||
            (normViewer.isNotBlank() && normViewer == normEntity) ||
            effectiveUserId.startsWith("provider_") ||
            effectiveUserId.startsWith("prov_") ||
            effectiveUserId.startsWith("store_") ||
            effectiveUserId.startsWith("prop_")
        return if (isCurrentViewerProvider) "العميل" else rawName
    }
    return rawName
}

@Composable
internal fun ChatEmptyMessagesState(
    searchQuery: String,
    themeColors: VisualThemePalette
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (searchQuery.isNotBlank()) "لا توجد رسائل مطابقة للبحث" else "لا توجد رسائل سابقة. ابدأ المحادثة الآن!",
            color = themeColors.textSecondary,
            fontSize = 13.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
internal fun ChatLoadMoreHeader(
    themeColors: VisualThemePalette,
    onLoadMore: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        TextButton(onClick = onLoadMore) {
            Text(
                text = "⬆️ تحميل الرسائل السابقة",
                fontSize = 12.sp,
                color = themeColors.accent,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
internal fun BoxScope.ChatScrollToBottomFab(
    visible: Boolean,
    themeColors: VisualThemePalette,
    onClick: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(),
        exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut(),
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 16.dp, bottom = 16.dp)
    ) {
        SmallFloatingActionButton(
            onClick = onClick,
            containerColor = themeColors.accent,
            contentColor = Color.White,
            shape = CircleShape,
            elevation = FloatingActionButtonDefaults.elevation(4.dp)
        ) {
            Icon(
                imageVector = androidx.compose.material.icons.Icons.Filled.KeyboardArrowDown,
                contentDescription = "الانتقال لأسفل",
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
