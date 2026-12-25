package com.example.ui.screens.admin

import androidx.compose.runtime.Composable
import com.example.utils.*
import kotlinx.coroutines.delay

@Composable
internal fun RegistrationTestSystemContent(
    selectedSystem: TestSystem,
    masterDiagnosticReport: ComprehensiveDiagnosticReport,
    regReport: FullTestReport?,
    bookingReport: BookingFullReport?,
    instantReport: InstantRequestFullReport?,
    chatReport: ChatFullReport?,
    paymentReport: PaymentFullReport?,
    reviewReport: ReviewFullReport?,
    notificationReport: NotificationFullReport?,
    reportReport: ReportFullReport?,
    mapReport: MapFullReport?,
    searchReport: SearchFullReport?,
    profileReport: ProfileFullReport?,
    permissionReport: PermissionFullReport?,
    settingsReport: SettingsFullReport?,
    onCopyError: (String) -> Unit
) {
    when (selectedSystem) {
        TestSystem.REGISTRATION -> RenderDetailedSystemSection(
            title = "1. نظام التسجيل الشامل (8 أقسام)",
            details = masterDiagnosticReport.systemDetails["1. نظام التسجيل الشامل (8 أقسام)"],
            onCopyError = onCopyError
        )
        TestSystem.BOOKINGS -> RenderDetailedSystemSection(
            title = "2. نظام الحجوزات والدورة المستندية",
            details = masterDiagnosticReport.systemDetails["2. نظام الحجوزات والدورة المستندية"],
            onCopyError = onCopyError
        )
        TestSystem.INSTANT_REQUESTS -> RenderDetailedSystemSection(
            title = "3. نظام الطلبات العاجلة وعروض الأسعار",
            details = masterDiagnosticReport.systemDetails["3. نظام الطلبات العاجلة وعروض الأسعار"],
            onCopyError = onCopyError
        )
        TestSystem.CHATS -> RenderDetailedSystemSection(
            title = "4. نظام المحادثات الفورية والوسائط",
            details = masterDiagnosticReport.systemDetails["4. نظام المحادثات الفورية والوسائط"],
            onCopyError = onCopyError
        )
        TestSystem.PAYMENTS -> RenderDetailedSystemSection(
            title = "5. نظام المدفوعات والمحافظ المالية",
            details = masterDiagnosticReport.systemDetails["5. نظام المدفوعات والمحافظ المالية"],
            onCopyError = onCopyError
        )
        TestSystem.REVIEWS -> RenderDetailedSystemSection(
            title = "6. نظام التقييمات ومراجعة الأبعاد",
            details = masterDiagnosticReport.systemDetails["6. نظام التقييمات ومراجعة الأبعاد"],
            onCopyError = onCopyError
        )
        TestSystem.NOTIFICATIONS -> RenderDetailedSystemSection(
            title = "7. نظام الإشعارات والتنبيهات الجغرافية",
            details = masterDiagnosticReport.systemDetails["7. نظام الإشعارات والتنبيهات الجغرافية"],
            onCopyError = onCopyError
        )
        TestSystem.REPORTS -> RenderDetailedSystemSection(
            title = "8. نظام البلاغات والشكاوى الإدارية",
            details = masterDiagnosticReport.systemDetails["8. نظام البلاغات والشكاوى الإدارية"],
            onCopyError = onCopyError
        )
        TestSystem.MAPS -> RenderDetailedSystemSection(
            title = "9. نظام الخريطة التفاعلية GPS و MapLibre GL",
            details = masterDiagnosticReport.systemDetails["9. نظام الخريطة التفاعلية GPS و MapLibre GL"],
            onCopyError = onCopyError
        )
        TestSystem.SEARCH -> RenderDetailedSystemSection(
            title = "10. نظام البحث الذكي والفلترة",
            details = masterDiagnosticReport.systemDetails["10. نظام البحث الذكي والفلترة"],
            onCopyError = onCopyError
        )
        TestSystem.PROFILES -> RenderDetailedSystemSection(
            title = "11. نظام الملفات الشخصية (8 أنواع حسابات)",
            details = masterDiagnosticReport.systemDetails["11. نظام الملفات الشخصية (8 أنواع)"],
            onCopyError = onCopyError
        )
        TestSystem.PERMISSIONS -> RenderDetailedSystemSection(
            title = "12. نظام صلاحيات الأدمن والمالك والمشرفين",
            details = masterDiagnosticReport.systemDetails["12. نظام صلاحيات الأدمن والمالك"],
            onCopyError = onCopyError
        )
        TestSystem.SETTINGS_SYNC -> RenderSettingsDiagnosticSection(
            report = settingsReport,
            onCopyError = onCopyError
        )
        TestSystem.RUN_ALL -> RenderMasterDiagnosticSummary(
            report = masterDiagnosticReport,
            reg = regReport,
            bk = bookingReport,
            inst = instantReport,
            ch = chatReport,
            pay = paymentReport,
            rev = reviewReport,
            noti = notificationReport,
            rep = reportReport,
            mp = mapReport,
            srh = searchReport,
            prof = profileReport,
            perm = permissionReport,
            sett = settingsReport,
            onCopyError = onCopyError
        )
    }
}

