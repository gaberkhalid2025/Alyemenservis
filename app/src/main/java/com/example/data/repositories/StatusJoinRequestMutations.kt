package com.example.data.repositories

import com.example.data.NotificationEntity
import com.example.data.PendingProviderEntity
import com.example.utils.AppConstants
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

internal suspend fun approveJoinRequestInternal(
    firestore: FirebaseFirestore,
    request: PendingProviderEntity
): Result<Unit> {
    return try {
        val reqId = request.id.trim()
        if (reqId.isBlank()) {
            return Result.failure(IllegalArgumentException("معرف طلب الانضمام غير صالح"))
        }
        val requestDoc = firestore.collection(AppConstants.COL_JOIN_REQUESTS).document(reqId).get().await()
        if (!requestDoc.exists() && request.name.isBlank() && request.phone.isBlank()) {
            return Result.failure(IllegalStateException("طلب الانضمام غير موجود"))
        }
        val type = (requestDoc.getString("type") ?: "PROVIDER").trim().ifBlank { "PROVIDER" }
        val resolvedRole = type.uppercase(java.util.Locale.ROOT)
        val ownerId = requestDoc.getString("userId")?.takeIf { it.isNotBlank() }
            ?: requestDoc.getString("uid")?.takeIf { it.isNotBlank() }
            ?: reqId
        val rawPhone = request.phone.ifBlank { requestDoc.getString("phone") ?: "" }
        val cleanPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(rawPhone)
        val rawOrHashedPassword = (requestDoc.getString("passwordHash") ?: requestDoc.getString("password") ?: "").trim()
        val passwordHash = when {
            rawOrHashedPassword.isBlank() -> ""
            com.example.utils.SecureHasher.isValidHash(rawOrHashedPassword) -> rawOrHashedPassword
            else -> com.example.utils.SecureHasher.hashPassword(rawOrHashedPassword)
        }
        val resolvedName = request.name.ifBlank {
            requestDoc.getString("fullName") ?: requestDoc.getString("name") ?: ""
        }.trim()
        val resolvedCategory = request.categoryId.ifBlank {
            requestDoc.getString("categoryId") ?: requestDoc.getString("professionCategory") ?: requestDoc.getString("category") ?: ""
        }.trim()
        val resolvedArea = request.area.ifBlank {
            requestDoc.getString("city") ?: requestDoc.getString("area") ?: ""
        }.trim()
        val resolvedNeighborhood = request.localNeighborhood.ifBlank {
            requestDoc.getString("localNeighborhood") ?: requestDoc.getString("neighborhood") ?: ""
        }.trim()
        val now = System.currentTimeMillis()

        val batch = firestore.batch()
        val requestRef = firestore.collection(AppConstants.COL_JOIN_REQUESTS).document(reqId)
        batch.set(
            requestRef,
            mapOf(
                "status" to "APPROVED",
                "approvalStatus" to "APPROVED",
                "isActive" to true,
                "approvedAt" to now,
                "updatedAt" to now
            ),
            com.google.firebase.firestore.SetOptions.merge()
        )

        val rawLat = requestDoc.getDouble("latitude")?.takeIf { it != 0.0 }
        val rawLng = requestDoc.getDouble("longitude")?.takeIf { it != 0.0 }
        val hasExactLocation = rawLat != null && rawLng != null
        val resolvedLat = rawLat ?: 15.3694
        val resolvedLng = rawLng ?: 44.1910
        val resolvedGps = requestDoc.getString("gpsCoords") ?: ""
        val resolvedCustomCat = requestDoc.getString("categoryName")?.takeIf { it.isNotBlank() } ?: resolvedCategory
        val resolvedProfileImg = requestDoc.getString("profileImage") ?: ""
        val resolvedMedLicense = requestDoc.getString("medicalLicenseNo") ?: ""

        // Create Entity in appropriate collection
        when (resolvedRole) {
            "PROVIDER" -> {
                val provRef = firestore.collection("providers").document(reqId)
                val provData = mapOf(
                    "id" to reqId,
                    "ownerId" to ownerId,
                    "name" to resolvedName,
                    "phone" to cleanPhone,
                    "password" to "",
                    "passwordHash" to passwordHash,
                    "categoryId" to resolvedCategory,
                    "customCategoryName" to resolvedCustomCat,
                    "area" to resolvedArea,
                    "localNeighborhood" to resolvedNeighborhood,
                    "gpsCoords" to resolvedGps,
                    "latitude" to resolvedLat,
                    "longitude" to resolvedLng,
                    "hasExactLocation" to hasExactLocation,
                    "profileImage" to resolvedProfileImg,
                    "isAvailable" to true,
                    "subscriptionStatus" to "APPROVED",
                    "rating" to 0.0f,
                    "numReviews" to 0,
                    "isBlocked" to false,
                    "createdAt" to now
                )
                batch.set(provRef, provData, com.google.firebase.firestore.SetOptions.merge())
            }
            "STORE", "RESTAURANT", "MEDICAL" -> {
                val storeRef = firestore.collection("stores").document(reqId)
                val sectionId = when (resolvedRole) {
                    "RESTAURANT" -> "restaurants"
                    "MEDICAL" -> "medical"
                    else -> "stores"
                }
                val storeData = mapOf(
                    "id" to reqId,
                    "ownerId" to ownerId,
                    "name" to (requestDoc.getString("businessName")?.takeIf { it.isNotBlank() } ?: resolvedName),
                    "ownerName" to resolvedName,
                    "phone" to cleanPhone,
                    "password" to "",
                    "passwordHash" to passwordHash,
                    "category" to resolvedCategory,
                    "categoryId" to resolvedCategory,
                    "sectionId" to sectionId,
                    "city" to resolvedArea,
                    "cityId" to resolvedArea,
                    "localNeighborhood" to resolvedNeighborhood,
                    "latitude" to resolvedLat,
                    "longitude" to resolvedLng,
                    "hasExactLocation" to hasExactLocation,
                    "medicalLicenseNo" to resolvedMedLicense,
                    "isActive" to true,
                    "isApproved" to true,
                    "type" to resolvedRole,
                    "logoImage" to resolvedProfileImg,
                    "coverImage" to resolvedProfileImg,
                    "createdAt" to now
                )
                batch.set(storeRef, storeData, com.google.firebase.firestore.SetOptions.merge())
            }
            "PROPERTY" -> {
                val propRef = firestore.collection("properties").document(reqId)
                val propData = mapOf(
                    "id" to reqId,
                    "ownerId" to ownerId,
                    "title" to (requestDoc.getString("propertyTitle")?.takeIf { it.isNotBlank() } ?: resolvedName),
                    "ownerName" to resolvedName,
                    "phone" to cleanPhone,
                    "password" to "",
                    "passwordHash" to passwordHash,
                    "category" to resolvedCategory,
                    "categoryId" to resolvedCategory,
                    "city" to resolvedArea,
                    "cityId" to resolvedArea,
                    "localNeighborhood" to resolvedNeighborhood,
                    "latitude" to resolvedLat,
                    "longitude" to resolvedLng,
                    "hasExactLocation" to hasExactLocation,
                    "isActive" to true,
                    "isApproved" to true,
                    "images" to ((requestDoc.get("workImages") as? List<*>)?.filterIsInstance<String>()
                        ?: listOfNotNull(resolvedProfileImg.takeIf { it.isNotBlank() })),
                    "createdAt" to now
                )
                batch.set(propRef, propData, com.google.firebase.firestore.SetOptions.merge())
            }
            "JOB" -> {
                val jobRef = firestore.collection("jobs").document(reqId)
                val jobTitle = requestDoc.getString("jobTitle")?.takeIf { it.isNotBlank() } ?: resolvedName
                val salaryRange = requestDoc.getString("salaryRange") ?: ""
                val requirements = requestDoc.getString("jobRequirements") ?: ""
                val jobData = mapOf(
                    "id" to reqId,
                    "ownerId" to ownerId,
                    "title" to jobTitle,
                    "jobTitle" to jobTitle,
                    "companyName" to (requestDoc.getString("companyName")?.takeIf { it.isNotBlank() } ?: resolvedName),
                    "salary" to salaryRange,
                    "salaryRange" to salaryRange,
                    "requirements" to requirements,
                    "phone" to cleanPhone,
                    "city" to resolvedArea,
                    "cityId" to resolvedArea,
                    "address" to resolvedNeighborhood,
                    "isActive" to true,
                    "isApproved" to true,
                    "createdAt" to now
                )
                batch.set(jobRef, jobData, com.google.firebase.firestore.SetOptions.merge())
            }
        }

        // Update/Create User profile and Registered Users document
        val userRef = firestore.collection("users").document(reqId)
        batch.set(userRef, mapOf(
            "id" to reqId,
            "ownerId" to ownerId,
            "name" to resolvedName,
            "phone" to cleanPhone,
            "password" to "",
            "passwordHash" to passwordHash,
            "role" to resolvedRole,
            "accountType" to resolvedRole,
            "status" to "APPROVED",
            "isApproved" to true,
            "updatedAt" to now
        ), com.google.firebase.firestore.SetOptions.merge())

        if (cleanPhone.isNotBlank()) {
            val regUserRef = firestore.collection("registered_users").document(cleanPhone)
            batch.set(regUserRef, mapOf(
                "id" to reqId,
                "name" to resolvedName,
                "phone" to cleanPhone,
                "password" to "",
                "passwordHash" to passwordHash,
                "role" to resolvedRole,
                "accountType" to resolvedRole,
                "status" to "APPROVED",
                "isApproved" to true,
                "updatedAt" to now
            ), com.google.firebase.firestore.SetOptions.merge())
        }

        // Create notification for user
        val notifId = java.util.UUID.randomUUID().toString()
        val notifRef = firestore.collection(AppConstants.COL_NOTIFICATIONS).document(notifId)
        val notif = NotificationEntity(
            id = notifId,
            title = "🎉 تم قبول وتوثيق طلب الانضمام!",
            message = "تهانينا! تمت مراجعة والموافقة على طلب انضمامك ($type). حسابك أصبح نشطاً ومتاحاً الآن.",
            targetType = "USER",
            targetValue = cleanPhone,
            notificationType = "JOIN_APPROVED",
            relatedRequestId = reqId,
            isRead = false,
            fcmSent = false,
            timestamp = now,
            createdAt = now
        )
        batch.set(notifRef, notif)

        // Delete from pending_providers so that it is removed from waiting list
        val pendingRef = firestore.collection("pending_providers").document(reqId)
        batch.delete(pendingRef)

        batch.commit().await()
        Result.success(Unit)
    } catch (e: Exception) {
        com.example.utils.SafeLog.error("StatusRepositoryImpl", "Error approving join request", e)
        Result.failure(e)
    }
}

