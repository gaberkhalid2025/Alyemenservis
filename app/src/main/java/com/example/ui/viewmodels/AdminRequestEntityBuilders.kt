package com.example.ui.viewmodels

import androidx.lifecycle.viewModelScope
import com.example.data.JobEntity
import com.example.data.PendingProviderEntity
import com.example.data.PropertyEntity
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.data.repositories.MallRepository
import com.example.utils.FirebaseStorageUploader
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

internal data class ApprovalContext(
    val request: PendingProviderEntity,
    val cleanPhone: String,
    val resolvedCityId: String,
    val resolvedLat: Double,
    val resolvedLng: Double,
    val resolvedWorkingHours: String,
    val decryptedSelfie: String,
    val decryptedIdCard: String,
    val decryptedWorkPhotos: List<String>,
    val resolvedPasswordHash: String
)

internal suspend fun finalizeApprovalCleanupOp(
    vm: AdminViewModel,
    requestId: String,
    cleanPhone: String
) {
    val now = System.currentTimeMillis()
    val joinReqUpdates = mapOf(
        "status" to "APPROVED",
        "approvalStatus" to "APPROVED",
        "isActive" to true,
        "approvedAt" to now,
        "updatedAt" to now
    )
    try {
        vm.db.collection("join_requests").document(requestId).update(joinReqUpdates).await()
    } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("AdminRequestEntityBuilders", ignoredErr) }
    if (cleanPhone.isNotEmpty() && cleanPhone != requestId) {
        try {
            vm.db.collection("join_requests").document(cleanPhone).update(joinReqUpdates).await()
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("AdminRequestEntityBuilders", ignoredErr) }
    }
    try {
        vm.db.collection("pending_providers").document(requestId).delete().await()
    } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("AdminRequestEntityBuilders", ignoredErr) }
    if (cleanPhone.isNotEmpty() && cleanPhone != requestId) {
        try {
            vm.db.collection("pending_providers").document(cleanPhone).delete().await()
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("AdminRequestEntityBuilders", ignoredErr) }
    }
    vm._pendingProviders.value = vm._pendingProviders.value.filter { it.id != requestId }
}

