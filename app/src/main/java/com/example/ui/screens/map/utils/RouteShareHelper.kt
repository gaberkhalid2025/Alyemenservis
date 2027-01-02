package com.example.ui.screens.map.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.utils.NavRouteResult
import com.example.utils.NavTravelMode
import java.util.Locale

/**
 * 📤 مساعدة مشاركة خط السير عبر واتساب وتليجرام والتطبيقات الأخرى
 */
object RouteShareHelper {

    fun buildRouteShareText(
        route: NavRouteResult,
        travelMode: NavTravelMode = NavTravelMode.CAR,
        destName: String? = null
    ): String {
        val destination = destName?.takeIf { it.isNotBlank() }
            ?: route.waypoints.lastOrNull()?.name?.takeIf { it.isNotBlank() }
            ?: "الوجهة"

        val distText = if (route.totalDistanceMeters >= 1000) {
            String.format(Locale.US, "%,.1f كم", route.totalDistanceMeters / 1000.0)
        } else {
            "${kotlin.math.round(route.totalDistanceMeters).toInt()} متر"
        }

        val totalMinutes = (route.totalDurationSeconds / 60.0).toInt().coerceAtLeast(1)
        val timeText = if (totalMinutes >= 60) {
            val hours = totalMinutes / 60
            val mins = totalMinutes % 60
            if (mins > 0) "$hours ساعة و$mins دقيقة" else "$hours ساعة"
        } else {
            "$totalMinutes دقيقة"
        }

        val destCoord = route.coordinates.lastOrNull() ?: (route.waypoints.lastOrNull()?.let { it.latitude to it.longitude })
        val mapLink = if (destCoord != null) {
            "https://www.google.com/maps/dir/?api=1&destination=${destCoord.first},${destCoord.second}"
        } else ""

        // استخراج أبرز 3 شوارع أو معالم على الطريق
        val landmarkSteps = route.legs.flatMap { it.steps }
            .mapNotNull { it.streetName.takeIf { s -> s.isNotBlank() } ?: it.instruction.takeIf { s -> s.isNotBlank() } }
            .distinct()
            .take(3)

        return buildString {
            appendLine("🗺️ *خط سير رحلتي عبر خدمات اليمن*")
            appendLine("📍 الوجهة: $destination")
            appendLine("🛵 وسيلة التنقل: ${travelMode.emoji} ${travelMode.labelAr}")
            appendLine("📏 المسافة المقدرة: $distText")
            appendLine("⏱️ الوقت المقدر: $timeText")
            if (landmarkSteps.isNotEmpty()) {
                appendLine("🛣️ معالم على المسار:")
                landmarkSteps.forEach { appendLine("  • $it") }
            }
            if (mapLink.isNotBlank()) {
                appendLine("🌐 رابط الموقع على الخريطة:")
                appendLine(mapLink)
            }
            append("تم إنشاؤه عبر تطبيق خدمات اليمن 🇾🇪")
        }
    }

    fun shareToWhatsApp(context: Context, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            // جرب واتساب للأعمال أو عارض المشاركة العام
            try {
                intent.setPackage("com.whatsapp.w4b")
                context.startActivity(intent)
            } catch (_: Exception) {
                Toast.makeText(context, "تطبيق واتساب غير مثبت، جاري فتح نافذة المشاركة...", Toast.LENGTH_SHORT).show()
                shareGeneral(context, text, "مشاركة المسار عبر واتساب")
            }
        }
    }

    fun shareToTelegram(context: Context, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            setPackage("org.telegram.messenger")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "تطبيق تليجرام غير مثبت، جاري فتح نافذة المشاركة...", Toast.LENGTH_SHORT).show()
            shareGeneral(context, text, "مشاركة المسار عبر تليجرام")
        }
    }

    fun shareGeneral(context: Context, text: String, title: String = "مشاركة خط السير") {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_SUBJECT, title)
        }
        val chooser = Intent.createChooser(sendIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(chooser)
        } catch (e: Exception) {
            Toast.makeText(context, "تعذر فتح نافذة المشاركة", Toast.LENGTH_SHORT).show()
        }
    }
}
