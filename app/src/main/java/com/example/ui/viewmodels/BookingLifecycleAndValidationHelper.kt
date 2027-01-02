package com.example.ui.viewmodels

import com.example.data.BookingEntity
import com.example.utils.BookingStateMachine
import com.google.android.gms.tasks.Tasks

internal fun BookingViewModel.updateBookingStatusImplHelper(
    bookingId: String,
    newStatus: String,
    rejectionReason: String = ""
) {
    db.collection("bookings").document(bookingId).get().addOnSuccessListener { snapshot ->
        val b = snapshot.toObject(BookingEntity::class.java)
        if (b == null) {
            triggerNotificationCallback?.invoke("❌ تعذر العثور على الحجز المطلوب")
            return@addOnSuccessListener
        }
        if (!BookingStateMachine.canTransition(b.status, newStatus)) {
            triggerNotificationCallback?.invoke("⚠️ لا يمكن نقل حالة الحجز من (${BookingStateMachine.getStatusLabel(b.status)}) إلى (${BookingStateMachine.getStatusLabel(newStatus)})")
            return@addOnSuccessListener
        }

        val now = System.currentTimeMillis()
        val updated = b.copy(status = newStatus, rejectionReason = rejectionReason, updatedAt = now)
        db.collection("bookings").document(bookingId).set(updated)
            .addOnSuccessListener {
                _bookings.value = _bookings.value.map { if (it.id == bookingId) updated else it }

                if (newStatus.equals("REJECTED", ignoreCase = true) || newStatus.equals("CANCELLED", ignoreCase = true)) {
                    val slotIdToDelete = b.slotId.ifBlank {
                        val d = b.effectiveDate
                        val t = b.effectiveTime
                        if (b.providerId.isNotBlank() && d.isNotBlank() && t.isNotBlank()) {
                            com.example.utils.BookingUtils.buildSlotId(b.providerId, d, t)
                        } else ""
                    }
                    if (slotIdToDelete.isNotBlank()) {
                        db.collection("booking_slots").document(slotIdToDelete).delete()
                            .addOnFailureListener { e -> com.example.utils.SafeLog.warnHandled("BookingLifecycle", e) }
                    }
                }

                if (newStatus == "APPROVED" || newStatus == "ACCEPTED" || newStatus == "IN_PROGRESS") {
                    val otherId = b.providerId.ifEmpty { b.providerPhone.ifEmpty { "ADMIN" } }
                    val otherName = b.providerName.ifEmpty { "مقدم الخدمة" }
                    val otherPhone = b.providerPhone
                    onOpenOrCreateChatChannel?.invoke(
                        otherId,
                        "BOOKING",
                        otherName,
                        otherPhone,
                        b.category,
                        bookingId,
                        "BOOKING"
                    ) { createdCh ->
                        if (createdCh != null && createdCh.id.isNotEmpty()) {
                            db.collection("bookings").document(bookingId).update("relatedChatChannelId", createdCh.id)
                        }
                    }
                }

                val arabicStatusMsg = when (newStatus) {
                    "APPROVED", "ACCEPTED", "IN_PROGRESS" -> "قبول وتأكيد حجزك بنجاح وسيتواصل معك مزود الخدمة قريباً"
                    "PENDING", "UNDER_REVIEW" -> "وضع حجزك قيد المراجعة والتدقيق الإداري"
                    "REJECTED" -> "رفض وإلغاء حجزك" + (if (rejectionReason.isNotBlank()) " لسبب: $rejectionReason" else "")
                    "COMPLETED" -> "إكمال وإنجاز الخدمة بنجاح وتقييم العمل"
                    else -> "تعديل حالة طلب حجزك إلى: $newStatus"
                }

                onAddNotification?.invoke(
                    "📅 تحديث حالة الحجز (رقم ${b.bookingCode.ifBlank { b.bookingNumber.ifBlank { b.id } }})",
                    "عزيزي العميل، تم $arabicStatusMsg للخدمة المقدمة من ${b.providerName}.",
                    "USER",
                    b.customerPhone.ifBlank { b.clientPhone },
                    bookingId,
                    "",
                    ""
                )

                val provTarget = b.providerPhone.ifBlank {
                    val provObj = getProviders?.invoke()?.find { it.id == b.providerId || it.name.trim() == b.providerName.trim() }
                    provObj?.phone?.trim()?.ifBlank { b.providerId } ?: b.providerId
                }
                if (provTarget.isNotBlank()) {
                    onAddNotification?.invoke(
                        "📅 تحديث حالة الحجز (رقم ${b.bookingCode.ifBlank { b.bookingNumber.ifBlank { b.id } }})",
                        "تم تغيير حالة الحجز للعميل ${b.customerName} إلى: $arabicStatusMsg",
                        "PROVIDER",
                        provTarget,
                        bookingId,
                        "",
                        ""
                    )
                }

                onAddNotification?.invoke(
                    "📢 تحديث حالة حجز",
                    "تم تحديث حالة الحجز رقم ${b.bookingCode.ifBlank { b.bookingNumber.ifBlank { b.id } }} إلى $arabicStatusMsg للعميل ${b.customerName} ولدى ${b.providerName}.",
                    "ADMIN_ONLY",
                    "",
                    bookingId,
                    "",
                    ""
                )

                val toastMsg = when (newStatus) {
                    "APPROVED", "ACCEPTED", "IN_PROGRESS" -> "⚡ تم قبول وتأكيد الحجز بنجاح"
                    "PENDING", "UNDER_REVIEW" -> "⏳ تم وضع الحجز قيد المراجعة"
                    "REJECTED" -> "❌ تم رفض الحجز وإلغائه"
                    "COMPLETED" -> "🎉 تم إكمال الخدمة بنجاح وتوثيق الإنجاز"
                    else -> "تم تحديث حالة الحجز بنجاح"
                }
                triggerNotificationCallback?.invoke(toastMsg)
            }
            .addOnFailureListener {
                triggerNotificationCallback?.invoke("❌ تعذر تحديث حالة الحجز على السحابة، يرجى المحاولة لاحقاً")
            }
    }.addOnFailureListener {
        triggerNotificationCallback?.invoke("❌ تعذر الاتصال بالخادم لتحديث الحجز")
    }
}

