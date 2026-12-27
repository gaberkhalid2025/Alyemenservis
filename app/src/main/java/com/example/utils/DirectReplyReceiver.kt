package com.example.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import java.util.UUID

/**
 * 💬 DirectReplyReceiver
 * يستقبل الرد السريع المباشر من الإشعار (RemoteInput) ويرسله إلى قناة المحادثة في Firestore.
 */
class DirectReplyReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_DIRECT_REPLY) return

        val remoteInput = RemoteInput.getResultsFromIntent(intent) ?: return
        val replyText = remoteInput.getCharSequence(ChatNotificationHelper.KEY_TEXT_REPLY)?.toString()?.trim().orEmpty()
        val channelId = intent.getStringExtra(ChatNotificationHelper.EXTRA_CHANNEL_ID).orEmpty()
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, channelId.hashCode())
        if (replyText.isBlank() || channelId.isBlank()) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeout(8_500L) {
                    val auth = FirebaseAuth.getInstance()
                    val uid = auth.currentUser?.uid
                    if (uid.isNullOrBlank()) {
                        SafeLog.warnHandled("DirectReplyReceiver", IllegalStateException("Unauthenticated direct reply aborted"))
                        return@withTimeout
                    }
                    val prefs = appContext.getSharedPreferences("yemen_service_prefs", Context.MODE_PRIVATE)
                    val rawPhone = prefs.getString("user_phone", "").orEmpty()
                    val rawName = prefs.getString("user_name", "").orEmpty()
                    fun decryptOrPlain(v: String): String = if (v.isBlank()) "" else {
                        SecurityCryptoUtils.decrypt(v).ifBlank {
                            if (!SecurityCryptoUtils.isEncryptedPayload(v)) v else ""
                        }
                    }
                    val senderPhone = decryptOrPlain(rawPhone)
                    val senderName = decryptOrPlain(rawName).ifBlank { "مستخدم" }
                    val senderId = uid

                    val db = FirebaseFirestore.getInstance()
                    val channelRef = db.collection("chat_channels").document(channelId)
                    val msgId = UUID.randomUUID().toString()
                    val now = System.currentTimeMillis()
                    val encryptedReply = try {
                        ChatCryptoManager.encrypt(replyText, channelId)
                    } catch (e: Exception) {
                        SafeLog.warnHandled("DirectReplyReceiver", e)
                        return@withTimeout
                    }
                    val msgPayload = hashMapOf(
                        "id" to msgId,
                        "channelId" to channelId,
                        "senderId" to senderId,
                        "senderName" to senderName,
                        "senderPhone" to senderPhone,
                        "message" to encryptedReply,
                        "mediaType" to "TEXT",
                        "status" to "SENT",
                        "syncStatus" to "SYNCED",
                        "timestamp" to now,
                        "updatedAt" to now,
                        "isRead" to false
                    )
                    channelRef.collection("messages").document(msgId)
                        .set(msgPayload)
                        .await()

                    val targetId = intent.getStringExtra(ChatNotificationHelper.EXTRA_SENDER_ID).orEmpty().trim()
                    if (targetId.isNotBlank() && targetId != senderId) {
                        channelRef.update(
                            FieldPath.of("lastMessage"), encryptedReply,
                            FieldPath.of("lastMessageTime"), now,
                            FieldPath.of("lastMessageSenderId"), senderId,
                            FieldPath.of("updatedAt"), now,
                            FieldPath.of("unreadCount", targetId), FieldValue.increment(1L)
                        ).await()
                    } else {
                        channelRef.update(
                            mapOf(
                                "lastMessage" to encryptedReply,
                                "lastMessageTime" to now,
                                "lastMessageSenderId" to senderId,
                                "updatedAt" to now
                            )
                        ).await()
                    }

                    val notifManager = NotificationManagerCompat.from(appContext)
                    if (notifManager.areNotificationsEnabled()) {
                        val updatedNotification = NotificationCompat.Builder(appContext, ChatNotificationHelper.CHANNEL_MESSAGES)
                            .setSmallIcon(com.example.R.drawable.ic_notification)
                            .setContentTitle("تم إرسال ردك ✅")
                            .setContentText(replyText)
                            .setAutoCancel(true)
                            .build()
                        try {
                            notifManager.notify(notificationId, updatedNotification)
                        } catch (e: SecurityException) {
                            SafeLog.warnHandled("DirectReplyReceiver", e)
                        }
                    }
                }
            } catch (e: Exception) {
                SafeLog.warnHandled("DirectReplyReceiver", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_DIRECT_REPLY = "com.alyemenservices.ACTION_CHAT_DIRECT_REPLY"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}
