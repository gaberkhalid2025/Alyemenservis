package com.example.ui.helpers

import com.example.data.*
import com.example.data.models.InstantRequestEntity
import com.example.data.models.Offer
import com.example.data.models.RequestOfferEntity
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

internal suspend fun loadBannersHelper(db: FirebaseFirestore, limit: Long): List<BannerEntity> = try {
    db.collection("banners").limit(limit).get().await().documents.mapNotNull { doc ->
        try { doc.toObject(BannerEntity::class.java) } catch (_: Exception) { null }
    }.sortedBy { it.order }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadPendingProvidersHelper(db: FirebaseFirestore, limit: Long): List<PendingProviderEntity> = try {
    db.collection("pending_providers").limit(limit).get().await().documents.mapNotNull { doc ->
        try { doc.toObject(PendingProviderEntity::class.java)?.copy(id = doc.id) } catch (_: Exception) { null }
    }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadBookingsHelper(db: FirebaseFirestore, limit: Long): List<BookingEntity> = try {
    db.collection("bookings").orderBy("createdAt", Query.Direction.DESCENDING).limit(limit)
        .get().await().documents.mapNotNull { it.toObject(BookingEntity::class.java) }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadReportsHelper(db: FirebaseFirestore, limit: Long): List<ReportEntity> = try {
    db.collection("reports").limit(limit).get().await().documents.mapNotNull { it.toObject(ReportEntity::class.java) }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadSupervisorsHelper(db: FirebaseFirestore, limit: Long): List<SupervisorEntity> = try {
    db.collection("supervisors").limit(limit).get().await().documents.mapNotNull { it.toObject(SupervisorEntity::class.java) }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadColorThemesHelper(db: FirebaseFirestore): List<ColorPaletteEntity> = try {
    db.collection("color_themes").limit(50).get().await().documents.mapNotNull { it.toObject(ColorPaletteEntity::class.java) }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadCustomProfileTabsHelper(db: FirebaseFirestore): List<CustomProfileTabEntity> = try {
    db.collection("custom_profile_tabs").limit(50).get().await().documents
        .mapNotNull { it.toObject(CustomProfileTabEntity::class.java) }.sortedBy { it.displayOrder }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadJobsHelper(db: FirebaseFirestore, limit: Long): List<JobEntity> = try {
    db.collection("jobs").limit(limit).get().await().documents.mapNotNull { doc ->
        try {
            val obj = doc.toObject(JobEntity::class.java)
            if (obj != null) {
                val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
                val act = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
                val pin = doc.getBoolean("isPinned") == true || doc.getBoolean("pinned") == true
                obj.copy(id = doc.id, isDeleted = isDel, isActive = act, isPinned = pin)
            } else null
        } catch (_: Exception) { null }
    }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadJobListingsHelper(db: FirebaseFirestore, limit: Long): List<JobEntity> = try {
    db.collection("job_listings").limit(limit).get().await().documents.mapNotNull { doc ->
        try {
            val obj = doc.toObject(JobEntity::class.java)
            if (obj != null) {
                val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
                val act = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
                val pin = doc.getBoolean("isPinned") == true || doc.getBoolean("pinned") == true
                obj.copy(id = doc.id, isDeleted = isDel, isActive = act, isPinned = pin)
            } else null
        } catch (_: Exception) { null }
    }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadJobApplicationsHelper(
    db: FirebaseFirestore,
    limit: Long,
    applicantId: String = "",
    applicantPhone: String = "",
    jobIds: List<String> = emptyList()
): List<JobApplicationEntity> = try {
    val cleanJobIds = jobIds.filter { it.isNotBlank() }.distinct().take(10)
    val docs = when {
        applicantId.isNotBlank() ->
            db.collection("job_applications").whereEqualTo("applicantId", applicantId).limit(limit).get().await().documents
        applicantPhone.isNotBlank() ->
            db.collection("job_applications").whereEqualTo("applicantPhone", applicantPhone).limit(limit).get().await().documents
        cleanJobIds.isNotEmpty() ->
            db.collection("job_applications").whereIn("jobId", cleanJobIds).limit(limit).get().await().documents
        else ->
            db.collection("job_applications").limit(limit).get().await().documents
    }
    docs.mapNotNull { it.toObject(JobApplicationEntity::class.java)?.copy(id = it.id) }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadRatingsHelper(db: FirebaseFirestore, limit: Long): List<RatingEntity> = try {
    db.collection("ratings").orderBy("timestamp", Query.Direction.DESCENDING).limit(limit)
        .get().await().documents.mapNotNull { it.toObject(RatingEntity::class.java)?.copy(id = it.id) }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadOrdersHelper(db: FirebaseFirestore, limit: Long): List<OrderEntity> = try {
    db.collection("orders").orderBy("timestamp", Query.Direction.DESCENDING).limit(limit)
        .get().await().documents.mapNotNull { it.toObject(OrderEntity::class.java)?.copy(id = it.id) }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadOffersHelper(db: FirebaseFirestore, limit: Long): List<Offer> = try {
    val primary = db.collection("offers").limit(limit).get().await().documents.mapNotNull { doc ->
        try { doc.toObject(Offer::class.java)?.copy(id = doc.id) } catch (_: Exception) { null }
    }
    if (primary.isNotEmpty()) primary
    else db.collection("special_offers").limit(limit).get().await().documents.mapNotNull { doc ->
        try { doc.toObject(Offer::class.java)?.copy(id = doc.id) } catch (_: Exception) { null }
    }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadRequestOffersHelper(db: FirebaseFirestore, limit: Long): List<RequestOfferEntity> = try {
    val topLevel = db.collection("request_offers").orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(limit).get().await().documents.mapNotNull { it.toObject(RequestOfferEntity::class.java)?.copy(id = it.id) }
    if (topLevel.isNotEmpty()) topLevel
    else db.collectionGroup("offers").limit(limit).get().await().documents
        .mapNotNull { it.toObject(RequestOfferEntity::class.java)?.copy(id = it.id) }
        .sortedByDescending { it.createdAt }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadInstantRequestsHelper(db: FirebaseFirestore, limit: Long): List<InstantRequestEntity> = try {
    val docs = db.collection("instant_requests").orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(limit).get().await().documents.mapNotNull { it.toObject(InstantRequestEntity::class.java)?.copy(id = it.id) }
    val now = System.currentTimeMillis()
    docs.map { req ->
        if ((req.status == "WAITING_FOR_OFFERS" || req.status == "REVIEWING_OFFERS") && now > req.expiresAt) {
            req.copy(status = "EXPIRED")
        } else req
    }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadPaymentsHelper(
    db: FirebaseFirestore,
    limit: Long,
    userId: String,
    customerPhone: String
): List<PaymentEntity> = try {
    val cleanPhone = AppPreferenceHelper.normalizePhoneNumber(customerPhone)
    if (userId.isBlank() && cleanPhone.isBlank()) {
        db.collection("payments").orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limit).get().await().documents.mapNotNull { it.toObject(PaymentEntity::class.java)?.copy(id = it.id) }
    } else {
        val merged = LinkedHashMap<String, PaymentEntity>()
        val targetIds = listOfNotNull(
            userId.takeIf { it.isNotBlank() },
            cleanPhone.takeIf { it.isNotBlank() }
        ).distinct().take(10)
        if (targetIds.isNotEmpty()) {
            runCatching {
                db.collection("payments").whereIn("userId", targetIds).limit(limit)
                    .get().await().documents.forEach { doc ->
                        doc.toObject(PaymentEntity::class.java)?.copy(id = doc.id)?.let { merged[it.id] = it }
                    }
            }
            runCatching {
                db.collection("payments").whereIn("providerId", targetIds).limit(limit)
                    .get().await().documents.forEach { doc ->
                        doc.toObject(PaymentEntity::class.java)?.copy(id = doc.id)?.let { merged[it.id] = it }
                    }
            }
        }
        if (cleanPhone.isNotBlank()) {
            runCatching {
                db.collection("payments").whereEqualTo("walletNumber", cleanPhone).limit(limit)
                    .get().await().documents.forEach { doc ->
                        doc.toObject(PaymentEntity::class.java)?.copy(id = doc.id)?.let { merged[it.id] = it }
                    }
            }
        }
        merged.values.sortedByDescending { it.createdAt }
    }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadPaymentWalletsHelper(db: FirebaseFirestore, limit: Long): List<PaymentWalletEntity> = try {
    db.collection("payment_wallets").limit(limit).get().await().documents
        .mapNotNull { it.toObject(PaymentWalletEntity::class.java)?.copy(id = it.id) }
        .sortedBy { it.displayOrder }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadCouponsHelper(db: FirebaseFirestore, limit: Long): List<CouponEntity> = try {
    db.collection("coupons").limit(limit).get().await().documents.mapNotNull { it.toObject(CouponEntity::class.java) }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadCallsHelper(db: FirebaseFirestore, limit: Long): List<CallEntity> = try {
    db.collection("calls").orderBy("timestamp", Query.Direction.DESCENDING).limit(limit)
        .get().await().documents.mapNotNull { it.toObject(CallEntity::class.java) }.sortedByDescending { it.timestamp }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadProductsHelper(db: FirebaseFirestore, limit: Long): List<ProductEntity> = try {
    db.collection("products").limit(limit).get().await().documents.mapNotNull { doc ->
        try {
            val obj = doc.toObject(ProductEntity::class.java)
            if (obj != null) {
                val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
                obj.copy(id = doc.id, isDeleted = isDel)
            } else null
        } catch (_: Exception) { null }
    }.filter { !it.isDeleted }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadActivityLogsHelper(db: FirebaseFirestore, limit: Long): List<ActivityLogEntity> = try {
    db.collection("activity_logs").orderBy("timestamp", Query.Direction.DESCENDING).limit(limit)
        .get().await().documents.mapNotNull { it.toObject(ActivityLogEntity::class.java)?.copy(id = it.id) }
        .sortedByDescending { it.timestamp }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadProvidersPageHelper(
    db: FirebaseFirestore,
    lastSnapshot: com.google.firebase.firestore.DocumentSnapshot?,
    limit: Long
): Pair<List<ProviderEntity>, com.google.firebase.firestore.DocumentSnapshot?> = try {
    var query: Query = db.collection("providers")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(limit)
    if (lastSnapshot != null) query = query.startAfter(lastSnapshot)
    val snap = query.get().await()
    val list = snap.documents.mapNotNull { doc ->
        runCatching { doc.toObject(ProviderEntity::class.java)?.copy(id = doc.id) }.getOrNull()
    }.filter { !it.isDeleted && !it.isBlocked }
    Pair(list, snap.documents.lastOrNull())
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (e: Exception) {
    com.example.utils.SafeLog.warn("RealtimeOnDemand", "loadProvidersPageHelper failed: ${e.message}")
    Pair(emptyList(), null)
}

internal suspend fun loadStoresPageHelper(
    db: FirebaseFirestore,
    lastSnapshot: com.google.firebase.firestore.DocumentSnapshot?,
    limit: Long
): Pair<List<StoreEntity>, com.google.firebase.firestore.DocumentSnapshot?> = try {
    var query: Query = db.collection("stores")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(limit)
    if (lastSnapshot != null) query = query.startAfter(lastSnapshot)
    val snap = query.get().await()
    val list = snap.documents.mapNotNull { doc ->
        runCatching { doc.toObject(StoreEntity::class.java)?.copy(id = doc.id) }.getOrNull()
    }.filter { !it.isDeleted && !it.isBlocked }
    Pair(list, snap.documents.lastOrNull())
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (e: Exception) {
    com.example.utils.SafeLog.warn("RealtimeOnDemand", "loadStoresPageHelper failed: ${e.message}")
    Pair(emptyList(), null)
}

internal suspend fun loadPropertiesPageHelper(
    db: FirebaseFirestore,
    lastSnapshot: com.google.firebase.firestore.DocumentSnapshot?,
    limit: Long
): Pair<List<PropertyEntity>, com.google.firebase.firestore.DocumentSnapshot?> = try {
    var query: Query = db.collection("properties")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(limit)
    if (lastSnapshot != null) query = query.startAfter(lastSnapshot)
    val snap = query.get().await()
    val list = snap.documents.mapNotNull { doc ->
        runCatching { doc.toObject(PropertyEntity::class.java)?.copy(id = doc.id) }.getOrNull()
    }.filter { !it.isDeleted && !it.isBlocked }
    Pair(list, snap.documents.lastOrNull())
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (e: Exception) {
    com.example.utils.SafeLog.warn("RealtimeOnDemand", "loadPropertiesPageHelper failed: ${e.message}")
    Pair(emptyList(), null)
}
