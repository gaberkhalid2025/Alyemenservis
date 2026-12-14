package com.example.ui.viewmodels

import androidx.lifecycle.viewModelScope
import com.example.data.CategoryEntity
import com.example.data.CityEntity
import com.example.data.CustomProfileTabEntity
import com.example.data.ProviderEntity
import com.example.data.sync.FirestoreDeltaSyncManager
import com.example.utils.AdminSecurityManager
import com.example.utils.FirebaseStorageUploader
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * 🧑‍🔧 AdminProvidersAndCatalogDelegate
 * مفوّض إدارة مقدمي الخدمات (الفنيين)، معرض الأعمال، التصنيفات والأقسام،
 * المدن والمحافظات، والتبويبات المخصصة للملفات.
 */
internal class AdminProvidersAndCatalogDelegate(
    private val vm: AdminViewModel
) {
    private fun requireStaff(actionLabel: String): Boolean {
        if (!AdminSecurityManager.hasSupervisorPermission(vm.adminRole.value)) {
            vm.mainViewModel.triggerNotification("⛔ غير مصرح: $actionLabel متاح للإدارة أو الإشراف فقط")
            return false
        }
        return true
    }

    private fun canEditProviderSelfOrStaff(providerId: String, providerPhone: String = ""): Boolean {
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

    // ==========================================
    // 🗂️ الأقسام والتصنيفات (Categories)
    // ==========================================

    fun addNewCategory(
        nameAr: String,
        nameEn: String,
        icon: String,
        description: String,
        parentId: String = "",
        isMainCategory: Boolean = true
    ) {
        vm.mainViewModel.homeViewModel.addNewCategory(
            nameAr,
            nameEn,
            icon,
            description,
            parentId,
            isMainCategory
        )
    }

    fun editCategory(
        categoryId: String,
        newName: String,
        newIcon: String,
        parentId: String = "",
        isMainCategory: Boolean = true
    ) {
        if (!requireStaff("تعديل الأقسام")) return
        vm.db.collection("categories").document(categoryId).get().addOnSuccessListener { snapshot ->
            val cat = snapshot.toObject(CategoryEntity::class.java)
            if (cat != null) {
                val updated = cat.copy(
                    name = newName,
                    icon = newIcon,
                    parentId = parentId,
                    isMainCategory = isMainCategory,
                    updatedAt = System.currentTimeMillis()
                )
                vm.db.collection("categories").document(categoryId).set(updated)
                vm.mainViewModel.homeViewModel._categories.value =
                    vm.mainViewModel.homeViewModel._categories.value.map { if (it.id == categoryId) updated else it }
                FirestoreDeltaSyncManager.bumpVersion(vm.db, "categories")
            }
        }
        vm.mainViewModel.triggerNotification("✏️ تم تعديل القسم وتحديث هيكلته بنجاح: $newName")
    }

    fun deleteCategory(categoryId: String) {
        vm.mainViewModel.homeViewModel.deleteCategory(categoryId)
    }

    fun togglePinCategory(categoryId: String) {
        if (!requireStaff("تثبيت الأقسام")) return
        vm.db.collection("categories").document(categoryId).get().addOnSuccessListener { snapshot ->
            val cat = snapshot.toObject(CategoryEntity::class.java)
            if (cat != null) {
                val updated = cat.copy(isPinned = !cat.isPinned, updatedAt = System.currentTimeMillis())
                vm.db.collection("categories").document(categoryId).set(updated)
                vm.mainViewModel.homeViewModel._categories.value =
                    vm.mainViewModel.homeViewModel._categories.value.map { if (it.id == categoryId) updated else it }
                FirestoreDeltaSyncManager.bumpVersion(vm.db, "categories")
                vm.mainViewModel.triggerNotification(
                    if (updated.isPinned) "📌 تم تثبيت القسم في البداية" else "🔓 تم إلغاء تثبيت القسم"
                )
            }
        }
    }

    fun mergeCategories(sourceCategoryId: String, targetCategoryId: String) {
        if (!requireStaff("دمج الأقسام")) return
        if (sourceCategoryId == targetCategoryId) {
            vm.mainViewModel.triggerNotification("⚠️ لا يمكن دمج القسم مع نفسه!")
            return
        }
        val now = System.currentTimeMillis()
        vm.db.collection("providers").whereEqualTo("categoryId", sourceCategoryId).get()
            .addOnSuccessListener { snapshot ->
                for (doc in snapshot.documents) {
                    doc.reference.update(mapOf("categoryId" to targetCategoryId, "updatedAt" to now))
                }
                FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
            }

        vm.db.collection("pending_providers").whereEqualTo("categoryId", sourceCategoryId).get()
            .addOnSuccessListener { snapshot ->
                for (doc in snapshot.documents) {
                    doc.reference.update("categoryId", targetCategoryId)
                }
            }

        vm.db.collection("stores").whereEqualTo("categoryId", sourceCategoryId).get()
            .addOnSuccessListener { snapshot ->
                for (doc in snapshot.documents) {
                    doc.reference.update(mapOf("categoryId" to targetCategoryId, "updatedAt" to now))
                }
                FirestoreDeltaSyncManager.bumpVersion(vm.db, "stores")
            }

        vm.db.collection("categories").document(sourceCategoryId).delete().addOnSuccessListener {
            vm.mainViewModel.homeViewModel._categories.value =
                vm.mainViewModel.homeViewModel._categories.value.filter { it.id != sourceCategoryId }
            FirestoreDeltaSyncManager.bumpVersion(vm.db, "categories", includeFullRefresh = true)
            vm.mainViewModel.triggerNotification("✅ تم دمج القسمين وتحويل كافة الفنيين والمتاجر بنجاح!")
        }
    }

    fun saveCategoryEntity(cat: CategoryEntity) {
        if (!requireStaff("حفظ الأقسام")) return
        val catId = cat.id.ifEmpty { UUID.randomUUID().toString().take(6) }
        val updated = cat.copy(id = catId, updatedAt = System.currentTimeMillis())
        vm.db.collection("categories").document(catId).set(updated)
        vm.mainViewModel.homeViewModel._categories.value =
            vm.mainViewModel.homeViewModel._categories.value.filter { it.id != catId } + updated
        FirestoreDeltaSyncManager.bumpVersion(vm.db, "categories")
        vm.mainViewModel.triggerNotification("📁 تم حفظ وتحديث بيانات القسم: ${updated.name}")
    }

    fun addSubCategory(parentId: String, nameAr: String, icon: String) {
        if (!requireStaff("إضافة الأقسام الفرعية")) return
        val nextId = UUID.randomUUID().toString().take(6)
        val subCat = CategoryEntity(
            id = nextId,
            name = nameAr,
            icon = icon,
            parentId = parentId,
            isMainCategory = false,
            order = vm.mainViewModel.homeViewModel._categories.value.size + 1,
            updatedAt = System.currentTimeMillis()
        )
        vm.db.collection("categories").document(nextId).set(subCat)
        vm.mainViewModel.homeViewModel._categories.value = vm.mainViewModel.homeViewModel._categories.value + subCat
        FirestoreDeltaSyncManager.bumpVersion(vm.db, "categories")
        vm.mainViewModel.triggerNotification("📂 تم إضافة قسم فرعي جديد: $nameAr")
    }

    fun convertCategoryType(catId: String, newParentId: String, isMain: Boolean) {
        if (!requireStaff("تعديل تصنيف القسم")) return
        val cat = vm.mainViewModel.homeViewModel._categories.value.find { it.id == catId }
        if (cat != null) {
            val updated = cat.copy(parentId = newParentId, isMainCategory = isMain, updatedAt = System.currentTimeMillis())
            vm.db.collection("categories").document(catId).set(updated)
            vm.mainViewModel.homeViewModel._categories.value =
                vm.mainViewModel.homeViewModel._categories.value.map { if (it.id == catId) updated else it }
            FirestoreDeltaSyncManager.bumpVersion(vm.db, "categories")
            vm.mainViewModel.triggerNotification("🔄 تم تغيير تصنيف القسم بنجاح")
        }
    }

    fun reorderCategories(newOrderedList: List<CategoryEntity>) {
        if (!requireStaff("ترتيب الأقسام")) return
        val now = System.currentTimeMillis()
        newOrderedList.forEachIndexed { index, cat ->
            val updated = cat.copy(order = index + 1, updatedAt = now)
            vm.db.collection("categories").document(cat.id).set(updated)
        }
        vm.mainViewModel.homeViewModel._categories.value = newOrderedList.mapIndexed { index, cat ->
            cat.copy(order = index + 1, updatedAt = now)
        }
        FirestoreDeltaSyncManager.bumpVersion(vm.db, "categories")
    }

    // ==========================================
    // 🏙️ المدن والمحافظات (Cities)
    // ==========================================

    fun addNewCity(
        nameAr: String,
        nameEn: String,
        icon: String = "📍",
        photoUrl: String = "",
        sortOrder: Int = 0
    ) {
        if (!requireStaff("إضافة المدن")) return
        val nextId = "city_" + UUID.randomUUID().toString().take(4)
        val city = CityEntity(nextId, nameAr, nameEn, icon.ifEmpty { "📍" }, photoUrl, sortOrder, updatedAt = System.currentTimeMillis())
        vm.db.collection("cities").document(nextId).set(city)
        vm.appState._cities.value = vm.appState._cities.value + city
        FirestoreDeltaSyncManager.bumpVersion(vm.db, "cities")
        vm.mainViewModel.triggerNotification("🏙️ تم إضافة مدينة/محافظة: $nameAr")
    }

    fun updateCity(city: CityEntity) {
        if (!requireStaff("تعديل المدن")) return
        if (city.id.isEmpty()) return
        val updated = city.copy(updatedAt = System.currentTimeMillis())
        vm.db.collection("cities").document(updated.id).set(updated)
        vm.appState._cities.value = vm.appState._cities.value.map { if (it.id == updated.id) updated else it }
        FirestoreDeltaSyncManager.bumpVersion(vm.db, "cities")
        vm.mainViewModel.triggerNotification("💾 تم تحديث بيانات المدينة/المحافظة: ${updated.nameAr}")
    }

    fun removeCity(cityId: String) {
        if (!requireStaff("حذف المدن")) return
        vm.db.collection("cities").document(cityId).delete()
        vm.appState._cities.value = vm.appState._cities.value.filter { it.id != cityId }
        FirestoreDeltaSyncManager.bumpVersion(vm.db, "cities", includeFullRefresh = true)
        vm.mainViewModel.triggerNotification("🗑️ تم حذف المدينة")
    }

    // ==========================================
    // 📑 تبويبات الملف الشخصي المخصصة
    // ==========================================

    fun saveCustomProfileTab(tab: CustomProfileTabEntity) {
        if (!requireStaff("حفظ التبويبات المخصصة")) return
        val targetId = if (tab.id.isEmpty()) UUID.randomUUID().toString().take(6) else tab.id
        val finalTab = tab.copy(id = targetId, updatedAt = System.currentTimeMillis())
        vm.db.collection("custom_profile_tabs").document(targetId).set(finalTab)
        vm._customProfileTabs.value = vm._customProfileTabs.value.filter { it.id != targetId } + finalTab
        FirestoreDeltaSyncManager.bumpVersion(vm.db, "custom_profile_tabs")
        vm.mainViewModel.triggerNotification("📑 تم حفظ التبويب المخصص بنجاح: ${tab.title}")
    }

    fun deleteCustomProfileTab(tabId: String) {
        if (!requireStaff("حذف التبويبات المخصصة")) return
        vm.db.collection("custom_profile_tabs").document(tabId).delete()
        vm._customProfileTabs.value = vm._customProfileTabs.value.filter { it.id != tabId }
        FirestoreDeltaSyncManager.bumpVersion(vm.db, "custom_profile_tabs", includeFullRefresh = true)
        vm.mainViewModel.triggerNotification("🗑️ تم حذف التبويب المخصص")
    }

    fun toggleCustomProfileTab(tabId: String) {
        if (!requireStaff("تبديل حالة التبويب")) return
        val current = vm._customProfileTabs.value.find { it.id == tabId }
        if (current != null) {
            val updated = current.copy(isEnabled = !current.isEnabled, updatedAt = System.currentTimeMillis())
            vm.db.collection("custom_profile_tabs").document(tabId).set(updated)
            vm._customProfileTabs.value = vm._customProfileTabs.value.map { if (it.id == tabId) updated else it }
            FirestoreDeltaSyncManager.bumpVersion(vm.db, "custom_profile_tabs")
            vm.mainViewModel.triggerNotification(
                if (updated.isEnabled) "🟢 تم تفعيل التبويب" else "🔴 تم إيقاف التبويب"
            )
        }
    }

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
        vm.db.collection("providers").document(providerId).get().addOnSuccessListener { snapshot ->
            val p = snapshot.toObject(ProviderEntity::class.java)
            if (p != null) {
                val updated = p.copy(isVip = isPinned, updatedAt = System.currentTimeMillis())
                vm.db.collection("providers").document(providerId).set(updated)
                vm.mainViewModel.homeViewModel._providers.value =
                    vm.mainViewModel.homeViewModel._providers.value.map { if (it.id == providerId) updated else it }
                FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
            }
        }
        vm.mainViewModel.triggerNotification(if (isPinned) "📌 تم تثبيت الفني" else "📌 تم إلغاء تثبيت الفني")
    }

    fun recommendProvider(providerId: String, isRecommended: Boolean) {
        if (!requireStaff("توصية الفني")) return
        vm.db.collection("providers").document(providerId).get().addOnSuccessListener { snapshot ->
            val p = snapshot.toObject(ProviderEntity::class.java)
            if (p != null) {
                val updated = p.copy(isRecommended = isRecommended, updatedAt = System.currentTimeMillis())
                vm.db.collection("providers").document(providerId).set(updated)
                vm.mainViewModel.homeViewModel._providers.value =
                    vm.mainViewModel.homeViewModel._providers.value.map { if (it.id == providerId) updated else it }
                FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
            }
        }
        vm.mainViewModel.triggerNotification(if (isRecommended) "⭐ تمت توصية الفني" else "⭐ تم إلغاء توصية الفني")
    }

    fun verifyProviderBadge(providerId: String, isVerified: Boolean) {
        if (!requireStaff("توثيق الفني")) return
        vm.db.collection("providers").document(providerId).get().addOnSuccessListener { snapshot ->
            val p = snapshot.toObject(ProviderEntity::class.java)
            if (p != null) {
                val updated = p.copy(
                    isVerified = isVerified,
                    subscriptionStatus = if (isVerified) "APPROVED" else "PENDING",
                    updatedAt = System.currentTimeMillis()
                )
                vm.db.collection("providers").document(providerId).set(updated)
                vm.mainViewModel.homeViewModel._providers.value =
                    vm.mainViewModel.homeViewModel._providers.value.map { if (it.id == providerId) updated else it }
                FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
            }
        }
        vm.mainViewModel.triggerNotification(
            if (isVerified) "🔷 تم توثيق الفني بالشارة الزرقاء" else "🔷 تم إلغاء توثيق الفني"
        )
    }

    fun toggleProviderSubscription(providerId: String, status: String) {
        if (!requireStaff("تعديل اشتراك الفني")) return
        vm.db.collection("providers").document(providerId).get().addOnSuccessListener { snapshot ->
            val p = snapshot.toObject(ProviderEntity::class.java)
            if (p != null) {
                val updated = p.copy(subscriptionStatus = status, updatedAt = System.currentTimeMillis())
                vm.db.collection("providers").document(providerId).set(updated)
                vm.mainViewModel.homeViewModel._providers.value =
                    vm.mainViewModel.homeViewModel._providers.value.map { if (it.id == providerId) updated else it }
                FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
            }
        }
        vm.mainViewModel.triggerNotification(
            if (status == "APPROVED") "✨ تم تفعيل العضوية الذهبية للفني" else "✨ تم إلغاء العضوية الذهبية"
        )
    }

    fun toggleProviderSubscription(providerId: String) {
        if (!requireStaff("تبديل اشتراك الفني")) return
        val provider = vm.mainViewModel.homeViewModel._providers.value.find { it.id == providerId }
        provider?.let {
            val updated = it.copy(
                subscriptionStatus = if (it.subscriptionStatus == "APPROVED") "EXPIRED" else "APPROVED",
                updatedAt = System.currentTimeMillis()
            )
            vm.mainViewModel.homeViewModel._providers.value =
                vm.mainViewModel.homeViewModel._providers.value.map { item ->
                    if (item.id == providerId) updated else item
                }
            vm.db.collection("providers").document(providerId).set(updated)
            FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
        }
    }

    fun setProviderChatDisabled(providerId: String, disabled: Boolean) {
        if (!requireStaff("إيقاف دردشة الفني")) return
        vm.db.collection("providers").document(providerId).get().addOnSuccessListener { snapshot ->
            val p = snapshot.toObject(ProviderEntity::class.java)
            if (p != null) {
                val updated = p.copy(isChatDisabled = disabled, updatedAt = System.currentTimeMillis())
                vm.db.collection("providers").document(providerId).set(updated)
                vm.mainViewModel.homeViewModel._providers.value =
                    vm.mainViewModel.homeViewModel._providers.value.map { if (it.id == providerId) updated else it }
                FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
            }
        }
        vm.mainViewModel.triggerNotification(
            if (disabled) "🔇 تم إيقاف دردشة الفني إدارياً" else "🔊 تم تفعيل دردشة الفني"
        )
    }

    fun setProviderNotificationsDisabled(providerId: String, disabled: Boolean) {
        if (!requireStaff("إيقاف إشعارات الفني")) return
        vm.db.collection("providers").document(providerId).get().addOnSuccessListener { snapshot ->
            val p = snapshot.toObject(ProviderEntity::class.java)
            if (p != null) {
                val updated = p.copy(isNotificationsDisabled = disabled, updatedAt = System.currentTimeMillis())
                vm.db.collection("providers").document(providerId).set(updated)
                vm.mainViewModel.homeViewModel._providers.value =
                    vm.mainViewModel.homeViewModel._providers.value.map { if (it.id == providerId) updated else it }
                FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
            }
        }
        vm.mainViewModel.triggerNotification(
            if (disabled) "🔕 تم تعطيل إشعارات الفني إدارياً" else "🔔 تم تفعيل إشعارات الفني"
        )
    }

    fun setProviderPaymentRequired(providerId: String, required: Boolean) {
        if (!requireStaff("تعديل اشتراط الدفع للفني")) return
        vm.db.collection("providers").document(providerId).get().addOnSuccessListener { snapshot ->
            val p = snapshot.toObject(ProviderEntity::class.java)
            if (p != null) {
                val updated = p.copy(isPaymentRequired = required, updatedAt = System.currentTimeMillis())
                vm.db.collection("providers").document(providerId).set(updated)
                vm.mainViewModel.homeViewModel._providers.value =
                    vm.mainViewModel.homeViewModel._providers.value.map { if (it.id == providerId) updated else it }
                FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
            }
        }
        vm.mainViewModel.triggerNotification(
            if (required) {
                "💳 تم ربط حساب الفني بنظام الدفع والعمولة الإلزامية"
            } else {
                "🔓 تم استثناء الفني من شروط الدفع المسبق والعمولة"
            }
        )
    }

    fun extendProviderSubscription(providerId: String, extraMs: Long) {
        if (!requireStaff("تمديد اشتراك الفني")) return
        vm.db.collection("providers").document(providerId).get().addOnSuccessListener { snapshot ->
            val p = snapshot.toObject(ProviderEntity::class.java)
            if (p != null) {
                val currentExpiry = if (p.subscriptionExpiry > System.currentTimeMillis()) {
                    p.subscriptionExpiry
                } else {
                    System.currentTimeMillis()
                }
                val updated = p.copy(
                    subscriptionExpiry = currentExpiry + extraMs,
                    subscriptionStatus = "APPROVED",
                    updatedAt = System.currentTimeMillis()
                )
                vm.db.collection("providers").document(providerId).set(updated)
                vm.mainViewModel.homeViewModel._providers.value =
                    vm.mainViewModel.homeViewModel._providers.value.map { if (it.id == providerId) updated else it }
                FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
            }
        }
        vm.mainViewModel.triggerNotification("💸 تم تجديد وتمديد اشتراك فني بنجاح!")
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
        vm.mainViewModel.homeViewModel._providers.value =
            vm.mainViewModel.homeViewModel._providers.value.map { if (it.id == updated.id) updated else it }
        vm.db.collection("providers").document(provider.id).set(updated)
        FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
        vm.mainViewModel.triggerNotification("🔄 تم تغيير حالة التوفر لـ ${provider.name}")
    }

    fun toggleProviderPin(providerId: String) {
        if (!requireStaff("تثبيت الفني")) return
        val provider = vm.mainViewModel.homeViewModel._providers.value.find { it.id == providerId }
        provider?.let {
            val updated = it.copy(isVip = !it.isVip, updatedAt = System.currentTimeMillis())
            vm.mainViewModel.homeViewModel._providers.value =
                vm.mainViewModel.homeViewModel._providers.value.map { item ->
                    if (item.id == providerId) updated else item
                }
            vm.db.collection("providers").document(providerId).set(updated)
            FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
        }
    }

    fun toggleProviderVerification(providerId: String) {
        if (!requireStaff("توثيق الفني")) return
        val provider = vm.mainViewModel.homeViewModel._providers.value.find { it.id == providerId }
        provider?.let {
            val updated = it.copy(isVerified = !it.isVerified, updatedAt = System.currentTimeMillis())
            vm.mainViewModel.homeViewModel._providers.value =
                vm.mainViewModel.homeViewModel._providers.value.map { item ->
                    if (item.id == providerId) updated else item
                }
            vm.db.collection("providers").document(providerId).set(updated)
            FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
        }
    }

    fun toggleProviderRecommendation(providerId: String) {
        if (!requireStaff("توصية الفني")) return
        val provider = vm.mainViewModel.homeViewModel._providers.value.find { it.id == providerId }
        provider?.let {
            val updated = it.copy(isRecommended = !it.isRecommended, updatedAt = System.currentTimeMillis())
            vm.mainViewModel.homeViewModel._providers.value =
                vm.mainViewModel.homeViewModel._providers.value.map { item ->
                    if (item.id == providerId) updated else item
                }
            vm.db.collection("providers").document(providerId).set(updated)
            FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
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
        vm.mainViewModel.homeViewModel._providers.value =
            vm.mainViewModel.homeViewModel._providers.value.map { item ->
                if (item.id == updated.id) updated else item
            }
        vm.mainViewModel.applyFilters()
        vm.db.collection("providers").document(updated.id).set(updated)
            .addOnSuccessListener {
                FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
                vm.mainViewModel.triggerNotification("💾 تم تحديث بيانات مقدم الخدمة ${updated.name} بنجاح")
            }
            .addOnFailureListener { e ->
                vm.mainViewModel.triggerNotification("❌ تعذر حفظ بيانات مقدم الخدمة: ${e.localizedMessage ?: "خطأ في الاتصال"}")
            }
    }

    fun editProviderPhoneAndCategory(providerId: String, newPhone: String, newCategoryId: String) {
        if (!requireStaff("تعديل هاتف وتصنيف الفني")) return
        vm.db.collection("providers").document(providerId).get().addOnSuccessListener { snapshot ->
            val p = snapshot.toObject(ProviderEntity::class.java)
            if (p != null) {
                val updated = p.copy(phone = newPhone, categoryId = newCategoryId, updatedAt = System.currentTimeMillis())
                vm.db.collection("providers").document(providerId).set(updated)
                vm.mainViewModel.homeViewModel._providers.value =
                    vm.mainViewModel.homeViewModel._providers.value.map { if (it.id == providerId) updated else it }
                FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
            }
        }
        vm.mainViewModel.triggerNotification("✏️ تم تعديل بيانات اتصال وتصنيف الفني")
    }

    fun addNewProvider(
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
            rating = 5.0f,
            updatedAt = System.currentTimeMillis()
        )
        vm.db.collection("providers").document(newP.id).set(newP)
        vm.mainViewModel.homeViewModel._providers.value = vm.mainViewModel.homeViewModel._providers.value + newP
        FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
        vm.mainViewModel.triggerNotification("➕ تم إضافة الفني $name يدوياً")
    }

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
    ) {
        if (!requireStaff("إضافة فني مخصص")) return
        val provId = "prov_" + UUID.randomUUID().toString().take(6)
        val initialForensic = listOfNotNull(forensicImage.takeIf { it.isNotBlank() && it.length < 300_000 })
        val newP = ProviderEntity(
            id = provId,
            name = name,
            phone = phone,
            categoryId = catId,
            area = street,
            localNeighborhood = street,
            cityId = cityId,
            profileImage = profileImage.ifEmpty { "https://cdn-icons-png.flaticon.com/512/147/147144.png" },
            coverImage = idCardImage.ifEmpty { "https://img.freepik.com/free-photo/view-of-yemen_1150-12349.jpg" },
            workPhotosBase64 = initialForensic,
            previewPrice = price,
            isVip = isVip,
            isVerified = true,
            isRecommended = true,
            subscriptionStatus = "APPROVED",
            isAvailable = true,
            rating = 5.0f,
            subscriptionExpiry = System.currentTimeMillis() + (30L * 24 * 60 * 60 * 1000),
            updatedAt = System.currentTimeMillis()
        )
        vm.db.collection("providers").document(newP.id).set(newP)
        vm.mainViewModel.homeViewModel._providers.value = vm.mainViewModel.homeViewModel._providers.value + newP
        FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
        if (forensicImage.isNotBlank() && forensicImage.length >= 300_000) {
            vm.viewModelScope.launch {
                val uploadedUrl = runCatching {
                    FirebaseStorageUploader.resolveBase64ToStorageUrl(
                        forensicImage,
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
        vm.mainViewModel.triggerNotification("✨ تم إضافة الفني $name يدوياً بالدليل اليمني بنجاح")
    }

    // ==========================================
    // 🖼️ معرض أعمال الفني (Portfolio)
    // ==========================================

    fun updateProviderPortfolio(providerId: String, images: List<String>) {
        if (!canEditProviderSelfOrStaff(providerId)) return
        try {
            vm.db.collection("providers").document(providerId)
                .update(mapOf("portfolioImages" to images, "updatedAt" to System.currentTimeMillis()))
            FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
        } catch (_: Exception) {
        }
    }

    fun addPortfolioImage(providerId: String, imageBase64: String) {
        if (!canEditProviderSelfOrStaff(providerId)) return
        vm.viewModelScope.launch {
            try {
                val uploadedUrl = FirebaseStorageUploader.resolveBase64ToStorageUrl(
                    imageBase64,
                    FirebaseStorageUploader.getPortfolioImagePath(providerId),
                    maxSizeBytes = 250 * 1024L
                )
                if (uploadedUrl.isBlank()) return@launch
                vm.db.collection("providers").document(providerId).get().addOnSuccessListener { snapshot ->
                    if (snapshot != null && snapshot.exists()) {
                        @Suppress("UNCHECKED_CAST")
                        val list = snapshot.get("portfolioImages") as? List<String> ?: emptyList()
                        val updated = list + uploadedUrl
                        vm.db.collection("providers").document(providerId)
                            .update(mapOf("portfolioImages" to updated, "updatedAt" to System.currentTimeMillis()))
                        FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    fun removePortfolioImage(providerId: String, index: Int) {
        if (!canEditProviderSelfOrStaff(providerId)) return
        try {
            vm.db.collection("providers").document(providerId).get().addOnSuccessListener { snapshot ->
                if (snapshot != null && snapshot.exists()) {
                    @Suppress("UNCHECKED_CAST")
                    val list = (snapshot.get("portfolioImages") as? List<String>)?.toMutableList() ?: mutableListOf()
                    if (index < list.size) {
                        list.removeAt(index)
                        vm.db.collection("providers").document(providerId)
                            .update(mapOf("portfolioImages" to list, "updatedAt" to System.currentTimeMillis()))
                        FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    fun clearPortfolio(providerId: String) {
        if (!canEditProviderSelfOrStaff(providerId)) return
        try {
            vm.db.collection("providers").document(providerId)
                .update(mapOf("portfolioImages" to emptyList<String>(), "updatedAt" to System.currentTimeMillis()))
            FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
        } catch (_: Exception) {
        }
    }
}
