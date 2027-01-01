package com.example.utils

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * 🔒 SecureHasher
 * المحرك الموحد الآمن لتشفير والتحقق من كلمة المرور والرموز السرية (PBKDF2WithHmacSHA256)
 * محمي ضد هجمات التوقيت (Timing Attacks) عبر المقارنة الثابتة زمنياً (MessageDigest.isEqual)
 */
object SecureHasher {

    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val VERSION_PREFIX = "pbkdf2_v2"
    internal const val ITERATIONS_PASSWORD = 600_000
    internal const val ITERATIONS_PIN = 210_000
    private const val LEGACY_ITERATIONS_PASSWORD = 12_000
    private const val LEGACY_ITERATIONS_PIN = 10_000
    private const val MIN_SUPPORTED_ITERATIONS = 1_000
    private const val MAX_SUPPORTED_ITERATIONS = 2_000_000
    private const val KEY_LENGTH = 256
    private const val SALT_SIZE = 16

    private val secureRandom = SecureRandom()

    fun generateSalt(): ByteArray {
        val salt = ByteArray(SALT_SIZE)
        secureRandom.nextBytes(salt)
        return salt
    }

    private fun base64Encode(bytes: ByteArray): String = CompatBase64.encodeNoWrap(bytes)

    private fun base64Decode(str: String): ByteArray = CompatBase64.decode(str)

    private fun deriveAndEncode(input: String, salt: ByteArray, iterations: Int): String {
        val effectiveSalt = if (salt.isNotEmpty()) salt else generateSalt()
        val spec = PBEKeySpec(input.toCharArray(), effectiveSalt, iterations, KEY_LENGTH)
        return try {
            val skf = SecretKeyFactory.getInstance(ALGORITHM)
            val hash = skf.generateSecret(spec).encoded
            val saltBase64 = base64Encode(effectiveSalt)
            val hashBase64 = base64Encode(hash)
            "$VERSION_PREFIX:$iterations:$saltBase64:$hashBase64"
        } finally {
            spec.clearPassword()
        }
    }

    fun hashPassword(password: String, salt: ByteArray = generateSalt()): String {
        val cleanPassword = password.trim()
        if (cleanPassword.isEmpty()) return ""
        return deriveAndEncode(cleanPassword, salt, ITERATIONS_PASSWORD)
    }

    private fun verifyWithIterations(input: String, salt: ByteArray, expectedHashBytes: ByteArray, iterations: Int): Boolean {
        if (input.isBlank() || salt.isEmpty() || expectedHashBytes.isEmpty()) return false
        if (iterations !in MIN_SUPPORTED_ITERATIONS..MAX_SUPPORTED_ITERATIONS) return false
        val spec = PBEKeySpec(input.toCharArray(), salt, iterations, KEY_LENGTH)
        return try {
            val skf = SecretKeyFactory.getInstance(ALGORITHM)
            val actualHashBytes = skf.generateSecret(spec).encoded
            MessageDigest.isEqual(actualHashBytes, expectedHashBytes)
        } finally {
            spec.clearPassword()
        }
    }

