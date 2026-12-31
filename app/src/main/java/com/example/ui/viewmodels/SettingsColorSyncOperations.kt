package com.example.ui.viewmodels

import android.content.Context
import com.example.data.ColorSchemeEntity
import com.example.data.ColorSyncStatus
import com.example.data.PersonalColors
import com.example.data.SyncLogEntity
import com.example.data.UserColorsEntity
import com.example.utils.ColorSyncManager
import com.example.utils.DateFormatter
import com.google.firebase.firestore.SetOptions
import java.util.UUID

internal fun SettingsThemeAndColorSyncDelegate.updateCloudColorSchemeImpl(
    context: Context,
    newScheme: ColorSchemeEntity
) {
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

internal fun SettingsThemeAndColorSyncDelegate.updatePersonalColorsImpl(
    context: Context,
    personal: PersonalColors
) {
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

internal fun SettingsThemeAndColorSyncDelegate.triggerManualSyncImpl(context: Context) {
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

internal fun SettingsThemeAndColorSyncDelegate.resolveConflictImpl(context: Context, useCloud: Boolean) {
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

internal fun getCurrentTimestampStringImpl(): String {
    return try {
        DateFormatter.formatIso(System.currentTimeMillis()) + "Z"
    } catch (_: Exception) {
        java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date())
    }
}

internal fun SettingsThemeAndColorSyncDelegate.addNewSyncLogImpl(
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