internal fun BookingViewModel.deleteBookingImplHelper(bookingId: String) {
    val b = _bookings.value.find { it.id == bookingId }
    val status = b?.status?.uppercase() ?: ""
    if (b != null && status != "COMPLETED" && status != "CANCELLED" && status != "REJECTED") {
        triggerNotificationCallback?.invoke("⚠️ لا يمكن حذف الحجز إلا إذا كان مكتملاً أو ملغياً")
        return
    }

    val currentPhone = getCurrentUserPhone?.invoke().orEmpty().trim()
    val normCurrentPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(currentPhone)
    val normCustPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(b?.effectiveCustomerPhone.orEmpty())
    val isKnownStaff = com.example.utils.AdminSecurityManager.hasSupervisorPermission(appState._adminRole.value)
    val isOwnerOrStaff = isKnownStaff || (normCurrentPhone.isNotBlank() && normCurrentPhone == normCustPhone)
    if (b != null && !isOwnerOrStaff) {
        triggerNotificationCallback?.invoke("⛔ غير مصرح: لا تملك صلاحية حذف هذا الحجز")
        return
    }

    val slotIdToDelete = b?.slotId?.takeIf { it.isNotBlank() } ?: b?.let {
        if (it.providerId.isNotBlank() && it.effectiveDate.isNotBlank() && it.effectiveTime.isNotBlank()) {
            com.example.utils.BookingUtils.buildSlotId(it.providerId, it.effectiveDate, it.effectiveTime)
        } else ""
    }.orEmpty()

    db.collection("bookings").document(bookingId).delete()
        .addOnSuccessListener {
            if (slotIdToDelete.isNotBlank()) {
                db.collection("booking_slots").document(slotIdToDelete).get()
                    .addOnSuccessListener { slotSnap ->
                        if (slotSnap.exists()) {
                            slotSnap.reference.delete()
                        }
                    }
            }
            _bookings.value = _bookings.value.filter { it.id != bookingId }
            bookingRepository.deleteBooking(bookingId, {}, {})
            triggerNotificationCallback?.invoke("🗑️ تم حذف الحجز من السجلات")

            val bkCode = b?.bookingCode?.ifBlank { b.bookingNumber.ifBlank { bookingId } } ?: bookingId
            val custName = b?.effectiveCustomerName ?: "عميل"
            onAddNotification?.invoke(
                "🗑️ إشعار إداري: حذف حجز",
                "نوع العملية: (حذف) | رقم الحجز: $bkCode | اسم العميل: $custName",
                "ADMIN_ONLY",
                "",
                bookingId,
                "",
                ""
            )
        }
        .addOnFailureListener { e ->
            val isPerm = e.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true
            triggerNotificationCallback?.invoke(
                if (isPerm) "⚠️ الحذف النهائي للسجلات متاح للإدارة فقط؛ يمكنك إلغاء الحجز بدلاً من ذلك"
                else "❌ تعذر حذف الحجز: ${e.localizedMessage ?: "خطأ في الاتصال"}"
            )
        }
}

