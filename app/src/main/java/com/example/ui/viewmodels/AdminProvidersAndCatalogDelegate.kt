package com.example.ui.viewmodels

import androidx.lifecycle.viewModelScope
import com.example.data.CategoryEntity
import com.example.data.CityEntity
import com.example.data.CustomProfileTabEntity
import com.example.data.ProviderEntity
import com.example.data.sync.FirestoreDeltaSyncManager
import com.example.utils.AdminSecurityManager
import kotlinx.coroutines.launch

/**
 * 🧑‍🔧 AdminProvidersAndCatalogDelegate
 * مفوّض إدارة مقدمي الخدمات (الفنيين)، معرض الأعمال، التصنيفات والأقسام،
 * المدن والمحافظات، والتبويبات المخصصة للملفات.
 */
internal class AdminProvidersAndCatalogDelegate(
    internal val vm: AdminViewModel
) {
    internal fun requireStaff(actionLabel: String): Boolean {
        if (!AdminSecurityManager.hasSupervisorPermission(vm.adminRole.value)) {
            vm.mainViewModel.triggerNotification("⛔ غير مصرح: $actionLabel متاح للإدارة أو الإشراف فقط")
            return false
        }
        return true
    }

    internal fun canEditProviderSelfOrStaff(providerId: String, providerPhone: String = ""): Boolean {
        if (AdminSecurityManager.hasSupervisorPermission(vm.adminRole.value)) return true
        val fbUser = vm.firebaseAuth.currentUser
        if (fbUser == null || fbUser.isAnonymous) return false
        val authVm = vm.getAuthViewModel?.invoke()
        val currentUid = authVm?.currentUserId?.value ?: fbUser.uid
        val currentPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(
            authVm?.currentUserPhone?.value ?: fbUser.phoneNumber ?: ""
        )
        val targetPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(providerPhone)
        return (currentUid.isNotBlank() && (currentUid == providerId || providerId.contains(currentUid))) ||
            (currentPhone.isNotBlank() && (currentPhone == targetPhone || providerId.endsWith(currentPhone)))
    }

    private fun updateProviderDoc(
        providerId: String,
        actionLabel: String,
        transform: (ProviderEntity) -> ProviderEntity,
        successMessage: (ProviderEntity) -> String
    ) {
        vm.db.collection("providers").document(providerId).get()
            .addOnSuccessListener { snapshot ->
                val p = snapshot.toObject(ProviderEntity::class.java)
                if (p == null) {
                    vm.mainViewModel.triggerNotification("❌ لم يتم العثور على الفني المطلوب")
                    return@addOnSuccessListener
                }
                val updated = transform(p).copy(updatedAt = System.currentTimeMillis())
                vm.db.collection("providers").document(providerId).set(updated)
                    .addOnSuccessListener {
                        vm.mainViewModel.homeViewModel._providers.value =
                            vm.mainViewModel.homeViewModel._providers.value.map { if (it.id == providerId) updated else it }
                        FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
                        vm.mainViewModel.triggerNotification(successMessage(updated))
                    }
                    .addOnFailureListener { err ->
                        vm.mainViewModel.triggerNotification("❌ فشل $actionLabel: ${err.localizedMessage ?: "خطأ في الصلاحيات أو الشبكة"}")
                    }
            }
            .addOnFailureListener { err ->
                vm.mainViewModel.triggerNotification("❌ تعذر تحميل بيانات الفني: ${err.localizedMessage ?: "خطأ في الشبكة"}")
            }
    }

    // ==========================================
    // 🗂️ الأقسام والتصنيفات، المدن، والتبويبات المخصصة
    // ==========================================

    fun addNewCategory(
        nameAr: String,
        nameEn: String,
        icon: String,
        description: String,
        parentId: String = "",
        isMainCategory: Boolean = true
    ) = addNewCategoryImpl(nameAr, nameEn, icon, description, parentId, isMainCategory)

    fun editCategory(
        categoryId: String,
        newName: String,
        newIcon: String,
        parentId: String = "",
        isMainCategory: Boolean = true
    ) = editCategoryImpl(categoryId, newName, newIcon, parentId, isMainCategory)

    fun deleteCategory(categoryId: String) = deleteCategoryImpl(categoryId)

    fun togglePinCategory(categoryId: String) = togglePinCategoryImpl(categoryId)

    fun mergeCategories(sourceCategoryId: String, targetCategoryId: String) =
        mergeCategoriesImpl(sourceCategoryId, targetCategoryId)

    fun saveCategoryEntity(cat: CategoryEntity) = saveCategoryEntityImpl(cat)

    fun addSubCategory(parentId: String, nameAr: String, icon: String) =
        addSubCategoryImpl(parentId, nameAr, icon)

    fun convertCategoryType(catId: String, newParentId: String, isMain: Boolean) =
        convertCategoryTypeImpl(catId, newParentId, isMain)

    fun reorderCategories(newOrderedList: List<CategoryEntity>) =
        reorderCategoriesImpl(newOrderedList)

    fun addNewCity(
        nameAr: String,
        nameEn: String,
        icon: String = "📍",
        photoUrl: String = "",
        sortOrder: Int = 0
    ) = addNewCityImpl(nameAr, nameEn, icon, photoUrl, sortOrder)

    fun updateCity(city: CityEntity) = updateCityImpl(city)

    fun removeCity(cityId: String) = removeCityImpl(cityId)

    fun saveCustomProfileTab(tab: CustomProfileTabEntity) = saveCustomProfileTabImpl(tab)

    fun deleteCustomProfileTab(tabId: String) = deleteCustomProfileTabImpl(tabId)

    fun toggleCustomProfileTab(tabId: String) = toggleCustomProfileTabImpl(tabId)

    // ==========================================
    // 🛠️ إدارة الفنيين ومقدمي الخدمات (Providers)
    // ==========================================

    fun removeProvider(providerId: String) {
        if (!requireStaff("حذف الفني")) return
        vm.viewModelScope.launch {
            vm.runSafeFirestoreCall(
                operation = {
                    vm.crud.deleteEntity("providers", providerId, true)
                },
                onSuccess = {
                    vm.mainViewModel.triggerNotification("🗑️ تم حذف حساب الفني بنجاح")
                },
                onError = {
                    vm.mainViewModel.triggerNotification("⚠️ تم حذف الفني محلياً، سيتم المزامنة تلقائياً")
                }
            )
        }
    }

    fun removeProviderPermanently(providerId: String) {
        if (!requireStaff("الحذف النهائي للفني")) return
        vm.viewModelScope.launch {
            vm.runSafeFirestoreCall(
                operation = {
                    vm.crud.deleteEntity("providers", providerId, false)
                },
                onSuccess = {
                    vm.mainViewModel.triggerNotification("🗑️ تم حذف حساب الفني نهائياً وبشكل كامل من خوادم الدليل")
                },
                onError = { e ->
                    vm.mainViewModel.triggerNotification("❌ فشل حذف الفني نهائياً: ${e.message}")
                }
            )
        }
    }

    fun restoreProvider(providerId: String) {
        if (!requireStaff("استعادة الفني")) return
        vm.viewModelScope.launch {
            vm.runSafeFirestoreCall(
                operation = {
                    vm.crud.updateFields(
                        "providers",
                        providerId,
                        mapOf("isDeleted" to false, "deletedAt" to null)
                    )
                },
                onSuccess = {
                    vm.mainViewModel.triggerNotification("🟢 تم استعادة وتفعيل حساب الفني بنجاح!")
                },
                onError = {
                    vm.mainViewModel.triggerNotification("⚠️ تم استعادة الفني محلياً، سيتم المزامنة تلقائياً")
                }
            )
        }
    }

    fun pinProvider(providerId: String, isPinned: Boolean) {
        if (!requireStaff("تثبيت الفني")) return
        updateProviderDoc(
            providerId = providerId,
            actionLabel = "تثبيت الفني",
            transform = { it.copy(isVip = isPinned) },
            successMessage = { if (isPinned) "📌 تم تثبيت الفني" else "📌 تم إلغاء تثبيت الفني" }
        )
    }

    fun recommendProvider(providerId: String, isRecommended: Boolean) {
        if (!requireStaff("توصية الفني")) return
        updateProviderDoc(
            providerId = providerId,
            actionLabel = "توصية الفني",
            transform = { it.copy(isRecommended = isRecommended) },
            successMessage = { if (isRecommended) "⭐ تمت توصية الفني" else "⭐ تم إلغاء توصية الفني" }
        )
    }

    fun verifyProviderBadge(providerId: String, isVerified: Boolean) {
        if (!requireStaff("توثيق الفني")) return
        updateProviderDoc(
            providerId = providerId,
            actionLabel = "توثيق الفني",
            transform = {
                it.copy(
                    isVerified = isVerified,
                    subscriptionStatus = if (isVerified) "APPROVED" else "PENDING"
                )
            },
            successMessage = { if (isVerified) "🔷 تم توثيق الفني بالشارة الزرقاء" else "🔷 تم إلغاء توثيق الفني" }
        )
    }

    fun toggleProviderSubscription(providerId: String, status: String) {
        if (!requireStaff("تعديل اشتراك الفني")) return
        updateProviderDoc(
            providerId = providerId,
            actionLabel = "تعديل اشتراك الفني",
            transform = { it.copy(subscriptionStatus = status) },
            successMessage = { if (status == "APPROVED") "✨ تم تفعيل العضوية الذهبية للفني" else "✨ تم إلغاء العضوية الذهبية" }
        )
    }

    fun toggleProviderSubscription(providerId: String) {
        if (!requireStaff("تبديل اشتراك الفني")) return
        val provider = vm.mainViewModel.homeViewModel._providers.value.find { it.id == providerId } ?: return
        val newStatus = if (provider.subscriptionStatus == "APPROVED") "EXPIRED" else "APPROVED"
        val updated = provider.copy(subscriptionStatus = newStatus, updatedAt = System.currentTimeMillis())
        vm.db.collection("providers").document(providerId).set(updated)
            .addOnSuccessListener {
                vm.mainViewModel.homeViewModel._providers.value =
                    vm.mainViewModel.homeViewModel._providers.value.map { item -> if (item.id == providerId) updated else item }
                FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
            }
            .addOnFailureListener { err ->
                vm.mainViewModel.triggerNotification("❌ فشل تعديل اشتراك الفني: ${err.localizedMessage ?: "خطأ"}")
            }
    }

    fun setProviderChatDisabled(providerId: String, disabled: Boolean) {
        if (!requireStaff("إيقاف دردشة الفني")) return
        updateProviderDoc(
            providerId = providerId,
            actionLabel = "إيقاف دردشة الفني",
            transform = { it.copy(isChatDisabled = disabled) },
            successMessage = { if (disabled) "🔇 تم إيقاف دردشة الفني إدارياً" else "🔊 تم تفعيل دردشة الفني" }
        )
    }

    fun setProviderNotificationsDisabled(providerId: String, disabled: Boolean) {
        if (!requireStaff("إيقاف إشعارات الفني")) return
        updateProviderDoc(
            providerId = providerId,
            actionLabel = "إيقاف إشعارات الفني",
            transform = { it.copy(isNotificationsDisabled = disabled) },
            successMessage = { if (disabled) "🔕 تم تعطيل إشعارات الفني إدارياً" else "🔔 تم تفعيل إشعارات الفني" }
        )
    }

    fun setProviderPaymentRequired(providerId: String, required: Boolean) {
        if (!requireStaff("تعديل اشتراط الدفع للفني")) return
        updateProviderDoc(
            providerId = providerId,
            actionLabel = "تعديل اشتراط الدفع للفني",
            transform = { it.copy(isPaymentRequired = required) },
            successMessage = {
                if (required) "💳 تم ربط حساب الفني بنظام الدفع والعمولة الإلزامية"
                else "🔓 تم استثناء الفني من شروط الدفع المسبق والعمولة"
            }
        )
    }

    fun extendProviderSubscription(providerId: String, extraMs: Long) {
        if (!requireStaff("تمديد اشتراك الفني")) return
        updateProviderDoc(
            providerId = providerId,
            actionLabel = "تمديد اشتراك الفني",
            transform = { p ->
                val now = System.currentTimeMillis()
                val currentExpiry = if (p.subscriptionExpiry > now) p.subscriptionExpiry else now
                p.copy(subscriptionExpiry = currentExpiry + extraMs, subscriptionStatus = "APPROVED")
            },
            successMessage = { "💸 تم تجديد وتمديد اشتراك فني بنجاح!" }
        )
    }

    fun toggleProviderBlock(providerId: String) {
        if (!requireStaff("حظر أو إلغاء حظر الفني")) return
        vm.viewModelScope.launch {
            val provider = vm.mainViewModel.homeViewModel._providers.value.find { it.id == providerId }
            if (provider != null) {
                val newBlockedStatus = !provider.isBlocked
                vm.runSafeFirestoreCall(
                    operation = {
                        vm.crud.toggleEntityStatus("providers", providerId, "isBlocked", newBlockedStatus)
                        vm.mainViewModel.homeViewModel._providers.value =
                            vm.mainViewModel.homeViewModel._providers.value.map { item ->
                                if (item.id == providerId) item.copy(isBlocked = newBlockedStatus) else item
                            }
                    },
                    onSuccess = {
                        val statusText = if (newBlockedStatus) "حظر" else "إلغاء حظر"
                        vm.mainViewModel.triggerNotification("🛡️ تم $statusText الفني ${provider.name}")
                    },
                    onError = {
                        vm.mainViewModel.triggerNotification("⚠️ تم تحديث الحالة محلياً، سيتم المزامنة تلقائياً")
                    }
                )
            }
        }
    }

    fun toggleProviderStatus(provider: ProviderEntity) {
        if (!canEditProviderSelfOrStaff(provider.id, provider.phone)) {
            vm.mainViewModel.triggerNotification("⛔ غير مصرح: تعديل حالة التوفر متاح لصاحب الحساب أو الإدارة فقط")
            return
        }
        val updated = provider.copy(isAvailable = !provider.isAvailable, updatedAt = System.currentTimeMillis())
        vm.db.collection("providers").document(provider.id).set(updated)
            .addOnSuccessListener {
                vm.mainViewModel.homeViewModel._providers.value =
                    vm.mainViewModel.homeViewModel._providers.value.map { if (it.id == updated.id) updated else it }
                FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
                vm.mainViewModel.triggerNotification("🔄 تم تغيير حالة التوفر لـ ${provider.name}")
            }
            .addOnFailureListener { err ->
                vm.mainViewModel.triggerNotification("❌ تعذر تحديث حالة التوفر: ${err.localizedMessage ?: "خطأ"}")
            }
    }

    fun toggleProviderPin(providerId: String) {
        if (!requireStaff("تثبيت الفني")) return
        val provider = vm.mainViewModel.homeViewModel._providers.value.find { it.id == providerId } ?: return
        val updated = provider.copy(isVip = !provider.isVip, updatedAt = System.currentTimeMillis())
        vm.db.collection("providers").document(providerId).set(updated)
            .addOnSuccessListener {
                vm.mainViewModel.homeViewModel._providers.value =
                    vm.mainViewModel.homeViewModel._providers.value.map { item -> if (item.id == providerId) updated else item }
                FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
            }
            .addOnFailureListener { err ->
                vm.mainViewModel.triggerNotification("❌ فشل تثبيت الفني: ${err.localizedMessage ?: "خطأ"}")
            }
    }

    fun toggleProviderVerification(providerId: String) {
        if (!requireStaff("توثيق الفني")) return
        val provider = vm.mainViewModel.homeViewModel._providers.value.find { it.id == providerId } ?: return
        val updated = provider.copy(isVerified = !provider.isVerified, updatedAt = System.currentTimeMillis())
        vm.db.collection("providers").document(providerId).set(updated)
            .addOnSuccessListener {
                vm.mainViewModel.homeViewModel._providers.value =
                    vm.mainViewModel.homeViewModel._providers.value.map { item -> if (item.id == providerId) updated else item }
                FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
            }
            .addOnFailureListener { err ->
                vm.mainViewModel.triggerNotification("❌ فشل توثيق الفني: ${err.localizedMessage ?: "خطأ"}")
            }
    }

    fun toggleProviderRecommendation(providerId: String) {
        if (!requireStaff("توصية الفني")) return
        val provider = vm.mainViewModel.homeViewModel._providers.value.find { it.id == providerId } ?: return
        val updated = provider.copy(isRecommended = !provider.isRecommended, updatedAt = System.currentTimeMillis())
        vm.db.collection("providers").document(providerId).set(updated)
            .addOnSuccessListener {
                vm.mainViewModel.homeViewModel._providers.value =
                    vm.mainViewModel.homeViewModel._providers.value.map { item -> if (item.id == providerId) updated else item }
                FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
            }
            .addOnFailureListener { err ->
                vm.mainViewModel.triggerNotification("❌ فشل توصية الفني: ${err.localizedMessage ?: "خطأ"}")
            }
    }

    fun updateProviderEntity(provider: ProviderEntity) {
        if (!canEditProviderSelfOrStaff(provider.id, provider.phone)) {
            vm.mainViewModel.triggerNotification("⛔ غير مصرح: تعديل بيانات الفني متاح لصاحب الحساب أو الإدارة فقط")
            return
        }
        val existing = vm.mainViewModel.homeViewModel._providers.value.find { it.id == provider.id }
        val isStaff = AdminSecurityManager.hasSupervisorPermission(vm.adminRole.value)
        val safeProvider = if (!isStaff && existing != null) {
            provider.copy(
                isVip = existing.isVip,
                isVerified = existing.isVerified,
                isRecommended = existing.isRecommended,
                isBlocked = existing.isBlocked,
                subscriptionStatus = existing.subscriptionStatus,
                subscriptionExpiry = existing.subscriptionExpiry
            )
        } else provider
        val updated = safeProvider.copy(updatedAt = System.currentTimeMillis())
        val saveTask = if (!isStaff && existing != null) {
            val ownerUpdate = mapOf<String, Any>(
                "name" to updated.name,
                "phone" to updated.phone,
                "categoryId" to updated.categoryId,
                "area" to updated.area,
                "cityId" to updated.cityId,
                "localNeighborhood" to updated.localNeighborhood,
                "profileImage" to updated.profileImage,
                "coverImage" to updated.coverImage,
                "previewPrice" to updated.previewPrice,
                "latitude" to updated.latitude,
                "longitude" to updated.longitude,
                "workPhotosBase64" to updated.workPhotosBase64,
                "productAttachmentsJson" to updated.productAttachmentsJson,
                "specialOffersJson" to updated.specialOffersJson,
                "customCategoryName" to updated.customCategoryName,
                "profession" to updated.profession,
                "specialization" to updated.specialization,
                "isAvailable" to updated.isAvailable,
                "updatedAt" to updated.updatedAt
            )
            vm.db.collection("providers").document(updated.id).update(ownerUpdate)
        } else {
            vm.db.collection("providers").document(updated.id).set(updated)
        }
        saveTask
            .addOnSuccessListener {
                vm.mainViewModel.homeViewModel._providers.value =
                    vm.mainViewModel.homeViewModel._providers.value.map { item -> if (item.id == updated.id) updated else item }
                vm.mainViewModel.applyFilters()
                FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
                vm.mainViewModel.triggerNotification("💾 تم تحديث بيانات مقدم الخدمة ${updated.name} بنجاح")
            }
            .addOnFailureListener { e ->
                vm.mainViewModel.triggerNotification("❌ تعذر حفظ بيانات مقدم الخدمة: ${e.localizedMessage ?: "خطأ في الاتصال"}")
            }
    }

    fun editProviderPhoneAndCategory(providerId: String, newPhone: String, newCategoryId: String) {
        if (!requireStaff("تعديل هاتف وتصنيف الفني")) return
        updateProviderDoc(
            providerId = providerId,
            actionLabel = "تعديل هاتف وتصنيف الفني",
            transform = { it.copy(phone = newPhone, categoryId = newCategoryId) },
            successMessage = { "✏️ تم تعديل بيانات اتصال وتصنيف الفني" }
        )
    }

    fun addNewProvider(
        name: String,
        phone: String,
        catId: String,
        area: String,
        price: Double,
        isVip: Boolean
    ) = addNewProviderImpl(name, phone, catId, area, price, isVip)

    fun addNewProviderCustom(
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
    ) = addNewProviderCustomImpl(name, phone, catId, street, cityId, profileImage, idCardImage, forensicImage, price, isVip)

    // ==========================================
    // 🖼️ معرض أعمال الفني (Portfolio)
    // ==========================================

    fun updateProviderPortfolio(providerId: String, images: List<String>) =
        updateProviderPortfolioImpl(providerId, images)

    fun addPortfolioImage(providerId: String, imageBase64: String) =
        addPortfolioImageImpl(providerId, imageBase64)

    fun removePortfolioImage(providerId: String, index: Int) =
        removePortfolioImageImpl(providerId, index)

    fun clearPortfolio(providerId: String) =
        clearPortfolioImpl(providerId)
}
