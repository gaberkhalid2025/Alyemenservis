package com.example.ui.viewmodels

import androidx.lifecycle.viewModelScope
import com.example.data.ProviderEntity
import com.example.data.sync.FirestoreDeltaSyncManager
import com.example.utils.FirebaseStorageUploader
import kotlinx.coroutines.launch
import java.util.UUID

internal fun AdminProvidersAndCatalogDelegate.addNewProviderImpl(
    name: String,
    phone: String,
    catId: String,
    area: String,
    price: Double,
    isVip: Boolean
) {
    if (!requireStaff("إضافة الفني يدوياً")) return
    val providerId = "prov_" + phone.trim().replace(" ", "").replace("+", "")
    val newP = ProviderEntity(
        id = providerId,
        name = name,
        phone = phone,
        categoryId = catId,
        area = area,
        isVip = isVip,
        subscriptionStatus = "APPROVED",
        isAvailable = true,
        cityId = "ye_san",
        localNeighborhood = area,
        previewPrice = price,
        rating = 0.0f,
        updatedAt = System.currentTimeMillis(),
        isApproved = true
    )
    vm.db.collection("providers").document(newP.id).set(newP)
        .addOnSuccessListener {
            val updated = vm.mainViewModel.homeViewModel._providers.value.filter { it.id != newP.id } + newP
            vm.mainViewModel.homeViewModel._providers.value = updated
            vm.appContext?.let { ctx ->
                runCatching {
                    com.example.data.LocalAppCacheManager.getShared(ctx).saveTypedCache(
                        key = "providers",
                        items = updated,
                        clazz = ProviderEntity::class.java,
                        version = 0L,
                        fullVersion = 0L,
                        syncedAt = System.currentTimeMillis()
                    )
                }
            }
            FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
            vm.mainViewModel.triggerNotification("✅ تم إضافة الفني $name وحفظه على السحابة بنجاح")
        }
        .addOnFailureListener { e ->
            com.example.utils.SafeLog.error("AdminProviders", "addNewProvider failed", e)
            vm.mainViewModel.triggerNotification("❌ فشل حفظ الفني $name: ${e.localizedMessage ?: "خطأ في الاتصال أو الصلاحيات"}")
        }
}

internal fun AdminProvidersAndCatalogDelegate.addNewProviderCustomImpl(
    name: String,
    phone: String,
    catId: String,
    street: String,
    cityId: String,
    profileImage: String,
    idCardImage: String,
    forensicImage: String,
    price: Double,
    isVip: Boolean
) {
    if (!requireStaff("إضافة فني مخصص")) return
    val provId = "prov_" + UUID.randomUUID().toString().take(6)
    val cleanProfile = profileImage.trim().takeUnless { it.startsWith("content://") || it.startsWith("file://") }.orEmpty()
    val cleanIdCard = idCardImage.trim().takeUnless { it.startsWith("content://") || it.startsWith("file://") }.orEmpty()
    val cleanForensic = forensicImage.trim().takeUnless { it.startsWith("content://") || it.startsWith("file://") }.orEmpty()
    val initialForensic = listOfNotNull(cleanForensic.takeIf { it.isNotBlank() && it.length < 300_000 })
    val newP = ProviderEntity(
        id = provId,
        name = name,
        phone = phone,
        categoryId = catId,
        area = street,
        localNeighborhood = street,
        cityId = cityId,
        profileImage = cleanProfile.ifEmpty { "https://cdn-icons-png.flaticon.com/512/147/147144.png" },
        coverImage = "https://img.freepik.com/free-photo/view-of-yemen_1150-12349.jpg",
        workPhotosBase64 = initialForensic,
        previewPrice = price,
        isVip = isVip,
        isVerified = true,
        isRecommended = true,
        subscriptionStatus = "APPROVED",
        isAvailable = true,
        rating = 0.0f,
        subscriptionExpiry = System.currentTimeMillis() + (30L * 24 * 60 * 60 * 1000),
        updatedAt = System.currentTimeMillis(),
        isApproved = true
    )
    vm.db.collection("providers").document(newP.id).set(newP)
        .addOnSuccessListener {
            val updated = vm.mainViewModel.homeViewModel._providers.value.filter { it.id != newP.id } + newP
            vm.mainViewModel.homeViewModel._providers.value = updated
            vm.appContext?.let { ctx ->
                runCatching {
                    com.example.data.LocalAppCacheManager.getShared(ctx).saveTypedCache(
                        key = "providers",
                        items = updated,
                        clazz = ProviderEntity::class.java,
                        version = 0L,
                        fullVersion = 0L,
                        syncedAt = System.currentTimeMillis()
                    )
                }
            }
            FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
            if (cleanForensic.isNotBlank() && cleanForensic.length >= 300_000) {
                vm.viewModelScope.launch {
                    val uploadedUrl = runCatching {
                        FirebaseStorageUploader.resolveBase64ToStorageUrl(
                            cleanForensic,
                            FirebaseStorageUploader.getPortfolioImagePath(provId),
                            maxSizeBytes = 250 * 1024L
                        )
                    }.getOrDefault("")
                    if (uploadedUrl.isNotBlank()) {
                        vm.db.collection("providers").document(provId)
                            .update(mapOf("workPhotosBase64" to listOf(uploadedUrl), "updatedAt" to System.currentTimeMillis()))
                        FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
                    }
                }
            }
            vm.mainViewModel.triggerNotification("✅ تم إضافة الفني $name وحفظه على السحابة بنجاح")
        }
        .addOnFailureListener { e ->
            com.example.utils.SafeLog.error("AdminProviders", "addNewProviderCustom failed", e)
            vm.mainViewModel.triggerNotification("❌ فشل حفظ الفني $name على السحابة: ${e.localizedMessage ?: "خطأ في الاتصال أو الصلاحيات"}")
        }
}

