package com.example.ui.viewmodels

import androidx.lifecycle.viewModelScope
import com.example.data.NotificationEntity
import com.example.data.StoreEntity
import com.example.data.isValid
import com.example.domain.usecases.ValidatePhoneUseCase
import com.example.utils.AdminSecurityManager
import com.example.utils.FirebaseStorageUploader
import com.example.utils.SecureHasher
import kotlinx.coroutines.launch
import java.util.UUID

private fun requireStoreStaff(vm: AdminViewModel, label: String): Boolean {
    if (!AdminSecurityManager.hasSupervisorPermission(vm.adminRole.value)) {
        vm.mainViewModel.triggerNotification("⛔ غير مصرح: $label متاح للإدارة أو الإشراف فقط")
        return false
    }
    return true
}

private fun canManageOwnStoreOrStaff(vm: AdminViewModel, storeId: String): Boolean {
    if (AdminSecurityManager.hasSupervisorPermission(vm.adminRole.value)) return true
    val fbUser = vm.firebaseAuth.currentUser ?: return false
    if (fbUser.isAnonymous) return false
    val existing = vm._stores.value.find { it.id == storeId } ?: return false
    val authVm = vm.getAuthViewModel?.invoke()
    val currentUid = authVm?.currentUserId?.value ?: fbUser.uid
    val currentPhone = ValidatePhoneUseCase.normalizePhone(authVm?.currentUserPhone?.value ?: fbUser.phoneNumber ?: "")
    val ownerPhone = ValidatePhoneUseCase.normalizePhone(existing.phone)
    return (currentUid.isNotBlank() && (existing.ownerId == currentUid || existing.id == currentUid)) ||
        (currentPhone.isNotBlank() && currentPhone == ownerPhone)
}

internal fun createSecondaryAuthUserHelper(vm: AdminViewModel, authEmail: String, rawPassword: String) {
    try {
        val primaryApp = com.google.firebase.FirebaseApp.getInstance()
        val secondaryApp = runCatching {
            com.google.firebase.FirebaseApp.getInstance("SecondaryUserCreation")
        }.getOrElse {
            com.google.firebase.FirebaseApp.initializeApp(
                vm.application,
                primaryApp.options,
                "SecondaryUserCreation"
            )
        }
        val secondaryAuth = com.google.firebase.auth.FirebaseAuth.getInstance(secondaryApp)
        secondaryAuth.createUserWithEmailAndPassword(authEmail, rawPassword)
            .addOnCompleteListener {
                runCatching { secondaryAuth.signOut() }
            }
    } catch (_: Exception) {
    }
}

