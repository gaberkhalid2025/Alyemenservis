package com.example.ui.viewmodels

import android.os.Bundle
import com.example.MyApplication
import com.example.data.BookingEntity
import androidx.lifecycle.viewModelScope
import java.security.SecureRandom
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID

private fun buildBookingSlotId(providerId: String, date: String, time: String): String =
    com.example.utils.BookingUtils.buildSlotId(providerId, date, time)

internal fun BookingViewModel.createBookingHelper(
    booking: BookingEntity,
    onResult: (Boolean) -> Unit = {}
) {
    if (booking.isRecurring && booking.recurrenceRule != "NONE") {
        createRecurringBookingsHelper(booking, onResult)
        return
    }
    val bId = booking.id.ifEmpty { UUID.randomUUID().toString() }
    val secureRandom = SecureRandom()
    val bNum = booking.bookingNumber.ifEmpty { "YEM-${10000 + secureRandom.nextInt(90000)}" }
    val bPass = "${1000 + secureRandom.nextInt(9000)}"
    val rawPin = booking.pinCode.trim().ifBlank { bPass }
    val hasPreHashedPin = com.example.security.BookingSecurityHelper.isSha256Hash(booking.pinCode)
    val effectiveDate = booking.date.ifBlank { booking.dateString }
    val effectiveTime = booking.time.ifBlank { booking.timeString }
    val computedScheduledAt = if (booking.scheduledAt > 0L) {
        booking.scheduledAt
    } else {
        com.example.utils.BookingUtils.parseScheduledTimestamp(effectiveDate, effectiveTime)
    }
    val finalHashedPin = if (hasPreHashedPin) booking.pinCode.trim() else com.example.security.BookingSecurityHelper.hashPin(rawPin)
    val authUid = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty() }.getOrDefault("")
    val isStoreCartOrder = booking.category.equals("STORE", ignoreCase = true) || effectiveDate.isBlank() || effectiveTime.isBlank()
    val useSlotLock = !isStoreCartOrder && booking.providerId.isNotBlank() && effectiveDate.isNotBlank() && effectiveTime.isNotBlank() && authUid.isNotBlank()
    val computedSlotId = if (useSlotLock) buildBookingSlotId(booking.providerId, effectiveDate, effectiveTime) else ""
    val finalized = booking.copy(
        id = bId,
        bookingNumber = bNum,
        pinCode = finalHashedPin,
        scheduledAt = computedScheduledAt,
        createdAt = if (booking.createdAt == 0L) System.currentTimeMillis() else booking.createdAt,
        updatedAt = System.currentTimeMillis(),
        slotId = computedSlotId
    )
    val provPhoneForSlot = finalized.providerPhone.ifEmpty {
        getProviders?.invoke()?.find { it.id == finalized.providerId || it.name.trim() == finalized.providerName.trim() }?.phone?.trim().orEmpty()
    }
    safeBookingFirestoreCall(
        operation = { onSuccess, onFailure ->
            val bookingRef = db.collection("bookings").document(bId)
            val saveTask = if (useSlotLock) {
                val slotRef = db.collection("booking_slots").document(computedSlotId)
                val slotPayload = mapOf(
                    "providerId" to finalized.providerId,
                    "providerPhone" to provPhoneForSlot,
                    "date" to effectiveDate.trim(),
                    "time" to effectiveTime.trim(),
                    "bookingId" to bId,
                    "createdBy" to authUid,
                    "createdAt" to System.currentTimeMillis()
                )
                db.runTransaction { tx ->
                    val slotSnap = tx.get(slotRef)
                    if (slotSnap.exists()) {
                        throw IllegalStateException("عذراً، هذا الموعد محجوز مسبقاً لدى هذا الفني. يرجى اختيار وقت آخر!")
                    }
                    tx.set(slotRef, slotPayload)
                    tx.set(bookingRef, finalized)
                    null
                }
            } else {
                bookingRef.set(finalized)
            }
            saveTask
                .addOnSuccessListener {
                    _bookings.value = _bookings.value.filterNot { it.id == finalized.id } + finalized
                    val custPhone = finalized.customerPhone.ifEmpty { finalized.clientPhone }
                    val custName = finalized.customerName.ifEmpty { finalized.clientName.ifEmpty { "العميل" } }
                    val provPhone = finalized.providerPhone.ifEmpty {
                        getProviders?.invoke()?.find { it.id == finalized.providerId || it.name.trim() == finalized.providerName.trim() }?.phone?.trim() ?: finalized.providerId
                    }

                    onAddNotification?.invoke(
                        "📅 حجز جديد رقم $bNum",
                        "تم تسجيل طلب حجز موعد لدى ${finalized.providerName} بنجاح. رقم الحجز: $bNum.",
                        "USER",
                        custPhone,
                        finalized.id,
                        "",
                        ""
                    )

                    if (provPhone.isNotBlank()) {
                        onAddNotification?.invoke(
                            "⚡ حجز جديد وارد رقم $bNum",
                            "العميل $custName ($custPhone) قام بحجز خدمة (${finalized.serviceType}) لديك.",
                            "PROVIDER",
                            provPhone,
                            finalized.id,
                            "",
                            ""
                        )
                    }

                    onAddNotification?.invoke(
                        "📢 حجز جديد مسجل في النظام",
                        "نوع العملية: (إنشاء حجز) | رقم الحجز: $bNum | العميل: $custName ($custPhone) لدى: ${finalized.providerName}",
                        "ADMIN_ONLY",
                        "ADMIN",
                        finalized.id,
                        "",
                        ""
                    )
                    if (provPhone.isNotBlank()) {
                        com.example.utils.TrustedBackendClient.sendPushNotificationAsync(
                            targetUserId = "",
                            targetPhone = provPhone,
                            title = "⚡ حجز جديد وارد #$bNum",
                            body = "العميل $custName حجز خدمة (${finalized.serviceType}) لديك.",
                            contextType = "BOOKING",
                            contextId = finalized.id,
                            data = mapOf("type" to "BOOKING", "bookingId" to finalized.id, "targetScreen" to "ORDERS_VIEW"),
                            scope = viewModelScope
                        )
                    }
                    onSuccess()
                    onResult(true)
                }
                .addOnFailureListener { e ->
                    onFailure(e)
                    onResult(false)
                }
        },
        onSuccess = {
            if (hasPreHashedPin) {
                triggerToast("✅ تم إنشاء الحجز بنجاح")
            } else {
                triggerToast("✅ تم الحجز #$bNum | احتفظ برمز PIN: $bPass")
            }
        },
        onError = { triggerToast("⚠️ تعذر حفظ الحجز على السحابة، يرجى التحقق من الاتصال") },
        errorMessage = "فشل إنشاء الحجز"
    )
}

