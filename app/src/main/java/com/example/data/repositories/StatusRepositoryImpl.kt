package com.example.data.repositories

import android.content.Context
import com.example.data.BookingEntity
import com.example.data.NotificationEntity
import com.example.data.PendingProviderEntity
import com.example.data.models.InstantRequestEntity
import com.example.utils.AppConstants
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * 📦 StatusRepositoryImpl
 * Implements IStatusRepository for system stats, pending join requests, notifications, and system bookings.
 */
class StatusRepositoryImpl(
    @Suppress("UNUSED_PARAMETER") context: Context? = null
) : IStatusRepository {

    private val firestore = FirebaseFirestore.getInstance()
    @Volatile
    private var lastCountersFetchMs: Long = 0L
    @Volatile
    private var cachedCountersMetrics: SystemStatusMetrics? = null

    override fun getSystemMetrics(): Flow<SystemStatusMetrics> = callbackFlow {
        val listener: ListenerRegistration = firestore.collection(AppConstants.COL_JOIN_REQUESTS)
            .whereEqualTo("status", "PENDING")
            .limit(100)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(SystemStatusMetrics())
                    return@addSnapshotListener
                }

                val pendingCount = snapshot?.size() ?: 0
                val nowMs = System.currentTimeMillis()
                val cached = cachedCountersMetrics
                if (cached != null && (nowMs - lastCountersFetchMs) < 15_000L) {
                    trySend(cached.copy(pendingJoinRequestsCount = pendingCount, lastUpdatedTimestamp = nowMs))
                    return@addSnapshotListener
                }

                firestore.collection("system_stats").document("system_counters").get()
                    .addOnSuccessListener { doc ->
                        val updatedAt = System.currentTimeMillis()
                        if (doc.exists()) {
                            val metrics = SystemStatusMetrics(
                                providersCount = doc.getLong("providersCount")?.toInt() ?: 0,
                                storesCount = doc.getLong("storesCount")?.toInt() ?: 0,
                                propertiesCount = doc.getLong("propertiesCount")?.toInt() ?: 0,
                                instantRequestsCount = doc.getLong("instantRequestsCount")?.toInt() ?: 0,
                                bookingsCount = doc.getLong("bookingsCount")?.toInt() ?: 0,
                                pendingJoinRequestsCount = pendingCount,
                                lastUpdatedTimestamp = updatedAt
                            )
                            cachedCountersMetrics = metrics
                            lastCountersFetchMs = updatedAt
                            trySend(metrics)
                        } else {
                            trySend(SystemStatusMetrics(pendingJoinRequestsCount = pendingCount, lastUpdatedTimestamp = updatedAt))
                        }
                    }.addOnFailureListener {
                        trySend(SystemStatusMetrics(pendingJoinRequestsCount = pendingCount, lastUpdatedTimestamp = System.currentTimeMillis()))
                    }
            }

        awaitClose { listener.remove() }
    }

    override fun getSystemMetricsFlow(): Flow<SystemStatusMetrics> = getSystemMetrics()

    override fun getPendingJoinRequests(): Flow<List<PendingProviderEntity>> = callbackFlow {
        val listener = firestore.collection(AppConstants.COL_JOIN_REQUESTS)
            .whereEqualTo("status", "PENDING")
            .limit(100)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                val list = snapshot.documents.mapNotNull { doc ->
                    PendingProviderEntity(
                        id = doc.id,
                        name = doc.getString("fullName") ?: doc.getString("name") ?: "",
                        phone = doc.getString("phone") ?: "",
                        categoryId = doc.getString("categoryId") ?: doc.getString("professionCategory") ?: doc.getString("category") ?: "",
                        area = doc.getString("city") ?: doc.getString("area") ?: "",
                        localNeighborhood = doc.getString("localNeighborhood") ?: doc.getString("neighborhood") ?: "",
                        status = doc.getString("status") ?: "PENDING",
                        reason = doc.getString("reason") ?: ""
                    )
                }
                trySend(list)
            }

        awaitClose { listener.remove() }
    }

    override fun getPendingJoinRequestsFlow(): Flow<List<PendingProviderEntity>> = getPendingJoinRequests()

    override fun getSystemBookings(): Flow<List<BookingEntity>> = callbackFlow {
        val listener = firestore.collection(AppConstants.COL_BOOKINGS)
            .limit(100)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                val list = snapshot.documents.mapNotNull { doc ->
                    val resolvedName = doc.getString("customerName")
                        ?: doc.getString("clientName")
                        ?: doc.getString("fullName")
                        ?: ""
                    val resolvedPhone = doc.getString("customerPhone")
                        ?: doc.getString("clientPhone")
                        ?: doc.getString("userPhone")
                        ?: ""
                    val resolvedArea = doc.getString("customerArea")
                        ?: doc.getString("clientAddress")
                        ?: doc.getString("fullAddress")
                        ?: ""
                    val resolvedDate = doc.getString("date")
                        ?: doc.getString("scheduledDate")
                        ?: doc.getString("dateString")
                        ?: ""
                    val resolvedTime = doc.getString("time")
                        ?: doc.getString("timeString")
                        ?: ""
                    val resolvedAmount = doc.getDouble("totalAmount")
                        ?: doc.getDouble("priceYer")
                        ?: doc.getDouble("price")
                        ?: 0.0
                    BookingEntity(
                        id = doc.id,
                        bookingCode = doc.getString("bookingCode") ?: doc.id.take(8).uppercase(),
                        serviceType = doc.getString("serviceTitle") ?: doc.getString("serviceType") ?: "خدمة عامة",
                        providerId = doc.getString("providerId") ?: "",
                        providerName = doc.getString("providerName") ?: "",
                        customerName = resolvedName,
                        customerPhone = resolvedPhone,
                        customerArea = resolvedArea,
                        clientName = resolvedName,
                        status = doc.getString("status") ?: "PENDING",
                        date = resolvedDate,
                        time = resolvedTime,
                        dateString = resolvedDate,
                        timeString = resolvedTime,
                        totalAmount = resolvedAmount,
                        price = resolvedAmount
                    )
                }
                trySend(list)
            }

        awaitClose { listener.remove() }
    }

    override fun getSystemBookingsFlow(): Flow<List<BookingEntity>> = getSystemBookings()

    override fun getInstantRequests(): Flow<List<InstantRequestEntity>> = callbackFlow {
        val listener = firestore.collection(AppConstants.COL_INSTANT_REQUESTS)
            .limit(100)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                val list = snapshot.documents.mapNotNull { doc ->
                    InstantRequestEntity(
                        id = doc.id,
                        userId = doc.getString("userId") ?: "",
                        requestCode = doc.getString("requestCode") ?: doc.id.take(6).uppercase(),
                        serviceTitle = doc.getString("serviceTitle") ?: doc.getString("title") ?: "",
                        categoryName = doc.getString("category") ?: doc.getString("categoryName") ?: "",
                        userCity = doc.getString("userCity") ?: doc.getString("city") ?: "",
                        userNeighborhood = doc.getString("userNeighborhood") ?: doc.getString("address") ?: "",
                        description = doc.getString("detailsDescription") ?: doc.getString("description") ?: "",
                        acceptedPrice = doc.getDouble("maxBudgetYer") ?: doc.getDouble("acceptedPrice") ?: 0.0,
                        status = doc.getString("status") ?: "WAITING_FOR_OFFERS",
                        offersCount = (doc.getLong("offersCount") ?: 0L).toInt(),
                        createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis(),
                        expiresAt = doc.getLong("expiresAt") ?: (System.currentTimeMillis() + 30 * 60 * 1000L)
                    )
                }
                trySend(list)
            }

        awaitClose { listener.remove() }
    }

    override fun getInstantRequestsFlow(): Flow<List<InstantRequestEntity>> = getInstantRequests()

    override fun getNotifications(): Flow<List<NotificationEntity>> = callbackFlow {
        val listener = firestore.collection(AppConstants.COL_NOTIFICATIONS)
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                val list = snapshot.documents.mapNotNull { doc ->
                    NotificationEntity(
                        id = doc.id,
                        title = doc.getString("title") ?: "",
                        message = doc.getString("message") ?: doc.getString("body") ?: "",
                        timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis(),
                        notificationType = doc.getString("notificationType") ?: "SYSTEM"
                    )
                }
                trySend(list)
            }

        awaitClose { listener.remove() }
    }

    override fun getNotificationsFlow(): Flow<List<NotificationEntity>> = getNotifications()

    override suspend fun approveJoinRequest(request: PendingProviderEntity): Result<Unit> =
        approveJoinRequestInternal(firestore, request)

    override suspend fun rejectJoinRequest(request: PendingProviderEntity, reason: String): Result<Unit> =
        rejectJoinRequestInternal(firestore, request, reason)

    override suspend fun clearNotifications(): Result<Unit> {
        return try {
            val unreadSnap = try {
                firestore.collection(AppConstants.COL_NOTIFICATIONS)
                    .whereEqualTo("isRead", false)
                    .limit(200)
                    .get()
                    .await()
            } catch (_: Exception) {
                firestore.collection(AppConstants.COL_NOTIFICATIONS)
                    .limit(200)
                    .get()
                    .await()
            }
            if (!unreadSnap.isEmpty) {
                val batch = firestore.batch()
                unreadSnap.documents.forEach { doc ->
                    batch.update(doc.reference, "isRead", true)
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun refreshSystemStatus(): Result<Unit> {
        return try {
            val doc = firestore.collection("system_stats").document("system_counters")
                .get(com.google.firebase.firestore.Source.SERVER)
                .await()
            val updatedAt = System.currentTimeMillis()
            if (doc.exists()) {
                cachedCountersMetrics = SystemStatusMetrics(
                    providersCount = doc.getLong("providersCount")?.toInt() ?: 0,
                    storesCount = doc.getLong("storesCount")?.toInt() ?: 0,
                    propertiesCount = doc.getLong("propertiesCount")?.toInt() ?: 0,
                    instantRequestsCount = doc.getLong("instantRequestsCount")?.toInt() ?: 0,
                    bookingsCount = doc.getLong("bookingsCount")?.toInt() ?: 0,
                    pendingJoinRequestsCount = cachedCountersMetrics?.pendingJoinRequestsCount ?: 0,
                    lastUpdatedTimestamp = updatedAt
                )
                lastCountersFetchMs = updatedAt
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
