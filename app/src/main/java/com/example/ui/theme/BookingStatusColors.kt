package com.example.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * 🎨 BookingStatusColors
 * ملف مركزي موحّد يحدد ألوان ونصوص حالات الحجز المختلفة لتسهيل صيانتها وتطبيقها في واجهات التطبيق.
 */
object BookingStatusColors {

    /**
     * إرجاع اللون المناسب لحالة الحجز.
     */
    fun getBookingStatusColor(status: String): Color {
        return when (status.uppercase().trim()) {
            "APPROVED", "ACCEPTED" -> Color(0xFF10B981)   // مقبول ومؤكد (أخضر)
            "PENDING" -> Color(0xFFF59E0B)              // قيد الانتظار (أصفر)
            "UNDER_REVIEW" -> Color(0xFF8B5CF6)         // قيد المراجعة (بنفسجي)
            "STARTED" -> Color(0xFF0EA5E9)              // بدأ التنفيذ (سماوي)
            "IN_PROGRESS" -> Color(0xFF3B82F6)          // جاري التنفيذ (أزرق)
            "PAID" -> Color(0xFF10B981)                 // مدفوع ومؤكد (أخضر)
            "REJECTED" -> Color(0xFFEF4444)             // مرفوض (أحمر)
            "COMPLETED" -> Color(0xFF059669)            // مكتمل بنجاح (أخضر داكن)
            "CANCELLED" -> Color(0xFF6B7280)            // ملغي (رمادي)
            "CLOSED" -> Color(0xFF475569)               // مغلق (رمادي داكن)
            else -> Color(0xFF94A3B8)                   // لون افتراضي
        }
    }

    /**
     * إرجاع النص العربي المناسب لحالة الحجز.
     */
    fun getBookingStatusLabel(status: String): String {
        return when (status.uppercase().trim()) {
            "APPROVED", "ACCEPTED" -> "مقبول ومؤكد ✅"
            "PENDING" -> "قيد الانتظار ⏳"
            "UNDER_REVIEW" -> "قيد المراجعة 🔍"
            "STARTED" -> "بدأ التنفيذ 🛠️"
            "IN_PROGRESS" -> "جاري التنفيذ ⚙️"
            "PAID" -> "مدفوع ومؤكد 💳"
            "REJECTED" -> "مرفوض 🚫"
            "COMPLETED" -> "مكتمل بنجاح 🎉"
            "CANCELLED" -> "ملغي ❌"
            "CLOSED" -> "مغلق 🔒"
            else -> status
        }
    }
}