internal fun BookingViewModel.deleteAllBookingsImplHelper(customerPhone: String) {
    val cleanInput = customerPhone.trim()
    val normalizedTarget = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(cleanInput)
        .ifBlank { cleanInput }
    if (normalizedTarget.isBlank()) {
        triggerNotificationCallback?.invoke("⚠️ تعذر تحديد رقم الهاتف لحذف الحجوزات.")
        return
    }

    val currentCustPhone = getCurrentUserPhone?.invoke()?.trim().orEmpty()
    val currentNormPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(currentCustPhone).ifBlank { currentCustPhone }
    val isKnownStaff = com.example.utils.AdminSecurityManager.hasSupervisorPermission(appState._adminRole.value)
    if (!isKnownStaff && (currentNormPhone.isBlank() || currentNormPhone != normalizedTarget)) {
        triggerNotificationCallback?.invoke("⛔ غير مصرح: لا يمكن حذف حجوزات لا تخص رقمك المفعل")
        return
    }

    val matchingLocalIds = _bookings.value.filter { b ->
        val bCustNorm = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(b.customerPhone)
        val bClientNorm = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(b.clientPhone)
        b.customerPhone == cleanInput ||
            b.clientPhone == cleanInput ||
            bCustNorm == normalizedTarget ||
            bClientNorm == normalizedTarget
    }.map { it.id }.toSet()

    val previousBookings = _bookings.value

    val queries = buildList {
        add(db.collection("bookings").whereEqualTo("customerPhone", normalizedTarget).limit(450).get())
        if (cleanInput.isNotBlank() && cleanInput != normalizedTarget) {
            add(db.collection("bookings").whereEqualTo("customerPhone", cleanInput).limit(450).get())
        }
    }

    Tasks.whenAllComplete(queries)
        .addOnSuccessListener { queryTasks ->
            val docsMap = linkedMapOf<String, com.google.firebase.firestore.DocumentReference>()
            queryTasks.forEach { task ->
                if (task.isSuccessful) {
                    val snap = task.result as? com.google.firebase.firestore.QuerySnapshot
                    snap?.documents?.forEach { doc -> docsMap[doc.id] = doc.reference }
                }
            }
            if (docsMap.isEmpty()) {
                triggerNotificationCallback?.invoke("🗑️ لا توجد حجوزات لحذفها.")
                return@addOnSuccessListener
            }
            val commitTasks = docsMap.values.toList().chunked(450).map { chunk ->
                val batch = db.batch()
                chunk.forEach { ref -> batch.delete(ref) }
                batch.commit()
            }
            Tasks.whenAllComplete(commitTasks)
                .addOnSuccessListener { batchTasks ->
                    val failed = batchTasks.any { !it.isSuccessful }
                    if (failed) {
                        triggerNotificationCallback?.invoke("⚠️ تم حذف بعض الحجوزات فقط، يرجى المحاولة مرة أخرى.")
                    } else {
                        _bookings.value = previousBookings.filterNot { it.id in matchingLocalIds || it.id in docsMap.keys }
                        bookingRepository.removeBookingsFromLocalCache(matchingLocalIds + docsMap.keys)
                        triggerNotificationCallback?.invoke("🗑️ تم تصفية وحذف سجل جميع الحجوزات بنجاح.")
                    }
                }
                .addOnFailureListener { e ->
                    triggerNotificationCallback?.invoke("❌ تعذر حذف الحجوزات: ${e.localizedMessage ?: "خطأ في الاتصال"}")
                }
        }
        .addOnFailureListener { e ->
            triggerNotificationCallback?.invoke("❌ تعذر الاتصال بالخادم لحذف الحجوزات: ${e.localizedMessage ?: "خطأ في الشبكة"}")
        }
}

