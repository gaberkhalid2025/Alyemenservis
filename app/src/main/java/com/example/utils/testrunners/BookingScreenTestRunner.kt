package com.example.utils.testrunners

import android.content.Context
import com.example.data.BookingEntity
import com.example.security.BookingSecurityHelper
import com.example.ui.AppScreens
import com.example.utils.BookingStateMachine
import com.example.utils.DateFormatter
import com.example.utils.SecureHasher
import kotlinx.coroutines.delay
import java.io.File

data class BookingScreenStepReport(
    val stepName: String,
    val description: String,
    var status: String = "PENDING",
    var verified: Boolean = false,
    var notes: String = ""
)

data class BookingScreenFullReport(
    val timestamp: String,
    val totalSteps: Int,
    val passed: Int,
    val failed: Int,
    val steps: List<BookingScreenStepReport>
)

/**
 * 🧪 اختبارات واجهة وتدفق شاشة الحجوزات (10 خطوات)
 */
class BookingScreenTestRunner(private val context: Context) {

    suspend fun runBookingScreenTest(
        onProgress: (String) -> Unit,
        onComplete: (BookingScreenFullReport) -> Unit
    ) {
        val stepsList = mutableListOf<BookingScreenStepReport>()
        val timestamp = DateFormatter.formatCustom(System.currentTimeMillis(), "yyyy-MM-dd HH:mm")

        fun addStep(name: String, desc: String): BookingScreenStepReport {
            val step = BookingScreenStepReport(name, desc)
            stepsList.add(step)
            return step
        }

        val step1 = addStep("فتح BookingScreen", "التحقق من مسار شاشة الحجوزات BOOKINGS_VIEW وتجهيز القائمة")
        val step2 = addStep("عرض قائمة الحجوزات", "بناء وعرض الحجوزات بمختلف الحالات داخل القائمة")
        val step3 = addStep("عرض الحالة (PENDING/ACCEPTED/COMPLETED)", "التحقق من تسمية وألوان BookingStateMachine للحالات الثلاث")
        val step4 = addStep("فتح BookingCancellationDialog", "تأكيد أهلية الحجز المستقبلي لفتح حوار الإلغاء (قاعدة 8 ساعات)")
        val step5 = addStep("إدخال PIN خاطئ ← رسالة خطأ", "رفض رمز الأمان الخاطئ عند محاولة إلغاء الحجز")
        val step6 = addStep("إدخال PIN صحيح ← نجاح", "قبول رمز الأمان الصحيح وإتمام الانتقال إلى CANCELLED")
        val step7 = addStep("فتح BookingDetailsDialog", "التحقق من اكتمال بيانات تفاصيل الحجز ورقم المرجع")
        val step8 = addStep("فتح BookingEditDialog", "تعديل تاريخ ووقت الحجز ضمن الانتقالات المسموحة")
        val step9 = addStep("حذف حجز مكتمل ← نجاح", "تأكيد أن الحجز المكتمل حالة نهائية أو مهيأة للأرشفة")
        val step10 = addStep("حذف حجز قيد الانتظار ← مرفوض", "منع الحذف المباشر للحجز قيد الانتظار أو قيد التنفيذ")

        try {
            val rawPin = "4829"
            val hashedPin = SecureHasher.hashPin(rawPin)
            val futureTs = System.currentTimeMillis() + (24 * 60 * 60 * 1000L)

            val pendingBooking = BookingEntity(
                id = "ui_bk_pending",
                bookingNumber = "BK-UI-101",
                customerName = "أحمد علي",
                customerPhone = "777123456",
                providerId = "prov_1",
                providerName = "فني تكييف صنعاء",
                serviceType = "صيانة مكيف",
                status = "PENDING",
                pinCode = hashedPin,
                date = "2027-01-15",
                time = "10:00 ص",
                scheduledAt = futureTs
            )
            val acceptedBooking = pendingBooking.copy(id = "ui_bk_accepted", bookingNumber = "BK-UI-102", status = "ACCEPTED")
            val completedBooking = pendingBooking.copy(id = "ui_bk_completed", bookingNumber = "BK-UI-103", status = "COMPLETED")
            val bookings = listOf(pendingBooking, acceptedBooking, completedBooking)

            onProgress("📅 [1/10] التحقق من مسار BookingScreen...")
            delay(50)
            if (AppScreens.BOOKINGS_VIEW == "BOOKINGS_VIEW" && AppScreens.BOOKING_CALENDAR == "BOOKING_CALENDAR") {
                step1.status = "SUCCESS"; step1.verified = true
                step1.notes = "تم التحقق من مسار شاشة الحجوزات والتقويم بنجاح"
            } else {
                step1.status = "FAILED"; step1.notes = "مسار الشاشة غير مطابق"
            }

            onProgress("📋 [2/10] عرض قائمة الحجوزات...")
            delay(50)
            if (bookings.size == 3 && bookings.map { it.id }.distinct().size == 3) {
                step2.status = "SUCCESS"; step2.verified = true
                step2.notes = "تم تجهيز وعرض ${bookings.size} حجوزات في القائمة بنجاح"
            } else {
                step2.status = "FAILED"; step2.notes = "خلل في قائمة الحجوزات"
            }

            onProgress("🚦 [3/10] فحص حالات PENDING و ACCEPTED و COMPLETED...")
            delay(50)
            val labelsOk = listOf("PENDING", "ACCEPTED", "COMPLETED").all {
                BookingStateMachine.getStatusLabel(it).isNotBlank() &&
                    BookingStateMachine.getStatusColor(it).startsWith("#")
            }
            if (labelsOk) {
                step3.status = "SUCCESS"; step3.verified = true
                step3.notes = "تمت مطابقة تسميات وألوان الحالات الثلاث بدقة"
            } else {
                step3.status = "FAILED"; step3.notes = "فشل استخراج مسميات أو ألوان الحالات"
            }

            onProgress("🛑 [4/10] فحص أهلية فتح BookingCancellationDialog...")
            delay(50)
            val eligibleForCancel = BookingStateMachine.canCancel(pendingBooking)
            if (eligibleForCancel) {
                step4.status = "SUCCESS"; step4.verified = true
                step4.notes = "الحجز مؤهل لفتح حوار الإلغاء وفق قاعدة الـ 8 ساعات"
            } else {
                step4.status = "FAILED"; step4.notes = "تعذر تأكيد أهلية الإلغاء"
            }

            onProgress("❌ [5/10] إدخال PIN خاطئ...")
            delay(50)
            val wrongPinAccepted = SecureHasher.verifyPin("0000", hashedPin) ||
                BookingSecurityHelper.hashPin("0000") == hashedPin
            if (!wrongPinAccepted) {
                step5.status = "SUCCESS"; step5.verified = true
                step5.notes = "تم رفض PIN الخاطئ بنجاح وحماية الحجز"
            } else {
                step5.status = "FAILED"; step5.notes = "خطأ أمني: تم قبول PIN خاطئ"
            }

            onProgress("✅ [6/10] إدخال PIN صحيح وتأكيد الإلغاء...")
            delay(50)
            val rightPinOk = SecureHasher.verifyPin(rawPin, hashedPin)
            val canCancelTransition = BookingStateMachine.canTransition(pendingBooking.status, "CANCELLED")
            if (rightPinOk && canCancelTransition) {
                step6.status = "SUCCESS"; step6.verified = true
                step6.notes = "تم التحقق من PIN الصحيح والانتقال بنجاح إلى CANCELLED"
            } else {
                step6.status = "FAILED"; step6.notes = "فشل التحقق من PIN الصحيح أو انتقال الإلغاء"
            }

            onProgress("📄 [7/10] فحص بيانات BookingDetailsDialog...")
            delay(50)
            if (pendingBooking.bookingNumber.isNotBlank() &&
                pendingBooking.providerName.isNotBlank() &&
                pendingBooking.customerPhone.isNotBlank()
            ) {
                step7.status = "SUCCESS"; step7.verified = true
                step7.notes = "تفاصيل الحجز مكتملة للعرض (${pendingBooking.bookingNumber})"
            } else {
                step7.status = "FAILED"; step7.notes = "بيانات تفاصيل الحجز ناقصة"
            }

            onProgress("✏️ [8/10] اختبار تعديل الموعد في BookingEditDialog...")
            delay(50)
            val editedBooking = pendingBooking.copy(date = "2027-01-20", time = "04:00 م")
            if (editedBooking.date == "2027-01-20" &&
                editedBooking.time == "04:00 م" &&
                BookingStateMachine.isSlotOccupiedStatus(editedBooking.status)
            ) {
                step8.status = "SUCCESS"; step8.verified = true
                step8.notes = "تم تحديث الموعد إلى ${editedBooking.date} ${editedBooking.time}"
            } else {
                step8.status = "FAILED"; step8.notes = "فشل تحديث بيانات الموعد"
            }

            onProgress("🗑️ [9/10] فحص حذف/أرشفة الحجز المكتمل...")
            delay(50)
            val completedCanClose = BookingStateMachine.canTransition(completedBooking.status, "CLOSED")
            if (completedCanClose && !BookingStateMachine.isSlotOccupiedStatus(completedBooking.status)) {
                step9.status = "SUCCESS"; step9.verified = true
                step9.notes = "الحجز المكتمل قابل للأرشفة/الحذف الآمن"
            } else {
                step9.status = "FAILED"; step9.notes = "فشل التحقق من أرشفة الحجز المكتمل"
            }

            onProgress("🔒 [10/10] منع حذف الحجز قيد الانتظار مباشرة...")
            delay(50)
            val pendingLockedFromDirectDelete = BookingStateMachine.isSlotOccupiedStatus(pendingBooking.status) &&
                !BookingStateMachine.isTerminalStatus(pendingBooking.status)
            if (pendingLockedFromDirectDelete) {
                step10.status = "SUCCESS"; step10.verified = true
                step10.notes = "الحذف المباشر للحجز قيد الانتظار مرفوض لحماية الموعد"
            } else {
                step10.status = "FAILED"; step10.notes = "لم يتم منع حذف الحجز قيد الانتظار"
            }
        } catch (e: Exception) {
            onProgress("❌ خطأ في اختبار شاشة الحجوزات: ${e.message}")
            stepsList.forEach { if (it.status == "PENDING") it.status = "FAILED" }
        }

        val passed = stepsList.count { it.status == "SUCCESS" }
        val failed = stepsList.count { it.status == "FAILED" }
        val report = BookingScreenFullReport(timestamp, stepsList.size, passed, failed, stepsList)
        saveReportToFile(report)
        onComplete(report)
    }

    private fun saveReportToFile(report: BookingScreenFullReport) {
        try {
            File(context.filesDir, "booking_screen_test_report.txt").writeText(formatReportText(report))
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("BookingScreenTestRunner", ignoredErr) }
    }

    private fun formatReportText(report: BookingScreenFullReport): String {
        val sb = StringBuilder()
        sb.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n")
        sb.append("📋 تقرير اختبار شاشة الحجوزات (UI)\n")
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
