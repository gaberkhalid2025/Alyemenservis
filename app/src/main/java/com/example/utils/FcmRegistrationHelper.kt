package com.example.utils

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessaging

/**
 * Safely manages FCM registration only when the user is signed in and notifications
 * are enabled, backing off gracefully on device-level TOO_MANY_REGISTRATIONS limits.
 */
object FcmRegistrationHelper {
    private const val PREFS_NAME = "fcm_registration_prefs"
    private const val KEY_LIMIT_HIT_AT_MS = "too_many_registrations_at_ms"
    private const val COOLDOWN_MS = 24L * 60L * 60L * 1000L

    @Volatile
    private var blockedThisSession = false

    internal fun isTooManyRegistrations(error: Throwable?): Boolean {
        if (error == null) return false
        var current: Throwable? = error
        while (current != null) {
            if (current.message?.contains("TOO_MANY_REGISTRATIONS", ignoreCase = true) == true) {
                return true
            }
            current = current.cause
        }
        return false
    }

    internal fun isInCooldown(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (blockedThisSession) return true
        return try {
            val hitAt = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong(KEY_LIMIT_HIT_AT_MS, 0L)
            hitAt > 0L && (nowMs - hitAt) < COOLDOWN_MS
        } catch (e: Exception) {
            SafeLog.warnHandled("FcmRegistrationHelper", e)
            false
        }
    }

    internal fun recordDeviceLimitHit(context: Context, nowMs: Long = System.currentTimeMillis()) {
        blockedThisSession = true
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_LIMIT_HIT_AT_MS, nowMs)
                .apply()
        } catch (e: Exception) {
            SafeLog.warnHandled("FcmRegistrationHelper", e)
        }
    }

    internal fun clearCooldown(context: Context) {
        blockedThisSession = false
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_LIMIT_HIT_AT_MS)
                .apply()
        } catch (e: Exception) {
            SafeLog.warnHandled("FcmRegistrationHelper", e)
        }
    }

    fun ensureRegisteredIfPermitted(context: Context, onToken: ((String) -> Unit)? = null) {
        try {
            if (FirebaseApp.getApps(context).isEmpty()) return
            val user = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull() ?: return
            if (user.isAnonymous) return
            if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
            if (isInCooldown(context)) {
                SafeLog.debug("FcmRegistrationHelper", "Skipping FCM token sync during TOO_MANY_REGISTRATIONS cooldown.")
                return
            }

            val messaging = FirebaseMessaging.getInstance()
            messaging.isAutoInitEnabled = true
            messaging.token
                .addOnSuccessListener { token ->
                    if (!token.isNullOrBlank()) {
                        clearCooldown(context)
                        runCatching { SecureStorage(context).saveSecureString("fcm_token_backup", token) }
                        onToken?.invoke(token)
                    }
                }
                .addOnFailureListener { e ->
                    if (isTooManyRegistrations(e)) {
                        runCatching { messaging.isAutoInitEnabled = false }
                        recordDeviceLimitHit(context)
                        SafeLog.warn(
                            "FcmRegistrationHelper",
                            "FCM registration skipped: device hit TOO_MANY_REGISTRATIONS limit; backing off for 24h."
                        )
                    } else {
                        SafeLog.warnHandled("FcmRegistrationHelper", e)
                    }
                }
        } catch (e: Throwable) {
            SafeLog.warnHandled("FcmRegistrationHelper", e)
        }
    }
}
