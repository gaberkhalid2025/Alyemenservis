package com.example.ui

import android.content.Context
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.data.models.*
import com.example.utils.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

fun MainViewModel.applyFilters() {
    homeViewModel.applyFilters()
}

fun MainViewModel.setActiveBrowserTab(tabName: String) {
    homeViewModel.setActiveBrowserTab(tabName)
}

fun MainViewModel.openBrowserTab(tabName: String, categoryId: String? = null, query: String = "") {
    homeViewModel.openBrowserTab(tabName, categoryId, query)
}

fun MainViewModel.selectCategory(catId: String) {
    homeViewModel.selectCategory(catId)
}

fun MainViewModel.updateSearchQuery(query: String) {
    homeViewModel.updateSearchQuery(query)
}

fun MainViewModel.toggleVipFilter() {
    homeViewModel.toggleVipFilter()
}

fun MainViewModel.toggleAvailableFilter() {
    homeViewModel.toggleAvailableFilter()
}

fun MainViewModel.setCityFilter(city: String) {
    homeViewModel.setCityFilter(city)
}

fun MainViewModel.setNeighborhoodFilter(neighborhood: String) {
    homeViewModel.setNeighborhoodFilter(neighborhood)
}

fun MainViewModel.setPhoneOrNameFilter(query: String) {
    homeViewModel.setPhoneOrNameFilter(query)
}

fun MainViewModel.setRadiusKm(radius: Int) {
    homeViewModel.setRadiusKm(radius)
}

fun MainViewModel.registerBackdoorInteraction() {
    authViewModel.registerBackdoorInteraction()
}

fun MainViewModel.changeAdminCredentials(newPass: String, newOwnerPass: String = "") {
    if (!AdminSecurityManager.hasAdminPermission(adminRole.value)) {
        triggerNotification("⛔ غير مصرح: تعديل بيانات الإدارة متاح للمشرفين المخولين فقط")
        return
    }
    val current = _settings.value
    val hashedOwnerPass = if (newOwnerPass.isNotBlank()) {
        if (newOwnerPass.contains(":")) newOwnerPass else SecureHasher.hashPassword(newOwnerPass.trim())
    } else ""
    val hashedAdminPass = if (newPass.isNotBlank()) {
        if (newPass.contains(":")) newPass else SecureHasher.hashPassword(newPass.trim())
    } else ""
    val ctx = appContext
    if (ctx != null) {
        SecureAdminStorage.storeCredentials(
            context = ctx,
            ownerEmail = current.ownerEmail.takeIf { it.isNotBlank() },
            ownerPassword = if (newOwnerPass.isNotBlank()) newOwnerPass.trim() else null,
            adminEmail = current.adminUsername.takeIf { it.isNotBlank() },
            adminPassword = if (newPass.isNotBlank()) newPass.trim() else null
        )
    }
    if (hashedOwnerPass.isNotBlank() || hashedAdminPass.isNotBlank()) {
        com.example.utils.SafeLog.debug("MainViewModel", "Admin credentials updated locally in PBKDF2 SecureAdminStorage")
    }
    val updated = current.copy(ownerPassword = "")
    _settings.value = updated
    settingsViewModel.updateAdminSettings(updated)
}

fun MainViewModel.authenticateAdmin(role: String) {
    if (role == "SUPERVISOR" && authViewModel._currentSupervisorPermissions.value.isEmpty() && adminViewModel._supervisorPermissions.value.isNotEmpty()) {
        authViewModel._currentSupervisorPermissions.value = adminViewModel._supervisorPermissions.value
    }
    authViewModel.authenticateAdmin(role)
    adminViewModel._adminRole.value = role
    if (role == "OWNER") {
        adminViewModel._supervisorPermissions.value = listOf("ALL")
    } else if (role == "SUPERVISOR" && adminViewModel._supervisorPermissions.value.isEmpty()) {
        adminViewModel._supervisorPermissions.value = authViewModel._currentSupervisorPermissions.value
    }
}

