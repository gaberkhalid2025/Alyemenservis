package com.example.ui.viewmodels

import com.example.data.PendingProviderEntity
import com.example.data.models.JoinRequestEntity
import com.example.utils.AdminSecurityManager

internal fun approveRegisteredUserOp(vm: AdminViewModel, userId: String, userName: String) {
    if (!AdminSecurityManager.hasAdminPermission(vm.adminRole.value)) {
        vm.mainViewModel.triggerNotification("❌ غير مصرح: يتطلب اعتماد الحسابات صلاحيات الإدارة")
        return
    }
    val cleanId = userId.trim()
    if (cleanId.isBlank()) return

    val prevList = vm._registeredUsersList.value
    vm._registeredUsersList.value = prevList.map { u ->
        if (u["id"]?.toString() == cleanId) {
            u.toMutableMap().apply { put("isApproved", true) }
        } else u
    }
    vm.db.collection("registered_users").document(cleanId).update("isApproved", true)
        .addOnSuccessListener {
            vm.db.collection("users").document(cleanId).update("isApproved", true)
                .addOnFailureListener { /* Optional mirror doc may not exist */ }
            vm.mainViewModel.triggerNotification("✅ تم قبول وتأكيد طلب انضمام المستخدم $userName بنجاح من قبل الأدمن!")
        }
        .addOnFailureListener { err ->
            vm._registeredUsersList.value = prevList
            vm.mainViewModel.triggerNotification("❌ تعذر اعتماد المستخدم $userName: ${err.localizedMessage ?: "خطأ في الاتصال"}")
        }
}

internal fun toggleBlockRegisteredUserOp(
    vm: AdminViewModel,
    userId: String,
    currentBlocked: Boolean,
    userName: String
) {
    if (!AdminSecurityManager.hasAdminPermission(vm.adminRole.value)) {
        vm.mainViewModel.triggerNotification("❌ غير مصرح: يتطلب حظر أو إلغاء حظر الحسابات صلاحيات الإدارة")
        return
    }
    val cleanId = userId.trim()
    if (cleanId.isBlank()) return

    val newBlockedState = !currentBlocked
    val prevList = vm._registeredUsersList.value
    vm._registeredUsersList.value = prevList.map { u ->
        if (u["id"]?.toString() == cleanId) {
            u.toMutableMap().apply { put("isBlocked", newBlockedState) }
        } else u
    }
    vm.db.collection("registered_users").document(cleanId).update("isBlocked", newBlockedState)
        .addOnSuccessListener {
            vm.db.collection("users").document(cleanId).update("isBlocked", newBlockedState)
                .addOnFailureListener { /* Optional mirror doc may not exist */ }
            val actionText = if (newBlockedState) "حظر" else "إلغاء حظر"
            vm.mainViewModel.triggerNotification("🛡️ تم $actionText حساب المستخدم $userName بنجاح.")
        }
        .addOnFailureListener { err ->
            vm._registeredUsersList.value = prevList
            vm.mainViewModel.triggerNotification("❌ تعذر تحديث حالة الحظر للمستخدم $userName: ${err.localizedMessage ?: "خطأ في الاتصال"}")
        }
}

internal fun deleteRegisteredUserOp(vm: AdminViewModel, userId: String, userName: String) {
    if (!AdminSecurityManager.hasAdminPermission(vm.adminRole.value)) {
        vm.mainViewModel.triggerNotification("❌ غير مصرح: يتطلب حذف الحسابات صلاحيات الإدارة")
        return
    }
    val cleanId = userId.trim()
    if (cleanId.isBlank()) return

    val prevList = vm._registeredUsersList.value
    vm._registeredUsersList.value = prevList.filter { u -> u["id"]?.toString() != cleanId }
    vm.db.collection("registered_users").document(cleanId).delete()
        .addOnSuccessListener {
            vm.db.collection("users").document(cleanId).delete()
                .addOnFailureListener { /* Optional mirror doc may not exist */ }
            vm.mainViewModel.triggerNotification("🗑️ تم حذف حساب المستخدم $userName من القاعدة بنجاح.")
        }
        .addOnFailureListener { err ->
            vm._registeredUsersList.value = prevList
            vm.mainViewModel.triggerNotification("❌ تعذر حذف حساب المستخدم $userName: ${err.localizedMessage ?: "خطأ في الاتصال"}")
        }
}

