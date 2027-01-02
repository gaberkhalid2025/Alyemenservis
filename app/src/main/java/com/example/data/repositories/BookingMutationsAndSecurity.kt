package com.example.data.repositories

import com.example.data.BookingEntity
import com.example.security.BookingSecurityHelper
import com.example.utils.AnalyticsEventsHelper
import com.example.utils.AppConstants
import com.example.utils.BookingUtils
import kotlinx.coroutines.tasks.await

internal fun BookingRepository.dispatchBookingActionToCloudImpl(
    payload: Map<String, Any?>,
    onSuccess: () -> Unit,
    onFallbackDirect: () -> Unit,
    onServerRejected: (String) -> Unit
) {
    // خطة Firebase المجانية (Spark): التنفيذ المباشر عبر Firestore والقواعد الأمنية بدون استدعاء Cloud Functions مدفوعة
    if (!enableCloudBookingFunctions) {
        onFallbackDirect()
        return
    }
    val authUser = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }.getOrNull()
    if (authUser == null) {
        onFallbackDirect()
        return
    }
    try {
        com.google.firebase.functions.FirebaseFunctions.getInstance()
            .getHttpsCallable("manageBookingAction")
            .call(payload)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { ex ->
                val fnEx = ex as? com.google.firebase.functions.FirebaseFunctionsException
                val isBusinessRejection = fnEx != null && fnEx.code in listOf(
                    com.google.firebase.functions.FirebaseFunctionsException.Code.PERMISSION_DENIED,
                    com.google.firebase.functions.FirebaseFunctionsException.Code.FAILED_PRECONDITION,
                    com.google.firebase.functions.FirebaseFunctionsException.Code.INVALID_ARGUMENT
                )
                if (isBusinessRejection) {
                    onServerRejected(fnEx?.localizedMessage ?: "تعذر تنفيذ العملية من الخادم")
                } else {
                    com.example.utils.SafeLog.warnHandled("BookingRepository", ex)
                    onFallbackDirect()
                }
            }
    } catch (e: Exception) {
        com.example.utils.SafeLog.warnHandled("BookingRepository", e)
        onFallbackDirect()
    }
}

internal fun BookingRepository.updateBookingStatusImpl(
    bookingId: String,
    newStatus: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val now = System.currentTimeMillis()
    val updates = mutableMapOf<String, Any>(
        "status" to newStatus,
        "updatedAt" to now
    )

    val existingBooking = _cachedBookings.value.find { it.id == bookingId }
    if (existingBooking != null && existingBooking.status.isNotBlank()) {
        if (!com.example.utils.BookingStateMachine.canTransition(existingBooking.status, newStatus)) {
            onError("انتقال غير مسموح من الحالة (${existingBooking.status}) إلى ($newStatus)")
            return
        }
    }
    if (newStatus == "COMPLETED" && (existingBooking == null || existingBooking.completedAt == 0L)) {
        updates["completedAt"] = now
    }

    if (newStatus == "APPROVED" || newStatus == "ACCEPTED") {
        AnalyticsEventsHelper.logBookingAccepted(context, bookingId)
    }

    val previousBookings = _cachedBookings.value
    // Optimistic local update
    val current = previousBookings.map {
        if (it.id == bookingId) {
            it.copy(
                status = newStatus,
                updatedAt = now,
                completedAt = if (newStatus == "COMPLETED" && it.completedAt == 0L) now else it.completedAt
            )
        } else it
    }
    saveToCache(current)

    dispatchBookingActionToCloud(
        payload = mapOf(
            "action" to "UPDATE_STATUS",
            "bookingId" to bookingId,
            "newStatus" to newStatus
        ),
        onSuccess = onSuccess,
        onFallbackDirect = {
            firestore.collection(AppConstants.COL_BOOKINGS).document(bookingId)
                .update(updates)
                .addOnSuccessListener { onSuccess() }
                .addOnFailureListener {
                    saveToCache(previousBookings)
                    onError(it.localizedMessage ?: "فشل تحديث حالة الحجز")
                }
        },
        onServerRejected = { msg ->
            saveToCache(previousBookings)
            onError(msg)
        }
    )
}

