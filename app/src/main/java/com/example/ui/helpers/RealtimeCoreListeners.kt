package com.example.ui.helpers

import com.example.data.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

internal fun parseCategorySnapshot(doc: DocumentSnapshot): CategoryEntity? = try {
    val obj = doc.toObject(CategoryEntity::class.java)
    if (obj != null && obj.id.isEmpty()) obj.copy(id = doc.id) else obj
} catch (e: Exception) {
    com.example.utils.SafeLog.warn("RealtimeCore", "Category parse error: ${e.message}")
    null
}

internal fun parseCitySnapshot(doc: DocumentSnapshot): CityEntity? = try {
    doc.toObject(CityEntity::class.java)?.let {
        if (it.id.isBlank()) it.copy(id = doc.id) else it
    }
} catch (e: Exception) {
    com.example.utils.SafeLog.warn("RealtimeCore", "City parse error: ${e.message}")
    null
}

internal fun parseProviderSnapshot(doc: DocumentSnapshot): ProviderEntity? = try {
    doc.toObject(ProviderEntity::class.java)?.let { obj ->
        val subStatus = doc.getString("subscriptionStatus") ?: obj.subscriptionStatus
        val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
        val isBlk = doc.getBoolean("isBlocked") == true || doc.getBoolean("blocked") == true
        val isAvail = doc.getBoolean("isAvailable") ?: doc.getBoolean("available") ?: obj.isAvailable
        val vip = doc.getBoolean("isVip") == true || doc.getBoolean("vip") == true || obj.isVip
        val ver = doc.getBoolean("isVerified") ?: doc.getBoolean("verified") ?: obj.isVerified
        val rec = doc.getBoolean("isRecommended") ?: doc.getBoolean("recommended") ?: obj.isRecommended
        val approved = doc.getBoolean("isApproved")
            ?: doc.getBoolean("approved")
            ?: (subStatus.equals("APPROVED", ignoreCase = true) ||
                subStatus.equals("ACTIVE", ignoreCase = true) ||
                obj.isApproved)
        obj.copy(
            id = doc.id,
            subscriptionStatus = subStatus,
            isDeleted = isDel,
            isBlocked = isBlk,
            isAvailable = isAvail,
            isVip = vip,
            isVerified = ver,
            isRecommended = rec,
            isApproved = approved,
            updatedAt = doc.getLong("updatedAt") ?: obj.updatedAt
        )
    }
} catch (e: Exception) {
    com.example.utils.SafeLog.warn("RealtimeCore", "Provider parse fallback for ${doc.id}: ${e.message}")
    try {
        val subStatus = doc.getString("subscriptionStatus") ?: "APPROVED"
        val approved = doc.getBoolean("isApproved")
            ?: doc.getBoolean("approved")
            ?: (subStatus.equals("APPROVED", ignoreCase = true) || subStatus.equals("ACTIVE", ignoreCase = true))
        ProviderEntity(
            id = doc.id,
            name = doc.getString("name") ?: "",
            phone = doc.getString("phone") ?: "",
            categoryId = doc.getString("categoryId") ?: "",
            area = doc.getString("area") ?: doc.getString("localArea") ?: "",
            isVip = doc.getBoolean("isVip") ?: doc.getBoolean("vip") ?: false,
            subscriptionStatus = subStatus,
            isAvailable = doc.getBoolean("isAvailable") ?: doc.getBoolean("available") ?: true,
            cityId = doc.getString("cityId") ?: "",
            localNeighborhood = doc.getString("localNeighborhood") ?: "",
            rating = (doc.getDouble("rating") ?: doc.getLong("rating")?.toDouble() ?: 5.0).toFloat(),
            points = (doc.getLong("points") ?: 0L).toInt(),
            isVerified = doc.getBoolean("isVerified") ?: doc.getBoolean("verified") ?: true,
            isRecommended = doc.getBoolean("isRecommended") ?: doc.getBoolean("recommended") ?: true,
            numReviews = (doc.getLong("numReviews") ?: 0L).toInt(),
            coverImage = doc.getString("coverImage") ?: "",
            profileImage = doc.getString("profileImage") ?: "",
            previewPrice = doc.getDouble("previewPrice") ?: 1500.0,
            latitude = doc.getDouble("latitude") ?: doc.getString("latitude")?.toDoubleOrNull() ?: 15.3694,
            longitude = doc.getDouble("longitude") ?: doc.getString("longitude")?.toDoubleOrNull() ?: 44.1910,
            customCategoryName = doc.getString("customCategoryName") ?: "",
            profession = doc.getString("profession") ?: "",
            specialization = doc.getString("specialization") ?: "",
            isBlocked = doc.getBoolean("isBlocked") ?: doc.getBoolean("blocked") ?: false,
            isChatDisabled = doc.getBoolean("isChatDisabled") ?: doc.getBoolean("chatDisabled") ?: false,
            isDeleted = doc.getBoolean("isDeleted") ?: doc.getBoolean("deleted") ?: false,
            providerType = doc.getString("providerType") ?: "",
            updatedAt = doc.getLong("updatedAt") ?: 0L,
            isApproved = approved
        )
    } catch (ex: Exception) {
        com.example.utils.SafeLog.warn("RealtimeCore", "Provider fallback parse failed for ${doc.id}: ${ex.message}")
        null
    }
}

