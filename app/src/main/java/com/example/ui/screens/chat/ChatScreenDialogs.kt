package com.example.ui.screens.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.ChatMessage
import com.example.data.models.MediaType
import com.example.utils.VisualThemePalette

@Composable
internal fun ChatMessageOptionsDialog(
    targetMsg: ChatMessage,
    isMe: Boolean,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit,
    onReaction: (String) -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onReply: () -> Unit,
    onDeleteForEveryone: () -> Unit,
    onDeleteForMe: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("خيارات الرسالة", fontSize = 14.sp, color = themeColors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(themeColors.surface, RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("❤️", "👍", "😂", "😮", "😢", "🙏").forEach { emoji ->
                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(CircleShape)
                                .clickable { onReaction(emoji) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = emoji, fontSize = 22.sp)
                        }
                    }
                }

                TextButton(onClick = onTogglePin) {
                    Text(
                        if (targetMsg.isPinned) "📌 إلغاء تثبيت الرسالة" else "📌 تثبيت الرسالة",
                        color = Color(0xFFFFD54F),
                        fontSize = 13.sp
                    )
                }

                if (isMe && targetMsg.mediaType == MediaType.TEXT) {
                    TextButton(onClick = onEdit) {
                        Text("✏️ تعديل الرسالة", color = themeColors.accent, fontSize = 13.sp, maxLines = 1, softWrap = false)
                    }
                }
                TextButton(onClick = onReply) {
                    Text("↩️ الرد على الرسالة", color = themeColors.textPrimary, fontSize = 13.sp)
                }
                if (isMe) {
                    TextButton(onClick = onDeleteForEveryone) {
                        Text("🗑️ حذف لدى الجميع", color = Color(0xFFE53935), fontSize = 13.sp)
                    }
                }
                TextButton(onClick = onDeleteForMe) {
                    Text("🗑️ حذف لدي فقط", color = themeColors.textSecondary, fontSize = 13.sp, maxLines = 1, softWrap = false)
                }
            }
        },
        confirmButton = {},
        containerColor = themeColors.surface
    )
}

@Composable
internal fun ChatDeleteChannelDialog(
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("حذف المحادثة بالكامل", color = themeColors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold) },
        text = { Text("هل أنت متأكد من رغبتك في حذف هذه المحادثة وجميع رسائلها؟ لا يمكن استرجاع البيانات بعد الحذف.", color = themeColors.textSecondary, fontSize = 13.sp) },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935))
            ) {
                Text("تأكيد الحذف", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = themeColors.textSecondary, maxLines = 1, softWrap = false)
            }
        },
        containerColor = themeColors.surface
    )
}

@Composable
internal fun ChatDialogsHost(
    effectiveUserId: String,
    messages: List<ChatMessage>,
    selectedMessageForAction: ChatMessage?,
    showDeleteChannelDialog: Boolean,
    showMediaGallery: Boolean,
    themeColors: VisualThemePalette,
    chatViewModel: ChatViewModel,
    onOpenLocationInApp: ((lat: Double, lng: Double, label: String, startNavigation: Boolean) -> Unit)?,
    onDismissMessageAction: () -> Unit,
    onEditMessage: (ChatMessage) -> Unit,
    onDismissDeleteChannel: () -> Unit,
    onBackClick: () -> Unit,
    onDismissMediaGallery: () -> Unit
) {
    if (selectedMessageForAction != null) {
        ChatMessageOptionsDialog(
            targetMsg = selectedMessageForAction,
            isMe = selectedMessageForAction.senderId == effectiveUserId,
            themeColors = themeColors,
            onDismiss = onDismissMessageAction,
            onReaction = { emoji ->
                chatViewModel.toggleReaction(selectedMessageForAction.id, emoji)
                onDismissMessageAction()
            },
            onTogglePin = {
                chatViewModel.togglePinMessage(selectedMessageForAction.id, !selectedMessageForAction.isPinned)
                onDismissMessageAction()
            },
            onEdit = {
                onEditMessage(selectedMessageForAction)
                onDismissMessageAction()
            },
            onReply = {
                chatViewModel.setReplyingTo(selectedMessageForAction)
                onDismissMessageAction()
            },
            onDeleteForEveryone = {
                chatViewModel.deleteMessage(selectedMessageForAction.id, true, effectiveUserId)
                onDismissMessageAction()
            },
            onDeleteForMe = {
                chatViewModel.deleteMessage(selectedMessageForAction.id, false, effectiveUserId)
                onDismissMessageAction()
            }
        )
    }

    if (showDeleteChannelDialog) {
        ChatDeleteChannelDialog(
            themeColors = themeColors,
            onDismiss = onDismissDeleteChannel,
            onConfirmDelete = {
                onDismissDeleteChannel()
                chatViewModel.deleteCurrentChannel {
                    onBackClick()
                }
            }
        )
    }

    if (showMediaGallery) {
        com.example.ui.screens.chat.components.ChatMediaGalleryDialog(
            messages = messages,
            onDismiss = onDismissMediaGallery,
            onOpenLocationInApp = onOpenLocationInApp,
            themeColors = themeColors
        )
    }
}