internal fun approveStoreOrMallRequest(vm: AdminViewModel, ctx: ApprovalContext) {
    val request = ctx.request
    val cleanPhone = ctx.cleanPhone
    val catUpper = request.categoryId.uppercase()
    val profUpper = request.profession.uppercase()
    val isMallReq = catUpper == "MALL" || profUpper == "MALL_OWNER"
    val storeId = "store_" + cleanPhone
    val resolvedCategory = when {
        isMallReq -> "مراكز تجارية ومولات"
        catUpper == "RESTAURANT" -> "مطاعم وكافيهات"
        catUpper == "MEDICAL" -> "مراكز طبية وعيادات"
        else -> "محلات ومراكز تجارية"
    }
    val resolvedSectionId = when {
        isMallReq -> "malls"
        catUpper == "RESTAURANT" -> "restaurants"
        catUpper == "MEDICAL" -> "medical"
        else -> "stores"
    }
    vm.viewModelScope.launch {
        try {
            // ق3: عدم رفع صورة الهوية على المسارات العامة (stores/.../verification_doc.pdf)
            val resolvedStoreDocUrl = ""
            val resolvedLogoUrl = if (ctx.decryptedSelfie.isNotBlank()) {
                withTimeoutOrNull(12_000L) {
                    FirebaseStorageUploader.resolveBase64ToStorageUrl(
                        ctx.decryptedSelfie,
                        FirebaseStorageUploader.getStoreLogoPath(storeId)
                    )
                }.orEmpty()
            } else ""
            val resolvedGallery = ctx.decryptedWorkPhotos.mapIndexed { idx, img ->
                withTimeoutOrNull(12_000L) {
                    FirebaseStorageUploader.resolveBase64ToStorageUrl(
                        img,
                        FirebaseStorageUploader.getStorePhotoPath(storeId, idx)
                    )
                }.orEmpty()
            }.filter { it.isNotBlank() }

            val newStore = StoreEntity(
                id = storeId,
                name = request.name,
                description = request.description.ifBlank { request.specialization.ifBlank { "محل تجاري معتمد وموثق" } },
                ownerId = cleanPhone.ifBlank { request.phone },
                ownerName = request.name,
                phone = cleanPhone.ifBlank { request.phone },
                localNeighborhood = request.localNeighborhood,
                cityId = ctx.resolvedCityId,
                sectionId = resolvedSectionId,
                categoryId = resolvedCategory,
                coverImage = resolvedGallery.firstOrNull() ?: resolvedLogoUrl,
                logoImage = resolvedLogoUrl,
                workingHours = ctx.resolvedWorkingHours,
                latitude = ctx.resolvedLat,
                longitude = ctx.resolvedLng,
                images = resolvedGallery,
                isActive = true,
                isApproved = true,
                isVerified = true,
                isPinned = false,
                isDeleted = false,
                rating = 0.0f,
                passwordHash = "",
                pdfFileBase64 = resolvedStoreDocUrl,
                productAttachmentsJson = request.productAttachmentsJson,
                updatedAt = System.currentTimeMillis()
            )
            withTimeoutOrNull(10_000L) {
                vm.db.collection("stores").document(storeId).set(newStore).await()
                true
            } ?: throw IllegalStateException("انتهت مهلة حفظ بيانات المتجر على الخادم")
            if (isMallReq) {
                val initialMall = MallRepository.defaultMallFromStore(newStore)
                withTimeoutOrNull(8_000L) {
                    vm.db.collection("malls").document(storeId).set(initialMall, SetOptions.merge()).await()
                }
            }
            if (request.id != storeId) {
                try { vm.db.collection("stores").document(request.id).delete().await() } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("AdminRequestEntityBuilders", ignoredErr) }
            }
            if (cleanPhone.isNotEmpty() && cleanPhone != storeId) {
                try { vm.db.collection("stores").document(cleanPhone).delete().await() } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("AdminRequestEntityBuilders", ignoredErr) }
            }

            val updatedStores = vm._stores.value.filter {
                it.id != storeId && it.id != request.id && it.phone.trim().replace(" ", "").replace("+", "") != cleanPhone
            } + newStore
            vm._stores.value = updatedStores
            vm.appContext?.let { appCtx ->
                runCatching {
                    com.example.data.LocalAppCacheManager.getShared(appCtx).saveTypedCache(
                        key = "stores",
                        items = updatedStores,
                        clazz = StoreEntity::class.java,
                        version = 0L,
                        fullVersion = 0L,
                        syncedAt = System.currentTimeMillis()
                    )
                }
            }
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "stores")

            finalizeApprovalCleanupOp(vm, request.id, cleanPhone)

            val (approvalTitle, approvalMsg, toastMsg) = when {
                isMallReq -> Triple(
                    "🎉 تهانينا! تم تفعيل المركز التجاري بنجاح",
                    "مرحباً بك، تم اعتماد وتفعيل المركز التجاري '${request.name}' بنجاح! يمكنك الآن إدارة الطوابق ودليل المحلات المستأجرة مباشرة من لوحة تحكم المول.",
                    "✅ تم تفعيل المركز التجاري ${request.name}"
                )
                catUpper == "RESTAURANT" -> Triple(
                    "🎉 تهانينا! تم تفعيل مطعمك / كافيهك بنجاح",
                    "مرحباً بك، لقد تم مراجعة وتفعيل مطعمك '${request.name}' بنجاح في دليل المطاعم والكافيهات! يمكنك الآن إدارة قائمتك وحجوزاتك مباشرة من شاشة الانضمام.",
                    "✅ تم تفعيل مطعم ${request.name}"
                )
                catUpper == "MEDICAL" -> Triple(
                    "🎉 تهانينا! تم تفعيل مركزك الطبي / عيادتك بنجاح",
                    "مرحباً بك، لقد تم مراجعة وتفعيل مركزك الطبي/عيادتك '${request.name}' بنجاح في الدليل الطبي! يمكنك الآن استقبال حجوزات المواعيد وإدارتها مباشرة من شاشة الانضمام.",
                    "✅ تم تفعيل المركز الطبي ${request.name}"
                )
                else -> Triple(
                    "🎉 تهانينا! تم تفعيل متجرك بنجاح",
                    "مرحباً بك يا غالي، لقد تم مراجعة وتفعيل متجرك/محلك '${request.name}' بنجاح في التطبيق! يمكنك الآن إضافة منتجاتك وإدارة متجرك مباشرة من شاشة الانضمام.",
                    "✅ تم تفعيل متجر ${request.name}"
                )
            }

            vm.mainViewModel.addNotification(
                title = approvalTitle,
                message = approvalMsg,
                targetType = "USER",
                targetValue = request.phone
            )
            vm.mainViewModel.triggerNotification(toastMsg)
        } catch (e: Exception) {
            vm.mainViewModel.triggerNotification("❌ تعذر اعتماد طلب ${request.name}: ${e.localizedMessage ?: "يرجى المحاولة مجدداً"}")
        }
    }
}