internal fun BookingViewModel.updateBookingImplHelper(booking: BookingEntity) {
    val now = System.currentTimeMillis()
    val effectiveDate = booking.date.ifBlank { booking.dateString }
    val effectiveTime = booking.time.ifBlank { booking.timeString }
    val recomputedScheduledAt = com.example.utils.BookingUtils.parseScheduledTimestamp(effectiveDate, effectiveTime)
        .takeIf { it > 0L } ?: booking.scheduledAt
    val updatedBooking = booking.copy(
        scheduledAt = recomputedScheduledAt,
        updatedAt = now
    )

    val previousBookings = _bookings.value
    _bookings.value = previousBookings.map { if (it.id == updatedBooking.id) updatedBooking else it }
    bookingRepository.upsertBookingInLocalCache(updatedBooking)

    db.collection("bookings").document(updatedBooking.id).set(updatedBooking)
        .addOnSuccessListener {
            triggerNotificationCallback?.invoke("💾 تم تحديث بيانات الحجز بنجاح")
            val bkCode = updatedBooking.bookingCode.ifBlank { updatedBooking.bookingNumber.ifBlank { updatedBooking.id } }
            val custName = updatedBooking.effectiveCustomerName
            onAddNotification?.invoke(
                "✏️ إشعار إداري: تعديل حجز",
                "نوع العملية: (تعديل) | رقم الحجز: $bkCode | اسم العميل: $custName",
                "ADMIN_ONLY",
                "ADMIN",
                updatedBooking.id,
                "",
                ""
            )
        }
        .addOnFailureListener { e ->
            _bookings.value = previousBookings
            triggerNotificationCallback?.invoke("❌ تعذر تحديث الحجز على السحابة: ${e.localizedMessage ?: "خطأ في الشبكة"}")
        }
}

internal fun BookingViewModel.attemptCancelBookingImplHelper(
    bookingId: String,
    input: String,
    reason: String = "ملغي بطلب العميل",
    cancelledByParam: String = "USER",
    onResult: (Boolean, String) -> Unit
) {
    val b = _bookings.value.find { it.id == bookingId }
    if (b == null) {
        onResult(false, "❌ الحجز غير موجود")
        return
    }

    bookingRepository.cancelBookingWithSecurity(
        booking = b,
        inputPinOrPassword = input,
        cancellationReason = reason,
        cancelledBy = cancelledByParam,
        onSuccess = {
            onResult(true, "✅ تم إلغاء الحجز بنجاح")
            triggerNotificationCallback?.invoke("✅ تم إلغاء الحجز بنجاح")
        },
        onError = { msg ->
            onResult(false, msg)
        }
    )
}

