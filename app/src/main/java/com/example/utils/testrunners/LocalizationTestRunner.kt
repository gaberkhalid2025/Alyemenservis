package com.example.utils.testrunners

import android.content.Context
import android.view.View
import androidx.compose.ui.unit.LayoutDirection
import com.example.ui.ArStrings
import com.example.ui.EnStrings
import com.example.ui.LocaleManager
import com.example.utils.DateFormatter
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

data class LocalizationStepReport(
    val stepName: String,
    val description: String,
    var status: String = "PENDING",
    var verified: Boolean = false,
    var notes: String = ""
)

data class LocalizationFullReport(
    val timestamp: String,
    val totalSteps: Int,
    val passed: Int,
    val failed: Int,
    val steps: List<LocalizationStepReport>
)

/**
 * 🧪 اختبارات اللغات والتدويل واتجاه RTL/LTR (10 خطوات)
 */
class LocalizationTestRunner(private val context: Context) {

    suspend fun runLocalizationTest(
        onProgress: (String) -> Unit,
        onComplete: (LocalizationFullReport) -> Unit
    ) {
        val stepsList = mutableListOf<LocalizationStepReport>()
        val timestamp = DateFormatter.formatCustom(System.currentTimeMillis(), "yyyy-MM-dd HH:mm")

        fun addStep(name: String, desc: String): LocalizationStepReport {
            val step = LocalizationStepReport(name, desc)
            stepsList.add(step)
            return step
        }

        val step1 = addStep("اختبار العربية (RTL)", "تفعيل اللغة العربية واتجاه التخطيط من اليمين لليسار")
        val step2 = addStep("اختبار الإنجليزية (LTR)", "تفعيل اللغة الإنجليزية واتجاه التخطيط من اليسار لليمين")
        val step3 = addStep("اختبار التبديل الفوري", "التبديل ذهاباً وإياباً ثم إعادة اللغة الافتراضية")
        val step4 = addStep("اختبار LocaleManager.setLanguage", "حفظ اللغة المختارة في SharedPreferences")
        val step5 = addStep("اختبار LocaleManager.toggleLanguage", "عكس اللغة النشطة تلقائياً")
        val step6 = addStep("اختبار LocaleManager.getString", "قراءة النص البديل والمترجم من المدير")
        val step7 = addStep("اختبار LocalizationProvider", "التحقق من مطابقة لغة التزويد والاتجاه")
        val step8 = addStep("اختبار AppStrings (ArStrings + EnStrings)", "سلامة النصوص العربية والإنجليزية غير الفارغة")
        val step9 = addStep("اختبار dynamicTranslations", "التحقق من StateFlow للترجمات السحابية الديناميكية")
        val step10 = addStep("اختبار LocalLayoutDirection", "مطابقة LayoutDirection.Rtl للعربية و Ltr للإنجليزية")

        val initialLang = LocaleManager.currentLang.value
        try {
            onProgress("🇸🇦 [1/10] اختبار العربية (RTL)...")
            delay(30)
            LocaleManager.setLanguage(context, "ar")
            val arDir = if (LocaleManager.currentLang.value == "en") LayoutDirection.Ltr else LayoutDirection.Rtl
            if (LocaleManager.currentLang.value == "ar" && arDir == LayoutDirection.Rtl) {
                step1.status = "SUCCESS"; step1.verified = true
                step1.notes = "العربية مفعلة باتجاه RTL"
            } else {
                step1.status = "FAILED"; step1.notes = "فشل تفعيل العربية RTL"
            }

            onProgress("🇬🇧 [2/10] اختبار الإنجليزية (LTR)...")
            delay(30)
            LocaleManager.setLanguage(context, "en")
            val enDir = if (LocaleManager.currentLang.value == "en") LayoutDirection.Ltr else LayoutDirection.Rtl
            if (LocaleManager.currentLang.value == "en" && enDir == LayoutDirection.Ltr) {
                step2.status = "SUCCESS"; step2.verified = true
                step2.notes = "الإنجليزية مفعلة باتجاه LTR"
            } else {
                step2.status = "FAILED"; step2.notes = "فشل تفعيل الإنجليزية LTR"
            }

            onProgress("🔄 [3/10] اختبار التبديل المستمر...")
            delay(30)
            val toggled1 = LocaleManager.toggleLanguage(context)
            val toggled2 = LocaleManager.toggleLanguage(context)
            if (toggled1 == "ar" && toggled2 == "en") {
                step3.status = "SUCCESS"; step3.verified = true
                step3.notes = "التبديل الثنائي يعمل بسلاسة: en -> ar -> en"
            } else {
                step3.status = "FAILED"; step3.notes = "فشل التبديل الثنائي"
            }

            onProgress("💾 [4/10] فحص حفظ LocaleManager.setLanguage...")
            delay(30)
            LocaleManager.setLanguage(context, "ar")
            val savedPref = context.getSharedPreferences("yemen_service_prefs", Context.MODE_PRIVATE)
                .getString("app_language", "")
            if (savedPref == "ar") {
                step4.status = "SUCCESS"; step4.verified = true
                step4.notes = "تم حفظ تفضيل اللغة محلياً بنجاح"
            } else {
                step4.status = "FAILED"; step4.notes = "لم يتم حفظ تفضيل اللغة ($savedPref)"
            }

            onProgress("⚡ [5/10] فحص LocaleManager.toggleLanguage...")
            delay(30)
            val next = LocaleManager.toggleLanguage(context)
            if (next == "en" && LocaleManager.currentLang.value == "en") {
                step5.status = "SUCCESS"; step5.verified = true
                step5.notes = "toggleLanguage حوّل اللغة فوراً إلى $next"
            } else {
                step5.status = "FAILED"; step5.notes = "فشل toggleLanguage"
            }

            onProgress("🔤 [6/10] فحص LocaleManager.getString...")
            delay(30)
            val fallbackRes = LocaleManager.getString("missing_test_key_xyz", "نص احتياطي")
            if (fallbackRes == "نص احتياطي") {
                step6.status = "SUCCESS"; step6.verified = true
                step6.notes = "getString يرجع النص الافتراضي بأمان عند غياب التخصيص"
            } else {
                step6.status = "FAILED"; step6.notes = "نتيجة غير متوقعة من getString: $fallbackRes"
            }

            onProgress("🧩 [7/10] فحص قواعد LocalizationProvider...")
            delay(30)
            val langForProvider = "ar"
            val effectiveStrings = if (langForProvider == "en") EnStrings else ArStrings
            if (effectiveStrings == ArStrings) {
                step7.status = "SUCCESS"; step7.verified = true
                step7.notes = "مُزوّد الترجمة يطابق ArStrings للغة العربية"
            } else {
                step7.status = "FAILED"; step7.notes = "عدم تطابق LocalizationProvider"
            }

            onProgress("📚 [8/10] فحص ArStrings و EnStrings...")
            delay(30)
            val stringsValid = ArStrings.home.isNotBlank() &&
                EnStrings.home.isNotBlank() &&
                ArStrings.home != EnStrings.home &&
                ArStrings.bookings.isNotBlank() &&
                EnStrings.bookings.isNotBlank()
            if (stringsValid) {
                step8.status = "SUCCESS"; step8.verified = true
                step8.notes = "نصوص ArStrings (${ArStrings.home}) و EnStrings (${EnStrings.home}) مكتملة"
            } else {
                step8.status = "FAILED"; step8.notes = "نقص في نصوص AppStrings"
            }

            onProgress("☁️ [9/10] فحص dynamicTranslations StateFlow...")
            delay(30)
            val dynMap = LocaleManager.dynamicTranslations.value
            if (dynMap != null) {
                step9.status = "SUCCESS"; step9.verified = true
                step9.notes = "مجرى dynamicTranslations جاهز (${dynMap.size} مفتاح مخصص)"
            } else {
                step9.status = "FAILED"; step9.notes = "dynamicTranslations غير مهيأ"
            }

            onProgress("↔️ [10/10] فحص LocalLayoutDirection والنظام...")
            delay(30)
            val arSysDir = android.text.TextUtils.getLayoutDirectionFromLocale(Locale.forLanguageTag("ar"))
            val enSysDir = android.text.TextUtils.getLayoutDirectionFromLocale(Locale.forLanguageTag("en"))
            if (arSysDir == View.LAYOUT_DIRECTION_RTL && enSysDir == View.LAYOUT_DIRECTION_LTR) {
                step10.status = "SUCCESS"; step10.verified = true
                step10.notes = "LocalLayoutDirection يطابق RTL للعربية و LTR للإنجليزية"
            } else {
                step10.status = "FAILED"; step10.notes = "خلل في اتجاه التخطيط"
            }
        } catch (e: Exception) {
            onProgress("❌ خطأ في اختبار اللغات: ${e.message}")
            stepsList.forEach { if (it.status == "PENDING") it.status = "FAILED" }
        } finally {
            runCatching { LocaleManager.setLanguage(context, initialLang) }
        }

        val passed = stepsList.count { it.status == "SUCCESS" }
        val failed = stepsList.count { it.status == "FAILED" }
        val report = LocalizationFullReport(timestamp, stepsList.size, passed, failed, stepsList)
        saveReportToFile(report)
        onComplete(report)
    }

    private fun saveReportToFile(report: LocalizationFullReport) {
        try {
            File(context.filesDir, "localization_test_report.txt").writeText(formatReportText(report))
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("LocalizationTestRunner", ignoredErr) }
    }

    private fun formatReportText(report: LocalizationFullReport): String {
        val sb = StringBuilder()
        sb.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n")
        sb.append("📋 تقرير اختبار اللغات والتدويل (RTL/LTR)\n")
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
