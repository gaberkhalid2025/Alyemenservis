package com.example.ui.viewmodels

import androidx.lifecycle.viewModelScope
import com.example.data.JobEntity
import com.example.data.ProviderEntity
import com.example.utils.FirebaseStorageUploader
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

internal fun approveJobPosterRequest(vm: AdminViewModel, ctx: ApprovalContext) {
    val request = ctx.request
    val cleanPhone = ctx.cleanPhone
    val jobId = "job_" + cleanPhone
    val newJob = JobEntity(
        id = jobId,
        title = request.customCategoryName.ifBlank { "وظيفة - " + request.name },
        companyName = request.name,
        phone = cleanPhone.ifBlank { request.phone },
        cityId = ctx.resolvedCityId,
        address = request.localNeighborhood,
        description = request.description.ifBlank { request.specialization.ifBlank { "إعلان وظيفة معتمد وموثق" } },
        requirements = request.qualification,
        isActive = true,
        isApproved = true,
        updatedAt = System.currentTimeMillis()
    )
    vm.viewModelScope.launch {
        try {
            vm.db.collection("jobs").document(jobId).set(newJob).await()
            if (request.id != jobId) {
                try { vm.db.collection("jobs").document(request.id).delete().await() } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("AdminRequestEntityBuildersSecondary", ignoredErr) }
            }
            if (cleanPhone.isNotEmpty() && cleanPhone != jobId) {
                try { vm.db.collection("jobs").document(cleanPhone).delete().await() } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("AdminRequestEntityBuildersSecondary", ignoredErr) }
            }

            vm._jobs.value = vm._jobs.value.filter {
                it.id != jobId && it.id != request.id && it.phone.trim().replace(" ", "").replace("+", "") != cleanPhone
            } + newJob
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "jobs")

            finalizeApprovalCleanupOp(vm, request.id, cleanPhone)

            vm.mainViewModel.addNotification(
                title = "🎉 تهانينا! تم تفعيل إعلان وظيفتك بنجاح",
                message = "مرحباً بك، لقد تم مراجعة ونشر إعلان وظيفتك '${request.name}' بنجاح! يمكنك إدارتها الآن مباشرة من شاشة الانضمام.",
                targetType = "USER",
                targetValue = request.phone
            )
            vm.mainViewModel.triggerNotification("✅ تم تفعيل إعلان وظيفة ${request.name}")
        } catch (e: Exception) {
            vm.mainViewModel.triggerNotification("❌ تعذر اعتماد إعلان وظيفة ${request.name}: ${e.localizedMessage ?: "يرجى المحاولة مجدداً"}")
        }
    }
}

internal fun approveJobSeekerRequest(vm: AdminViewModel, ctx: ApprovalContext) {
    val request = ctx.request
    val cleanPhone = ctx.cleanPhone
    val seekerMap = mapOf(
        "id" to request.id,
        "name" to request.name,
        "phone" to cleanPhone,
        "profession" to request.customCategoryName.ifBlank { "باحث عن عمل" },
        "city" to request.area,
        "isApproved" to true,
        "status" to "APPROVED",
        "createdAt" to System.currentTimeMillis()
    )
    vm.viewModelScope.launch {
        try {
            vm.db.collection("job_seekers").document(request.id).set(seekerMap).await()
            if (cleanPhone.isNotEmpty() && cleanPhone != request.id) {
                vm.db.collection("job_seekers").document(cleanPhone).set(seekerMap).await()
            }
            finalizeApprovalCleanupOp(vm, request.id, cleanPhone)
            vm.mainViewModel.addNotification(
                title = "🎉 تهانينا! تم اعتماد ملفك كباحث عن عمل",
                message = "مرحباً بك يا غالي، تم اعتماد ملفك في قسم التوظيف والبحث عن عمل بنجاح!",
                targetType = "USER",
                targetValue = request.phone
            )
            vm.mainViewModel.triggerNotification("✅ تم اعتماد ملف المتقدم ${request.name}")
        } catch (e: Exception) {
            vm.mainViewModel.triggerNotification("❌ تعذر اعتماد ملف المتقدم ${request.name}: ${e.localizedMessage ?: "يرجى المحاولة مجدداً"}")
        }
    }
}

