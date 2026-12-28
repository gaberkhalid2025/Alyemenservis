package com.example.utils

import androidx.annotation.Keep
import java.util.Locale
import java.util.UUID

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

internal fun defaultYemeniGateways(): List<GatewayConfig> = listOf(
    GatewayConfig("JEEB", "بوابة محفظة جيب الكريمي", false, "", "", "", "https://api.karimibank.com/v1/jeeb/pay", "بوابة الدفع الفوري لمحفظة جيب التابعة لبنك الكريمي الإسلامي"),
    GatewayConfig("ALKARIMI", "بوابة الكريمي إكسبرس (حاسب)", false, "", "", "", "https://api.karimibank.com/v1/hasib", "بوابة سداد حاسب الإلكترونية أو الحوالات المباشرة"),
    GatewayConfig("JAWALY", "بوابة محفظة جوالي", false, "", "", "", "https://api.jawaly.com/pay", "بوابة الدفع الإلكتروني لمحفظة جوالي (بنك اليمن والكويت)"),
    GatewayConfig("YEMENCASH", "بوابة يمن كاش الرقمية", false, "", "", "", "https://api.yemencash.com/v1/gateway", "شبكة يمن كاش للمدفوعات السريعة ومحافظ الهاتف المحمول")
)

internal fun isValidPaymentMethodId(method: String): Boolean {
    if (method.isBlank()) return false
    val validMethods = listOf("JEEB", "ALKARIMI", "JAWALY", "YEMENCASH", "BANK", "CASH")
    return validMethods.any { it.equals(method.trim(), ignoreCase = true) }
}

internal fun availableYemeniPaymentMethods(): List<PaymentMethod> = listOf(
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

internal fun paymentMethodDisplayName(type: String): String = when (type.trim().uppercase(Locale.ROOT)) {
    "JEEB" -> "محفظة جيب"
    "ALKARIMI" -> "الكريمي"
    "JAWALY" -> "جوالي"
    "YEMENCASH" -> "يمن كاش"
    "BANK" -> "حوالة بنكية"
    "CASH" -> "نقدي"
    else -> "غير محدد"
}

internal fun decryptGatewayConfigFields(config: GatewayConfig): GatewayConfig {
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

internal fun isSafeGatewayHttpsEndpoint(endpointUrl: String): Boolean {
    val uri = runCatching { java.net.URI(endpointUrl) }.getOrNull() ?: return false
    if (!"https".equals(uri.scheme, ignoreCase = true)) return false
    val host = uri.host?.lowercase(Locale.US)?.trim().orEmpty()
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

internal fun computeGatewayHmacSha256Hex(secret: String, payload: String): String {
    return try {
        val mac = javax.crypto.Mac.getInstance("HmacSHA256")
        mac.init(javax.crypto.spec.SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        mac.doFinal(payload.toByteArray(Charsets.UTF_8)).joinToString("") { String.format(Locale.US, "%02x", it) }
    } catch (e: Exception) {
        SafeLog.warnHandled("PaymentGatewayIntegration", e)
        ""
    }
}

internal fun mergePublicCloudGatewaySnapshot(
    existingGateways: List<GatewayConfig>,
    documents: List<com.google.firebase.firestore.DocumentSnapshot>
): List<GatewayConfig> {
    val localById = existingGateways.associateBy { it.id }.toMutableMap()
    documents.forEach { doc ->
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
    return localById.values.toList()
}

internal fun updatePaymentTransactionStatusInCloud(
    context: android.content.Context?,
    firestore: com.google.firebase.firestore.FirebaseFirestore,
    cleanTxId: String,
    fields: Map<String, Any>
) {
    if (context == null) return
    runCatching {
        val authUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
        if (authUser != null && !authUser.isAnonymous) {
            firestore.collection("payment_transactions").document(cleanTxId)
                .set(fields, com.google.firebase.firestore.SetOptions.merge())
                .addOnFailureListener { err ->
                    SafeLog.warnHandled("PaymentGatewayIntegration", err)
                }
        }
    }
}

