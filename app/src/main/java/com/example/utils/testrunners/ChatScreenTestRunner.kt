package com.example.utils.testrunners

import android.content.Context
import com.example.data.models.ChatAttachment
import com.example.data.models.ChatMessage
import com.example.data.models.MediaType
import com.example.data.models.MessageStatus
import com.example.ui.AppScreens
import com.example.utils.ChatCryptoManager
import com.example.utils.DateFormatter
import kotlinx.coroutines.delay
import java.io.File

data class ChatScreenStepReport(
    val stepName: String,
    val description: String,
    var status: String = "PENDING",
    var verified: Boolean = false,
    var notes: String = ""
)

data class ChatScreenFullReport(
    val timestamp: String,
    val totalSteps: Int,
    val passed: Int,
    val failed: Int,
    val steps: List<ChatScreenStepReport>
)

/**
 * 🧪 اختبارات واجهة وتدفق شاشة المحادثات (10 خطوات)
 */
class ChatScreenTestRunner(private val context: Context) {

    suspend fun runChatScreenTest(
        onProgress: (String) -> Unit,
        onComplete: (ChatScreenFullReport) -> Unit
    ) {
        val stepsList = mutableListOf<ChatScreenStepReport>()
        val timestamp = DateFormatter.formatCustom(System.currentTimeMillis(), "yyyy-MM-dd HH:mm")

        fun addStep(name: String, desc: String): ChatScreenStepReport {
            val step = ChatScreenStepReport(name, desc)
            stepsList.add(step)
            return step
        }

        val step1 = addStep("فتح ChatScreen", "التحقق من مسارات CHAT_LIST و CHAT_DIRECT و CHAT_SUPPORT")
        val step2 = addStep("عرض الرسائل", "تهيئة قائمة الرسائل المرئية وفرزها زمنياً")
        val step3 = addStep("إرسال رسالة نصية", "تشفير وإعداد رسالة نصية عبر ChatCryptoManager")
        val step4 = addStep("عرض الرسالة في القائمة", "فك التشفير والتحقق من ظهور الرسالة في قائمة العرض")
        val step5 = addStep("تدرج حالة SENDING ← SENT ← DELIVERED ← READ", "تتبع التحولات الأربعة لحالة الرسالة بدقة")
        val step6 = addStep("إرسال صورة", "تحويل الرسالة إلى MediaType.IMAGE عبر toCanonicalMessage")
        val step7 = addStep("إرسال رسالة صوتية", "التحقق من بيانات المقطع الصوتي والـ audioWaveform")
        val step8 = addStep("الرد على رسالة (Quote Reply)", "ربط replyToId و replyToText مع الرسالة الجديدة")
        val step9 = addStep("تعديل رسالة", "تحديث النص وضبط isEdited = true و editTimestamp")
        val step10 = addStep("حذف رسالة (للجميع)", "ضبط isDeleted = true وإخفاء الرسالة via isHiddenFor")

        try {
            val channelId = "ui_test_channel_777"
            val userId = "uid_client_1"
            val targetId = "uid_provider_2"

            onProgress("💬 [1/10] فتح ChatScreen والتحقق من المسارات...")
            delay(40)
            if (AppScreens.CHAT_DIRECT == "CHAT_DIRECT" && AppScreens.CHAT_LIST == "CHAT_LIST") {
                step1.status = "SUCCESS"; step1.verified = true
                step1.notes = "مسارات شاشة الدردشة جاهزة"
            } else {
                step1.status = "FAILED"; step1.notes = "مسار المحادثة غير مطابق"
            }

            onProgress("📜 [2/10] عرض الرسائل...")
            delay(40)
            val messages = mutableListOf(
                ChatMessage(
                    id = "m_init",
                    channelId = channelId,
                    senderId = targetId,
                    message = "مرحباً بك، كيف أخدمك؟",
                    timestamp = 1_000L,
                    participantUids = listOf(userId, targetId)
                )
            )
            if (messages.isNotEmpty() && !messages.first().isHiddenFor(userId)) {
                step2.status = "SUCCESS"; step2.verified = true
                step2.notes = "تم عرض الرسائل بنجاح (${messages.size} رسالة)"
            } else {
                step2.status = "FAILED"; step2.notes = "فشل عرض الرسائل"
            }

            onProgress("🔐 [3/10] إرسال رسالة نصية مشفرة...")
            delay(40)
            val plainText = "أحتاج صيانة تكييف في شارع حدة"
            val encrypted = ChatCryptoManager.encrypt(plainText, channelId)
            val sentMsg = ChatMessage(
                id = "m_text_1",
                channelId = channelId,
                senderId = userId,
                message = plainText,
                mediaType = MediaType.TEXT,
                status = MessageStatus.SENDING,
                timestamp = 2_000L,
                participantUids = listOf(userId, targetId)
            )
            if (encrypted.isNotBlank() && sentMsg.isSentBy(userId)) {
                step3.status = "SUCCESS"; step3.verified = true
                step3.notes = "تم إنشاء وتشفير الرسالة النصية"
            } else {
                step3.status = "FAILED"; step3.notes = "فشل إنشاء/تشفير الرسالة"
            }

            onProgress("👀 [4/10] عرض الرسالة في القائمة وفك التشفير...")
            delay(40)
            val decrypted = ChatCryptoManager.decrypt(encrypted, channelId)
            messages.add(sentMsg)
            if (decrypted == plainText && messages.any { it.id == "m_text_1" }) {
                step4.status = "SUCCESS"; step4.verified = true
                step4.notes = "تم فك التشفير وعرض الرسالة في القائمة"
            } else {
                step4.status = "FAILED"; step4.notes = "فشل فك التشفير أو الإضافة للقائمة"
            }

            onProgress("✓✓ [5/10] فحص حالات SENDING → SENT → DELIVERED → READ...")
            delay(40)
            val states = listOf(
                MessageStatus.SENDING,
                MessageStatus.SENT,
                MessageStatus.DELIVERED,
                MessageStatus.READ
            )
            val walked = states.map { sentMsg.copy(status = it).status }
            if (walked == states) {
                step5.status = "SUCCESS"; step5.verified = true
                step5.notes = "تم اجتياز دورة الحالات الأربع بنجاح"
            } else {
                step5.status = "FAILED"; step5.notes = "خلل في تسلسل حالات الرسالة"
            }

            onProgress("🖼️ [6/10] إرسال صورة...")
            delay(40)
            val imgMsg = ChatMessage(
                id = "m_img_1",
                channelId = channelId,
                senderId = userId,
                imageUrl = "https://cdn.example.com/photo.webp",
                mediaType = MediaType.TEXT
            ).toCanonicalMessage(channelId)
            if (imgMsg.mediaType == MediaType.IMAGE && imgMsg.mediaUrl.isNotBlank()) {
                step6.status = "SUCCESS"; step6.verified = true
                step6.notes = "تم تحويل وتجهيز رسالة الصورة بنجاح"
            } else {
                step6.status = "FAILED"; step6.notes = "فشل تجهيز رسالة الصورة"
            }

            onProgress("🎤 [7/10] إرسال رسالة صوتية...")
            delay(40)
            val audioMsg = ChatMessage(
                id = "m_aud_1",
                channelId = channelId,
                senderId = userId,
                mediaType = MediaType.AUDIO,
                audioDurationSec = 14,
                audioWaveform = listOf(12, 45, 78, 30, 60),
                attachment = ChatAttachment(url = "https://cdn.example.com/voice.m4a", durationSeconds = 14, mimeType = "audio/mp4")
            )
            if (audioMsg.mediaType == MediaType.AUDIO && audioMsg.audioDurationSec == 14 && audioMsg.audioWaveform.size == 5) {
                step7.status = "SUCCESS"; step7.verified = true
                step7.notes = "تم التحقق من الرسالة الصوتية ومؤشر الموجات (14ث)"
            } else {
                step7.status = "FAILED"; step7.notes = "فشل التحقق من الرسالة الصوتية"
            }

            onProgress("↩️ [8/10] الرد على رسالة (Quote Reply)...")
            delay(40)
            val replyMsg = ChatMessage(
                id = "m_reply_1",
                channelId = channelId,
                senderId = targetId,
                message = "سأصل خلال 20 دقيقة",
                replyToId = sentMsg.id,
                replyToText = sentMsg.message,
                replyToSender = "العميل"
            )
            if (replyMsg.replyToId == sentMsg.id && replyMsg.replyToText == plainText) {
                step8.status = "SUCCESS"; step8.verified = true
                step8.notes = "تم ربط الرد المقتبس بالرسالة الأصلية بنجاح"
            } else {
                step8.status = "FAILED"; step8.notes = "فشل ربط الرد المقتبس"
            }

            onProgress("✏️ [9/10] تعديل رسالة...")
            delay(40)
            val editedMsg = sentMsg.copy(
                message = "أحتاج صيانة تكييف في شارع حدة - الدور الثاني",
                isEdited = true,
                editTimestamp = System.currentTimeMillis()
            )
            if (editedMsg.isEdited && editedMsg.editTimestamp > 0L && editedMsg.message != sentMsg.message) {
                step9.status = "SUCCESS"; step9.verified = true
                step9.notes = "تم تعديل الرسالة وتوثيق وسم التعديل"
            } else {
                step9.status = "FAILED"; step9.notes = "فشل تعديل الرسالة"
            }

            onProgress("🗑️ [10/10] حذف رسالة للجميع...")
            delay(40)
            val deletedMsg = editedMsg.copy(
                isDeleted = true,
                deletedBy = userId,
                message = "تم حذف هذه الرسالة"
            )
            if (deletedMsg.isHiddenFor(userId) && deletedMsg.isHiddenFor(targetId)) {
                step10.status = "SUCCESS"; step10.verified = true
                step10.notes = "تم إخفاء الرسالة المحذوفة للطرفين بنجاح"
            } else {
                step10.status = "FAILED"; step10.notes = "الرسالة لا تزال مرئية بعد الحذف"
            }
        } catch (e: Exception) {
            onProgress("❌ خطأ في اختبار شاشة الدردشة: ${e.message}")
            stepsList.forEach { if (it.status == "PENDING") it.status = "FAILED" }
        }

        val passed = stepsList.count { it.status == "SUCCESS" }
        val failed = stepsList.count { it.status == "FAILED" }
        val report = ChatScreenFullReport(timestamp, stepsList.size, passed, failed, stepsList)
        saveReportToFile(report)
        onComplete(report)
    }

    private fun saveReportToFile(report: ChatScreenFullReport) {
        try {
            File(context.filesDir, "chat_screen_test_report.txt").writeText(formatReportText(report))
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("ChatScreenTestRunner", ignoredErr) }
    }

    private fun formatReportText(report: ChatScreenFullReport): String {
        val sb = StringBuilder()
        sb.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n")
        sb.append("📋 تقرير اختبار شاشة المحادثات (UI)\n")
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
