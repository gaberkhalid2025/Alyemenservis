package com.example.utils

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.google.firebase.crashlytics.FirebaseCrashlytics
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * 🔐 ChatCryptoManager
 * تشفير وفك تشفير الرسائل بتقنية AES-256-GCM الموثقة لحماية الرسائل أثناء التخزين المحلي وفي السحابة.
 * ملاحظة معمارية: التشفير المعتمد على معرف القناة (`enc::gcm3:`) هو تشفير متماثل لحماية التخزين/النقل
 * وليس تشفيراً طرفياً غير متماثل (Asymmetric E2EE) بمفاتيح عامة/خاصة للمستخدمين.
 */
object ChatCryptoManager {

    private const val ALGORITHM_GCM = "AES/GCM/NoPadding"
    private const val LEGACY_ALGORITHM_CBC = "AES/CBC/PKCS5Padding"
    private const val KEYSTORE_ALIAS_GCM = "WAM_Chat_LocalKey_GCM"
    private const val LEGACY_KEYSTORE_ALIAS = "WAM_Chat_LocalKey"
    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val LEGACY_PBKDF2_ITERATIONS = 10000
    private const val PBKDF2_ITERATIONS_V3 = 100000
    private const val KEY_SIZE_BITS = 256
    private const val GCM_IV_LENGTH = 12
    private const val GCM_SALT_LENGTH = 16
    private const val GCM_TAG_LENGTH_BITS = 128
    private const val MAX_CACHED_KEYS = 64

    private val secureRandom = SecureRandom()
    private val masterRoomKeyCacheV3 = java.util.concurrent.ConcurrentHashMap<String, ByteArray>()
    private val derivedKeyCache = java.util.concurrent.ConcurrentHashMap<String, SecretKeySpec>()
    private val legacyDerivedKeyCache = java.util.concurrent.ConcurrentHashMap<String, SecretKeySpec>()

    // [إصلاح 10/10] تصفير ومسح مفاتيح التشفير المخزنة مؤقتاً في الذاكرة عند تسجيل الخروج أو حذف الحساب
    fun clearSensitiveKeyCaches() {
        masterRoomKeyCacheV3.values.forEach { keyBytes ->
            java.util.Arrays.fill(keyBytes, 0.toByte())
        }
        masterRoomKeyCacheV3.clear()
        derivedKeyCache.clear()
        legacyDerivedKeyCache.clear()
    }

    /**
     * الحصول على المفتاح الأساسي من Android KeyStore (بوضع GCM) أو توليده بأمان داخل العتاد
     */
    private fun getOrCreateKeystoreKey(): SecretKey {
        return try {
            val keyStore = KeyStore.getInstance("AndroidKeyStore")
            keyStore.load(null)
            if (!keyStore.containsAlias(KEYSTORE_ALIAS_GCM)) {
                val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                val keyGenSpec = KeyGenParameterSpec.Builder(
                    KEYSTORE_ALIAS_GCM,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(KEY_SIZE_BITS)
                    .build()
                keyGenerator.init(keyGenSpec)
                keyGenerator.generateKey()
            } else {
                val entry = keyStore.getEntry(KEYSTORE_ALIAS_GCM, null) as? KeyStore.SecretKeyEntry
                entry?.secretKey ?: SecurityCryptoUtils.getSecretKey()
            }
        } catch (e: Exception) {
            SecurityCryptoUtils.getSecretKey()
        }
    }

    private fun getLegacyKeystoreKey(): java.security.Key {
        return try {
            val keyStore = KeyStore.getInstance("AndroidKeyStore")
            keyStore.load(null)
            val entry = keyStore.getEntry(LEGACY_KEYSTORE_ALIAS, null) as? KeyStore.SecretKeyEntry
            entry?.secretKey ?: SecurityCryptoUtils.getSecretKey()
        } catch (e: Exception) {
            SecurityCryptoUtils.getSecretKey()
        }
    }

    /**
     * اشتقاق مفتاح AES 256 بت بملح عشوائي لكل رسالة لحماية محادثات الغرف (التوافق العكسي gcm2:).
     */
    private fun deriveKeyFromPassphraseAndSalt(passphrase: String, salt: ByteArray): SecretKeySpec {
        return try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            val spec = PBEKeySpec(passphrase.toCharArray(), salt, LEGACY_PBKDF2_ITERATIONS, KEY_SIZE_BITS)
            try {
                val encoded = factory.generateSecret(spec).encoded
                try {
                    SecretKeySpec(encoded, "AES")
                } finally {
                    encoded.fill(0)
                }
            } finally {
                spec.clearPassword()
            }
        } catch (e: Exception) {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            digest.update(salt)
            val keyBytes = digest.digest(passphrase.toByteArray(Charsets.UTF_8))
            SecretKeySpec(keyBytes, "AES")
        }
    }

