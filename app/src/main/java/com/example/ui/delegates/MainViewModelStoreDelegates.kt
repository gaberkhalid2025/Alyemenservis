package com.example.ui

import androidx.lifecycle.viewModelScope
import com.example.data.StoreEntity
import kotlinx.coroutines.launch
import java.util.UUID

fun MainViewModel.updateStoreEntity(store: StoreEntity) {
    viewModelScope.launch {
        adminViewModel.crud.saveEntity(
            collection = "stores",
            id = store.id,
            data = store,
            onSuccess = {
                _stores.value = _stores.value.map { if (it.id == store.id) store else it }
                if (selectedStore?.id == store.id) selectedStore = store
                val isMall = store.sectionId.contains("mall", ignoreCase = true) ||
                    store.name.contains("مول") ||
                    store.categoryId.contains("مول")
                if (isMall) {
                    com.example.data.repositories.MallRepository.invalidateCache(store.id)
                    val mallSync = mapOf(
                        "name" to store.name,
                        "phone" to store.phone,
                        "cityId" to store.cityId,
                        "localNeighborhood" to store.localNeighborhood,
                        "description" to store.description,
                        "coverImage" to store.coverImage,
                        "logoImage" to store.logoImage,
                        "latitude" to store.latitude,
                        "longitude" to store.longitude,
                        "isActive" to store.isActive,
                        "updatedAt" to System.currentTimeMillis()
                    )
                    db.collection("malls").document(store.id)
                        .set(mallSync, com.google.firebase.firestore.SetOptions.merge())
                }
                applyFilters()
                triggerNotification("✅ تم تحديث بيانات المتجر بنجاح")
            },
            onError = { e ->
                triggerNotification("❌ تعذر تحديث بيانات المتجر: ${e.localizedMessage ?: "خطأ في الاتصال"}")
            }
        )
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
