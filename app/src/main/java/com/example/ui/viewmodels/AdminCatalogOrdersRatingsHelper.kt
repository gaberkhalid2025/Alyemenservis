package com.example.ui.viewmodels

import androidx.lifecycle.viewModelScope
import com.example.data.BannerEntity
import com.example.data.OrderEntity
import com.example.data.ProductEntity
import com.example.data.PropertyEntity
import com.example.data.ProviderEntity
import com.example.data.RatingEntity
import com.example.data.StoreEntity
import com.example.data.models.Offer
import com.example.utils.AdminSecurityManager
import com.example.utils.FirebaseStorageUploader
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch
import java.util.UUID

private fun requireCatalogStaff(vm: AdminViewModel, label: String): Boolean {
    if (!AdminSecurityManager.hasSupervisorPermission(vm.adminRole.value)) {
        vm.mainViewModel.triggerNotification("⛔ غير مصرح: $label متاح للإدارة أو الإشراف فقط")
        return false
    }
    return true
}

private fun canManageStoreCatalogOrStaff(vm: AdminViewModel, storeId: String): Boolean {
    if (AdminSecurityManager.hasSupervisorPermission(vm.adminRole.value)) return true
    val fbUser = vm.firebaseAuth.currentUser ?: return false
    if (fbUser.isAnonymous) return false
    if (storeId.isBlank()) return true
    val authVm = vm.getAuthViewModel?.invoke()
    val currentUid = authVm?.currentUserId?.value ?: fbUser.uid
    val currentPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(
        authVm?.currentUserPhone?.value ?: fbUser.phoneNumber ?: ""
    )
    val matchingStore = vm._stores.value.find { it.id == storeId }
    return (currentUid.isNotBlank() && (storeId == currentUid || matchingStore?.ownerId == currentUid)) ||
        (currentPhone.isNotBlank() && matchingStore != null &&
            com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(matchingStore.phone) == currentPhone)
}

internal fun saveProductOp(vm: AdminViewModel, product: ProductEntity) {
    if (!canManageStoreCatalogOrStaff(vm, product.storeId)) {
        vm.mainViewModel.triggerNotification("⛔ غير مصرح: إدارة المنتجات متاحة لصاحب المتجر أو الإدارة فقط")
        return
    }
    val targetId = if (product.id.isEmpty()) vm.db.collection("products").document().id else product.id
    val currentUserId = vm.firebaseAuth.currentUser?.uid ?: ""
    val resolvedStoreId = product.storeId.ifEmpty { currentUserId }
    val resolvedOwnerId = product.ownerId.ifEmpty { currentUserId.ifEmpty { resolvedStoreId } }
    val localProduct = product.copy(
        id = targetId,
        storeId = resolvedStoreId,
        ownerId = resolvedOwnerId
    )

    val currentProds = vm._products.value.filter { it.id != targetId }.toMutableList()
    currentProds.add(localProduct)
    vm._products.value = currentProds

    vm.viewModelScope.launch {
        val ctx = vm.appContext
        val finalImg = if (ctx != null && product.imageUrl.isNotEmpty() && !product.imageUrl.startsWith("http")) {
            vm.resolveUploadImage(
                ctx,
                product.imageUrl,
                FirebaseStorageUploader.getStoreProductPath(resolvedStoreId.ifEmpty { "general" }, targetId)
            )
        } else product.imageUrl

        val finalProduct = product.copy(
            id = targetId,
            storeId = resolvedStoreId,
            ownerId = resolvedOwnerId,
            imageUrl = finalImg,
            updatedAt = System.currentTimeMillis()
        )
        vm.db.collection("products").document(targetId).set(finalProduct)
            .addOnSuccessListener {
                com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "products")
                vm.mainViewModel.triggerNotification("✅ تم حفظ المنتج بنجاح!")
            }
            .addOnFailureListener { err ->
                vm.mainViewModel.triggerNotification("❌ تعذر حفظ المنتج: ${err.localizedMessage ?: "خطأ في الاتصال"}")
            }
    }
}

