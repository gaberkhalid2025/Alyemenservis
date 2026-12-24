package com.example.ui.screens.dashboard.viewmodels

/**
 * Maps repository exceptions to clear, user-friendly Arabic messages.
 * In particular, converts Firestore PERMISSION_DENIED errors into actionable guidance.
 */
internal fun formatDashboardError(
    error: Throwable,
    fallback: String,
    permissionMessage: String = "تعذر حفظ التغييرات: يرجى تسجيل الخروج وإعادة الدخول لتحديث صلاحية الحساب"
): String {
    val raw = error.message.orEmpty()
    val isPerm = raw.contains("PERMISSION_DENIED", ignoreCase = true) ||
        raw.contains("Missing or insufficient permissions", ignoreCase = true)
    return if (isPerm) permissionMessage else (error.localizedMessage?.takeIf { it.isNotBlank() } ?: fallback)
}
