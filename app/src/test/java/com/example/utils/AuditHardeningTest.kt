package com.example.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class AuditHardeningTest {

    @Test
    fun `ConflictResolver ignores identical version and timestamp even when maps are non-empty`() {
        val resolver = ConflictResolver()
        val local = mapOf("name" to "A", "updatedAt" to 1000L)
        val cloud = mapOf("name" to "B", "updatedAt" to 1000L)
        assertNull(resolver.detectConflicts("e1", "STORE", local, cloud, localVer = 2, cloudVer = 2))
    }

    @Test
    fun `ConflictResolver flags conflict when version or updatedAt differs`() {
        val resolver = ConflictResolver()
        val local = mapOf("name" to "A", "updatedAt" to 1000L)
        val cloudSameTime = mapOf("name" to "B", "updatedAt" to 1000L)
        val cloudNewerTime = mapOf("name" to "B", "updatedAt" to 2000L)

        assertNotNull(resolver.detectConflicts("e1", "STORE", local, cloudSameTime, localVer = 1, cloudVer = 2))
        assertNotNull(resolver.detectConflicts("e2", "STORE", local, cloudNewerTime, localVer = 1, cloudVer = 1))
    }

    @Test
    fun `GroupStore extractToken accepts valid 24-char token and rejects malformed links`() {
        val validToken = "AbCdEfGhIjKlMnOpQrSt12_-"
        assertEquals(validToken, GroupStore.extractToken(validToken))
        assertEquals(validToken, GroupStore.extractToken("alyemen://track/$validToken?src=wa#top"))
        assertEquals("", GroupStore.extractToken("alyemen://track/short"))
        assertEquals("", GroupStore.extractToken("alyemen://track/../../etc/passwd"))
        assertEquals("", GroupStore.extractToken("not-a-valid-token!@#"))
    }

    @Test
    fun `SecureHasher v2 hashes meet OWASP iterations and reject crafted excessive counts`() {
        val salt = ByteArray(16) { it.toByte() }
        val passHash = SecureHasher.hashPassword("StrongYemen#2027", salt)
        assertTrue(passHash.startsWith("pbkdf2_v2:600000:"))
        assertTrue(SecureHasher.isValidHash(passHash))
        assertFalse(SecureHasher.needsRehash(passHash, forPin = false))
        assertTrue(SecureHasher.verifyPassword("StrongYemen#2027", passHash))
        assertFalse(SecureHasher.verifyPassword("WrongPass", passHash))

        val pinHash = SecureHasher.hashPin("7410", salt)
        assertTrue(pinHash.startsWith("pbkdf2_v2:210000:"))
        assertTrue(SecureHasher.isValidHash(pinHash))
        assertFalse(SecureHasher.needsRehash(pinHash, forPin = true))
        assertTrue(SecureHasher.verifyPin("7410", pinHash))
        assertFalse(SecureHasher.verifyPin("0000", pinHash))

        val craftedDosHash = "pbkdf2_v2:999999999:${CompatBase64.encodeNoWrap(salt)}:${CompatBase64.encodeNoWrap(ByteArray(32))}"
        assertFalse(SecureHasher.isValidHash(craftedDosHash))
        assertFalse(SecureHasher.verifyPassword("any", craftedDosHash))
    }

    @Test
    fun `SecureHasher remains backwards compatible with legacy hashes and marks them for rehash`() {
        val salt = ByteArray(16) { (it + 7).toByte() }
        val specPass = PBEKeySpec("LegacyPass#1".toCharArray(), salt, 12_000, 256)
        val legacyPassBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(specPass).encoded
        specPass.clearPassword()
        val legacyPassHash = "${CompatBase64.encodeNoWrap(salt)}:${CompatBase64.encodeNoWrap(legacyPassBytes)}"

        assertTrue(SecureHasher.isValidHash(legacyPassHash))
        assertTrue(SecureHasher.needsRehash(legacyPassHash, forPin = false))
        assertTrue(SecureHasher.verifyPassword("LegacyPass#1", legacyPassHash))
        assertFalse(SecureHasher.verifyPassword("WrongLegacy", legacyPassHash))

        val specPin = PBEKeySpec("5678".toCharArray(), salt, 10_000, 256)
        val legacyPinBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(specPin).encoded
        specPin.clearPassword()
        val legacyPinHash = "${CompatBase64.encodeNoWrap(salt)}:${CompatBase64.encodeNoWrap(legacyPinBytes)}"

        assertTrue(SecureHasher.needsRehash(legacyPinHash, forPin = true))
        assertTrue(SecureHasher.verifyPin("5678", legacyPinHash))
        assertFalse(SecureHasher.verifyPin("9999", legacyPinHash))
    }

    @Test
    fun `ChatCryptoManager decrypts safely after clearing sensitive key caches`() {
        val roomKey = "channel_audit_hardening_2027"
        val plain = "رسالة اختبار آمنة"
        val encrypted = ChatCryptoManager.encrypt(plain, roomKey)
        ChatCryptoManager.clearSensitiveKeyCaches()
        val decrypted = ChatCryptoManager.decrypt(encrypted, roomKey)
        assertEquals(plain, decrypted)
    }
}
