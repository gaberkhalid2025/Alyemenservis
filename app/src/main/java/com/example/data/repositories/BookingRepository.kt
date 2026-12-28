package com.example.data.repositories

import android.content.Context
import android.util.Log
import com.example.data.BookingEntity
import com.example.data.LocalAppCacheManager
import com.example.security.BookingSecurityHelper
import com.example.utils.AnalyticsEventsHelper
import com.example.utils.AppConstants
import com.example.utils.BookingNotificationManager
import com.example.utils.BookingUtils
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.example.data.local.toEntity
import com.example.data.local.toRoomEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/**
 * 📦 BookingRepository
 * Offline-First repository implementation for bookings.
 * Synchronizes with Firestore while caching locally via LocalAppCacheManager and Moshi.
 * Enforces security validations, 8-hour countdown rule, and SHA-256 PIN hashing.
 */
class BookingRepository(
    internal val context: Context,
    internal val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) : IBookingRepository {

    companion object {
        private const val ENABLE_CLOUD_BOOKING_FUNCTIONS = false
    }

    internal val enableCloudBookingFunctions: Boolean get() = ENABLE_CLOUD_BOOKING_FUNCTIONS

    private val repositoryScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)

    private val cacheManager = LocalAppCacheManager(context)
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    internal val _cachedBookings = MutableStateFlow<List<BookingEntity>>(emptyList())
    override val cachedBookings: StateFlow<List<BookingEntity>> = _cachedBookings.asStateFlow()

    init {
        repositoryScope.launch {
            loadFromCacheAsync()
        }
    }

    private suspend fun loadFromCacheAsync(): List<BookingEntity> {
        return try {
            val bookingDao = com.example.data.local.AppDatabase.getInstance(context).bookingDao()
            val list = bookingDao.getAllBookingsList().map { it.toEntity() }
            val now = System.currentTimeMillis()
            val normalizedList = list.map { booking ->
                if (booking.isLocked && booking.lockedUntil != null && now > booking.lockedUntil) {
                    booking.copy(isLocked = false, lockedUntil = null)
                } else {
                    booking
                }
            }
            if (normalizedList.isNotEmpty()) {
                _cachedBookings.value = normalizedList
            }
            normalizedList
        } catch (e: Exception) {
            com.example.utils.SafeLog.warnHandled("BookingRepository", e)
            _cachedBookings.value
        }
    }

    private fun loadFromCache(): List<BookingEntity> {
        val now = System.currentTimeMillis()
        return _cachedBookings.value.map { booking ->
            if (booking.isLocked && booking.lockedUntil != null && now > booking.lockedUntil) {
                booking.copy(isLocked = false, lockedUntil = null)
            } else {
                booking
            }
        }
    }

    private val cacheMutex = kotlinx.coroutines.sync.Mutex()

    internal fun saveToCache(list: List<BookingEntity>) {
        _cachedBookings.value = list
        try {
            val bookingDao = com.example.data.local.AppDatabase.getInstance(context).bookingDao()
            val roomList = list.map { it.toRoomEntity() }
            repositoryScope.launch {
                cacheMutex.withLock {
                    try {
                        bookingDao.replaceAllBookings(roomList)
                    } catch (e: Exception) {
                        com.example.utils.SafeLog.warnHandled("BookingRepository", e)
                    }
                }
            }
        } catch (e: Exception) {
            com.example.utils.SafeLog.warnHandled("BookingRepository", e)
        }
    }

    /**
     * Realtime flow of all bookings for a user with offline fallback.
     */
    override fun getUserBookings(userId: String, pageLimit: Long): Flow<List<BookingEntity>> =
        getBookingsFlowInternal(userId, isProvider = false, pageLimit = pageLimit)

    /**
     * Realtime flow of all bookings for a provider with offline fallback.
     */
    override fun getProviderBookings(providerId: String, pageLimit: Long): Flow<List<BookingEntity>> =
        getBookingsFlowInternal(providerId, isProvider = true, pageLimit = pageLimit)

    /**
     * Realtime flow of all bookings for a user or provider with offline fallback.
     */
    override fun getBookingsFlow(userId: String, isProvider: Boolean): Flow<List<BookingEntity>> =
        getBookingsFlowInternal(userId, isProvider = isProvider, pageLimit = 100L)

    private fun getBookingsFlowInternal(
        userId: String,
        isProvider: Boolean,
        pageLimit: Long
    ): Flow<List<BookingEntity>> = callbackFlow {
        val safeLimit = pageLimit.coerceIn(1L, 500L)
        val cleanUser = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(userId).ifBlank { userId.trim() }
        fun filterLocal(items: List<BookingEntity>): List<BookingEntity> {
            return if (userId.isNotBlank()) {
                items.filter {
                    if (isProvider) {
                        it.providerId == userId ||
                            com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(it.providerPhone) == cleanUser
                    } else {
                        it.clientId == userId ||
                            it.customerPhone == userId ||
                            com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(it.effectiveCustomerPhone) == cleanUser
                    }
                }
            } else items
        }

        // Emit Room cache immediately for instant offline rendering
        val local = loadFromCache().ifEmpty { loadFromCacheAsync() }
        if (local.isNotEmpty()) {
            trySend(filterLocal(local))
        }

        val collection = firestore.collection(AppConstants.COL_BOOKINGS)
        val query = if (userId.isNotBlank()) {
            val baseQuery = if (isProvider) collection.whereEqualTo("providerId", userId)
            else collection.whereEqualTo("clientId", userId)
            baseQuery.limit(safeLimit)
        } else {
            collection.orderBy("createdAt", Query.Direction.DESCENDING).limit(safeLimit)
        }

        val listener: ListenerRegistration = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                com.example.utils.SafeLog.warnHandled("BookingRepository", error)
                trySend(filterLocal(loadFromCache()))
                return@addSnapshotListener
            }

            if (snapshot != null) {
                val list = snapshot.documents.mapNotNull { doc ->
                    try {
                        doc.toObject(BookingEntity::class.java)?.copy(id = doc.id)
                    } catch (e: Exception) {
                        null
                    }
                }
                val fetchedIds = list.map { it.id }.toSet()
                val merged = if (userId.isBlank() && list.size >= safeLimit.toInt()) {
                    list
                } else {
                    list + _cachedBookings.value.filterNot { it.id in fetchedIds }
                }
                saveToCache(merged)
                trySend(list)
            }
        }

        awaitClose { listener.remove() }
    }

    /**
     * Creates a new booking with auto-generated booking code and hashed PIN.
     */
    override fun createBooking(
        booking: BookingEntity,
        rawPasswordPin: String,
        onSuccess: (BookingEntity) -> Unit,
        onError: (String) -> Unit
    ) {
        try {
            // Check local technician schedule conflict first
            val targetDate = booking.date.ifBlank { booking.dateString }
            val targetTime = booking.time.ifBlank { booking.timeString }
            if (booking.technicianId.isNotBlank() && BookingUtils.hasTechnicianConflict(booking.technicianId, targetDate, targetTime, _cachedBookings.value)) {
                onError("عذراً، الفني لديه حجز آخر مجدول في نفس التوقيت المختار (+/- ساعتين). يرجى اختيار موعد آخر أو التواصل مع الفني.")
                return
            }

            fun persistBooking() {
                val docId = if (booking.id.isNotBlank()) booking.id else firestore.collection(AppConstants.COL_BOOKINGS).document().id
                val finalCode = if (booking.bookingNumber.isNotBlank()) booking.bookingNumber else BookingUtils.generateBookingNumber()
                val rawPin = if (rawPasswordPin.isNotBlank()) rawPasswordPin else BookingUtils.generateBookingPassword()
            val hashedPin = BookingSecurityHelper.hashPin(rawPin)

            val scheduledTs = if (booking.scheduledAt > 0) booking.scheduledAt
            else BookingUtils.parseScheduledTimestamp(booking.date.ifBlank { booking.dateString }, booking.time.ifBlank { booking.timeString })

            val finalBooking = booking.copy(
                id = docId,
                bookingNumber = finalCode,
                bookingCode = finalCode,
                pinCode = hashedPin,
                scheduledAt = scheduledTs,
                status = if (booking.status.isBlank()) "PENDING" else booking.status,
                createdAt = if (booking.createdAt > 0) booking.createdAt else System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )

            // Save immediately in local cache
            val current = _cachedBookings.value.toMutableList()
            current.removeAll { it.id == docId }
            current.add(0, finalBooking)
            saveToCache(current)

            // Sync to Firestore directly with .set() to save read costs
            firestore.collection(AppConstants.COL_BOOKINGS).document(docId).set(finalBooking)
                .addOnSuccessListener {
                    // Write Notification payloads to "notifications" collection
                    val cleanCustPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(finalBooking.effectiveCustomerPhone)
                        .ifBlank { finalBooking.customerPhone }
                    val userNotifId = "notif_user_${finalBooking.id}"
                    val userNotif = mapOf(
                        "id" to userNotifId,
                        "dedupKey" to "NEW_BOOKING_USER_${finalBooking.id}",
                        "title" to "تم استلام طلب حجزك بنجاح",
                        "message" to "مرحباً! تم استلام طلب حجزك برقم #${finalBooking.bookingNumber} بنجاح وهو قيد المراجعة.",
                        "targetType" to "USER",
                        "targetValue" to cleanCustPhone,
                        "bookingId" to finalBooking.id,
                        "timestamp" to System.currentTimeMillis()
                    )
                    firestore.collection(AppConstants.COL_NOTIFICATIONS).document(userNotifId).set(userNotif)
                        .addOnFailureListener { e -> com.example.utils.SafeLog.warnHandled("BookingRepository", e) }

                    fun dispatchProviderNotif(phone: String) {
                        val normalizedPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(phone)
                        val canonicalTarget = normalizedPhone.ifBlank { finalBooking.providerId.trim() }
                        if (canonicalTarget.isNotBlank()) {
                            val dedupKey = "NEW_BOOKING_${finalBooking.id}_PROVIDER_$canonicalTarget"
                            val providerNotifId = "notif_NEW_BOOKING_${finalBooking.id}_PROVIDER".replace(Regex("[^A-Za-z0-9_-]"), "_")
                            val providerNotif = mapOf(
                                "id" to providerNotifId,
                                "dedupKey" to dedupKey,
                                "title" to "طلب حجز جديد برقم #${finalBooking.bookingNumber}",
                                "message" to "لديك طلب حجز جديد برقم #${finalBooking.bookingNumber} من العميل ${finalBooking.customerName.ifEmpty { finalBooking.clientName }}.",
                                "targetType" to "PROVIDER",
                                "targetValue" to canonicalTarget,
                                "targetPhone" to normalizedPhone,
                                "bookingId" to finalBooking.id,
                                "timestamp" to System.currentTimeMillis()
                            )
                            firestore.collection(AppConstants.COL_NOTIFICATIONS).document(providerNotifId).set(providerNotif)
                                .addOnFailureListener { e -> com.example.utils.SafeLog.warnHandled("BookingRepository", e) }
                        }
                    }

                    // Resolve provider phone if blank
                    if (finalBooking.providerPhone.isBlank() && finalBooking.providerId.isNotBlank()) {
                        firestore.collection("providers").document(finalBooking.providerId).get()
                            .addOnSuccessListener { pDoc ->
                                val pPhone = pDoc.getString("phone") ?: ""
                                if (pPhone.isNotBlank()) {
                                    firestore.collection(AppConstants.COL_BOOKINGS).document(docId).update("providerPhone", pPhone)
                                    dispatchProviderNotif(pPhone)
                                } else {
                                    dispatchProviderNotif("")
                                }
                            }
                            .addOnFailureListener {
                                dispatchProviderNotif("")
                            }
                    } else {
                        dispatchProviderNotif(finalBooking.providerPhone)
                    }

                    try {
                        BookingNotificationManager(context, firestore).notifyBookingCreated(finalBooking)
                    } catch (e: Exception) {
                        com.example.utils.SafeLog.warnHandled("BookingRepository", e)
                    }

                    AnalyticsEventsHelper.logBookingCreated(context, finalBooking.id, finalBooking.serviceType, finalBooking.totalAmount)
                    com.example.data.sync.StatsAggregationManager.recordBookingCreated(firestore)

                    onSuccess(finalBooking)
                }
                .addOnFailureListener { ex ->
                    val firestoreEx = ex as? com.google.firebase.firestore.FirebaseFirestoreException
                    val isOffline = firestoreEx?.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.UNAVAILABLE ||
                        ex.message?.contains("offline", ignoreCase = true) == true ||
                        ex.message?.contains("network", ignoreCase = true) == true

                    if (isOffline) {
                        // Queue in OfflineQueueManager for automatic WorkManager sync + keep LocalAppCacheManager compatibility
                        val bookingMap = mapOf<String, Any?>(
                            "id" to finalBooking.id,
                            "bookingNumber" to finalBooking.bookingNumber,
                            "bookingCode" to finalBooking.bookingCode,
                            "pinCode" to finalBooking.pinCode,
                            "clientId" to finalBooking.clientId,
                            "providerId" to finalBooking.providerId,
                            "technicianId" to finalBooking.technicianId,
                            "providerName" to finalBooking.providerName,
                            "providerPhone" to finalBooking.providerPhone,
                            "customerName" to finalBooking.customerName,
                            "customerPhone" to finalBooking.customerPhone,
                            "customerArea" to finalBooking.customerArea,
                            "serviceType" to finalBooking.serviceType,
                            "serviceName" to finalBooking.serviceName,
                            "date" to finalBooking.date,
                            "time" to finalBooking.time,
                            "scheduledAt" to finalBooking.scheduledAt,
                            "status" to finalBooking.status,
                            "totalAmount" to finalBooking.totalAmount,
                            "createdAt" to finalBooking.createdAt,
                            "updatedAt" to finalBooking.updatedAt
                        )
                        com.example.utils.OfflineQueueManager(context.applicationContext).addToQueue(
                            com.example.utils.OfflineRequest(
                                id = finalBooking.id,
                                type = "BOOKING",
                                data = bookingMap,
                                priority = 1
                            )
                        )
                        onError("تعذر الاتصال بالخادم حالياً؛ تم حفظ الحجز محلياً في طابور المزامنة وسيتم إرساله تلقائياً فور عودة الإنترنت.")
                    } else {
                        // Rollback optimistic local cache on permanent server rejection
                        val rolledBack = _cachedBookings.value.filterNot { it.id == finalBooking.id }
                        saveToCache(rolledBack)
                        onError(ex.localizedMessage ?: "فشل إنشاء الحجز في الخادم، يرجى المحاولة مرة أخرى.")
                    }
                }
            }

            val checkField = when {
                booking.technicianId.isNotBlank() -> "technicianId" to booking.technicianId
                booking.providerId.isNotBlank() -> "providerId" to booking.providerId
                else -> null
            }
            if (checkField != null && targetDate.isNotBlank()) {
                firestore.collection(AppConstants.COL_BOOKINGS)
                    .whereEqualTo(checkField.first, checkField.second)
                    .whereEqualTo("date", targetDate)
                    .limit(25)
                    .get()
                    .addOnSuccessListener { snap ->
                        val remoteBookings = snap.documents.mapNotNull {
                            runCatching { it.toObject(BookingEntity::class.java)?.copy(id = it.id) }.getOrNull()
                        }
                        val techConflict = booking.technicianId.isNotBlank() &&
                            BookingUtils.hasTechnicianConflict(booking.technicianId, targetDate, targetTime, remoteBookings)
                        val exactSlotConflict = remoteBookings.any {
                            it.effectiveTime.trim() == targetTime.trim() &&
                                com.example.utils.BookingStateMachine.isSlotOccupiedStatus(it.status)
                        }
                        if (techConflict || exactSlotConflict) {
                            onError("عذراً، هذا الموعد ($targetDate - $targetTime) محجوز مسبقاً. يرجى اختيار توقيت آخر.")
                        } else {
                            persistBooking()
                        }
                    }
                    .addOnFailureListener {
                        persistBooking()
                    }
            } else {
                persistBooking()
            }
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "فشل إنشاء الحجز")
        }
    }

    internal fun dispatchBookingActionToCloud(
        payload: Map<String, Any?>,
        onSuccess: () -> Unit,
        onFallbackDirect: () -> Unit,
        onServerRejected: (String) -> Unit
    ) = dispatchBookingActionToCloudImpl(payload, onSuccess, onFallbackDirect, onServerRejected)

    /**
     * Updates status of a booking (e.g. APPROVED, IN_PROGRESS, COMPLETED).
     */
    override fun updateBookingStatus(
        bookingId: String,
        newStatus: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) = updateBookingStatusImpl(bookingId, newStatus, onSuccess, onError)

    /**
     * Cancels booking enforcing 8-hour rule and PIN verification.
     */
    override fun cancelBookingWithSecurity(
        booking: BookingEntity,
        inputPinOrPassword: String,
        cancellationReason: String,
        cancelledBy: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) = cancelBookingWithSecurityImpl(booking, inputPinOrPassword, cancellationReason, cancelledBy, onSuccess, onError)

    /**
     * Direct cancellation of a booking by ID (Deprecated: enforces security checks via cancelBookingWithSecurity).
     */
    @Deprecated(
        "Use cancelBookingWithSecurity to enforce 8-hour rule and PIN verification",
        ReplaceWith("cancelBookingWithSecurity(booking, inputPinOrPassword, cancellationReason, cancelledBy, onSuccess, onError)")
    )
    fun cancelBooking(
        bookingId: String,
        cancellationReason: String = "إلغاء من قبل المستخدم",
        cancelledBy: String = "USER",
        inputPinOrPassword: String = "",
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val booking = _cachedBookings.value.find { it.id == bookingId }
        if (booking == null) {
            onError("لم يتم العثور على الحجز المطلوب")
            return
        }
        cancelBookingWithSecurity(booking, inputPinOrPassword, cancellationReason, cancelledBy, onSuccess, onError)
    }

    /**
     * Updates booking details (date, time, address, details) with 8-hour check.
     */
    override fun updateBookingDetails(
        updatedBooking: BookingEntity,
        inputPin: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) = updateBookingDetailsImpl(updatedBooking, inputPin, onSuccess, onError)

    /**
     * Deletes booking from database.
     */
    override fun deleteBooking(bookingId: String, onSuccess: () -> Unit, onError: (String) -> Unit) =
        deleteBookingImpl(bookingId, onSuccess, onError)

    suspend fun lockBooking(bookingId: String, lockDurationMs: Long): Result<Unit> =
        lockBookingImpl(bookingId, lockDurationMs)

    fun removeBookingsFromLocalCache(ids: Set<String>) {
        if (ids.isEmpty()) return
        val updated = _cachedBookings.value.filterNot { it.id in ids }
        saveToCache(updated)
    }

    fun upsertBookingInLocalCache(booking: BookingEntity) {
        val current = _cachedBookings.value.toMutableList()
        current.removeAll { it.id == booking.id }
        current.add(0, booking)
        saveToCache(current)
    }

}
