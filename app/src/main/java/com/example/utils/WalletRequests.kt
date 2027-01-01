package com.example.utils

import androidx.annotation.Keep
import com.example.data.models.Transaction
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.Serializable

@Keep
data class WalletTopUpRequest(
    val id: String = "",
    val walletId: String = "",
    val userId: String = "",
    val amount: Long = 0L,
    val currency: String = "YER",
    val referenceNumber: String = "",
    val paymentMethod: String = "BANK_TRANSFER",
    val note: String = "",
    val status: String = "PENDING", // "PENDING", "APPROVED", "REJECTED"
    val createdAt: Long = System.currentTimeMillis(),
    val reviewedAt: Long = 0L,
    val reviewerId: String = "",
    val rejectionReason: String = ""
) : Serializable

/**
 * 🛡️ WalletRequests
 * إدارة طلبات شحن المحفظة الآمنة (PENDING) واعتمادها ذرياً عبر الإدارة دون تعديل رصيد من جهاز العميل.
 */
object WalletRequests {

    const val COLLECTION_TOPUPS = "wallet_topups"

    suspend fun submitTopUpRequest(
        firestore: FirebaseFirestore,
        walletId: String,
        userId: String,
        amount: Long,
        referenceNumber: String,
        currency: String = "YER",
        paymentMethod: String = "BANK_TRANSFER",
        note: String = ""
    ): Result<WalletTopUpRequest> = withContext(Dispatchers.IO) {
        try {
            val cleanWalletId = walletId.trim()
            val cleanUserId = userId.trim().ifBlank { cleanWalletId.removePrefix("wallet_") }
            val cleanRef = referenceNumber.trim()
            if (cleanWalletId.isBlank() || cleanUserId.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("معرف المحفظة غير صالح"))
            }
            val amountCheck = PaymentSecurityGuard.validateAmount(amount.toDouble())
            if (amountCheck.isFailure) {
                return@withContext Result.failure(
                    amountCheck.exceptionOrNull() ?: IllegalArgumentException("مبلغ الشحن غير صالح")
                )
            }
            val receiptCheck = PaymentSecurityGuard.validateReceiptNumber(cleanRef)
            if (receiptCheck.isFailure) {
                return@withContext Result.failure(
                    receiptCheck.exceptionOrNull() ?: IllegalArgumentException("يرجى إدخال رقم مرجع أو حوالة صحيح")
                )
            }

            val req = WalletTopUpRequest(
                id = EntityIdGenerator.generate("TOPUP"),
                walletId = cleanWalletId,
                userId = cleanUserId,
                amount = amount,
                currency = currency.trim().uppercase().ifBlank { "YER" },
                referenceNumber = cleanRef,
                paymentMethod = paymentMethod.trim().ifBlank { "BANK_TRANSFER" },
                note = note.trim().ifBlank { "طلب شحن رصيد - مرجع: $cleanRef" },
                status = "PENDING",
                createdAt = System.currentTimeMillis()
            )

            firestore.collection(COLLECTION_TOPUPS)
                .document(req.id)
                .set(req)
                .await()

            AuditTrailLogger.logSecurityEvent(
                userId = cleanUserId,
                actionType = "PAYMENT_VERIFICATION",
                targetEntityId = req.id,
                details = "Wallet top-up request ($amount ${req.currency}) ref=$cleanRef",
                status = "PENDING"
            )

            Result.success(req)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    @Deprecated(
        message = "تم نقل اعتماد شحن المحفظة إلى الخادم عبر TrustedBackendClient.verifyPayment لمنع تعديل الأرصدة من العميل.",
        level = DeprecationLevel.WARNING
    )
    @Suppress("UNUSED_PARAMETER")
    suspend fun approveTopUpRequest(
        firestore: FirebaseFirestore,
        requestId: String,
        reviewerId: String
    ): Result<Transaction> = withContext(Dispatchers.IO) {
        Result.failure(
            UnsupportedOperationException(
                "اعتماد شحن المحفظة يتم حصرياً عبر الخادم (TrustedBackendClient.verifyPayment) وليس من جهاز العميل."
            )
        )
    }

    suspend fun rejectTopUpRequest(
        firestore: FirebaseFirestore,
        requestId: String,
        reviewerId: String,
        reason: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val now = System.currentTimeMillis()
            firestore.collection(COLLECTION_TOPUPS)
                .document(requestId)
                .update(
                    mapOf(
                        "status" to "REJECTED",
                        "reviewedAt" to now,
                        "reviewerId" to reviewerId,
                        "rejectionReason" to reason.trim()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
