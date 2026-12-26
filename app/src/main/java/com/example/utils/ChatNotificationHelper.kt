package com.example.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import com.example.MainActivity
import com.example.ui.AppScreens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * 💬 ChatNotificationHelper
 * إدارة إشعارات FCM والمحادثات الغنية مع دعم الرد المباشر (Direct Reply)
 * والقنوات المنفصلة للرسائل النصية، الصوتية، الصور، والطلبات العاجلة.
 */
object ChatNotificationHelper {

    const val CHANNEL_MESSAGES = "chat_messages_channel"
    const val CHANNEL_VOICE = "chat_voice_channel"
    const val CHANNEL_MEDIA = "chat_media_channel"
    const val CHANNEL_URGENT = "urgent_alerts_channel"

    const val KEY_TEXT_REPLY = "key_text_reply"
    const val EXTRA_CHANNEL_ID = "extra_channel_id"
    const val EXTRA_SENDER_ID = "extra_sender_id"
    const val EXTRA_SENDER_NAME = "extra_sender_name"

    private const val MAX_BITMAP_BYTES = 2 * 1024 * 1024 // 2 MB cap
    private const val MAX_BITMAP_DIM_PX = 1024
    private val notificationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val messagesChannel = NotificationChannel(
                CHANNEL_MESSAGES,
                "رسائل المحادثات",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "إشعارات الرسائل النصية المباشرة"
                enableLights(true)
                enableVibration(true)
            }

            val voiceChannel = NotificationChannel(
                CHANNEL_VOICE,
                "الرسائل الصوتية والمكالمات",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "إشعارات الرسائل الصوتية والاتصالات"
                enableLights(true)
                enableVibration(true)
            }

            val mediaChannel = NotificationChannel(
                CHANNEL_MEDIA,
                "الوسائط والمستندات",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "إشعارات الصور ومقاطع الفيديو والمستندات المرفقة"
            }

            val urgentChannel = NotificationChannel(
                CHANNEL_URGENT,
                "الطلبات العاجلة والطوارئ 🚨",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "إشعارات فورية فائقة الأولوية للطلبات العاجلة خلال 30 دقيقة"
                enableLights(true)
                enableVibration(true)
            }

