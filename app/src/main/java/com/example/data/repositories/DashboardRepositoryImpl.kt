package com.example.data.repositories

import android.content.Context
import com.example.domain.entities.DashboardStatsEntity
import com.example.utils.AppConstants
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * 📦 DashboardRepositoryImpl
 * Handles stats calculation and dashboard data aggregation with offline fallback.
 */
class DashboardRepositoryImpl(
    @Suppress("UNUSED_PARAMETER") context: Context? = null
) : IDashboardRepository {

    private val firestore = FirebaseFirestore.getInstance()

    override fun getDashboardStats(ownerId: String, role: String): Flow<DashboardStatsEntity> = callbackFlow {
        val cleanOwnerId = ownerId.trim()
        if (cleanOwnerId.isBlank() || cleanOwnerId.equals("guest", ignoreCase = true) || cleanOwnerId.startsWith("USR_GUEST_")) {
            trySend(DashboardStatsEntity())
            close()
            return@callbackFlow
        }

        val collectionName = resolveCollection(role)

        val listener: ListenerRegistration = firestore.collection(collectionName).document(cleanOwnerId)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null || !snapshot.exists()) {
                    trySend(DashboardStatsEntity())
                    return@addSnapshotListener
                }

                val stats = DashboardStatsEntity(
                    totalViews = (snapshot.getLong("viewsCount") ?: 0L).toInt(),
                    activeBookingsCount = (snapshot.getLong("activeBookings") ?: 0L).toInt(),
                    completedBookingsCount = (snapshot.getLong("completedBookings") ?: 0L).toInt(),
                    averageRating = snapshot.getDouble("rating") ?: 5.0,
                    totalReviewsCount = (snapshot.getLong("reviewsCount") ?: 0L).toInt(),
                    totalRevenueYer = snapshot.getDouble("totalRevenue") ?: 0.0,
                    totalProductsCount = (snapshot.getLong("productsCount") ?: 0L).toInt(),
                    pendingRequestsCount = (snapshot.getLong("pendingRequests") ?: 0L).toInt()
                )
                trySend(stats)
            }

        awaitClose { listener.remove() }
    }

    override suspend fun refreshDashboardStats(ownerId: String, role: String): Result<Unit> {
        val cleanOwnerId = ownerId.trim()
        if (cleanOwnerId.isBlank()) return Result.failure(IllegalArgumentException("ownerId cannot be blank"))
        return try {
            val collectionName = resolveCollection(role)
            firestore.collection(collectionName).document(cleanOwnerId)
                .get(com.google.firebase.firestore.Source.SERVER)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun resolveCollection(role: String): String = when (role.trim().uppercase()) {
        "PROVIDER", "TECHNICIAN" -> AppConstants.COL_PROVIDERS
        "STORE", "STORE_OWNER", "MALL", "MALL_OWNER", "RESTAURANT", "RESTAURANT_OWNER", "MEDICAL", "MEDICAL_CENTER" -> AppConstants.COL_STORES
        "PROPERTY", "REAL_ESTATE", "PROPERTY_OWNER" -> AppConstants.COL_PROPERTIES
        "JOB", "JOB_POSTER" -> AppConstants.COL_JOBS
        else -> AppConstants.COL_USER_PROFILES
    }

    private suspend fun resolveEntityDocRef(
        collectionName: String,
        ownerIdOrPhone: String
    ): Pair<com.google.firebase.firestore.DocumentReference, com.google.firebase.firestore.DocumentSnapshot>? {
        val cleanId = ownerIdOrPhone.trim()
        if (cleanId.isBlank()) return null
        val normPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(cleanId)
        val candidateIds = buildList {
            add(cleanId)
            if (normPhone.isNotBlank()) {
                add(normPhone)
                when (collectionName) {
                    AppConstants.COL_PROVIDERS -> add("prov_$normPhone")
                    AppConstants.COL_STORES -> add("store_$normPhone")
                    AppConstants.COL_PROPERTIES -> add("prop_$normPhone")
                    AppConstants.COL_JOBS -> add("job_$normPhone")
                }
            }
        }.distinct()
        for (cid in candidateIds) {
            val ref = firestore.collection(collectionName).document(cid)
            val snap = runCatching { ref.get().await() }.getOrNull()
            if (snap != null && snap.exists() && snap.getBoolean("isDeleted") != true) {
                return ref to snap
            }
        }
        if (normPhone.isNotBlank()) {
            val phoneVariants = listOf(normPhone, "0$normPhone", "+967$normPhone", "00967$normPhone").distinct()
            val byPhone = runCatching {
                firestore.collection(collectionName).whereIn("phone", phoneVariants).limit(5).get().await()
            }.getOrNull()?.documents?.firstOrNull { it.getBoolean("isDeleted") != true }
            if (byPhone != null) return byPhone.reference to byPhone
        }
        val byOwnerId = runCatching {
            firestore.collection(collectionName).whereEqualTo("ownerId", cleanId).limit(5).get().await()
        }.getOrNull()?.documents?.firstOrNull { it.getBoolean("isDeleted") != true }
        if (byOwnerId != null) return byOwnerId.reference to byOwnerId
        return null
    }

    override suspend fun updateBusinessProfile(
        ownerId: String,
        role: String,
        name: String,
        cityArea: String,
        description: String,
        workingHours: String,
        isAvailable: Boolean,
        photoUrl: String?,
        coverUrl: String?,
        phone: String?,
        latitude: Double?,
        longitude: Double?
    ): Result<Unit> {
        val cleanOwnerId = ownerId.trim()
        if (cleanOwnerId.isBlank()) return Result.failure(IllegalArgumentException("معرف الحساب غير صالح"))
        if (name.isBlank()) return Result.failure(IllegalArgumentException("الاسم مطلوب"))
        return try {
            val collectionName = resolveCollection(role)
            val resolved = resolveEntityDocRef(collectionName, cleanOwnerId)
            val docRef = resolved?.first ?: firestore.collection(collectionName).document(cleanOwnerId)
            val resolvedSnap = resolved?.second
            val updates = mutableMapOf<String, Any>(
                "description" to description.trim(),
                "workingHours" to workingHours.trim(),
                "isAvailable" to isAvailable,
                "isOpen" to isAvailable,
                "updatedAt" to System.currentTimeMillis()
            )
            val rawPhone = phone?.trim().orEmpty()
            var previousPhoneForSync = ""
            if (rawPhone.isNotBlank()) {
                val cleanPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(rawPhone)
                val existingSnap = resolvedSnap ?: try { docRef.get().await() } catch (_: Exception) { null }
                val storedPhone = existingSnap?.getString("phone")?.let {
                    com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(it)
                }.orEmpty()
                previousPhoneForSync = storedPhone
                if (cleanPhone != storedPhone) {
                    if (!Regex("^(77|78|73|71|70)\\d{7}$").matches(cleanPhone)) {
                        return Result.failure(IllegalArgumentException("رقم الهاتف غير صالح (يجب أن يكون 9 أرقام يبدأ بـ 77 أو 78 أو 73 أو 71 أو 70)"))
                    }
                    val activeCollections = listOf(
                        AppConstants.COL_PROVIDERS,
                        AppConstants.COL_STORES,
                        AppConstants.COL_PROPERTIES,
                        AppConstants.COL_USER_PROFILES
                    ).distinct()
                    for (col in activeCollections) {
                        val dupSnap = runCatching {
                            firestore.collection(col)
                                .whereEqualTo("phone", cleanPhone)
                                .limit(2)
                                .get()
                                .await()
                        }.getOrNull() ?: continue
                        val hasConflict = dupSnap.documents.any { doc ->
                            doc.id != cleanOwnerId &&
                                (storedPhone.isBlank() || doc.id != storedPhone) &&
                                doc.getBoolean("isDeleted") != true
                        }
                        if (hasConflict) {
                            return Result.failure(IllegalArgumentException("رقم الهاتف مستخدم بالفعل في حساب آخر نشط"))
                        }
                    }
                    updates["phone"] = cleanPhone
                }
            }
            if (latitude != null && longitude != null &&
                com.example.utils.LandmarkAddress.isValid(latitude, longitude)
            ) {
                updates["latitude"] = latitude
                updates["longitude"] = longitude
            }
            val cleanCityArea = cityArea.trim()
            when (collectionName) {
                AppConstants.COL_PROVIDERS -> {
                    updates["name"] = name.trim()
                    if (cleanCityArea.isNotBlank() && !cleanCityArea.startsWith("ye_")) {
                        updates["localNeighborhood"] = cleanCityArea
                    }
                    if (!photoUrl.isNullOrBlank()) updates["profileImage"] = photoUrl.trim()
                    if (!coverUrl.isNullOrBlank()) updates["coverImage"] = coverUrl.trim()
                }
                AppConstants.COL_PROPERTIES -> {
                    updates["title"] = name.trim()
                    if (cleanCityArea.isNotBlank() && !cleanCityArea.startsWith("ye_")) {
                        updates["localNeighborhood"] = cleanCityArea
                    }
                    if (!photoUrl.isNullOrBlank()) updates["logoImage"] = photoUrl.trim()
                    if (!coverUrl.isNullOrBlank()) updates["coverImage"] = coverUrl.trim()
                    val newImgs = listOfNotNull(
                        coverUrl?.trim()?.takeIf { it.isNotBlank() },
                        photoUrl?.trim()?.takeIf { it.isNotBlank() }
                    )
                    if (newImgs.isNotEmpty()) {
                        val existingSnap = try {
                            docRef.get().await()
                        } catch (_: Exception) { null }
                        @Suppress("UNCHECKED_CAST")
                        val existingImgs = (existingSnap?.get("images") as? List<String>)?.filter { it.isNotBlank() } ?: emptyList()
                        updates["images"] = (newImgs + existingImgs).distinct()
                    }
                }
                AppConstants.COL_JOBS -> {
                    updates["companyName"] = name.trim()
                    updates["address"] = cleanCityArea
                }
                else -> {
                    updates["name"] = name.trim()
                    if (cleanCityArea.isNotBlank() && !cleanCityArea.startsWith("ye_")) {
                        updates["localNeighborhood"] = cleanCityArea
                    }
                    if (!photoUrl.isNullOrBlank()) updates["logoImage"] = photoUrl.trim()
                    if (!coverUrl.isNullOrBlank()) updates["coverImage"] = coverUrl.trim()
                }
            }
            docRef.update(updates).await()
            if (collectionName == AppConstants.COL_STORES) {
                com.example.data.repositories.MallRepository.invalidateCache(docRef.id)
                val secId = resolvedSnap?.getString("sectionId")?.lowercase().orEmpty()
                if (secId.contains("mall") || role.contains("MALL", ignoreCase = true) || name.contains("مول")) {
                    val mallSync = mutableMapOf<String, Any>(
                        "name" to name.trim(),
                        "description" to description.trim(),
                        "workingHours" to workingHours.trim(),
                        "isActive" to isAvailable,
                        "updatedAt" to System.currentTimeMillis()
                    )
                    if (cleanCityArea.isNotBlank() && !cleanCityArea.startsWith("ye_")) {
                        mallSync["localNeighborhood"] = cleanCityArea
                    }
                    if (!photoUrl.isNullOrBlank()) mallSync["logoImage"] = photoUrl.trim()
                    if (!coverUrl.isNullOrBlank()) mallSync["coverImage"] = coverUrl.trim()
                    (updates["phone"] as? String)?.let { mallSync["phone"] = it }
                    (updates["latitude"] as? Double)?.let { mallSync["latitude"] = it }
                    (updates["longitude"] as? Double)?.let { mallSync["longitude"] = it }
                    runCatching {
                        firestore.collection("malls").document(docRef.id)
                            .set(mallSync, com.google.firebase.firestore.SetOptions.merge())
                            .await()
                    }
                }
            }
            val updatedPhone = updates["phone"] as? String
            if (!updatedPhone.isNullOrBlank()) {
                runCatching {
                    val regCol = firestore.collection(AppConstants.COL_USER_PROFILES)
                    val payload = mapOf("phone" to updatedPhone, "updatedAt" to System.currentTimeMillis())
                    val targetRegDoc = regCol.document(cleanOwnerId).get().await()
                    if (targetRegDoc.exists()) {
                        targetRegDoc.reference.update(payload).await()
                    } else if (previousPhoneForSync.isNotBlank()) {
                        val prevRegDoc = regCol.document(previousPhoneForSync).get().await()
                        if (prevRegDoc.exists()) {
                            prevRegDoc.reference.update(payload).await()
                        }
                    }
                }
            }
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersionForCollection(firestore, collectionName)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun changeBusinessPassword(
        ownerId: String,
        role: String,
        oldPassword: String,
        newPassword: String
    ): Result<Unit> {
        val cleanOwnerId = ownerId.trim()
        if (cleanOwnerId.isBlank()) return Result.failure(IllegalArgumentException("معرف الحساب غير صالح"))
        val cleanOld = oldPassword.trim()
        val cleanNew = newPassword.trim()
        if (cleanOld.isBlank() || cleanNew.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى إدخال كلمة المرور الحالية والجديدة"))
        }
        val (policyValid, policyMsg) = com.example.utils.SecurityCryptoUtils.validatePasswordPolicy(cleanNew)
        if (!policyValid) {
            return Result.failure(IllegalArgumentException(policyMsg ?: "كلمة المرور الجديدة ضعيفة"))
        }
        return try {
            val collectionName = resolveCollection(role)
            val resolved = resolveEntityDocRef(collectionName, cleanOwnerId)
                ?: return Result.failure(IllegalStateException("لم يتم العثور على سجل الحساب"))
            val docRef = resolved.first
            val snapshot = resolved.second
            val storedHash = snapshot.getString("passwordHash")?.takeIf { it.isNotBlank() }
                ?: snapshot.getString("password")
                ?: ""
            val fbUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
            val isRealFbUser = fbUser != null && !fbUser.isAnonymous && !fbUser.email.isNullOrBlank()
            if (storedHash.isBlank() && !isRealFbUser) {
                return Result.failure(IllegalStateException("لا توجد جلسة مصادقة أو كلمة مرور مسجلة لهذا الحساب"))
            }
            if (storedHash.isNotBlank()) {
                val verified = com.example.utils.PasswordHasher.verifyPassword(cleanOld, storedHash) ||
                    com.example.utils.SecureHasher.verifyPassword(cleanOld, storedHash) ||
                    storedHash == cleanOld
                if (!verified) {
                    return Result.failure(IllegalArgumentException("كلمة المرور الحالية غير صحيحة ❌"))
                }
            }
            // [إصلاح #7] إعادة التحقق وتحديث كلمة المرور في Firebase Authentication أولاً حتى لا تفشل الجلسة بعد التغيير
            if (isRealFbUser && fbUser != null) {
                val userEmail = fbUser.email.orEmpty()
                val credential = com.google.firebase.auth.EmailAuthProvider.getCredential(userEmail, cleanOld)
                try {
                    fbUser.reauthenticate(credential).await()
                    fbUser.updatePassword(cleanNew).await()
                } catch (authEx: Exception) {
                    return Result.failure(
                        IllegalStateException(
                            "تعذر تحديث كلمة المرور في خادم المصادقة. تأكد من صحة كلمة المرور الحالية واتصال الإنترنت."
                        )
                    )
                }
            }
            val publicClearPayload = mapOf(
                "passwordHash" to "",
                "password" to "",
                "updatedAt" to System.currentTimeMillis()
            )
            val passwordPayload = if (isRealFbUser && fbUser != null) {
                publicClearPayload
            } else {
                mapOf(
                    "passwordHash" to com.example.utils.PasswordHasher.hash(cleanNew),
                    "password" to "",
                    "updatedAt" to System.currentTimeMillis()
                )
            }
            docRef.update(publicClearPayload).await()

            val phoneVal = snapshot.getString("phone").orEmpty()
            val normPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(phoneVal.ifBlank { cleanOwnerId })
            val syncIds = listOfNotNull(
                cleanOwnerId.takeIf { it.isNotBlank() },
                docRef.id.takeIf { it.isNotBlank() },
                normPhone.takeIf { it.isNotBlank() }
            ).distinct()
            for (col in listOf(AppConstants.COL_USER_PROFILES, "users")) {
                for (sid in syncIds) {
                    runCatching {
                        val sRef = firestore.collection(col).document(sid)
                        if (sRef.get().await().exists()) {
                            sRef.update(passwordPayload).await()
                        }
                    }
                }
                if (normPhone.isNotBlank()) {
                    val phoneVariants = listOf(normPhone, "0$normPhone", "+967$normPhone", "00967$normPhone").distinct()
                    runCatching {
                        val matches = firestore.collection(col).whereIn("phone", phoneVariants).limit(5).get().await()
                        matches.documents.forEach { d -> runCatching { d.reference.update(passwordPayload) } }
                    }
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
