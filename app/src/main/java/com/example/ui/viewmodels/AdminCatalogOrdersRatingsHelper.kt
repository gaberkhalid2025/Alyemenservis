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

internal fun requireCatalogStaff(vm: AdminViewModel, label: String): Boolean {
    if (!AdminSecurityManager.hasSupervisorPermission(vm.adminRole.value)) {
        vm.mainViewModel.triggerNotification("⛔ غير مصرح: $label متاح للإدارة أو الإشراف فقط")
        return false
    }
    return true
}

private fun resolveOwnedApprovedCatalogEntityId(vm: AdminViewModel): String? {
    val fbUser = vm.firebaseAuth.currentUser ?: return null
    if (fbUser.isAnonymous) return null
    val authVm = vm.getAuthViewModel?.invoke()
    val currentUid = authVm?.currentUserId?.value ?: fbUser.uid
    val currentPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(
        authVm?.currentUserPhone?.value ?: fbUser.phoneNumber ?: ""
    )
    val ownedStore = vm._stores.value.firstOrNull { store ->
        store.isApproved && !store.isDeleted && (
            store.ownerId == currentUid ||
                store.id == currentUid ||
                (currentPhone.isNotBlank() && com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(store.phone) == currentPhone)
            )
    }
    if (ownedStore != null) return ownedStore.id
    val ownedProvider = vm.mainViewModel.homeViewModel._providers.value.firstOrNull { prov ->
        (prov.isApproved || prov.subscriptionStatus == "APPROVED") && !prov.isDeleted && (
            prov.id == currentUid ||
                (currentPhone.isNotBlank() && com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(prov.phone) == currentPhone)
            )
    }
    if (ownedProvider != null) return ownedProvider.id
    val ownedProperty = vm._properties.value.firstOrNull { prop ->
        prop.isApproved && !prop.isDeleted && (
            prop.ownerId == currentUid ||
                prop.id == currentUid ||
                (currentPhone.isNotBlank() && com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(prop.phone) == currentPhone)
            )
    }
    return ownedProperty?.id
}

private fun canManageStoreCatalogOrStaff(vm: AdminViewModel, storeId: String): Boolean {
    if (AdminSecurityManager.hasSupervisorPermission(vm.adminRole.value)) return true
    val fbUser = vm.firebaseAuth.currentUser ?: return false
    if (fbUser.isAnonymous) return false
    if (storeId.isBlank()) return resolveOwnedApprovedCatalogEntityId(vm) != null
    val authVm = vm.getAuthViewModel?.invoke()
    val currentUid = authVm?.currentUserId?.value ?: fbUser.uid
    val currentPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(
        authVm?.currentUserPhone?.value ?: fbUser.phoneNumber ?: ""
    )
    val matchingStore = vm._stores.value.find { it.id == storeId }
    val matchingProvider = vm.mainViewModel.homeViewModel._providers.value.find { it.id == storeId }
    val matchingProperty = vm._properties.value.find { it.id == storeId }
    val isUidMatch = currentUid.isNotBlank() && (
        storeId == currentUid ||
            matchingStore?.ownerId == currentUid ||
            matchingProvider?.id == currentUid ||
            matchingProperty?.ownerId == currentUid
    )
    val entityPhone = matchingStore?.phone ?: matchingProvider?.phone ?: matchingProperty?.phone ?: ""
    val isPhoneMatch = currentPhone.isNotBlank() && entityPhone.isNotBlank() &&
        com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(entityPhone) == currentPhone
    return isUidMatch || isPhoneMatch
}

internal fun saveProductOp(vm: AdminViewModel, product: ProductEntity) {
    val isStaff = AdminSecurityManager.hasSupervisorPermission(vm.adminRole.value)
    if (!canManageStoreCatalogOrStaff(vm, product.storeId)) {
        vm.mainViewModel.triggerNotification("⛔ غير مصرح: إدارة المنتجات متاحة فقط لأصحاب الصفحات المعتمدة أو الإدارة")
        return
    }
    val targetId = if (product.id.isEmpty()) vm.db.collection("products").document().id else product.id
    val currentUserId = vm.firebaseAuth.currentUser?.uid ?: ""
    val resolvedStoreId = product.storeId.ifBlank {
        resolveOwnedApprovedCatalogEntityId(vm).orEmpty().ifBlank { if (isStaff) currentUserId else "" }
    }
    if (resolvedStoreId.isBlank() && !isStaff) {
        vm.mainViewModel.triggerNotification("⛔ يلزم تحديد صفحة متجر أو مزود خدمة معتمد قبل إضافة المنتج")
        return
    }
    val resolvedOwnerId = product.ownerId.ifEmpty { currentUserId.ifEmpty { resolvedStoreId } }
    val localProduct = product.copy(
        id = targetId,
        storeId = resolvedStoreId,
        ownerId = resolvedOwnerId
    )

    val prevProducts = vm._products.value
    val currentProds = prevProducts.filter { it.id != targetId }.toMutableList()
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
                vm._products.value = prevProducts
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
        .addOnSuccessListener {
            vm.mainViewModel.homeViewModel._banners.value = vm.mainViewModel.homeViewModel._banners.value + banner
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "banners")
            vm.mainViewModel.triggerNotification("🖼️ تم إضافة إعلان جديد: $title")
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ فشل إضافة الإعلان: ${err.localizedMessage ?: "خطأ في الاتصال"}")
        }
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
    val batch = vm.db.batch()
    val now = System.currentTimeMillis()
    newOrderedList.forEachIndexed { index, banner ->
        batch.update(vm.db.collection("banners").document(banner.id), mapOf("order" to index + 1, "updatedAt" to now))
    }
    batch.commit()
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "banners")
            vm.mainViewModel.triggerNotification("✅ تم تحديث ترتيب البنرات")
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ فشل تحديث ترتيب البنرات: ${err.localizedMessage ?: "خطأ في الاتصال"}")
        }
}

