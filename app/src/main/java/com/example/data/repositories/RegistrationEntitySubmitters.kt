package com.example.data.repositories

import com.example.data.models.JoinRequestEntity
import com.example.domain.entities.RegistrationEntity

internal suspend fun RegistrationRepositoryImpl.registerStoreImpl(store: RegistrationEntity.Store): Result<String> {
    return try {
        val (cleanPhone, cleanPassword) = validatePhoneAndPassword(store.phone, store.rawPassword)
            .getOrElse { return Result.failure(it) }
        if (checkExistingPendingRequest(cleanPhone)) {
            return Result.failure(Exception("يوجد طلب انضمام متجر قيد المراجعة بالفعل لرقم الهاتف هذا"))
        }

        val id = "${cleanPhone}_STORE"
        val currentUid = ensureRegisteredAuthUid(cleanPhone, cleanPassword)
        val hashedPassword = com.example.utils.PasswordHasher.hash(cleanPassword)
        val request = JoinRequestEntity(
            id = id,
            type = "STORE",
            status = "PENDING",
            businessName = store.storeName.trim(),
            ownerName = store.ownerName.trim(),
            fullName = store.ownerName.trim(),
            phone = cleanPhone,
            passwordHash = hashedPassword,
            categoryId = store.storeCategory.trim(),
            categoryName = store.storeCategory.trim(),
            city = store.city.trim(),
            area = store.addressDetails.trim(),
            logoImage = store.logoUrl,
            workImages = store.storeImages,
            approvalStatus = "PENDING",
            submittedAt = System.currentTimeMillis(),
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            uid = currentUid,
            userId = currentUid
        )

        val pendingMap = mapOf(
            "id" to id,
            "ownerId" to currentUid,
            "name" to store.storeName.trim(),
            "ownerName" to store.ownerName.trim(),
            "phone" to cleanPhone,
            "categoryId" to "STORE",
            "customCategoryName" to store.storeCategory.trim(),
            "area" to store.city.trim(),
            "localNeighborhood" to store.addressDetails.trim(),
            "status" to "PENDING",
            "profession" to "STORE_OWNER",
            "providerType" to "STORE_OWNER",
            "selfiePhotoBase64" to store.logoUrl,
            "workPhotosBase64" to store.storeImages,
            "password" to "",
            "passwordHash" to hashedPassword,
            "createdAt" to System.currentTimeMillis()
        )

        val savedId = commitRegistrationBatch(
            cleanPhone = cleanPhone,
            type = "STORE",
            baseId = id,
            requestPayload = request,
            pendingMap = pendingMap,
            withRetryRequest = { retryId -> request.copy(id = retryId) }
        )

        sendAdminJoinNotification(savedId, request.businessName, cleanPhone, "STORE")
        Result.success(savedId)
    } catch (e: Exception) {
        com.example.utils.SafeLog.error("RegistrationRepository", "Error registering store", e)
        Result.failure(e)
    }
}

internal suspend fun RegistrationRepositoryImpl.registerRestaurantImpl(restaurant: RegistrationEntity.Restaurant): Result<String> {
    return try {
        val (cleanPhone, cleanPassword) = validatePhoneAndPassword(restaurant.phone, restaurant.rawPassword)
            .getOrElse { return Result.failure(it) }
        if (checkExistingPendingRequest(cleanPhone)) {
            return Result.failure(Exception("يوجد طلب انضمام مطعم قيد المراجعة بالفعل لرقم الهاتف هذا"))
        }

        val id = "${cleanPhone}_RESTAURANT"
        val currentUid = ensureRegisteredAuthUid(cleanPhone, cleanPassword)
        val hashedPassword = com.example.utils.PasswordHasher.hash(cleanPassword)
        val request = JoinRequestEntity(
            id = id,
            type = "RESTAURANT",
            status = "PENDING",
            businessName = restaurant.restaurantName.trim(),
            ownerName = restaurant.ownerName.trim(),
            fullName = restaurant.ownerName.trim(),
            phone = cleanPhone,
            passwordHash = hashedPassword,
            categoryId = restaurant.cuisineType.trim(),
            categoryName = restaurant.cuisineType.trim(),
            city = restaurant.city.trim(),
            area = restaurant.addressDetails.trim(),
            logoImage = restaurant.logoUrl,
            workImages = restaurant.menuImageUrls,
            approvalStatus = "PENDING",
            submittedAt = System.currentTimeMillis(),
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            uid = currentUid,
            userId = currentUid
        )

        val pendingMap = mapOf(
            "id" to id,
            "ownerId" to currentUid,
            "name" to restaurant.restaurantName.trim(),
            "ownerName" to restaurant.ownerName.trim(),
            "phone" to cleanPhone,
            "categoryId" to "RESTAURANT",
            "customCategoryName" to restaurant.cuisineType.trim(),
            "area" to restaurant.city.trim(),
            "localNeighborhood" to restaurant.addressDetails.trim(),
            "status" to "PENDING",
            "profession" to "STORE_OWNER",
            "providerType" to "STORE_OWNER",
            "selfiePhotoBase64" to restaurant.logoUrl,
            "workPhotosBase64" to restaurant.menuImageUrls,
            "password" to "",
            "passwordHash" to hashedPassword,
            "createdAt" to System.currentTimeMillis()
        )

        val savedId = commitRegistrationBatch(
            cleanPhone = cleanPhone,
            type = "RESTAURANT",
            baseId = id,
            requestPayload = request,
            pendingMap = pendingMap,
            withRetryRequest = { retryId -> request.copy(id = retryId) }
        )

        sendAdminJoinNotification(savedId, request.businessName, cleanPhone, "RESTAURANT")
        Result.success(savedId)
    } catch (e: Exception) {
        com.example.utils.SafeLog.error("RegistrationRepository", "Error registering restaurant", e)
        Result.failure(e)
    }
}

