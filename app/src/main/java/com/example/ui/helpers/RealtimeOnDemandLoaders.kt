package com.example.ui.helpers

import com.example.data.*
import com.example.data.models.InstantRequestEntity
import com.example.data.models.Offer
import com.example.data.models.RequestOfferEntity
import com.example.data.sync.FirestoreDeltaSyncManager
import com.example.ui.viewmodels.BookingDistributionMode
import com.example.ui.viewmodels.BookingFormFields
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await

internal suspend fun loadOnDemandInitialDataHelper(
    helper: RealtimeSyncHelper,
    db: FirebaseFirestore,
    appState: AppState,
    forceMetaRefresh: Boolean = false
) {
    try {
        val ctx = com.example.MyApplication.instance
        val cache = ctx?.let { LocalAppCacheManager.getShared(it) }
        val limit = RealtimeSyncHelper.ON_DEMAND_FETCH_LIMIT
        val catalogLimit = maxOf(RealtimeSyncHelper.ON_DEMAND_FETCH_LIMIT, 100L)

        // Layer 1: Hydrate cold cache from bundled initial_catalog.json at 0 reads
        if (ctx != null && cache != null) {
            com.example.data.sync.SeedDatabaseManager.seedIfCold(ctx, cache)
        }

        // 1. Single read on meta/versions to decide SKIP / DELTA / FULL for all catalogs & settings
        val meta = FirestoreDeltaSyncManager.fetchMetaVersions(db, forceServer = forceMetaRefresh)

        // 2. Cached singleton settings: booking_fields & distribution_mode (Source.CACHE-first)
        val cachedBf = cache?.readSingletonCache("booking_fields", BookingFormFields::class.java)
        val bfLocalMeta = cache?.getVersionMeta("booking_fields")
        val bfRemote = FirestoreDeltaSyncManager.extractRemoteVersion(meta, "booking_fields")
        val needBfFetch = cachedBf == null ||
            bfLocalMeta == null ||
            bfLocalMeta.lastSyncAt <= 0L ||
            bfRemote.version != bfLocalMeta.version
        if (needBfFetch) {
            val bfDoc = FirestoreDeltaSyncManager.getDocumentCacheFirst(
                db.collection("settings").document("booking_fields"),
                forceServer = forceMetaRefresh
            )
            if (bfDoc != null && bfDoc.exists()) {
                bfDoc.toObject(BookingFormFields::class.java)?.let {
                    appState._bookingFormFields.value = it
                    cache?.saveSingletonCache(
                        "booking_fields",
                        it,
                        BookingFormFields::class.java,
                        bfRemote.version,
                        bfRemote.fullVersion
                    )
                }
            }
        } else {
            cachedBf?.let { appState._bookingFormFields.value = it }
        }

        val cachedDm = cache?.readRawStringCache("distribution_mode")
        val dmLocalMeta = cache?.getVersionMeta("distribution_mode")
        val dmRemote = FirestoreDeltaSyncManager.extractRemoteVersion(meta, "distribution_mode")
        val needDmFetch = cachedDm.isNullOrBlank() ||
            dmLocalMeta == null ||
            dmLocalMeta.lastSyncAt <= 0L ||
            dmRemote.version != dmLocalMeta.version
        if (needDmFetch) {
            val dmDoc = FirestoreDeltaSyncManager.getDocumentCacheFirst(
                db.collection("settings").document("distribution_mode"),
                forceServer = forceMetaRefresh
            )
            if (dmDoc != null && dmDoc.exists()) {
                dmDoc.getString("mode")?.let { modeStr ->
                    runCatching {
                        appState._distributionMode.value = BookingDistributionMode.valueOf(modeStr)
                        cache?.saveRawStringCache(
                            "distribution_mode",
                            modeStr,
                            dmRemote.version,
                            dmRemote.fullVersion
                        )
                    }
                }
            }
        } else {
            cachedDm?.let { dm ->
                runCatching { appState._distributionMode.value = BookingDistributionMode.valueOf(dm) }
            }
        }

        // 3. Layer 2 + Layer 4: Bundle-first & Delta-synced core catalogs in PARALLEL for instant startup
        coroutineScope {
            val catsJob = async {
                appState._categories.value = com.example.data.sync.CatalogBundleSyncEngine.syncWithBundleFallback(
                    db = db,
                    cache = cache,
                    cacheKey = "categories",
                    bundleId = "categories",
                    collectionName = "categories",
                    clazz = CategoryEntity::class.java,
                    limit = 200L,
                    metaVersions = meta,
                    idSelector = { it.id },
                    parser = ::parseCategorySnapshot,
                    sortAndFilter = { list ->
                        list.distinctBy { it.id }
                            .sortedWith(compareByDescending<CategoryEntity> { it.isPinned }.thenBy { it.order })
                    },
                    forceFull = forceMetaRefresh
                )
            }

            val citiesJob = async {
                appState._cities.value = com.example.data.sync.CatalogBundleSyncEngine.syncWithBundleFallback(
                    db = db,
                    cache = cache,
                    cacheKey = "cities",
                    bundleId = "cities",
                    collectionName = "cities",
                    clazz = CityEntity::class.java,
                    limit = 100L,
                    metaVersions = meta,
                    idSelector = { it.id },
                    parser = ::parseCitySnapshot,
                    sortAndFilter = { list -> list.distinctBy { it.id }.sortedBy { it.sortOrder } },
                    forceFull = forceMetaRefresh
                )
            }

            val providersJob = async {
                val syncedProviders = com.example.data.sync.CatalogBundleSyncEngine.syncWithBundleFallback(
                    db = db,
                    cache = cache,
                    cacheKey = "providers",
                    bundleId = "providers",
                    collectionName = "providers",
                    clazz = ProviderEntity::class.java,
                    limit = catalogLimit,
                    metaVersions = meta,
                    idSelector = { it.id },
                    parser = ::parseProviderSnapshot,
                    forceFull = forceMetaRefresh
                )
                applyProvidersPartitioned(appState, syncedProviders)
                appState._isProvidersLoading.value = false
            }

            val storesJob = async {
                appState._stores.value = com.example.data.sync.CatalogBundleSyncEngine.syncWithBundleFallback(
                    db = db,
                    cache = cache,
                    cacheKey = "stores",
                    bundleId = "stores",
                    collectionName = "stores",
                    clazz = StoreEntity::class.java,
                    limit = catalogLimit,
                    metaVersions = meta,
                    idSelector = { it.id },
                    parser = ::parseStoreSnapshot,
                    sortAndFilter = { list ->
                        list.filter { !it.isDeleted && it.isApproved && it.isActive && !it.isBlocked }
                    },
                    forceFull = forceMetaRefresh
                )
            }

            val propertiesJob = async {
                appState._properties.value = com.example.data.sync.CatalogBundleSyncEngine.syncWithBundleFallback(
                    db = db,
                    cache = cache,
                    cacheKey = "properties",
                    bundleId = "properties",
                    collectionName = "properties",
                    clazz = PropertyEntity::class.java,
                    limit = catalogLimit,
                    metaVersions = meta,
                    idSelector = { it.id },
                    parser = ::parsePropertySnapshot,
                    sortAndFilter = { list ->
                        list.filter { !it.isDeleted && it.isApproved && it.isActive && !it.isBlocked }
                    },
                    forceFull = forceMetaRefresh
                )
            }

            awaitAll(catsJob, citiesJob, providersJob, storesJob, propertiesJob)
        }

        // 4. Delta-synced secondary catalogs + Layer 3 CDN products sync
        appState._banners.value = com.example.data.sync.CatalogBundleSyncEngine.syncWithBundleFallback(
            db = db,
            cache = cache,
            cacheKey = "banners",
            bundleId = "banners",
            collectionName = "banners",
            clazz = BannerEntity::class.java,
            limit = limit,
            metaVersions = meta,
            idSelector = { it.id },
            parser = { doc -> runCatching { doc.toObject(BannerEntity::class.java)?.copy(id = doc.id) }.getOrNull() },
            sortAndFilter = { list -> list.sortedBy { it.order } },
            forceFull = forceMetaRefresh
        )

        appState._customProfileTabs.value = FirestoreDeltaSyncManager.syncCollection(
            db = db,
            cache = cache,
            cacheKey = "custom_profile_tabs",
            collectionName = "custom_profile_tabs",
            clazz = CustomProfileTabEntity::class.java,
            limit = limit,
            metaVersions = meta,
            idSelector = { it.id },
            parser = { doc -> runCatching { doc.toObject(CustomProfileTabEntity::class.java)?.copy(id = doc.id) }.getOrNull() },
            sortAndFilter = { list -> list.sortedBy { it.displayOrder } },
            forceFull = forceMetaRefresh
        )

        appState._colorPalettes.value = FirestoreDeltaSyncManager.syncCollection(
            db = db,
            cache = cache,
            cacheKey = "color_themes",
            collectionName = "color_themes",
            clazz = ColorPaletteEntity::class.java,
            limit = limit,
            metaVersions = meta,
            idSelector = { it.id },
            parser = { doc -> runCatching { doc.toObject(ColorPaletteEntity::class.java)?.copy(id = doc.id) }.getOrNull() },
            forceFull = forceMetaRefresh
        )

        appState._products.value = com.example.data.sync.CdnCatalogSyncManager.syncProductsWithCdnFallback(
            db = db,
            cache = cache,
            metaVersions = meta,
            limit = limit,
            forceFull = forceMetaRefresh
        )

        appState._jobListings.value = FirestoreDeltaSyncManager.syncCollection(
            db = db,
            cache = cache,
            cacheKey = "job_listings",
            collectionName = "job_listings",
            clazz = JobEntity::class.java,
            limit = limit,
            metaVersions = meta,
            idSelector = { it.id },
            parser = { doc ->
                runCatching {
                    doc.toObject(JobEntity::class.java)?.let {
                        val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
                        val act = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
                        val pin = doc.getBoolean("isPinned") == true || doc.getBoolean("pinned") == true
                        it.copy(id = doc.id, isDeleted = isDel, isActive = act, isPinned = pin)
                    }
                }.getOrNull()
            },
            forceFull = forceMetaRefresh
        )
    } catch (ce: kotlinx.coroutines.CancellationException) {
        throw ce
    } catch (e: Exception) {
        android.util.Log.w("RealtimeOnDemand", "Failed initial delta sync: ${e.message}", e)
        appState._isProvidersLoading.value = false
    }
}

