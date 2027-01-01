package com.example.ui.viewmodels

import androidx.lifecycle.viewModelScope
import com.example.data.NotificationEntity
import com.example.data.PropertyEntity
import com.example.data.isValid
import com.example.domain.usecases.ValidatePhoneUseCase
import com.example.utils.AdminSecurityManager
import com.example.utils.FirebaseStorageUploader
import com.example.utils.SecureHasher
import kotlinx.coroutines.launch
import java.util.UUID

private fun requirePropertyStaff(vm: AdminViewModel, label: String): Boolean {
    if (!AdminSecurityManager.hasSupervisorPermission(vm.adminRole.value)) {
        vm.mainViewModel.triggerNotification("⛔ غير مصرح: $label متاح للإدارة أو الإشراف فقط")
        return false
    }
    return true
}

private fun canManageOwnPropertyOrStaff(vm: AdminViewModel, propertyId: String): Boolean {
    if (AdminSecurityManager.hasSupervisorPermission(vm.adminRole.value)) return true
    val fbUser = vm.firebaseAuth.currentUser ?: return false
    if (fbUser.isAnonymous) return false
    val existing = vm._properties.value.find { it.id == propertyId } ?: return false
    val authVm = vm.getAuthViewModel?.invoke()
    val currentUid = authVm?.currentUserId?.value ?: fbUser.uid
    val currentPhone = ValidatePhoneUseCase.normalizePhone(authVm?.currentUserPhone?.value ?: fbUser.phoneNumber ?: "")
    val ownerPhone = ValidatePhoneUseCase.normalizePhone(existing.phone)
    return (currentUid.isNotBlank() && (existing.ownerId == currentUid || existing.id == currentUid)) ||
        (currentPhone.isNotBlank() && currentPhone == ownerPhone)
}