internal fun saveStoreOp(vm: AdminViewModel, store: StoreEntity) {
    val isStaff = AdminSecurityManager.hasSupervisorPermission(vm.adminRole.value)
    val existing = if (store.id.isNotBlank()) vm._stores.value.find { it.id == store.id } else null
    if (!isStaff && existing != null && !canManageOwnStoreOrStaff(vm, store.id)) {
        vm.mainViewModel.triggerNotification("⛔ غير مصرح: لا يمكنك تعديل متجر لا تملكه")
        return
    }
    val cleanPhone = ValidatePhoneUseCase.normalizePhone(store.phone)
        .ifBlank { store.phone.trim().replace(" ", "").replace("+", "") }
    val duplicateType = vm.checkAndGetDuplicateAccountType(cleanPhone, store.id)
    if (duplicateType != null) {
        vm.mainViewModel.triggerNotification("❌ عذراً! رقم الهاتف (${store.phone}) مسجل بالفعل كـ ($duplicateType). لا يُسمح بتكرار الحسابات.")
        vm.logAdminActivity("محاولة تسجيل متجر مكرر محجوبة لرقم: $cleanPhone - نوع التكرار: $duplicateType")
        return
    }
    val targetId = if (store.id.isEmpty()) vm.db.collection("stores").document().id else store.id
    val rawPassword = store.passwordHash.trim()
    val resolvedPasswordHash = when {
        rawPassword.isNotBlank() && SecureHasher.isValidHash(rawPassword) -> rawPassword
        rawPassword.isNotBlank() -> SecureHasher.hashPassword(rawPassword)
        else -> ""
    }
    val safeStore = if (isStaff) {
        store
    } else if (existing != null) {
        store.copy(
            ownerId = existing.ownerId,
            rating = existing.rating,
            numReviews = existing.numReviews,
            isActive = existing.isActive,
            isApproved = existing.isApproved,
            isPinned = existing.isPinned,
            isVip = existing.isVip,
            isVerified = existing.isVerified,
            isRecommended = existing.isRecommended,
            isBlocked = existing.isBlocked,
            paymentEnabled = existing.paymentEnabled,
            pdfStatus = existing.pdfStatus,
            createdAt = existing.createdAt
        )
    } else {
        store.copy(
            isActive = false,
            isApproved = false,
            isPinned = false,
            isVip = false,
            isVerified = false,
            isRecommended = false,
            isBlocked = false,
            paymentEnabled = false,
            pdfStatus = "PENDING"
        )
    }
    val finalStore = safeStore.copy(
        id = targetId,
        phone = cleanPhone,
        ownerId = if (safeStore.ownerId.isEmpty()) cleanPhone else safeStore.ownerId,
        passwordHash = resolvedPasswordHash
    )

    if (rawPassword.isNotEmpty() && !SecureHasher.isValidHash(rawPassword)) {
        createSecondaryAuthUserHelper(vm, vm.resolveAuthEmailForPhone(cleanPhone), rawPassword)
    }

    vm.viewModelScope.launch {
        val ctx = vm.appContext
        val logoPath = FirebaseStorageUploader.getStoreLogoPath(targetId)
        val coverPath = FirebaseStorageUploader.getStoreCoverPath(targetId)
        val finalLogo = if (ctx != null) {
            vm.resolveUploadImage(ctx, finalStore.logoImage, logoPath)
        } else {
            FirebaseStorageUploader.resolveBase64ToStorageUrl(finalStore.logoImage, logoPath)
        }
        val finalCover = if (ctx != null) {
            vm.resolveUploadImage(ctx, finalStore.coverImage, coverPath)
        } else {
            FirebaseStorageUploader.resolveBase64ToStorageUrl(finalStore.coverImage, coverPath)
        }
        val finalImages = finalStore.images.mapIndexed { idx, img ->
            val photoPath = FirebaseStorageUploader.getStorePhotoPath(targetId, idx)
            if (ctx != null) {
                vm.resolveUploadImage(ctx, img, photoPath)
            } else {
                FirebaseStorageUploader.resolveBase64ToStorageUrl(img, photoPath)
            }
        }
        val finalPdfUrl = if (finalStore.pdfFileBase64.isNotBlank()) {
            FirebaseStorageUploader.resolveBase64ToStorageUrl(
                finalStore.pdfFileBase64,
                "stores/$targetId/catalog.pdf"
            )
        } else ""

        val uploadedStore = finalStore.copy(
            logoImage = finalLogo,
            coverImage = finalCover,
            images = finalImages,
            pdfFileBase64 = finalPdfUrl,
            updatedAt = System.currentTimeMillis()
        )

        val saveTask = if (!isStaff && existing != null) {
            val ownerUpdate = hashMapOf<String, Any>(
                "name" to uploadedStore.name,
                "description" to uploadedStore.description,
                "phone" to uploadedStore.phone,
                "categoryId" to uploadedStore.categoryId,
                "cityId" to uploadedStore.cityId,
                "localNeighborhood" to uploadedStore.localNeighborhood,
                "workingHours" to uploadedStore.workingHours,
                "logoImage" to uploadedStore.logoImage,
                "coverImage" to uploadedStore.coverImage,
                "images" to uploadedStore.images,
                "pdfFileUri" to uploadedStore.pdfFileUri,
                "pdfFileBase64" to uploadedStore.pdfFileBase64,
                "updatedAt" to uploadedStore.updatedAt
            )
            if (uploadedStore.passwordHash.isNotBlank()) {
                ownerUpdate["password"] = ""
                ownerUpdate["passwordHash"] = uploadedStore.passwordHash
            }
            vm.db.collection("stores").document(targetId).update(ownerUpdate)
        } else {
            vm.db.collection("stores").document(targetId).set(uploadedStore)
        }

        saveTask
            .addOnSuccessListener {
                val currentList = vm._stores.value.filter { it.id != targetId }.toMutableList()
                currentList.add(uploadedStore)
                vm._stores.value = currentList
                vm.appContext?.let { appCtx ->
                    runCatching {
                        com.example.data.LocalAppCacheManager.getShared(appCtx).saveTypedCache(
                            key = "stores",
                            items = currentList,
                            clazz = StoreEntity::class.java,
                            version = 0L,
                            fullVersion = 0L,
                            syncedAt = System.currentTimeMillis()
                        )
                    }
                }
                com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "stores")
                if (!uploadedStore.isActive || !uploadedStore.isApproved) {
                    val nowNotif = System.currentTimeMillis()
                    val adminNotifId = UUID.randomUUID().toString()
                    val senderUid = vm.firebaseAuth.currentUser?.uid.orEmpty().ifBlank { "SYSTEM" }
                    val adminNotif = mapOf(
                        "id" to adminNotifId,
                        "title" to "🏪 طلب انضمام نشاط تجاري جديد",
                        "message" to "قدم النشاط التجاري '${uploadedStore.name}' (${uploadedStore.categoryId}) طلب انضمام جديد بمنطقة ${uploadedStore.cityId}.",
                        "targetType" to "ADMIN_ONLY",
                        "targetValue" to "ADMIN",
                        "targetAudience" to "ADMIN_ONLY",
                        "senderId" to senderUid,
                        "notificationType" to "JOIN_REQUEST",
                        "relatedRequestId" to targetId,
                        "isRead" to false,
                        "fcmSent" to false,
                        "timestamp" to nowNotif,
                        "createdAt" to nowNotif
                    )
                    vm.db.collection("notifications").document(adminNotifId).set(adminNotif)
                }
                vm.mainViewModel.triggerNotification("✅ تم حفظ وتحديث البيانات على السحابة بنجاح!")
            }
            .addOnFailureListener { e ->
                android.util.Log.e("AdminStoresOps", "saveStoreOp failed for $targetId", e)
                vm.mainViewModel.triggerNotification("❌ تعذر حفظ التعديلات على السحابة: ${e.localizedMessage ?: "خطأ في الاتصال أو الصلاحيات"}")
            }
    }
}

