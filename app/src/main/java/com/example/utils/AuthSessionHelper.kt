package com.example.utils

import com.google.firebase.auth.FirebaseAuth

/**
 * مساعد موحّد للتحقق مما إذا كان المستخدم ضيفاً (غير مسجّل بحساب حقيقي).
 */
object AuthSessionHelper {
    fun isGuestUserId(userId: String): Boolean {
        val clean = userId.trim()
        return clean.isBlank() ||
            clean.equals("guest", ignoreCase = true) ||
            clean.startsWith("USR_GUEST_", ignoreCase = true) ||
            clean.startsWith("guest_", ignoreCase = true)
    }

    fun isGuest(userId: String, requireFirebaseUser: Boolean = false): Boolean {
        if (isGuestUserId(userId)) return true
        if (!requireFirebaseUser) return false
        val fbUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
        return fbUser == null || fbUser.isAnonymous
    }
}
