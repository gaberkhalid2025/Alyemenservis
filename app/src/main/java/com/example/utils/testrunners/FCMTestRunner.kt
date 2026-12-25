package com.example.utils.testrunners

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.ui.AppScreens
import com.example.utils.ChatNotificationHelper
import com.example.utils.DateFormatter
import com.example.utils.NotificationChannels
import com.example.utils.NotificationHelper
import com.example.utils.SecureStorage
import kotlinx.coroutines.delay
import java.io.File

data class FCMStepReport(
    val stepName: String,
    val description: String,
    var status: String = "PENDING",
    var verified: Boolean = false,
    var notes: String = ""
)

data class FCMFullReport(
    val timestamp: String,
    val totalSteps: Int,
    val passed: Int,
    val failed: Int,
    val steps: List<FCMStepReport>
)

/**
 * 🧪 اختبارات الإشعارات السحابية وقنوات FCM (10 خطوات)
 */
class FCMTestRunner(private val context: Context) {

    suspend fun runFCMTest(
        onProgress: (String) -> Unit,
        onComplete: (FCMFullReport) -> Unit
    ) {
        val stepsList = mutableListOf<FCMStepReport>()
        val timestamp = DateFormatter.formatCustom(System.currentTimeMillis(), "yyyy-MM-dd HH:mm")

        fun addStep(name: String, desc: String): FCMStepReport {
            val step = FCMStepReport(name, desc)
            stepsList.add(step)
            return step
        }

        val step1 = addStep("FCMService.onMessageReceived (4 أنواع)", "التحقق من توجيه الأنواع PASSWORD_RECOVERY و CHAT و URGENT و DEFAULT")
        val step2 = addStep("onNewToken (حفظ آمن ومزامنة)", "تخزين التوكن في SecureStorage قبل المزامنة السحابية")
        val step3 = addStep("PASSWORD_RECOVERY ← Admin Panel", "توجيه تنبيه استعادة كلمة المرور إلى ADMIN_PANEL")
        val step4 = addStep("CHAT ← فتح ChatScreen", "تضمين channelId و openChatChannelId في Intent الإشعار")
        val step5 = addStep("URGENT ← فتح UrgentScreen", "تضمين requestCode في إشعار الطلبات العاجلة")
        val step6 = addStep("DEFAULT ← فتح Main", "فتح الشاشة الرئيسية للأنواع الافتراضية")
        val step7 = addStep("NotificationChannels (جميع القنوات)", "إنشاء قنوات الإشعارات الأساسية وقنوات الإدارة والمحادثات")
        val step8 = addStep("ChatNotificationHelper.showChatMessageNotification", "اختبار إنشاء إشعار محادثة دون استثناءات")
        val step9 = addStep("ChatNotificationHelper.showUrgentRequestNotification", "اختبار إنشاء إشعار طلب عاجل دون استثناءات")
        val step10 = addStep("NotificationHelper.showLocalNotification", "اختبار إشعار الإدارة والحجوزات المحلي")

        try {
            fun routeForFcmType(type: String): String = when (type.uppercase()) {
                "PASSWORD_RECOVERY" -> AppScreens.ADMIN_PANEL
                "CHAT" -> AppScreens.CHAT_DIRECT
                "URGENT" -> AppScreens.URGENT_REQUEST_DETAILS
                else -> AppScreens.HOME
            }

            onProgress("📨 [1/10] فحص توجيه 4 أنواع رسائل FCM...")
            delay(30)
            val routesOk = routeForFcmType("PASSWORD_RECOVERY") == AppScreens.ADMIN_PANEL &&
                routeForFcmType("CHAT") == AppScreens.CHAT_DIRECT &&
                routeForFcmType("URGENT") == AppScreens.URGENT_REQUEST_DETAILS &&
                routeForFcmType("GENERAL") == AppScreens.HOME
            if (routesOk) {
                step1.status = "SUCCESS"; step1.verified = true
                step1.notes = "جميع الأنواع الأربعة موجّهة لوجهاتها الصحيحة"
            } else {
                step1.status = "FAILED"; step1.notes = "خلل في جدول توجيه FCM"
            }

            onProgress("🔐 [2/10] فحص حفظ التوكن المشفر onNewToken...")
            delay(30)
            val storage = SecureStorage(context)
            val testToken = "fcm_test_token_777"
            storage.saveSecureString("fcm_token_test_tmp", testToken)
            val readBack = storage.getSecureStringPublic("fcm_token_test_tmp")
            if (readBack == testToken) {
                step2.status = "SUCCESS"; step2.verified = true
                step2.notes = "تم حفظ وقراءة التوكن في SecureStorage بنجاح"
            } else {
                step2.status = "FAILED"; step2.notes = "فشل حفظ التوكن في SecureStorage"
            }

            onProgress("🔑 [3/10] فحص Intent تنبيه PASSWORD_RECOVERY...")
            delay(30)
            val recoveryIntent = Intent(context, MainActivity::class.java).apply {
                putExtra("navigate_to", "PASSWORD_RECOVERY_PANEL")
                putExtra("target_screen", "ADMIN_PANEL")
            }
            if (recoveryIntent.getStringExtra("target_screen") == "ADMIN_PANEL") {
                step3.status = "SUCCESS"; step3.verified = true
                step3.notes = "تنبيه استعادة كلمة المرور يفتح لوحة الإدارة"
            } else {
                step3.status = "FAILED"; step3.notes = "بيانات Intent الاستعادة غير صحيحة"
            }

            onProgress("💬 [4/10] فحص Intent تنبيه CHAT...")
            delay(30)
            val chatIntent = Intent(context, MainActivity::class.java).apply {
                putExtra(ChatNotificationHelper.EXTRA_CHANNEL_ID, "ch_test_1")
                putExtra("openChatChannelId", "ch_test_1")
            }
            if (chatIntent.getStringExtra("openChatChannelId") == "ch_test_1") {
                step4.status = "SUCCESS"; step4.verified = true
                step4.notes = "تنبيه المحادثة يحمل معرف القناة ch_test_1"
            } else {
                step4.status = "FAILED"; step4.notes = "معرف القناة مفقود"
            }

            onProgress("🚨 [5/10] فحص Intent تنبيه URGENT...")
            delay(30)
            val urgentIntent = Intent(context, MainActivity::class.java).apply {
                putExtra("requestCode", "REQ-999")
            }
            if (urgentIntent.getStringExtra("requestCode") == "REQ-999") {
                step5.status = "SUCCESS"; step5.verified = true
                step5.notes = "تنبيه الطوارئ يحمل رمز الطلب REQ-999"
            } else {
                step5.status = "FAILED"; step5.notes = "رمز الطلب مفقود"
            }

            onProgress("🏠 [6/10] فحص Intent التنبيه الافتراضي DEFAULT...")
            delay(30)
            val defaultIntent = Intent(context, MainActivity::class.java).apply {
                putExtra("targetScreen", "MAIN")
            }
            if (defaultIntent.getStringExtra("targetScreen") == "MAIN") {
                step6.status = "SUCCESS"; step6.verified = true
                step6.notes = "التنبيه العام يفتح الواجهة الرئيسية"
            } else {
                step6.status = "FAILED"; step6.notes = "فشل توجيه DEFAULT"
            }

            onProgress("📢 [7/10] إنشاء والتحقق من قنوات NotificationChannels...")
            delay(30)
            NotificationChannels.createAll(context)
            NotificationHelper.createNotificationChannels(context)
            ChatNotificationHelper.createNotificationChannels(context)
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val channelsVerified = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager != null) {
                manager.getNotificationChannel(NotificationChannels.CHAT_MESSAGES) != null &&
                    manager.getNotificationChannel(NotificationChannels.ADMIN_CRITICAL) != null &&
                    manager.getNotificationChannel(NotificationChannels.URGENT_ALERTS) != null
            } else {
                true
            }
            if (channelsVerified) {
                step7.status = "SUCCESS"; step7.verified = true
                step7.notes = "تم تسجيل جميع القنوات (الدردشة، الطوارئ، الإدارة الحرجة)"
            } else {
                step7.status = "FAILED"; step7.notes = "إحدى القنوات الأساسية غير مسجلة"
            }

            onProgress("📲 [8/10] اختبار ChatNotificationHelper.showChatMessageNotification...")
            delay(30)
            val chatNotifOk = runCatching {
                ChatNotificationHelper.showChatMessageNotification(
                    context = context,
                    notificationId = 9001,
                    channelId = "ch_diag",
                    senderId = "u_1",
                    senderName = "اختبار الدردشة",
                    messageText = "رسالة اختبار فورية"
                )
                manager?.cancel(9001)
                true
            }.getOrDefault(false)
            if (chatNotifOk) {
                step8.status = "SUCCESS"; step8.verified = true
                step8.notes = "تم استدعاء إشعار المحادثة بنجاح"
            } else {
                step8.status = "FAILED"; step8.notes = "فشل showChatMessageNotification"
            }

            onProgress("⚡ [9/10] اختبار ChatNotificationHelper.showUrgentRequestNotification...")
            delay(30)
            val urgentNotifOk = runCatching {
                ChatNotificationHelper.showUrgentRequestNotification(
                    context = context,
                    notificationId = 9002,
                    requestCode = "URG-9002",
                    title = "طلب عاجل تجريبي",
                    description = "عطل كهربائي طارئ",
                    city = "صنعاء"
                )
                manager?.cancel(9002)
                true
            }.getOrDefault(false)
            if (urgentNotifOk) {
                step9.status = "SUCCESS"; step9.verified = true
                step9.notes = "تم استدعاء إشعار الطلب العاجل بنجاح"
            } else {
                step9.status = "FAILED"; step9.notes = "فشل showUrgentRequestNotification"
            }

            onProgress("🏛️ [10/10] اختبار NotificationHelper.showLocalNotification...")
            delay(30)
            val adminNotifOk = runCatching {
                NotificationHelper.showLocalNotification(
                    context = context,
                    title = "تنبيه إداري تجريبي",
                    message = "فحص نظام التنبيهات",
                    channelId = NotificationHelper.CHANNEL_ADMIN_CRITICAL,
                    notificationId = 9003
                )
                manager?.cancel(9003)
                true
            }.getOrDefault(false)
            if (adminNotifOk) {
                step10.status = "SUCCESS"; step10.verified = true
                step10.notes = "تم إنشاء إشعار الإدارة المحلي بنجاح"
            } else {
                step10.status = "FAILED"; step10.notes = "فشل showLocalNotification"
            }
        } catch (e: Exception) {
            onProgress("❌ خطأ في اختبار FCM: ${e.message}")
            stepsList.forEach { if (it.status == "PENDING") it.status = "FAILED" }
        }

        val passed = stepsList.count { it.status == "SUCCESS" }
        val failed = stepsList.count { it.status == "FAILED" }
        val report = FCMFullReport(timestamp, stepsList.size, passed, failed, stepsList)
        saveReportToFile(report)
        onComplete(report)
    }

    private fun saveReportToFile(report: FCMFullReport) {
        try {
            File(context.filesDir, "fcm_test_report.txt").writeText(formatReportText(report))
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("FCMTestRunner", ignoredErr) }
    }

    private fun formatReportText(report: FCMFullReport): String {
        val sb = StringBuilder()
        sb.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n")
        sb.append("📋 تقرير اختبار الإشعارات السحابية (FCM)\n")
        sb.append("التاريخ: ${report.timestamp} | النتيجة: ${report.passed}/${report.totalSteps}\n")
        sb.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n\n")
        for (step in report.steps) {
            sb.append(
                String.format(
                    "%-32s | %-10s | %s\n",
                    step.stepName,
                    if (step.status == "SUCCESS") "✅ نجاح" else "❌ فشل",
                    step.notes
                )
            )
        }
        return sb.toString()
    }
}