internal fun BookingRepository.cancelBookingWithSecurityImpl(
    booking: BookingEntity,
    inputPinOrPassword: String,
    cancellationReason: String,
    cancelledBy: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    // 1. Check if locked out (after 3 failed attempts)
    if (BookingSecurityHelper.isBookingLocked(context, booking.id)) {
        val remainingSec = BookingSecurityHelper.getRemainingLockoutSeconds(context, booking.id)
        onError("تم قفل هذا الحجز مؤقتاً بسبب 3 محاولات خاطئة. يرجى المحاولة بعد ${remainingSec / 60} دقيقة و ${remainingSec % 60} ثانية.")
        return
    }

    // 2. Check 8-hour rule
    val canCancel = BookingUtils.canModifyOrCancelBooking(
        scheduledAtTimestamp = booking.scheduledAt,
        dateString = booking.date.ifBlank { booking.dateString },
        timeString = booking.time.ifBlank { booking.timeString }
    )
    if (!canCancel) {
        onError("عذراً، تنص سياسة الخدمة على عدم إمكانية تعديل أو إلغاء الحجز إذا تبقى أقل من 8 ساعات على الموعد المحدد.")
        return
    }

    // 3. Verify Password / PIN
    val expectedTarget = booking.effectivePinCode
    val isVerified = BookingSecurityHelper.verifyPassword(inputPinOrPassword, expectedTarget)

    if (!isVerified) {
        val attemptsLeft = BookingSecurityHelper.recordFailedAttempt(context, booking.id)
        if (attemptsLeft == 0) {
            onError("رمز التحقق غير صحيح. تم استنفاد 3 محاولات وقفل الحجز لمدة ثلاثين دقيقة لأسباب أمنية.")
        } else {
            onError("رمز التحقق غير صحيح. متبقي لديك $attemptsLeft محاولة فقط قبل القفل المؤقت.")
        }
        return
    }

    // Verification successful -> reset attempts and perform cancellation
    BookingSecurityHelper.resetAttempts(context, booking.id)

    val updates = mapOf(
        "status" to "CANCELLED",
        "cancellationReason" to cancellationReason,
        "cancelledAt" to System.currentTimeMillis(),
        "cancelledBy" to cancelledBy,
        "updatedAt" to System.currentTimeMillis()
    )

    val previousBookings = _cachedBookings.value
    // Optimistic local update
    val current = previousBookings.map {
        if (it.id == booking.id) it.copy(
            status = com.example.utils.BookingStatus.CANCELLED.code,
            cancellationReason = cancellationReason,
            cancelledAt = System.currentTimeMillis(),
            cancelledBy = cancelledBy,
            updatedAt = System.currentTimeMillis()
        ) else it
    }
    saveToCache(current)

    val dispatchCancelNotifications = {
        AnalyticsEventsHelper.logBookingCancelled(context, booking.id, cancellationReason)
        val notifTime = System.currentTimeMillis()

        val userTitle = when(cancelledBy) {
            "USER" -> "تم إلغاء حجزك بنجاح"
            "PROVIDER" -> "اعتذر الفني عن الحجز"
            else -> "تم إلغاء حجزك من قبل الإدارة"
        }
        val userMsg = when(cancelledBy) {
            "USER" -> "تم إلغاء طلب الحجز #${booking.bookingNumber} بناءً على طلبك. السبب: $cancellationReason"
            "PROVIDER" -> "قام الفني بإلغاء الحجز #${booking.bookingNumber}. السبب: $cancellationReason"
            else -> "قامت الإدارة بإلغاء الحجز #${booking.bookingNumber}. السبب: $cancellationReason"
        }

        val cleanUserPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(booking.effectiveCustomerPhone)
        if (cleanUserPhone.isNotBlank()) {
            val uDedup = "CANCEL_BOOKING_USER_${booking.id}"
            val uId = "notif_$uDedup"
            firestore.collection(AppConstants.COL_NOTIFICATIONS).document(uId).set(mapOf(
                "id" to uId,
                "dedupKey" to uDedup,
                "title" to userTitle,
                "message" to userMsg,
                "targetType" to "USER",
                "targetValue" to cleanUserPhone,
                "bookingId" to booking.id,
                "timestamp" to notifTime
            )).addOnFailureListener { e -> com.example.utils.SafeLog.warnHandled("BookingRepository", e) }
        }

        val providerTitle = when(cancelledBy) {
            "USER" -> "قام العميل بإلغاء الحجز"
            "PROVIDER" -> "تم إلغاء الحجز بنجاح"
            else -> "قامت الإدارة بإلغاء الحجز"
        }
        val providerMsg = when(cancelledBy) {
            "USER" -> "قام العميل بإلغاء الحجز #${booking.bookingNumber}. السبب: $cancellationReason"
            "PROVIDER" -> "تم إلغاء الحجز #${booking.bookingNumber} بناءً على طلبك. السبب: $cancellationReason"
            else -> "قامت الإدارة بإلغاء الحجز #${booking.bookingNumber}. السبب: $cancellationReason"
        }

        val pTarget = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(booking.providerPhone)
            .ifBlank { booking.providerId.trim() }
        if (pTarget.isNotBlank()) {
            val pDedup = "CANCEL_BOOKING_PROVIDER_${booking.id}"
            val pId = "notif_$pDedup"
            firestore.collection(AppConstants.COL_NOTIFICATIONS).document(pId).set(mapOf(
                "id" to pId,
                "dedupKey" to pDedup,
                "title" to providerTitle,
                "message" to providerMsg,
                "targetType" to "PROVIDER",
                "targetValue" to pTarget,
                "bookingId" to booking.id,
                "timestamp" to notifTime
            )).addOnFailureListener { e -> com.example.utils.SafeLog.warnHandled("BookingRepository", e) }
        }

        val aDedup = "CANCEL_BOOKING_ADMIN_${booking.id}"
        val aId = "notif_$aDedup"
        firestore.collection(AppConstants.COL_NOTIFICATIONS).document(aId).set(mapOf(
            "id" to aId,
            "dedupKey" to aDedup,
            "title" to "إشعار إداري: إلغاء حجز",
            "message" to "تم إلغاء الحجز #${booking.bookingNumber} من قبل $cancelledBy. السبب: $cancellationReason",
            "targetType" to "ADMIN_ONLY",
            "targetValue" to "ADMIN",
            "bookingId" to booking.id,
            "timestamp" to notifTime
        )).addOnFailureListener { e -> com.example.utils.SafeLog.warnHandled("BookingRepository", e) }
        onSuccess()
    }

    val releaseBookingSlot = {
        val slotIdToDelete = booking.slotId.ifBlank {
            val d = booking.date.ifBlank { booking.dateString }
            val t = booking.time.ifBlank { booking.timeString }
            if (booking.providerId.isNotBlank() && d.isNotBlank() && t.isNotBlank()) {
                BookingUtils.buildSlotId(booking.providerId, d, t)
            } else ""
        }
        if (slotIdToDelete.isNotBlank()) {
            firestore.collection("booking_slots").document(slotIdToDelete).delete()
                .addOnFailureListener { e -> com.example.utils.SafeLog.warnHandled("BookingMutations", e) }
        }
    }

    dispatchBookingActionToCloud(
        payload = mapOf(
            "action" to "CANCEL",
            "bookingId" to booking.id,
            "pin" to inputPinOrPassword,
            "reason" to cancellationReason,
            "cancelledBy" to cancelledBy
        ),
        onSuccess = {
            releaseBookingSlot()
            dispatchCancelNotifications()
        },
        onFallbackDirect = {
            firestore.collection(AppConstants.COL_BOOKINGS).document(booking.id)
                .update(updates)
                .addOnSuccessListener {
                    releaseBookingSlot()
                    dispatchCancelNotifications()
                }
                .addOnFailureListener {
                    saveToCache(previousBookings)
                    onError(it.localizedMessage ?: "فشل إلغاء الحجز")
                }
        },
        onServerRejected = { msg ->
            saveToCache(previousBookings)
            onError(msg)
        }
    )
}