fun MainViewModel.authenticateAdmin(context: Context, role: String, remember: Boolean) {
    if (role == "SUPERVISOR" && authViewModel._currentSupervisorPermissions.value.isEmpty() && adminViewModel._supervisorPermissions.value.isNotEmpty()) {
        authViewModel._currentSupervisorPermissions.value = adminViewModel._supervisorPermissions.value
    }
    authViewModel.authenticateAdmin(context, role, remember)
    adminViewModel._adminRole.value = role
    if (role == "OWNER") {
        adminViewModel._supervisorPermissions.value = listOf("ALL")
    } else if (role == "SUPERVISOR" && adminViewModel._supervisorPermissions.value.isEmpty()) {
        adminViewModel._supervisorPermissions.value = authViewModel._currentSupervisorPermissions.value
    }
    // 🎯 إزالة saved_admin_role غير المشفر
}

fun MainViewModel.logout(context: Context) {
    authViewModel.logout(context)
    adminViewModel.logoutAdmin()
    _bookings.value = emptyList()
    _orders.value = emptyList()
    _instantRequests.value = emptyList()
    _jobApplications.value = emptyList()
    _notifications.value = emptyList()
    _favoriteIds.value = emptySet()
    navigateToScreen(AppScreens.USER_BROWSE)
}

fun MainViewModel.requestAccountDeletion(
    context: Context,
    reason: String = "",
    onResult: (Boolean, String) -> Unit = { _, _ -> }
) {
    val phone = currentUserPhone.value
    val uid = currentUserId.value
    val name = currentUserName.value
    viewModelScope.launch {
        val (ok, msg) = com.example.ui.components.AccountDeletionHelper.requestAccountDeletion(
            context = context,
            userPhone = phone,
            userId = uid,
            userName = name,
            reason = reason
        )
        if (ok) {
            authViewModel.clearClientSessionAfterDeletion(context)
            adminViewModel.logoutAdmin()
            _bookings.value = emptyList()
            _orders.value = emptyList()
            _instantRequests.value = emptyList()
            _jobApplications.value = emptyList()
            _notifications.value = emptyList()
            _favoriteIds.value = emptySet()
            navigateToScreen(AppScreens.USER_BROWSE)
        }
        triggerNotification(msg)
        onResult(ok, msg)
    }
}

fun MainViewModel.navigateToScreen(screen: String) {
    if (screen == AppScreens.USER_BROWSE || screen == AppScreens.HOME || screen == "MAIN") {
        _screenBackStack.value = listOf(AppScreens.USER_BROWSE)
        _currentScreen.value = AppScreens.USER_BROWSE
        persistNavState()
        return
    }
    val updated = _screenBackStack.value.toMutableList()
    if (updated.isNotEmpty() && updated.last() == screen) {
        _currentScreen.value = screen
        persistNavState()
        return
    }
    updated.add(screen)
    _screenBackStack.value = updated
    _currentScreen.value = screen
    persistNavState()
}

fun MainViewModel.navigateAndRemoveScreens(targetScreen: String, screensToRemove: List<String>) {
    val updated = _screenBackStack.value.toMutableList()
    updated.removeAll(screensToRemove)
    if (targetScreen == AppScreens.USER_BROWSE || targetScreen == AppScreens.HOME || targetScreen == "MAIN") {
        _screenBackStack.value = listOf(AppScreens.USER_BROWSE)
        _currentScreen.value = AppScreens.USER_BROWSE
        persistNavState()
        return
    }
    updated.add(targetScreen)
    _screenBackStack.value = updated
    _currentScreen.value = targetScreen
    persistNavState()
}

fun MainViewModel.navigateTo(screen: String) {
    navigateToScreen(screen)
}