internal fun approvePropertyRequest(vm: AdminViewModel, ctx: ApprovalContext) {
    val request = ctx.request
    val cleanPhone = ctx.cleanPhone
    val isAdditionalListing = request.id.startsWith("prop_add_")
    val existingOffice = if (isAdditionalListing) {
        vm._properties.value.firstOrNull {
            it.id == "prop_$cleanPhone" || it.phone.trim().replace(" ", "").replace("+", "") == cleanPhone
        }
    } else null
    val propId = if (isAdditionalListing) {
        "prop_${cleanPhone}_${System.currentTimeMillis()}"
    } else {
        "prop_$cleanPhone"
    }
    val propPrice = try {
        request.chatRecipientId.toDouble()
    } catch (_: Exception) {
        0.0
    }
    vm.viewModelScope.launch {
        try {
            // ق3: عدم رفع صورة الهوية على المسارات العامة (properties/.../verification_doc.pdf)
            val resolvedPropDocUrl = ""
            val resolvedMainPhoto = if (ctx.decryptedSelfie.isNotBlank()) {
                withTimeoutOrNull(12_000L) {
                    FirebaseStorageUploader.resolveBase64ToStorageUrl(
                        ctx.decryptedSelfie,
                        FirebaseStorageUploader.getPropertyPhotoPath(propId, 0)
                    )
                }.orEmpty()
            } else ""
            val resolvedPropGallery = (listOf(resolvedMainPhoto) + ctx.decryptedWorkPhotos.mapIndexed { idx, img ->
                withTimeoutOrNull(12_000L) {
                    FirebaseStorageUploader.resolveBase64ToStorageUrl(
                        img,
                        FirebaseStorageUploader.getPropertyPhotoPath(propId, idx + 1)
                    )
                }.orEmpty()
            }).filter { it.isNotBlank() }.distinct()

            val newProp = PropertyEntity(
                id = propId,
                title = request.name,
                description = request.description.ifBlank { request.specialization.ifBlank { "عقار معلن وموثق" } },
                phone = cleanPhone.ifBlank { request.phone },
                ownerId = cleanPhone.ifBlank { request.phone },
                ownerName = existingOffice?.ownerName?.ifBlank { request.name } ?: request.name,
                localNeighborhood = request.localNeighborhood.ifBlank { existingOffice?.localNeighborhood.orEmpty() },
                cityId = ctx.resolvedCityId.ifBlank { existingOffice?.cityId.orEmpty() },
                latitude = if (ctx.resolvedLat != 0.0) ctx.resolvedLat else (existingOffice?.latitude ?: 0.0),
                longitude = if (ctx.resolvedLng != 0.0) ctx.resolvedLng else (existingOffice?.longitude ?: 0.0),
                images = resolvedPropGallery,
                isActive = true,
                isApproved = true,
                isVerified = true,
                isPinned = false,
                isDeleted = false,
                rating = 0.0f,
                passwordHash = "",
                price = propPrice,
                pdfFileBase64 = resolvedPropDocUrl,
                productAttachmentsJson = request.productAttachmentsJson,
                updatedAt = System.currentTimeMillis()
            )
            withTimeoutOrNull(10_000L) {
                vm.db.collection("properties").document(propId).set(newProp).await()
                true
            } ?: throw IllegalStateException("انتهت مهلة حفظ بيانات العقار على الخادم")
            if (!isAdditionalListing && request.id != propId) {
                try { vm.db.collection("properties").document(request.id).delete().await() } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("AdminRequestEntityBuilders", ignoredErr) }
            }
            if (!isAdditionalListing && cleanPhone.isNotEmpty() && cleanPhone != propId) {
                try { vm.db.collection("properties").document(cleanPhone).delete().await() } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("AdminRequestEntityBuilders", ignoredErr) }
            }

            val updatedProps = if (isAdditionalListing) {
                vm._properties.value.filter { it.id != propId && it.id != request.id } + newProp
            } else {
                vm._properties.value.filter {
                    it.id != propId && it.id != request.id && it.phone.trim().replace(" ", "").replace("+", "") != cleanPhone
                } + newProp
            }
            vm._properties.value = updatedProps
            vm.appContext?.let { appCtx ->
                runCatching {
                    com.example.data.LocalAppCacheManager.getShared(appCtx).saveTypedCache(
                        key = "properties",
                        items = updatedProps,
                        clazz = PropertyEntity::class.java,
                        version = 0L,
                        fullVersion = 0L,
                        syncedAt = System.currentTimeMillis()
                    )
                }
            }
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "properties")

            finalizeApprovalCleanupOp(vm, request.id, cleanPhone)

            vm.mainViewModel.addNotification(
                title = "🎉 تهانينا! تم تفعيل إعلان عقارك بنجاح",
                message = "مرحباً بك، لقد تم مراجعة وتفعيل عقارك '${request.name}' بنجاح في دليل العقارات المعتمد! يمكنك تعديله وإدارته ورؤية تعليقات العملاء مباشرة من شاشة الانضمام.",
                targetType = "USER",
                targetValue = request.phone
            )
            vm.mainViewModel.triggerNotification("✅ تم تفعيل عقار ${request.name}")
        } catch (e: Exception) {
            vm.mainViewModel.triggerNotification("❌ تعذر اعتماد عقار ${request.name}: ${e.localizedMessage ?: "يرجى المحاولة مجدداً"}")
        }
    }
}

