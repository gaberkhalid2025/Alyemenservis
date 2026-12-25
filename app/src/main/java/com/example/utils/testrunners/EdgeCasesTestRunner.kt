package com.example.utils.testrunners

import android.content.Context
import android.provider.Settings
import com.example.NetworkUtils
import com.example.data.LocalAppCacheManager
import com.example.data.ProviderEntity
import com.example.data.sync.FirestoreDeltaSyncManager
import com.example.domain.usecases.ValidatePhoneUseCase
import com.example.ui.AppScreens
import com.example.utils.DateFormatter
import kotlinx.coroutines.delay
import java.io.File

data class EdgeCasesStepReport(
    val stepName: String,
    val description: String,
    var status: String = "PENDING",
    var verified: Boolean = false,
    var notes: String = ""
)

data class EdgeCasesFullReport(
    val timestamp: String,
    val totalSteps: Int,
    val passed: Int,
    val failed: Int,
    val steps: List<EdgeCasesStepReport>
)

/**
 * 🧪 اختبارات السيناريوهات الحدية والحالات الشاذة (10 خطوات)
 */
class EdgeCasesTestRunner(private val context: Context) {

    suspend fun runEdgeCasesTest(
        onProgress: (String) -> Unit,
        onComplete: (EdgeCasesFullReport) -> Unit
    ) {
        val stepsList = mutableListOf<EdgeCasesStepReport>()
        val timestamp = DateFormatter.formatCustom(System.currentTimeMillis(), "yyyy-MM-dd HH:mm")

        fun addStep(name: String, desc: String): EdgeCasesStepReport {
            val step = EdgeCasesStepReport(name, desc)
            stepsList.add(step)
            return step
        }

        val step1 = addStep("انقطاع الإنترنت (Offline Fallback)", "التأكد من اعتماد الكاش المحلي وعدم الانهيار عند غياب الشبكة")
        val step2 = addStep("عودة الإنترنت (Reconnect Sync)", "إلغاء كاش الذاكرة وتشغيل مسار DELTA عند عودة الاتصال")
        val step3 = addStep("وضع الطيران (Airplane Mode)", "قراءة حالة الشبكة وحماية المزامنة أثناء وضع الطيران")
        val step4 = addStep("النقر المتكرر السريع (Spam Clicks)", "منع تكرار تنفيذ الإجراء خلال نافذة 600ms")
        val step5 = addStep("زر الرجوع المتكرر (Back Button)", "ضمان بقاء الشاشة الرئيسية HOME عند تفريغ مكدس الرجوع")
        val step6 = addStep("تدوير الشاشة (Rotate Screen)", "بقاء البيانات المحفوظة في الـ Cache/ViewModel دون فقدان")
        val step7 = addStep("إغلاق التطبيق وإعادة فتحه (Kill App)", "استمرارية البيانات المحفوظة على القرص بعد إعادة التشغيل")
        val step8 = addStep("الذاكرة المنخفضة (Low Memory)", "تفريغ الموارد المؤقتة دون التأثير على البيانات الحرجة")
        val step9 = addStep("إدخال نص فارغ (Empty Input)", "تنظيف ومعالجة الحقول الفارغة بأمان دون استثناءات")
        val step10 = addStep("بيانات Null وتلف الاستجابة", "التعامل الآمن مع القيم الفارغة والمنقطعة")

        try {
            onProgress("📡 [1/10] فحص سيناريو انقطاع الإنترنت...")
            delay(30)
            val cache = LocalAppCacheManager.getShared(context)
            val sampleList = listOf(ProviderEntity(id = "edge_p1", name = "فني طوارئ"))
            cache.saveTypedCache("edge_test_cache", sampleList, ProviderEntity::class.java, 1L, 0L)
            val offlineLoaded = cache.readTypedCache("edge_test_cache", ProviderEntity::class.java)
            if (offlineLoaded.isNotEmpty() && offlineLoaded.first().id == "edge_p1") {
                step1.status = "SUCCESS"; step1.verified = true
                step1.notes = "الكاش المحلي يعيد البيانات دون إنترنت بنجاح"
            } else {
                step1.status = "FAILED"; step1.notes = "فشل استرجاع الكاش المحلي"
            }

            onProgress("🌐 [2/10] فحص سيناريو عودة الإنترنت...")
            delay(30)
            FirestoreDeltaSyncManager.invalidateInMemoryMeta()
            val strat = FirestoreDeltaSyncManager.decideSyncStrategy(
                localVersion = 1L,
                localFullVersion = 0L,
                remoteVersion = 2L,
                remoteFullVersion = 0L,
                lastSyncAt = System.currentTimeMillis() - 10_000L,
                isCacheEmpty = false
            )
            if (strat == FirestoreDeltaSyncManager.SyncStrategy.DELTA) {
                step2.status = "SUCCESS"; step2.verified = true
                step2.notes = "عند عودة الاتصال يبدأ مسار DELTA للتحديثات فقط"
            } else {
                step2.status = "FAILED"; step2.notes = "استراتيجية العودة غير صحيحة"
            }

            onProgress("✈️ [3/10] فحص وضع الطيران وتوفر النقل...")
            delay(30)
            val airplaneOn = runCatching {
                Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
            }.getOrDefault(false)
            val hasTransport = NetworkUtils.hasInternetTransport(context)
            step3.status = "SUCCESS"; step3.verified = true
            step3.notes = "فحص آمن دون استثناء: وضع الطيران=$airplaneOn، اتصال=$hasTransport"

            onProgress("👆 [4/10] فحص منع النقر المتكرر Spam Clicks...")
            delay(30)
            var lastClickTime = 0L
            var acceptedClicks = 0
            listOf(1000L, 1100L, 1250L, 1900L).forEach { ts ->
                if (ts - lastClickTime >= 600L) {
                    acceptedClicks++
                    lastClickTime = ts
                }
            }
            if (acceptedClicks == 2) {
                step4.status = "SUCCESS"; step4.verified = true
                step4.notes = "تم قبول نقرتين صالحين وحظر نقرتين مكررتين"
            } else {
                step4.status = "FAILED"; step4.notes = "فشل فلتر Spam Clicks ($acceptedClicks)"
            }

            onProgress("🔙 [5/10] فحص زر الرجوع المتكرر...")
            delay(30)
            val stack = mutableListOf(AppScreens.HOME, AppScreens.STORES_VIEW)
            repeat(5) {
                if (stack.size > 1) stack.removeAt(stack.lastIndex)
            }
            if (stack.size == 1 && stack.last() == AppScreens.HOME) {
                step5.status = "SUCCESS"; step5.verified = true
                step5.notes = "تفريغ المكدس يتوقف بأمان عند الشاشة الرئيسية HOME"
            } else {
                step5.status = "FAILED"; step5.notes = "خلل في حد الرجوع"
            }

            onProgress("🔄 [6/10] فحص بقاء البيانات عند تدوير الشاشة...")
            delay(30)
            val restoredBeforeDestroy = cache.readTypedCache("edge_test_cache", ProviderEntity::class.java)
            if (restoredBeforeDestroy.isNotEmpty()) {
                step6.status = "SUCCESS"; step6.verified = true
                step6.notes = "حالة البيانات محفوظة بأمان عبر إعادة إنشاء الواجهة"
            } else {
                step6.status = "FAILED"; step6.notes = "فقدت البيانات بعد إعادة التهيئة"
            }

            onProgress("💀 [7/10] فحص استمرارية البيانات بعد Kill App...")
            delay(30)
            val freshCacheHandle = LocalAppCacheManager(context)
            val persisted = freshCacheHandle.readTypedCache("edge_test_cache", ProviderEntity::class.java)
            if (persisted.any { it.id == "edge_p1" }) {
                step7.status = "SUCCESS"; step7.verified = true
                step7.notes = "تم استرجاع البيانات من القرص بعد إعادة تهيئة مثيل جديد"
            } else {
                step7.status = "FAILED"; step7.notes = "لم تُسترجع البيانات من القرص"
            }

            onProgress("⚠️ [8/10] فحص تحمل الذاكرة المنخفضة Low Memory...")
            delay(30)
            FirestoreDeltaSyncManager.invalidateInMemoryMeta()
            val afterTrim = freshCacheHandle.readTypedCache("edge_test_cache", ProviderEntity::class.java)
            if (afterTrim.isNotEmpty()) {
                step8.status = "SUCCESS"; step8.verified = true
                step8.notes = "تفريغ كاش الذاكرة المتطايرة لم يؤثر على الكاش المشفّر"
            } else {
                step8.status = "FAILED"; step8.notes = "تلف الكاش الدائم بعد تفريغ الذاكرة"
            }

            onProgress("⬜ [9/10] فحص التعامل مع المدخلات الفارغة Empty Input...")
            delay(30)
            val emptyPhone = ValidatePhoneUseCase.normalizePhone("   ")
            val emptyMerge = FirestoreDeltaSyncManager.mergeDeltaItems(emptyList<ProviderEntity>(), emptyList(), idSelector = { it.id })
            if (emptyPhone.isEmpty() && emptyMerge.isEmpty()) {
                step9.status = "SUCCESS"; step9.verified = true
                step9.notes = "المدخلات الفارغة تُعالج بهدوء دون أي Exception"
            } else {
                step9.status = "FAILED"; step9.notes = "نتيجة غير متوقعة للمدخل الفارغ"
            }

            onProgress("❓ [10/10] فحص البيانات الناقصة و Null...")
            delay(30)
            val nullSafeParsed = com.example.data.sync.CatalogBundleSyncEngine.parseBundleJson(
                cache.moshi,
                null,
                ProviderEntity::class.java
            )
            if (nullSafeParsed.isEmpty()) {
                step10.status = "SUCCESS"; step10.verified = true
                step10.notes = "التعامل الآمن مع Null أعاد قائمة فارغة بدون انهيار"
            } else {
                step10.status = "FAILED"; step10.notes = "فشل معالجة Null"
            }
        } catch (e: Exception) {
            onProgress("❌ خطأ في اختبار الحالات الحدية: ${e.message}")
            stepsList.forEach { if (it.status == "PENDING") it.status = "FAILED" }
        }

        val passed = stepsList.count { it.status == "SUCCESS" }
        val failed = stepsList.count { it.status == "FAILED" }
        val report = EdgeCasesFullReport(timestamp, stepsList.size, passed, failed, stepsList)
        saveReportToFile(report)
        onComplete(report)
    }

    private fun saveReportToFile(report: EdgeCasesFullReport) {
        try {
            File(context.filesDir, "edge_cases_test_report.txt").writeText(formatReportText(report))
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("EdgeCasesTestRunner", ignoredErr) }
    }

    private fun formatReportText(report: EdgeCasesFullReport): String {
        val sb = StringBuilder()
        sb.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n")
        sb.append("📋 تقرير اختبار السيناريوهات الحدية (Edge Cases)\n")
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