internal fun BookingViewModel.addBookingImplHelper(
    name: String,
    phone: String,
    area: String,
    serviceType: String,
    providerId: String,
    providerName: String,
    dateString: String = "2026-06-20",
    timeString: String = "12:00 م",
    couponCode: String = "",
    pinCode: String = "",
    customBookingId: String = "",
    customPassword: String = ""
) {
    val cleanPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(phone)
    val cleanName = name.trim()

    val isValidYemeniPhone = cleanPhone.length == 9 && (
        cleanPhone.startsWith("77") ||
            cleanPhone.startsWith("73") ||
            cleanPhone.startsWith("71") ||
            cleanPhone.startsWith("70") ||
            cleanPhone.startsWith("78")
        )
    if (!isValidYemeniPhone) {
        triggerNotificationCallback?.invoke("❌ الهوية غير مسجلة: رقم الهاتف يجب أن يكون يمنياً صحيحاً ومكوناً من 9 أرقام يبدأ بـ 77 أو 78 أو 73 أو 71 أو 70!")
        return
    }

    val isTimeSlotTaken = _bookings.value.any {
        it.providerId == providerId &&
            it.effectiveDate.trim() == dateString.trim() &&
            it.effectiveTime.trim() == timeString.trim() &&
            (it.status == "PENDING" || it.status == "APPROVED" || it.status == "ACCEPTED" || it.status == "IN_PROGRESS")
    }
    if (isTimeSlotTaken) {
        triggerNotificationCallback?.invoke("⚠️ عذراً، هذا الموعد ($dateString في $timeString) محجوز مسبقاً لدى هذا الفني. يرجى اختيار وقت آخر!")
        return
    }

    val matchedCoupon = if (couponCode.isNotBlank()) {
        val couponsList = getCoupons?.invoke() ?: emptyList()
        val now = System.currentTimeMillis()
        val found = couponsList.find {
            it.code.trim().uppercase() == couponCode.trim().uppercase() &&
                it.status.equals("ACTIVE", ignoreCase = true)
        }
        when {
            found == null -> {
                triggerNotificationCallback?.invoke("⚠️ الكوبون غير صحيح أو غير مفعل")
                null
            }
            found.isValidCoupon(now) -> found
            found.maxUsageCount > 0 && found.usedCount >= found.maxUsageCount -> {
                triggerNotificationCallback?.invoke("⚠️ تم استنفاد الحد الأقصى لاستخدام هذا الكوبون")
                null
            }
            else -> {
                triggerNotificationCallback?.invoke("⚠️ الكوبون المستخدم منتهي الصلاحية")
                null
            }
        }
    } else null

    val discountPercent = matchedCoupon?.discountPercentage?.toDouble() ?: 0.0
    val providersList = getProviders?.invoke() ?: emptyList()
    val prov = providersList.find { it.id == providerId || (providerId.isBlank() && it.name.trim() == providerName.trim()) }
    val basePrice = prov?.previewPrice ?: 0.0
    val finalPrice = if (discountPercent > 0.0) {
        basePrice * (1.0 - (discountPercent / 100.0))
    } else {
        basePrice
    }

    val effectiveProviderPhone = prov?.phone?.trim()?.ifBlank {
        providersList.find { it.name.trim() == providerName.trim() }?.phone?.trim() ?: ""
    } ?: ""

    val secureRandom = SecureRandom()
    val finalBookingId = if (customBookingId.isNotBlank()) customBookingId else UUID.randomUUID().toString()
    val finalBookingNumber = "B-${100000 + secureRandom.nextInt(900000)}"
    val generatedPass = if (customPassword.isNotBlank()) customPassword.trim() else "${1000 + secureRandom.nextInt(9000)}"
    val rawEffectivePin = pinCode.trim().ifBlank { generatedPass }
    val isAlreadyHashed = com.example.security.BookingSecurityHelper.isSha256Hash(rawEffectivePin)
    val finalHashedPin = if (isAlreadyHashed) rawEffectivePin else com.example.security.BookingSecurityHelper.hashPin(rawEffectivePin)

    val authUidForSlot = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty() }.getOrDefault("")
    val computedSlotId = if (providerId.isNotBlank() && dateString.isNotBlank() && timeString.isNotBlank() && authUidForSlot.isNotBlank()) {
        buildBookingSlotId(providerId, dateString, timeString)
    } else ""

    val computedScheduledAt = com.example.utils.BookingUtils.parseScheduledTimestamp(dateString, timeString)
    val newBooking = BookingEntity(
        id = finalBookingId,
        customerName = cleanName,
        customerPhone = cleanPhone,
        customerArea = area,
        serviceType = serviceType,
        providerId = providerId,
        providerName = providerName,
        providerPhone = effectiveProviderPhone,
        date = dateString,
        time = timeString,
        dateString = dateString,
        timeString = timeString,
        scheduledAt = computedScheduledAt,
        status = "PENDING",
        bookingNumber = finalBookingNumber,
        pinCode = finalHashedPin,
        totalAmount = finalPrice,
        createdAt = System.currentTimeMillis(),
        updatedAt = System.currentTimeMillis(),
        slotId = computedSlotId
    )

    val onBookingSaved = {
        _bookings.value = _bookings.value.filterNot { it.id == newBooking.id } + newBooking

        try {
            val bundle = Bundle().apply {
                putString("service_type", serviceType)
                putString("provider_name", providerName)
                putDouble("price", finalPrice)
                putString("booking_number", finalBookingNumber)
            }
            MyApplication.logFirebaseEvent("submit_booking", bundle)
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn("BookingCreationHelper", "Analytics event warning: ${e.message}")
        }

        if (getCurrentUserPhone?.invoke()?.isEmpty() == true) {
            setCurrentUserPhone?.invoke(cleanPhone)
            setCurrentUserName?.invoke(cleanName)
            setCurrentUserResidence?.invoke(area)
        }

        val bookingRouting = appState._settings.value.bookingRouting
        val sendUserNotif = bookingRouting == "BOTH" || bookingRouting == "PROVIDER" || bookingRouting == "USER" || bookingRouting.isBlank()
        val sendProviderNotif = bookingRouting == "BOTH" || bookingRouting == "PROVIDER" || bookingRouting.isBlank()
        val sendAdminNotif = bookingRouting == "BOTH" || bookingRouting == "ADMIN" || bookingRouting.isBlank()

        if (sendUserNotif) {
            onAddNotification?.invoke(
                "📅 تم تسجيل طلب حجزك رقم $finalBookingNumber",
                "مرحباً بك $cleanName، تم استقبال طلب الحجز لدى $providerName بنجاح برقم #$finalBookingNumber.",
                "USER",
                cleanPhone,
                finalBookingId,
                "",
                ""
            )
        }

        if (sendProviderNotif) {
            val formattedPrice = NumberFormat.getNumberInstance(Locale.US).format(finalPrice)
            val technicianTarget = effectiveProviderPhone.ifBlank { providerId.ifBlank { "PROVIDER" } }
            onAddNotification?.invoke(
                "⚡ حجز عاجل جديد رقم $finalBookingNumber",
                "العميل $cleanName ($cleanPhone) من ($area) حجز خدمة ($serviceType) لدى $providerName بموعد $dateString $timeString. سعر الخدمة: $formattedPrice ريال يمني.",
                "PROVIDER",
                technicianTarget,
                finalBookingId,
                "",
                ""
            )
            if (effectiveProviderPhone.isNotBlank()) {
                com.example.utils.TrustedBackendClient.sendPushNotificationAsync(
                    targetUserId = "",
                    targetPhone = effectiveProviderPhone,
                    title = "⚡ حجز جديد رقم $finalBookingNumber",
                    body = "العميل $cleanName حجز ($serviceType) بموعد $dateString $timeString.",
                    contextType = "BOOKING",
                    contextId = finalBookingId,
                    data = mapOf("type" to "BOOKING", "bookingId" to finalBookingId, "targetScreen" to "ORDERS_VIEW"),
                    scope = viewModelScope
                )
            }
        }

        if (sendAdminNotif) {
            onAddNotification?.invoke(
                "📢 حجز جديد مسجل في النظام",
                "العميل $cleanName حجز لدى $providerName في مدينة $area. رقم الحجز: $finalBookingNumber.",
                "ADMIN_ONLY",
                "ADMIN",
                finalBookingId,
                "",
                ""
            )
        }

        if (matchedCoupon != null) {
            triggerNotificationCallback?.invoke("🎫 تم تطبيق كوبون الخصم (${matchedCoupon.discountPercentage}%) وحفظ الحجز #$finalBookingNumber | رمز الإلغاء: $generatedPass")
        } else {
            triggerNotificationCallback?.invoke("✅ تم إنشاء الحجز #$finalBookingNumber | احتفظ برمز الإلغاء: $generatedPass")
        }
        Unit
    }

    val persistBooking = {
        val bookingRef = db.collection("bookings").document(finalBookingId)
        val authUid = authUidForSlot
        val useSlotLock = computedSlotId.isNotBlank()
        val slotRef = if (useSlotLock) {
            db.collection("booking_slots").document(computedSlotId)
        } else null
        val slotPayload = if (useSlotLock) {
            mapOf(
                "providerId" to providerId,
                "providerPhone" to effectiveProviderPhone,
                "date" to dateString.trim(),
                "time" to timeString.trim(),
                "bookingId" to finalBookingId,
                "createdBy" to authUid,
                "createdAt" to System.currentTimeMillis()
            )
        } else null

        if (matchedCoupon != null || slotRef != null) {
            val couponRef = matchedCoupon?.let { db.collection("coupons").document(it.id) }
            db.runTransaction { tx ->
                if (slotRef != null) {
                    val slotSnap = tx.get(slotRef)
                    if (slotSnap.exists()) {
                        throw IllegalStateException("عذراً، هذا الموعد محجوز مسبقاً لدى هذا الفني. يرجى اختيار وقت آخر!")
                    }
                }
                if (couponRef != null) {
                    val couponSnap = tx.get(couponRef)
                    if (!couponSnap.exists()) {
                        throw IllegalStateException("الكوبون غير موجود")
                    }
                    val cStatus = couponSnap.getString("status") ?: "ACTIVE"
                    if (!cStatus.equals("ACTIVE", ignoreCase = true)) {
                        throw IllegalStateException("الكوبون غير مفعل حالياً")
                    }
                    val expiryDate = couponSnap.getLong("expiryDate") ?: 0L
                    if (expiryDate > 0L && System.currentTimeMillis() > expiryDate) {
                        throw IllegalStateException("الكوبون المستخدم منتهي الصلاحية")
                    }
                    val maxUsage = (couponSnap.getLong("maxUsageCount") ?: 0L).toInt()
                    val usedCount = (couponSnap.getLong("usedCount") ?: 0L).toInt()
                    if (maxUsage > 0 && usedCount >= maxUsage) {
                        throw IllegalStateException("تم استنفاد الحد الأقصى لاستخدام هذا الكوبون")
                    }
                    tx.update(couponRef, "usedCount", usedCount + 1)
                }
                if (slotRef != null && slotPayload != null) {
                    tx.set(slotRef, slotPayload)
                }
                tx.set(bookingRef, newBooking)
                null
            }.addOnSuccessListener {
                onBookingSaved()
            }.addOnFailureListener { e ->
                triggerNotificationCallback?.invoke("❌ فشل الحجز: ${e.message}")
            }
        } else {
            bookingRef.set(newBooking)
                .addOnSuccessListener { onBookingSaved() }
                .addOnFailureListener { e ->
                    triggerNotificationCallback?.invoke("❌ فشل الحجز: ${e.message}")
                }
        }
    }

    try {
        if (providerId.isNotBlank()) {
            db.collection("bookings")
                .whereEqualTo("providerId", providerId)
                .whereEqualTo("date", dateString)
                .limit(25)
                .get()
                .addOnSuccessListener { snap ->
                    val activeStatuses = setOf("PENDING", "APPROVED", "ACCEPTED", "IN_PROGRESS")
                    val conflict = snap.documents.any { doc ->
                        val docTime = (doc.getString("time") ?: doc.getString("timeString") ?: "").trim()
                        val docStatus = (doc.getString("status") ?: "").uppercase()
                        docTime == timeString.trim() && docStatus in activeStatuses
                    }
                    if (conflict) {
                        triggerNotificationCallback?.invoke("⚠️ عذراً، هذا الموعد ($dateString في $timeString) محجوز مسبقاً لدى هذا الفني. يرجى اختيار وقت آخر!")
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
        com.example.utils.SafeLog.error("BookingCreationHelper", "submitBookingHelper error: ${e.message}", e)
    }
}

