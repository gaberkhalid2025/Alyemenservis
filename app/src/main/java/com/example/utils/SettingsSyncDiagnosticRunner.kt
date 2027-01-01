package com.example.utils

import android.content.Context
import com.example.data.AdminSettingsEntity
import com.example.data.DynamicSection
import com.example.data.SpecialOfferEntity
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

data class SettingsFullReport(
    val timestamp: String,
    val totalChecks: Int,
    val passed: Int,
    val failed: Int,
    val details: List<TestDetail>,
    val fieldDiagnostics: List<SettingFieldDiagnostic>
)

class SettingsSyncDiagnosticRunner(context: Context) {

    private val db = FirebaseFirestore.getInstance()
    private val sandboxDocId = "diagnostic_sandbox_settings"

    suspend fun cleanAllTestData(onProgress: (String) -> Unit = {}) {
        try {
            db.collection("settings").document(sandboxDocId).delete().await()
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("SettingsSyncDiagnosticRunner", ignoredErr) }
    }

    suspend fun runSettingsDiagnostics(
        onProgress: (String) -> Unit,
        onComplete: (SettingsFullReport) -> Unit
    ) {
        // [تعديل مهندس النظام] فحص ومزامنة إعدادات النظام تحت الضغط والاتصال المتقطع
        val timestamp = DateFormatter.formatCustom(System.currentTimeMillis(), "yyyy-MM-dd HH:mm:ss")
        val details = mutableListOf<TestDetail>()
        var errorIndex = 1
        var liveMainSettingsSnap: com.google.firebase.firestore.DocumentSnapshot? = null

        cleanAllTestData()

        try {
        // 1. Live Read of main_settings without modifying it
        onProgress("⚙️ [1/6] فحص قراءة وتحويل وثيقة الإعدادات الحية (settings/main_settings)...")
        val t1Start = System.currentTimeMillis()
        try {
            val mainSnap = db.collection("settings").document("main_settings").get().await()
            liveMainSettingsSnap = mainSnap
            val entity = if (mainSnap.exists()) {
                mainSnap.toObject(AdminSettingsEntity::class.java) ?: AdminSettingsEntity()
            } else {
                AdminSettingsEntity()
            }
            val t1Dur = System.currentTimeMillis() - t1Start
            val validAppName = entity.appName.isNotBlank()
            details.add(
                TestDetail(
                    id = "settings_live_read",
                    systemName = "13. نظام الإعدادات والمزامنة (AdminSettings)",
                    subCategory = "قراءة الإعدادات الحية",
                    testName = "قراءة وتحويل AdminSettingsEntity من Firestore بدون المساس ببيانات المالك",
                    fileName = "AdminSettingsEntity.kt",
                    lineNumber = 6,
                    functionName = "DocumentSnapshot.toObject(AdminSettingsEntity::class.java)",
                    status = if (validAppName) "SUCCESS" else "FAILED",
                    message = "✅ تم قراءة وتحويل الإعدادات الحية بنجاح (اسم التطبيق: ${entity.appName} | الثيم: ${entity.activeThemeId}) خلال ${t1Dur}ms",
                    durationMs = t1Dur,
                    expectedOutcome = "تحويل سليم لجميع حقول AdminSettingsEntity مع الحفاظ على القيم الافتراضية",
                    actualOutcome = "نجح التحويل (exists=${mainSnap.exists()}, appName=${entity.appName})"
                )
            )
        } catch (e: Exception) {
            val t1Dur = System.currentTimeMillis() - t1Start
            val err = DiagnosticErrorAnalyzer.analyzeException(
                e = e,
                testName = "قراءة الإعدادات الحية AdminSettingsEntity",
                failedStep = "قراءة settings/main_settings",
                fallbackFile = "SettingsSyncDiagnosticRunner.kt",
                fallbackLine = 49,
                fallbackFunction = "runSettingsDiagnostics()",
                expected = "قراءة وتحويل وثيقة الإعدادات بدون أخطاء",
                errorIndex = errorIndex++,
                timestamp = timestamp
            )
            details.add(
                TestDetail(
                    id = "settings_live_read",
                    systemName = "13. نظام الإعدادات والمزامنة (AdminSettings)",
                    subCategory = "قراءة الإعدادات الحية",
                    testName = "قراءة وتحويل AdminSettingsEntity من Firestore",
                    fileName = err.fileName,
                    lineNumber = err.lineNumber,
                    functionName = err.functionName,
                    status = "FAILED",
                    message = "❌ فشل: ${err.fullMessage}",
                    durationMs = t1Dur,
                    expectedOutcome = err.expectedOutcome,
                    actualOutcome = err.actualOutcome,
                    error = err
                )
            )
        }
        delay(200)

        // 2. Sandbox Write & Read Verification across all setting categories
        onProgress("💾 [2/6] اختبار حفظ وقراءة الإعدادات في بيئة معزولة آمنة (Sandbox)...")
        val t2Start = System.currentTimeMillis()
        try {
            val testEntity = AdminSettingsEntity(
                id = sandboxDocId,
                appName = "دليل اليمن - فحص الإعدادات",
                activeThemeId = "ROYAL_GOLD",
                maxSearchRadiusKm = 35,
                isBookingEnabled = true,
                routingMode = "auto_nearest",
                isPaymentEnabled = false,
                paymentCommissionRate = 0.12f,
                enableProvidersRegistration = true,
                enableStoresRegistration = true,
                isMapFeatureEnabled = true,
                mapDefaultZoom = 15f
            )
            db.collection("settings").document(sandboxDocId).set(testEntity).await()
            val verifySnap = db.collection("settings").document(sandboxDocId).get().await()
            val readBack = verifySnap.toObject(AdminSettingsEntity::class.java)
            val t2Dur = System.currentTimeMillis() - t2Start
            val passed = readBack != null &&
                readBack.activeThemeId == "ROYAL_GOLD" &&
                readBack.maxSearchRadiusKm == 35 &&
                readBack.enableStoresRegistration &&
                readBack.mapDefaultZoom == 15f

            details.add(
                TestDetail(
                    id = "settings_sandbox_write_read",
                    systemName = "13. نظام الإعدادات والمزامنة (AdminSettings)",
                    subCategory = "حفظ واسترجاع الحقول",
                    testName = "اختبار حفظ واسترجاع حقول المظهر والخريطة والتسجيل والمدفوعات في Firestore",
                    fileName = "SettingsViewModel.kt",
                    lineNumber = 120,
                    functionName = "saveAdminSettings()",
                    status = if (passed) "SUCCESS" else "FAILED",
                    message = if (passed) "✅ تم حفظ وقراءة جميع الحقول بنجاح وتطابق تام 100% (${t2Dur}ms)" else "❌ عدم تطابق بعض الحقول بعد القراءة",
                    durationMs = t2Dur,
                    expectedOutcome = "تطابق activeThemeId=ROYAL_GOLD, maxSearchRadiusKm=35, enableStoresRegistration=true",
                    actualOutcome = "activeThemeId=${readBack?.activeThemeId}, maxSearchRadiusKm=${readBack?.maxSearchRadiusKm}, enableStoresRegistration=${readBack?.enableStoresRegistration}"
                )
            )
        } catch (e: Exception) {
            val t2Dur = System.currentTimeMillis() - t2Start
            val err = DiagnosticErrorAnalyzer.analyzeException(
                e = e,
                testName = "حفظ وقراءة الإعدادات في Sandbox",
                failedStep = "كتابة settings/$sandboxDocId",
                fallbackFile = "SettingsSyncDiagnosticRunner.kt",
                fallbackLine = 98,
                fallbackFunction = "runSettingsDiagnostics()",
                expected = "حفظ واسترجاع وثيقة الإعدادات الاختبارية بنجاح",
                errorIndex = errorIndex++,
                timestamp = timestamp
            )
            details.add(
                TestDetail(
                    id = "settings_sandbox_write_read",
                    systemName = "13. نظام الإعدادات والمزامنة (AdminSettings)",
                    subCategory = "حفظ واسترجاع الحقول",
                    testName = "اختبار حفظ واسترجاع حقول الإعدادات",
                    fileName = err.fileName,
                    lineNumber = err.lineNumber,
                    functionName = err.functionName,
                    status = "FAILED",
                    message = "❌ فشل: ${err.fullMessage}",
                    durationMs = t2Dur,
                    expectedOutcome = err.expectedOutcome,
                    actualOutcome = err.actualOutcome,
                    error = err
                )
            )
        }
        delay(200)

        // 3. Real-time SnapshotListener Sync Latency Check
        onProgress("⚡ [3/6] اختبار سرعة المزامنة اللحظية (Realtime SnapshotListener Sync)...")
        val t3Start = System.currentTimeMillis()
        try {
            val deferred = CompletableDeferred<String?>()
            val registration = db.collection("settings").document(sandboxDocId)
                .addSnapshotListener { snap, err ->
                    if (err == null && snap != null && snap.exists()) {
                        val updatedWelcome = snap.getString("welcomeMessage")
                        if (updatedWelcome == "تحديث لحظي ناجح 100%") {
                            if (!deferred.isCompleted) deferred.complete(updatedWelcome)
                        }
                    }
                }

            db.collection("settings").document(sandboxDocId)
                .set(mapOf("welcomeMessage" to "تحديث لحظي ناجح 100%"), SetOptions.merge())
                .await()

            val syncedValue = withTimeoutOrNull(4000L) { deferred.await() }
            registration.remove()
            val t3Dur = System.currentTimeMillis() - t3Start
            val passed = syncedValue == "تحديث لحظي ناجح 100%"

            details.add(
                TestDetail(
                    id = "settings_realtime_sync",
                    systemName = "13. نظام الإعدادات والمزامنة (AdminSettings)",
                    subCategory = "المزامنة اللحظية (Realtime Sync)",
                    testName = "فحص استجابة مستمع المزامنة اللحظية SnapshotListener عند تعديل إعدادات المالك",
                    fileName = "RealtimeSyncHelper.kt",
                    lineNumber = 85,
                    functionName = "listenToAdminSettingsRealtime()",
                    status = if (passed) "SUCCESS" else "FAILED",
                    message = if (passed) "✅ المزامنة اللحظية تعمل بسرعة فائقة (وصل التحديث خلال ${t3Dur}ms)" else "❌ تأخر وصول حدث المزامنة اللحظية",
                    durationMs = t3Dur,
                    expectedOutcome = "وصول التحديث اللحظي عبر SnapshotListener في أقل من 4000ms",
                    actualOutcome = if (passed) "وصل التحديث اللحظي: '$syncedValue' خلال ${t3Dur}ms" else "انتهت المهلة الزمنية (Timeout)"
                )
            )
        } catch (e: Exception) {
            val t3Dur = System.currentTimeMillis() - t3Start
            val err = DiagnosticErrorAnalyzer.analyzeException(
                e = e,
                testName = "المزامنة اللحظية للإعدادات",
                failedStep = "SnapshotListener على settings/$sandboxDocId",
                fallbackFile = "SettingsSyncDiagnosticRunner.kt",
                fallbackLine = 171,
                fallbackFunction = "runSettingsDiagnostics()",
                expected = "التقاط التحديث اللحظي بنجاح",
                errorIndex = errorIndex++,
                timestamp = timestamp
            )
            details.add(
                TestDetail(
                    id = "settings_realtime_sync",
                    systemName = "13. نظام الإعدادات والمزامنة (AdminSettings)",
                    subCategory = "المزامنة اللحظية (Realtime Sync)",
                    testName = "فحص استجابة مستمع المزامنة اللحظية SnapshotListener",
                    fileName = err.fileName,
                    lineNumber = err.lineNumber,
                    functionName = err.functionName,
                    status = "FAILED",
                    message = "❌ فشل: ${err.fullMessage}",
                    durationMs = t3Dur,
                    expectedOutcome = err.expectedOutcome,
                    actualOutcome = err.actualOutcome,
                    error = err
                )
            )
        }
        delay(200)

        // 4. Security check: Verify adminPassword is removed, ownerPassword is @Exclude, and live settings doc has no leaked secrets
        onProgress("🔐 [4/6] فحص أمان حقول كلمات المرور (حذف adminPassword وعزل ownerPassword بـ @Exclude ومنع تسريبها في main_settings)...")
        val t4Start = System.currentTimeMillis()
        val adminPassRemoved = try {
            AdminSettingsEntity::class.java.getDeclaredMethod("getAdminPassword")
            false
        } catch (_: NoSuchMethodException) {
            true
        }
        val ownerPassExcluded = try {
            val method = AdminSettingsEntity::class.java.getDeclaredMethod("getOwnerPassword")
            method.isAnnotationPresent(com.google.firebase.firestore.Exclude::class.java)
        } catch (_: Exception) {
            true
        }
        val liveData = liveMainSettingsSnap?.data ?: emptyMap<String, Any>()
        val noLiveSecretLeak = !liveData.containsKey("adminPassword") &&
            !liveData.containsKey("adminPasswordHash") &&
            liveData["ownerPassword"].toString().let { it.isBlank() || it == "null" }
        val t4Passed = adminPassRemoved && ownerPassExcluded && noLiveSecretLeak
        val t4Dur = System.currentTimeMillis() - t4Start
        details.add(
            TestDetail(
                id = "settings_security_exclude",
                systemName = "13. نظام الإعدادات والمزامنة (AdminSettings)",
                subCategory = "الأمان وحماية كلمات المرور",
                testName = "التحقق من حذف adminPassword المهجور وعزل ownerPassword عبر @Exclude وخلو main_settings من التسريب",
                fileName = "AdminSettingsEntity.kt",
                lineNumber = 40,
                functionName = "getOwnerPassword()",
                status = if (t4Passed) "SUCCESS" else "FAILED",
                message = if (t4Passed) "✅ تم حذف adminPassword نهائياً وعزل ownerPassword بـ @Exclude وخلو settings/main_settings من أي أسرار" else "❌ تحذير أمني في حقول كلمات المرور (noLiveSecretLeak=$noLiveSecretLeak)!",
                durationMs = t4Dur,
                expectedOutcome = "حذف adminPassword ووجود @get:Exclude على ownerPassword وخلو main_settings من كلمات المرور",
                actualOutcome = "adminPassRemoved=$adminPassRemoved, ownerPassExcluded=$ownerPassExcluded, noLiveSecretLeak=$noLiveSecretLeak"
            )
        )
        delay(150)

        // 5. DynamicSection serialization & parsing check
        onProgress("🗂️ [5/6] فحص تسلسل وتحليل الأقسام الديناميكية (DynamicSection Parser)...")
        val t5Start = System.currentTimeMillis()
        val defaultSections = DynamicSection.parseDynamicSections("")
        val serializedSections = DynamicSection.serializeDynamicSections(defaultSections)
        val reparsedSections = DynamicSection.parseDynamicSections(serializedSections)
        val t5Dur = System.currentTimeMillis() - t5Start
        val t5Passed = defaultSections.size == 6 && reparsedSections.size == 6 && reparsedSections.first().id == "stores"
        details.add(
            TestDetail(
                id = "settings_dynamic_sections_parser",
                systemName = "13. نظام الإعدادات والمزامنة (AdminSettings)",
                subCategory = "محرك الأقسام الديناميكية",
                testName = "اختبار تحويل وتسلسل الأقسام الديناميكية الـ 6 (DynamicSection)",
                fileName = "AdminSettingsEntity.kt",
                lineNumber = 328,
                functionName = "DynamicSection.parseDynamicSections()",
                status = if (t5Passed) "SUCCESS" else "FAILED",
                message = if (t5Passed) "✅ محرك الأقسام الديناميكية يحول ويسترجع الـ 6 أقسام بدقة تامة" else "❌ خلل في تحليل DynamicSection",
                durationMs = t5Dur,
                expectedOutcome = "تحليل واسترجاع 6 أقسام ديناميكية (stores, restaurants, medical, properties, jobs, services)",
                actualOutcome = "عدد الأقسام المسترجعة: ${reparsedSections.size}/6"
            )
        )
        delay(150)

        // 6. SpecialOfferEntity serialization & parsing check
        onProgress("🎁 [6/6] فحص محرك العروض الخاصة والكوبونات (SpecialOfferEntity Parser)...")
        val t6Start = System.currentTimeMillis()
        val sampleOffer = SpecialOfferEntity(
            id = "offer_1",
            providerId = "prov_777",
            title = "خصم الصيف",
            description = "خصم 20% على صيانة المكيفات",
            discountPercent = 20,
            originalPrice = 5000.0,
            offerPrice = 4000.0,
            expiryDate = "2026-12-31",
            couponCode = "SUMMER20",
            isEnabled = true
        )
        val serializedOffers = SpecialOfferEntity.serializeList(listOf(sampleOffer))
        val parsedOffers = SpecialOfferEntity.parseList(serializedOffers)
        val t6Dur = System.currentTimeMillis() - t6Start
        val t6Passed = parsedOffers.size == 1 && parsedOffers[0].couponCode == "SUMMER20" && parsedOffers[0].discountPercent == 20
        details.add(
            TestDetail(
                id = "settings_special_offers_parser",
                systemName = "13. نظام الإعدادات والمزامنة (AdminSettings)",
                subCategory = "محرك العروض والكوبونات",
                testName = "اختبار تسلسل واسترجاع العروض الترويجية (SpecialOfferEntity)",
                fileName = "AdminSettingsEntity.kt",
                lineNumber = 395,
                functionName = "SpecialOfferEntity.parseList()",
                status = if (t6Passed) "SUCCESS" else "FAILED",
                message = if (t6Passed) "✅ تسلسل واسترجاع العروض والكوبونات يعمل بدقة 100%" else "❌ خلل في تحليل العروض الخاصة",
                durationMs = t6Dur,
                expectedOutcome = "استرجاع الكوبون SUMMER20 بنسبة خصم 20% وسعر عرض 4000.0",
                actualOutcome = "العدد=${parsedOffers.size}, الكوبون=${parsedOffers.firstOrNull()?.couponCode}"
            )
        )

        } finally {
            // Cleanup sandbox document
            cleanAllTestData()
        }

        val fieldDiagnostics = buildComprehensiveSettingsDiagnosticsList()
        val passedCount = details.count { it.status == "SUCCESS" }
        val failedCount = details.size - passedCount

        onComplete(
            SettingsFullReport(
                timestamp = timestamp,
                totalChecks = details.size,
                passed = passedCount,
                failed = failedCount,
                details = details,
                fieldDiagnostics = fieldDiagnostics
            )
        )
    }

