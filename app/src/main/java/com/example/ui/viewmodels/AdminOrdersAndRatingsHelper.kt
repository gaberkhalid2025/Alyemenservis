package com.example.ui.viewmodels

import androidx.lifecycle.viewModelScope
import com.example.data.OrderEntity
import com.example.data.RatingEntity
import com.example.utils.AdminSecurityManager
import com.example.utils.SafeLog
import com.example.utils.TrustedBackendClient
import kotlinx.coroutines.launch

internal fun placeOrderOp(vm: AdminViewModel, order: OrderEntity) {
    val targetId = vm.db.collection("orders").document().id
    val cleanPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(order.customerPhone)
    if (cleanPhone.isBlank() && order.customerPhone.isBlank()) {
        vm.mainViewModel.triggerNotification("⚠️ يرجى إدخال رقم الهاتف لإتمام الطلب")
        return
    }
    val finalOrder = order.copy(
        id = targetId,
        customerPhone = cleanPhone.ifBlank { order.customerPhone },
        timestamp = if (order.timestamp > 0L) order.timestamp else System.currentTimeMillis()
    )
    vm.db.collection("orders").document(targetId).set(finalOrder).addOnSuccessListener {
        vm.mainViewModel.triggerNotification("🛍️ تم تسجيل طلبك بنجاح! رقم الطلب: ${targetId.take(6)}")
    }.addOnFailureListener {
        vm.mainViewModel.triggerNotification("❌ تعذر حفظ الطلب، يرجى التحقق من الاتصال")
    }
}

internal fun updateOrderStatusOp(vm: AdminViewModel, orderId: String, status: String) {
    val cleanId = orderId.trim()
    if (cleanId.isBlank()) return
    val currentRole = vm.adminRole.value.uppercase()
    val isStaff = currentRole in setOf("OWNER", "ADMIN", "MAIN_ADMIN", "SUPER_ADMIN", "SUPERVISOR")
    val currentUid = vm.firebaseAuth.currentUser?.uid ?: ""
    val authVm = vm.getAuthViewModel?.invoke()
    val currentPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(
        authVm?.currentUserPhone?.value ?: vm.firebaseAuth.currentUser?.phoneNumber ?: ""
    )

    vm.db.collection("orders").document(cleanId).get().addOnSuccessListener { snap ->
        val order = snap.toObject(OrderEntity::class.java)
        if (order != null) {
            val isStoreOwner = currentUid.isNotBlank() && order.storeId == currentUid
            val isCust = currentPhone.isNotBlank() && currentPhone == com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(order.customerPhone)
            if (!isStaff && !isStoreOwner) {
                if (isCust && status.uppercase() == "CANCELLED" && (order.status.isEmpty() || order.status.uppercase() == "PENDING")) {
                    // allowed customer cancellation
                } else {
                    vm.mainViewModel.triggerNotification("⛔ غير مصرح: تعديل حالة الطلب متاح للمتجر أو الإدارة فقط")
                    return@addOnSuccessListener
                }
            }
            vm.db.collection("orders").document(cleanId).update("status", status)
                .addOnSuccessListener {
                    vm.mainViewModel.triggerNotification("📦 تم تحديث حالة الطلب إلى $status")
                }
        }
    }
}

internal fun deleteOrderOp(vm: AdminViewModel, orderId: String) {
    val cleanId = orderId.trim()
    if (cleanId.isBlank()) return
    val currentRole = vm.adminRole.value.uppercase()
    val isStaff = currentRole in setOf("OWNER", "ADMIN", "MAIN_ADMIN", "SUPER_ADMIN", "SUPERVISOR")
    val authVm = vm.getAuthViewModel?.invoke()
    val currentPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(
        authVm?.currentUserPhone?.value ?: vm.firebaseAuth.currentUser?.phoneNumber ?: ""
    )

    vm.db.collection("orders").document(cleanId).get().addOnSuccessListener { snap ->
        val order = snap.toObject(OrderEntity::class.java)
        if (order != null) {
            val orderPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(order.customerPhone)
            if (!isStaff && (currentPhone.isBlank() || currentPhone != orderPhone)) {
                vm.mainViewModel.triggerNotification("⛔ غير مصرح: لا تملك صلاحية حذف هذا الطلب")
                return@addOnSuccessListener
            }
        }
        vm.db.collection("orders").document(cleanId).delete().addOnSuccessListener {
            vm.mainViewModel.triggerNotification("🗑️ تم حذف الطلب بنجاح.")
        }.addOnFailureListener {
            vm.mainViewModel.triggerNotification("❌ تعذر حذف الطلب من السحابة.")
        }
    }
}