internal fun approveClientRequest(vm: AdminViewModel, ctx: ApprovalContext) {
    val request = ctx.request
    val cleanPhone = ctx.cleanPhone
    val now = System.currentTimeMillis()
    val canonicalId = cleanPhone.ifBlank { request.id }
    val userMap = mutableMapOf<String, Any>(
        "id" to canonicalId,
        "name" to request.name,
        "fullName" to request.name,
        "phone" to cleanPhone,
        "residence" to request.area,
        "city" to request.area,
        "status" to "APPROVED",
        "approvalStatus" to "APPROVED",
        "isApproved" to true,
        "isBlocked" to false,
        "updatedAt" to now,
        "createdAt" to now
    )
    if (ctx.resolvedPasswordHash.isNotBlank()) {
        userMap["passwordHash"] = ctx.resolvedPasswordHash
    }
    vm.viewModelScope.launch {
        try {
            withTimeoutOrNull(10_000L) {
                vm.db.collection("users").document(request.id).set(userMap, SetOptions.merge()).await()
                if (cleanPhone.isNotEmpty() && cleanPhone != request.id) {
                    vm.db.collection("users").document(cleanPhone).set(userMap, SetOptions.merge()).await()
                }
                vm.db.collection("registered_users").document(canonicalId).set(userMap, SetOptions.merge()).await()
                if (request.id.isNotBlank() && request.id != canonicalId) {
                    vm.db.collection("registered_users").document(request.id).set(userMap + ("id" to request.id), SetOptions.merge()).await()
                }
                true
            } ?: throw IllegalStateException("انتهت مهلة حفظ بيانات المستخدم على الخادم")

            val updatedUsers = vm._registeredUsersList.value.filter {
                val p = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(it["phone"]?.toString().orEmpty())
                it["id"]?.toString() != canonicalId && it["id"]?.toString() != request.id && p != cleanPhone
            } + userMap
            vm._registeredUsersList.value = updatedUsers
            vm._registeredUsersCount.value = updatedUsers.size
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersionForCollection(vm.db, "registered_users")
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersionForCollection(vm.db, "users")

            finalizeApprovalCleanupOp(vm, request.id, cleanPhone)
            vm.mainViewModel.addNotification(
                title = "🎉 تهانينا! تم تفعيل حسابك بنجاح",
                message = "مرحباً بك يا غالي، تم تفعيل حسابك كعميل مسجل بنجاح!",
                targetType = "USER",
                targetValue = request.phone
            )
            vm.mainViewModel.triggerNotification("✅ تم تفعيل حساب المستخدم ${request.name}")
        } catch (e: Exception) {
            vm.mainViewModel.triggerNotification("❌ تعذر تفعيل حساب ${request.name}: ${e.localizedMessage ?: "يرجى المحاولة مجدداً"}")
        }
    }
}

internal fun approveTechnicianProviderRequest(vm: AdminViewModel, ctx: ApprovalContext) {
    val request = ctx.request
    val cleanPhone = ctx.cleanPhone
    val providerId = "prov_" + cleanPhone
    vm.viewModelScope.launch {
        try {
            val resolvedProfileUrl = if (ctx.decryptedSelfie.isNotBlank()) {
                withTimeoutOrNull(12_000L) {
                    FirebaseStorageUploader.resolveBase64ToStorageUrl(
                        ctx.decryptedSelfie,
                        FirebaseStorageUploader.getProviderProfilePath(providerId)
                    )
                }.orEmpty()
            } else ""
            val resolvedWorkGallery = ctx.decryptedWorkPhotos.mapIndexed { idx, img ->
                withTimeoutOrNull(12_000L) {
                    FirebaseStorageUploader.resolveBase64ToStorageUrl(
                        img,
                        FirebaseStorageUploader.getProviderWorkPhotoPath(providerId, idx)
                    )
                }.orEmpty()
            }.filter { it.isNotBlank() }

            val approvedProvider = ProviderEntity(
                id = providerId,
                name = request.name,
                phone = cleanPhone.ifBlank { request.phone },
                categoryId = request.categoryId,
                area = request.area,
                isVip = false,
                subscriptionStatus = "APPROVED",
                isAvailable = true,
                cityId = ctx.resolvedCityId,
                localNeighborhood = request.localNeighborhood,
                rating = 0.0f,
                coverImage = resolvedWorkGallery.firstOrNull() ?: resolvedProfileUrl,
                profileImage = resolvedProfileUrl,
                latitude = ctx.resolvedLat,
                longitude = ctx.resolvedLng,
                workPhotosBase64 = resolvedWorkGallery,
                productAttachmentsJson = request.productAttachmentsJson,
                specialization = request.specialization.ifBlank { request.description },
                isBlocked = false,
                customCategoryName = request.customCategoryName,
                passwordHash = "",
                isDeleted = false,
                deletedAt = null,
                updatedAt = System.currentTimeMillis(),
                isApproved = true
            )
            withTimeoutOrNull(10_000L) {
                vm.db.collection("providers").document(approvedProvider.id).set(approvedProvider).await()
                true
            } ?: throw IllegalStateException("انتهت مهلة حفظ بيانات الفني على الخادم")

            val currentProviders = vm.mainViewModel.homeViewModel._providers.value.filter {
                it.id != approvedProvider.id && it.phone.trim().replace(" ", "").replace("+", "") != cleanPhone
            }.toMutableList()
            currentProviders.add(approvedProvider)
            vm.mainViewModel.homeViewModel._providers.value = currentProviders
            vm.appContext?.let { appCtx ->
                runCatching {
                    com.example.data.LocalAppCacheManager.getShared(appCtx).saveTypedCache(
                        key = "providers",
                        items = currentProviders,
                        clazz = ProviderEntity::class.java,
                        version = 0L,
                        fullVersion = 0L,
                        syncedAt = System.currentTimeMillis()
                    )
                }
            }
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
            vm.mainViewModel.applyFilters()

            finalizeApprovalCleanupOp(vm, request.id, cleanPhone)

            vm.mainViewModel.addNotification(
                title = "🎉 تهانينا! تم قبول انضمامك كفني معتمد",
                message = "مرحباً بك يا غالي، لقد تم قبول طلب انضمامك كمهني معتمد وأصبحت الآن نشطاً في دليل كل خدمات اليمن! حسابك يظهر الآن لجميع العملاء.",
                targetType = "USER",
                targetValue = request.phone
            )

            vm.mainViewModel.triggerNotification("✅ تم قبول طلب ${request.name}")
        } catch (e: Exception) {
            vm.mainViewModel.triggerNotification("❌ تعذر اعتماد الفني ${request.name}: ${e.localizedMessage ?: "يرجى المحاولة مجدداً"}")
        }
    }
}