internal fun applyProvidersPartitioned(appState: AppState, allProviders: List<ProviderEntity>) {
    appState._providers.value = allProviders.filter {
        !it.isDeleted &&
            !it.isBlocked &&
            (it.subscriptionStatus == "APPROVED" || it.subscriptionStatus == "ACTIVE" || it.subscriptionStatus.isBlank())
    }
    appState._deletedProviders.value = allProviders.filter { it.isDeleted }
}

internal fun RealtimeSyncHelper.registerCoreRealtimeListeners(
    db: FirebaseFirestore,
    appState: AppState
) {
    val ctx = com.example.MyApplication.instance
    val cache = ctx?.let { LocalAppCacheManager.getShared(it) }

    // Hydrate cached catalogs immediately with 0 Firestore reads before background delta sync runs
    if (cache != null) {
        val cachedCats = cache.readTypedCache("categories", CategoryEntity::class.java)
        if (cachedCats.isNotEmpty() && appState._categories.value.isEmpty()) {
            appState._categories.value = cachedCats
                .distinctBy { it.id }
                .sortedWith(compareByDescending<CategoryEntity> { it.isPinned }.thenBy { it.order })
        }
        val cachedCities = cache.readTypedCache("cities", CityEntity::class.java)
        if (cachedCities.isNotEmpty() && appState._cities.value.isEmpty()) {
            appState._cities.value = cachedCities
        }
        val cachedProviders = cache.readTypedCache("providers", ProviderEntity::class.java)
        if (cachedProviders.isNotEmpty() && appState._providers.value.isEmpty()) {
            applyProvidersPartitioned(appState, cachedProviders)
            appState._isProvidersLoading.value = false
        }
        val cachedThemes = cache.readTypedCache("color_themes", ColorPaletteEntity::class.java)
        if (cachedThemes.isNotEmpty() && appState._colorPalettes.value.isEmpty()) {
            appState._colorPalettes.value = cachedThemes
        }
    }

    // 1. Settings (Document main_settings)
    registerDocListener(db.collection("settings").document("main_settings")) { snapshot, error ->
        if (error != null) {
            com.example.utils.SafeLog.warn("RealtimeCore", "Settings listener error: ${error.message}")
            return@registerDocListener
        }
        if (snapshot != null && snapshot.exists()) {
            try {
                // Security migration: Cleanup legacy adminPassword from Firestore ONLY for signed-in staff/admin
                val fbUser = FirebaseAuth.getInstance().currentUser
                if (fbUser != null && !fbUser.isAnonymous && snapshot.contains("adminPassword")) {
                    val emailLower = fbUser.email.orEmpty().trim().lowercase(java.util.Locale.ROOT)
                    val isKnownStaffEmail = fbUser.isEmailVerified && (
                        emailLower == com.example.utils.AdminSecurityManager.OWNER_EMAIL.lowercase(java.util.Locale.ROOT) ||
                            emailLower == com.example.utils.AdminSecurityManager.ADMIN_EMAIL.lowercase(java.util.Locale.ROOT)
                        )
                    val tokenTask = fbUser.getIdToken(false)
                    val claimRole = if (tokenTask.isSuccessful) {
                        com.example.utils.AdminSecurityManager.resolveRoleFromFirebaseClaims(tokenTask.result?.claims)
                    } else null
                    if (isKnownStaffEmail || (claimRole != null && com.example.utils.AdminSecurityManager.isStaffRole(claimRole))) {
                        snapshot.reference.update("adminPassword", FieldValue.delete())
                            .addOnFailureListener { e ->
                                com.example.utils.SafeLog.warn("RealtimeSyncHelper", "Skipped adminPassword cleanup: ${e.message}")
                            }
                    }
                }
                snapshot.toObject(AdminSettingsEntity::class.java)?.let {
                    val merged = applyLegacySettingsAliases(snapshot, it)
                    val cleanSettings = merged.copy(ownerPassword = "")
                    appState._settings.value = cleanSettings
                    appState._maxKmRadius.value = cleanSettings.maxSearchRadiusKm
                    appState._hasLoadedRemoteSettings.value = true
                    com.example.utils.ThemeStartupCache.save(com.example.MyApplication.instance, cleanSettings)
                }
            } catch (e: Exception) {
                com.example.utils.SafeLog.warn("RealtimeCore", "Settings parse error: ${e.message}")
            }
        } else {
            appState._settings.value = AdminSettingsEntity()
        }
    }

    // 1.1 Navigation Settings (Cache-first + 5-minute TTL fetch to reduce redundant reads)
    val navDocRef = db.collection("settings").document("navigation_settings")
    fun applyNavSettings(snapshot: DocumentSnapshot?) {
        if (snapshot != null && snapshot.exists()) {
            try {
                val url = snapshot.getString("valhallaTilesDownloadUrl")
                if (!url.isNullOrBlank()) {
                    val appCtx = com.example.MyApplication.instance
                    if (appCtx != null) {
                        AppPreferenceHelper().setValhallaTilesUrl(appCtx, url)
                    }
                }
                val cdnUrl = snapshot.getString("productsCdnUrl")
                if (!cdnUrl.isNullOrBlank()) {
                    cache?.saveRawStringCache("products_cdn_url", cdnUrl.trim(), 0L, 0L)
                }
            } catch (e: Exception) {
                com.example.utils.SafeLog.warn("RealtimeSyncHelper", "navigation_settings sync warning: ${e.message}")
            }
        }
    }
    navDocRef.get(com.google.firebase.firestore.Source.CACHE).addOnSuccessListener { applyNavSettings(it) }
    val navPrefs = ctx?.getSharedPreferences("yemen_service_prefs", android.content.Context.MODE_PRIVATE)
    val lastNavSync = navPrefs?.getLong("nav_settings_last_sync_ms", 0L) ?: 0L
    if (lastNavSync == 0L || (System.currentTimeMillis() - lastNavSync) >= 5L * 60L * 1000L) {
        navDocRef.get(com.google.firebase.firestore.Source.SERVER).addOnSuccessListener { snap ->
            navPrefs?.edit()?.putLong("nav_settings_last_sync_ms", System.currentTimeMillis())?.apply()
            applyNavSettings(snap)
        }.addOnFailureListener { e ->
            com.example.utils.SafeLog.warn("RealtimeSyncHelper", "navigation_settings TTL fetch skipped: ${e.message}")
        }
    }
}