internal fun deleteProductOp(vm: AdminViewModel, productId: String) {
    val existing = vm._products.value.find { it.id == productId }
    if (!canManageStoreCatalogOrStaff(vm, existing?.storeId.orEmpty())) {
        vm.mainViewModel.triggerNotification("⛔ غير مصرح: حذف المنتج متاح لصاحب المتجر أو الإدارة فقط")
        return
    }
    val now = System.currentTimeMillis()
    val prevProducts = vm._products.value
    vm._products.value = prevProducts.filter { it.id != productId }
    val onFail: (Exception) -> Unit = { err ->
        vm._products.value = prevProducts
        vm.mainViewModel.triggerNotification("❌ تعذر حذف المنتج: ${err.localizedMessage ?: "خطأ في الاتصال"}")
    }
    vm.db.collection("products").document(productId).get()
        .addOnSuccessListener { snapshot ->
            val product = snapshot.toObject(ProductEntity::class.java)
            val task = if (product != null) {
                vm.db.collection("products").document(productId).set(product.copy(isDeleted = true, updatedAt = now))
            } else {
                vm.db.collection("products").document(productId).update(mapOf("isDeleted" to true, "updatedAt" to now))
            }
            task.addOnSuccessListener {
                com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "products")
                vm.mainViewModel.triggerNotification("🗑️ تم حذف المنتج بنجاح")
            }.addOnFailureListener(onFail)
        }
        .addOnFailureListener(onFail)
}

internal fun updateProductPriceOp(vm: AdminViewModel, productId: String, newPrice: Double) {
    val existing = vm._products.value.find { it.id == productId }
    if (!canManageStoreCatalogOrStaff(vm, existing?.storeId.orEmpty())) {
        vm.mainViewModel.triggerNotification("⛔ غير مصرح: تعديل سعر المنتج متاح لصاحب المتجر أو الإدارة فقط")
        return
    }
    if (!newPrice.isFinite() || newPrice < 0.0) {
        vm.mainViewModel.triggerNotification("❌ قيمة السعر غير صالحة")
        return
    }
    val now = System.currentTimeMillis()
    if (existing != null) {
        val prevProducts = vm._products.value
        val updated = existing.copy(
            price = newPrice,
            oldPrice = if (existing.price != newPrice) existing.price else existing.oldPrice,
            updatedAt = now
        )
        vm._products.value = prevProducts.map { if (it.id == productId) updated else it }
        vm.db.collection("products").document(productId)
            .update("price", newPrice, "oldPrice", updated.oldPrice, "updatedAt", now)
            .addOnSuccessListener {
                com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "products")
                vm.mainViewModel.triggerNotification("⚡ تم تحديث السعر فورياً لجميع العملاء!")
            }
            .addOnFailureListener { err ->
                vm._products.value = prevProducts
                vm.mainViewModel.triggerNotification("❌ تعذر تحديث السعر: ${err.localizedMessage ?: "خطأ في الاتصال"}")
            }
    } else {
        vm.db.collection("products").document(productId).update("price", newPrice, "updatedAt", now)
            .addOnSuccessListener {
                com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "products")
            }
            .addOnFailureListener { err ->
                vm.mainViewModel.triggerNotification("❌ تعذر تحديث السعر: ${err.localizedMessage ?: "خطأ في الاتصال"}")
            }
    }
}

internal fun saveOfferOp(vm: AdminViewModel, offer: Offer) {
    if (!canManageStoreCatalogOrStaff(vm, offer.entityId)) {
        vm.mainViewModel.triggerNotification("⛔ غير مصرح: إدارة العروض متاحة لصاحب المتجر أو الإدارة فقط")
        return
    }
    val targetId = if (offer.id.isEmpty()) vm.db.collection("offers").document().id else offer.id
    val finalOffer = offer.copy(id = targetId, updatedAt = System.currentTimeMillis())

    val prevOffers = vm.mainViewModel.instantRequestViewModel._offers.value
    val currentList = prevOffers.filter { it.id != targetId }.toMutableList()
    currentList.add(finalOffer)
    vm.mainViewModel.instantRequestViewModel._offers.value = currentList

    vm.db.collection("offers").document(targetId).set(finalOffer)
        .addOnSuccessListener {
            vm.mainViewModel.triggerNotification("🎁 تم نشر العرض وتحديث الأسعار فورياً!")
        }
        .addOnFailureListener {
            vm.mainViewModel.instantRequestViewModel._offers.value = prevOffers
            vm.mainViewModel.triggerNotification("⚠️ فشل حفظ العرض: ${it.localizedMessage}")
        }
}