internal fun BookingViewModel.editBookingByUserHelper(
    bookingId: String,
    newDate: String,
    newTime: String,
    newServiceType: String,
    providerId: String = "",
    providerName: String = ""
) {
    val targetProviderId = providerId.ifEmpty {
        _bookings.value.find { it.id == bookingId }?.providerId ?: ""
    }
    val isTimeSlotTaken = _bookings.value.any {
        it.id != bookingId &&
            it.providerId == targetProviderId &&
            it.effectiveDate.trim() == newDate.trim() &&
            it.effectiveTime.trim() == newTime.trim() &&
            (it.status == "PENDING" || it.status == "APPROVED" || it.status == "ACCEPTED" || it.status == "IN_PROGRESS")
    }
    if (isTimeSlotTaken) {
        triggerToast("❌ عذراً! هذا الوقت (${newTime}) وتاريخ (${newDate}) محجوز بالفعل لدى مقدم الخدمة. يرجى اختيار موعد آخر.")
        return
    }

    val existing = _bookings.value.find { it.id == bookingId }
    val oldDate = existing?.effectiveDate.orEmpty()
    val oldTime = existing?.effectiveTime.orEmpty()
    val oldProviderId = existing?.providerId.orEmpty()
    val oldSlotId = existing?.slotId?.ifBlank {
        if (oldProviderId.isNotBlank() && oldDate.isNotBlank() && oldTime.isNotBlank()) {
            com.example.utils.BookingUtils.buildSlotId(oldProviderId, oldDate, oldTime)
        } else ""
    }.orEmpty()
    val authUid = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty() }.getOrDefault("")
    val newSlotId = if (targetProviderId.isNotBlank() && newDate.isNotBlank() && newTime.isNotBlank() && authUid.isNotBlank()) {
        com.example.utils.BookingUtils.buildSlotId(targetProviderId, newDate, newTime)
    } else ""
    val slotChanged = newSlotId.isNotBlank() && newSlotId != oldSlotId

    val now = System.currentTimeMillis()
    val recomputedScheduledAt = com.example.utils.BookingUtils.parseScheduledTimestamp(newDate, newTime)
    val updates = mutableMapOf<String, Any>(
        "date" to newDate,
        "time" to newTime,
        "dateString" to newDate,
        "timeString" to newTime,
        "serviceType" to newServiceType,
        "updatedAt" to now
    )
    if (newSlotId.isNotBlank()) {
        updates["slotId"] = newSlotId
    }
    if (recomputedScheduledAt > 0L) {
        updates["scheduledAt"] = recomputedScheduledAt
    }
    if (providerId.isNotEmpty()) {
        updates["providerId"] = providerId
    }
    if (providerName.isNotEmpty()) {
        updates["providerName"] = providerName
    }

    val bookingRef = db.collection("bookings").document(bookingId)
    val saveTask = if (slotChanged) {
        val newSlotRef = db.collection("booking_slots").document(newSlotId)
        val provPhone = existing?.providerPhone.orEmpty()
        val newSlotPayload = mapOf(
            "providerId" to targetProviderId,
            "providerPhone" to provPhone,
            "date" to newDate.trim(),
            "time" to newTime.trim(),
            "bookingId" to bookingId,
            "createdBy" to authUid,
            "createdAt" to now
        )
        val oldSlotRef = if (oldSlotId.isNotBlank()) db.collection("booking_slots").document(oldSlotId) else null
        db.runTransaction { tx ->
            val newSnap = tx.get(newSlotRef)
            val oldSnap = oldSlotRef?.let { tx.get(it) }
            if (newSnap.exists() && newSnap.getString("bookingId") != bookingId) {
                throw IllegalStateException("عذراً! هذا الوقت (${newTime}) وتاريخ (${newDate}) محجوز بالفعل لدى مقدم الخدمة.")
            }
            if (oldSlotRef != null && oldSnap?.exists() == true) {
                tx.delete(oldSlotRef)
            }
            tx.set(newSlotRef, newSlotPayload)
            tx.update(bookingRef, updates)
            null
        }
    } else {
        bookingRef.update(updates)
    }

    saveTask
        .addOnSuccessListener {
            _bookings.value = _bookings.value.map { current ->
                if (current.id == bookingId) {
                    val updated = current.copy(
                        date = newDate,
                        time = newTime,
                        dateString = newDate,
                        timeString = newTime,
                        serviceType = newServiceType,
                        providerId = if (providerId.isNotEmpty()) providerId else current.providerId,
                        providerName = if (providerName.isNotEmpty()) providerName else current.providerName,
                        scheduledAt = if (recomputedScheduledAt > 0L) recomputedScheduledAt else current.scheduledAt,
                        slotId = newSlotId.ifBlank { current.slotId },
                        updatedAt = now
                    )
                    bookingRepository.upsertBookingInLocalCache(updated)
                    updated
                } else {
                    current
                }
            }
            triggerToast("✅ تم تعديل الحجز بنجاح!")
        }
        .addOnFailureListener { e ->
            triggerToast("❌ تعذر تعديل الحجز: ${e.localizedMessage ?: "خطأ في الاتصال"}")
        }
}
