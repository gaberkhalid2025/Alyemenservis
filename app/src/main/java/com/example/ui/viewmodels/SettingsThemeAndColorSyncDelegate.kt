package com.example.ui.viewmodels

import android.content.Context
import androidx.lifecycle.viewModelScope
import com.example.data.AdminSettingsEntity
import com.example.data.ColorPaletteEntity
import com.example.data.ColorSchemeEntity
import com.example.data.ColorSyncStatus
import com.example.data.PersonalColors
import com.example.data.UserColorsEntity
import com.example.utils.ColorSyncManager
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.launch
import java.util.UUID

internal class SettingsThemeAndColorSyncDelegate(internal val vm: SettingsViewModel) {

    private var colorSchemeListener: ListenerRegistration? = null
    private var userColorsListener: ListenerRegistration? = null
    private var cardSettingsListener: ListenerRegistration? = null

    internal fun currentAdminRole(): String =
        vm.getAdminViewModel?.invoke()?.adminRole?.value ?: vm.appState._adminRole.value

    internal fun requireAdminPermission(label: String): Boolean {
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
            com.example.utils.SafeLog.error("SettingsViewModel", "Error: ", e)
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
                    com.example.utils.SafeLog.warn("SettingsViewModel", "Card settings TTL sync skipped: ${e.message}")
                }
            }
        } catch (e: Exception) {
            com.example.utils.SafeLog.error("SettingsViewModel", "Error loading card settings", e)
        }
    }

    fun updateTheme(themeId: String) {
        val cleanTheme = themeId.trim().ifBlank { "OLIVE_GOLD_LUXURY" }
        // 1. تحديث الحالة فورياً في الذاكرة لتطبيق الثيم محلياً ولحظياً على الشاشة لكل المستخدمين
        val updated = vm._settings.value.copy(activeThemeId = cleanTheme)
        vm._settings.value = updated

        // 2. حفظ تفضيل الثيم محلياً في SharedPreferences
        com.example.utils.ThemeStartupCache.save(com.example.MyApplication.instance, updated)

        // 3. مزامنة الثيم سحابياً مباشرة بدون قراءة إضافية مكررة (توفير حصة Spark)
        if (com.example.utils.AdminSecurityManager.hasSupervisorPermission(currentAdminRole())) {
            vm.db.collection("settings").document("main_settings")
                .set(mapOf("activeThemeId" to cleanTheme, "updatedAt" to System.currentTimeMillis()), SetOptions.merge())
                .addOnSuccessListener {
                    vm.mainViewModel.triggerNotification("🎨 تم تغيير مظهر التطبيق ومزامنته سحابياً إلى $cleanTheme")
                }
                .addOnFailureListener { e ->
                    com.example.utils.SafeLog.warn("SettingsViewModel", "Theme merge warning: ${e.message}")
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
                        com.example.utils.ThemeStartupCache.save(com.example.MyApplication.instance, stamped)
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
        com.example.utils.ThemeStartupCache.save(com.example.MyApplication.instance, updated)
        if (adminPassword.isNotBlank()) {
            com.example.utils.SafeLog.debug("SettingsViewModel", "Admin credentials remain managed by local secure PBKDF2 vault on Spark")
        }
        vm.db.collection("settings").document("main_settings").set(updated, SetOptions.merge())
            .addOnSuccessListener {
                vm.mainViewModel.triggerNotification("💾 تم حفظ ومزامنة إعدادات الإدارة العليا سحابياً بنجاح!")
            }
            .addOnFailureListener { e ->
                com.example.utils.SafeLog.error("SettingsViewModel", "Failed to sync backdoor settings", e)
                vm.mainViewModel.triggerNotification("⚠️ تم حفظ الإعدادات محلياً، وسيتم المزامنة سحابياً فور توفر الاتصال")
            }
    }

    fun updateAdminSettings(newSettings: AdminSettingsEntity) {
        if (!requireAdminPermission("تحديث إعدادات المنصة")) return
        val sanitized = newSettings.copy(ownerPassword = "")
        vm._settings.value = sanitized
        com.example.utils.ThemeStartupCache.save(com.example.MyApplication.instance, sanitized)
        vm.db.collection("settings").document("main_settings").set(sanitized, SetOptions.merge())
            .addOnSuccessListener {
                vm.mainViewModel.triggerNotification("👑 تم تحديث ومزامنة إعدادات المنصة سحابياً بنجاح!")
            }
            .addOnFailureListener { e ->
                com.example.utils.SafeLog.error("SettingsViewModel", "Failed to sync admin settings", e)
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
                            com.example.utils.SafeLog.warn("ColorSyncDelegate", "Color scheme parse failed: ${e.message}")
                            vm._colorSyncStatus.value = ColorSyncStatus.NOT_SYNCED
                        }
                    } else {
                        vm._colorSyncStatus.value = ColorSyncStatus.SYNCED
                    }
                }
                .addOnFailureListener { error ->
                    com.example.utils.SafeLog.warn("ColorSyncDelegate", "Color scheme TTL sync skipped: ${error.message}")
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
                                        com.example.utils.SafeLog.warn("ColorSyncDelegate", "User colors parse failed: ${e.message}")
                                    }
                                }
                            }
                    }
                }
            }
        }
    }

    fun updateCloudColorScheme(context: Context, newScheme: ColorSchemeEntity) =
        updateCloudColorSchemeImpl(context, newScheme)

    fun updatePersonalColors(context: Context, personal: PersonalColors) =
        updatePersonalColorsImpl(context, personal)

    fun triggerManualSync(context: Context) = triggerManualSyncImpl(context)

    fun resolveConflict(context: Context, useCloud: Boolean) = resolveConflictImpl(context, useCloud)

    fun getCurrentTimestampString(): String = getCurrentTimestampStringImpl()

    fun addNewSyncLog(
        context: Context,
        type: String,
        status: String,
        changes: List<String>,
        versionFrom: Int,
        versionTo: Int
    ) = addNewSyncLogImpl(context, type, status, changes, versionFrom, versionTo)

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