internal fun deleteOfferOp(vm: AdminViewModel, offerId: String) {
    val existing = vm.mainViewModel.instantRequestViewModel._offers.value.find { it.id == offerId }
    if (!canManageStoreCatalogOrStaff(vm, existing?.entityId.orEmpty())) {
        vm.mainViewModel.triggerNotification("⛔ غير مصرح: حذف العرض متاح لصاحب المتجر أو الإدارة فقط")
        return
    }
    val prevOffers = vm.mainViewModel.instantRequestViewModel._offers.value
    vm.mainViewModel.instantRequestViewModel._offers.value = prevOffers.filter { it.id != offerId }
    vm.db.collection("offers").document(offerId).delete()
        .addOnSuccessListener {
            vm.mainViewModel.triggerNotification("🗑️ تم حذف العرض بنجاح!")
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.instantRequestViewModel._offers.value = prevOffers
            vm.mainViewModel.triggerNotification("❌ تعذر حذف العرض: ${err.localizedMessage ?: "خطأ في الاتصال"}")
        }
}

internal fun toggleOfferStatusOp(vm: AdminViewModel, offerId: String, isActive: Boolean) {
    val existing = vm.mainViewModel.instantRequestViewModel._offers.value.find { it.id == offerId }
    if (!canManageStoreCatalogOrStaff(vm, existing?.entityId.orEmpty())) {
        vm.mainViewModel.triggerNotification("⛔ غير مصرح: تعديل حالة العرض متاح لصاحب المتجر أو الإدارة فقط")
        return
    }
    val prevOffers = vm.mainViewModel.instantRequestViewModel._offers.value
    vm.mainViewModel.instantRequestViewModel._offers.value = prevOffers.map {
        if (it.id == offerId) it.copy(isActive = isActive) else it
    }
    vm.db.collection("offers").document(offerId).update(
        "isActive", isActive,
        "updatedAt", System.currentTimeMillis()
    ).addOnFailureListener { err ->
        vm.mainViewModel.instantRequestViewModel._offers.value = prevOffers
        vm.mainViewModel.triggerNotification("❌ تعذر تحديث حالة العرض: ${err.localizedMessage ?: "خطأ في الاتصال"}")
    }
}

internal fun listenToOffersForEntityOp(
    vm: AdminViewModel,
    entityId: String,
    onResult: (List<Offer>) -> Unit
): ListenerRegistration = vm.db.collection("offers")
    .whereEqualTo("entityId", entityId)
    .limit(100)
    .addSnapshotListener { snapshot, error ->
        if (error == null && snapshot != null) {
            val fetched = snapshot.documents.mapNotNull { doc ->
                doc.toObject(Offer::class.java)?.copy(id = doc.id)
            }
            onResult(fetched)
        }
    }

internal fun listenToProductsForStoreOp(
    vm: AdminViewModel,
    storeId: String,
    onResult: (List<ProductEntity>) -> Unit
): ListenerRegistration = vm.db.collection("products")
    .whereEqualTo("storeId", storeId)
    .limit(100)
    .addSnapshotListener { snapshot, error ->
        if (error == null && snapshot != null) {
            val fetched = snapshot.documents.mapNotNull { doc ->
                val p = doc.toObject(ProductEntity::class.java)
                if (p != null && !p.isDeleted) p.copy(id = doc.id) else null
            }
            onResult(fetched)
        }
    }

internal fun addNewBannerOp(
    vm: AdminViewModel,
    title: String,
    url: String,
    redirect: String,
    type: String,
    size: String,
    duration: Int,
    displayTime: String
) {
    if (!requireCatalogStaff(vm, "إضافة البنرات")) return
    val banner = BannerEntity(
        id = UUID.randomUUID().toString(),
        title = title,
        url = url,
        redirectCategory = redirect,
        type = type,
        size = size,
        duration = duration,
        displayTime = displayTime,
        order = vm.mainViewModel.homeViewModel._banners.value.size + 1,
        updatedAt = System.currentTimeMillis()
    )
    vm.db.collection("banners").document(banner.id).set(banner)
    vm.mainViewModel.homeViewModel._banners.value = vm.mainViewModel.homeViewModel._banners.value + banner
    com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "banners")
    vm.mainViewModel.triggerNotification("🖼️ تم إضافة إعلان جديد: $title")
}

