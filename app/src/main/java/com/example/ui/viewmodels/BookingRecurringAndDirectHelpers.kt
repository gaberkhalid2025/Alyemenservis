package com.example.ui.viewmodels

import com.example.data.BookingEntity
import com.example.data.ProviderEntity
import com.example.utils.DateFormatter
import com.example.utils.ScheduleManager
import com.google.android.gms.tasks.Tasks
import java.security.SecureRandom
import java.util.UUID

internal fun BookingViewModel.createRecurringBookingsHelper(
    baseBooking: BookingEntity,
    onResult: (Boolean) -> Unit
) {
    val parentId = UUID.randomUUID().toString()
    val secureRandom = SecureRandom()
    val dates = ScheduleManager.calculateRecurringDates(baseBooking.effectiveDate, baseBooking.recurrenceRule)
    if (dates.isEmpty()) {
        onResult(false)
        return
    }

    val newBookings = mutableListOf<BookingEntity>()
    val batches = dates.chunked(450).mapIndexed { chunkIdx, chunkDates ->
        val batch = db.batch()
        chunkDates.forEachIndexed { localIdx, dateStr ->
            val index = chunkIdx * 450 + localIdx
            val bId = "${parentId}_${index}"
            val bNum = "YEM-${10000 + secureRandom.nextInt(90000)}"
            val bPass = "${1000 + secureRandom.nextInt(9000)}"
            val scheduledTs = com.example.utils.BookingUtils.parseScheduledTimestamp(dateStr, baseBooking.effectiveTime)
            val b = baseBooking.copy(
                id = bId,
                parentId = parentId,
                date = dateStr,
                dateString = dateStr,
                scheduledAt = scheduledTs,
                bookingNumber = bNum,
                pinCode = com.example.security.BookingSecurityHelper.hashPin(bPass),
                isRecurring = true,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            newBookings.add(b)
            batch.set(db.collection("bookings").document(bId), b)
        }
        batch
    }

    safeBookingFirestoreCall(
        operation = { onSuccess, onFailure ->
            Tasks.whenAllComplete(batches.map { it.commit() })
                .addOnSuccessListener { tasks ->
                    val firstError = tasks.firstOrNull { !it.isSuccessful }?.exception
                    if (firstError != null) {
                        onFailure(firstError)
                        onResult(false)
                        return@addOnSuccessListener
                    }
                    val newIds = newBookings.map { it.id }.toSet()
                    _bookings.value = _bookings.value.filterNot { it.id in newIds } + newBookings

                    val custPhone = baseBooking.effectiveCustomerPhone
                    val custName = baseBooking.effectiveCustomerName
                    val provPhone = baseBooking.providerPhone.ifEmpty {
                        getProviders?.invoke()?.find { it.id == baseBooking.providerId || it.name.trim() == baseBooking.providerName.trim() }?.phone?.trim() ?: baseBooking.providerId
                    }

                    val msg = "لديك سلسلة حجوزات جديدة متكررة (${newBookings.size} مواعيد) من $custName برقم $custPhone"
                    if (provPhone.isNotBlank()) {
                        val firstId = newBookings.firstOrNull()?.id.orEmpty()
                        onAddNotification?.invoke("سلسلة حجوزات جديدة", msg, "PROVIDER", provPhone, firstId, "", "")
                    }

                    val auditId = UUID.randomUUID().toString()
                    val auditLog = mapOf(
                        "id" to auditId,
                        "action" to "CREATE_RECURRING_BOOKING",
                        "details" to "تم إنشاء ${newBookings.size} حجوزات للمزود ${baseBooking.providerName}",
                        "timestamp" to System.currentTimeMillis()
                    )
                    db.collection("security_audit_logs").document(auditId).set(auditLog)

                    onSuccess()
                    onResult(true)
                }
                .addOnFailureListener { e ->
                    onFailure(e)
                    onResult(false)
                }
        },
        onSuccess = { triggerToast("✅ تم إنشاء السلسلة المتكررة بنجاح") },
        onError = { triggerToast("⚠️ خطأ في المزامنة، يرجى التحقق من اتصالك") },
        errorMessage = "فشل إنشاء الحجوزات المتكررة"
    )
}

internal fun BookingViewModel.createBookingDirectlyHelper(
    provider: ProviderEntity,
    notes: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val custPhone = getCurrentUserPhone?.invoke()?.trim().orEmpty()
    if (custPhone.isBlank()) {
        onError("⚠️ يرجى تسجيل رقم هاتفك أولاً قبل إرسال الحجز المباشر")
        return
    }
    val custName = getCurrentUserName?.invoke()?.ifBlank { "عميل ($custPhone)" } ?: "عميل ($custPhone)"
    val bookingDate = DateFormatter.formatDateDash(System.currentTimeMillis())
    val bookingTime = DateFormatter.formatTime24(System.currentTimeMillis() + 3600 * 1000L)
    val secureRandom = SecureRandom()
    val rawPin = "${1000 + secureRandom.nextInt(9000)}"
    val bNum = "YEM-${10000 + secureRandom.nextInt(90000)}"
    val bId = UUID.randomUUID().toString()

    val directBooking = BookingEntity(
        id = bId,
        bookingNumber = bNum,
        bookingCode = bNum,
        providerId = provider.id,
        providerName = provider.name,
        providerPhone = provider.phone,
        customerName = custName,
        customerPhone = custPhone,
        clientName = custName,
        clientPhone = custPhone,
        clientId = custPhone,
        serviceType = provider.profession.ifBlank { provider.customCategoryName.ifBlank { "حجز فوري من الخريطة" } },
        category = provider.customCategoryName.ifBlank { provider.profession },
        serviceDetails = notes.ifBlank { "حجز مباشر من خريطة التطبيق" },
        date = bookingDate,
        dateString = bookingDate,
        time = bookingTime,
        timeString = bookingTime,
        status = "PENDING",
        createdAt = System.currentTimeMillis(),
        updatedAt = System.currentTimeMillis()
    )

    bookingRepository.createBooking(
        booking = directBooking,
        rawPasswordPin = rawPin,
        onSuccess = { createdBooking ->
            _bookings.value = _bookings.value.filter { it.id != createdBooking.id } + createdBooking

            onAddNotification?.invoke(
                "📅 حجز خريطة جديد #${createdBooking.bookingNumber}",
                "تم إرسال طلب حجزك بنجاح إلى ${createdBooking.providerName} برقم #${createdBooking.bookingNumber}.",
                "USER",
                custPhone,
                createdBooking.id,
                "",
                ""
            )
            if (createdBooking.providerPhone.isNotBlank()) {
                onAddNotification?.invoke(
                    "⚡ طلب حجز جديد من الخريطة #${createdBooking.bookingNumber}",
                    "قام العميل $custName ($custPhone) بطلب حجز مباشر من الخريطة لديك.",
                    "PROVIDER",
                    createdBooking.providerPhone,
                    createdBooking.id,
                    "",
                    ""
                )
            }
            onAddNotification?.invoke(
                "📢 حجز خريطة جديد",
                "حجز خريطة جديد #${createdBooking.bookingNumber} للعميل $custName لدى ${createdBooking.providerName}.",
                "ADMIN_ONLY",
                "ADMIN",
                createdBooking.id,
                "",
                ""
            )

            triggerToast("🎉 تم الحجز #${createdBooking.bookingNumber} | رمز PIN: $rawPin")
            onSuccess()
        },
        onError = { errorMsg ->
            onError(errorMsg)
        }
    )
}