    /**
     * اشتقاق مفتاح رئيسي للغرفة بـ 100,000 دورة PBKDF2 (مرة واحدة لكل غرفة ومخزّن مؤقتاً)
     * ثم اشتقاق مفتاح فريد لكل رسالة عبر HMAC-SHA256 بملح عشوائي 16 بايت (enc::gcm3:).
     */
    private fun getOrDeriveMasterRoomKeyV3(passphrase: String): ByteArray {
        masterRoomKeyCacheV3[passphrase]?.let { return it }
        val roomSalt = java.security.MessageDigest.getInstance("SHA-256")
            .digest(("WAM_E2EE_MasterSalt_v3_" + passphrase).toByteArray(Charsets.UTF_8))
            .copyOfRange(0, 16)
        val masterBytes = try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            val spec = PBEKeySpec(passphrase.toCharArray(), roomSalt, PBKDF2_ITERATIONS_V3, KEY_SIZE_BITS)
            try {
                factory.generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        } catch (_: Exception) {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            digest.update(roomSalt)
            digest.digest(passphrase.toByteArray(Charsets.UTF_8))
        }
        if (masterRoomKeyCacheV3.size >= MAX_CACHED_KEYS) {
            masterRoomKeyCacheV3.values.forEach { it.fill(0) }
            masterRoomKeyCacheV3.clear()
        }
        masterRoomKeyCacheV3[passphrase] = masterBytes
        return masterBytes
    }