    private fun verifyStoredHash(trimmedInput: String, trimmedStored: String, legacyOrder: List<Int>): Boolean {
        if (!trimmedStored.contains(":") || trimmedInput == trimmedStored || isHashFormat(trimmedInput)) {
            return false
        }
        return try {
            val parts = trimmedStored.split(":")
            when {
                parts.size == 4 && parts[0] == VERSION_PREFIX -> {
                    val iterations = parts[1].toIntOrNull() ?: return false
                    if (iterations !in MIN_SUPPORTED_ITERATIONS..MAX_SUPPORTED_ITERATIONS) return false
                    if (parts[2].isBlank() || parts[3].isBlank()) return false
                    val salt = base64Decode(parts[2])
                    val expectedHashBytes = base64Decode(parts[3])
                    verifyWithIterations(trimmedInput, salt, expectedHashBytes, iterations)
                }
                parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank() -> {
                    val salt = base64Decode(parts[0])
                    val expectedHashBytes = base64Decode(parts[1])
                    legacyOrder.any { iters ->
                        verifyWithIterations(trimmedInput, salt, expectedHashBytes, iters)
                    }
                }
                else -> false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun verifyPassword(password: String, storedHash: String): Boolean {
        if (password.isBlank() || storedHash.isBlank()) return false
        return verifyStoredHash(
            trimmedInput = password.trim(),
            trimmedStored = storedHash.trim(),
            legacyOrder = listOf(LEGACY_ITERATIONS_PASSWORD, LEGACY_ITERATIONS_PIN)
        )
    }

    fun hashPin(pin: String, salt: ByteArray = generateSalt()): String {
        val cleanPin = pin.trim()
        if (cleanPin.isEmpty()) return ""
        return deriveAndEncode(cleanPin, salt, ITERATIONS_PIN)
    }

    fun verifyPin(pin: String, storedHash: String): Boolean {
        if (pin.isBlank() || storedHash.isBlank()) return false
        return verifyStoredHash(
            trimmedInput = pin.trim(),
            trimmedStored = storedHash.trim(),
            legacyOrder = listOf(LEGACY_ITERATIONS_PIN, LEGACY_ITERATIONS_PASSWORD)
        )
    }

    /**
     * يُرجع true إذا كان الهاش المخزّن قديماً أو بعدد دورات أقل من المعيار الحالي (للهجرة التدريجية عند نجاح الدخول).
     */
    fun needsRehash(storedHash: String, forPin: Boolean = false): Boolean {
        val trimmed = storedHash.trim()
        if (!isValidHash(trimmed)) return false
        val targetIterations = if (forPin) ITERATIONS_PIN else ITERATIONS_PASSWORD
        val parts = trimmed.split(":")
        if (parts.size != 4 || parts[0] != VERSION_PREFIX) return true
        val iterations = parts[1].toIntOrNull() ?: return true
        return iterations < targetIterations
    }

    /**
     * التحقق من أن النص المخزن يمثل تجزئة مشفرة صالحة بصيغة pbkdf2_v2:iters:salt:hash أو salt:hash القديمة
     */
    fun isValidHash(storedHash: String): Boolean {
        val trimmed = storedHash.trim()
        if (!trimmed.contains(":")) return false
        val parts = trimmed.split(":")
        return try {
            when {
                parts.size == 4 && parts[0] == VERSION_PREFIX -> {
                    val iterations = parts[1].toIntOrNull() ?: return false
                    if (iterations !in MIN_SUPPORTED_ITERATIONS..MAX_SUPPORTED_ITERATIONS) return false
                    if (parts[2].isBlank() || parts[3].isBlank()) return false
                    val salt = base64Decode(parts[2])
                    val hash = base64Decode(parts[3])
                    salt.size >= 8 && hash.size >= 16
                }
                parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank() -> {
                    val salt = base64Decode(parts[0])
                    val hash = base64Decode(parts[1])
                    salt.size >= 8 && hash.size >= 16
                }
                else -> false
            }
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * يتحقق مما إذا كانت السلسلة المدخلة تبدو كـ Hash مشفر (PBKDF2 أو BCrypt أو SHA-256 Hex) لمنع هجمات Pass-the-Hash
     */
    fun isHashFormat(candidate: String): Boolean {
        val trimmed = candidate.trim()
        if (trimmed.isEmpty()) return false
        if (isValidHash(trimmed)) return true
        if (trimmed.startsWith("$2a$") || trimmed.startsWith("$2b$") || trimmed.startsWith("$2y$")) return true
        if (trimmed.startsWith("pbkdf2:") || trimmed.startsWith("$VERSION_PREFIX:")) return true
        if (trimmed.length == 64 && trimmed.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return true
        return false
    }
}