internal fun deleteStoreOp(vm: AdminViewModel, storeId: String) {
    if (!canManageOwnStoreOrStaff(vm, storeId)) {
        vm.mainViewModel.triggerNotification("⛔ غير مصرح: حذف المتجر متاح لصاحب المتجر أو الإدارة فقط")
        return
    }
    val now = System.currentTimeMillis()
    vm._stores.value = vm._stores.value.map {
        if (it.id == storeId) it.copy(isDeleted = true, deletedAt = now, updatedAt = now) else it
    }
    val updates = mapOf(
        "isDeleted" to true,
        "deleted" to true,
        "deletedAt" to now,
        "updatedAt" to now
    )
    vm.db.collection("stores").document(storeId).update(updates)
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "stores")
            vm.mainViewModel.triggerNotification("🗑️ تم حذف المتجر ونقله للمحذوفات")
        }
        .addOnFailureListener {
            vm.db.collection("stores").document(storeId).get().addOnSuccessListener { snapshot ->
                val store = snapshot.toObject(StoreEntity::class.java)
                if (store != null) {
                    vm.db.collection("stores").document(storeId)
                        .set(store.copy(isDeleted = true, deletedAt = now, updatedAt = now))
                        .addOnSuccessListener {
                            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "stores")
                            vm.mainViewModel.triggerNotification("🗑️ تم حذف المتجر ونقله للمحذوفات")
                        }
                }
            }
        }
}