    private fun deriveMessageKeyV3(passphrase: String, messageSalt: ByteArray): SecretKeySpec {
        val masterBytes = getOrDeriveMasterRoomKeyV3(passphrase)
        return try {
            val mac = javax.crypto.Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(masterBytes, "HmacSHA256"))
            mac.update("WAM_MSG_KEY_V3".toByteArray(Charsets.UTF_8))
            mac.update(messageSalt)
            SecretKeySpec(mac.doFinal(), "AES")
        } catch (_: Exception) {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            digest.update(masterBytes)
            SecretKeySpec(digest.digest(messageSalt), "AES")
        }
    }

    /**
     * توليد مفتاح AES 256 بت من معرف الغرفة (للتوافق مع الرسائل المشفرة بـ gcm:)
     */
    private fun deriveKeyFromPassphrase(passphrase: String): SecretKeySpec {
        derivedKeyCache[passphrase]?.let { return it }
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val salt = digest.digest(("WAM_E2EE_Salt_v2_" + passphrase).toByteArray(Charsets.UTF_8)).copyOfRange(0, 16)
        val derived = deriveKeyFromPassphraseAndSalt(passphrase, salt)
        if (derivedKeyCache.size >= MAX_CACHED_KEYS) {
            derivedKeyCache.clear()
        }
        derivedKeyCache[passphrase] = derived
        return derived
    }

    private fun deriveLegacyKeyFromPassphrase(passphrase: String): SecretKeySpec {
        legacyDerivedKeyCache[passphrase]?.let { return it }
        val derived = try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            val salt = passphrase.toByteArray(Charsets.UTF_8)
            val spec = PBEKeySpec(passphrase.toCharArray(), salt, LEGACY_PBKDF2_ITERATIONS, KEY_SIZE_BITS)
            try {
                val encoded = factory.generateSecret(spec).encoded
                try {
                    SecretKeySpec(encoded, "AES")
                } finally {
                    encoded.fill(0)
                }
            } finally {
                spec.clearPassword()
            }
        } catch (e: Exception) {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            val keyBytes = digest.digest(passphrase.toByteArray(Charsets.UTF_8))
            SecretKeySpec(keyBytes, "AES")
        }
        if (legacyDerivedKeyCache.size >= MAX_CACHED_KEYS) {
            legacyDerivedKeyCache.clear()
        }
        legacyDerivedKeyCache[passphrase] = derived
        return derived
    }

    /**
     * تحديد المفتاح المستخدم للتشفير بناءً على المدخلات
     */
    private fun resolveKey(roomKey: String?): java.security.Key {
        return if (!roomKey.isNullOrBlank()) {
            deriveKeyFromPassphrase(roomKey.trim())
        } else {
            getOrCreateKeystoreKey()
        }
    }

    private fun resolveLegacyKey(roomKey: String?): java.security.Key {
        return if (!roomKey.isNullOrBlank()) {
            deriveLegacyKeyFromPassphrase(roomKey.trim())
        } else {
            getLegacyKeystoreKey()
        }
    }

    private fun base64Encode(bytes: ByteArray): String = CompatBase64.encodeNoWrap(bytes)

    private fun base64Decode(str: String): ByteArray = CompatBase64.decode(str)

    /**
     * تشفير النص العادي إلى Base64 باستخدام AES/GCM/NoPadding و IV عشوائي 12 بايت (مع ملح 16 بايت عند استخدام roomKey)
     */
    fun encrypt(plainText: String, roomKey: String? = null): String {
        if (plainText.isBlank()) return plainText
        return try {
            val iv = ByteArray(GCM_IV_LENGTH)
            secureRandom.nextBytes(iv)
            val cipher = Cipher.getInstance(ALGORITHM_GCM)
            val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
            if (!roomKey.isNullOrBlank()) {
                val salt = ByteArray(GCM_SALT_LENGTH)
                secureRandom.nextBytes(salt)
                val key = deriveMessageKeyV3(roomKey.trim(), salt)
                cipher.init(Cipher.ENCRYPT_MODE, key, gcmSpec)
                val encryptedBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
                return "enc::gcm3:" + base64Encode(salt + iv + encryptedBytes)
            }
            val key = getOrCreateKeystoreKey()
            cipher.init(Cipher.ENCRYPT_MODE, key, gcmSpec)
            val encryptedBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val combined = iv + encryptedBytes
            "enc::gcm:" + base64Encode(combined)
        } catch (e: Exception) {
            try {
                FirebaseCrashlytics.getInstance().recordException(e)
            } catch (ignored: Throwable) { com.example.utils.SafeLog.warnHandled("ChatCryptoManager", ignored) }
            throw SecurityException("فشل تشفير البيانات الحساسة بأمان: ${e.message}", e)
        }
    }

    /**
     * فك تشفير النص المشفر Base64 مع دعم gcm3:/gcm2:/gcm: الحديث والتوافق العكسي لرسائل AES-CBC القديمة
     */
    fun decrypt(cipherText: String, roomKey: String? = null): String {
        if (!cipherText.startsWith("enc::")) return cipherText
        return try {
            val cleanCipher = cipherText.removePrefix("enc::")
            if (cleanCipher.startsWith("gcm3:")) {
                val combined = base64Decode(cleanCipher.removePrefix("gcm3:"))
                if (combined.size <= GCM_SALT_LENGTH + GCM_IV_LENGTH) {
                    throw SecurityException("حمولة GCM3 قصيرة جداً")
                }
                val salt = combined.copyOfRange(0, GCM_SALT_LENGTH)
                val iv = combined.copyOfRange(GCM_SALT_LENGTH, GCM_SALT_LENGTH + GCM_IV_LENGTH)
                val encrypted = combined.copyOfRange(GCM_SALT_LENGTH + GCM_IV_LENGTH, combined.size)
                val passphrase = roomKey?.trim()?.takeIf { it.isNotEmpty() }
                val key: java.security.Key = if (passphrase != null) {
                    deriveMessageKeyV3(passphrase, salt)
                } else {
                    getOrCreateKeystoreKey()
                }
                val cipher = Cipher.getInstance(ALGORITHM_GCM)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                return String(cipher.doFinal(encrypted), Charsets.UTF_8)
            }
            if (cleanCipher.startsWith("gcm2:")) {
                val combined = base64Decode(cleanCipher.removePrefix("gcm2:"))
                if (combined.size <= GCM_SALT_LENGTH + GCM_IV_LENGTH) {
                    throw SecurityException("حمولة GCM2 قصيرة جداً")
                }
                val salt = combined.copyOfRange(0, GCM_SALT_LENGTH)
                val iv = combined.copyOfRange(GCM_SALT_LENGTH, GCM_SALT_LENGTH + GCM_IV_LENGTH)
                val encrypted = combined.copyOfRange(GCM_SALT_LENGTH + GCM_IV_LENGTH, combined.size)
                val passphrase = roomKey?.trim()?.takeIf { it.isNotEmpty() }
                val key: java.security.Key = if (passphrase != null) {
                    deriveKeyFromPassphraseAndSalt(passphrase, salt)
                } else {
                    getOrCreateKeystoreKey()
                }
                val cipher = Cipher.getInstance(ALGORITHM_GCM)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                return String(cipher.doFinal(encrypted), Charsets.UTF_8)
            }
            if (cleanCipher.startsWith("gcm:")) {
                val combined = base64Decode(cleanCipher.removePrefix("gcm:"))
                if (combined.size <= GCM_IV_LENGTH) {
                    throw SecurityException("حمولة GCM قصيرة جداً")
                }
                val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
                val encrypted = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
                return try {
                    val key = resolveKey(roomKey)
                    val cipher = Cipher.getInstance(ALGORITHM_GCM)
                    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                    String(cipher.doFinal(encrypted), Charsets.UTF_8)
                } catch (_: Exception) {
                    val legacyKey = resolveLegacyKey(roomKey)
                    val cipher = Cipher.getInstance(ALGORITHM_GCM)
                    cipher.init(Cipher.DECRYPT_MODE, legacyKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                    String(cipher.doFinal(encrypted), Charsets.UTF_8)
                }
            }

            // التوافق العكسي للرسائل القديمة المشفرة بـ AES/CBC/PKCS5Padding
            val combined = base64Decode(cleanCipher)
            val key = resolveLegacyKey(roomKey)
            val cipher = Cipher.getInstance(LEGACY_ALGORITHM_CBC)
            if (combined.size <= 16) {
                throw SecurityException("حمولة التشفير غير صالحة")
            }
            val iv = combined.copyOfRange(0, 16)
            val encrypted = combined.copyOfRange(16, combined.size)
            val ivSpec = IvParameterSpec(iv)
            cipher.init(Cipher.DECRYPT_MODE, key, ivSpec)
            val decryptedBytes = cipher.doFinal(encrypted)
            String(decryptedBytes, Charsets.UTF_8)
        } catch (e: Exception) {
            try {
                FirebaseCrashlytics.getInstance().recordException(e)
            } catch (ignored: Throwable) { com.example.utils.SafeLog.warnHandled("ChatCryptoManager", ignored) }
            throw SecurityException("فشل فك تشفير الرسالة المشفرة (enc::): ${e.message}", e)
        }
    }
}