internal suspend fun RegistrationRepositoryImpl.registerMedicalCenterImpl(medical: RegistrationEntity.MedicalCenter): Result<String> {
    return try {
        val (cleanPhone, cleanPassword) = validatePhoneAndPassword(medical.phone, medical.rawPassword)
            .getOrElse { return Result.failure(it) }
        if (checkExistingPendingRequest(cleanPhone)) {
            return Result.failure(Exception("يوجد طلب انضمام مركز طبي قيد المراجعة بالفعل لرقم الهاتف هذا"))
        }

        val id = "${cleanPhone}_MEDICAL"
        val currentUid = ensureRegisteredAuthUid(cleanPhone, cleanPassword)
        val hashedPassword = com.example.utils.PasswordHasher.hash(cleanPassword)
        val request = JoinRequestEntity(
            id = id,
            type = "MEDICAL",
            status = "PENDING",
            businessName = medical.centerName.trim(),
            ownerName = medical.doctorName.trim(),
            fullName = medical.doctorName.trim(),
            phone = cleanPhone,
            passwordHash = hashedPassword,
            categoryId = medical.specialtyCategory.trim(),
            categoryName = medical.specialtyCategory.trim(),
            city = medical.city.trim(),
            area = medical.addressDetails.trim(),
            logoImage = medical.logoUrl,
            approvalStatus = "PENDING",
            submittedAt = System.currentTimeMillis(),
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            uid = currentUid,
            userId = currentUid
        )

        val pendingMap = mapOf(
            "id" to id,
            "ownerId" to currentUid,
            "name" to medical.centerName.trim(),
            "ownerName" to medical.doctorName.trim(),
            "phone" to cleanPhone,
            "categoryId" to "MEDICAL",
            "customCategoryName" to medical.specialtyCategory.trim(),
            "area" to medical.city.trim(),
            "localNeighborhood" to medical.addressDetails.trim(),
            "status" to "PENDING",
            "profession" to "STORE_OWNER",
            "providerType" to "STORE_OWNER",
            "selfiePhotoBase64" to medical.logoUrl,
            "password" to "",
            "passwordHash" to hashedPassword,
            "createdAt" to System.currentTimeMillis()
        )

        val savedId = commitRegistrationBatch(
            cleanPhone = cleanPhone,
            type = "MEDICAL",
            baseId = id,
            requestPayload = request,
            pendingMap = pendingMap,
            withRetryRequest = { retryId -> request.copy(id = retryId) }
        )

        sendAdminJoinNotification(savedId, request.businessName, cleanPhone, "MEDICAL")
        Result.success(savedId)
    } catch (e: Exception) {
        com.example.utils.SafeLog.error("RegistrationRepository", "Error registering medical center", e)
        Result.failure(e)
    }
}