internal fun checkAndGetDuplicateAccountTypeOp(
    vm: AdminViewModel,
    phone: String,
    excludeId: String
): String? {
    val cleanInput = phone.trim().replace(" ", "").replace("+", "")
    if (cleanInput.isEmpty()) return null

    val dupProvider = vm.mainViewModel.homeViewModel._providers.value.any {
        !it.isDeleted && it.phone.trim().replace(" ", "").replace("+", "") == cleanInput && it.id != excludeId
    }
    if (dupProvider) return "مقدم خدمة نشط (فني)"

    val dupPendingProvider = vm._pendingProviders.value.any {
        it.status == "PENDING" && it.phone.trim().replace(" ", "").replace("+", "") == cleanInput && it.id != excludeId
    }
    if (dupPendingProvider) return "طلب انضمام فني قيد المراجعة"

    val dupStore = vm._stores.value.any {
        !it.isDeleted && it.phone.trim().replace(" ", "").replace("+", "") == cleanInput && it.id != excludeId
    }
    if (dupStore) return "محل أو متجر تجاري مسجل"

    val dupProp = vm._properties.value.any {
        !it.isDeleted && it.phone.trim().replace(" ", "").replace("+", "") == cleanInput && it.id != excludeId
    }
    if (dupProp) return "إعلان عقاري مدرج"

    return null
}

internal fun loadPendingRequestsOp(vm: AdminViewModel) {
    if (!AdminSecurityManager.isStaffRole(vm.adminRole.value)) return
    vm.db.collection("join_requests")
        .get()
        .addOnSuccessListener { snap ->
            val list = snap.documents.mapNotNull { doc ->
                try {
                    val req = doc.toObject(JoinRequestEntity::class.java)
                    if (req != null) {
                        val sectionName = when (req.type.uppercase()) {
                            "PROVIDER" -> "فني / مهني"
                            "STORE" -> "متجر / معرض"
                            "RESTAURANT" -> "مطعم / كافيه"
                            "MEDICAL" -> "مركز طبي / عيادة"
                            "PROPERTY" -> "عقار / أرض"
                            "JOB" -> "وظيفة / شاغر"
                            "CLIENT" -> "مستخدم عادي"
                            else -> req.type
                        }
                        PendingRequest(
                            id = req.id,
                            name = req.fullName,
                            phone = req.phone,
                            section = sectionName,
                            city = req.city,
                            details = "الفئة: ${req.categoryName} • الحي: ${req.neighborhood}",
                            status = req.status,
                            createdAt = req.submittedAt
                        )
                    } else null
                } catch (_: Exception) {
                    null
                }
            }
            vm._pendingRequestsState.value = list
        }
        .addOnFailureListener { err ->
            com.example.utils.SafeLog.error("AdminUsersModeration", "loadPendingRequestsOp failed: ${err.message}")
            val fsErr = err as? com.google.firebase.firestore.FirebaseFirestoreException
            if (fsErr?.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED &&
                AdminSecurityManager.isCurrentStaffEmailUnverified()
            ) {
                vm.mainViewModel.triggerNotification("🔒 تعذر تحميل الطلبات لأن بريد الإدارة غير موثّق في Firebase.")
            }
        }
}