suspend fun runAll13SystemsSequentialTests(
    regRunner: RegistrationTestRunner,
    bookingRunner: BookingTestRunner,
    instantRunner: InstantRequestTestRunner,
    chatRunner: ChatTestRunner,
    paymentRunner: PaymentTestRunner,
    reviewRunner: ReviewTestRunner,
    notificationRunner: NotificationTestRunner,
    reportRunner: ReportTestRunner,
    mapRunner: MapTestRunner,
    searchRunner: SearchTestRunner,
    profileRunner: ProfileDiagnosticRunner,
    permissionRunner: PermissionsDiagnosticRunner,
    settingsRunner: SettingsSyncDiagnosticRunner,
    onProgress: (String) -> Unit,
    onComplete: (
        FullTestReport?, BookingFullReport?, InstantRequestFullReport?,
        ChatFullReport?, PaymentFullReport?, ReviewFullReport?,
        NotificationFullReport?, ReportFullReport?, MapFullReport?,
        SearchFullReport?, ProfileFullReport?, PermissionFullReport?, SettingsFullReport?
    ) -> Unit
) {
    var reg: FullTestReport? = null
    var book: BookingFullReport? = null
    var inst: InstantRequestFullReport? = null
    var ch: ChatFullReport? = null
    var pay: PaymentFullReport? = null
    var rev: ReviewFullReport? = null
    var noti: NotificationFullReport? = null
    var rep: ReportFullReport? = null
    var mp: MapFullReport? = null
    var srh: SearchFullReport? = null
    var prof: ProfileFullReport? = null
    var perm: PermissionFullReport? = null
    var sett: SettingsFullReport? = null

    onProgress("🧪 جاري بدء الفحص الهندسي الشامل لكافة أنظمة التطبيق (13 نظاماً)...")
    delay(400)

    regRunner.runFullTest(
        onProgress = { onProgress("🎫 [1/13] التسجيل: $it") },
        onComplete = { reg = it }
    )
    delay(300)

    bookingRunner.runBookingTest(
        onProgress = { onProgress("📅 [2/13] الحجوزات: $it") },
        onComplete = { book = it }
    )
    delay(300)

    instantRunner.runInstantRequestTest(
        onProgress = { onProgress("⚡ [3/13] الطلبات العاجلة: $it") },
        onComplete = { inst = it }
    )
    delay(300)

    chatRunner.runChatTest(
        onProgress = { onProgress("💬 [4/13] المحادثات: $it") },
        onComplete = { ch = it }
    )
    delay(300)

    paymentRunner.runPaymentTest(
        onProgress = { onProgress("💳 [5/13] المدفوعات: $it") },
        onComplete = { pay = it }
    )
    delay(300)

    reviewRunner.runReviewTest(
        onProgress = { onProgress("⭐ [6/13] التقييمات: $it") },
        onComplete = { rev = it }
    )
    delay(300)

    notificationRunner.runNotificationTest(
        onProgress = { onProgress("🔔 [7/13] الإشعارات: $it") },
        onComplete = { noti = it }
    )
    delay(300)

    reportRunner.runReportTest(
        onProgress = { onProgress("📢 [8/13] الشكاوى والتقارير: $it") },
        onComplete = { rep = it }
    )
    delay(300)

    mapRunner.runMapTest(
        onProgress = { onProgress("🗺️ [9/13] الخريطة GPS و MapLibre GL: $it") },
        onComplete = { mp = it }
    )
    delay(300)

    searchRunner.runSearchTest(
        onProgress = { onProgress("🔍 [10/13] البحث والفلترة: $it") },
        onComplete = { srh = it }
    )
    delay(300)

    profileRunner.runProfileDiagnostics(
        onProgress = { onProgress("👤 [11/13] الملفات الشخصية (8 أنواع): $it") },
        onComplete = { prof = it }
    )
    delay(300)

    permissionRunner.runPermissionsDiagnostics(
        onProgress = { onProgress("🛡️ [12/13] صلاحيات الأدمن والمالك: $it") },
        onComplete = { perm = it }
    )
    delay(300)

    settingsRunner.runSettingsDiagnostics(
        onProgress = { onProgress("⚙️ [13/13] الإعدادات والمزامنة اللحظية: $it") },
        onComplete = { sett = it }
    )
    delay(300)

    onComplete(reg, book, inst, ch, pay, rev, noti, rep, mp, srh, prof, perm, sett)
}