internal suspend fun RegistrationRepositoryImpl.registerPropertyImpl(property: RegistrationEntity.Property): Result<String> {
    return try {
        val (cleanPhone, cleanPassword) = validatePhoneAndPassword(property.phone, property.rawPassword)
            .getOrElse { return Result.failure(it) }
        if (checkExistingPendingRequest(cleanPhone)) {
            return Result.failure(Exception("يوجد طلب إضافة عقار قيد المراجعة بالفعل لرقم الهاتف هذا"))
        }

        val id = "${cleanPhone}_PROPERTY"
        val currentUid = ensureRegisteredAuthUid(cleanPhone, cleanPassword)
        val hashedPassword = com.example.utils.PasswordHasher.hash(cleanPassword)
        val request = JoinRequestEntity(
            id = id,
            type = "PROPERTY",
            status = "PENDING",
            propertyTitle = property.title.trim(),
            propertyType = property.propertyType.trim(),
            categoryId = property.category.trim(),
            categoryName = property.category.trim(),
            ownerName = property.ownerName.trim(),
            fullName = property.ownerName.trim(),
            phone = cleanPhone,
            passwordHash = hashedPassword,
            city = property.city.trim(),
            area = property.areaDetails.trim(),
            price = property.priceYer,
            workImages = property.imageUrls,
            approvalStatus = "PENDING",
            submittedAt = System.currentTimeMillis(),
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            uid = currentUid,
            userId = currentUid
        )

        val pendingMap = mapOf(
            "id" to id,
            "ownerId" to currentUid,
            "name" to property.title.trim(),
            "ownerName" to property.ownerName.trim(),
            "phone" to cleanPhone,
            "categoryId" to "PROPERTY",
            "customCategoryName" to property.category.trim(),
            "area" to property.city.trim(),
            "localNeighborhood" to property.areaDetails.trim(),
            "status" to "PENDING",
            "profession" to "PROPERTY_OWNER",
            "providerType" to "PROPERTY_OWNER",
            "selfiePhotoBase64" to property.imageUrls.firstOrNull().orEmpty(),
            "workPhotosBase64" to property.imageUrls,
            "password" to "",
            "passwordHash" to hashedPassword,
            "createdAt" to System.currentTimeMillis()
        )

        val savedId = commitRegistrationBatch(
            cleanPhone = cleanPhone,
            type = "PROPERTY",
            baseId = id,
            requestPayload = request,
            pendingMap = pendingMap,
            withRetryRequest = { retryId -> request.copy(id = retryId) }
        )

        sendAdminJoinNotification(savedId, request.propertyTitle, cleanPhone, "PROPERTY")
        Result.success(savedId)
    } catch (e: Exception) {
        com.example.utils.SafeLog.error("RegistrationRepository", "Error registering property", e)
        Result.failure(e)
    }
}

internal suspend fun RegistrationRepositoryImpl.registerJobImpl(job: RegistrationEntity.Job): Result<String> {
    return try {
        val (cleanPhone, cleanPassword) = validatePhoneAndPassword(job.contactPhone, job.rawPassword)
            .getOrElse { return Result.failure(it) }
        if (checkExistingPendingRequest(cleanPhone)) {
            return Result.failure(Exception("يوجد إعلان توظيف قيد المراجعة بالفعل لرقم الهاتف هذا"))
        }

        val id = "${cleanPhone}_JOB"
        val currentUid = ensureRegisteredAuthUid(cleanPhone, cleanPassword)
        val hashedPassword = com.example.utils.PasswordHasher.hash(cleanPassword)
        val request = JoinRequestEntity(
            id = id,
            type = "JOB",
            status = "PENDING",
            jobTitle = job.jobTitle.trim(),
            companyName = job.companyName.trim(),
            businessName = job.companyName.trim(),
            jobRequirements = job.requirements.trim(),
            salaryRange = job.salaryRange.trim(),
            categoryId = job.category.trim(),
            categoryName = job.category.trim(),
            phone = cleanPhone,
            passwordHash = hashedPassword,
            city = job.city.trim(),
            area = job.city.trim(),
            approvalStatus = "PENDING",
            submittedAt = System.currentTimeMillis(),
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            uid = currentUid,
            userId = currentUid
        )

        val pendingMap = mapOf(
            "id" to id,
            "ownerId" to currentUid,
            "name" to job.jobTitle.trim(),
            "ownerName" to job.companyName.trim(),
            "phone" to cleanPhone,
            "categoryId" to "JOB",
            "customCategoryName" to job.category.trim(),
            "area" to job.city.trim(),
            "details" to job.requirements.trim(),
            "salaryRange" to job.salaryRange.trim(),
            "status" to "PENDING",
            "profession" to "JOB_POSTER",
            "providerType" to "JOB_POSTER",
            "password" to "",
            "passwordHash" to hashedPassword,
            "createdAt" to System.currentTimeMillis()
        )

        val savedId = commitRegistrationBatch(
            cleanPhone = cleanPhone,
            type = "JOB",
            baseId = id,
            requestPayload = request,
            pendingMap = pendingMap,
            withRetryRequest = { retryId -> request.copy(id = retryId) }
        )

        sendAdminJoinNotification(savedId, request.jobTitle, cleanPhone, "JOB")
        Result.success(savedId)
    } catch (e: Exception) {
        com.example.utils.SafeLog.error("RegistrationRepository", "Error registering job", e)
        Result.failure(e)
    }
}