internal fun approveProviderRequestOp(
    vm: AdminViewModel,
    delegate: AdminRequestsAndUsersDelegate,
    requestId: String,
    onResult: ((Boolean) -> Unit)?
) {
    if (!AdminSecurityManager.hasSupervisorPermission(vm.adminRole.value)) {
        vm.mainViewModel.triggerNotification("⛔ غير مصرح: اعتماد الطلبات متاح للإدارة أو الإشراف فقط")
        onResult?.invoke(false)
        return
    }
    vm.db.collection("join_requests").document(requestId).get().addOnSuccessListener { snapshot ->
        val req = snapshot.toObject(JoinRequestEntity::class.java)
        if (req != null) {
            val requestProfession = when (req.type.uppercase()) {
                "MALL" -> "MALL_OWNER"
                "STORE", "RESTAURANT", "MEDICAL" -> "STORE_OWNER"
                "PROPERTY" -> "PROPERTY_OWNER"
                "JOB" -> "JOB_POSTER"
                "JOB_SEEKER" -> "JOB_SEEKER"
                "CLIENT" -> "CLIENT"
                else -> "PROVIDER"
            }
            val resolvedName = req.fullName.ifBlank { req.businessName }.ifBlank { req.propertyTitle }.ifBlank { req.jobTitle }
            val pendingProvider = PendingProviderEntity(
                id = req.id.ifBlank { snapshot.id },
                name = resolvedName,
                phone = req.phone,
                categoryId = req.categoryId.ifBlank { req.type },
                area = req.city,
                localNeighborhood = req.neighborhood.ifBlank { req.area },
                status = "PENDING",
                idPhotoBase64 = req.idCardImage,
                selfiePhotoBase64 = req.profileImage.ifBlank { req.logoImage },
                workPhotosBase64 = req.workImages,
                customCategoryName = req.categoryName,
                profession = requestProfession,
                passwordHash = req.passwordHash,
                providerType = requestProfession,
                gpsCoords = snapshot.getString("gpsCoords") ?: "",
                latitude = snapshot.getDouble("latitude") ?: 0.0,
                longitude = snapshot.getDouble("longitude") ?: 0.0,
                experienceYears = snapshot.getString("experienceYears") ?: "",
                qualification = snapshot.getString("qualification") ?: "",
                description = snapshot.getString("description") ?: "",
                productAttachmentsJson = snapshot.getString("productAttachmentsJson") ?: ""
            )
            delegate.approveRequest(pendingProvider)
            loadPendingRequestsOp(vm)
            onResult?.invoke(true)
        } else {
            onResult?.invoke(false)
        }
    }.addOnFailureListener { err ->
        com.example.utils.SafeLog.error("AdminUsersModeration", "approveProviderRequestOp failed: ${err.message}")
        onResult?.invoke(false)
    }
}

internal fun rejectProviderRequestOp(
    vm: AdminViewModel,
    requestId: String,
    reason: String,
    onResult: ((Boolean) -> Unit)?
) {
    if (!AdminSecurityManager.hasSupervisorPermission(vm.adminRole.value)) {
        vm.mainViewModel.triggerNotification("⛔ غير مصرح: رفض الطلبات متاح للإدارة أو الإشراف فقط")
        onResult?.invoke(false)
        return
    }
    vm.db.collection("join_requests").document(requestId).update(
        mapOf(
            "status" to "REJECTED",
            "approvalStatus" to "REJECTED",
            "rejectionReason" to reason
        )
    ).addOnSuccessListener {
        vm.db.collection("pending_providers").document(requestId).set(
            mapOf(
                "status" to "REJECTED",
                "reason" to reason.ifBlank { "لم تستوفِ المستندات أو الشروط المطلوبة" },
                "updatedAt" to System.currentTimeMillis()
            ),
            com.google.firebase.firestore.SetOptions.merge()
        ).addOnFailureListener { /* Best effort mirror update */ }
        vm.recordAuditLog("REJECT_REQUEST", "تم رفض طلب الانضمام $requestId. السبب: $reason")
        loadPendingRequestsOp(vm)
        vm.mainViewModel.triggerNotification("🚫 تم رفض طلب الانضمام.")
        onResult?.invoke(true)
    }.addOnFailureListener { err ->
        vm.mainViewModel.triggerNotification("❌ تعذر رفض طلب الانضمام: ${err.localizedMessage ?: "خطأ في الاتصال"}")
        onResult?.invoke(false)
    }
}

internal fun blockUserOp(vm: AdminViewModel, userId: String, onResult: ((Boolean) -> Unit)?) {
    if (!AdminSecurityManager.hasAdminPermission(vm.adminRole.value)) {
        vm.mainViewModel.triggerNotification("❌ غير مصرح: يتطلب حظر المستخدم صلاحيات الإدارة")
        onResult?.invoke(false)
        return
    }
    val cleanId = userId.trim()
    if (cleanId.isBlank()) {
        onResult?.invoke(false)
        return
    }
    vm.db.collection("registered_users").document(cleanId).update("isBlocked", true)
        .addOnSuccessListener {
            vm.db.collection("users").document(cleanId).update("isBlocked", true)
            vm._registeredUsersList.value = vm._registeredUsersList.value.map { u ->
                if (u["id"]?.toString() == cleanId) u.toMutableMap().apply { put("isBlocked", true) } else u
            }
            vm.recordAuditLog("BLOCK_USER", "حظر المستخدم $cleanId")
            vm.mainViewModel.triggerNotification("🚫 تم حظر المستخدم بنجاح.")
            onResult?.invoke(true)
        }
        .addOnFailureListener {
            vm.db.collection("users").document(cleanId).update("isBlocked", true)
                .addOnSuccessListener {
                    vm._registeredUsersList.value = vm._registeredUsersList.value.map { u ->
                        if (u["id"]?.toString() == cleanId) u.toMutableMap().apply { put("isBlocked", true) } else u
                    }
                    vm.recordAuditLog("BLOCK_USER", "حظر المستخدم $cleanId")
                    vm.mainViewModel.triggerNotification("🚫 تم حظر المستخدم بنجاح.")
                    onResult?.invoke(true)
                }
                .addOnFailureListener { onResult?.invoke(false) }
        }
}

