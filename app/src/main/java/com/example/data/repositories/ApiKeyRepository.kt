package com.example.data.repositories

import android.content.Context
import androidx.annotation.Keep
import com.example.utils.SecurityCryptoUtils
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * ⚠️ Spark-Free Secret Vault:
 * تُحفظ مفاتيح الربط الحساسة محلياً بتشفير AES-256-GCM عبر SecurityCryptoUtils
 * بدون الحاجة لترقية خطة Firebase Blaze أو تشغيل Cloud Functions مدفوعة.
 */
@Keep
data class ApiKeysEntity(
    val geminiApiKey: String = "",
    val openaiApiKey: String = "",
    val selectedAiModel: String = "gemini-4-hydrogen",
    val googleMapsKey: String = "",
    val mapboxKey: String = "",
    val selectedMapEngine: String = "OPEN_STREET_MAP",
    val kuraimiToken: String = "",
    val jawwalPayKey: String = "",
    val floosakKey: String = "",
    val oneCashKey: String = "",
    val webhookUrl: String = "",
    val whatsappToken: String = "",
    val smsGatewayKey: String = "",
    val customKeys: List<Map<String, String>> = emptyList(),
    val updatedAt: Long = 0L
)

interface IApiKeyRepository {
    suspend fun getApiKey(keyName: String): Result<String>
    suspend fun setApiKey(keyName: String, value: String): Result<Unit>
}

class ApiKeyRepositoryImpl(
    private val db: FirebaseFirestore? = null,
    private val context: Context? = null
) : IApiKeyRepository {

    companion object {
        private const val VAULT_PREFS = "yemen_admin_api_keys_vault"
        private const val KEY_PREFIX = "enc_key_"
        private val inMemoryFallbackVault = java.util.concurrent.ConcurrentHashMap<String, String>()
    }

    private fun resolveContext(): Context? {
        return context?.applicationContext ?: runCatching { com.example.MyApplication.instance }.getOrNull()
    }

    /**
     * 🔑 جلب مفتاح API من الخزنة المحلية المشفّرة (مجاني بالكامل ومتوافق مع Spark)
     */
    override suspend fun getApiKey(keyName: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanName = keyName.trim()
        if (cleanName.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Key name must not be blank"))
        }
        return@withContext try {
            val prefs = resolveContext()?.getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE)
            val stored = prefs?.getString("$KEY_PREFIX$cleanName", null)
                ?: inMemoryFallbackVault[cleanName]
            if (stored.isNullOrBlank()) {
                Result.success("")
            } else {
                val decrypted = try {
                    SecurityCryptoUtils.decrypt(stored)
                } catch (e: Exception) {
                    com.example.utils.SafeLog.warnHandled("ApiKeyRepository", e)
                    ""
                }
                Result.success(decrypted)
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (e: Exception) {
            com.example.utils.SafeLog.warnHandled("ApiKeyRepository", e)
            Result.success("")
        }
    }

    /**
     * 💾 حفظ مفتاح API في الخزنة المحلية المشفّرة بتقنية AES-GCM بدون أي تكلفة سحابية
     */
    override suspend fun setApiKey(keyName: String, value: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanName = keyName.trim()
        if (cleanName.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Key name must not be blank"))
        }
        return@withContext try {
            val cleanValue = value.trim()
            val prefs = resolveContext()?.getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE)
            if (cleanValue.isEmpty()) {
                inMemoryFallbackVault.remove(cleanName)
                prefs?.edit()?.remove("$KEY_PREFIX$cleanName")?.apply()
            } else {
                val encrypted = SecurityCryptoUtils.encrypt(cleanValue)
                if (encrypted.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Encryption failed"))
                }
                inMemoryFallbackVault[cleanName] = encrypted
                prefs?.edit()?.putString("$KEY_PREFIX$cleanName", encrypted)?.apply()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