internal fun deleteBannerOp(vm: AdminViewModel, bannerId: String) {
    if (!requireCatalogStaff(vm, "حذف البنرات")) return
    vm.viewModelScope.launch {
        vm.runSafeFirestoreCall(
            operation = {
                vm.crud.deleteEntity("banners", bannerId, false)
                vm.mainViewModel.homeViewModel.deleteBanner(bannerId)
            },
            onSuccess = {
                vm.mainViewModel.triggerNotification("🗑️ تم حذف البنر")
            },
            onError = {
                vm.mainViewModel.triggerNotification("⚠️ تم حذف البنر محلياً، سيتم المزامنة تلقائياً")
            }
        )
    }
}

internal fun reorderBannersOp(vm: AdminViewModel, newOrderedList: List<BannerEntity>) {
    if (!requireCatalogStaff(vm, "ترتيب البنرات")) return
    vm.viewModelScope.launch {
        try {
            newOrderedList.forEachIndexed { index, banner ->
                vm.crud.updateFields("banners", banner.id, mapOf("order" to index + 1))
            }
            vm.mainViewModel.triggerNotification("✅ تم تحديث ترتيب البنرات")
        } catch (_: Exception) {
            vm.mainViewModel.triggerNotification("⚠️ تم تحديث الترتيب محلياً، سيتم المزامنة تلقائياً")
        }
    }
}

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

internal fun submitRatingEntityOp(vm: AdminViewModel, ratingEntity: RatingEntity, onComplete: () -> Unit) {
    val currentList = vm.appState._ratings.value.toMutableList()
    currentList.removeAll { it.id == ratingEntity.id }
    currentList.add(0, ratingEntity)
    vm.appState._ratings.value = currentList

    vm.db.collection("ratings").document(ratingEntity.id).set(ratingEntity)
        .addOnSuccessListener {
            recalculateTargetRatingOp(vm, ratingEntity.targetId, ratingEntity.targetType)
            onComplete()
        }
        .addOnFailureListener {
            recalculateTargetRatingOp(vm, ratingEntity.targetId, ratingEntity.targetType)
            onComplete()
        }
}

internal fun recalculateTargetRatingOp(vm: AdminViewModel, targetId: String, targetType: String) {
    vm.db.collection("ratings").whereEqualTo("targetId", targetId).limit(200).get()
        .addOnSuccessListener { snapshot ->
            val ratingsList = snapshot.documents.mapNotNull { it.toObject(RatingEntity::class.java) }
            val count = ratingsList.size
            val avg = if (count > 0) (ratingsList.map { it.rating }.sum() / count).coerceIn(1.0f, 5.0f) else 5.0f
            val currentRole = vm.adminRole.value.uppercase()
            val canDirectWriteProtectedEntity = currentRole in setOf("OWNER", "ADMIN", "MAIN_ADMIN", "SUPER_ADMIN", "SUPERVISOR")
            val fbUser = vm.firebaseAuth.currentUser
            val canUpdateRatingSummary = canDirectWriteProtectedEntity || (fbUser != null && !fbUser.isAnonymous)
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
                if (canUpdateRatingSummary) {
                    vm.db.collection("providers").document(targetId)
                        .update(ratingUpdate)
                    if (canDirectWriteProtectedEntity) {
                        com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
                    }
                }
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
                if (canUpdateRatingSummary) {
                    vm.db.collection("stores").document(targetId)
                        .update(ratingUpdate)
                    if (canDirectWriteProtectedEntity) {
                        com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "stores")
                    }
                }
                val sList = vm.stores.value.toMutableList()
                val sIdx = sList.indexOfFirst { it.id == targetId }
                if (sIdx >= 0) {
                    sList[sIdx] = sList[sIdx].copy(rating = avg, numReviews = count)
                    vm._stores.value = sList
                }
            } else if (targetType.equals("PROPERTY", ignoreCase = true)) {
                if (canUpdateRatingSummary) {
                    vm.db.collection("properties").document(targetId)
                        .update(ratingUpdate)
                    if (canDirectWriteProtectedEntity) {
                        com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")
                    }
                }
                val pList = vm.properties.value.toMutableList()
                val propIdx = pList.indexOfFirst { it.id == targetId }
                if (propIdx >= 0) {
                    pList[propIdx] = pList[propIdx].copy(rating = avg, numReviews = count)
                    vm._properties.value = pList
                }
            }
        }
}
