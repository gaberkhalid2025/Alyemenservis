package com.example.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast

/**
 * Extension functions for Context providing crash-proof intent launches.
 */
fun Context.safeStartActivity(
    intent: Intent,
    fallbackMessage: String = "تعذر فتح التطبيق المطلوب على هذا الجهاز"
): Boolean {
    return try {
        if (this !is android.app.Activity) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        com.example.utils.SafeLog.warn("SafeStartActivity", "ActivityNotFoundException: ${e.message}")
        Toast.makeText(this, fallbackMessage, Toast.LENGTH_SHORT).show()
        false
    } catch (e: SecurityException) {
        com.example.utils.SafeLog.warn("SafeStartActivity", "SecurityException: ${e.message}")
        Toast.makeText(this, "لا تتوفر صلاحية لفتح هذا التطبيق", Toast.LENGTH_SHORT).show()
        false
    } catch (e: Exception) {
        com.example.utils.SafeLog.warn("SafeStartActivity", "Failed to start activity: ${e.message}")
        Toast.makeText(this, fallbackMessage, Toast.LENGTH_SHORT).show()
        false
    }
}