internal suspend fun rejectJoinRequestInternal(
    firestore: FirebaseFirestore,
    request: PendingProviderEntity,
    reason: String
): Result<Unit> {
    return try {
        val reqId = request.id.trim()
        if (reqId.isBlank()) {
            return Result.failure(IllegalArgumentException("معرف طلب الانضمام غير صالح"))
        }
        val cleanPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(request.phone)
        val now = System.currentTimeMillis()
        val finalReason = reason.ifBlank { "لم تستوفِ المستندات أو الشروط المطلوبة" }

        val batch = firestore.batch()
        val requestRef = firestore.collection(AppConstants.COL_JOIN_REQUESTS).document(reqId)

        batch.set(requestRef, mapOf(
            "status" to "REJECTED",
            "approvalStatus" to "REJECTED",
            "isActive" to false,
            "rejectionReason" to finalReason,
            "rejectedAt" to now,
            "rejectedBy" to "ADMIN",
            "updatedAt" to now
        ), com.google.firebase.firestore.SetOptions.merge())

        // Update status in pending_providers as well safely with merge
        val pendingRef = firestore.collection("pending_providers").document(reqId)
        batch.set(pendingRef, mapOf(
            "status" to "REJECTED",
            "reason" to finalReason
        ), com.google.firebase.firestore.SetOptions.merge())

        // Create notification for user
        val notifId = java.util.UUID.randomUUID().toString()
        val notifRef = firestore.collection(AppConstants.COL_NOTIFICATIONS).document(notifId)
        val notif = NotificationEntity(
            id = notifId,
            title = "❌ حالة طلب الانضمام",
            message = "نأسف لإبلاغك بأنه تم رفض طلب الانضمام للسبب التالي: $finalReason",
            targetType = "USER",
            targetValue = cleanPhone,
            notificationType = "JOIN_REJECTED",
            relatedRequestId = reqId,
            isRead = false,
            fcmSent = false,
            timestamp = now,
            createdAt = now
        )
        batch.set(notifRef, notif)

        batch.commit().await()
        Result.success(Unit)
    } catch (e: Exception) {
        com.example.utils.SafeLog.error("StatusRepositoryImpl", "Error rejecting join request", e)
        Result.failure(e)
    }
}
