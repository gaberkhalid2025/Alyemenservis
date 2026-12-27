package com.example.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.Keep
import java.util.UUID
import com.example.BuildConfig
import com.example.data.AdminSettingsEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

@Keep
data class Payment(
    val id: String = UUID.randomUUID().toString(),
    val userId: String = "",
    val amount: Double = 0.0,
    val method: String = "JEEB", // "JEEB", "ALKARIMI", "JAWALY", "YEMENCASH", "BANK", "CASH"
    val currency: String = "YER", // "YER", "USD", "SAR"
    val walletNumber: String = "",
    val accountName: String = "",
    val transferId: String = "",
    val transferPhoto: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Keep
data class PaymentResult(
    val success: Boolean = false,
    val transactionId: String? = null,
    val message: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Keep
data class PaymentVerification(
    val transactionId: String = "",
    val isValid: Boolean = false,
    val status: String = "PENDING", // "VERIFIED", "PENDING", "REJECTED"
    val amount: Double = 0.0,
    val verifiedAt: Long = System.currentTimeMillis()
)

@Keep
data class PaymentConfirmation(
    val transactionId: String = "",
    val isConfirmed: Boolean = false,
    val confirmedBy: String = "SYSTEM",
    val confirmationCode: String = "",
    val confirmedAt: Long = System.currentTimeMillis()
)

@Keep
data class PaymentMethod(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val type: String, // "JEEB", "ALKARIMI", "JAWALY", "YEMENCASH", "BANK", "CASH"
    val iconUrl: String = "",
    val description: String = "",
    val minAmount: Double = 500.0,
    val maxAmount: Double = 5000000.0,
    val isActive: Boolean = true
)

@Keep
data class GatewayConfig(
    val id: String = "", // e.g. "JEEB", "ALKARIMI", "JAWALY", "YEMENCASH"
    val name: String = "",
    val isEnabled: Boolean = false,
    val apiKey: String = "", // Base64 encrypted
    val merchantId: String = "", // Base64 encrypted
    val secret: String = "", // Base64 encrypted
    val endpoint: String = "",
    val description: String = ""
)

/**
 * 💳 PaymentGatewayIntegration
 * Upgraded, highly secure Hybrid Mode FinTech Integration for emerging markets (Yemen & Global).
 * Supports both offline local demo mode and real-time live payment gateways controlled securely by Admin.
 */
class PaymentGatewayIntegration(private val context: Context? = null) {

    companion object {
        private val sharedHttpClient: okhttp3.OkHttpClient by lazy {
            okhttp3.OkHttpClient.Builder()
                .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(12, java.util.concurrent.TimeUnit.SECONDS)
                .build()
        }
    }

    private val isPaymentEnabledFromBuild: Boolean = BuildConfig.IS_PAYMENT_ENABLED
    private val activeTransactions = java.util.concurrent.ConcurrentHashMap<String, Payment>()
    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }
    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    init {
        loadCachedTransactions()
    }

    private fun loadCachedTransactions() {
        val safeCtx = context ?: return
        try {
            val sharedPrefs = safeCtx.getSharedPreferences("yemen_gateway_secure_vault", Context.MODE_PRIVATE)
            val raw = sharedPrefs.getString("active_txs_v1", null) ?: return
            val json = if (SecurityCryptoUtils.isEncryptedPayload(raw)) {
                SecurityCryptoUtils.decrypt(raw)
            } else raw
            if (json.isBlank()) return
            val type = Types.newParameterizedType(List::class.java, Payment::class.java)
            val adapter = moshi.adapter<List<Payment>>(type)
            val list = adapter.fromJson(json) ?: return
            list.forEach { p -> activeTransactions[p.id] = p }
        } catch (e: Exception) {
            SafeLog.warnHandled("PaymentGateway", e)
        }
    }

    private fun saveCachedTransactions() {
        val safeCtx = context ?: return
        try {
            val list = activeTransactions.values
                .sortedByDescending { it.timestamp }
                .take(200)
            val type = Types.newParameterizedType(List::class.java, Payment::class.java)
            val adapter = moshi.adapter<List<Payment>>(type)
            val json = adapter.toJson(list)
            val encrypted = SecurityCryptoUtils.encrypt(json)
            safeCtx.getSharedPreferences("yemen_gateway_secure_vault", Context.MODE_PRIVATE)
                .edit()
                .putString("active_txs_v1", encrypted)
                .apply()
        } catch (e: Exception) {
            SafeLog.warnHandled("PaymentGateway", e)
        }
    }

    /**
     * 🔐 Retrieve gateway configurations safely from SharedPreferences
     */
    fun getGateways(ctx: Context? = context): List<GatewayConfig> {
        val safeCtx = ctx ?: return emptyList()
        val sharedPrefs = safeCtx.getSharedPreferences("yemen_gateway_secure_vault", Context.MODE_PRIVATE)
        val raw = sharedPrefs.getString("gateways_list_v1", null) ?: return getDefaultGateways()
        return try {
            val json = if (SecurityCryptoUtils.isEncryptedPayload(raw)) {
                SecurityCryptoUtils.decrypt(raw)
            } else {
                raw
            }
            if (json.isBlank()) return getDefaultGateways()
            val type = Types.newParameterizedType(List::class.java, GatewayConfig::class.java)
            val adapter = moshi.adapter<List<GatewayConfig>>(type)
            adapter.fromJson(json) ?: getDefaultGateways()
        } catch (_: Exception) {
            getDefaultGateways()
        }
    }

    /**
     * 🔐 Encrypt sensitive fields and save gateway config to SharedPreferences & Firestore
     */
    fun saveGateway(ctx: Context? = context, config: GatewayConfig) {
        val safeCtx = ctx ?: return
        val list = getGateways(safeCtx).toMutableList()
        list.removeAll { it.id == config.id }

        // Encrypt sensitive local-vault fields strictly with device-bound AndroidKeyStore AES-GCM key
        val secureConfig = config.copy(
            apiKey = if (config.apiKey.isNotBlank() && !SecurityCryptoUtils.isEncryptedPayload(config.apiKey)) SecurityCryptoUtils.encrypt(config.apiKey) else config.apiKey,
            secret = if (config.secret.isNotBlank() && !SecurityCryptoUtils.isEncryptedPayload(config.secret)) SecurityCryptoUtils.encrypt(config.secret) else config.secret,
            merchantId = if (config.merchantId.isNotBlank() && !SecurityCryptoUtils.isEncryptedPayload(config.merchantId)) SecurityCryptoUtils.encrypt(config.merchantId) else config.merchantId
        )

        list.add(secureConfig)
        saveGatewaysList(safeCtx, list)

        // Sync only non-secret gateway metadata with Firestore (keep encrypted keys strictly in local vault)
        try {
            val publicCloudMetadata = mapOf(
                "id" to config.id,
                "name" to config.name,
                "isEnabled" to config.isEnabled,
                "endpoint" to config.endpoint,
                "description" to config.description,
                "hasCredentials" to (config.apiKey.isNotBlank() && config.secret.isNotBlank()),
                "updatedAt" to System.currentTimeMillis()
            )
            firestore.collection("payment_gateways").document(config.id)
                .set(publicCloudMetadata)
                .addOnFailureListener { err -> SafeLog.warnHandled("PaymentGatewayIntegration", err) }
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("PaymentGatewayIntegration", ignoredErr) }
    }

    /**
     * Delete gateway configuration safely
     */
    fun deleteGateway(ctx: Context? = context, id: String) {
        val safeCtx = ctx ?: return
        val list = getGateways(safeCtx).toMutableList()
        list.removeAll { it.id == id }
        saveGatewaysList(safeCtx, list)

        try {
            firestore.collection("payment_gateways").document(id)
                .delete()
                .addOnFailureListener { err -> SafeLog.warnHandled("PaymentGatewayIntegration", err) }
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("PaymentGatewayIntegration", ignoredErr) }
    }

    /**
     * مزامنة بيانات البوابات العامة من Firestore مع الحفاظ على المفاتيح المشفرة محلياً فقط.
     */
    suspend fun syncPublicGatewaysFromCloud(ctx: Context? = context): Result<List<GatewayConfig>> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val safeCtx = ctx ?: return@withContext Result.success(emptyList())
                val snap = firestore.collection("payment_gateways").limit(30).get().await()
                val localById = getGateways(safeCtx).associateBy { it.id }.toMutableMap()
                snap.documents.forEach { doc ->
                    val id = doc.getString("id")?.takeIf { it.isNotBlank() } ?: doc.id
                    val existing = localById[id]
                    val merged = GatewayConfig(
                        id = id,
                        name = doc.getString("name")?.takeIf { it.isNotBlank() } ?: existing?.name.orEmpty(),
                        isEnabled = doc.getBoolean("isEnabled") ?: existing?.isEnabled ?: false,
                        apiKey = existing?.apiKey.orEmpty(),
                        merchantId = existing?.merchantId.orEmpty(),
                        secret = existing?.secret.orEmpty(),
                        endpoint = doc.getString("endpoint")?.takeIf { it.isNotBlank() } ?: existing?.endpoint.orEmpty(),
                        description = doc.getString("description")?.takeIf { it.isNotBlank() } ?: existing?.description.orEmpty()
                    )
                    localById[id] = merged
                }
                val mergedList = localById.values.toList()
                saveGatewaysList(safeCtx, mergedList)
                Result.success(mergedList)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun saveGatewaysList(ctx: Context, list: List<GatewayConfig>) {
        val sharedPrefs = ctx.getSharedPreferences("yemen_gateway_secure_vault", Context.MODE_PRIVATE)
        try {
            val type = Types.newParameterizedType(List::class.java, GatewayConfig::class.java)
            val adapter = moshi.adapter<List<GatewayConfig>>(type)
            val json = adapter.toJson(list)
            val encrypted = SecurityCryptoUtils.encrypt(json)
            sharedPrefs.edit().putString("gateways_list_v1", encrypted).apply()
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("PaymentGatewayIntegration", ignoredErr) }
    }

    /**
     * Default list of gateways to pre-populate for Yemeni and global merchants
     */
    fun getDefaultGateways(): List<GatewayConfig> {
        return listOf(
            GatewayConfig("JEEB", "بوابة محفظة جيب الكريمي", false, "", "", "", "https://api.karimibank.com/v1/jeeb/pay", "بوابة الدفع الفوري لمحفظة جيب التابعة لبنك الكريمي الإسلامي"),
            GatewayConfig("ALKARIMI", "بوابة الكريمي إكسبرس (حاسب)", false, "", "", "", "https://api.karimibank.com/v1/hasib", "بوابة سداد حاسب الإلكترونية أو الحوالات المباشرة"),
            GatewayConfig("JAWALY", "بوابة محفظة جوالي", false, "", "", "", "https://api.jawaly.com/pay", "بوابة الدفع الإلكتروني لمحفظة جوالي (بنك اليمن والكويت)"),
            GatewayConfig("YEMENCASH", "بوابة يمن كاش الرقمية", false, "", "", "", "https://api.yemencash.com/v1/gateway", "شبكة يمن كاش للمدفوعات السريعة ومحافظ الهاتف المحمول")
        )
    }

    /**
     * Checks if any live real gateway is configured and active
     */
    fun isAnyRealGatewayActive(ctx: Context? = context): Boolean {
        return getGateways(ctx).any { it.isEnabled && it.apiKey.isNotBlank() }
    }

    /**
     * Decrypts configurations securely on-the-fly when performing live financial operations
     */
    fun getDecryptedConfig(config: GatewayConfig): GatewayConfig {
        fun decIfNeeded(v: String): String {
            if (!SecurityCryptoUtils.isEncryptedPayload(v)) return v
            val trimmed = v.trim().removePrefix("enc::").trim()
            return if (trimmed.startsWith("gcm3:") || trimmed.startsWith("gcm2:")) {
                SecurityCryptoUtils.decryptCrossDevice(v)
            } else {
                SecurityCryptoUtils.decrypt(v).ifEmpty { SecurityCryptoUtils.decryptCrossDevice(v) }
            }
        }
        return config.copy(
            apiKey = decIfNeeded(config.apiKey),
            secret = decIfNeeded(config.secret),
            merchantId = decIfNeeded(config.merchantId)
        )
    }

    private fun isSafeHttpsEndpoint(endpointUrl: String): Boolean {
        val uri = runCatching { java.net.URI(endpointUrl) }.getOrNull() ?: return false
        if (!"https".equals(uri.scheme, ignoreCase = true)) return false
        val host = uri.host?.lowercase(java.util.Locale.US)?.trim().orEmpty()
        if (host.isBlank() || host == "localhost" || host.endsWith(".local")) return false
        if (host == "127.0.0.1" || host == "0.0.0.0" || host == "::1" || host == "169.254.169.254") return false
        if (host.startsWith("10.") || host.startsWith("192.168.")) return false
        val octets = host.split(".")
        if (octets.size == 4) {
            val a = octets[0].toIntOrNull()
            val b = octets[1].toIntOrNull()
            if (a == 172 && b != null && b in 16..31) return false
        }
        return true
    }

    private fun computeHmacSha256Hex(secret: String, payload: String): String {
        return try {
            val mac = javax.crypto.Mac.getInstance("HmacSHA256")
            mac.init(javax.crypto.spec.SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
            mac.doFinal(payload.toByteArray(Charsets.UTF_8)).joinToString("") { String.format(java.util.Locale.US, "%02x", it) }
        } catch (e: Exception) {
            com.example.utils.SafeLog.warnHandled("PaymentGatewayIntegration", e)
            ""
        }
    }

    /**
     * معالجة وتنفيذ عملية الدفع بأمان خارج خيط الواجهة (Dispatchers.IO)
     */
    suspend fun processPaymentAsync(payment: Payment, settings: AdminSettingsEntity? = null): Result<PaymentResult> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            processPayment(payment, settings)
        }

    /**
     * معالجة وتنفيذ عملية الدفع (Hybrid Mode: Local + Real)
     */
    fun processPayment(payment: Payment, settings: AdminSettingsEntity? = null): Result<PaymentResult> {
        return try {
            if (!payment.amount.isFinite() || payment.amount <= 0.0) {
                return Result.failure(IllegalArgumentException("مبلغ الدفع يجب أن يكون رقماً صالحاً أكبر من الصفر."))
            }
            if (payment.method.isBlank() || !validatePaymentMethod(payment.method)) {
                return Result.failure(IllegalArgumentException("وسيلة الدفع غير صالحة أو غير مدعومة: ${payment.method}"))
            }

            val matchedMethod = getAvailablePaymentMethods().find { it.id.equals(payment.method.trim(), ignoreCase = true) }
            if (matchedMethod != null) {
                if (!matchedMethod.isActive) {
                    return Result.failure(IllegalStateException("وسيلة الدفع المختارة متوقفة مؤقتاً: ${matchedMethod.nameAr}"))
                }
                if (payment.amount < matchedMethod.minAmount || payment.amount > matchedMethod.maxAmount) {
                    return Result.failure(
                        IllegalArgumentException("المبلغ خارج النطاق المسموح لوسيلة الدفع (${matchedMethod.minAmount} - ${matchedMethod.maxAmount}).")
                    )
                }
            } else if (payment.amount > 10_000_000.0) {
                return Result.failure(IllegalArgumentException("المبلغ يتجاوز الحد الأقصى المسموح به للعملية الواحدة."))
            }

            val isSystemEnabled = isPaymentEnabledFromBuild && (settings?.isPaymentEnabled ?: false)
            val gateways = getGateways(context)
            val matchedGateway = gateways.find { it.id.equals(payment.method.trim(), ignoreCase = true) }

            if (matchedGateway != null && matchedGateway.isEnabled && matchedGateway.apiKey.isNotBlank() && isSystemEnabled) {
                val decConfig = getDecryptedConfig(matchedGateway)
                val txId = "TXN-LIVE-${UUID.randomUUID().toString().take(12).uppercase()}"
                val endpointUrl = decConfig.endpoint.trim()
                if (!isSafeHttpsEndpoint(endpointUrl)) {
                    return Result.failure(IllegalStateException("رابط بوابة الدفع غير صالح أو غير آمن (يجب أن يكون HTTPS عام)."))
                }
                val trustedProxyHost = runCatching {
                    java.net.URI(BuildConfig.APPWRITE_FUNCTION_URL).host?.lowercase(java.util.Locale.US)
                }.getOrNull()
                val targetHost = runCatching { java.net.URI(endpointUrl).host?.lowercase(java.util.Locale.US) }.getOrNull()
                if (trustedProxyHost.isNullOrBlank() || targetHost != trustedProxyHost) {
                    return Result.failure(
                        IllegalStateException("تم حجب إرسال مفاتيح بوابة الدفع مباشرة من الهاتف. يجب توجيه عمليات الدفع عبر الخادم الوسيط الموثق.")
                    )
                }
                val payloadJson = org.json.JSONObject().apply {
                    put("transactionId", txId)
                    put("userId", payment.userId)
                    put("amount", payment.amount)
                    put("currency", payment.currency)
                    put("method", payment.method)
                    put("merchantId", decConfig.merchantId)
                    put("walletNumber", payment.walletNumber)
                    put("transferId", payment.transferId)
                    put("timestamp", payment.timestamp)
                }.toString()
                val signature = if (decConfig.secret.isNotBlank()) computeHmacSha256Hex(decConfig.secret, payloadJson) else ""
                val reqBody = payloadJson.toRequestBody(
                    "application/json; charset=utf-8".toMediaType()
                )
                val request = okhttp3.Request.Builder()
                    .url(endpointUrl)
                    .header("Authorization", "Bearer ${decConfig.apiKey}")
                    .header("X-Signature", signature)
                    .post(reqBody)
                    .build()

                val response = sharedHttpClient.newCall(request).execute()
                response.use { resp ->
                    if (!resp.isSuccessful) {
                        return Result.failure(IllegalStateException("رفضت بوابة ${decConfig.name} العملية (HTTP ${resp.code})."))
                    }
                }

                val recordedPayment = payment.copy(id = txId)
                activeTransactions[txId] = recordedPayment
                saveCachedTransactions()
                try {
                    firestore.collection("payment_transactions").document(txId).set(
                        mapOf(
                            "id" to txId,
                            "userId" to recordedPayment.userId,
                            "amount" to recordedPayment.amount,
                            "method" to recordedPayment.method,
                            "currency" to recordedPayment.currency,
                            "transferId" to recordedPayment.transferId,
                            "gatewayName" to decConfig.name,
                            "status" to "PENDING",
                            "timestamp" to recordedPayment.timestamp
                        )
                    )
                } catch (e: Exception) {
                    SafeLog.warnHandled("PaymentGatewayIntegration", e)
                }

                val result = PaymentResult(
                    success = true,
                    transactionId = txId,
                    message = "تم تنفيذ طلب الدفع رقم $txId لدى بوابة ${decConfig.name} بانتظار تأكيد السداد.",
                    timestamp = System.currentTimeMillis()
                )
                Result.success(result)
            } else {
                // Local sandbox mode when no gateway API is configured
                val demoTxId = "TXN-LOCAL-${UUID.randomUUID().toString().take(10).uppercase()}"
                activeTransactions[demoTxId] = payment.copy(id = demoTxId)
                saveCachedTransactions()

                val result = PaymentResult(
                    success = true,
                    transactionId = demoTxId,
                    message = "تم تسجيل العملية محلياً برقم $demoTxId (بوابة الدفع الإلكتروني غير مفعلة حالياً).",
                    timestamp = System.currentTimeMillis()
                )
                Result.success(result)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * التحقق من صحة عملية الدفع ورقم الحوالة
     */
    fun verifyPayment(transactionId: String, settings: AdminSettingsEntity? = null): Result<PaymentVerification> {
        return try {
            val cleanTxId = transactionId.trim()
            if (cleanTxId.isBlank()) {
                return Result.failure(IllegalArgumentException("رقم المعاملة المالية مطلوب."))
            }
            val payment = activeTransactions[cleanTxId]
                ?: return Result.failure(IllegalArgumentException("لم يتم العثور على المعاملة المالية أو أنها غير صالحة: $cleanTxId"))

            if (payment.amount.isFinite() && payment.amount > 0.0) {
                val isLocalSandbox = cleanTxId.startsWith("TXN-LOCAL-", ignoreCase = true)
                val verification = PaymentVerification(
                    transactionId = cleanTxId,
                    isValid = !isLocalSandbox,
                    status = if (isLocalSandbox) "PENDING_MANUAL_TRANSFER" else "VERIFIED",
                    amount = payment.amount,
                    verifiedAt = System.currentTimeMillis()
                )
                Result.success(verification)
            } else {
                Result.failure(IllegalArgumentException("لم يتم العثور على المعاملة المالية أو أنها غير صالحة: $cleanTxId"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * تأكيد استلام المبلغ وإصدار إيصال السداد
     */
    fun confirmPayment(transactionId: String, @Suppress("UNUSED_PARAMETER") settings: AdminSettingsEntity? = null): Result<PaymentConfirmation> {
        return try {
            val cleanTxId = transactionId.trim()
            if (cleanTxId.isBlank()) {
                return Result.failure(IllegalArgumentException("رقم المعاملة المالية مطلوب."))
            }
            val payment = activeTransactions[cleanTxId]
                ?: return Result.failure(IllegalArgumentException("لم يتم العثور على المعاملة المالية: $cleanTxId"))
            if (!payment.amount.isFinite() || payment.amount <= 0.0) {
                return Result.failure(IllegalArgumentException("مبلغ المعاملة غير صالح للتأكيد: $cleanTxId"))
            }
            val now = System.currentTimeMillis()
            val isLocalSandbox = cleanTxId.startsWith("TXN-LOCAL-", ignoreCase = true)
            val confCode = "CONF-${UUID.randomUUID().toString().take(6).uppercase()}"
            if (context != null) {
                runCatching {
                    val authUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                    if (authUser != null && !authUser.isAnonymous) {
                        firestore.collection("payment_transactions").document(cleanTxId)
                            .set(
                                mapOf(
                                    "status" to if (isLocalSandbox) "PENDING_ADMIN_REVIEW" else "CONFIRMED",
                                    "confirmationCode" to confCode,
                                    "confirmedAt" to now,
                                    "updatedAt" to now
                                ),
                                com.google.firebase.firestore.SetOptions.merge()
                            )
                            .addOnFailureListener { err ->
                                SafeLog.warnHandled("PaymentGatewayIntegration", err)
                            }
                    }
                }
            }
            val confirmation = PaymentConfirmation(
                transactionId = cleanTxId,
                isConfirmed = true,
                confirmedBy = "SYSTEM_HYBRID",
                confirmationCode = confCode,
                confirmedAt = now
            )
            Result.success(confirmation)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * إلغاء عملية الدفع
     */
    fun cancelPayment(transactionId: String, @Suppress("UNUSED_PARAMETER") reason: String): Result<Boolean> {
        val cleanTxId = transactionId.trim()
        if (cleanTxId.isBlank()) {
            return Result.failure(IllegalArgumentException("رقم المعاملة المالية مطلوب."))
        }
        return try {
            activeTransactions.remove(cleanTxId)
            saveCachedTransactions()
            if (context != null) {
                runCatching {
                    val authUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                    if (authUser != null && !authUser.isAnonymous) {
                        firestore.collection("payment_transactions").document(cleanTxId)
                            .set(
                                mapOf(
                                    "status" to "CANCELLED",
                                    "cancelReason" to reason.trim(),
                                    "updatedAt" to System.currentTimeMillis()
                                ),
                                com.google.firebase.firestore.SetOptions.merge()
                            )
                            .addOnFailureListener { err ->
                                SafeLog.warnHandled("PaymentGatewayIntegration", err)
                            }
                    }
                }
            }
            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * استرداد المبلغ
     */
    fun refundPayment(transactionId: String, amount: Double): Result<Boolean> {
        val cleanTxId = transactionId.trim()
        if (cleanTxId.isBlank() || !amount.isFinite() || amount <= 0.0) {
            return Result.failure(IllegalArgumentException("بيانات الاسترداد غير صالحة."))
        }
        val payment = activeTransactions[cleanTxId]
            ?: return Result.failure(IllegalArgumentException("لم يتم العثور على المعاملة المالية للاسترداد: $cleanTxId"))
        if (amount > payment.amount) {
            return Result.failure(IllegalArgumentException("مبلغ الاسترداد ($amount) يتجاوز مبلغ العملية الأصلي (${payment.amount})."))
        }
        return try {
            val isFullRefund = amount >= payment.amount
            if (isFullRefund) {
                activeTransactions.remove(cleanTxId)
            }
            saveCachedTransactions()
            if (context != null) {
                runCatching {
                    val authUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                    if (authUser != null && !authUser.isAnonymous) {
                        firestore.collection("payment_transactions").document(cleanTxId)
                            .set(
                                mapOf(
                                    "status" to if (isFullRefund) "REFUNDED" else "PARTIAL_REFUND",
                                    "refundedAmount" to amount,
                                    "updatedAt" to System.currentTimeMillis()
                                ),
                                com.google.firebase.firestore.SetOptions.merge()
                            )
                            .addOnFailureListener { err ->
                                SafeLog.warnHandled("PaymentGatewayIntegration", err)
                            }
                    }
                }
            }
            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * الحصول على سجل المعاملات لمستخدم معين
     */
    fun getTransactionHistory(userId: String): List<Transaction> {
        val cleanUserId = userId.trim()
        if (cleanUserId.isBlank()) return emptyList()
        return activeTransactions.values
            .filter { it.userId == cleanUserId }
            .sortedByDescending { it.timestamp }
            .map { p ->
                Transaction(
                    id = p.id,
                    walletId = "wallet_${p.userId}",
                    type = "PAYMENT",
                    amount = p.amount,
                    balanceAfter = 0.0,
                    note = "دفع عبر ${getPaymentMethodName(p.method)} - إشعار: ${p.transferId}",
                    timestamp = p.timestamp,
                    status = "COMPLETED"
                )
            }
    }

    /**
     * التحقق من نوع وسيلة الدفع
     */
    fun validatePaymentMethod(method: String): Boolean {
        if (method.isBlank()) return false
        val validMethods = listOf("JEEB", "ALKARIMI", "JAWALY", "YEMENCASH", "BANK", "CASH")
        return validMethods.any { it.equals(method.trim(), ignoreCase = true) }
    }

    /**
     * قائمة المحافظ وطرق الدفع اليمنية المتاحة
     */
    fun getAvailablePaymentMethods(): List<PaymentMethod> {
        return listOf(
            PaymentMethod(
                id = "JEEB",
                nameAr = "محفظة جيب (بنك الكريمي)",
                nameEn = "Jeeb Wallet",
                type = "JEEB",
                description = "دفع فوري مباشر عبر حساب محفظة جيب الإلكترونية",
                minAmount = 500.0,
                maxAmount = 2000000.0
            ),
            PaymentMethod(
                id = "ALKARIMI",
                nameAr = "الكريمي إكسبرس / حاسب",
                nameEn = "AlKarimi Express",
                type = "ALKARIMI",
                description = "سداد عبر خدمة حاسب أو إرسال حوالة كريمي إكسبرس",
                minAmount = 1000.0,
                maxAmount = 5000000.0
            ),
            PaymentMethod(
                id = "JAWALY",
                nameAr = "محفظة جوالي (بنك اليمن والكويت)",
                nameEn = "Jawaly Wallet",
                type = "JAWALY",
                description = "دفع آمن وسريع عبر محفظة جوالي",
                minAmount = 500.0,
                maxAmount = 1500000.0
            ),
            PaymentMethod(
                id = "YEMENCASH",
                nameAr = "يمن كاش (Yemen Cash)",
                nameEn = "Yemen Cash",
                type = "YEMENCASH",
                description = "دفع عبر شبكة يمن كاش للمدفوعات الرقمية",
                minAmount = 500.0,
                maxAmount = 1000000.0
            ),
            PaymentMethod(
                id = "BANK",
                nameAr = "حوالة بنكية مباشرة",
                nameEn = "Bank Transfer",
                type = "BANK",
                description = "تحويل مصرفي مباشر عبر البنوك اليمنية المعتمدة",
                minAmount = 5000.0,
                maxAmount = 10000000.0
            ),
            PaymentMethod(
                id = "CASH",
                nameAr = "دفع نقدي مباشر",
                nameEn = "Cash Payment",
                type = "CASH",
                description = "دفع نقدي مباشر عند إنجاز الخدمة أو التسليم",
                minAmount = 100.0,
                maxAmount = 5000000.0
            )
        )
    }

    private fun getPaymentMethodName(type: String): String {
        return when (type.trim().uppercase(java.util.Locale.ROOT)) {
            "JEEB" -> "محفظة جيب"
            "ALKARIMI" -> "الكريمي"
            "JAWALY" -> "جوالي"
            "YEMENCASH" -> "يمن كاش"
            "BANK" -> "حوالة بنكية"
            "CASH" -> "نقدي"
            else -> "غير محدد"
        }
    }
}