// ==========================================
// 🖼️ معرض أعمال الفني (Portfolio)
// ==========================================

internal fun AdminProvidersAndCatalogDelegate.updateProviderPortfolioImpl(providerId: String, images: List<String>) {
    if (!canEditProviderSelfOrStaff(providerId)) return
    vm.db.collection("providers").document(providerId)
        .update(mapOf("portfolioImages" to images, "updatedAt" to System.currentTimeMillis()))
        .addOnSuccessListener {
            FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
            vm.mainViewModel.triggerNotification("✅ تم تحديث معرض الأعمال بنجاح")
        }
        .addOnFailureListener { err ->
            com.example.utils.SafeLog.warnHandled("AdminProvidersAndCatalogDelegate", err)
            vm.mainViewModel.triggerNotification("❌ تعذر تحديث معرض الأعمال: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun AdminProvidersAndCatalogDelegate.addPortfolioImageImpl(providerId: String, imageBase64: String) {
    if (!canEditProviderSelfOrStaff(providerId)) return
    vm.viewModelScope.launch {
        try {
            val uploadedUrl = FirebaseStorageUploader.resolveBase64ToStorageUrl(
                imageBase64,
                FirebaseStorageUploader.getPortfolioImagePath(providerId),
                maxSizeBytes = 250 * 1024L
            )
            if (uploadedUrl.isBlank()) {
                vm.mainViewModel.triggerNotification("❌ تعذر رفع الصورة إلى الخادم")
                return@launch
            }
            vm.db.collection("providers").document(providerId).get()
                .addOnSuccessListener { snapshot ->
                    if (snapshot != null && snapshot.exists()) {
                        @Suppress("UNCHECKED_CAST")
                        val list = snapshot.get("portfolioImages") as? List<String> ?: emptyList()
                        val updated = list + uploadedUrl
                        vm.db.collection("providers").document(providerId)
                            .update(mapOf("portfolioImages" to updated, "updatedAt" to System.currentTimeMillis()))
                            .addOnSuccessListener {
                                FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
                                vm.mainViewModel.triggerNotification("✅ تم إضافة الصورة إلى معرض الأعمال")
                            }
                            .addOnFailureListener { err ->
                                com.example.utils.SafeLog.warnHandled("AdminProvidersAndCatalogDelegate", err)
                                vm.mainViewModel.triggerNotification("❌ تعذر حفظ الصورة: ${err.localizedMessage ?: "خطأ"}")
                            }
                    }
                }
                .addOnFailureListener { err ->
                    com.example.utils.SafeLog.warnHandled("AdminProvidersAndCatalogDelegate", err)
                    vm.mainViewModel.triggerNotification("❌ تعذر تحميل بيانات الفني: ${err.localizedMessage ?: "خطأ"}")
                }
        } catch (ignoredErr: Exception) {
            com.example.utils.SafeLog.warnHandled("AdminProvidersAndCatalogDelegate", ignoredErr)
            vm.mainViewModel.triggerNotification("❌ تعذر إضافة الصورة إلى معرض الأعمال")
        }
    }
}

internal fun AdminProvidersAndCatalogDelegate.removePortfolioImageImpl(providerId: String, index: Int) {
    if (!canEditProviderSelfOrStaff(providerId)) return
    vm.db.collection("providers").document(providerId).get()
        .addOnSuccessListener { snapshot ->
            if (snapshot != null && snapshot.exists()) {
                @Suppress("UNCHECKED_CAST")
                val list = (snapshot.get("portfolioImages") as? List<String>)?.toMutableList() ?: mutableListOf()
                if (index in list.indices) {
                    list.removeAt(index)
                    vm.db.collection("providers").document(providerId)
                        .update(mapOf("portfolioImages" to list, "updatedAt" to System.currentTimeMillis()))
                        .addOnSuccessListener {
                            FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
                            vm.mainViewModel.triggerNotification("🗑️ تم حذف الصورة من معرض الأعمال")
                        }
                        .addOnFailureListener { err ->
                            com.example.utils.SafeLog.warnHandled("AdminProvidersAndCatalogDelegate", err)
                            vm.mainViewModel.triggerNotification("❌ تعذر حذف الصورة: ${err.localizedMessage ?: "خطأ"}")
                        }
                }
            }
        }
        .addOnFailureListener { err ->
            com.example.utils.SafeLog.warnHandled("AdminProvidersAndCatalogDelegate", err)
            vm.mainViewModel.triggerNotification("❌ تعذر الوصول إلى معرض الأعمال")
        }
}

internal fun AdminProvidersAndCatalogDelegate.clearPortfolioImpl(providerId: String) {
    if (!canEditProviderSelfOrStaff(providerId)) return
    vm.db.collection("providers").document(providerId)
        .update(mapOf("portfolioImages" to emptyList<String>(), "updatedAt" to System.currentTimeMillis()))
        .addOnSuccessListener {
            FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
            vm.mainViewModel.triggerNotification("🗑️ تم مسح معرض الأعمال بنجاح")
        }
        .addOnFailureListener { err ->
            com.example.utils.SafeLog.warnHandled("AdminProvidersAndCatalogDelegate", err)
            vm.mainViewModel.triggerNotification("❌ تعذر مسح معرض الأعمال: ${err.localizedMessage ?: "خطأ"}")
        }
}