private fun applyLegacySettingsAliases(
    snapshot: DocumentSnapshot,
    base: AdminSettingsEntity
): AdminSettingsEntity {
    fun resolveFlag(canonicalKey: String, currentValue: Boolean, vararg legacyKeys: String): Boolean {
        if (snapshot.contains(canonicalKey)) return currentValue
        for (k in legacyKeys) {
            val v = runCatching { snapshot.getBoolean(k) }.getOrNull()
            if (v != null) return v
        }
        return currentValue
    }
    return base.copy(
        isMaintenanceActive = resolveFlag("isMaintenanceActive", base.isMaintenanceActive, "maintenanceActive", "maintenanceMode", "maintenance"),
        isSpeechSearchEnabled = resolveFlag("isSpeechSearchEnabled", base.isSpeechSearchEnabled, "speechSearchEnabled"),
        isNotificationsEnabled = resolveFlag("isNotificationsEnabled", base.isNotificationsEnabled, "notificationsEnabled"),
        isMapFeatureEnabled = resolveFlag("isMapFeatureEnabled", base.isMapFeatureEnabled, "mapFeatureEnabled"),
        isAssistantEnabled = resolveFlag("isAssistantEnabled", base.isAssistantEnabled, "assistantEnabled"),
        isAssistantIconVisible = resolveFlag("isAssistantIconVisible", base.isAssistantIconVisible, "assistantIconVisible"),
        isPaymentEnabled = resolveFlag("isPaymentEnabled", base.isPaymentEnabled, "paymentEnabled"),
        isBookingPaymentRequired = resolveFlag("isBookingPaymentRequired", base.isBookingPaymentRequired, "bookingPaymentRequired"),
        isCommissionEnabled = resolveFlag("isCommissionEnabled", base.isCommissionEnabled, "commissionEnabled"),
        isStoresEnabled = resolveFlag("isStoresEnabled", base.isStoresEnabled, "storesEnabled"),
        isPropertiesEnabled = resolveFlag("isPropertiesEnabled", base.isPropertiesEnabled, "propertiesEnabled"),
        isUserPasswordRequired = resolveFlag("isUserPasswordRequired", base.isUserPasswordRequired, "userPasswordRequired"),
        isBookingsIconVisible = resolveFlag("isBookingsIconVisible", base.isBookingsIconVisible, "bookingsIconVisible"),
        isMapsIconVisible = resolveFlag("isMapsIconVisible", base.isMapsIconVisible, "mapsIconVisible"),
        isChatTextEnabled = resolveFlag("isChatTextEnabled", base.isChatTextEnabled, "chatTextEnabled"),
        isChatAudioEnabled = resolveFlag("isChatAudioEnabled", base.isChatAudioEnabled, "chatAudioEnabled"),
        isChatImageEnabled = resolveFlag("isChatImageEnabled", base.isChatImageEnabled, "chatImageEnabled"),
        isChatVideoEnabled = resolveFlag("isChatVideoEnabled", base.isChatVideoEnabled, "chatVideoEnabled"),
        isChatCallEnabled = resolveFlag("isChatCallEnabled", base.isChatCallEnabled, "chatCallEnabled"),
        isBookingEnabled = resolveFlag("isBookingEnabled", base.isBookingEnabled, "bookingEnabled"),
        isEcoMapDefault = resolveFlag("isEcoMapDefault", base.isEcoMapDefault, "ecoMapDefault")
    )
}