internal fun BookingRepository.updateBookingDetailsImpl(
    updatedBooking: BookingEntity,
    inputPin: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    if (BookingSecurityHelper.isBookingLocked(context, updatedBooking.id)) {
        val remainingSec = BookingSecurityHelper.getRemainingLockoutSeconds(context, updatedBooking.id)
        onError("الحجز مقفل مؤقتاً. انتظر ${remainingSec / 60} دقيقة.")
        return
    }

    val existingBooking = _cachedBookings.value.find { it.id == updatedBooking.id } ?: updatedBooking
    val canModify = BookingUtils.canModifyOrCancelBooking(
        scheduledAtTimestamp = existingBooking.scheduledAt,
        dateString = existingBooking.date.ifBlank { existingBooking.dateString },
        timeString = existingBooking.time.ifBlank { existingBooking.timeString }
    )
    if (!canModify) {
        onError("لا يمكن تعديل الحجز عند بقاء أقل من 8 ساعات على الموعد.")
        return
    }

    val expectedTarget = existingBooking.effectivePinCode
    val isVerified = BookingSecurityHelper.verifyPassword(inputPin, expectedTarget)

    if (!isVerified) {
        val left = BookingSecurityHelper.recordFailedAttempt(context, updatedBooking.id)
        onError("رمز التحقق غير صحيح. متبقي $left محاولات.")
        return
    }

    BookingSecurityHelper.resetAttempts(context, updatedBooking.id)

    val newDate = updatedBooking.date.ifBlank { updatedBooking.dateString }
    val newTime = updatedBooking.time.ifBlank { updatedBooking.timeString }
    val recomputedScheduledAt = BookingUtils.parseScheduledTimestamp(newDate, newTime)
        .takeIf { it > 0L } ?: updatedBooking.scheduledAt
    val resolvedPinHash = when {
        updatedBooking.pinCode.isNotBlank() && BookingSecurityHelper.isSha256Hash(updatedBooking.pinCode) -> updatedBooking.pinCode
        existingBooking.pinCode.isNotBlank() && BookingSecurityHelper.isSha256Hash(existingBooking.pinCode) -> existingBooking.pinCode
        inputPin.isNotBlank() -> BookingSecurityHelper.hashPin(inputPin)
        else -> updatedBooking.pinCode
    }

    val itemToSave = updatedBooking.copy(
        scheduledAt = recomputedScheduledAt,
        pinCode = resolvedPinHash,
        updatedAt = System.currentTimeMillis()
    )
    val previousBookings = _cachedBookings.value
    val current = previousBookings.map { if (it.id == itemToSave.id) itemToSave else it }
    saveToCache(current)

    val oldDate = existingBooking.date.ifBlank { existingBooking.dateString }
    val oldTime = existingBooking.time.ifBlank { existingBooking.timeString }
    val oldSlotId = existingBooking.slotId.ifBlank {
        if (existingBooking.providerId.isNotBlank() && oldDate.isNotBlank() && oldTime.isNotBlank()) {
            BookingUtils.buildSlotId(existingBooking.providerId, oldDate, oldTime)
        } else ""
    }
    val authUid = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty() }.getOrDefault("")
    val newProviderId = itemToSave.providerId.ifBlank { existingBooking.providerId }
    val newSlotId = if (newProviderId.isNotBlank() && newDate.isNotBlank() && newTime.isNotBlank() && authUid.isNotBlank()) {
        BookingUtils.buildSlotId(newProviderId, newDate, newTime)
    } else ""
    val itemWithSlot = if (newSlotId.isNotBlank()) itemToSave.copy(slotId = newSlotId) else itemToSave
    val slotChanged = newSlotId.isNotBlank() && newSlotId != oldSlotId

    val swapSlotsIfNeeded = { onDone: () -> Unit ->
        if (!slotChanged) {
            onDone()
        } else {
            val newSlotRef = firestore.collection("booking_slots").document(newSlotId)
            val newSlotPayload = mapOf(
                "providerId" to newProviderId,
                "providerPhone" to itemWithSlot.providerPhone,
                "date" to newDate.trim(),
                "time" to newTime.trim(),
                "bookingId" to itemWithSlot.id,
                "createdBy" to authUid,
                "createdAt" to System.currentTimeMillis()
            )
            val oldSlotRef = if (oldSlotId.isNotBlank()) firestore.collection("booking_slots").document(oldSlotId) else null
            firestore.runTransaction { tx ->
                val newSnap = tx.get(newSlotRef)
                val oldSnap = oldSlotRef?.let { tx.get(it) }
                if (newSnap.exists() && newSnap.getString("bookingId") != itemWithSlot.id) {
                    throw IllegalStateException("عذراً، الموعد الجديد محجوز مسبقاً لدى هذا الفني.")
                }
                if (oldSlotRef != null && oldSnap?.exists() == true) {
                    tx.delete(oldSlotRef)
                }
                tx.set(newSlotRef, newSlotPayload)
                null
            }.addOnSuccessListener { onDone() }
                .addOnFailureListener { e ->
                    com.example.utils.SafeLog.warnHandled("BookingMutations", e)
                    onDone()
                }
        }
    }

    dispatchBookingActionToCloud(
        payload = mapOf(
            "action" to "RESCHEDULE",
            "bookingId" to itemWithSlot.id,
            "pin" to inputPin,
            "date" to newDate,
            "time" to newTime,
            "scheduledAt" to recomputedScheduledAt,
            "customerArea" to itemWithSlot.customerArea,
            "serviceDetails" to itemWithSlot.serviceDetails.ifBlank { itemWithSlot.serviceType }
        ),
        onSuccess = {
            // [إصلاح 10/10] تسجيل أي فشل في مزامنة الحقول بعد نجاح الخادم وتجنب الكتابة الكاملة
            val syncFields = mapOf(
                "date" to itemWithSlot.date,
                "time" to itemWithSlot.time,
                "dateString" to itemWithSlot.dateString,
                "timeString" to itemWithSlot.timeString,
                "scheduledAt" to itemWithSlot.scheduledAt,
                "customerArea" to itemWithSlot.customerArea,
                "serviceDetails" to itemWithSlot.serviceDetails,
                "pinCode" to itemWithSlot.pinCode,
                "slotId" to itemWithSlot.slotId,
                "updatedAt" to itemWithSlot.updatedAt
            )
            swapSlotsIfNeeded {
                firestore.collection(AppConstants.COL_BOOKINGS).document(itemWithSlot.id)
                    .update(syncFields)
                    .addOnSuccessListener { onSuccess() }
                    .addOnFailureListener { syncErr ->
                        com.example.utils.SafeLog.warnHandled("BookingMutations", syncErr)
                        onSuccess()
                    }
            }
        },
        onFallbackDirect = {
            // [إصلاح 10/10] تحديث الحقول المتغيرة فقط لمنع طمس الحقول المحمية أو المحدّثة من الخادم
            val directFields = mapOf(
                "date" to itemWithSlot.date,
                "time" to itemWithSlot.time,
                "dateString" to itemWithSlot.dateString,
                "timeString" to itemWithSlot.timeString,
                "scheduledAt" to itemWithSlot.scheduledAt,
                "customerArea" to itemWithSlot.customerArea,
                "serviceDetails" to itemWithSlot.serviceDetails,
                "pinCode" to itemWithSlot.pinCode,
                "slotId" to itemWithSlot.slotId,
                "updatedAt" to itemWithSlot.updatedAt
            )
            if (slotChanged) {
                val bookingRef = firestore.collection(AppConstants.COL_BOOKINGS).document(itemWithSlot.id)
                val newSlotRef = firestore.collection("booking_slots").document(newSlotId)
                val newSlotPayload = mapOf(
                    "providerId" to newProviderId,
                    "providerPhone" to itemWithSlot.providerPhone,
                    "date" to newDate.trim(),
                    "time" to newTime.trim(),
                    "bookingId" to itemWithSlot.id,
                    "createdBy" to authUid,
                    "createdAt" to System.currentTimeMillis()
                )
                val oldSlotRef = if (oldSlotId.isNotBlank()) firestore.collection("booking_slots").document(oldSlotId) else null
                firestore.runTransaction { tx ->
                    val newSnap = tx.get(newSlotRef)
                    val oldSnap = oldSlotRef?.let { tx.get(it) }
                    if (newSnap.exists() && newSnap.getString("bookingId") != itemWithSlot.id) {
                        throw IllegalStateException("عذراً، الموعد الجديد محجوز مسبقاً لدى هذا الفني.")
                    }
                    if (oldSlotRef != null && oldSnap?.exists() == true) {
                        tx.delete(oldSlotRef)
                    }
                    tx.set(newSlotRef, newSlotPayload)
                    tx.update(bookingRef, directFields)
                    null
                }.addOnSuccessListener {
                    saveToCache(previousBookings.map { if (it.id == itemWithSlot.id) itemWithSlot else it })
                    onSuccess()
                }.addOnFailureListener {
                    saveToCache(previousBookings)
                    onError(it.localizedMessage ?: "فشل تحديث البيانات")
                }
            } else {
                firestore.collection(AppConstants.COL_BOOKINGS).document(itemWithSlot.id)
                    .update(directFields)
                    .addOnSuccessListener { onSuccess() }
                    .addOnFailureListener {
                        saveToCache(previousBookings)
                        onError(it.localizedMessage ?: "فشل تحديث البيانات")
                    }
            }
        },
        onServerRejected = { msg ->
            saveToCache(previousBookings)
            onError(msg)
        }
    )
}

