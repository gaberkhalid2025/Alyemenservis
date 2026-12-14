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
    val resolvedPasswordHash = when {
        rawPassword.isNotBlank() && SecureHasher.isValidHash(rawPassword) -> rawPassword
        rawPassword.isNotBlank() -> SecureHasher.hashPassword(rawPassword)
        else -> ""
    }
    val safeProp = if (isStaff) {
        property
    } else {
        property.copy(
            isActive = existing?.isActive ?: false,
            isApproved = existing?.isApproved ?: false,
            isPinned = existing?.isPinned ?: false,
            isVip = existing?.isVip ?: false,
            isVerified = existing?.isVerified ?: false,
            isRecommended = existing?.isRecommended ?: false,
            isBlocked = existing?.isBlocked ?: false,
            paymentEnabled = existing?.paymentEnabled ?: false,
            pdfStatus = existing?.pdfStatus ?: "PENDING"
        )
    }
    val finalProp = safeProp.copy(
        id = targetId,
        phone = cleanPhone,
        ownerId = if (safeProp.ownerId.isEmpty()) cleanPhone else safeProp.ownerId,
        passwordHash = resolvedPasswordHash
    )

    val updatedProps = vm._properties.value.filter { it.id != targetId }.toMutableList()
    updatedProps.add(finalProp)
    vm._properties.value = updatedProps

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
        }
        val finalPdfUrl = if (finalProp.pdfFileBase64.isNotBlank()) {
            FirebaseStorageUploader.resolveBase64ToStorageUrl(
                finalProp.pdfFileBase64,
                "properties/$targetId/deed.pdf"
            )
        } else ""

        val uploadedProp = finalProp.copy(
            images = finalImages,
            pdfFileBase64 = finalPdfUrl,
            updatedAt = System.currentTimeMillis()
        )
        val currentList = vm._properties.value.filter { it.id != targetId }.toMutableList()
        currentList.add(uploadedProp)
        vm._properties.value = currentList

        vm.db.collection("properties").document(targetId).set(uploadedProp)
            .addOnSuccessListener {
                com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")
                if (!uploadedProp.isActive || !uploadedProp.isApproved) {
                    val adminNotif = NotificationEntity(
                        id = UUID.randomUUID().toString(),
                        title = "🏡 طلب انضمام عقار/مكتب عقاري جديد",
                        message = "قدم المكتب/العقار '${uploadedProp.title}' طلب انضمام جديد بمنطقة ${uploadedProp.cityId}.",
                        targetType = "ADMIN_ONLY",
                        targetValue = "ADMIN",
                        targetAudience = "ADMIN_ONLY",
                        timestamp = System.currentTimeMillis()
                    )
                    try {
                        if (adminNotif.isValid()) {
                            vm.db.collection("notifications").document(adminNotif.id).set(adminNotif)
                        }
                    } catch (_: Exception) {
                    }
                }
                vm.mainViewModel.triggerNotification("✅ تم تسجيل بيانات العقار بنجاح!")
            }
            .addOnFailureListener {
                vm.mainViewModel.triggerNotification("⚠️ تم الحفظ محلياً وبانتظار مزامنة السحابة")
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
}

internal fun deletePropertyPermanentlyOp(vm: AdminViewModel, propertyId: String) {
    if (!requirePropertyStaff(vm, "الحذف النهائي للعقار")) return
    vm._properties.value = vm._properties.value.filter { it.id != propertyId }
    vm.db.collection("properties").document(propertyId).delete()
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties", includeFullRefresh = true)
            vm.mainViewModel.triggerNotification("🗑️ تم حذف العقار نهائياً من النظام")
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

    vm._properties.value = vm._properties.value.map {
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
        try {
            if (notification.isValid()) {
                vm.db.collection("notifications").document(notification.id).set(notification)
            }
        } catch (_: Exception) {
        }
    }

    vm.db.collection("properties").document(docId).update(updates)
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")
            vm.mainViewModel.triggerNotification(
                if (isActive) "✅ تم تفعيل ونشر العقار للجميع" else "🔒 تم إلغاء تفعيل ونشر العقار"
            )
        }
        .addOnFailureListener {
            if (targetProp != null) {
                vm.db.collection("properties").document(docId)
                    .set(targetProp.copy(isActive = isActive, isApproved = isActive, updatedAt = now))
                    .addOnSuccessListener {
                        com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")
                        vm.mainViewModel.triggerNotification(
                            if (isActive) "✅ تم تفعيل ونشر العقار للجميع" else "🔒 تم إلغاء تفعيل ونشر العقار"
                        )
                    }
            }
        }
}

internal fun setPropertyPinnedOp(vm: AdminViewModel, propertyId: String, isPinned: Boolean) {
    if (!requirePropertyStaff(vm, "تثبيت العقار")) return
    val now = System.currentTimeMillis()
    vm._properties.value = vm._properties.value.map {
        if (it.id == propertyId) it.copy(isPinned = isPinned, updatedAt = now) else it
    }
    val updates = mapOf("isPinned" to isPinned, "pinned" to isPinned, "updatedAt" to now)
    vm.db.collection("properties").document(propertyId).update(updates)
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")
            vm.mainViewModel.triggerNotification(
                if (isPinned) "📌 تم تمييز وتثبيت العقار في الصدارة" else "📌 تم إلغاء تثبيت العقار"
            )
        }
}