internal fun deleteAllOrdersOp(vm: AdminViewModel, customerPhone: String) {
    val cleanPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(customerPhone).ifBlank { customerPhone.trim() }
    val authVm = vm.getAuthViewModel?.invoke()
    val currentPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(
        authVm?.currentUserPhone?.value ?: vm.firebaseAuth.currentUser?.phoneNumber ?: ""
    )
    val currentRole = vm.adminRole.value.uppercase()
    val isStaff = currentRole in setOf("OWNER", "ADMIN", "MAIN_ADMIN", "SUPER_ADMIN", "SUPERVISOR")
    if (!isStaff && (currentPhone.isBlank() || currentPhone != cleanPhone)) {
        vm.mainViewModel.triggerNotification("⛔ غير مصرح: لا يمكنك حذف طلبات هاتف آخر.")
        return
    }

    vm.db.collection("orders")
        .whereEqualTo("customerPhone", cleanPhone)
        .limit(450)
        .get()
        .addOnSuccessListener { querySnapshot ->
            val docs = querySnapshot.documents
            if (docs.isEmpty()) {
                vm.mainViewModel.triggerNotification("🗑️ لا توجد طلبات لحذفها.")
                return@addOnSuccessListener
            }
            val chunks = docs.chunked(450)
            chunks.forEachIndexed { idx, chunk ->
                val batch = vm.db.batch()
                for (doc in chunk) {
                    batch.delete(doc.reference)
                }
                batch.commit().addOnSuccessListener {
                    if (idx == chunks.lastIndex) {
                        vm.mainViewModel.triggerNotification("🗑️ تم حذف جميع الطلبات بنجاح.")
                    }
                }.addOnFailureListener { err ->
                    vm.mainViewModel.triggerNotification("❌ تعذر حذف بعض الطلبات: ${err.localizedMessage ?: "خطأ في الصلاحيات"}")
                }
            }
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ تعذر جلب الطلبات للحذف: ${err.localizedMessage ?: "خطأ في الاتصال"}")
        }
}

internal fun addRatingOp(vm: AdminViewModel, rating: RatingEntity) {
    val targetId = if (rating.id.isBlank()) vm.db.collection("ratings").document().id else rating.id
    val finalRating = rating.copy(id = targetId)
    val currentList = vm.appState._ratings.value.toMutableList()
    currentList.removeAll { it.id == targetId }
    currentList.add(0, finalRating)
    vm.appState._ratings.value = currentList

    vm.db.collection("ratings").document(targetId).set(finalRating)
        .addOnSuccessListener {
            vm.mainViewModel.triggerNotification("⭐ شكراً لتقييمك! تم إرسال تقييمك بنجاح.")
            recalculateTargetRatingOp(vm, rating.targetId, rating.targetType)
        }
        .addOnFailureListener { err ->
            vm.appState._ratings.value = vm.appState._ratings.value.filterNot { it.id == targetId }
            vm.mainViewModel.triggerNotification("❌ تعذر حفظ التقييم: ${err.localizedMessage ?: "تحقق من الصلاحيات"}")
        }
}

internal fun addRatingReplyOp(vm: AdminViewModel, ratingId: String, replyText: String) {
    val isStaff = AdminSecurityManager.hasSupervisorPermission(vm.adminRole.value)
    val fbUser = vm.firebaseAuth.currentUser
    if (!isStaff && (fbUser == null || fbUser.isAnonymous)) {
        vm.mainViewModel.triggerNotification("⛔ غير مصرح: الرد على التقييمات يتطلب تسجيل الدخول")
        return
    }
    val updates = mapOf(
        "reply" to replyText,
        "replyTimestamp" to System.currentTimeMillis()
    )
    vm.db.collection("ratings").document(ratingId).update(updates)
        .addOnSuccessListener {
            vm.mainViewModel.triggerNotification("✅ تم إضافة الرد على التعليق بنجاح!")
        }
        .addOnFailureListener {
            vm.mainViewModel.triggerNotification("❌ فشل إضافة الرد: ${it.message}")
        }
}

internal fun deleteRatingOp(vm: AdminViewModel, ratingId: String) {
    if (!requireCatalogStaff(vm, "حذف التقييم")) return
    vm.appState._ratings.value = vm.appState._ratings.value.filter { it.id != ratingId }
    vm.db.collection("ratings").document(ratingId).get().addOnSuccessListener { snap ->
        val rating = snap.toObject(RatingEntity::class.java)
        if (rating != null) {
            vm.db.collection("ratings").document(ratingId).delete().addOnSuccessListener {
                recalculateTargetRatingOp(vm, rating.targetId, rating.targetType)
            }
        }
    }
}

internal fun approveRatingOp(vm: AdminViewModel, ratingId: String, isApproved: Boolean) {
    if (!requireCatalogStaff(vm, "اعتماد التقييم")) return
    vm.db.collection("ratings").document(ratingId).get().addOnSuccessListener { snap ->
        val rating = snap.toObject(RatingEntity::class.java)
        if (rating != null) {
            vm.db.collection("ratings").document(ratingId).set(rating.copy(isApproved = isApproved))
        }
    }
}

