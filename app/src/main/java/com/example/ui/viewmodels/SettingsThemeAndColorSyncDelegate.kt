package com.example.ui.viewmodels

import android.content.Context
import android.util.Log
import androidx.lifecycle.viewModelScope
import com.example.data.AdminSettingsEntity
import com.example.data.ColorPaletteEntity
import com.example.data.ColorSchemeEntity
import com.example.data.ColorSyncStatus
import com.example.data.PersonalColors
import com.example.data.SyncLogEntity
import com.example.data.UserColorsEntity
import com.example.utils.ColorSyncManager
import com.example.utils.DateFormatter
import com.example.utils.SecureHasher
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.launch
import java.util.UUID

internal class SettingsThemeAndColorSyncDelegate(private val vm: SettingsViewModel) {

    private var colorSchemeListener: ListenerRegistration? = null
    private var userColorsListener: ListenerRegistration? = null
    private var cardSettingsListener: ListenerRegistration? = null

    private fun currentAdminRole(): String =
        vm.getAdminViewModel?.invoke()?.adminRole?.value ?: vm.appState._adminRole.value

    private fun requireAdminPermission(label: String): Boolean {
        if (!com.example.utils.AdminSecurityManager.hasAdminPermission(currentAdminRole())) {
            vm.triggerNotification?.invoke("⛔ غير مصرح: $label متاح للإدارة العليا فقط")
            return false
        }
        return true
    }

    fun updateAppLanguage(lang: String) {
        if (!requireAdminPermission("تغيير لغة المنصة العامة")) return
        val updated = vm._settings.value.copy(appLanguage = lang)
        vm._settings.value = updated
        try {
            vm.db.collection("settings").document("main_settings").update("appLanguage", lang)
        } catch (e: Exception) {
            Log.e("SettingsViewModel", "Error: ", e)
        }
    }

    fun updateCardSettings(settings: SettingsViewModel.CardSettings) {
        if (!requireAdminPermission("تحديث إعدادات البطاقات")) return
        vm._cardSettings.value = settings
        try {
            vm.db.collection("settings").document("card_settings").set(settings)
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("SettingsThemeAndColorSyncDelegate", ignoredErr) }
    }

