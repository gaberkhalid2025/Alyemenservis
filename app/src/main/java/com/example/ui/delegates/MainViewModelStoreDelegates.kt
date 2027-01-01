package com.example.ui

import androidx.lifecycle.viewModelScope
import com.example.data.StoreEntity
import kotlinx.coroutines.launch
import java.util.UUID

fun MainViewModel.updateStoreEntity(store: StoreEntity) {
    val isStaff = com.example.utils.AdminSecurityManager.hasSupervisorPermission(adminRole.value)
    val now = System.currentTimeMillis()
    val updatedStore = store.copy(updatedAt = now)
    val onSaved: () -> Unit = {
        _stores.value = _stores.value.map { if (it.id == updatedStore.id) updatedStore else it }
        if (selectedStore?.id == updatedStore.id) selectedStore = updatedStore
        val isMall = updatedStore.sectionId.contains("mall", ignoreCase = true) ||
            updatedStore.name.contains("مول") ||
            updatedStore.categoryId.contains("مول")
        if (isMall) {
            com.example.data.repositories.MallRepository.invalidateCache(updatedStore.id)
            val mallSync = mutableMapOf<String, Any>(
                "name" to updatedStore.name,
                "phone" to updatedStore.phone,
                "cityId" to updatedStore.cityId,
                "localNeighborhood" to updatedStore.localNeighborhood,
                "description" to updatedStore.description,
                "coverImage" to updatedStore.coverImage,
                "logoImage" to updatedStore.logoImage,
                "latitude" to updatedStore.latitude,
                "longitude" to updatedStore.longitude,
                "isOpen" to updatedStore.isOpen,
                "updatedAt" to now
            )
            if (isStaff) mallSync["isActive"] = updatedStore.isActive
            db.collection("malls").document(updatedStore.id)
                .set(mallSync, com.google.firebase.firestore.SetOptions.merge())
        }
        applyFilters()
        triggerNotification("✅ تم تحديث بيانات المتجر بنجاح")
    }
    viewModelScope.launch {
        if (isStaff) {
            adminViewModel.crud.saveEntity(
                collection = "stores",
                id = updatedStore.id,
                data = updatedStore,
                onSuccess = onSaved,
                onError = { e ->
                    triggerNotification("❌ تعذر تحديث بيانات المتجر: ${e.localizedMessage ?: "خطأ في الاتصال"}")
                }
            )
        } else {
            val ownerUpdate = mapOf<String, Any?>(
                "name" to updatedStore.name,
                "description" to updatedStore.description,
                "phone" to updatedStore.phone,
                "categoryId" to updatedStore.categoryId,
                "cityId" to updatedStore.cityId,
                "localNeighborhood" to updatedStore.localNeighborhood,
                "coverImage" to updatedStore.coverImage,
                "logoImage" to updatedStore.logoImage,
                "workingHours" to updatedStore.workingHours,
                "latitude" to updatedStore.latitude,
                "longitude" to updatedStore.longitude,
                "images" to updatedStore.images,
                "productAttachmentsJson" to updatedStore.productAttachmentsJson,
                "specialOffersJson" to updatedStore.specialOffersJson,
                "commercialRegisterNo" to updatedStore.commercialRegisterNo,
                "medicalLicenseNo" to updatedStore.medicalLicenseNo,
                "isOpen" to updatedStore.isOpen,
                "updatedAt" to now
            )
            adminViewModel.crud.updateFields(
                collection = "stores",
                id = updatedStore.id,
                fields = ownerUpdate,
                onSuccess = onSaved,
                onError = { e ->
                    triggerNotification("❌ تعذر تحديث بيانات المتجر: ${e.localizedMessage ?: "خطأ في الاتصال"}")
                }
            )
        }
    }
}

fun MainViewModel.toggleBlockStore(storeId: String) {
    val store = _stores.value.find { it.id == storeId }
    if (store != null) {
        adminViewModel.toggleStoreBlocked(storeId, !store.isBlocked)
    } else if (storeId.isNotBlank()) {
        db.collection("stores").document(storeId).get().addOnSuccessListener { doc ->
            if (doc != null && doc.exists()) {
                val currentlyBlocked = doc.getBoolean("isBlocked") == true || doc.getBoolean("blocked") == true
                adminViewModel.toggleStoreBlocked(storeId, !currentlyBlocked)
            }
        }
    }
}

fun MainViewModel.addNewStore(
    name: String,
    phone: String,
    cityId: String,
    localNeighborhood: String,
    categoryId: String,
    coverImage: String,
    workingHours: String
) {
    val newStore = StoreEntity(
        id = UUID.randomUUID().toString(),
        name = name,
        phone = phone,
        cityId = cityId,
        localNeighborhood = localNeighborhood,
        categoryId = categoryId,
        coverImage = coverImage,
        workingHours = workingHours,
        isApproved = true,
        createdAt = System.currentTimeMillis()
    )
    adminViewModel.saveStore(newStore)
}

fun MainViewModel.setStoreBlocked(storeId: String, isBlocked: Boolean, reason: String = "") =
    adminViewModel.setStoreBlocked(storeId, isBlocked, reason)