internal fun savePropertyOp(vm: AdminViewModel, property: PropertyEntity) {
    val isStaff = AdminSecurityManager.hasSupervisorPermission(vm.adminRole.value)
    val existing = if (property.id.isNotBlank()) vm._properties.value.find { it.id == property.id } else null
    if (!isStaff && existing != null && !canManageOwnPropertyOrStaff(vm, property.id)) {
        vm.mainViewModel.triggerNotification("⛔ غير مصرح: لا يمكنك تعديل عقار لا تملكه")
        return
    }
    val cleanPhone = ValidatePhoneUseCase.normalizePhone(property.phone)
        .ifBlank { property.phone.trim().replace(" ", "").replace("+", "") }
    val duplicateType = vm.checkAndGetDuplicateAccountType(cleanPhone, property.id)
    if (duplicateType != null) {
        vm.mainViewModel.triggerNotification("❌ عذراً! رقم الهاتف (${property.phone}) مسجل بالفعل كـ ($duplicateType). لا يُسمح بتكرار الحسابات.")
        vm.logAdminActivity("محاولة تسجيل عقار مكرر محجوبة لرقم: $cleanPhone - نوع التكرار: $duplicateType")
        return
    }
    val targetId = if (property.id.isEmpty()) vm.db.collection("properties").document().id else property.id
    val rawPassword = property.passwordHash.trim()
    val safeProp = when {
        isStaff -> property
        existing != null -> property.copy(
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
        else -> property.copy(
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
    val finalProp = safeProp.copy(
        id = targetId,
        phone = cleanPhone,
        ownerId = if (safeProp.ownerId.isEmpty()) cleanPhone else safeProp.ownerId,
        passwordHash = ""
    )

    if (rawPassword.isNotEmpty() && !SecureHasher.isValidHash(rawPassword)) {
        createSecondaryAuthUserHelper(vm, vm.resolveAuthEmailForPhone(cleanPhone), rawPassword)
    }

    vm.viewModelScope.launch {
        val ctx = vm.appContext
        val finalImages = finalProp.images.mapIndexed { idx, img ->
            val photoPath = FirebaseStorageUploader.getPropertyPhotoPath(targetId, idx)
            if (ctx != null) {
                vm.resolveUploadImage(ctx, img, photoPath)
            } else {
                FirebaseStorageUploader.resolveBase64ToStorageUrl(img, photoPath)
            }
        }.filter { it.isNotBlank() && !it.startsWith("content://") && !it.startsWith("file://") }
        val finalPdfUrl = if (finalProp.pdfFileBase64.isNotBlank()) {
            FirebaseStorageUploader.resolveBase64ToStorageUrl(
                finalProp.pdfFileBase64,
                "properties/$targetId/deed.pdf"
            )
        } else ""

        val now = System.currentTimeMillis()
        val uploadedProp = finalProp.copy(
            images = finalImages,
            pdfFileBase64 = finalPdfUrl,
            updatedAt = now
        )

        val saveTask = if (!isStaff && existing != null) {
            val ownerUpdate = hashMapOf<String, Any>(
                "title" to uploadedProp.title,
                "description" to uploadedProp.description,
                "price" to uploadedProp.price,
                "currency" to uploadedProp.currency,
                "type" to uploadedProp.type,
                "propertyType" to uploadedProp.propertyType,
                "phone" to uploadedProp.phone,
                "cityId" to uploadedProp.cityId,
                "localNeighborhood" to uploadedProp.localNeighborhood,
                "latitude" to uploadedProp.latitude,
                "longitude" to uploadedProp.longitude,
                "images" to uploadedProp.images,
                "pdfFileUri" to uploadedProp.pdfFileUri,
                "pdfFileBase64" to uploadedProp.pdfFileBase64,
                "area" to uploadedProp.area,
                "rooms" to uploadedProp.rooms,
                "updatedAt" to now
            )
            vm.db.collection("properties").document(targetId).update(ownerUpdate)
        } else {
            vm.db.collection("properties").document(targetId).set(uploadedProp)
        }

        saveTask
            .addOnSuccessListener {
                val currentList = vm._properties.value.filter { it.id != targetId }.toMutableList()
                currentList.add(uploadedProp)
                vm._properties.value = currentList
                vm.appContext?.let { appCtx ->
                    runCatching {
                        com.example.data.LocalAppCacheManager.getShared(appCtx).saveTypedCache(
                            key = "properties",
                            items = currentList,
                            clazz = com.example.data.PropertyEntity::class.java,
                            version = 0L,
                            fullVersion = 0L,
                            syncedAt = now
                        )
                    }
                }
                com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")
                if (!uploadedProp.isActive || !uploadedProp.isApproved) {
                    val notifId = UUID.randomUUID().toString()
                    val senderId = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
                    val adminNotif = mapOf(
                        "id" to notifId,
                        "title" to "🏡 طلب انضمام عقار/مكتب عقاري جديد",
                        "message" to "قدم المكتب/العقار '${uploadedProp.title}' طلب انضمام جديد بمنطقة ${uploadedProp.cityId}.",
                        "targetType" to "ADMIN_ONLY",
                        "targetValue" to "ADMIN",
                        "targetAudience" to "ADMIN_ONLY",
                        "senderId" to senderId,
                        "notificationType" to "JOIN_REQUEST",
                        "isRead" to false,
                        "fcmSent" to false,
                        "timestamp" to now,
                        "createdAt" to now
                    )
                    vm.db.collection("notifications").document(notifId).set(adminNotif)
                        .addOnFailureListener { ne ->
                            com.example.utils.SafeLog.warn("AdminProperties", "Property admin notif failed: ${ne.message}")
                        }
                }
                vm.mainViewModel.triggerNotification("✅ تم حفظ العقار على السحابة بنجاح!")
            }
            .addOnFailureListener { e ->
                com.example.utils.SafeLog.error("AdminProperties", "saveProperty failed", e)
                vm.mainViewModel.triggerNotification("❌ تعذر حفظ العقار على السحابة: ${e.localizedMessage ?: "خطأ في الاتصال أو الصلاحيات"}")
            }
    }
}

internal fun deletePropertyOp(vm: AdminViewModel, propertyId: String) {
    if (!canManageOwnPropertyOrStaff(vm, propertyId)) {
        vm.mainViewModel.triggerNotification("⛔ غير مصرح: حذف العقار متاح لصاحبه أو الإدارة فقط")
        return
    }
    val now = System.currentTimeMillis()
    vm._properties.value = vm._properties.value.map {
        if (it.id == propertyId) it.copy(isDeleted = true, deletedAt = now, updatedAt = now) else it
    }
    val updates = mapOf(
        "isDeleted" to true,
        "deleted" to true,
        "deletedAt" to now,
        "updatedAt" to now
    )
    vm.db.collection("properties").document(propertyId).update(updates)
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")
            vm.mainViewModel.triggerNotification("🗑️ تم حذف العقار بنجاح")
        }
        .addOnFailureListener {
            vm.db.collection("properties").document(propertyId).get().addOnSuccessListener { snapshot ->
                val property = snapshot.toObject(PropertyEntity::class.java)
                if (property != null) {
                    vm.db.collection("properties").document(propertyId)
                        .set(property.copy(isDeleted = true, deletedAt = now, updatedAt = now))
                        .addOnSuccessListener {
                            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")
                            vm.mainViewModel.triggerNotification("🗑️ تم حذف العقار بنجاح")
                        }
                }
            }
        }
}

internal fun restorePropertyOp(vm: AdminViewModel, propertyId: String) {
    if (!requirePropertyStaff(vm, "استعادة العقار")) return
    val now = System.currentTimeMillis()
    vm._properties.value = vm._properties.value.map {
        if (it.id == propertyId) it.copy(isDeleted = false, deletedAt = null, updatedAt = now) else it
    }
    val updates = hashMapOf<String, Any?>(
        "isDeleted" to false,
        "deleted" to false,
        "deletedAt" to null,
        "updatedAt" to now
    )
    vm.db.collection("properties").document(propertyId).update(updates)
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")
            vm.mainViewModel.triggerNotification("♻️ تم استعادة العقار بنجاح")
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ فشل استعادة العقار: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun deletePropertyPermanentlyOp(vm: AdminViewModel, propertyId: String) {
    if (!requirePropertyStaff(vm, "الحذف النهائي للعقار")) return
    val prev = vm._properties.value
    vm._properties.value = prev.filter { it.id != propertyId }
    vm.db.collection("properties").document(propertyId).delete()
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties", includeFullRefresh = true)
            vm.mainViewModel.triggerNotification("🗑️ تم حذف العقار نهائياً من النظام")
        }
        .addOnFailureListener { err ->
            vm._properties.value = prev
            vm.mainViewModel.triggerNotification("❌ فشل الحذف النهائي للعقار: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun setPropertyActiveOp(vm: AdminViewModel, propertyId: String, isActive: Boolean) {
    if (!requirePropertyStaff(vm, "تفعيل أو إيقاف العقار")) return
    val now = System.currentTimeMillis()
    val cleanTargetId = propertyId.trim()
    val targetProp = vm._properties.value.find {
        it.id == cleanTargetId ||
            it.phone.trim().replace(" ", "").replace("+", "") == cleanTargetId.replace(" ", "").replace("+", "")
    }
    val docId = targetProp?.id ?: cleanTargetId
    val prev = vm._properties.value

    vm._properties.value = prev.map {
        if (it.id == docId || it.id == cleanTargetId) it.copy(isActive = isActive, isApproved = isActive, updatedAt = now) else it
    }

    val updates = mapOf(
        "isActive" to isActive,
        "isApproved" to isActive,
        "active" to isActive,
        "updatedAt" to now
    )

    if (targetProp != null && isActive) {
        val cleanPhone = targetProp.phone.trim().replace(" ", "").replace("+", "")
        if (cleanPhone.isNotEmpty()) {
            vm.db.collection("pending_providers").whereEqualTo("phone", targetProp.phone).get()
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
            title = "🎉 تم قبول وإعتماد إعلان عقارك",
            message = "تهانينا! تم قبول ونشر إعلان العقار (${targetProp.title}) للجميع!",
            targetType = "USER",
            targetValue = targetProp.phone,
            targetAudience = "SPECIFIC_USERS",
            timestamp = now
        )
        vm.mainViewModel._notifications.value = listOf(notification) + vm.mainViewModel._notifications.value
        runCatching {
            if (notification.isValid()) {
                vm.db.collection("notifications").document(notification.id).set(notification)
                    .addOnFailureListener { e -> com.example.utils.SafeLog.warn("AdminProperties", "Property approval notif failed: ${e.message}") }
            }
        }
    }

    vm.db.collection("properties").document(docId).update(updates)
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")
            vm.mainViewModel.triggerNotification(
                if (isActive) "✅ تم تفعيل ونشر العقار للجميع" else "🔒 تم إلغاء تفعيل ونشر العقار"
            )
        }
        .addOnFailureListener { err ->
            if (targetProp != null) {
                vm.db.collection("properties").document(docId)
                    .set(targetProp.copy(isActive = isActive, isApproved = isActive, updatedAt = now))
                    .addOnSuccessListener {
                        com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")
                        vm.mainViewModel.triggerNotification(
                            if (isActive) "✅ تم تفعيل ونشر العقار للجميع" else "🔒 تم إلغاء تفعيل ونشر العقار"
                        )
                    }
                    .addOnFailureListener { fallbackErr ->
                        vm._properties.value = prev
                        vm.mainViewModel.triggerNotification("❌ تعذر تحديث حالة العقار: ${fallbackErr.localizedMessage ?: "خطأ"}")
                    }
            } else {
                vm._properties.value = prev
                vm.mainViewModel.triggerNotification("❌ تعذر تحديث حالة العقار: ${err.localizedMessage ?: "خطأ"}")
            }
        }
}

private fun updatePropertyFlag(
    vm: AdminViewModel,
    propertyId: String,
    actionLabel: String,
    updates: Map<String, Any>,
    localTransform: (PropertyEntity) -> PropertyEntity,
    successMessage: String
) {
    if (!requirePropertyStaff(vm, actionLabel)) return
    val prev = vm._properties.value
    vm._properties.value = prev.map { if (it.id == propertyId) localTransform(it) else it }
    vm.db.collection("properties").document(propertyId).update(updates)
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")
            vm.mainViewModel.triggerNotification(successMessage)
        }
        .addOnFailureListener { err ->
            vm._properties.value = prev
            vm.mainViewModel.triggerNotification("❌ فشل $actionLabel: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun setPropertyPinnedOp(vm: AdminViewModel, propertyId: String, isPinned: Boolean) {
    val now = System.currentTimeMillis()
    updatePropertyFlag(
        vm, propertyId, "تثبيت العقار",
        mapOf("isPinned" to isPinned, "pinned" to isPinned, "updatedAt" to now),
        { it.copy(isPinned = isPinned, updatedAt = now) },
        if (isPinned) "📌 تم تمييز وتثبيت العقار في الصدارة" else "📌 تم إلغاء تثبيت العقار"
    )
}

internal fun setPropertyVipOp(vm: AdminViewModel, propertyId: String, isVip: Boolean) {
    val now = System.currentTimeMillis()
    updatePropertyFlag(
        vm, propertyId, "تعديل VIP للعقار",
        mapOf("isVip" to isVip, "updatedAt" to now),
        { it.copy(isVip = isVip, updatedAt = now) },
        if (isVip) "🏆 تم تمييز العقار بشارة VIP" else "🔒 تم إلغاء شارة VIP عن العقار"
    )
}

internal fun setPropertyVerifiedOp(vm: AdminViewModel, propertyId: String, isVerified: Boolean) {
    val now = System.currentTimeMillis()
    updatePropertyFlag(
        vm, propertyId, "توثيق العقار",
        mapOf("isVerified" to isVerified, "updatedAt" to now),
        { it.copy(isVerified = isVerified, updatedAt = now) },
        if (isVerified) "🛡️ تم توثيق إعلان العقار" else "🔒 تم إلغاء التوثيق عن العقار"
    )
}

internal fun setPropertyRecommendedOp(vm: AdminViewModel, propertyId: String, isRecommended: Boolean) {
    val now = System.currentTimeMillis()
    updatePropertyFlag(
        vm, propertyId, "ترشيح العقار",
        mapOf("isRecommended" to isRecommended, "updatedAt" to now),
        { it.copy(isRecommended = isRecommended, updatedAt = now) },
        if (isRecommended) "💖 تم ترشيح العقار كموصى به" else "🔒 تم إلغاء ترشيح العقار"
    )
}

internal fun setPropertyBlockedOp(vm: AdminViewModel, propertyId: String, isBlocked: Boolean, reason: String) {
    val now = System.currentTimeMillis()
    updatePropertyFlag(
        vm, propertyId, "حظر العقار",
        mapOf("isBlocked" to isBlocked, "blockReason" to reason, "updatedAt" to now),
        { it.copy(isBlocked = isBlocked, blockReason = reason, updatedAt = now) },
        if (isBlocked) "🚫 تم حظر إعلان العقار بنجاح ($reason)" else "✅ تم إلغاء حظر إعلان العقار"
    )
}

internal fun setPropertyChatDisabledOp(vm: AdminViewModel, propertyId: String, isDisabled: Boolean) {
    val now = System.currentTimeMillis()
    updatePropertyFlag(
        vm, propertyId, "إيقاف دردشة العقار",
        mapOf("isChatDisabled" to isDisabled, "updatedAt" to now),
        { it.copy(isChatDisabled = isDisabled, updatedAt = now) },
        if (isDisabled) "🔇 تم إيقاف الدردشة للمعلن" else "💬 تم تفعيل الدردشة للمعلن"
    )
}

internal fun setPropertyNotificationsDisabledOp(vm: AdminViewModel, propertyId: String, isDisabled: Boolean) {
    val now = System.currentTimeMillis()
    updatePropertyFlag(
        vm, propertyId, "إيقاف إشعارات العقار",
        mapOf("isNotificationsDisabled" to isDisabled, "updatedAt" to now),
        { it.copy(isNotificationsDisabled = isDisabled, updatedAt = now) },
        if (isDisabled) "🔕 تم كتم الإشعارات للمعلن" else "🔔 تم تفعيل الإشعارات للمعلن"
    )
}

internal fun setPropertyPaymentEnabledOp(vm: AdminViewModel, propertyId: String, isEnabled: Boolean) {
    if (!requirePropertyStaff(vm, "تعديل الدفع للعقار")) return
    vm.db.collection("properties").document(propertyId)
        .update(mapOf("paymentEnabled" to isEnabled, "updatedAt" to System.currentTimeMillis()))
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")
            vm.mainViewModel.triggerNotification(
                if (isEnabled) "💳 تم تفعيل نظام الدفع للعقار" else "🔒 تم تعطيل نظام الدفع للعقار"
            )
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ تعذر تحديث إعدادات الدفع للعقار: ${err.localizedMessage ?: "خطأ في الاتصال"}")
        }
}

internal fun togglePropertyBlockedOp(vm: AdminViewModel, propertyId: String, isBlocked: Boolean) {
    if (!requirePropertyStaff(vm, "حظر العقار")) return
    vm.db.collection("properties").document(propertyId)
        .update(mapOf("isBlocked" to isBlocked, "updatedAt" to System.currentTimeMillis()))
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")
            vm.mainViewModel.triggerNotification(
                if (isBlocked) "🚫 تم حظر العقار" else "✅ تم إلغاء حظر العقار"
            )
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ تعذر تحديث حظر العقار: ${err.localizedMessage ?: "خطأ في الاتصال"}")
        }
}

internal fun approvePropertyPdfOp(vm: AdminViewModel, propertyId: String, approve: Boolean) {
    if (!requirePropertyStaff(vm, "اعتماد ملف PDF للعقار")) return
    vm.db.collection("properties").document(propertyId).get()
        .addOnSuccessListener { snapshot ->
            val prop = snapshot.toObject(PropertyEntity::class.java)
            if (prop != null) {
                vm.db.collection("properties").document(propertyId)
                    .set(prop.copy(pdfStatus = if (approve) "APPROVED" else "REJECTED", updatedAt = System.currentTimeMillis()))
                    .addOnSuccessListener {
                        com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")
                        vm.mainViewModel.triggerNotification(
                            if (approve) "✅ تم قبول ملف الـ PDF للعقار بنجاح!" else "❌ تم رفض ملف الـ PDF للعقار."
                        )
                    }
                    .addOnFailureListener { err ->
                        vm.mainViewModel.triggerNotification("❌ تعذر تحديث حالة ملف الـ PDF: ${err.localizedMessage ?: "خطأ في الاتصال"}")
                    }
            }
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ تعذر قراءة بيانات العقار: ${err.localizedMessage ?: "خطأ في الاتصال"}")
        }
}
