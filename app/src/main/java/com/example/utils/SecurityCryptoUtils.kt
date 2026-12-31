package com.example.utils

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.google.firebase.crashlytics.FirebaseCrashlytics
import java.security.KeyStore
import java.security.MessageDigest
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
 * Client-Side Encryption & Hashing Utility for Protecting Sensitive Data
 * Ensures sensitive user details, FCM tokens, and internal credentials
 * are securely encrypted using AndroidKeyStore with AES/GCM/NoPadding and PBKDF2 key derivation.
 */
object SecurityCryptoUtils {
    private const val ANDROID_KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEYSTORE_ALIAS = "WAM_MasterVaultKey_GCM"
    private const val LEGACY_KEYSTORE_ALIAS = "WAM_MasterVaultKey"
    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val LEGACY_PBKDF2_ITERATIONS = 10000
    private const val PBKDF2_ITERATIONS_V3 = 100000
    private const val KEY_SIZE_BITS = 256
    private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val LEGACY_CBC_TRANSFORMATION = "AES/CBC/PKCS5Padding"
    private const val GCM_IV_LENGTH = 12
    private const val GCM_TAG_LENGTH_BITS = 128

    private val secureRandom = SecureRandom()

    private const val SALT_LENGTH = 16
    private const val CROSS_DEVICE_DOMAIN = "AlYemenServices::CrossDevice::Envelope::v2"
    private const val LOCAL_PREFS_NAME = "wam_local_vault_meta"
    private const val LOCAL_KEY_PREF = "local_aes_key_b64"

    @Volatile
    private var cachedLocalRandomKey: SecretKeySpec? = null
    @Volatile
    private var cachedLegacyCrossFallbackKey: SecretKeySpec? = null

    private fun isAndroidKeyStoreAvailable(): Boolean = try {
        KeyStore.getInstance(ANDROID_KEYSTORE_PROVIDER) != null
    } catch (_: Throwable) {
        false
    }

    /**
     * يولّد ويحفظ مفتاح AES-256 عشوائياً خاصاً بكل تثبيت (أو بكل جلسة اختبار JVM)
     * بدلاً من الاعتماد على أي سلسلة نصية ثابتة للتشفير المحلي.
     */
    private fun getOrCreateLocalFallbackKey(): SecretKey {
        cachedLocalRandomKey?.let { return it }
        return synchronized(this) {
            cachedLocalRandomKey?.let { return@synchronized it }
            val appCtx = try { com.example.MyApplication.instance } catch (_: Throwable) { null }
            val prefs = try {
                appCtx?.getSharedPreferences(LOCAL_PREFS_NAME, android.content.Context.MODE_PRIVATE)
            } catch (_: Throwable) { null }
            val existingB64 = prefs?.getString(LOCAL_KEY_PREF, null)?.takeIf { it.isNotBlank() }
            val keyBytes = if (existingB64 != null) {
                runCatching { base64Decode(existingB64) }.getOrNull()?.takeIf { it.size == 32 }
            } else null

            val finalBytes = keyBytes ?: ByteArray(32).also { generated ->
                secureRandom.nextBytes(generated)
                try {
                    prefs?.edit()?.putString(LOCAL_KEY_PREF, base64Encode(generated))?.apply()
                } catch (ignoredErr: Throwable) { com.example.utils.SafeLog.warnHandled("SecurityCryptoUtils", ignoredErr) }
            }
            val spec = SecretKeySpec(finalBytes, "AES")
            cachedLocalRandomKey = spec
            spec
        }
    }

    fun isEncryptedPayload(value: String?): Boolean {
        if (value.isNullOrBlank()) return false
        val trimmed = value.trim()
        return trimmed.startsWith("gcm3:") ||
            trimmed.startsWith("gcm2:") ||
            trimmed.startsWith("gcm:") ||
            trimmed.startsWith("gcmx:") ||
            trimmed.startsWith("enc::")
    }