    fun loadCardSettings() {
        try {
            cardSettingsListener?.remove()
            cardSettingsListener = null
            val docRef = vm.db.collection("settings").document("card_settings")
            docRef.get(com.google.firebase.firestore.Source.CACHE).addOnSuccessListener { snapshot ->
                if (snapshot != null && snapshot.exists()) {
                    snapshot.toObject(SettingsViewModel.CardSettings::class.java)?.let {
                        vm._cardSettings.value = it
                    }
                }
            }
            val prefs = com.example.MyApplication.instance?.getSharedPreferences("yemen_service_prefs", Context.MODE_PRIVATE)
            val lastSyncMs = prefs?.getLong("card_settings_last_sync_ms", 0L) ?: 0L
            val ttlMs = 2L * 60L * 1000L
            if (lastSyncMs == 0L || (System.currentTimeMillis() - lastSyncMs) >= ttlMs) {
                docRef.get(com.google.firebase.firestore.Source.SERVER).addOnSuccessListener { snapshot ->
                    prefs?.edit()?.putLong("card_settings_last_sync_ms", System.currentTimeMillis())?.apply()
                    if (snapshot != null && snapshot.exists()) {
                        snapshot.toObject(SettingsViewModel.CardSettings::class.java)?.let {
                            vm._cardSettings.value = it
                        }
                    }
                }.addOnFailureListener { e ->
                    Log.w("SettingsViewModel", "Card settings TTL sync skipped: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e("SettingsViewModel", "Error loading card settings", e)
        }
    }

    fun updateTheme(themeId: String) {
        val cleanTheme = themeId.trim().ifBlank { "OLIVE_GOLD_LUXURY" }
        // 1. تحديث الحالة فورياً في الذاكرة لتطبيق الثيم محلياً ولحظياً على الشاشة لكل المستخدمين
        val updated = vm._settings.value.copy(activeThemeId = cleanTheme)
        vm._settings.value = updated

        // 2. حفظ تفضيل الثيم محلياً في SharedPreferences
        try {
            val ctx = com.example.MyApplication.instance
            ctx?.getSharedPreferences("app_theme_prefs", Context.MODE_PRIVATE)
                ?.edit()?.putString("active_theme_id", cleanTheme)?.apply()
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("SettingsThemeAndColorSyncDelegate", ignoredErr) }

        // 3. مزامنة الثيم سحابياً مباشرة بدون قراءة إضافية مكررة (توفير حصة Spark)
        if (com.example.utils.AdminSecurityManager.hasSupervisorPermission(currentAdminRole())) {
            vm.db.collection("settings").document("main_settings")
                .set(mapOf("activeThemeId" to cleanTheme, "updatedAt" to System.currentTimeMillis()), SetOptions.merge())
                .addOnSuccessListener {
                    vm.mainViewModel.triggerNotification("🎨 تم تغيير مظهر التطبيق ومزامنته سحابياً إلى $cleanTheme")
                }
                .addOnFailureListener { e ->
                    Log.w("SettingsViewModel", "Theme merge warning: ${e.message}")
                    vm.mainViewModel.triggerNotification("⚠️ تم تطبيق المظهر محلياً، تعذرت المزامنة السحابية: ${e.localizedMessage ?: "خطأ في الاتصال"}")
                }
        } else {
            vm.mainViewModel.triggerNotification("🎨 تم تطبيق المظهر بنجاح")
        }
    }

    fun saveCustomSettingsState(newSettings: AdminSettingsEntity) {
        if (!requireAdminPermission("حفظ إعدادات التطبيق")) return
        val stamped = newSettings.copy(ownerPassword = "")
        vm.runSafeFirestoreCallback(
            operation = { onSuccess, onFailure ->
                vm.db.collection("settings").document("main_settings").set(stamped, SetOptions.merge())
                    .addOnSuccessListener {
                        vm.db.collection("settings").document("main_settings")
                            .update("updatedAt", System.currentTimeMillis())
                        vm._settings.value = stamped
                        onSuccess()
                    }
                    .addOnFailureListener { e ->
                        onFailure(e)
                    }
            },
            onSuccess = { vm.mainViewModel.triggerNotification("✅ تم حفظ ومزامنة كافة إعدادات التطبيق والدفع سحابياً بنجاح!") },
            onError = { e -> vm.mainViewModel.triggerNotification("❌ تعذر حفظ الإعدادات سحابياً: ${e.localizedMessage ?: "خطأ في الاتصال أو الصلاحيات"}") },
            errorMessage = "فشل حفظ الإعدادات"
        )
    }

    fun updatePaymentEnabled(enabled: Boolean) {
        if (!requireAdminPermission("تفعيل أو تعطيل الدفع")) return
        val current = vm._settings.value
        val updated = current.copy(isPaymentEnabled = enabled)
        saveCustomSettingsState(updated)
    }

    fun updateBackdoorSettings(
        appName: String,
        welcomeMsg: String,
        footerMsg: String,
        themeId: String,
        supportPhone: String,
        supportEmail: String,
        supportWhatsapp: String,
        isMaintenance: Boolean,
        hiddenFooter: Boolean,
        botHidden: Boolean,
        botSize: Int,
        chatHidden: Boolean,
        chatSize: Int,
        radiusKm: Int,
        isSpeech: Boolean,
        isDataSaver: Boolean,
        imgQuality: Int,
        bookingTerms: String,
        bookingLabelName: String,
        bookingLabelPhone: String,
        bookingLabelArea: String,
        bookingLabelService: String,
        adminUsername: String,
        adminPassword: String,
        customPrimaryHex: String,
        customSecondaryHex: String,
        customBackgroundHex: String,
        customSurfaceHex: String
    ) {
        if (!requireAdminPermission("تحديث إعدادات الإدارة العليا")) return
        val updated = vm._settings.value.copy(
            appName = appName,
            welcomeMessage = welcomeMsg,
            footerMessage = footerMsg,
            activeThemeId = themeId,
            isMaintenanceActive = isMaintenance,
            hidePromoFooter = hiddenFooter,
            assistantHidden = botHidden,
            assistantSize = botSize,
            chatHidden = chatHidden,
            chatSize = chatSize,
            maxSearchRadiusKm = radiusKm,
            isSpeechSearchEnabled = isSpeech,
            supportPhone = supportPhone,
            supportEmail = supportEmail,
            supportWhatsapp = supportWhatsapp,
            bookingTerms = bookingTerms,
            bookingLabelName = bookingLabelName,
            bookingLabelPhone = bookingLabelPhone,
            bookingLabelArea = bookingLabelArea,
            bookingLabelService = bookingLabelService,
            adminUsername = adminUsername,
            ownerPassword = "",
            customPrimaryHex = customPrimaryHex,
            customSecondaryHex = customSecondaryHex,
            customBackgroundHex = customBackgroundHex,
            customSurfaceHex = customSurfaceHex
        )
        vm._settings.value = updated
        if (adminPassword.isNotBlank()) {
            com.example.utils.SafeLog.debug("SettingsViewModel", "Admin credentials remain managed by local secure PBKDF2 vault on Spark")
        }
        vm.db.collection("settings").document("main_settings").set(updated, SetOptions.merge())
            .addOnSuccessListener {
                vm.mainViewModel.triggerNotification("💾 تم حفظ ومزامنة إعدادات الإدارة العليا سحابياً بنجاح!")
            }
            .addOnFailureListener { e ->
                Log.e("SettingsViewModel", "Failed to sync backdoor settings", e)
                vm.mainViewModel.triggerNotification("⚠️ تم حفظ الإعدادات محلياً، وسيتم المزامنة سحابياً فور توفر الاتصال")
            }
    }

    fun updateAdminSettings(newSettings: AdminSettingsEntity) {
        if (!requireAdminPermission("تحديث إعدادات المنصة")) return
        val sanitized = newSettings.copy(ownerPassword = "")
        vm._settings.value = sanitized
        vm.db.collection("settings").document("main_settings").set(sanitized, SetOptions.merge())
            .addOnSuccessListener {
                vm.mainViewModel.triggerNotification("👑 تم تحديث ومزامنة إعدادات المنصة سحابياً بنجاح!")
            }
            .addOnFailureListener { e ->
                Log.e("SettingsViewModel", "Failed to sync admin settings", e)
                vm.mainViewModel.triggerNotification("⚠️ تم حفظ الإعدادات محلياً، تعذر المزامنة السحابية مؤقتاً")
            }
    }

    fun initColorSync(context: Context) {
        val localScheme = ColorSyncManager.getLocalColorScheme(context)
        vm._colorScheme.value = localScheme

        val localPersonal = ColorSyncManager.getLocalPersonalColors(context)
        vm._personalColors.value = localPersonal

        vm._colorSyncLogs.value = ColorSyncManager.getSyncLogs(context)

        vm._colorSyncStatus.value = ColorSyncStatus.SYNCED
        colorSchemeListener?.remove()
        colorSchemeListener = null

        val prefs = context.getSharedPreferences("yemen_service_prefs", Context.MODE_PRIVATE)
        val lastColorSyncMs = prefs.getLong("color_scheme_last_sync_ms", 0L)
        val colorTtlMs = 2L * 60L * 1000L
        val schemeRef = vm.db.collection("app_settings").document("color_scheme")

        if (lastColorSyncMs == 0L || (System.currentTimeMillis() - lastColorSyncMs) >= colorTtlMs) {
            vm._colorSyncStatus.value = ColorSyncStatus.SYNCING
            schemeRef.get(com.google.firebase.firestore.Source.SERVER)
                .addOnSuccessListener { snapshot ->
                    prefs.edit().putLong("color_scheme_last_sync_ms", System.currentTimeMillis()).apply()
                    if (snapshot != null && snapshot.exists()) {
                        try {
                            val cloudScheme = snapshot.toObject(ColorSchemeEntity::class.java)
                            if (cloudScheme != null) {
                                val currentLocal = vm._colorScheme.value
                                if (cloudScheme.version > currentLocal.version) {
                                    val isAdminUser = com.example.utils.AdminSecurityManager.hasAdminPermission(currentAdminRole())
                                    val cloudSerialized = ColorSyncManager.serializeColorScheme(cloudScheme)
                                    val localSerialized = ColorSyncManager.serializeColorScheme(currentLocal)
                                    if (cloudSerialized != localSerialized && isAdminUser && vm._pendingConflictScheme.value != null) {
                                        vm._pendingConflictScheme.value = cloudScheme
                                        vm._colorSyncStatus.value = ColorSyncStatus.CONFLICT
                                    } else {
                                        ColorSyncManager.saveLocalColorScheme(context, cloudScheme)
                                        vm._colorScheme.value = cloudScheme
                                        vm._pendingConflictScheme.value = null
                                        vm._colorSyncStatus.value = ColorSyncStatus.SYNCED
                                    }
                                } else if (cloudScheme.version < currentLocal.version) {
                                    if (com.example.utils.AdminSecurityManager.hasAdminPermission(currentAdminRole())) {
                                        schemeRef.set(currentLocal)
                                            .addOnSuccessListener { vm._colorSyncStatus.value = ColorSyncStatus.SYNCED }
                                    } else {
                                        ColorSyncManager.saveLocalColorScheme(context, cloudScheme)
                                        vm._colorScheme.value = cloudScheme
                                        vm._colorSyncStatus.value = ColorSyncStatus.SYNCED
                                    }
                                } else {
                                    val cloudSerialized = ColorSyncManager.serializeColorScheme(cloudScheme)
                                    val localSerialized = ColorSyncManager.serializeColorScheme(currentLocal)
                                    if (cloudSerialized != localSerialized) {
                                        ColorSyncManager.saveLocalColorScheme(context, cloudScheme)
                                        vm._colorScheme.value = cloudScheme
                                    }
                                    vm._colorSyncStatus.value = ColorSyncStatus.SYNCED
                                }
                            }
                        } catch (e: Exception) {
                            android.util.Log.w("ColorSyncDelegate", "Color scheme parse failed: ${e.message}")
                            vm._colorSyncStatus.value = ColorSyncStatus.NOT_SYNCED
                        }
                    } else {
                        vm._colorSyncStatus.value = ColorSyncStatus.SYNCED
                    }
                }
                .addOnFailureListener { error ->
                    android.util.Log.w("ColorSyncDelegate", "Color scheme TTL sync skipped: ${error.message}")
                    vm._colorSyncStatus.value = ColorSyncStatus.SYNCED
                }
        }

        vm.viewModelScope.launch {
            vm.mainViewModel.authViewModel._currentUserId.collect { userId ->
                if (userId != "guest" && userId.isNotEmpty() && !userId.startsWith("USR_GUEST_")) {
                    userColorsListener?.remove()
                    userColorsListener = null
                    val lastUserColorSync = prefs.getLong("user_colors_sync_ms_$userId", 0L)
                    if (lastUserColorSync == 0L || (System.currentTimeMillis() - lastUserColorSync) >= colorTtlMs) {
                        vm.db.collection("users").document(userId)
                            .get()
                            .addOnSuccessListener { snapshot ->
                                prefs.edit().putLong("user_colors_sync_ms_$userId", System.currentTimeMillis()).apply()
                                if (snapshot != null && snapshot.exists()) {
                                    try {
                                        val cloudPersonal = snapshot.toObject(UserColorsEntity::class.java)
                                        if (cloudPersonal != null) {
                                            val localPersonalColors = vm._personalColors.value
                                            if (cloudPersonal.colorsLastSynced != localPersonalColors.colorsLastSynced) {
                                                ColorSyncManager.saveLocalPersonalColors(context, cloudPersonal)
                                                vm._personalColors.value = cloudPersonal
                                            }
                                        }
                                    } catch (e: Exception) {
                                        android.util.Log.w("ColorSyncDelegate", "User colors parse failed: ${e.message}")
                                    }
                                }
                            }
                    }
                }
            }
        }
    }

    fun updateCloudColorScheme(context: Context, newScheme: ColorSchemeEntity) {
        if (!requireAdminPermission("تحديث مخطط الألوان السحابي")) return
        vm._colorSyncStatus.value = ColorSyncStatus.SYNCING
        val oldVer = vm._colorScheme.value.version
        vm.db.collection("app_settings").document("color_scheme").set(newScheme)
            .addOnSuccessListener {
                ColorSyncManager.saveLocalColorScheme(context, newScheme)
                context.getSharedPreferences("yemen_service_prefs", Context.MODE_PRIVATE)
                    .edit().putLong("color_scheme_last_sync_ms", System.currentTimeMillis()).apply()
                com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "color_themes")
                vm._colorScheme.value = newScheme
                vm._colorSyncStatus.value = ColorSyncStatus.SYNCED
                addNewSyncLog(
                    context,
                    "colors",
                    "success",
                    listOf("تحديث مظهر الألوان العام بنجاح وزيادة الإصدار إلى v${newScheme.version}"),
                    oldVer,
                    newScheme.version
                )
                vm.mainViewModel.triggerNotification("🎨 تم تحديث ومزامنة ألوان المظهر العام بنجاح!")
            }
            .addOnFailureListener { err ->
                vm._colorSyncStatus.value = ColorSyncStatus.NOT_SYNCED
                addNewSyncLog(
                    context,
                    "colors",
                    "failed",
                    listOf("فشل تحديث الألوان السحابية: ${err.localizedMessage}"),
                    oldVer,
                    newScheme.version
                )
                vm.mainViewModel.triggerNotification("❌ فشل تحديث المظهر السحابي")
            }
    }

    fun updatePersonalColors(context: Context, personal: PersonalColors) {
        val userId = vm.mainViewModel.authViewModel._currentUserId.value
        val nowStr = getCurrentTimestampString()
        val newPersonalEntity = UserColorsEntity(personalColors = personal, colorsLastSynced = nowStr)

        ColorSyncManager.saveLocalPersonalColors(context, newPersonalEntity)
        vm._personalColors.value = newPersonalEntity

        addNewSyncLog(
            context,
            "personal",
            "success",
            listOf("تخصيص ألوان المستخدم الشخصية محلياً: ${personal.favorite}"),
            0,
            0
        )

        if (userId != "guest" && userId.isNotEmpty()) {
            vm._colorSyncStatus.value = ColorSyncStatus.SYNCING
            vm.db.collection("users").document(userId).set(newPersonalEntity, SetOptions.merge())
                .addOnSuccessListener {
                    vm._colorSyncStatus.value = ColorSyncStatus.SYNCED
                    addNewSyncLog(
                        context,
                        "personal",
                        "success",
                        listOf("تم مزامنة ألوان المستخدم الشخصية بنجاح مع حسابه السحابي"),
                        0,
                        0
                    )
                }
                .addOnFailureListener { err ->
                    vm._colorSyncStatus.value = ColorSyncStatus.NOT_SYNCED
                    addNewSyncLog(
                        context,
                        "personal",
                        "failed",
                        listOf("فشل مزامنة ألوان المستخدم الشخصية: ${err.localizedMessage}"),
                        0,
                        0
                    )
                }
        }
    }

    fun triggerManualSync(context: Context) {
        vm._colorSyncStatus.value = ColorSyncStatus.SYNCING
        addNewSyncLog(context, "colors", "syncing", listOf("بدء المزامنة اليدوية الإجبارية للألوان"), vm._colorScheme.value.version, vm._colorScheme.value.version)

        vm.db.collection("app_settings").document("color_scheme").get()
            .addOnSuccessListener { doc ->
                if (doc != null && doc.exists()) {
                    val cloud = doc.toObject(ColorSchemeEntity::class.java)
                    if (cloud != null) {
                        val local = vm._colorScheme.value
                        if (cloud.version > local.version) {
                            vm._pendingConflictScheme.value = cloud
                            vm._colorSyncStatus.value = ColorSyncStatus.CONFLICT
                            addNewSyncLog(context, "colors", "conflict", listOf("توقف المزامنة بسبب وجود تعارض في الألوان في السحابة v${cloud.version}"), local.version, cloud.version)
                        } else if (cloud.version < local.version) {
                            if (com.example.utils.AdminSecurityManager.hasAdminPermission(currentAdminRole())) {
                                vm.db.collection("app_settings").document("color_scheme").set(local)
                                    .addOnSuccessListener {
                                        vm._colorSyncStatus.value = ColorSyncStatus.SYNCED
                                        addNewSyncLog(context, "colors", "success", listOf("نجاح مزامنة الألوان التصاعدية يدوياً v${local.version}"), cloud.version, local.version)
                                        vm.mainViewModel.triggerNotification("✅ تم رفع وتحديث ألوان الدليل بنجاح!")
                                    }
                            } else {
                                ColorSyncManager.saveLocalColorScheme(context, cloud)
                                vm._colorScheme.value = cloud
                                vm._colorSyncStatus.value = ColorSyncStatus.SYNCED
                                vm.mainViewModel.triggerNotification("✅ تم تحديث الألوان من السحابة بنجاح!")
                            }
                        } else {
                            ColorSyncManager.saveLocalColorScheme(context, cloud)
                            vm._colorScheme.value = cloud
                            vm._colorSyncStatus.value = ColorSyncStatus.SYNCED
                            addNewSyncLog(context, "colors", "success", listOf("ألوان الدليل متزامنة تماماً ومتطابقة مع السحابة"), local.version, cloud.version)
                            vm.mainViewModel.triggerNotification("✅ ألوان التطبيق متزامنة بالكامل!")
                        }
                    }
                } else {
                    val defaultScheme = ColorSchemeEntity(version = 1, lastUpdated = getCurrentTimestampString())
                    if (com.example.utils.AdminSecurityManager.hasAdminPermission(currentAdminRole())) {
                        vm.db.collection("app_settings").document("color_scheme").set(defaultScheme)
                            .addOnSuccessListener {
                                vm._colorSyncStatus.value = ColorSyncStatus.SYNCED
                                vm._colorScheme.value = defaultScheme
                                ColorSyncManager.saveLocalColorScheme(context, defaultScheme)
                                addNewSyncLog(context, "colors", "success", listOf("تهيئة أولية ناجحة أثناء المزامنة اليدوية"), 0, 1)
                                vm.mainViewModel.triggerNotification("✅ تم تهيئة ألوان السحابة بنجاح!")
                            }
                    } else {
                        vm._colorSyncStatus.value = ColorSyncStatus.SYNCED
                    }
                }
            }
            .addOnFailureListener { err ->
                vm._colorSyncStatus.value = ColorSyncStatus.NOT_SYNCED
                addNewSyncLog(context, "colors", "failed", listOf("فشل المزامنة اليدوية: ${err.localizedMessage}"), vm._colorScheme.value.version, vm._colorScheme.value.version)
                vm.mainViewModel.triggerNotification("❌ فشل الاتصال بالخادم لمزامنة الألوان")
            }
    }

    fun resolveConflict(context: Context, useCloud: Boolean) {
        val pending = vm._pendingConflictScheme.value ?: return
        val local = vm._colorScheme.value

        if (useCloud) {
            ColorSyncManager.saveLocalColorScheme(context, pending)
            vm._colorScheme.value = pending
            vm._colorSyncStatus.value = ColorSyncStatus.SYNCED
            addNewSyncLog(
                context,
                "colors",
                "success",
                listOf("تم حل التعارض: تم اختيار واعتماد النسخة السحابية v${pending.version}"),
                local.version,
                pending.version
            )
            vm._pendingConflictScheme.value = null
            vm.mainViewModel.triggerNotification("✅ تم اعتماد وتطبيق ألوان السحابة بنجاح!")
        } else {
            val updatedLocal = local.copy(version = pending.version + 1, lastUpdated = getCurrentTimestampString())
            if (!requireAdminPermission("فرض الألوان المحلية على السحابة")) {
                ColorSyncManager.saveLocalColorScheme(context, updatedLocal)
                vm._colorScheme.value = updatedLocal
                vm._pendingConflictScheme.value = null
                vm._colorSyncStatus.value = ColorSyncStatus.SYNCED
                return
            }
            vm._colorSyncStatus.value = ColorSyncStatus.SYNCING

            vm.db.collection("app_settings").document("color_scheme").set(updatedLocal)
                .addOnSuccessListener {
                    ColorSyncManager.saveLocalColorScheme(context, updatedLocal)
                    vm._colorScheme.value = updatedLocal
                    vm._colorSyncStatus.value = ColorSyncStatus.SYNCED
                    addNewSyncLog(
                        context,
                        "colors",
                        "success",
                        listOf("تم حل التعارض: تم فرض النسخة المحلية وتحديث السحابة للإصدار v${updatedLocal.version}"),
                        local.version,
                        updatedLocal.version
                    )
                    vm._pendingConflictScheme.value = null
                    vm.mainViewModel.triggerNotification("✅ تم فرض ألوانك المحلية وتحديث السحابة بنجاح!")
                }
                .addOnFailureListener { err ->
                    vm._colorSyncStatus.value = ColorSyncStatus.NOT_SYNCED
                    addNewSyncLog(
                        context,
                        "colors",
                        "failed",
                        listOf("فشل فرض النسخة المحلية في حل التعارض: ${err.localizedMessage}"),
                        local.version,
                        updatedLocal.version
                    )
                    vm.mainViewModel.triggerNotification("❌ تعذر رفع نسختك المحلية لحل التعارض")
                }
        }
    }

    fun getCurrentTimestampString(): String {
        return try {
            DateFormatter.formatIso(System.currentTimeMillis()) + "Z"
        } catch (_: Exception) {
            "2026-08-06T15:00:00Z"
        }
    }

    fun addNewSyncLog(
        context: Context,
        type: String,
        status: String,
        changes: List<String>,
        versionFrom: Int,
        versionTo: Int
    ) {
        val newLog = SyncLogEntity(
            syncId = "sync_${UUID.randomUUID().toString().take(6)}",
            timestamp = getCurrentTimestampString(),
            type = type,
            status = status,
            changes = changes,
            versionFrom = versionFrom,
            versionTo = versionTo
        )
        ColorSyncManager.saveSyncLog(context, newLog)
        vm._colorSyncLogs.value = ColorSyncManager.getSyncLogs(context)
    }

    fun saveCustomPermissionsMatrixToFirestore(permissions: List<String>, role: String = "ADMIN") {
        if (!requireAdminPermission("تعديل مصفوفة الصلاحيات")) return
        val cleanRole = role.trim().uppercase().ifBlank { "ADMIN" }
        val isOwnerRole = cleanRole in setOf("OWNER", "SUPER_ADMIN", "MAIN_ADMIN")
        val totalRegistryCount = com.example.data.models.AdminPermissionsRegistry.allPermissions.size
        val effectivePerms = if (isOwnerRole) listOf("ALL") else permissions.distinct()
        if (isOwnerRole) {
            if (currentAdminRole().uppercase() in setOf("OWNER", "SUPER_ADMIN", "MAIN_ADMIN")) {
                vm.getAdminViewModel?.invoke()?._supervisorPermissions?.value = listOf("ALL")
            }
            vm.mainViewModel.triggerNotification("👑 صلاحيات المالك محفوظة ومحصّنة بالكامل ($totalRegistryCount / $totalRegistryCount) ولا يمكن تقليصها.")
            return
        }
        try {
            val appCtx = com.example.MyApplication.instance
            val prefs = appCtx?.getSharedPreferences("admin_rbac_cache", Context.MODE_PRIVATE)
            prefs?.edit()
                ?.putStringSet("role_perms_$cleanRole", effectivePerms.toSet())
                ?.putBoolean("role_configured_$cleanRole", true)
                ?.apply()
            com.example.ui.screens.admin.permissions.AdminPermissionsViewModel
                .updateCachedRoleOverride(cleanRole, effectivePerms.toSet())
            if (currentAdminRole().equals(cleanRole, ignoreCase = true)) {
                vm.getAdminViewModel?.invoke()?._supervisorPermissions?.value = effectivePerms
            }
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("SettingsThemeAndColorSyncDelegate", ignoredErr) }
        val payload = mapOf(
            "roles" to mapOf(
                cleanRole to mapOf(
                    "activePermissions" to effectivePerms,
                    "totalCount" to effectivePerms.size,
                    "updatedAt" to System.currentTimeMillis()
                )
            ),
            "lastUpdatedRole" to cleanRole,
            "activePermissions" to effectivePerms,
            "totalCount" to effectivePerms.size,
            "updatedAt" to System.currentTimeMillis()
        )
        vm.db.collection("settings").document("admin_permissions_matrix")
            .set(payload, SetOptions.merge())
            .addOnSuccessListener {
                vm.mainViewModel.triggerNotification("💾 تم حفظ وتحديث مصفوفة الصلاحيات للدور $cleanRole (${effectivePerms.size} / $totalRegistryCount) في قاعدة بيانات Firestore بنجاح!")
            }
            .addOnFailureListener {
                vm.mainViewModel.triggerNotification("❌ تعذر حفظ مصفوفة الصلاحيات في Firestore: ${it.localizedMessage}")
            }
    }

    fun addColorPalette(name: String, primaryHex: String, secondaryHex: String, backgroundHex: String = "#0A0F0D", surfaceHex: String = "#121D18") {
        if (!requireAdminPermission("إضافة ثيم ألوان")) return
        val nextId = "palette_" + UUID.randomUUID().toString().take(6)
        val newPal = ColorPaletteEntity(nextId, name, primaryHex, secondaryHex, backgroundHex, surfaceHex)
        vm.db.collection("color_themes").document(nextId).set(newPal)
            .addOnSuccessListener {
                vm.mainViewModel.triggerNotification("🎨 تم إضافة اللون $name بنجاح")
            }
            .addOnFailureListener { err ->
                vm.mainViewModel.triggerNotification("❌ تعذر إضافة اللون $name: ${err.localizedMessage ?: "خطأ في الاتصال"}")
            }
    }

    fun updateColorPalette(id: String, name: String, primaryHex: String, secondaryHex: String, backgroundHex: String = "#0A0F0D", surfaceHex: String = "#121D18") {
        if (!requireAdminPermission("تعديل ثيم الألوان")) return
        val updatedPal = ColorPaletteEntity(id, name, primaryHex, secondaryHex, backgroundHex, surfaceHex)
        vm.db.collection("color_themes").document(id).set(updatedPal)
            .addOnSuccessListener {
                vm.mainViewModel.triggerNotification("✏️ تم تعديل اللون $name بنجاح")
            }
            .addOnFailureListener { err ->
                vm.mainViewModel.triggerNotification("❌ تعذر تعديل اللون $name: ${err.localizedMessage ?: "خطأ في الاتصال"}")
            }
    }

    fun deleteColorPalette(id: String) {
        if (!requireAdminPermission("حذف ثيم الألوان")) return
        vm.db.collection("color_themes").document(id).delete()
            .addOnSuccessListener {
                vm.mainViewModel.triggerNotification("🗑️ تم حذف اللون بنجاح")
            }
            .addOnFailureListener { err ->
                vm.mainViewModel.triggerNotification("❌ تعذر حذف اللون: ${err.localizedMessage ?: "خطأ في الاتصال"}")
            }
    }

    fun cleanup() {
        cardSettingsListener?.remove()
        colorSchemeListener?.remove()
        userColorsListener?.remove()
    }
}