internal fun submitRatingEntityOp(
    vm: AdminViewModel,
    ratingEntity: RatingEntity,
    onError: ((String) -> Unit)? = null,
    onComplete: () -> Unit
) {
    val previousList = vm.appState._ratings.value
    val currentList = previousList.toMutableList()
    currentList.removeAll { it.id == ratingEntity.id }
    currentList.add(0, ratingEntity)
    vm.appState._ratings.value = currentList

    vm.db.collection("ratings").document(ratingEntity.id).set(ratingEntity)
        .addOnSuccessListener {
            recalculateTargetRatingOp(vm, ratingEntity.targetId, ratingEntity.targetType)
            onComplete()
        }
        .addOnFailureListener { err ->
            vm.appState._ratings.value = previousList
            SafeLog.warnHandled("AdminOrdersAndRatingsHelper", err)
            if (onError != null) {
                onError(err.localizedMessage ?: "تعذر حفظ التقييم، يرجى المحاولة مجدداً")
            } else {
                vm.triggerToast("❌ تعذر حفظ التقييم: ${err.localizedMessage ?: "خطأ في الاتصال"}")
            }
        }
}

private fun applyLocalRatingSummary(
    vm: AdminViewModel,
    targetId: String,
    targetType: String,
    avg: Float,
    count: Int
) {
    if (targetType.equals("PROVIDER", ignoreCase = true) ||
        targetType.equals("TECHNICIAN", ignoreCase = true)
    ) {
        val provList = vm.mainViewModel.homeViewModel.providers.value.toMutableList()
        val pIdx = provList.indexOfFirst { it.id == targetId }
        if (pIdx >= 0) {
            provList[pIdx] = provList[pIdx].copy(rating = avg, numReviews = count)
            vm.mainViewModel.homeViewModel._providers.value = provList
        }
    } else if (
        targetType.equals("STORE", ignoreCase = true) ||
        targetType.equals("RESTAURANT", ignoreCase = true) ||
        targetType.equals("MEDICAL", ignoreCase = true)
    ) {
        val sList = vm.stores.value.toMutableList()
        val sIdx = sList.indexOfFirst { it.id == targetId }
        if (sIdx >= 0) {
            sList[sIdx] = sList[sIdx].copy(rating = avg, numReviews = count)
            vm._stores.value = sList
        }
    } else if (targetType.equals("PROPERTY", ignoreCase = true)) {
        val pList = vm.properties.value.toMutableList()
        val propIdx = pList.indexOfFirst { it.id == targetId }
        if (propIdx >= 0) {
            pList[propIdx] = pList[propIdx].copy(rating = avg, numReviews = count)
            vm._properties.value = pList
        }
    }
}

internal fun recalculateTargetRatingOp(vm: AdminViewModel, targetId: String, targetType: String) {
    val currentRole = vm.adminRole.value.uppercase()
    val canDirectWriteProtectedEntity = currentRole in setOf("OWNER", "ADMIN", "MAIN_ADMIN", "SUPER_ADMIN", "SUPERVISOR")

    if (!canDirectWriteProtectedEntity) {
        val fbUser = vm.firebaseAuth.currentUser
        if (fbUser == null || fbUser.isAnonymous) return
        vm.viewModelScope.launch {
            TrustedBackendClient.recalculateTargetRating(targetId, targetType)
                .onSuccess { json ->
                    val avg = json.optDouble("rating", 0.0).toFloat().coerceIn(0f, 5f)
                    val count = json.optInt("numReviews", 0).coerceAtLeast(0)
                    applyLocalRatingSummary(vm, targetId, targetType, avg, count)
                }
                .onFailure { err ->
                    SafeLog.warnHandled("AdminOrdersAndRatingsHelper", err)
                }
        }
        return
    }

    vm.db.collection("ratings").whereEqualTo("targetId", targetId).limit(200).get()
        .addOnSuccessListener { snapshot ->
            val ratingsList = snapshot.documents
                .mapNotNull { it.toObject(RatingEntity::class.java) }
                .filter { it.isApproved }
            val count = ratingsList.size
            val avg = if (count > 0) (ratingsList.map { it.rating }.sum() / count).coerceIn(1.0f, 5.0f) else 0f
            val now = System.currentTimeMillis()
            val ratingUpdate = mapOf(
                "rating" to avg,
                "averageRating" to avg,
                "numReviews" to count,
                "reviewsCount" to count,
                "updatedAt" to now
            )

            if (targetType.equals("PROVIDER", ignoreCase = true) ||
                targetType.equals("TECHNICIAN", ignoreCase = true)
            ) {
                vm.db.collection("providers").document(targetId).update(ratingUpdate)
                com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
            } else if (
                targetType.equals("STORE", ignoreCase = true) ||
                targetType.equals("RESTAURANT", ignoreCase = true) ||
                targetType.equals("MEDICAL", ignoreCase = true)
            ) {
                vm.db.collection("stores").document(targetId).update(ratingUpdate)
                com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "stores")
            } else if (targetType.equals("PROPERTY", ignoreCase = true)) {
                vm.db.collection("properties").document(targetId).update(ratingUpdate)
                com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")
            }
            applyLocalRatingSummary(vm, targetId, targetType, avg, count)
        }
}