fun MainViewModel.goBack(): Boolean {
    // If currently on Home, do not navigate backwards. Return false so MainActivity handles 2-press exit.
    if (_currentScreen.value == AppScreens.USER_BROWSE || _currentScreen.value == AppScreens.HOME || _currentScreen.value == "MAIN") {
        _screenBackStack.value = listOf(AppScreens.USER_BROWSE)
        persistNavState()
        return false
    }
    val current = _screenBackStack.value
    if (current.size > 1) {
        val updated = current.toMutableList()
        updated.removeAt(updated.size - 1)
        _screenBackStack.value = updated
        _currentScreen.value = updated.last()
        persistNavState()
        return true
    } else {
        _currentScreen.value = AppScreens.USER_BROWSE
        _screenBackStack.value = listOf(AppScreens.USER_BROWSE)
        persistNavState()
        return true
    }
}

fun MainViewModel.switchLanguage() {
    val ctx = appContext
    if (ctx != null) {
        val newLang = LocaleManager.toggleLanguage(ctx)
        _currentLanguage.value = newLang
    } else {
        val newLang = if (_currentLanguage.value == "ar") "en" else "ar"
        _currentLanguage.value = newLang
    }
}

fun MainViewModel.toggleLanguage(context: Context) {
    appContext = context.applicationContext
    val newLang = LocaleManager.toggleLanguage(context)
    _currentLanguage.value = newLang
}

fun MainViewModel.setLanguage(lang: String) {
    val cleanLang = if (lang == "en") "en" else "ar"
    _currentLanguage.value = cleanLang
    val ctx = appContext
    if (ctx != null) {
        LocaleManager.setLanguage(ctx, cleanLang)
    }
    _settings.value = _settings.value.copy(appLanguage = cleanLang)
}

fun MainViewModel.setLanguage(context: Context, lang: String) {
    appContext = context.applicationContext
    setLanguage(lang)
}

fun MainViewModel.loadUserPoints() {
    val uid = currentUserId.value
    val cleanPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(currentUserPhone.value).filter { it.isDigit() }
    if (uid.isBlank() || uid == "guest" || uid.startsWith("USR_GUEST_")) {
        _currentUserPoints.value = 0
        return
    }
    val candidates = listOfNotNull(
        uid.takeIf { it.isNotBlank() },
        cleanPhone.takeIf { it.length >= 7 },
        cleanPhone.takeIf { it.length >= 7 }?.let { "usr_$it" }
    ).distinct()
    viewModelScope.launch {
        var resolvedPoints = _currentUserPoints.value
        for (col in listOf("registered_users", "users")) {
            var found = false
            for (docId in candidates) {
                val doc = runCatching {
                    db.collection(col).document(docId).get().await()
                }.getOrNull()
                if (doc != null && doc.exists()) {
                    val pts = (doc.get("loyaltyPoints") as? Number)?.toInt()
                        ?: (doc.get("points") as? Number)?.toInt()
                        ?: 0
                    resolvedPoints = pts.coerceAtLeast(0)
                    found = true
                    break
                }
            }
            if (found) break
        }
        _currentUserPoints.value = resolvedPoints
    }
}

private var lastShareRewardTimestampMs: Long = 0L

