package com.example.ui.viewmodels

import com.example.data.CategoryEntity
import com.example.data.CityEntity
import com.example.data.CustomProfileTabEntity
import com.example.data.sync.FirestoreDeltaSyncManager
import java.util.UUID

// ==========================================
// 🗂️ الأقسام والتصنيفات (Categories)
// ==========================================

internal fun AdminProvidersAndCatalogDelegate.addNewCategoryImpl(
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

internal fun AdminProvidersAndCatalogDelegate.editCategoryImpl(
    categoryId: String,
    newName: String,
    newIcon: String,
    parentId: String = "",
    isMainCategory: Boolean = true
) {
    if (!requireStaff("تعديل الأقسام")) return
    vm.db.collection("categories").document(categoryId).get()
        .addOnSuccessListener { snapshot ->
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
                    .addOnSuccessListener {
                        vm.mainViewModel.homeViewModel._categories.value =
                            vm.mainViewModel.homeViewModel._categories.value.map { if (it.id == categoryId) updated else it }
                        FirestoreDeltaSyncManager.bumpVersion(vm.db, "categories")
                        vm.mainViewModel.triggerNotification("✏️ تم تعديل القسم وتحديث هيكلته بنجاح: $newName")
                    }
                    .addOnFailureListener { err ->
                        vm.mainViewModel.triggerNotification("❌ فشل تعديل القسم: ${err.localizedMessage ?: "خطأ"}")
                    }
            }
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ تعذر جلب القسم: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun AdminProvidersAndCatalogDelegate.deleteCategoryImpl(categoryId: String) {
    vm.mainViewModel.homeViewModel.deleteCategory(categoryId)
}

internal fun AdminProvidersAndCatalogDelegate.togglePinCategoryImpl(categoryId: String) {
    if (!requireStaff("تثبيت الأقسام")) return
    vm.db.collection("categories").document(categoryId).get()
        .addOnSuccessListener { snapshot ->
            val cat = snapshot.toObject(CategoryEntity::class.java)
            if (cat != null) {
                val updated = cat.copy(isPinned = !cat.isPinned, updatedAt = System.currentTimeMillis())
                vm.db.collection("categories").document(categoryId).set(updated)
                    .addOnSuccessListener {
                        vm.mainViewModel.homeViewModel._categories.value =
                            vm.mainViewModel.homeViewModel._categories.value.map { if (it.id == categoryId) updated else it }
                        FirestoreDeltaSyncManager.bumpVersion(vm.db, "categories")
                        vm.mainViewModel.triggerNotification(
                            if (updated.isPinned) "📌 تم تثبيت القسم في البداية" else "🔓 تم إلغاء تثبيت القسم"
                        )
                    }
                    .addOnFailureListener { err ->
                        vm.mainViewModel.triggerNotification("❌ فشل تثبيت القسم: ${err.localizedMessage ?: "خطأ"}")
                    }
            }
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ تعذر جلب القسم: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun AdminProvidersAndCatalogDelegate.mergeCategoriesImpl(sourceCategoryId: String, targetCategoryId: String) {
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

internal fun AdminProvidersAndCatalogDelegate.saveCategoryEntityImpl(cat: CategoryEntity) {
    if (!requireStaff("حفظ الأقسام")) return
    val catId = cat.id.ifEmpty { UUID.randomUUID().toString().take(6) }
    val updated = cat.copy(id = catId, updatedAt = System.currentTimeMillis())
    vm.db.collection("categories").document(catId).set(updated)
        .addOnSuccessListener {
            vm.mainViewModel.homeViewModel._categories.value =
                vm.mainViewModel.homeViewModel._categories.value.filter { it.id != catId } + updated
            FirestoreDeltaSyncManager.bumpVersion(vm.db, "categories")
            vm.mainViewModel.triggerNotification("📁 تم حفظ وتحديث بيانات القسم: ${updated.name}")
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ فشل حفظ القسم: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun AdminProvidersAndCatalogDelegate.addSubCategoryImpl(parentId: String, nameAr: String, icon: String) {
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
        .addOnSuccessListener {
            vm.mainViewModel.homeViewModel._categories.value = vm.mainViewModel.homeViewModel._categories.value + subCat
            FirestoreDeltaSyncManager.bumpVersion(vm.db, "categories")
            vm.mainViewModel.triggerNotification("📂 تم إضافة قسم فرعي جديد: $nameAr")
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ فشل إضافة القسم الفرعي: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun AdminProvidersAndCatalogDelegate.convertCategoryTypeImpl(catId: String, newParentId: String, isMain: Boolean) {
    if (!requireStaff("تعديل تصنيف القسم")) return
    val cat = vm.mainViewModel.homeViewModel._categories.value.find { it.id == catId }
    if (cat != null) {
        val updated = cat.copy(parentId = newParentId, isMainCategory = isMain, updatedAt = System.currentTimeMillis())
        vm.db.collection("categories").document(catId).set(updated)
            .addOnSuccessListener {
                vm.mainViewModel.homeViewModel._categories.value =
                    vm.mainViewModel.homeViewModel._categories.value.map { if (it.id == catId) updated else it }
                FirestoreDeltaSyncManager.bumpVersion(vm.db, "categories")
                vm.mainViewModel.triggerNotification("🔄 تم تغيير تصنيف القسم بنجاح")
            }
            .addOnFailureListener { err ->
                vm.mainViewModel.triggerNotification("❌ فشل تغيير تصنيف القسم: ${err.localizedMessage ?: "خطأ"}")
            }
    }
}

internal fun AdminProvidersAndCatalogDelegate.reorderCategoriesImpl(newOrderedList: List<CategoryEntity>) {
    if (!requireStaff("ترتيب الأقسام")) return
    val now = System.currentTimeMillis()
    val ordered = newOrderedList.mapIndexed { index, cat -> cat.copy(order = index + 1, updatedAt = now) }
    val batch = vm.db.batch()
    ordered.forEach { cat ->
        batch.set(vm.db.collection("categories").document(cat.id), cat)
    }
    batch.commit()
        .addOnSuccessListener {
            vm.mainViewModel.homeViewModel._categories.value = ordered
            FirestoreDeltaSyncManager.bumpVersion(vm.db, "categories")
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ فشل حفظ ترتيب الأقسام: ${err.localizedMessage ?: "خطأ"}")
        }
}

// ==========================================
// 🏙️ المدن والمحافظات (Cities)
// ==========================================

internal fun AdminProvidersAndCatalogDelegate.addNewCityImpl(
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
        .addOnSuccessListener {
            vm.appState._cities.value = vm.appState._cities.value + city
            FirestoreDeltaSyncManager.bumpVersion(vm.db, "cities")
            vm.mainViewModel.triggerNotification("🏙️ تم إضافة مدينة/محافظة: $nameAr")
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ فشل إضافة المدينة: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun AdminProvidersAndCatalogDelegate.updateCityImpl(city: CityEntity) {
    if (!requireStaff("تعديل المدن")) return
    if (city.id.isEmpty()) return
    val updated = city.copy(updatedAt = System.currentTimeMillis())
    vm.db.collection("cities").document(updated.id).set(updated)
        .addOnSuccessListener {
            vm.appState._cities.value = vm.appState._cities.value.map { if (it.id == updated.id) updated else it }
            FirestoreDeltaSyncManager.bumpVersion(vm.db, "cities")
            vm.mainViewModel.triggerNotification("💾 تم تحديث بيانات المدينة/المحافظة: ${updated.nameAr}")
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ فشل تحديث المدينة: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun AdminProvidersAndCatalogDelegate.removeCityImpl(cityId: String) {
    if (!requireStaff("حذف المدن")) return
    vm.db.collection("cities").document(cityId).delete()
        .addOnSuccessListener {
            vm.appState._cities.value = vm.appState._cities.value.filter { it.id != cityId }
            FirestoreDeltaSyncManager.bumpVersion(vm.db, "cities", includeFullRefresh = true)
            vm.mainViewModel.triggerNotification("🗑️ تم حذف المدينة")
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ فشل حذف المدينة: ${err.localizedMessage ?: "خطأ"}")
        }
}

// ==========================================
// 📑 تبويبات الملف الشخصي المخصصة
// ==========================================

internal fun AdminProvidersAndCatalogDelegate.saveCustomProfileTabImpl(tab: CustomProfileTabEntity) {
    if (!requireStaff("حفظ التبويبات المخصصة")) return
    val targetId = if (tab.id.isEmpty()) UUID.randomUUID().toString().take(6) else tab.id
    val finalTab = tab.copy(id = targetId, updatedAt = System.currentTimeMillis())
    vm.db.collection("custom_profile_tabs").document(targetId).set(finalTab)
        .addOnSuccessListener {
            vm._customProfileTabs.value = vm._customProfileTabs.value.filter { it.id != targetId } + finalTab
            FirestoreDeltaSyncManager.bumpVersion(vm.db, "custom_profile_tabs")
            vm.mainViewModel.triggerNotification("📑 تم حفظ التبويب المخصص بنجاح: ${tab.title}")
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ فشل حفظ التبويب المخصص: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun AdminProvidersAndCatalogDelegate.deleteCustomProfileTabImpl(tabId: String) {
    if (!requireStaff("حذف التبويبات المخصصة")) return
    vm.db.collection("custom_profile_tabs").document(tabId).delete()
        .addOnSuccessListener {
            vm._customProfileTabs.value = vm._customProfileTabs.value.filter { it.id != tabId }
            FirestoreDeltaSyncManager.bumpVersion(vm.db, "custom_profile_tabs", includeFullRefresh = true)
            vm.mainViewModel.triggerNotification("🗑️ تم حذف التبويب المخصص")
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ فشل حذف التبويب المخصص: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun AdminProvidersAndCatalogDelegate.toggleCustomProfileTabImpl(tabId: String) {
    if (!requireStaff("تبديل حالة التبويب")) return
    val current = vm._customProfileTabs.value.find { it.id == tabId }
    if (current != null) {
        val updated = current.copy(isEnabled = !current.isEnabled, updatedAt = System.currentTimeMillis())
        vm.db.collection("custom_profile_tabs").document(tabId).set(updated)
            .addOnSuccessListener {
                vm._customProfileTabs.value = vm._customProfileTabs.value.map { if (it.id == tabId) updated else it }
                FirestoreDeltaSyncManager.bumpVersion(vm.db, "custom_profile_tabs")
                vm.mainViewModel.triggerNotification(
                    if (updated.isEnabled) "🟢 تم تفعيل التبويب" else "🔴 تم إيقاف التبويب"
                )
            }
            .addOnFailureListener { err ->
                vm.mainViewModel.triggerNotification("❌ فشل تغيير حالة التبويب: ${err.localizedMessage ?: "خطأ"}")
            }
    }
}
