package com.example.utils.testrunners

import android.content.Context
import com.example.data.models.AdminPermissionsRegistry
import com.example.data.models.AdminRole
import com.example.data.models.UserRole
import com.example.security.AdminPermissionResolver
import com.example.ui.screens.admin.buildAdminTabsForRole
import com.example.ui.screens.admin.hasAdminTabAccess
import com.example.utils.AdminSecurityManager
import com.example.utils.DateFormatter
import com.example.utils.PermissionGuard
import kotlinx.coroutines.delay
import java.io.File

data class PermissionsUIStepReport(
    val stepName: String,
    val description: String,
    var status: String = "PENDING",
    var verified: Boolean = false,
    var notes: String = ""
)

data class PermissionsUIFullReport(
    val timestamp: String,
    val totalSteps: Int,
    val passed: Int,
    val failed: Int,
    val steps: List<PermissionsUIStepReport>
)

/**
 * 🧪 اختبارات الصلاحيات الفعلية وواجهتها (10 خطوات)
 */
class PermissionsUITestRunner(private val context: Context) {

    suspend fun runPermissionsUITest(
        onProgress: (String) -> Unit,
        onComplete: (PermissionsUIFullReport) -> Unit
    ) {
        val stepsList = mutableListOf<PermissionsUIStepReport>()
        val timestamp = DateFormatter.formatCustom(System.currentTimeMillis(), "yyyy-MM-dd HH:mm")

        fun addStep(name: String, desc: String): PermissionsUIStepReport {
            val step = PermissionsUIStepReport(name, desc)
            stepsList.add(step)
            return step
        }

        val step1 = addStep("وصول OWNER للوحة الإدارة", "المالك يرى جميع التبويبات مع بوابة BACKDOOR")
        val step2 = addStep("وصول ADMIN للوحة الإدارة", "المدير يصل لتبويبات الإدارة دون بوابة المالك")
        val step3 = addStep("وصول SUPERVISOR حسب الصلاحيات", "المشرف يرى فقط الأقسام المفوضة له")
        val step4 = addStep("منع GUEST من لوحة الإدارة", "الزائر والمستخدم العادي ممنوعان تماماً")
        val step5 = addStep("ظهور UnauthorizedView", "تحقق شرط عرض شاشة عدم الصلاحية عند الرفض")
        val step6 = addStep("PermissionGuard.hasPermission للمستخدم العادي", "التحقق من رفض GUEST/USER للمفاتيح الحساسة")
        val step7 = addStep("PermissionGuard.canPerformAction", "اختبار الإجراءات الفرعية ADD و DELETE للمتاجر")
        val step8 = addStep("AdminPermissionResolver.resolve", "اختبار تحليل الصلاحيات الصريحة ومصفوفة الأدوار")
        val step9 = addStep("UserRole.fromCode", "تحويل جميع الأكواد والاختصارات للأدوار القياسية")
        val step10 = addStep("AdminSecurityManager.hasSupervisorPermission", "تمييز الأدوار الإدارية والإشرافية بدقة")

        try {
            onProgress("👑 [1/10] فحص وصول OWNER...")
            delay(30)
            val ownerTabs = buildAdminTabsForRole("OWNER", emptyList())
            if (ownerTabs.any { it.first == "BACKDOOR" } && AdminSecurityManager.hasOwnerPermission("OWNER")) {
                step1.status = "SUCCESS"; step1.verified = true
                step1.notes = "المالك يمتلك كافة التبويبات (${ownerTabs.size}) وبوابة BACKDOOR"
            } else {
                step1.status = "FAILED"; step1.notes = "فشل التحقق من وصول المالك"
            }

            onProgress("🛡️ [2/10] فحص وصول ADMIN...")
            delay(30)
            val adminTabs = buildAdminTabsForRole("ADMIN", emptyList())
            if (adminTabs.size >= 38 && adminTabs.none { it.first == "BACKDOOR" } && AdminSecurityManager.hasAdminPermission("ADMIN")) {
                step2.status = "SUCCESS"; step2.verified = true
                step2.notes = "الأدمن يصل لـ ${adminTabs.size} تبويباً مع حجب BACKDOOR"
            } else {
                step2.status = "FAILED"; step2.notes = "فشل التحقق من وصول الأدمن"
            }

            onProgress("🔎 [3/10] فحص وصول SUPERVISOR حسب الصلاحيات...")
            delay(30)
            val supPerms = listOf("BOOKINGS", "CHATS")
            val canBook = hasAdminTabAccess("BOOKINGS", "SUPERVISOR", supPerms)
            val deniedBackdoor = !hasAdminTabAccess("BACKDOOR", "SUPERVISOR", supPerms)
            val deniedPayments = !hasAdminTabAccess("PAYMENTS", "SUPERVISOR", supPerms)
            if (canBook && deniedBackdoor && deniedPayments) {
                step3.status = "SUCCESS"; step3.verified = true
                step3.notes = "المشرف يرى المفوّض له فقط ويُحجب عن غير المصرح"
            } else {
                step3.status = "FAILED"; step3.notes = "تسرب صلاحيات في المشرف"
            }

            onProgress("🚫 [4/10] منع GUEST من لوحة الإدارة...")
            delay(30)
            val guestTabs = buildAdminTabsForRole("GUEST", emptyList())
            if (guestTabs.isEmpty() && !hasAdminTabAccess("STATS", "GUEST", listOf("ALL"))) {
                step4.status = "SUCCESS"; step4.verified = true
                step4.notes = "الزائر ممنوع كلياً من كافة تبويبات الإدارة"
            } else {
                step4.status = "FAILED"; step4.notes = "الزائر حصل على تبويب غير مصرح"
            }

            onProgress("🔒 [5/10] فحص شرط ظهور UnauthorizedView...")
            delay(30)
            val shouldRenderUnauthorized = !PermissionGuard.hasPermission(AdminRole.SUPERVISOR, "OWNER_CONTROL", supPerms)
            if (shouldRenderUnauthorized) {
                step5.status = "SUCCESS"; step5.verified = true
                step5.notes = "شرط إظهار UnauthorizedView يعمل عند غياب الصلاحية"
            } else {
                step5.status = "FAILED"; step5.notes = "لم يتفعل حاجز UnauthorizedView"
            }

            onProgress("🔑 [6/10] فحص PermissionGuard.hasPermission للمستخدم...")
            delay(30)
            val clientPermDenied = !PermissionGuard.hasPermission("CLIENT", PermissionGuard.PERMISSION_STORES, emptyList())
            val permsRegistryLoaded = AdminPermissionsRegistry.allPermissions.size >= 500
            if (clientPermDenied && permsRegistryLoaded) {
                step6.status = "SUCCESS"; step6.verified = true
                step6.notes = "رفض العميل للمفاتيح الإدارية عبر ${AdminPermissionsRegistry.allPermissions.size} صلاحية"
            } else {
                step6.status = "FAILED"; step6.notes = "خطأ في حراسة PermissionGuard"
            }

            onProgress("⚙️ [7/10] فحص PermissionGuard.canPerformAction...")
            delay(30)
            val canAddStore = PermissionGuard.canPerformAction(AdminRole.SUPERVISOR, "STORE", "ADD", listOf("STORES"))
            val cannotDeleteJob = !PermissionGuard.canPerformAction(AdminRole.SUPERVISOR, "JOB", "DELETE", listOf("STORES"))
            if (canAddStore && cannotDeleteJob) {
                step7.status = "SUCCESS"; step7.verified = true
                step7.notes = "canPerformAction يضبط الصلاحيات التفصيلية لكل قطاع"
            } else {
                step7.status = "FAILED"; step7.notes = "فشل ضبط canPerformAction"
            }

            onProgress("🧩 [8/10] فحص AdminPermissionResolver.resolve...")
            delay(30)
            val resolvedOwner = AdminPermissionResolver.resolve("OWNER", null)
            val resolvedSupExplicit = AdminPermissionResolver.resolve("SUPERVISOR", listOf("BOOKINGS"))
            val resolvedGuest = AdminPermissionResolver.resolve("CLIENT", null)
            if (AdminPermissionResolver.hasAccess(resolvedOwner, "ANY") &&
                resolvedSupExplicit == setOf("BOOKINGS") &&
                resolvedGuest.isEmpty()
            ) {
                step8.status = "SUCCESS"; step8.verified = true
                step8.notes = "محلل الصلاحيات يطبق قاعدة الرفض الافتراضي بأمان"
            } else {
                step8.status = "FAILED"; step8.notes = "خلل في AdminPermissionResolver"
            }

            onProgress("🎭 [9/10] فحص UserRole.fromCode...")
            delay(30)
            val roleChecks = UserRole.fromCode("PROVIDER") == UserRole.TECHNICIAN &&
                UserRole.fromCode("STORE") == UserRole.STORE_OWNER &&
                UserRole.fromCode("UNKNOWN_XYZ") == UserRole.GUEST
            if (roleChecks) {
                step9.status = "SUCCESS"; step9.verified = true
                step9.notes = "تم توحيد الأدوار والاختصارات بدقة"
            } else {
                step9.status = "FAILED"; step9.notes = "فشل تحويل UserRole.fromCode"
            }

            onProgress("🛂 [10/10] فحص AdminSecurityManager.hasSupervisorPermission...")
            delay(30)
            val staffChecks = AdminSecurityManager.hasSupervisorPermission("SUPERVISOR") &&
                AdminSecurityManager.hasSupervisorPermission("ADMIN") &&
                AdminSecurityManager.hasSupervisorPermission("OWNER") &&
                !AdminSecurityManager.hasSupervisorPermission("CLIENT")
            if (staffChecks) {
                step10.status = "SUCCESS"; step10.verified = true
                step10.notes = "تمييز الكادر الإداري عن العملاء والزوار يعمل بدقة"
            } else {
                step10.status = "FAILED"; step10.notes = "فشل hasSupervisorPermission"
            }
        } catch (e: Exception) {
            onProgress("❌ خطأ في اختبار الصلاحيات: ${e.message}")
            stepsList.forEach { if (it.status == "PENDING") it.status = "FAILED" }
        }

        val passed = stepsList.count { it.status == "SUCCESS" }
        val failed = stepsList.count { it.status == "FAILED" }
        val report = PermissionsUIFullReport(timestamp, stepsList.size, passed, failed, stepsList)
        saveReportToFile(report)
        onComplete(report)
    }

    private fun saveReportToFile(report: PermissionsUIFullReport) {
        try {
            File(context.filesDir, "permissions_ui_test_report.txt").writeText(formatReportText(report))
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("PermissionsUITestRunner", ignoredErr) }
    }

    private fun formatReportText(report: PermissionsUIFullReport): String {
        val sb = StringBuilder()
        sb.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n")
        sb.append("📋 تقرير اختبار الصلاحيات الفعلية (UI)\n")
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