internal fun unblockUserOp(vm: AdminViewModel, userId: String, onResult: ((Boolean) -> Unit)?) {
    if (!AdminSecurityManager.hasAdminPermission(vm.adminRole.value)) {
        vm.mainViewModel.triggerNotification("❌ غير مصرح: يتطلب إلغاء حظر المستخدم صلاحيات الإدارة")
        onResult?.invoke(false)
        return
    }
    val cleanId = userId.trim()
    if (cleanId.isBlank()) {
        onResult?.invoke(false)
        return
    }
    vm.db.collection("registered_users").document(cleanId).update("isBlocked", false)
        .addOnSuccessListener {
            vm.db.collection("users").document(cleanId).update("isBlocked", false)
            vm._registeredUsersList.value = vm._registeredUsersList.value.map { u ->
                if (u["id"]?.toString() == cleanId) u.toMutableMap().apply { put("isBlocked", false) } else u
            }
            vm.recordAuditLog("UNBLOCK_USER", "إلغاء حظر المستخدم $cleanId")
            vm.mainViewModel.triggerNotification("✅ تم إلغاء حظر المستخدم.")
            onResult?.invoke(true)
        }
        .addOnFailureListener {
            vm.db.collection("users").document(cleanId).update("isBlocked", false)
                .addOnSuccessListener {
                    vm._registeredUsersList.value = vm._registeredUsersList.value.map { u ->
                        if (u["id"]?.toString() == cleanId) u.toMutableMap().apply { put("isBlocked", false) } else u
                    }
                    vm.recordAuditLog("UNBLOCK_USER", "إلغاء حظر المستخدم $cleanId")
                    vm.mainViewModel.triggerNotification("✅ تم إلغاء حظر المستخدم.")
                    onResult?.invoke(true)
                }
                .addOnFailureListener { onResult?.invoke(false) }
        }
}

internal fun deleteUserOp(vm: AdminViewModel, userId: String, onResult: ((Boolean) -> Unit)?) {
    if (!AdminSecurityManager.hasAdminPermission(vm.adminRole.value)) {
        vm.mainViewModel.triggerNotification("❌ غير مصرح: يتطلب حذف المستخدم صلاحيات الإدارة")
        onResult?.invoke(false)
        return
    }
    val cleanId = userId.trim()
    if (cleanId.isBlank()) {
        onResult?.invoke(false)
        return
    }
    vm.db.collection("registered_users").document(cleanId).delete()
        .addOnSuccessListener {
            vm.db.collection("users").document(cleanId).delete()
            vm._registeredUsersList.value = vm._registeredUsersList.value.filter { u -> u["id"]?.toString() != cleanId }
            vm.recordAuditLog("DELETE_USER", "حذف المستخدم $cleanId")
            vm.mainViewModel.triggerNotification("🗑️ تم حذف حساب المستخدم بنجاح.")
            onResult?.invoke(true)
        }
        .addOnFailureListener {
            vm.db.collection("users").document(cleanId).delete()
                .addOnSuccessListener {
                    vm._registeredUsersList.value = vm._registeredUsersList.value.filter { u -> u["id"]?.toString() != cleanId }
                    vm.recordAuditLog("DELETE_USER", "حذف المستخدم $cleanId")
                    vm.mainViewModel.triggerNotification("🗑️ تم حذف حساب المستخدم بنجاح.")
                    onResult?.invoke(true)
                }
                .addOnFailureListener { onResult?.invoke(false) }
        }
}
