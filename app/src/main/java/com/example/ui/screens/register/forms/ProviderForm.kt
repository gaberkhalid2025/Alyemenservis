package com.example.ui.screens.register.forms

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.utils.VisualThemePalette

/**
 * 🛠️ ProviderForm - استمارة تسجيل الفني ومقدم الخدمة
 * تضمن الحقول الـ 11 المحددة بدقة (الاسم الثلاثي، الهاتف، كلمة المرور، التأكيد، المهنة، سنوات الخبرة، المدينة، الحي، نبذة، صورة شخصية، صورة البطاقة)
 */
@Composable
fun ProviderForm(
    themeColors: VisualThemePalette,
    onSubmit: (Map<String, Any>) -> Unit,
    modifier: Modifier = Modifier,
    submissionResetSignal: Int = 0,
    externalError: String? = null
) {
    UnifiedRegistrationForm(
        role = "PROVIDER",
        themeColors = themeColors,
        submissionResetSignal = submissionResetSignal,
        externalError = externalError,
        onRegistrationSuccess = onSubmit
    )
}