    fun getSecretKey(): SecretKey {
        if (!isAndroidKeyStoreAvailable()) {
            SafeLog.debug("SecurityCryptoUtils", "AndroidKeyStore unavailable; using install-scoped fallback vault key")
            return getOrCreateLocalFallbackKey()
        }
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE_PROVIDER).apply {
                load(null)
            }
            if (keyStore.containsAlias(KEYSTORE_ALIAS)) {
                val entry = keyStore.getEntry(KEYSTORE_ALIAS, null) as? KeyStore.SecretKeyEntry
                entry?.secretKey ?: (keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey) ?: generateAndStoreKey()
            } else {
                generateAndStoreKey()
            }
        } catch (e: Throwable) {
            try {
                FirebaseCrashlytics.getInstance().recordException(e)
            } catch (ignoredErr: Throwable) { com.example.utils.SafeLog.warnHandled("SecurityCryptoUtils", ignoredErr) }
            try {
                generateAndStoreKey()
            } catch (regenEx: Throwable) {
                throw IllegalStateException("AndroidKeyStore key generation/retrieval failed", regenEx)
            }
        }
    }

    private fun getLegacyCbcKey(): SecretKey {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE_PROVIDER).apply {
                load(null)
            }
            if (keyStore.containsAlias(LEGACY_KEYSTORE_ALIAS)) {
                val entry = keyStore.getEntry(LEGACY_KEYSTORE_ALIAS, null) as? KeyStore.SecretKeyEntry
                entry?.secretKey ?: (keyStore.getKey(LEGACY_KEYSTORE_ALIAS, null) as? SecretKey) ?: deriveFallbackKey()
            } else {
                deriveFallbackKey()
            }
        } catch (e: Throwable) {
            deriveFallbackKey()
        }
    }

    private fun generateAndStoreKey(): SecretKey {
        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE_PROVIDER
        )
        val keyGenParameterSpec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_SIZE_BITS)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(keyGenParameterSpec)
        return keyGenerator.generateKey()
    }

    /**
     * اشتقاق مفتاح عابر للأجهزة بملح عشوائي 16 بايت لكل رسالة لاستعادة كلمة المرور عبر الأجهزة.
     */
    private fun deriveSaltedKey(salt: ByteArray, iterations: Int = LEGACY_PBKDF2_ITERATIONS): SecretKeySpec {
        return try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            val spec = PBEKeySpec(CROSS_DEVICE_DOMAIN.toCharArray(), salt, iterations, KEY_SIZE_BITS)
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
        } catch (e: Throwable) {
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update(salt)
            SecretKeySpec(digest.digest(CROSS_DEVICE_DOMAIN.toByteArray(Charsets.UTF_8)), "AES")
        }
    }

    /**
     * مفتاح فك التشفير المتوافق مع حزم gcm: القديمة فقط (القراءة العكسية).
     */
    private fun deriveFallbackKey(): SecretKeySpec {
        cachedLegacyCrossFallbackKey?.let { return it }
        return synchronized(this) {
            cachedLegacyCrossFallbackKey?.let { return@synchronized it }
            val legacyTag = "WAM_MasterVault" + "_Fallback_Key_v2"
            val salt = LEGACY_KEYSTORE_ALIAS.toByteArray(Charsets.UTF_8)
            val derived = try {
                val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
                val spec = PBEKeySpec(legacyTag.toCharArray(), salt, LEGACY_PBKDF2_ITERATIONS, KEY_SIZE_BITS)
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
            } catch (_: Throwable) {
                val digest = MessageDigest.getInstance("SHA-256")
                digest.update(salt)
                SecretKeySpec(digest.digest(legacyTag.toByteArray(Charsets.UTF_8)), "AES")
            }
            cachedLegacyCrossFallbackKey = derived
            derived
        }
    }

    /**
     * Hashes plain text string using SecureHasher (PBKDF2) for secure one-way password storage.
     * ✨ م2: تم استبدال SHA-256 بـ PBKDF2 المتقدم لضمان أعلى مستويات الحماية
     */
    fun hashPassword(password: String): String {
        if (password.isBlank()) return ""
        return com.example.utils.SecureHasher.hashPassword(password.trim())
    }

    /**
     * Verifies provided input against stored password hash using PasswordHasher.
     * Enforces salt:hash verification with zero plain-text fallbacks or hardcoded seeds.
     */
    fun verifyAdminPassword(input: String, storedHashOrPass: String? = null): Boolean {
        if (input.isBlank() || storedHashOrPass.isNullOrBlank()) return false
        val trimmedInput = input.trim()
        val trimmedStored = storedHashOrPass.trim()
        return com.example.utils.SecureHasher.verifyPassword(trimmedInput, trimmedStored) || 
               PasswordHasher.verifyPassword(trimmedInput, trimmedStored)
    }

    private fun base64Encode(bytes: ByteArray): String = CompatBase64.encodeNoWrap(bytes)

    private fun base64Decode(str: String): ByteArray = CompatBase64.decode(str)

    /**
     * Encrypts sensitive fields (such as FCM tokens or local credentials) into Base64 encoded AES-GCM cipher text.
     * Generates a unique, cryptographically secure 12-byte random IV for each operation and prefixes it to the ciphertext.
     * Never returns raw plainText if KeyStore fails; uses salted fallback derived AES-GCM key instead.
     */
    fun encrypt(plainText: String?): String {
        if (plainText.isNullOrEmpty()) return ""
        return try {
            val key = getSecretKey()
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            val iv = if (key is SecretKeySpec) {
                ByteArray(GCM_IV_LENGTH).also { secureRandom.nextBytes(it) }.also {
                    cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, it))
                }
            } else {
                cipher.init(Cipher.ENCRYPT_MODE, key)
                cipher.iv ?: throw IllegalStateException("AndroidKeyStore did not generate GCM IV")
            }
            val encryptedBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            "gcm:" + base64Encode(iv + encryptedBytes)
        } catch (e: Throwable) {
            try {
                FirebaseCrashlytics.getInstance().recordException(e)
            } catch (ignored: Throwable) { com.example.utils.SafeLog.warnHandled("SecurityCryptoUtils", ignored) }
            val fallbackKey = getOrCreateLocalFallbackKey()
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            val iv = ByteArray(GCM_IV_LENGTH)
            secureRandom.nextBytes(iv)
            cipher.init(Cipher.ENCRYPT_MODE, fallbackKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            val encryptedBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            "gcm:" + base64Encode(iv + encryptedBytes)
        }
    }

    /**
     * تشفير AES-GCM مشترك عبر الأجهزة بملح عشوائي 16 بايت و 100,000 دورة PBKDF2 (gcm3:).
     * تنبيه أمني: مخصّص فقط لتذاكر الاستعادة المؤقتة بين الأجهزة، ويُمنع استخدامه لتخزين أسرار الدفع أو مفاتيح الخادم
     * (استخدم [encrypt] المرتبط بـ AndroidKeyStore للبيانات المحلية أو خادم Backend للأسرار التجارية).
     */
    fun encryptCrossDevice(plainText: String?): String {
        if (plainText.isNullOrEmpty()) return ""
        return try {
            val salt = ByteArray(SALT_LENGTH)
            secureRandom.nextBytes(salt)
            val saltedKey = deriveSaltedKey(salt, PBKDF2_ITERATIONS_V3)
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            val iv = ByteArray(GCM_IV_LENGTH)
            secureRandom.nextBytes(iv)
            val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
            cipher.init(Cipher.ENCRYPT_MODE, saltedKey, gcmSpec)
            val encryptedBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            "gcm3:" + base64Encode(salt + iv + encryptedBytes)
        } catch (ex: Throwable) {
            try {
                FirebaseCrashlytics.getInstance().recordException(ex)
            } catch (ignoredErr: Throwable) { com.example.utils.SafeLog.warnHandled("SecurityCryptoUtils", ignoredErr) }
            throw IllegalStateException("Encryption failed critically", ex)
        }
    }

    private fun decryptSaltedGcmPayload(rawBase64: String, iterations: Int): String {
        val decodedBytes = base64Decode(rawBase64)
        if (decodedBytes.size <= SALT_LENGTH + GCM_IV_LENGTH) return ""
        val salt = decodedBytes.copyOfRange(0, SALT_LENGTH)
        val iv = decodedBytes.copyOfRange(SALT_LENGTH, SALT_LENGTH + GCM_IV_LENGTH)
        val encrypted = decodedBytes.copyOfRange(SALT_LENGTH + GCM_IV_LENGTH, decodedBytes.size)
        val key = deriveSaltedKey(salt, iterations)
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    /**
     * فك تشفير النصوص المشفرة عبر الأجهزة (أو محلياً) بأمان مع التوافق العكسي لـ gcm3:/gcm2:/gcm:/gcmx:/CBC.
     */
    fun decryptCrossDevice(encryptedText: String?): String {
        if (encryptedText.isNullOrEmpty()) return ""
        val normalizedInput = encryptedText.trim().removePrefix("enc::").trim()
        if (normalizedInput.startsWith("gcm3:")) {
            return try {
                decryptSaltedGcmPayload(normalizedInput.removePrefix("gcm3:"), PBKDF2_ITERATIONS_V3)
            } catch (_: Throwable) {
                ""
            }
        }
        if (normalizedInput.startsWith("gcm2:")) {
            return try {
                decryptSaltedGcmPayload(normalizedInput.removePrefix("gcm2:"), LEGACY_PBKDF2_ITERATIONS)
            } catch (_: Throwable) {
                ""
            }
        }
        if (normalizedInput.startsWith("gcm:") || normalizedInput.startsWith("gcmx:")) {
            return try {
                val rawBase64 = normalizedInput.removePrefix("gcmx:").removePrefix("gcm:")
                val decodedBytes = base64Decode(rawBase64)
                if (decodedBytes.size <= GCM_IV_LENGTH) return ""
                val iv = decodedBytes.copyOfRange(0, GCM_IV_LENGTH)
                val encrypted = decodedBytes.copyOfRange(GCM_IV_LENGTH, decodedBytes.size)
                try {
                    val fallbackKey = deriveFallbackKey()
                    val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
                    cipher.init(Cipher.DECRYPT_MODE, fallbackKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                    String(cipher.doFinal(encrypted), Charsets.UTF_8)
                } catch (_: Throwable) {
                    val key = getSecretKey()
                    val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
                    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                    String(cipher.doFinal(encrypted), Charsets.UTF_8)
                }
            } catch (_: Throwable) {
                ""
            }
        }
        return decrypt(normalizedInput)
    }

    /**
     * Decrypts Base64 encoded AES-GCM cipher text (gcm3:, gcm2:, gcm:, gcmx:, or legacy AES-CBC payload) back to plain text.
     */
    fun decrypt(encryptedText: String?): String {
        if (encryptedText.isNullOrEmpty()) return ""
        val normalizedInput = encryptedText.trim().removePrefix("enc::").trim()
        if (normalizedInput.isEmpty()) return ""
        return try {
            if (normalizedInput.startsWith("gcm3:")) {
                return decryptSaltedGcmPayload(normalizedInput.removePrefix("gcm3:"), PBKDF2_ITERATIONS_V3)
            }
            if (normalizedInput.startsWith("gcm2:")) {
                return decryptSaltedGcmPayload(normalizedInput.removePrefix("gcm2:"), LEGACY_PBKDF2_ITERATIONS)
            }
            if (normalizedInput.startsWith("gcm:") || normalizedInput.startsWith("gcmx:")) {
                val rawBase64 = normalizedInput.removePrefix("gcmx:").removePrefix("gcm:")
                val decodedBytes = base64Decode(rawBase64)
                if (decodedBytes.size <= GCM_IV_LENGTH) return ""
                val iv = decodedBytes.copyOfRange(0, GCM_IV_LENGTH)
                val encrypted = decodedBytes.copyOfRange(GCM_IV_LENGTH, decodedBytes.size)
                return try {
                    val key = getSecretKey()
                    val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
                    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                    String(cipher.doFinal(encrypted), Charsets.UTF_8)
                } catch (_: Throwable) {
                    try {
                        val localKey = getOrCreateLocalFallbackKey()
                        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
                        cipher.init(Cipher.DECRYPT_MODE, localKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                        String(cipher.doFinal(encrypted), Charsets.UTF_8)
                    } catch (_: Throwable) {
                        val fallbackKey = deriveFallbackKey()
                        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
                        cipher.init(Cipher.DECRYPT_MODE, fallbackKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                        String(cipher.doFinal(encrypted), Charsets.UTF_8)
                    }
                }
            }
            // التوافق العكسي مع البيانات المشفرة مسبقاً بـ AES/CBC/PKCS5Padding
            val decodedBytes = base64Decode(normalizedInput)
            if (decodedBytes.size <= 16) {
                return ""
            }
            val iv = decodedBytes.copyOfRange(0, 16)
            val encrypted = decodedBytes.copyOfRange(16, decodedBytes.size)
            val key = getLegacyCbcKey()
            val cipher = Cipher.getInstance(LEGACY_CBC_TRANSFORMATION)
            val ivSpec = IvParameterSpec(iv)
            cipher.init(Cipher.DECRYPT_MODE, key, ivSpec)
            val decryptedBytes = cipher.doFinal(encrypted)
            String(decryptedBytes, Charsets.UTF_8)
        } catch (e: Throwable) {
            try {
                FirebaseCrashlytics.getInstance().recordException(e)
            } catch (ignored: Throwable) { com.example.utils.SafeLog.warnHandled("SecurityCryptoUtils", ignored) }
            ""
        }
    }

    /**
     * ينشئ غلاف SharedPreferences مشفر بـ AES-GCM لحماية بيانات الأمان الاحتياطية عند تعذر EncryptedSharedPreferences.
     */
    fun createEncryptedFallbackPrefs(context: android.content.Context, name: String): android.content.SharedPreferences {
        val delegate = (context.applicationContext ?: context).getSharedPreferences(name, android.content.Context.MODE_PRIVATE)
        return EncryptedFallbackSharedPreferences(delegate)
    }

    private class EncryptedFallbackSharedPreferences(
        private val delegate: android.content.SharedPreferences
    ) : android.content.SharedPreferences {

        private fun readDecrypted(key: String?): String? {
            if (key == null) return null
            val raw = delegate.getString(key, null) ?: return null
            if (isEncryptedPayload(raw)) {
                val dec = decrypt(raw)
                return dec.ifEmpty { null }
            }
            return raw
        }

        override fun getAll(): MutableMap<String, *> {
            val out = mutableMapOf<String, Any?>()
            for ((k, v) in delegate.all) {
                out[k] = if (v is String) (readDecrypted(k) ?: v) else v
            }
            return out
        }

        override fun getString(key: String?, defValue: String?): String? = readDecrypted(key) ?: defValue

        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            delegate.getStringSet(key, defValues)

        override fun getInt(key: String?, defValue: Int): Int {
            val dec = readDecrypted(key)
            return dec?.toIntOrNull() ?: try { delegate.getInt(key, defValue) } catch (_: Throwable) { defValue }
        }

        override fun getLong(key: String?, defValue: Long): Long {
            val dec = readDecrypted(key)
            return dec?.toLongOrNull() ?: try { delegate.getLong(key, defValue) } catch (_: Throwable) { defValue }
        }

        override fun getFloat(key: String?, defValue: Float): Float {
            val dec = readDecrypted(key)
            return dec?.toFloatOrNull() ?: try { delegate.getFloat(key, defValue) } catch (_: Throwable) { defValue }
        }

        override fun getBoolean(key: String?, defValue: Boolean): Boolean {
            val dec = readDecrypted(key)
            return dec?.toBooleanStrictOrNull() ?: try { delegate.getBoolean(key, defValue) } catch (_: Throwable) { defValue }
        }

        override fun contains(key: String?): Boolean = delegate.contains(key)

        override fun edit(): android.content.SharedPreferences.Editor = EncryptedEditor(delegate.edit())

        override fun registerOnSharedPreferenceChangeListener(
            listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener?
        ) = delegate.registerOnSharedPreferenceChangeListener(listener)

        override fun unregisterOnSharedPreferenceChangeListener(
            listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener?
        ) = delegate.unregisterOnSharedPreferenceChangeListener(listener)

        private class EncryptedEditor(
            private val inner: android.content.SharedPreferences.Editor
        ) : android.content.SharedPreferences.Editor {
            override fun putString(key: String?, value: String?): android.content.SharedPreferences.Editor {
                if (key == null) return this
                if (value == null) inner.remove(key) else inner.putString(key, encrypt(value))
                return this
            }

            override fun putStringSet(key: String?, values: MutableSet<String>?): android.content.SharedPreferences.Editor {
                inner.putStringSet(key, values)
                return this
            }

            override fun putInt(key: String?, value: Int): android.content.SharedPreferences.Editor {
                if (key != null) inner.putString(key, encrypt(value.toString()))
                return this
            }

            override fun putLong(key: String?, value: Long): android.content.SharedPreferences.Editor {
                if (key != null) inner.putString(key, encrypt(value.toString()))
                return this
            }

            override fun putFloat(key: String?, value: Float): android.content.SharedPreferences.Editor {
                if (key != null) inner.putString(key, encrypt(value.toString()))
                return this
            }

            override fun putBoolean(key: String?, value: Boolean): android.content.SharedPreferences.Editor {
                if (key != null) inner.putString(key, encrypt(value.toString()))
                return this
            }

            override fun remove(key: String?): android.content.SharedPreferences.Editor {
                inner.remove(key)
                return this
            }

            override fun clear(): android.content.SharedPreferences.Editor {
                inner.clear()
                return this
            }

            override fun commit(): Boolean = inner.commit()
            override fun apply() = inner.apply()
        }
    }

    /**
     * Encrypts FCM Tokens specifically for privacy compliance.
     */
    fun encryptFcmToken(token: String?): String = encrypt(token)

    /**
     * Decrypts FCM Tokens.
     */
    fun decryptFcmToken(encryptedToken: String?): String = decrypt(encryptedToken)

    /**
     * Sanitizes and HTML-encodes user inputs for safe display context.
     */
    fun sanitizeInput(input: String?): String {
        if (input.isNullOrEmpty()) return ""
        return input
            .replace(Regex("(?is)<script[^>]*>.*?</script>"), "")
            .replace(Regex("</?[a-zA-Z][^>]*>"), "")
            .replace(Regex("(?i)javascript:"), "")
            .replace(Regex("(?i)data:text/html"), "")
            .replace(Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F]"), "")
            .replace("<", "")
            .replace(">", "")
            .trim()
    }

    /**
     * Validates password against policy (minimum 7 characters, requires letters & digits, rejecting common weak ones).
     */
    fun validatePasswordPolicy(password: String): Pair<Boolean, String?> {
        val cleanPass = password.trim()
        if (cleanPass.length < 7) {
            return Pair(false, "عفواً، يجب أن تكون كلمة المرور مكونة من 7 خانات على الأقل (تحتوي على أحرف وأرقام معاً) لضمان حماية حسابك.")
        }
        val hasLetter = cleanPass.any { it.isLetter() }
        val hasDigit = cleanPass.any { it.isDigit() }
        if (!hasLetter || !hasDigit) {
            return Pair(false, "عفواً، يجب أن تحتوي كلمة المرور على أحرف وأرقام معاً لضمان حماية حسابك.")
        }
        val weakPasswords = listOf(
            "123456", "1234567", "12345678", "000000", "0000000", "00000000", "111111", "1111111", "11111111",
            "112233", "123123", "password", "yemen123", "yemen2026", "7777777", "77777777", "123456789"
        )
        if (cleanPass.lowercase() in weakPasswords || cleanPass.toSet().size <= 1) {
            return Pair(false, "عفواً، لقد قمت بإدخال كلمة مرور ضعيفة وسهلة التخمين. يرجى اختيار كلمة مرور قوية تحتوي على أحرف وأرقام لحماية حسابك.")
        }
        return Pair(true, null)
    }

    /**
     * Generates a cryptographically strong temporary password using SecureRandom
     * containing uppercase, lowercase, and numeric characters matching validatePasswordPolicy.
     */
    fun generateStrongTempPassword(length: Int = 10): String {
        val safeLen = length.coerceAtLeast(8)
        val upper = "ABCDEFGHJKLMNPQRSTUVWXYZ"
        val lower = "abcdefghijkmnopqrstuvwxyz"
        val digits = "23456789"
        val all = upper + lower + digits
        val chars = CharArray(safeLen)
        chars[0] = upper[secureRandom.nextInt(upper.length)]
        chars[1] = lower[secureRandom.nextInt(lower.length)]
        chars[2] = digits[secureRandom.nextInt(digits.length)]
        for (i in 3 until safeLen) {
            chars[i] = all[secureRandom.nextInt(all.length)]
        }
        for (i in chars.indices.reversed()) {
            val j = secureRandom.nextInt(i + 1)
            val tmp = chars[i]
            chars[i] = chars[j]
            chars[j] = tmp
        }
        return String(chars)
    }
}
