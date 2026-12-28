package com.example.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.Keep
import com.example.data.models.Transaction
import com.example.data.models.TransactionStatus
import com.example.data.models.TransactionType
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * 💰 WalletManager
 * إدارة المحافظ الإلكترونية المتعددة العملات والمعاملات المالية مع المزامنة السحابية والتخزين المحلي
 */
class WalletManager(private val context: Context? = null) {

    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }
    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    private val sharedPrefs: SharedPreferences? by lazy {
        context?.getSharedPreferences("yemen_wallet_secure_cache", Context.MODE_PRIVATE)
    }

    // In-memory / reactive state cache
    private val localWallets = java.util.concurrent.ConcurrentHashMap<String, Wallet>()
    private val _transactionsFlow = MutableStateFlow<List<Transaction>>(emptyList())
    val transactionsFlow: StateFlow<List<Transaction>> = _transactionsFlow.asStateFlow()

    init {
        loadFromLocalStorage()
    }

    private fun loadFromLocalStorage() {
        // Clear out any legacy fake wallet_user_default cache if present
        sharedPrefs?.edit()?.remove("wallet_user_default")?.apply()

        // Try load cached transactions (supports AES-GCM encrypted & legacy plain JSON)
        sharedPrefs?.getString("cached_txs_json", null)?.let { raw ->
            try {
                val json = if (raw.startsWith("gcm:") || raw.startsWith("gcmx:") || raw.startsWith("gcm2:") || raw.startsWith("gcm3:")) {
                    SecurityCryptoUtils.decrypt(raw)
                } else {
                    raw
                }
                if (json.isBlank()) return@let
                val type = Types.newParameterizedType(List::class.java, Transaction::class.java)
                val adapter = moshi.adapter<List<Transaction>>(type)
                val list = adapter.fromJson(json) ?: emptyList()
                // Filter out any legacy dummy transactions
                val cleanList = list.filterNot { it.id == "tx_101" || it.id == "tx_102" || it.userId == "user_default" }
                _transactionsFlow.value = cleanList
            } catch (e: Exception) {
                // Ignore parse errors safely
                SafeLog.warnHandled("WalletManager", e)
            }
        }
    }

    private fun saveTransactionsToCache(list: List<Transaction>) {
        try {
            val type = Types.newParameterizedType(List::class.java, Transaction::class.java)
            val adapter = moshi.adapter<List<Transaction>>(type)
            val json = adapter.toJson(list)
            val encrypted = SecurityCryptoUtils.encrypt(json)
            sharedPrefs?.edit()?.putString("cached_txs_json", encrypted)?.apply()
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("WalletManager", ignoredErr) }
    }

    /**
     * 1. إنشاء أو جلب محفظة رقمية
     */
    fun createWallet(userId: String, type: String = "USER"): Result<Wallet> {
        return try {
            val walletId = "wallet_${userId.ifBlank { UUID.randomUUID().toString() }}"
            val wallet = Wallet(
                id = walletId,
                userId = userId,
                type = type.uppercase(),
                balanceYer = 0.0,
                balanceUsd = 0.0,
                balanceSar = 0.0,
                balance = 0.0,
                currency = "YER",
                status = "ACTIVE",
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            localWallets[wallet.id] = wallet
            localWallets[userId] = wallet

            if (context != null) {
                runCatching {
                    val authUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                    if (authUser != null && !authUser.isAnonymous) {
                        firestore.collection("wallets").document(wallet.id).set(
                            hashMapOf(
                                "id" to wallet.id,
                                "userId" to wallet.userId,
                                "type" to wallet.type,
                                "currency" to wallet.currency,
                                "status" to wallet.status,
                                "createdAt" to wallet.createdAt,
                                "updatedAt" to wallet.updatedAt
                            ),
                            SetOptions.merge()
                        ).addOnFailureListener { e ->
                            SafeLog.warnHandled("WalletManager", e)
                        }
                    }
                }
            }

            Result.success(wallet)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun executeSparkWalletTransaction(
        action: String,
        walletId: String,
        targetWalletId: String = "",
        amount: Double,
        currency: String,
        note: String,
        paymentMethod: String = "INTERNAL_WALLET"
    ): Transaction = executeSparkWalletTransactionInternal(
        context = context,
        firestore = firestore,
        action = action,
        walletId = walletId,
        targetWalletId = targetWalletId,
        amount = amount,
        currency = currency,
        note = note,
        paymentMethod = paymentMethod
    )

    /**
     * 2. إيداع رصيد في المحفظة بعملات متعددة ذرياً عبر Cloud Function
     */
    suspend fun deposit(
        walletId: String,
        amount: Double,
        currency: String = "YER",
        note: String = "إيداع رصيد",
        paymentMethod: String = "INTERNAL_WALLET"
    ): Result<Transaction> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            if (!amount.isFinite() || amount <= 0) return@withContext Result.failure(IllegalArgumentException("مبلغ الإيداع يجب أن يكون أكبر من الصفر"))
            val cur = currency.uppercase()
            if (cur !in listOf("YER", "USD", "SAR")) {
                return@withContext Result.failure(IllegalArgumentException("العملة غير مدعومة: $currency"))
            }
            if (amount % 1 != 0.0 && cur == "YER") {
                return@withContext Result.failure(IllegalArgumentException("الريال اليمني لا يدعم الكسور"))
            }

            val tx = executeSparkWalletTransaction(
                action = "DEPOSIT",
                walletId = walletId,
                amount = amount,
                currency = cur,
                note = note.ifBlank { "إيداع رصيد" },
                paymentMethod = paymentMethod
            )
            val currentList = _transactionsFlow.value.toMutableList()
            currentList.add(0, tx)
            _transactionsFlow.value = currentList
            saveTransactionsToCache(currentList)
            Result.success(tx)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 3. سحب رصيد من المحفظة ذرياً عبر Firestore Transaction
     */
    suspend fun withdraw(
        walletId: String,
        amount: Double,
        currency: String = "YER",
        note: String = "سحب رصيد"
    ): Result<Transaction> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            if (!amount.isFinite() || amount <= 0) return@withContext Result.failure(IllegalArgumentException("مبلغ السحب يجب أن يكون أكبر من الصفر"))
            val cur = currency.uppercase()
            if (cur !in listOf("YER", "USD", "SAR")) {
                return@withContext Result.failure(IllegalArgumentException("العملة غير مدعومة: $currency"))
            }
            if (amount % 1 != 0.0 && cur == "YER") {
                return@withContext Result.failure(IllegalArgumentException("الريال اليمني لا يدعم الكسور"))
            }

            val tx = executeSparkWalletTransaction(
                action = "WITHDRAW",
                walletId = walletId,
                amount = amount,
                currency = cur,
                note = note.ifBlank { "سحب رصيد" }
            )
            val currentList = _transactionsFlow.value.toMutableList()
            currentList.add(0, tx)
            _transactionsFlow.value = currentList
            saveTransactionsToCache(currentList)
            Result.success(tx)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 4. تحويل رصيد بين محفظتين ذرياً عبر Firestore Transaction
     */
    suspend fun transfer(
        fromWalletId: String,
        toWalletId: String,
        amount: Double,
        currency: String = "YER"
    ): Result<Transaction> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            if (!amount.isFinite() || amount <= 0) return@withContext Result.failure(IllegalArgumentException("مبلغ التحويل غير صالح"))
            if (fromWalletId.isBlank() || toWalletId.isBlank() || fromWalletId == toWalletId) {
                return@withContext Result.failure(IllegalArgumentException("معرفات المحافظ للتحويل غير صالحة"))
            }
            val cur = currency.uppercase()
            if (cur !in listOf("YER", "USD", "SAR")) {
                return@withContext Result.failure(IllegalArgumentException("العملة غير مدعومة: $currency"))
            }
            if (amount % 1 != 0.0 && cur == "YER") {
                return@withContext Result.failure(IllegalArgumentException("الريال اليمني لا يدعم الكسور"))
            }

            val tx = executeSparkWalletTransaction(
                action = "TRANSFER",
                walletId = fromWalletId,
                targetWalletId = toWalletId,
                amount = amount,
                currency = cur,
                note = "تحويل إلى $toWalletId"
            )
            val currentList = _transactionsFlow.value.toMutableList()
            currentList.add(0, tx)
            _transactionsFlow.value = currentList
            saveTransactionsToCache(currentList)
            Result.success(tx)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 5. الحصول على الرصيد الحالي حسب العملة
     */
    fun getBalance(walletId: String, currency: String = "YER"): Double {
        val wallet = getOrCreateWallet(walletId)
        return when (currency.uppercase()) {
            "USD" -> wallet.balanceUsd
            "SAR" -> wallet.balanceSar
            else -> wallet.balanceYer
        }
    }

    /**
     * الحصول على الرصيد الصحيح بدون كسور عشرية غير آمنة (Long)
     */
    fun getBalanceLong(walletId: String, currency: String = "YER"): Long {
        return kotlin.math.round(getBalance(walletId, currency)).toLong()
    }

    /**
     * مزامنة رصيد المحفظة من Firestore بشكل آمن مع دعم الحقول الرقمية القديمة
     */
    suspend fun fetchBalanceLong(walletId: String, currency: String = "YER"): Long =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val snap = firestore.collection("wallets").document(walletId).get().await()
                if (snap.exists()) {
                    val walletObj = snap.toObject(Wallet::class.java)
                    val cur = currency.uppercase()
                    val fieldName = when (cur) {
                        "USD" -> "balanceUsd"
                        "SAR" -> "balanceSar"
                        else -> "balanceYer"
                    }
                    val rawNum = snap.get(fieldName) as? Number
                        ?: snap.get("balance") as? Number
                    val balLong = rawNum?.let { kotlin.math.round(it.toDouble()).toLong() }
                        ?: kotlin.math.round(
                            when (cur) {
                                "USD" -> walletObj?.balanceUsd ?: 0.0
                                "SAR" -> walletObj?.balanceSar ?: 0.0
                                else -> walletObj?.balanceYer ?: walletObj?.balance ?: 0.0
                            }
                        ).toLong()
                    if (walletObj != null) {
                        localWallets[walletObj.id] = walletObj
                        if (walletObj.userId.isNotBlank()) localWallets[walletObj.userId] = walletObj
                    }
                    return@withContext balLong
                }
            } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("WalletManager", ignoredErr) }
            getBalanceLong(walletId, currency)
        }

    /**
     * تقديم طلب شحن رصيد بحالة PENDING لمراجعة واعتماد الإدارة
     */
    suspend fun requestTopUp(
        walletId: String,
        amount: Long,
        referenceNumber: String,
        paymentMethod: String = "BANK_TRANSFER",
        note: String = ""
    ): Result<WalletTopUpRequest> {
        val userId = walletId.removePrefix("wallet_")
        return WalletRequests.submitTopUpRequest(
            firestore = firestore,
            walletId = walletId,
            userId = userId,
            amount = amount,
            referenceNumber = referenceNumber,
            currency = "YER",
            paymentMethod = paymentMethod,
            note = note
        )
    }

    suspend fun getTopUpRequests(walletId: String): List<WalletTopUpRequest> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val snap = firestore.collection(WalletRequests.COLLECTION_TOPUPS)
                    .whereEqualTo("walletId", walletId)
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(20)
                    .get()
                    .await()
                snap.documents.mapNotNull { it.toObject(WalletTopUpRequest::class.java) }
            } catch (_: Exception) {
                emptyList()
            }
        }

    /**
     * 6. سجل المعاملات لمحفظة معينة
     */
    // [تحسين مدمج]: Bounded pagination applied.
    fun getTransactions(walletId: String, limit: Int = 30): List<Transaction> {
        val clean = walletId.trim()
        return _transactionsFlow.value
            .filter { it.walletId == clean || it.userId == clean || it.walletId == "wallet_$clean" || it.userId == clean.removePrefix("wallet_") }
            .take(limit)
    }

    suspend fun fetchTransactions(walletId: String, limit: Int = 30): List<Transaction> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val clean = walletId.trim()
                val uid = clean.removePrefix("wallet_")
                val snap = firestore.collection("wallet_transactions")
                    .whereEqualTo("userId", uid)
                    .orderBy("timestamp", Query.Direction.DESCENDING)
                    .limit(limit.toLong())
                    .get()
                    .await()
                val remote = snap.documents.mapNotNull { it.toObject(Transaction::class.java) }
                if (remote.isNotEmpty()) {
                    return@withContext remote
                }
            } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("WalletManager", ignoredErr) }
            getTransactions(walletId, limit)
        }

    /**
     * 7. سجل المعاملات لمستخدم معين
     */
    fun getTransactionHistory(userId: String): List<Transaction> {
        return getTransactions(userId)
    }

    /**
     * 8. تدفق حي لمعاملات المستخدم عبر Firestore
     */
    // [تحسين مدمج]: Bounded pagination applied.
    fun getLiveTransactionsFlow(userId: String): Flow<List<Transaction>> = callbackFlow {
        val listener = firestore.collection("wallet_transactions")
            .whereEqualTo("userId", userId)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(30)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    trySend(getTransactions(userId))
                    return@addSnapshotListener
                }
                val list = snapshot.documents.mapNotNull { it.toObject(Transaction::class.java) }
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun freezeWallet(walletId: String, reason: String = ""): Result<Boolean> {
        if (context != null) {
            val authUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
            if (authUser == null || authUser.isAnonymous) {
                return Result.failure(IllegalStateException("غير مصرح: يتطلب تجميد المحفظة حساب مسؤول موثق"))
            }
        }
        return try {
            val now = System.currentTimeMillis()
            val wallet = getOrCreateWallet(walletId)
            val updated = wallet.copy(status = "FROZEN", updatedAt = now)
            localWallets[wallet.id] = updated
            localWallets[wallet.userId] = updated
            if (context != null) {
                firestore.collection("wallets").document(wallet.id).set(
                    hashMapOf(
                        "status" to "FROZEN",
                        "freezeReason" to reason.trim(),
                        "updatedAt" to now
                    ),
                    SetOptions.merge()
                ).addOnFailureListener { e ->
                    SafeLog.warnHandled("WalletManager", e)
                }
            }
            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun unfreezeWallet(walletId: String): Result<Boolean> {
        if (context != null) {
            val authUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
            if (authUser == null || authUser.isAnonymous) {
                return Result.failure(IllegalStateException("غير مصرح: يتطلب إلغاء تجميد المحفظة حساب مسؤول موثق"))
            }
        }
        return try {
            val now = System.currentTimeMillis()
            val wallet = getOrCreateWallet(walletId)
            val updated = wallet.copy(status = "ACTIVE", updatedAt = now)
            localWallets[wallet.id] = updated
            localWallets[wallet.userId] = updated
            if (context != null) {
                firestore.collection("wallets").document(wallet.id).set(
                    hashMapOf(
                        "status" to "ACTIVE",
                        "freezeReason" to "",
                        "updatedAt" to now
                    ),
                    SetOptions.merge()
                ).addOnFailureListener { e ->
                    SafeLog.warnHandled("WalletManager", e)
                }
            }
            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun getOrCreateWallet(walletId: String): Wallet {
        return localWallets[walletId] ?: run {
            val w = Wallet(id = walletId, userId = walletId, balanceYer = 0.0, balance = 0.0)
            localWallets[walletId] = w
            w
        }
    }
}
