package com.example.ui.screens.chat.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.ChatMessage
import com.example.data.models.MediaType
import com.example.ui.screens.chat.ChatAttachmentManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun ChatEditingPreviewBanner(
    editingMessage: ChatMessage,
    primaryColor: Color,
    accentColor: Color,
    textSecondary: Color,
    onCancel: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .background(primaryColor.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
            .border(1.dp, primaryColor.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "✏️ تعديل الرسالة...",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
            Text(
                text = editingMessage.message,
                fontSize = 12.sp,
                color = textSecondary,
                maxLines = 1
            )
        }
        IconButton(onClick = onCancel, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.Close, contentDescription = "إلغاء التعديل", tint = textSecondary, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
internal fun ChatReplyingPreviewBanner(
    replyingTo: ChatMessage,
    inputBgColor: Color,
    accentColor: Color,
    textSecondary: Color,
    onCancel: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .background(inputBgColor, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "الرد على ${replyingTo.senderName}:",
                fontSize = 11.sp,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = replyingTo.message.ifBlank { "مرفق وسائط" },
                fontSize = 12.sp,
                color = textSecondary,
                maxLines = 1
            )
        }
        IconButton(onClick = onCancel, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.Close, contentDescription = "إلغاء", tint = textSecondary, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
internal fun ChatMediaPreviewDialogHost(
    previewImageUri: Uri?,
    imageCaption: String,
    onImageCaptionChange: (String) -> Unit,
    onClearImagePreview: () -> Unit,
    previewVideoUri: Uri?,
    videoCaption: String,
    onVideoCaptionChange: (String) -> Unit,
    onClearVideoPreview: () -> Unit,
    primaryColor: Color,
    surfaceColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    borderColor: Color,
    channelId: String,
    attachmentManager: ChatAttachmentManager,
    scope: CoroutineScope,
    onSendMessage: (text: String, mediaType: MediaType, mediaUrl: String) -> Unit,
    onMediaUploaded: ((localUri: String, downloadUrl: String) -> Unit)?,
    onMediaUploadFailed: ((localUri: String, error: String) -> Unit)?,
    onCleanupCameraFile: () -> Unit
) {
    if (previewImageUri != null) {
        ChatImagePreviewDialog(
            activePreviewUri = previewImageUri,
            imageCaption = imageCaption,
            onCaptionChange = onImageCaptionChange,
            primaryColor = primaryColor,
            surfaceColor = surfaceColor,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            borderColor = borderColor,
            onSend = { uriToSend, captionToSend ->
                onClearImagePreview()
                val localImageUriStr = uriToSend.toString()
                onSendMessage(captionToSend, MediaType.IMAGE, localImageUriStr)

                scope.launch {
                    val uploadResult = attachmentManager.uploadAttachment(
                        channelId = channelId,
                        uri = uriToSend,
                        type = "image"
                    )
                    uploadResult.fold(
                        onSuccess = { downloadUrl ->
                            onMediaUploaded?.invoke(localImageUriStr, downloadUrl)
                        },
                        onFailure = { error ->
                            onMediaUploadFailed?.invoke(localImageUriStr, error.message ?: "فشل رفع الصورة")
                        }
                    )
                    onCleanupCameraFile()
                }
            },
            onDismiss = {
                onClearImagePreview()
                onCleanupCameraFile()
            }
        )
    }

    if (previewVideoUri != null) {
        ChatVideoPreviewDialog(
            activePreviewVideoUri = previewVideoUri,
            videoCaption = videoCaption,
            onCaptionChange = onVideoCaptionChange,
            primaryColor = primaryColor,
            surfaceColor = surfaceColor,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            borderColor = borderColor,
            onSend = { uriToSend, captionToSend ->
                onClearVideoPreview()
                val localVideoUriStr = uriToSend.toString()
                onSendMessage(captionToSend, MediaType.VIDEO, localVideoUriStr)

                scope.launch {
                    val uploadResult = attachmentManager.uploadAttachment(
                        channelId = channelId,
                        uri = uriToSend,
                        type = "video"
                    )
                    uploadResult.fold(
                        onSuccess = { downloadUrl ->
                            onMediaUploaded?.invoke(localVideoUriStr, downloadUrl)
                        },
                        onFailure = { error ->
                            onMediaUploadFailed?.invoke(localVideoUriStr, error.message ?: "فشل رفع الفيديو")
                        }
                    )
                }
            },
            onDismiss = onClearVideoPreview
        )
    }
}

@Composable
internal fun ChatEmojiTray(
    accentColor: Color,
    textSecondary: Color,
    onClose: () -> Unit,
    onEmojiSelected: (String) -> Unit
) {
    Surface(
        color = androidx.compose.material3.MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, androidx.compose.material3.MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        val emojiCategories = remember {
            listOf(
                listOf("😀", "😃", "😄", "😁", "😆", "😅", "😂", "🤣", "😊", "😇"),
                listOf("🙂", "🙃", "😉", "😌", "😍", "🥰", "😘", "😗", "😋", "😛"),
                listOf("👍", "👎", "👏", "🙌", "🤝", "🙏", "✌️", "🤞", "💪", "❤️"),
                listOf("🔥", "⭐", "🎉", "✨", "💯", "✅", "⚠️", "🚨", "⏳", "📌"),
                listOf("💼", "🛠️", "🔧", "🏪", "🏥", "🍕", "🚗", "🏠", "📍", "📞")
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "رموز تعبيرية وتفاعلات سريعة",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = textSecondary, modifier = Modifier.size(16.dp))
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            emojiCategories.forEach { rowEmojis ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    rowEmojis.forEach { emoji ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable { onEmojiSelected(emoji) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = emoji, fontSize = 20.sp)
                        }
                    }
                }
            }
        }
    }
}
