package com.example.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.example.data.BookingEntity
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * 🔔 BookingNotificationManager
 * نظام الإشعارات المتقدم: تصنيف، منع التكرار (Deduplication)، الجدولة (Scheduling)، والمزامنة السحابية والمحلية
 */
class BookingNotificationManager(
    private val context: Context,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    private val mainHandler = Handler(Looper.getMainLooper())

    // منع تكرار الإشعارات المتطابقة خلال فترة زمنية محددة
    private val recentNotificationTimestamps = ConcurrentHashMap<String, Long>()

    companion object {
        private const val TAG = "BookingNotificationMgr"
        private const val CHANNEL_ID = "channel_bookings_alerts"
        private const val CHANNEL_NAME = "إشعارات الحجوزات والخدمات الشاملة"
        private const val DEDUPLICATION_WINDOW_MS = 10_000L // 10 ثواني منع تكرار
        private val notificationIdSeq = java.util.concurrent.atomic.AtomicInteger(2000)
    }

    init {
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "تنبيهات حالة الحجوزات والمواعيد والخدمات"
                enableVibration(true)
                setShowBadge(true)
            }
            notificationManager?.createNotificationChannel(channel)
        }
    }

    /**
     * التحقق من منع التكرار
     */
    private fun shouldDeliverNotification(key: String): Boolean {
        val now = System.currentTimeMillis()
        val lastTime = recentNotificationTimestamps[key] ?: 0L
        if (now - lastTime < DEDUPLICATION_WINDOW_MS) {
            com.example.utils.SafeLog.debug(TAG, "Notification skipped due to deduplication: $key")
            return false
        }
        recentNotificationTimestamps[key] = now
        return true
    }

    /**
     * إظهار إشعار محلي مع منع التكرار
     */
    fun showLocalNotification(title: String, body: String, notificationId: Int = notificationIdSeq.incrementAndGet()) {
        val dedupKey = "$title:$body"
        if (!shouldDeliverNotification(dedupKey)) return

        try {
            if (!androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()) return
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(com.example.R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)

            notificationManager?.notify(notificationId, builder.build())
        } catch (se: SecurityException) {
            com.example.utils.SafeLog.warn(TAG, "Notification permission not granted: ${se.message}")
        } catch (e: Exception) {
            com.example.utils.SafeLog.error(TAG, "Failed showing local notification: ${e.message}")
        }
    }

    /**
     * حفظ الإشعار في Firestore للمزامنة مع الأجهزة الأخرى مع مفتاح منع التكرار الموحد (dedupKey)
     */
    fun persistNotificationToCloud(
        targetUserId: String,
        targetRole: String, // "CLIENT", "PROVIDER", "ADMIN"
        title: String,
        body: String,
        bookingId: String,
        type: String
    ) {
        val normalizedId = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(targetUserId)
        val isAdminTarget = targetRole.equals("ADMIN", ignoreCase = true)
        val canonicalTarget: String = if (isAdminTarget) "ADMIN" else normalizedId.ifBlank { targetUserId.trim() }
        if (canonicalTarget.isBlank()) return
        val unifiedDedupKey = if (bookingId.isNotBlank()) "${type}_${bookingId}_${targetRole}_$canonicalTarget" else "${type}_${canonicalTarget}_${title.hashCode()}"
        if (!shouldDeliverNotification(unifiedDedupKey)) return

        scope.launch {
            try {
                val safeDocId = if (bookingId.isNotBlank()) {
                    "notif_${type}_${bookingId}_${targetRole}".replace(Regex("[^A-Za-z0-9_-]"), "_")
                } else {
                    UUID.randomUUID().toString()
                }
                val resolvedTargetType = if (isAdminTarget) "ADMIN_ONLY" else targetRole
                val resolvedAudience = if (isAdminTarget) "ADMIN_ONLY" else "SPECIFIC_USERS"
                val authUid = runCatching {
                    com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
                }.getOrNull().orEmpty()
                val resolvedSenderId = authUid.ifBlank { "SYSTEM" }
                val notificationData = hashMapOf(
                    "id" to safeDocId,
                    "dedupKey" to unifiedDedupKey,
                    "targetUserId" to canonicalTarget,
                    "targetValue" to canonicalTarget,
                    "targetRole" to targetRole,
                    "targetType" to resolvedTargetType,
                    "targetAudience" to resolvedAudience,
                    "title" to title,
                    "body" to body,
                    "message" to body,
                    "bookingId" to bookingId,
                    "type" to type,
                    "notificationType" to "BOOKING",
                    "senderId" to resolvedSenderId,
                    "isRead" to false,
                    "createdAt" to System.currentTimeMillis(),
                    "timestamp" to System.currentTimeMillis()
                )
                firestore.collection("notifications").document(safeDocId).set(notificationData).await()
                if (!isAdminTarget && bookingId.isNotBlank() && TrustedBackendClient.isConfigured()) {
                    runCatching {
                        TrustedBackendClient.sendPushNotification(
                            targetUserId = targetUserId.trim(),
                            targetPhone = canonicalTarget,
                            title = title,
                            body = body,
                            contextType = if (type.contains("ORDER", ignoreCase = true)) "ORDER" else "BOOKING",
                            contextId = bookingId,
                            data = mapOf("type" to type, "bookingId" to bookingId, "targetScreen" to "ORDERS_VIEW")
                        )
                    }
                }
            } catch (e: Exception) {
                com.example.utils.SafeLog.warn(TAG, "Cloud notification push failed: ${e.message}")
            }
        }
    }

    /**
     * جدولة إشعار مستقبلي (مثل تذكير الموعد)
     */
    fun scheduleNotification(
        title: String,
        body: String,
        delayMs: Long,
        bookingId: String = "",
        targetUserId: String = ""
    ) {
        mainHandler.postDelayed({
            showLocalNotification(title, body)
            if (bookingId.isNotBlank() && targetUserId.isNotBlank() && !targetUserId.equals("all", ignoreCase = true)) {
                persistNotificationToCloud(targetUserId, "CLIENT", title, body, bookingId, "SCHEDULED_REMINDER")
            }
        }, delayMs.coerceAtLeast(0L))
    }

    /**
     * 1. إشعار عند إنشاء حجز جديد
     */
    fun notifyBookingCreated(booking: BookingEntity) {
        val title = "📅 حجز جديد #${booking.bookingNumber.ifEmpty { booking.id.take(8) }}"
        val body = "طلب حجز جديد من ${booking.effectiveCustomerName} لخدمة ${booking.serviceType} في ${booking.effectiveCustomerArea}."
        val normPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(booking.providerPhone)
        val canonicalProviderTarget: String = normPhone.ifBlank { booking.providerId }

        showLocalNotification(title, body)
        persistNotificationToCloud(canonicalProviderTarget, "PROVIDER", title, body, booking.id, "NEW_BOOKING")
        persistNotificationToCloud("admin", "ADMIN", title, body, booking.id, "NEW_BOOKING")
    }

    /**
     * 2. إشعار عند قبول الحجز
     */
    fun notifyBookingAccepted(booking: BookingEntity) {
        val title = "✅ تم قبول حجزك بنجاح!"
        val body = "وافق الفني ${booking.providerName} على حجزك لموعد ${booking.effectiveDate} ${booking.effectiveTime}."

        showLocalNotification(title, body)
        persistNotificationToCloud(booking.clientId.ifEmpty { booking.customerPhone }, "CLIENT", title, body, booking.id, "BOOKING_ACCEPTED")
        persistNotificationToCloud("admin", "ADMIN", title, body, booking.id, "BOOKING_ACCEPTED")
    }

    /**
     * 3. إشعار عند رفض الحجز
     */
    fun notifyBookingRejected(booking: BookingEntity, reason: String) {
        val title = "❌ تعذر قبول الحجز"
        val body = "تم الاعتذار عن الحجز من قبل الفني. السبب: ${reason.ifEmpty { "غير متفرغ حالياً" }}."

        showLocalNotification(title, body)
        persistNotificationToCloud(booking.clientId.ifEmpty { booking.customerPhone }, "CLIENT", title, body, booking.id, "BOOKING_REJECTED")
        persistNotificationToCloud("admin", "ADMIN", title, body, booking.id, "BOOKING_REJECTED")
    }

    /**
     * 4. إشعار عند بدء التنفيذ
     */
    fun notifyBookingStarted(booking: BookingEntity) {
        val title = "🛠️ الفني في الطريق أو بدأ التنفيذ"
        val body = "بدأ الفني ${booking.providerName} تنفيذ طلبك للخدمة (${booking.serviceType})."

        showLocalNotification(title, body)
        persistNotificationToCloud(booking.clientId.ifEmpty { booking.customerPhone }, "CLIENT", title, body, booking.id, "BOOKING_STARTED")
    }

    /**
     * 5. إشعار عند اكتمال الحجز
     */
    fun notifyBookingCompleted(booking: BookingEntity) {
        val title = "🎉 تم إكمال الخدمة بنجاح"
        val body = "تم تأكيد إنجاز الحجز #${booking.bookingNumber.ifEmpty { booking.id.take(8) }}. نرجو تقييم مستوى الخدمة."

        val canonicalProviderTarget = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(booking.providerPhone)
            .ifBlank { booking.providerId }
        showLocalNotification(title, body)
        persistNotificationToCloud(booking.clientId.ifEmpty { booking.customerPhone }, "CLIENT", title, body, booking.id, "BOOKING_COMPLETED")
        persistNotificationToCloud(canonicalProviderTarget, "PROVIDER", title, body, booking.id, "BOOKING_COMPLETED")
        persistNotificationToCloud("admin", "ADMIN", title, body, booking.id, "BOOKING_COMPLETED")
    }

    /**
     * 6. إشعار عند إلغاء الحجز
     */
    fun notifyBookingCancelled(booking: BookingEntity, by: String, reason: String) {
        val title = "⚠️ تم إلغاء الحجز"
        val defaultReason = when (by.uppercase()) {
            "PROVIDER", "TECHNICIAN", "فني" -> "تم الإلغاء من قبل الفني"
            "ADMIN", "إدارة" -> "تم الإلغاء من قبل الإدارة"
            else -> "تم الإلغاء بناء على رغبة العميل"
        }
        val displayBy = when (by.uppercase()) {
            "PROVIDER", "TECHNICIAN" -> "الفني"
            "ADMIN" -> "الإدارة"
            else -> "العميل"
        }
        val body = "تم إلغاء الحجز رقم #${booking.bookingNumber.ifEmpty { booking.id.take(8) }} من قبل ($displayBy). السبب: ${reason.ifBlank { defaultReason }}."

        val canonicalProviderTarget = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(booking.providerPhone)
            .ifBlank { booking.providerId }
        showLocalNotification(title, body)
        persistNotificationToCloud(booking.clientId.ifEmpty { booking.customerPhone }, "CLIENT", title, body, booking.id, "BOOKING_CANCELLED")
        persistNotificationToCloud(canonicalProviderTarget, "PROVIDER", title, body, booking.id, "BOOKING_CANCELLED")
        persistNotificationToCloud("admin", "ADMIN", title, body, booking.id, "BOOKING_CANCELLED")
    }

    /**
     * 7. تذكير بموعد الحجز (جدولة)
     */
    fun notifyBookingReminder(booking: BookingEntity, hoursBefore: Int) {
        val title = "⏰ تذكير بموعدك القادم ($hoursBefore ${if (hoursBefore == 1) "ساعة" else "ساعات"})"
        val body = "موعد خدمتك (${booking.serviceType}) مع ${booking.providerName} سيحين في ${booking.effectiveDate} ${booking.effectiveTime}."

        showLocalNotification(title, body)
        persistNotificationToCloud(booking.clientId.ifEmpty { booking.customerPhone }, "CLIENT", title, body, booking.id, "BOOKING_REMINDER")
    }

    /**
     * 8. إشعار عند تغيير حالة الدفع
     */
    fun notifyPaymentStatusChanged(booking: BookingEntity) {
        val title = "💳 تحديث حالة الدفع"
        val body = "تم تحديث حالة دفع الحجز #${booking.bookingNumber.ifEmpty { booking.id.take(8) }} إلى: ${booking.paymentStatus}."

        showLocalNotification(title, body)
        persistNotificationToCloud(booking.clientId.ifEmpty { booking.customerPhone }, "CLIENT", title, body, booking.id, "PAYMENT_UPDATED")
    }

    fun sendBookingNotification(booking: BookingEntity, type: String) {
        when (type) {
            "CREATED" -> notifyBookingCreated(booking)
            "ACCEPTED" -> notifyBookingAccepted(booking)
            "STARTED" -> notifyBookingStarted(booking)
            "COMPLETED" -> notifyBookingCompleted(booking)
            "PAYMENT" -> notifyPaymentStatusChanged(booking)
            else -> showLocalNotification("تنبيه الحجز", "تم تحديث بيانات الحجز #${booking.bookingNumber}")
        }
    }
}