internal fun restoreStoreOp(vm: AdminViewModel, storeId: String) {
    if (!requireStoreStaff(vm, "استعادة المتجر")) return
    val now = System.currentTimeMillis()
    vm._stores.value = vm._stores.value.map {
        if (it.id == storeId) it.copy(isDeleted = false, deletedAt = null, updatedAt = now) else it
    }
    val updates = hashMapOf<String, Any?>(
        "isDeleted" to false,
        "deleted" to false,
        "deletedAt" to null,
        "updatedAt" to now
    )
    vm.db.collection("stores").document(storeId).update(updates)
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "stores")
            vm.mainViewModel.triggerNotification("♻️ تم استعادة المتجر بنجاح")
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ فشل استعادة المتجر: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun deleteStorePermanentlyOp(vm: AdminViewModel, storeId: String) {
    if (!requireStoreStaff(vm, "الحذف النهائي للمتجر")) return
    val prev = vm._stores.value
    vm._stores.value = prev.filter { it.id != storeId }
    vm.db.collection("stores").document(storeId).delete()
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "stores", includeFullRefresh = true)
            vm.mainViewModel.triggerNotification("🗑️ تم حذف المتجر نهائياً من النظام")
        }
        .addOnFailureListener { err ->
            vm._stores.value = prev
            vm.mainViewModel.triggerNotification("❌ فشل الحذف النهائي للمتجر: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun setStoreActiveOp(vm: AdminViewModel, storeId: String, isActive: Boolean) {
    if (!requireStoreStaff(vm, "تفعيل أو إيقاف المتجر")) return
    val now = System.currentTimeMillis()
    val cleanTargetId = storeId.trim()
    val targetStore = vm._stores.value.find {
        it.id == cleanTargetId ||
            it.phone.trim().replace(" ", "").replace("+", "") == cleanTargetId.replace(" ", "").replace("+", "")
    }
    val docId = targetStore?.id ?: cleanTargetId
    val prev = vm._stores.value

    vm._stores.value = prev.map {
        if (it.id == docId || it.id == cleanTargetId) it.copy(isActive = isActive, isApproved = isActive, updatedAt = now) else it
    }

    val updates = mapOf(
        "isActive" to isActive,
        "isApproved" to isActive,
        "active" to isActive,
        "updatedAt" to now
    )

    if (targetStore != null && isActive) {
        val cleanPhone = targetStore.phone.trim().replace(" ", "").replace("+", "")
        if (cleanPhone.isNotEmpty()) {
            vm.db.collection("pending_providers").whereEqualTo("phone", targetStore.phone).get()
                .addOnSuccessListener { qs ->
                    qs?.documents?.forEach { doc ->
                        vm.db.collection("pending_providers").document(doc.id).delete()
                    }
                }
            vm._pendingProviders.value = vm._pendingProviders.value.filter {
                it.phone.trim().replace(" ", "").replace("+", "") != cleanPhone
            }
        }

        val notification = NotificationEntity(
            id = UUID.randomUUID().toString(),
            title = "🎉 تم قبول واعتماد طلبك بنجاح!",
            message = "تهانينا! تم قبول واعتماد منشأتك (${targetStore.name}) بالدليل اليمني بنجاح!",
            targetType = "USER",
            targetValue = targetStore.phone,
            targetAudience = "SPECIFIC_USERS",
            timestamp = now
        )
        vm.mainViewModel._notifications.value = listOf(notification) + vm.mainViewModel._notifications.value
        try {
            if (notification.isValid()) {
                vm.db.collection("notifications").document(notification.id).set(notification)
                    .addOnFailureListener { e ->
                        android.util.Log.w("AdminStores", "Store approval notif failed: ${e.message}")
                    }
            }
        } catch (e: Exception) {
            android.util.Log.w("AdminStores", "Store approval notif exception: ${e.message}")
        }
    }

    vm.db.collection("stores").document(docId).update(updates)
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "stores")
            vm.mainViewModel.triggerNotification(
                if (isActive) "✅ تم تفعيل المتجر والموافقة عليه" else "🔒 تم إلغاء تفعيل المتجر"
            )
        }
        .addOnFailureListener { err ->
            if (targetStore != null) {
                vm.db.collection("stores").document(docId)
                    .set(targetStore.copy(isActive = isActive, isApproved = isActive, updatedAt = now))
                    .addOnSuccessListener {
                        com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "stores")
                        vm.mainViewModel.triggerNotification(
                            if (isActive) "✅ تم تفعيل المتجر والموافقة عليه" else "🔒 تم إلغاء تفعيل المتجر"
                        )
                    }
                    .addOnFailureListener { fallbackErr ->
                        vm._stores.value = prev
                        vm.mainViewModel.triggerNotification("❌ تعذر تحديث حالة المتجر: ${fallbackErr.localizedMessage ?: "خطأ"}")
                    }
            } else {
                vm._stores.value = prev
                vm.mainViewModel.triggerNotification("❌ تعذر تحديث حالة المتجر: ${err.localizedMessage ?: "خطأ"}")
            }
        }
}