fun MainViewModel.redeemLoyaltyPoints() {
    val fbUser = auth.currentUser
    val uid = currentUserId.value
    if (fbUser == null || fbUser.isAnonymous || uid.isBlank() || uid == "guest" || uid.startsWith("USR_GUEST_")) {
        triggerNotification("⚠️ يرجى تسجيل الدخول بحساب موثق لاستبدال نقاط الولاء")
        return
    }
    val userRef = db.collection("registered_users").document(uid)
    db.runTransaction { tx ->
        val snap = tx.get(userRef)
        val serverPts = ((snap.get("loyaltyPoints") as? Number)?.toInt()
            ?: (snap.get("points") as? Number)?.toInt()
            ?: _currentUserPoints.value).coerceAtLeast(0)
        if (serverPts < 100) {
            throw IllegalStateException("INSUFFICIENT_POINTS")
        }
        val nextPts = (serverPts - 100).coerceAtLeast(0)
        tx.set(userRef, mapOf("loyaltyPoints" to nextPts), com.google.firebase.firestore.SetOptions.merge())
        nextPts
    }.addOnSuccessListener { updated ->
        _currentUserPoints.value = updated
        triggerNotification("🎉 تم استبدال نقاطك بنجاح! الرصيد المتبقي: $updated نقطة.")
    }.addOnFailureListener { e ->
        if (e.message == "INSUFFICIENT_POINTS") {
            triggerNotification("⚠️ يلزم توفر 100 نقطة ولاء على الأقل للاستبدال حالياً")
        } else {
            triggerNotification("⚠️ تعذر استبدال نقاط الولاء حالياً من الخادم")
        }
    }
}

fun MainViewModel.rewardSharePoints() {
    val fbUser = auth.currentUser
    val uid = currentUserId.value
    if (fbUser == null || fbUser.isAnonymous || uid.isBlank() || uid == "guest" || uid.startsWith("USR_GUEST_")) {
        triggerNotification("🙏 شكراً لمشاركتك التطبيق!")
        return
    }
    val now = System.currentTimeMillis()
    if (now - lastShareRewardTimestampMs < 60_000L) {
        triggerNotification("ℹ️ تم احتساب نقاط المشاركة مسبقاً")
        return
    }
    val userRef = db.collection("registered_users").document(uid)
    userRef.set(
        mapOf("loyaltyPoints" to com.google.firebase.firestore.FieldValue.increment(20L)),
        com.google.firebase.firestore.SetOptions.merge()
    ).addOnSuccessListener {
        lastShareRewardTimestampMs = System.currentTimeMillis()
        val nextPts = _currentUserPoints.value + 20
        _currentUserPoints.value = nextPts
        triggerNotification("🎁 حصلت على 20 نقطة مشاركة! (الإجمالي: $nextPts)")
    }.addOnFailureListener {
        triggerNotification("🙏 شكراً لمشاركتك التطبيق!")
    }
}

fun MainViewModel.clearSmartAssistantChatHistory() {
    val uid = currentUserId.value
    if (uid.isNotBlank() && uid != "guest") {
        db.collection("ai_assistant_sessions")
            .whereEqualTo("userId", uid)
            .limit(20)
            .get()
            .addOnSuccessListener { snap ->
                snap.documents.forEach { it.reference.delete() }
            }
    }
    triggerNotification("🧹 تم تصفية وحذف سجل المحادثة الذكية بنجاح!")
}