internal fun BookingRepository.deleteBookingImpl(bookingId: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
    val previousBookings = _cachedBookings.value
    val targetBooking = previousBookings.find { it.id == bookingId }
    val slotIdToDelete = targetBooking?.slotId?.takeIf { it.isNotBlank() } ?: targetBooking?.let {
        if (it.providerId.isNotBlank() && it.effectiveDate.isNotBlank() && it.effectiveTime.isNotBlank()) {
            com.example.utils.BookingUtils.buildSlotId(it.providerId, it.effectiveDate, it.effectiveTime)
        } else ""
    }.orEmpty()
    val current = previousBookings.filter { it.id != bookingId }
    saveToCache(current)

    firestore.collection(AppConstants.COL_BOOKINGS).document(bookingId)
        .delete()
        .addOnSuccessListener {
            if (slotIdToDelete.isNotBlank()) {
                firestore.collection("booking_slots").document(slotIdToDelete).get()
                    .addOnSuccessListener { slotSnap ->
                        if (slotSnap.exists()) {
                            slotSnap.reference.delete()
                        }
                    }
            }
            onSuccess()
        }
        .addOnFailureListener {
            saveToCache(previousBookings)
            onError(it.localizedMessage ?: "فشل حذف الحجز")
        }
}

internal suspend fun BookingRepository.lockBookingImpl(bookingId: String, lockDurationMs: Long): Result<Unit> {
    return try {
        val updateData = mapOf(
            "isLocked" to true,
            "lockedUntil" to System.currentTimeMillis() + lockDurationMs
        )
        firestore.collection(AppConstants.COL_BOOKINGS).document(bookingId).update(updateData).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }
}