private fun updateStoreFlag(
    vm: AdminViewModel,
    storeId: String,
    actionLabel: String,
    updates: Map<String, Any>,
    localTransform: (StoreEntity) -> StoreEntity,
    successMessage: String
) {
    if (!requireStoreStaff(vm, actionLabel)) return
    val prev = vm._stores.value
    vm._stores.value = prev.map { if (it.id == storeId) localTransform(it) else it }
    vm.db.collection("stores").document(storeId).update(updates)
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "stores")
            vm.mainViewModel.triggerNotification(successMessage)
        }
        .addOnFailureListener { err ->
            vm._stores.value = prev
            vm.mainViewModel.triggerNotification("❌ فشل $actionLabel: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun setStorePinnedOp(vm: AdminViewModel, storeId: String, isPinned: Boolean) {
    val now = System.currentTimeMillis()
    updateStoreFlag(
        vm, storeId, "تثبيت المتجر",
        mapOf("isPinned" to isPinned, "pinned" to isPinned, "updatedAt" to now),
        { it.copy(isPinned = isPinned, updatedAt = now) },
        if (isPinned) "📌 تم تثبيت المتجر في الشاشة الرئيسية" else "📌 تم إلغاء تثبيت المتجر"
    )
}

internal fun setStoreVipOp(vm: AdminViewModel, storeId: String, isVip: Boolean) {
    val now = System.currentTimeMillis()
    updateStoreFlag(
        vm, storeId, "تعديل VIP للمتجر",
        mapOf("isVip" to isVip, "updatedAt" to now),
        { it.copy(isVip = isVip, updatedAt = now) },
        if (isVip) "🏆 تم تمييز المتجر بشارة VIP" else "🔒 تم إلغاء شارة VIP عن المتجر"
    )
}

internal fun setStoreVerifiedOp(vm: AdminViewModel, storeId: String, isVerified: Boolean) {
    val now = System.currentTimeMillis()
    updateStoreFlag(
        vm, storeId, "توثيق المتجر",
        mapOf("isVerified" to isVerified, "updatedAt" to now),
        { it.copy(isVerified = isVerified, updatedAt = now) },
        if (isVerified) "🛡️ تم توثيق حساب المتجر" else "🔒 تم إلغاء التوثيق عن المتجر"
    )
}

internal fun setStoreRecommendedOp(vm: AdminViewModel, storeId: String, isRecommended: Boolean) {
    val now = System.currentTimeMillis()
    updateStoreFlag(
        vm, storeId, "ترشيح المتجر",
        mapOf("isRecommended" to isRecommended, "updatedAt" to now),
        { it.copy(isRecommended = isRecommended, updatedAt = now) },
        if (isRecommended) "💖 تم ترشيح المتجر كموصى به" else "🔒 تم إلغاء ترشيح المتجر"
    )
}

internal fun setStoreBlockedOp(vm: AdminViewModel, storeId: String, isBlocked: Boolean, reason: String) {
    val now = System.currentTimeMillis()
    updateStoreFlag(
        vm, storeId, "حظر المتجر",
        mapOf("isBlocked" to isBlocked, "blockReason" to reason, "updatedAt" to now),
        { it.copy(isBlocked = isBlocked, blockReason = reason, updatedAt = now) },
        if (isBlocked) "🚫 تم حظر المحل/المركز بنجاح ($reason)" else "✅ تم إلغاء حظر المحل/المركز"
    )
}

internal fun setStoreChatDisabledOp(vm: AdminViewModel, storeId: String, isDisabled: Boolean) {
    val now = System.currentTimeMillis()
    updateStoreFlag(
        vm, storeId, "إيقاف دردشة المتجر",
        mapOf("isChatDisabled" to isDisabled, "updatedAt" to now),
        { it.copy(isChatDisabled = isDisabled, updatedAt = now) },
        if (isDisabled) "🔇 تم إيقاف الدردشة للمتجر" else "💬 تم تفعيل الدردشة للمتجر"
    )
}

internal fun setStoreNotificationsDisabledOp(vm: AdminViewModel, storeId: String, isDisabled: Boolean) {
    val now = System.currentTimeMillis()
    updateStoreFlag(
        vm, storeId, "إيقاف إشعارات المتجر",
        mapOf("isNotificationsDisabled" to isDisabled, "updatedAt" to now),
        { it.copy(isNotificationsDisabled = isDisabled, updatedAt = now) },
        if (isDisabled) "🔕 تم كتم الإشعارات للمتجر" else "🔔 تم تفعيل الإشعارات للمتجر"
    )
}

internal fun setStorePaymentEnabledOp(vm: AdminViewModel, storeId: String, isEnabled: Boolean) {
    if (!requireStoreStaff(vm, "تعديل إعدادات الدفع للمتجر")) return
    vm.db.collection("stores").document(storeId)
        .update(mapOf("paymentEnabled" to isEnabled, "updatedAt" to System.currentTimeMillis()))
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "stores")
            vm.mainViewModel.triggerNotification(
                if (isEnabled) "💳 تم تفعيل نظام الدفع والمحفظة للمتجر" else "🔒 تم تعطيل نظام الدفع للمتجر"
            )
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ تعذر تحديث إعدادات الدفع للمتجر: ${err.localizedMessage ?: "خطأ في الاتصال"}")
        }
}