fun MainViewModel.updateEntityImages(
    collection: String,
    id: String,
    profileImg: String,
    coverImg: String,
    onResult: ((Boolean, String?) -> Unit)? = null
) {
    if (id.isBlank() || collection.isBlank()) {
        onResult?.invoke(false, "معرف العنصر غير صالح")
        return
    }
    val isStaff = AdminSecurityManager.isStaffRole(adminRole.value)
    val cleanUserId = currentUserId.value.trim()
    val cleanUserPhone = com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(currentUserPhone.value)
    val isSelfOwner = id == cleanUserId || (cleanUserPhone.isNotBlank() && (
        providers.value.any { it.id == id && com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(it.phone) == cleanUserPhone } ||
        stores.value.any { it.id == id && com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(it.phone) == cleanUserPhone } ||
        properties.value.any { it.id == id && com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(it.phone) == cleanUserPhone }
    ))
    if (!isStaff && !isSelfOwner) {
        val msg = "⛔ غير مصرح بتحديث صور هذا الحساب"
        triggerNotification(msg)
        onResult?.invoke(false, msg)
        return
    }
    val cleanProfile = profileImg.trim()
    val cleanCover = coverImg.trim()
    val updates = mutableMapOf<String, Any>()
    if (cleanProfile.isNotBlank()) {
        updates["profileImage"] = cleanProfile
        updates["logoImage"] = cleanProfile
    }
    if (cleanCover.isNotBlank()) {
        updates["coverImage"] = cleanCover
    }
    if (collection == "properties") {
        val mergedImages = listOf(cleanCover, cleanProfile).filter { it.isNotBlank() }.distinct()
        if (mergedImages.isNotEmpty()) {
            updates["images"] = mergedImages
        }
    }
    if (updates.isEmpty()) {
        val msg = "يرجى اختيار صورة واحدة على الأقل قبل الحفظ"
        triggerNotification(msg)
        onResult?.invoke(false, msg)
        return
    }
    viewModelScope.launch {
        adminViewModel.crud.updateFields(
            collection = collection,
            id = id,
            fields = updates,
            onSuccess = {
                when (collection) {
                    "stores" -> {
                        _stores.value = _stores.value.map { s ->
                            if (s.id == id) {
                                val updated = s.copy(
                                    logoImage = cleanProfile.ifBlank { s.logoImage },
                                    coverImage = cleanCover.ifBlank { s.coverImage }
                                )
                                if (selectedStore?.id == id) selectedStore = updated
                                if (s.sectionId.contains("mall", ignoreCase = true) || s.name.contains("مول")) {
                                    com.example.data.repositories.MallRepository.invalidateCache(id)
                                    val mallUpdates = mutableMapOf<String, Any>("updatedAt" to System.currentTimeMillis())
                                    if (cleanProfile.isNotBlank()) mallUpdates["logoImage"] = cleanProfile
                                    if (cleanCover.isNotBlank()) mallUpdates["coverImage"] = cleanCover
                                    db.collection("malls").document(id).set(mallUpdates, com.google.firebase.firestore.SetOptions.merge())
                                }
                                updated
                            } else s
                        }
                    }
                    "providers" -> {
                        _providers.value = _providers.value.map { p ->
                            if (p.id == id) {
                                val updated = p.copy(
                                    profileImage = cleanProfile.ifBlank { p.profileImage },
                                    coverImage = cleanCover.ifBlank { p.coverImage }
                                )
                                if (selectedProvider?.id == id) selectedProvider = updated
                                updated
                            } else p
                        }
                    }
                    "properties" -> {
                        @Suppress("UNCHECKED_CAST")
                        val mergedImages = (updates["images"] as? List<String>)
                        _properties.value = _properties.value.map { prop ->
                            if (prop.id == id) {
                                val updated = prop.copy(
                                    images = mergedImages ?: (listOf(cleanCover, cleanProfile) + prop.images).filter { it.isNotBlank() }.distinct()
                                )
                                if (selectedProperty?.id == id) selectedProperty = updated
                                updated
                            } else prop
                        }
                    }
                }
                applyFilters()
                triggerNotification("📸 تم تحديث الصور وحفظها بنجاح")
                onResult?.invoke(true, null)
            },
            onError = { e ->
                com.example.utils.SafeLog.error("MainViewModel", "updateEntityImages failed: ", e)
                val fsErr = e as? com.google.firebase.firestore.FirebaseFirestoreException
                val userMsg = when {
                    fsErr?.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED &&
                        AdminSecurityManager.isCurrentStaffEmailUnverified() ->
                        "رفض الخادم حفظ الصور لأن بريد الإدارة غير موثّق في Firebase. افتح رابط التوثيق ثم اضغط (تحققت الآن) داخل لوحة الإدارة."
                    fsErr?.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                        "غير مصرح بحفظ الصور على الخادم (PERMISSION_DENIED). تأكد من تسجيل الدخول بالحساب الصحيح."
                    else -> e.localizedMessage ?: "خطأ في الاتصال بالخادم"
                }
                triggerNotification("❌ تعذر تحديث الصور: $userMsg")
                onResult?.invoke(false, userMsg)
            }
        )
    }
}