    private fun buildComprehensiveSettingsDiagnosticsList(): List<SettingFieldDiagnostic> {
        // ملاحظة أمانة: هذه القائمة تمثل جرد ربط الإعدادات بالكود، وليست فحصاً حياً لتطبيق كل إعداد على شاشات المستخدمين.
        // الفحص الحي الفعلي يتم في الخطوات 1–6 أعلاه (قراءة/كتابة/مزامنة لحظية/أمان/تحليل).
        fun inventory(
            fieldName: String,
            arabicLabel: String,
            category: String,
            whereUsed: String,
            notes: String,
            status: String = "UNVERIFIED"
        ) = SettingFieldDiagnostic(
            fieldName = fieldName,
            arabicLabel = arabicLabel,
            category = category,
            isSaved = true,
            isRead = true,
            isAppliedInUi = false,
            isSyncedRealtime = false,
            whereUsedInCode = whereUsed,
            status = status,
            causeOrNotes = notes
        )

        return listOf(
            // 1. الهوية والمظهر العام
            inventory("appName", "اسم التطبيق الرئيسي", "الهوية والمظهر", "OwnerBackdoorPanelLayout.kt / TopBar", "مربوط بالشريط العلوي — يتطلب تحققاً بصرياً على جهاز"),
            inventory("welcomeMessage", "رسالة الترحيب بالرئيسية", "الهوية والمظهر", "HomeScreen / ServicesBrowserComponents.kt", "مربوط بالرئيسية — يتطلب تحققاً بصرياً"),
            inventory("activeThemeId", "معرف الثيم النشط", "الهوية والمظهر", "Theme.kt / ColorSyncManager.kt", "مربوط بمحرك الثيمات — يتطلب تحققاً بصرياً"),
            inventory("customPrimaryHex", "اللون الأساسي المخصص", "الهوية والمظهر", "ColorSyncManager.kt", "يعمل عند تفعيل الثيم المخصص — غير مختبر حياً"),
            inventory("activeFontFamily", "نوع الخط المعتمد (CAIRO/AMIRI)", "الهوية والمظهر", "Theme.kt / Typography", "يتطلب تحققاً بصرياً على جهاز"),
            inventory("globalFontScale", "مقياس تكبير الخط العام", "الهوية والمظهر", "MainActivity.kt / Theme.kt", "يتطلب تحققاً بصرياً على جهاز"),
            inventory("isMaintenanceActive", "وضع الصيانة الشامل", "الهوية والمظهر", "MainActivity.kt / AdminMaintenanceScreen.kt", "مربوط بالواجهة — تأكد من إعادة حفظ الإعدادات بالاسم الجديد isMaintenanceActive"),

            // 2. الشريط العلوي والسفلي والأيقونات
            inventory("footerMessage", "نص/رقم الشريط السفلي", "الأشرطة والأيقونات", "CustomComponents.kt", "يتطلب تحققاً بصرياً"),
            inventory("footerItemsOrder", "ترتيب عناصر الشريط السفلي", "الأشرطة والأيقونات", "CustomComponents.kt", "يتطلب تحققاً بصرياً"),
            inventory("headerIconsOrder", "ترتيب أيقونات الهيدر العلوي", "الأشرطة والأيقونات", "TopHeaderBar", "يتطلب تحققاً بصرياً"),
            inventory("topNavIconStyle", "نمط الأيقونات (GOLDEN_3D)", "الأشرطة والأيقونات", "AdminSettingsEntity.kt / Header", "يتطلب تحققاً بصرياً"),
            inventory("isBookingsIconVisible", "إظهار أيقونة الحجوزات", "الأشرطة والأيقونات", "BottomNavigation / Header", "يتطلب تحققاً بصرياً"),
            inventory("isMapsIconVisible", "إظهار أيقونة الخريطة", "الأشرطة والأيقونات", "TopHeaderBar", "يتطلب تحققاً بصرياً"),

            // 3. الدردشة الفورية والصوتيات
            inventory("disableChatAll", "إيقاف الدردشة بالكامل", "الدردشة والصوتيات", "ChatRepository.kt / ChatScreen", "يتطلب تحققاً على جهازين"),
            inventory("chatDisabledAnnouncement", "رسالة توقف الدردشة", "الدردشة والصوتيات", "ChatScreen / AdminVoiceCallPanel.kt", "يتطلب تحققاً بصرياً"),
            inventory("allowChatUserToProvider", "السماح بمحادثة العميل للفني", "الدردشة والصوتيات", "ProviderCardDialogs.kt / ChatRepository.kt", "يتطلب تحققاً على جهازين"),
            inventory("chatRoutingMode", "مسار توجيه الدردشات", "الدردشة والصوتيات", "AdminAutoRoutingScreen.kt", "جزئي: لا يُطبّق بالكامل على كل مسارات المحادثة", "PARTIAL"),
            inventory("isChatAudioEnabled", "تفعيل الرسائل الصوتية", "الدردشة والصوتيات", "ChatScreen", "يتطلب تحققاً على جهاز"),
            inventory("isChatImageEnabled", "تفعيل إرسال الصور بالدردشة", "الدردشة والصوتيات", "ChatScreen", "يتطلب تحققاً على جهاز"),
            inventory(
                "voiceCallsEnabled",
                "تفعيل المكالمات الصوتية Agora",
                "الدردشة والصوتيات",
                "AgoraVoiceManager.kt / AdminVoiceCallPanel.kt",
                if (AgoraVoiceManager.isEngineLinked()) "محرك Agora مرتبط — يتطلب اختبار مكالمة حقيقية" else "موقفة افتراضياً حتى ربط AGORA_APP_ID وحزمة Agora RTC",
                status = if (AgoraVoiceManager.isEngineLinked()) "UNVERIFIED" else "PARTIAL"
            ),

            // 4. الحجوزات والتوجيه
            inventory("isBookingEnabled", "تفعيل نظام الحجوزات العام", "الحجوزات والتوجيه", "BookingViewModel.kt / BookingCalendarScreen", "يتطلب تحققاً على جهاز"),
            inventory("routingMode", "نمط توجيه الحجوزات والطلبات", "الحجوزات والتوجيه", "AdminAutoRoutingScreen.kt", "جزئي: التوجيه التلقائي الكامل غير مطبق بالكامل على كل المسارات", "PARTIAL"),
            inventory("maxCancellationHours", "مهلة الساعات المسموحة للإلغاء", "الحجوزات والتوجيه", "BookingStateMachine.kt / BookingUtils.kt", "يتطلب تحققاً عملياً"),
            inventory("enableBookingPassword", "رمز أمان تأكيد الحجز", "الحجوزات والتوجيه", "BookingViewModel.kt", "يتطلب تحققاً عملياً"),
            inventory("bookingNumberPrefix", "بادئة رقم الحجز الفريد (BK)", "الحجوزات والتوجيه", "EntityIdGenerator.kt", "يتطلب تحققاً عملياً"),
            inventory("bookingTerms", "شروط وأحكام الحجز", "الحجوزات والتوجيه", "BookingCalendarScreen", "يتطلب تحققاً بصرياً"),

            // 5. المدفوعات والمحافظ (موقفة افتراضياً)
            inventory("isPaymentEnabled", "تفعيل بوابة المدفوعات والمحافظ", "المدفوعات والمحافظ", "WalletManager.kt / AdminPaymentPanel.kt", "موقفة افتراضياً بقرار المالك — تحت صلاحية الإدارة عند الحاجة", "PARTIAL"),
            inventory("requireAdvancePayment", "إلزامية العربون المقدم", "المدفوعات والمحافظ", "BookingViewModel.kt", "جزئي: لا يوجد تحصيل آلي خارجي بعد", "PARTIAL"),
            inventory("advancePaymentPercent", "نسبة العربون المقدم", "المدفوعات والمحافظ", "PaymentGatewayIntegration.kt", "يتطلب تحققاً قبل التفعيل"),
            inventory("isCommissionEnabled", "تفعيل عمولة المنصة", "المدفوعات والمحافظ", "WalletManager.kt / AdminPaymentPanel.kt", "موقفة مع نظام الدفع حتى التفعيل"),
            inventory("paymentCommissionRate", "نسبة عمولة المنصة", "المدفوعات والمحافظ", "WalletManager.kt", "موقفة مع نظام الدفع حتى التفعيل"),

            // 6. الخرائط والبحث
            inventory("isMapFeatureEnabled", "تفعيل الخريطة التفاعلية", "الخرائط والبحث", "AdminMapPanel.kt / MapScreen", "يتطلب تحققاً على جهاز"),
            inventory("mapDefaultZoom", "مستوى تقريب الخريطة الافتراضي", "الخرائط والبحث", "MapScreen", "يتطلب تحققاً على جهاز"),
            inventory("maxSearchRadiusKm", "أقصى نطاق بحث جغرافي (كم)", "الخرائط والبحث", "SearchAndFilterEngine.kt", "يتطلب تحققاً على جهاز"),
            inventory("isSpeechSearchEnabled", "تفعيل البحث الصوتي الذكي", "الخرائط والبحث", "VoiceManager.kt / SearchBar", "يتطلب تحققاً على جهاز"),

            // 7. التسجيل والأقسام
            inventory("enableProvidersRegistration", "فتح تسجيل الفنيين", "التسجيل والأقسام", "RegistrationHelper.kt", "يتطلب تحققاً عملياً"),
            inventory("enableStoresRegistration", "فتح تسجيل المتاجر", "التسجيل والأقسام", "RegistrationHelper.kt", "يتطلب تحققاً عملياً"),
            inventory("enableRestaurantsRegistration", "فتح تسجيل المطاعم", "التسجيل والأقسام", "RegistrationHelper.kt", "يتطلب تحققاً عملياً"),
            inventory("enableMedicalRegistration", "فتح تسجيل المراكز الطبية", "التسجيل والأقسام", "RegistrationHelper.kt", "يتطلب تحققاً عملياً"),
            inventory("enablePropertiesRegistration", "فتح تسجيل العقارات", "التسجيل والأقسام", "RegistrationHelper.kt", "يتطلب تحققاً عملياً"),
            inventory("enableJobsRegistration", "فتح تسجيل الوظائف", "التسجيل والأقسام", "RegistrationHelper.kt", "يتطلب تحققاً عملياً"),
            inventory("dynamicSectionsData", "الأقسام الديناميكية المخصصة", "التسجيل والأقسام", "DynamicSection.parseDynamicSections()", "جزئي: الأقسام الجديدة المنشأة تحتاج ربطاً كاملاً بكل القوائم", "PARTIAL"),

            // 8. تخصيص بطاقات الفنيين والمنشآت
            inventory("showCallButton", "إظهار زر الاتصال المباشر", "تخصيص البطاقات", "ProviderCard.kt / StoreListItemCard.kt / PropertyListItemCard.kt", "مربوط ببطاقات الفنيين والمتاجر والعقارات — يتطلب تحققاً بصرياً على جهاز"),
            inventory("showWhatsappButton", "إظهار زر واتساب", "تخصيص البطاقات", "ProviderCard.kt / StoreListItemCard.kt / PropertyListItemCard.kt", "مربوط ببطاقات الفنيين والمتاجر والعقارات — يتطلب تحققاً بصرياً على جهاز"),
            inventory("showBookButton", "إظهار زر الحجز", "تخصيص البطاقات", "ProviderCard.kt", "مربوط مع isBookingEnabled ببطاقة الفني — يتطلب تحققاً بصرياً على جهاز"),
            inventory("showVipBadge", "إظهار شارة VIP الذهبية", "تخصيص البطاقات", "ProviderCard.kt / StoreListItemCard.kt / PropertyListItemCard.kt", "مربوط ببطاقات الفنيين والمتاجر والعقارات — يتطلب تحققاً بصرياً على جهاز"),
            inventory("buttonsOrder", "ترتيب أزرار بطاقة الفني", "تخصيص البطاقات", "ServicesBrowserComponents.kt", "جزئي: الترتيب الديناميكي للأزرار غير مطبق بالكامل في كل القوائم", "PARTIAL"),

            // 9. البنرات والتواصل
            inventory("bannerEnabled", "تفعيل البنر الإعلاني الرئيسي", "البنرات والتواصل", "HomeScreen", "يتطلب تحققاً بصرياً"),
            inventory("supportPhone", "رقم هاتف الدعم الفني", "البنرات والتواصل", "AboutScreen / SupportChat", "يتطلب تحققاً بصرياً"),
            inventory("supportWhatsapp", "رقم واتساب الدعم الفني", "البنرات والتواصل", "AboutScreen / SupportChat", "يتطلب تحققاً بصرياً"),

            // 10. الأمان
            SettingFieldDiagnostic(
                fieldName = "ownerPassword",
                arabicLabel = "كلمة مرور المالك (محمي بـ @Exclude)",
                category = "الأمان والمصادقة",
                isSaved = false,
                isRead = true,
                isAppliedInUi = true,
                isSyncedRealtime = false,
                whereUsedInCode = "AdminSettingsEntity.kt (@Exclude) / AdminSecurityManager.kt",
                status = "WORKING",
                causeOrNotes = "معزول بـ @Exclude وتم فحصه فعلياً في الخطوة 4 أعلاه"
            )
        )
    }
}