internal fun toggleStoreBlockedOp(vm: AdminViewModel, storeId: String, isBlocked: Boolean) {
    if (!requireStoreStaff(vm, "حظر المتجر")) return
    vm.db.collection("stores").document(storeId)
        .update(mapOf("isBlocked" to isBlocked, "updatedAt" to System.currentTimeMillis()))
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "stores")
            vm.mainViewModel.triggerNotification(
                if (isBlocked) "🚫 تم حظر المتجر" else "✅ تم إلغاء حظر المتجر"
            )
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ تعذر تحديث حظر المتجر: ${err.localizedMessage ?: "خطأ في الاتصال"}")
        }
}

internal fun toggleStoreActiveOp(vm: AdminViewModel, storeId: String) {
    val store = vm._stores.value.find { it.id == storeId } ?: return
    setStoreActiveOp(vm, storeId, !store.isActive)
}

internal fun toggleStorePinnedOp(vm: AdminViewModel, storeId: String) {
    val store = vm._stores.value.find { it.id == storeId } ?: return
    setStorePinnedOp(vm, storeId, !store.isPinned)
}

internal fun toggleStoreChatDisabledOp(vm: AdminViewModel, storeId: String) {
    val store = vm._stores.value.find { it.id == storeId } ?: return
    setStoreChatDisabledOp(vm, storeId, !store.isChatDisabled)
}

internal fun approveStorePdfOp(vm: AdminViewModel, storeId: String, approve: Boolean) {
    if (!requireStoreStaff(vm, "اعتماد ملف PDF للمتجر")) return
    vm.db.collection("stores").document(storeId).get()
        .addOnSuccessListener { snapshot ->
            val store = snapshot.toObject(StoreEntity::class.java)
            if (store != null) {
                vm.db.collection("stores").document(storeId)
                    .set(store.copy(pdfStatus = if (approve) "APPROVED" else "REJECTED", updatedAt = System.currentTimeMillis()))
                    .addOnSuccessListener {
                        com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "stores")
                        vm.mainViewModel.triggerNotification(
                            if (approve) "✅ تم قبول ملف الـ PDF للمحل بنجاح!" else "❌ تم رفض ملف الـ PDF للمحل."
                        )
                    }
                    .addOnFailureListener { err ->
                        vm.mainViewModel.triggerNotification("❌ تعذر تحديث حالة ملف الـ PDF للمحل: ${err.localizedMessage ?: "خطأ في الاتصال"}")
                    }
            }
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ تعذر قراءة بيانات المحل: ${err.localizedMessage ?: "خطأ في الاتصال"}")
        }
}