internal suspend fun loadRegisteredUsersHelper(db: FirebaseFirestore, limit: Long): List<Map<String, Any>> =
    try {
        db.collection("registered_users").limit(limit).get().await().documents.mapNotNull { doc ->
            val data = doc.data?.toMutableMap() ?: mutableMapOf()
            data["id"] = doc.id
            data
        }
    } catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadInternalWalletsHelper(
    db: FirebaseFirestore,
    limit: Long,
    userId: String,
    customerPhone: String
): List<InternalWalletEntity> = try {
    val cleanPhone = AppPreferenceHelper.normalizePhoneNumber(customerPhone)
    if (userId.isBlank() && cleanPhone.isBlank()) {
        db.collection("internal_wallets").limit(limit).get().await().documents
            .mapNotNull { it.toObject(InternalWalletEntity::class.java)?.copy(id = it.id) }
    } else {
        val resultMap = LinkedHashMap<String, InternalWalletEntity>()
        val candidateDocIds = listOfNotNull(
            userId.takeIf { it.isNotBlank() },
            cleanPhone.takeIf { it.isNotBlank() },
            userId.takeIf { it.isNotBlank() }?.let { "wallet_$it" },
            cleanPhone.takeIf { it.isNotBlank() }?.let { "wallet_$it" }
        ).distinct()
        for (docId in candidateDocIds) {
            runCatching {
                val snap = db.collection("internal_wallets").document(docId).get().await()
                if (snap.exists()) {
                    snap.toObject(InternalWalletEntity::class.java)?.copy(id = snap.id)
                        ?.let { resultMap[it.id] = it }
                }
            }
        }
        if (cleanPhone.isNotBlank()) {
            val phoneVariants = listOf(cleanPhone, "0$cleanPhone", "+967$cleanPhone").distinct()
            runCatching {
                db.collection("internal_wallets")
                    .whereIn("ownerPhone", phoneVariants)
                    .limit(10)
                    .get().await().documents.forEach { doc ->
                        doc.toObject(InternalWalletEntity::class.java)?.copy(id = doc.id)
                            ?.let { resultMap[it.id] = it }
                    }
            }
        }
        resultMap.values.toList()
    }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

internal suspend fun loadWalletTransactionsHelper(
    db: FirebaseFirestore,
    limit: Long,
    userId: String,
    customerPhone: String
): List<WalletTransactionEntity> = try {
    val cleanPhone = AppPreferenceHelper.normalizePhoneNumber(customerPhone)
    if (userId.isBlank() && cleanPhone.isBlank()) {
        db.collection("wallet_transactions").orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(limit).get().await().documents.mapNotNull { it.toObject(WalletTransactionEntity::class.java) }
    } else {
        val candidateWalletIds = listOfNotNull(
            userId.takeIf { it.isNotBlank() },
            cleanPhone.takeIf { it.isNotBlank() },
            userId.takeIf { it.isNotBlank() }?.let { "wallet_$it" },
            cleanPhone.takeIf { it.isNotBlank() }?.let { "wallet_$it" }
        ).distinct().take(10)
        if (candidateWalletIds.isEmpty()) emptyList()
        else db.collection("wallet_transactions")
            .whereIn("walletId", candidateWalletIds)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(limit)
            .get().await().documents.mapNotNull { it.toObject(WalletTransactionEntity::class.java) }
    }
} catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
} catch (_: Exception) { emptyList() }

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

internal suspend fun loadJobApplicationsHelper(db: FirebaseFirestore, limit: Long): List<JobApplicationEntity> = try {
    db.collection("job_applications").limit(limit).get().await().documents
        .mapNotNull { it.toObject(JobApplicationEntity::class.java)?.copy(id = it.id) }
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
    android.util.Log.w("RealtimeOnDemand", "loadProvidersPageHelper failed: ${e.message}")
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
    android.util.Log.w("RealtimeOnDemand", "loadStoresPageHelper failed: ${e.message}")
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
    android.util.Log.w("RealtimeOnDemand", "loadPropertiesPageHelper failed: ${e.message}")
    Pair(emptyList(), null)
}
