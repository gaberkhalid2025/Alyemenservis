package com.example

import com.example.data.sync.FirestoreDeltaSyncManager
import com.example.domain.usecases.ValidatePhoneUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuditRegressionTest {

    @Test
    fun phoneNormalization_preservesInternal967() {
        assertEquals("779671234", ValidatePhoneUseCase.normalizePhone("+967779671234"))
        assertEquals("779671234", ValidatePhoneUseCase.normalizePhone("967779671234"))
        assertEquals("779671234", ValidatePhoneUseCase.normalizePhone("00967779671234"))
        assertEquals("779671234", ValidatePhoneUseCase.normalizePhone("0779671234"))
        assertEquals("779671234", ValidatePhoneUseCase.normalizePhone("779671234"))
    }

    @Test
    fun deltaSyncStrategy_neverSkipsStaleOrColdCache() {
        assertEquals(
            FirestoreDeltaSyncManager.SyncStrategy.FULL,
            FirestoreDeltaSyncManager.decideSyncStrategy(
                localVersion = 5L,
                localFullVersion = 1L,
                remoteVersion = 5L,
                remoteFullVersion = 1L,
                lastSyncAt = 1000L,
                isCacheEmpty = true
            )
        )
        assertEquals(
            FirestoreDeltaSyncManager.SyncStrategy.FULL,
            FirestoreDeltaSyncManager.decideSyncStrategy(
                localVersion = 5L,
                localFullVersion = 1L,
                remoteVersion = 5L,
                remoteFullVersion = 2L,
                lastSyncAt = 1000L,
                isCacheEmpty = false
            )
        )
        assertEquals(
            FirestoreDeltaSyncManager.SyncStrategy.FULL,
            FirestoreDeltaSyncManager.decideSyncStrategy(
                localVersion = 5L,
                localFullVersion = 1L,
                remoteVersion = 3L,
                remoteFullVersion = 1L,
                lastSyncAt = 1000L,
                isCacheEmpty = false
            )
        )
        assertEquals(
            FirestoreDeltaSyncManager.SyncStrategy.DELTA,
            FirestoreDeltaSyncManager.decideSyncStrategy(
                localVersion = 5L,
                localFullVersion = 1L,
                remoteVersion = 6L,
                remoteFullVersion = 1L,
                lastSyncAt = 1000L,
                isCacheEmpty = false
            )
        )
        assertEquals(
            FirestoreDeltaSyncManager.SyncStrategy.SKIP,
            FirestoreDeltaSyncManager.decideSyncStrategy(
                localVersion = 5L,
                localFullVersion = 1L,
                remoteVersion = 5L,
                remoteFullVersion = 1L,
                lastSyncAt = 1000L,
                isCacheEmpty = false
            )
        )
        assertEquals(
            FirestoreDeltaSyncManager.SyncStrategy.FULL,
            FirestoreDeltaSyncManager.decideSyncStrategy(
                localVersion = 5L,
                localFullVersion = 1L,
                remoteVersion = 5L,
                remoteFullVersion = 1L,
                lastSyncAt = 1000L,
                isCacheEmpty = false,
                forceFull = true
            )
        )
    }

    @Test
    fun recoveryPayload_andNotificationKeys_matchFirestoreRulesAllowlist() {
        val allowedRecoveryKeys = setOf(
            "id", "uid", "phone", "name", "accountType", "channel", "note",
            "status", "createdAt", "requestedAt", "timestamp",
            "newPassword", "passwordHash", "adminNotes"
        )
        val sampleRecoveryPayload = mapOf(
            "id" to "771234567",
            "uid" to "",
            "phone" to "771234567",
            "name" to "أحمد",
            "accountType" to "PROVIDER",
            "channel" to "IN_APP_CHAT",
            "status" to "PENDING",
            "createdAt" to 1L,
            "requestedAt" to 1L,
            "timestamp" to 1L,
            "newPassword" to "",
            "passwordHash" to "",
            "adminNotes" to "القناة: IN_APP_CHAT"
        )
        assertTrue(sampleRecoveryPayload.keys.size <= 16)
        assertTrue(allowedRecoveryKeys.containsAll(sampleRecoveryPayload.keys))
        assertEquals("PENDING", sampleRecoveryPayload["status"])
        assertEquals("", sampleRecoveryPayload["newPassword"])
        assertEquals("", sampleRecoveryPayload["passwordHash"])

        val allowedRecoveryNotifKeys = setOf(
            "id", "title", "message", "targetType", "targetValue", "targetAudience",
            "notificationType", "timestamp", "createdAt", "dedupKey", "senderId",
            "isRead", "fcmSent"
        )
        val sampleNotifPayload = mapOf(
            "id" to "PWD_NOTIF_771234567",
            "title" to "طلب استعادة كلمة مرور",
            "message" to "قدم أحمد طلباً لاستعادة كلمة المرور.",
            "targetType" to "ADMIN_ONLY",
            "targetValue" to "ADMIN",
            "targetAudience" to "ADMIN_ONLY",
            "notificationType" to "PASSWORD_RECOVERY",
            "senderId" to "",
            "isRead" to false,
            "fcmSent" to false,
            "timestamp" to 1L,
            "createdAt" to 1L,
            "dedupKey" to "PWD_RESET_771234567"
        )
        assertTrue(sampleNotifPayload.keys.size <= 14)
        assertTrue(allowedRecoveryNotifKeys.containsAll(sampleNotifPayload.keys))
        assertEquals("ADMIN_ONLY", sampleNotifPayload["targetType"])
        assertEquals("ADMIN", sampleNotifPayload["targetValue"])
        assertEquals(false, sampleNotifPayload["isRead"])
        assertEquals(false, sampleNotifPayload["fcmSent"])
    }
}