internal fun setPropertyVipOp(vm: AdminViewModel, propertyId: String, isVip: Boolean) {
    if (!requirePropertyStaff(vm, "تعديل VIP للعقار")) return
    val now = System.currentTimeMillis()
    vm._properties.value = vm._properties.value.map {
        if (it.id == propertyId) it.copy(isVip = isVip, updatedAt = now) else it
    }
    vm.db.collection("properties").document(propertyId).update(mapOf("isVip" to isVip, "updatedAt" to now))
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")
            vm.mainViewModel.triggerNotification(
                if (isVip) "🏆 تم تمييز العقار بشارة VIP" else "🔒 تم إلغاء شارة VIP عن العقار"
            )
        }
}

internal fun setPropertyVerifiedOp(vm: AdminViewModel, propertyId: String, isVerified: Boolean) {
    if (!requirePropertyStaff(vm, "توثيق العقار")) return
    val now = System.currentTimeMillis()
    vm._properties.value = vm._properties.value.map {
        if (it.id == propertyId) it.copy(isVerified = isVerified, updatedAt = now) else it
    }
    vm.db.collection("properties").document(propertyId).update(mapOf("isVerified" to isVerified, "updatedAt" to now))
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")
            vm.mainViewModel.triggerNotification(
                if (isVerified) "🛡️ تم توثيق إعلان العقار" else "🔒 تم إلغاء التوثيق عن العقار"
            )
        }
}

internal fun setPropertyRecommendedOp(vm: AdminViewModel, propertyId: String, isRecommended: Boolean) {
    if (!requirePropertyStaff(vm, "ترشيح العقار")) return
    val now = System.currentTimeMillis()
    vm._properties.value = vm._properties.value.map {
        if (it.id == propertyId) it.copy(isRecommended = isRecommended, updatedAt = now) else it
    }
    vm.db.collection("properties").document(propertyId).update(mapOf("isRecommended" to isRecommended, "updatedAt" to now))
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")
            vm.mainViewModel.triggerNotification(
                if (isRecommended) "💖 تم ترشيح العقار كموصى به" else "🔒 تم إلغاء ترشيح العقار"
            )
        }
}

internal fun setPropertyBlockedOp(vm: AdminViewModel, propertyId: String, isBlocked: Boolean, reason: String) {
    if (!requirePropertyStaff(vm, "حظر العقار")) return
    val now = System.currentTimeMillis()
    vm._properties.value = vm._properties.value.map {
        if (it.id == propertyId) it.copy(isBlocked = isBlocked, blockReason = reason, updatedAt = now) else it
    }
    val updates = mapOf("isBlocked" to isBlocked, "blockReason" to reason, "updatedAt" to now)
    vm.db.collection("properties").document(propertyId).update(updates)
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")
            vm.mainViewModel.triggerNotification(
                if (isBlocked) "🚫 تم حظر إعلان العقار بنجاح ($reason)" else "✅ تم إلغاء حظر إعلان العقار"
            )
        }
}

internal fun setPropertyChatDisabledOp(vm: AdminViewModel, propertyId: String, isDisabled: Boolean) {
    if (!requirePropertyStaff(vm, "إيقاف دردشة العقار")) return
    val now = System.currentTimeMillis()
    vm._properties.value = vm._properties.value.map {
        if (it.id == propertyId) it.copy(isChatDisabled = isDisabled, updatedAt = now) else it
    }
    vm.db.collection("properties").document(propertyId).update(mapOf("isChatDisabled" to isDisabled, "updatedAt" to now))
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")
            vm.mainViewModel.triggerNotification(
                if (isDisabled) "🔇 تم إيقاف الدردشة للمعلن" else "💬 تم تفعيل الدردشة للمعلن"
            )
        }
}

internal fun setPropertyNotificationsDisabledOp(vm: AdminViewModel, propertyId: String, isDisabled: Boolean) {
    if (!requirePropertyStaff(vm, "إيقاف إشعارات العقار")) return
    val now = System.currentTimeMillis()
    vm._properties.value = vm._properties.value.map {
        if (it.id == propertyId) it.copy(isNotificationsDisabled = isDisabled, updatedAt = now) else it
    }
    vm.db.collection("properties").document(propertyId).update(mapOf("isNotificationsDisabled" to isDisabled, "updatedAt" to now))
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")
            vm.mainViewModel.triggerNotification(
                if (isDisabled) "🔕 تم كتم الإشعارات للمعلن" else "🔔 تم تفعيل الإشعارات للمعلن"
            )
        }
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
}

internal fun approvePropertyPdfOp(vm: AdminViewModel, propertyId: String, approve: Boolean) {
    if (!requirePropertyStaff(vm, "اعتماد ملف PDF للعقار")) return
    vm.db.collection("properties").document(propertyId).get().addOnSuccessListener { snapshot ->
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
        }
    }
}
