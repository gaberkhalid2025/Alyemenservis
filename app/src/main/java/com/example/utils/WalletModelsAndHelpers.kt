package com.example.utils

import android.content.Context
import androidx.annotation.Keep
import com.example.data.models.Transaction
import com.example.data.models.TransactionStatus
import com.example.data.models.TransactionType
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import java.util.UUID

typealias Transaction = com.example.data.models.Transaction

@Keep
data class Wallet(
    val id: String = UUID.randomUUID().toString(),
    val userId: String = "",
    val type: String = "USER", // "USER", "PROVIDER", "STORE", "RESTAURANT"
    val balanceYer: Double = 0.0,
    val balanceUsd: Double = 0.0,
    val balanceSar: Double = 0.0,
    val balance: Double = 0.0, // Default YER compatibility
    val currency: String = "YER",
    val status: String = "ACTIVE", // "ACTIVE", "FROZEN", "CLOSED"
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

internal fun balanceFieldForCurrency(currency: String): String = when (currency.uppercase()) {
    "USD" -> "balanceUsd"
    "SAR" -> "balanceSar"
    else -> "balanceYer"
}

internal suspend fun isWalletStaffAuthUser(context: Context?, authUser: FirebaseUser): Boolean {
    val claims = runCatching { authUser.getIdToken(false).await().claims }.getOrNull().orEmpty()
    if ((claims["admin"] == true) ||
        (claims["isAdmin"] == true) ||
        (claims["isOwner"] == true) ||
        (claims["isSuperAdmin"] == true) ||
        (claims["role"]?.toString()?.uppercase() in listOf("OWNER", "ADMIN", "SUPER_ADMIN", "MAIN_ADMIN", "SUPERVISOR"))
    ) {
        return true
    }
    val session = context?.let { runCatching { SecureStorage(it).getAdminSession() }.getOrNull() }
    return session != null &&
        (System.currentTimeMillis() - session.loginTime) <= 30L * 24 * 60 * 60 * 1000L &&
        AdminSecurityManager.isStaffRole(session.role)
}

internal suspend fun executeSparkWalletTransactionInternal(
    context: Context?,
    firestore: FirebaseFirestore,
    action: String,
    walletId: String,
    targetWalletId: String = "",
    amount: Double,
    currency: String,
    note: String,
    paymentMethod: String = "INTERNAL_WALLET"
): Transaction {
    val authUser = FirebaseAuth.getInstance().currentUser
    if (authUser == null || authUser.isAnonymous || !isWalletStaffAuthUser(context, authUser)) {
        throw IllegalStateException("يتطلب التنفيذ المباشر صلاحية الإدارة؛ يرجى استخدام طلب الشحن (Top-Up) للمستخدمين.")
    }

    val cur = currency.uppercase()
    val balanceField = balanceFieldForCurrency(cur)
    val txId = "TXN-${UUID.randomUUID().toString().take(8).uppercase()}"
    val now = System.currentTimeMillis()
    val txType = when (action.uppercase()) {
        "DEPOSIT" -> TransactionType.DEPOSIT.name
        "WITHDRAW" -> TransactionType.WITHDRAWAL.name
        else -> TransactionType.TRANSFER.name
    }

    val balanceAfter = firestore.runTransaction { tx ->
        val srcRef = firestore.collection("wallets").document(walletId)
        val srcSnap = tx.get(srcRef)
        val srcStatus = srcSnap.getString("status") ?: "ACTIVE"
        if (srcStatus == "FROZEN" || srcStatus == "CLOSED") {
            throw IllegalStateException("المحفظة مجمدة أو مغلقة حالياً.")
        }
        val currentSrcBal = (srcSnap.get(balanceField) as? Number)?.toDouble()
            ?: if (cur == "YER") (srcSnap.get("balance") as? Number)?.toDouble() ?: 0.0 else 0.0

        val newSrcBal = when (action.uppercase()) {
            "DEPOSIT" -> currentSrcBal + amount
            "WITHDRAW", "TRANSFER" -> {
                if (currentSrcBal < amount) {
                    throw IllegalStateException("رصيد المحفظة غير كافٍ لإتمام العملية.")
                }
                currentSrcBal - amount
            }
            else -> throw IllegalArgumentException("عملية محفظة غير صالحة: $action")
        }

        if (action.uppercase() == "TRANSFER") {
            val dstRef = firestore.collection("wallets").document(targetWalletId)
            val dstSnap = tx.get(dstRef)
            val dstStatus = dstSnap.getString("status") ?: "ACTIVE"
            if (dstStatus == "FROZEN" || dstStatus == "CLOSED") {
                throw IllegalStateException("محفظة المستلم مجمدة أو مغلقة حالياً.")
            }
            val currentDstBal = (dstSnap.get(balanceField) as? Number)?.toDouble()
                ?: if (cur == "YER") (dstSnap.get("balance") as? Number)?.toDouble() ?: 0.0 else 0.0
            val newDstBal = currentDstBal + amount
            val dstUpdates = hashMapOf<String, Any>(
                "id" to targetWalletId,
                "userId" to targetWalletId.removePrefix("wallet_"),
                balanceField to newDstBal,
                "updatedAt" to now,
                "status" to "ACTIVE"
            )
            if (cur == "YER") dstUpdates["balance"] = newDstBal
            tx.set(dstRef, dstUpdates, SetOptions.merge())
        }

        val srcUpdates = hashMapOf<String, Any>(
            "id" to walletId,
            "userId" to walletId.removePrefix("wallet_"),
            balanceField to newSrcBal,
            "updatedAt" to now,
            "status" to "ACTIVE"
        )
        if (cur == "YER") srcUpdates["balance"] = newSrcBal
        tx.set(srcRef, srcUpdates, SetOptions.merge())

        val txRecord = Transaction(
            id = txId,
            walletId = walletId,
            userId = walletId.removePrefix("wallet_"),
            targetWalletId = targetWalletId,
            type = txType,
            amount = amount,
            balanceAfter = newSrcBal,
            currency = cur,
            paymentMethod = paymentMethod,
            note = note,
            timestamp = now,
            status = TransactionStatus.COMPLETED.name
        )
        tx.set(firestore.collection("wallet_transactions").document(txId), txRecord)
        newSrcBal
    }.await()

    return Transaction(
        id = txId,
        walletId = walletId,
        userId = walletId.removePrefix("wallet_"),
        targetWalletId = targetWalletId,
        type = txType,
        amount = amount,
        balanceAfter = balanceAfter,
        currency = cur,
        paymentMethod = paymentMethod,
        note = note,
        timestamp = now,
        status = TransactionStatus.COMPLETED.name
    )
}
