package com.example.ui.viewmodels

import com.example.data.StoreEntity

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