            notificationManager.createNotificationChannels(listOf(messagesChannel, voiceChannel, mediaChannel, urgentChannel))
        }
    }

    fun showChatMessageNotification(
        context: Context,
        notificationId: Int,
        channelId: String,
        senderId: String,
        senderName: String,
        messageText: String,
        mediaType: String = "TEXT",
        mediaUrl: String? = null,
        timestamp: Long = System.currentTimeMillis()
    ) {
        createNotificationChannels(context)

        val targetChannel = when (mediaType.uppercase()) {
            "AUDIO", "VOICE", "CALL" -> CHANNEL_VOICE
            "IMAGE", "VIDEO", "FILE", "DOCUMENT" -> CHANNEL_MEDIA
            "URGENT" -> CHANNEL_URGENT
            else -> CHANNEL_MESSAGES
        }

        // 1. Intent for opening direct chat screen in MainActivity
        val contentIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CHANNEL_ID, channelId)
            putExtra(EXTRA_SENDER_ID, senderId)
            putExtra(EXTRA_SENDER_NAME, senderName)
            if (channelId.isNotBlank()) {
                putExtra("openChatChannelId", channelId)
            }
        }

        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 2. Person and MessagingStyle
        val sender = Person.Builder()
            .setName(senderName.ifBlank { "مستخدم" })
            .setKey(senderId)
            .build()

        val messagingStyle = NotificationCompat.MessagingStyle(Person.Builder().setName("أنا").build())
            .setConversationTitle(senderName)
            .addMessage(messageText, timestamp, sender)

        val replyAction = if (channelId.isNotBlank()) {
            val remoteInput = RemoteInput.Builder(KEY_TEXT_REPLY)
                .setLabel("اكتب ردك هنا...")
                .build()
            val replyIntent = Intent(context, DirectReplyReceiver::class.java).apply {
                action = DirectReplyReceiver.ACTION_DIRECT_REPLY
                putExtra(EXTRA_CHANNEL_ID, channelId)
                putExtra(EXTRA_SENDER_ID, senderId)
                putExtra(EXTRA_SENDER_NAME, senderName)
                putExtra(DirectReplyReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            }
            val replyFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val replyPendingIntent = PendingIntent.getBroadcast(
                context,
                notificationId + 1000,
                replyIntent,
                replyFlags
            )
            NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_send,
                "رد سريع",
                replyPendingIntent
            ).addRemoteInput(remoteInput)
                .setAllowGeneratedReplies(true)
                .build()
        } else null

        val builder = NotificationCompat.Builder(context, targetChannel)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(senderName)
            .setContentText(messageText)
            .setStyle(messagingStyle)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .apply {
                if (replyAction != null) addAction(replyAction)
            }

        val appContext = context.applicationContext
        if (mediaType.equals("IMAGE", ignoreCase = true) && !mediaUrl.isNullOrBlank()) {
            notificationScope.launch {
                val bitmap = withTimeoutOrNull(6_000L) { downloadBitmap(mediaUrl) }
                if (bitmap != null) {
                    builder.setLargeIcon(bitmap)
                        .setStyle(
                            NotificationCompat.BigPictureStyle()
                                .bigPicture(bitmap)
                                .setSummaryText(messageText)
                        )
                }
                try {
                    NotificationManagerCompat.from(appContext).notify(notificationId, builder.build())
                } catch (e: SecurityException) {
                    SafeLog.warnHandled("ChatNotificationHelper", e)
                }
            }
        } else {
            try {
                NotificationManagerCompat.from(appContext).notify(notificationId, builder.build())
            } catch (e: SecurityException) {
                SafeLog.warnHandled("ChatNotificationHelper", e)
            }
        }
    }

    fun showUrgentRequestNotification(
        context: Context,
        notificationId: Int,
        requestCode: String,
        title: String,
        description: String,
        city: String,
        priceHint: String = ""
    ) {
        createNotificationChannels(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("target_screen", AppScreens.INSTANT_REQUESTS_VIEW)
            if (requestCode.isNotBlank()) {
                putExtra("openUrgentRequestCode", requestCode)
            }
            putExtra("EXTRA_NAV_TARGET", "instant_requests")
            putExtra("EXTRA_REQUEST_CODE", requestCode)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_URGENT)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle("🚨 طلب طوارئ جديد: $title ($requestCode)")
            .setContentText("$city - $description")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("📍 المدينة/الحي: $city\n📝 التفاصيل: $description\n⏱️ مهلة الاستجابة: 30 دقيقة\n$priceHint")
            )
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (e: Exception) {
            SafeLog.warnHandled("ChatNotificationHelper", e)
        }
    }

    private fun downloadBitmap(urlStr: String): Bitmap? {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(urlStr.trim())
            if (!url.protocol.equals("https", ignoreCase = true)) return null
            connection = (url.openConnection() as HttpURLConnection).apply {
                doInput = true
                instanceFollowRedirects = true
                connectTimeout = 5000
                readTimeout = 5000
            }
            connection.connect()
            if (connection.responseCode !in 200..299) return null
            if (!connection.url.protocol.equals("https", ignoreCase = true)) return null
            val contentLength = connection.contentLength
            if (contentLength > MAX_BITMAP_BYTES) return null

            val bytes = connection.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_BITMAP_BYTES) return null
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sampleSize = 1
            while (
                (bounds.outWidth / sampleSize) > MAX_BITMAP_DIM_PX ||
                (bounds.outHeight / sampleSize) > MAX_BITMAP_DIM_PX
            ) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
        } catch (e: Exception) {
            SafeLog.warnHandled("ChatNotificationHelper", e)
            null
        } finally {
            connection?.disconnect()
        }
    }
}
