package com.example.utils

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import java.io.File
import java.util.Date

/**
 * 🛠️ CrashReporter
 * تسجيل أي استثناء غير ملتقط لسهولة التشخيص والمراقبة بدون Logcat
 */
object CrashReporter {
    private const val FILE = "last_crash.txt"

    private fun redactSensitive(raw: String): String {
        return raw
            .replace(Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"), "[EMAIL]")
            .replace(Regex("(\\+?967|00967)?0?(7[01378]\\d{7})"), "[PHONE]")
            .replace(Regex("eyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+"), "[TOKEN]")
    }

    fun install(app: Application) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val trace = redactSensitive(android.util.Log.getStackTraceString(throwable))
                val body = if (trace.length > 6000) trace.take(2500) + "\n...\n" + trace.takeLast(3500) else trace
                File(app.filesDir, FILE).writeText("${Date()}\nthread=${thread.name}\n$body")
            } catch (ignoredErr: Throwable) { com.example.utils.SafeLog.warnHandled("CrashReporter", ignoredErr) }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun read(context: Context): String? =
        runCatching { File(context.filesDir, FILE).takeIf { it.exists() }?.readText() }.getOrNull()

    fun clear(context: Context) { runCatching { File(context.filesDir, FILE).delete() } }
}

/**
 * نافذة حوارية تظهر عند وجود تقرير انهيار سابق مع إخفاء التفاصيل التقنية في نسخ الإصدار
 */
@Composable
fun CrashReportDialog() {
    val context = LocalContext.current
    var report by remember { mutableStateOf(CrashReporter.read(context)) }
    val text = report ?: return

    AlertDialog(
        onDismissRequest = { report = null },
        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface,
        title = {
            Text(
                if (BuildConfig.DEBUG) "تقرير آخر انهيار" else "تنبيه من جلسة سابقة",
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (BuildConfig.DEBUG) {
                    Text(
                        text.take(6500),
                        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.sp
                    )
                } else {
                    Text(
                        "حدث خطأ غير متوقع في جلسة سابقة وتم حفظه تلقائياً للمراجعة.",
                        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }
            }
        },
        confirmButton = {
            if (BuildConfig.DEBUG) {
                TextButton(onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("crash", text))
                }) { Text("نسخ", color = androidx.compose.material3.MaterialTheme.colorScheme.primary) }
            } else {
                TextButton(onClick = { report = null }) {
                    Text("إغلاق", color = androidx.compose.material3.MaterialTheme.colorScheme.primary)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { CrashReporter.clear(context); report = null }) {
                Text("مسح التقرير", color = androidx.compose.material3.MaterialTheme.colorScheme.error)
            }
        }
    )
}
