package com.example

import com.example.data.AdminSettingsEntity
import com.example.data.CouponEntity
import com.example.data.JobEntity
import com.example.data.NotificationEntity
import com.example.data.ProviderEntity
import com.example.data.sync.FirestoreDeltaSyncManager
import com.example.data.sync.FirestoreDeltaSyncManager.SyncStrategy
import com.example.domain.usecases.ValidatePhoneUseCase
import com.example.ui.screens.notifications.NotificationAudienceFilter
import com.example.utils.AssistantDirectorySnapshot
import com.example.utils.LocalGuideBrain
import org.junit.Assert.*
import org.junit.Test

/**
 * Unit tests covering Firebase Spark delta-sync strategy, notification audience isolation,
 * AI assistant Yemeni dialect & job matching, and Yemeni phone/coupon validation.
 */
class ModuleAuditAndQuotaUnitTest {

    @Test
    fun deltaSyncStrategy_selectsSkipDeltaAndFullAccurately() {
        assertEquals(
            SyncStrategy.SKIP,
            FirestoreDeltaSyncManager.decideSyncStrategy(
                localVersion = 5L,
                localFullVersion = 2L,
                remoteVersion = 5L,
                remoteFullVersion = 2L,
                lastSyncAt = 1_700_000_000_000L,
                isCacheEmpty = false
            )
        )

        assertEquals(
            SyncStrategy.DELTA,
            FirestoreDeltaSyncManager.decideSyncStrategy(
                localVersion = 5L,
                localFullVersion = 2L,
                remoteVersion = 7L,
                remoteFullVersion = 2L,
                lastSyncAt = 1_700_000_000_000L,
                isCacheEmpty = false
            )
        )

        assertEquals(
            SyncStrategy.FULL,
            FirestoreDeltaSyncManager.decideSyncStrategy(
                localVersion = 5L,
                localFullVersion = 2L,
                remoteVersion = 5L,
                remoteFullVersion = 3L,
                lastSyncAt = 1_700_000_000_000L,
                isCacheEmpty = false
            )
        )

        assertEquals(
            SyncStrategy.FULL,
            FirestoreDeltaSyncManager.decideSyncStrategy(
                localVersion = 5L,
                localFullVersion = 2L,
                remoteVersion = 5L,
                remoteFullVersion = 2L,
                lastSyncAt = 1_700_000_000_000L,
                isCacheEmpty = true
            )
        )
    }

    @Test
    fun deltaSyncMerge_upsertsUpdatedRecordsAndPreservesUntouched() {
        val existing = listOf(
            ProviderEntity(id = "p1", name = "أحمد", updatedAt = 100L),
            ProviderEntity(id = "p2", name = "سالم", updatedAt = 100L)
        )
        val deltas = listOf(
            ProviderEntity(id = "p2", name = "سالم المحدث", updatedAt = 250L),
            ProviderEntity(id = "p3", name = "كريم", updatedAt = 260L)
        )

        val merged = FirestoreDeltaSyncManager.mergeDeltaItems(
            existing = existing,
            deltas = deltas,
            idSelector = { it.id }
        )

        assertEquals(3, merged.size)
        assertEquals("أحمد", merged.first { it.id == "p1" }.name)
        assertEquals("سالم المحدث", merged.first { it.id == "p2" }.name)
        assertEquals("كريم", merged.first { it.id == "p3" }.name)

        assertEquals("providers", FirestoreDeltaSyncManager.mapCollectionToVersionKey("providers"))
        assertEquals("ai_guides", FirestoreDeltaSyncManager.mapCollectionToVersionKey("ai_guides"))
        assertNull(FirestoreDeltaSyncManager.mapCollectionToVersionKey("chat_channels"))
    }

    @Test
    fun notificationAudienceFilter_enforcesIsolationAndFallbackTargetType() {
        val resetNotif = NotificationEntity(
            id = "n_reset",
            title = "إشعار استعادة الحساب",
            message = "تم تعيين كلمة المرور المؤقتة الخاصة بك",
            targetType = "USER",
            targetAudience = "SPECIFIC_USERS",
            targetValue = "771234567",
            notificationType = "PASSWORD_RESET",
            senderId = "SYSTEM"
        )
        assertFalse(
            "Sensitive recovery notice must not reach another user",
            NotificationAudienceFilter.isAudienceMatched(
                notif = resetNotif,
                cleanPhone = "779999999",
                cleanUserId = "u_other",
                isAdmin = false,
                isRegistered = true,
                isProvider = false
            )
        )
        assertTrue(
            "Sensitive recovery notice must reach its intended user",
            NotificationAudienceFilter.isAudienceMatched(
                notif = resetNotif,
                cleanPhone = "771234567",
                cleanUserId = "u_target",
                isAdmin = false,
                isRegistered = true,
                isProvider = false
            )
        )

        val blankAudienceAdminNotif = NotificationEntity(
            id = "n_admin",
            title = "حجز جديد",
            message = "طلب حجز وارد",
            targetType = "ADMIN_ONLY",
            targetAudience = "",
            targetValue = "ADMIN",
            senderId = "SYSTEM"
        )
        assertFalse(
            NotificationAudienceFilter.isAudienceMatched(
                notif = blankAudienceAdminNotif,
                cleanPhone = "771234567",
                cleanUserId = "u1",
                isAdmin = false,
                isRegistered = true,
                isProvider = true
            )
        )
        assertTrue(
            NotificationAudienceFilter.isAudienceMatched(
                notif = blankAudienceAdminNotif,
                cleanPhone = "771234567",
                cleanUserId = "admin",
                isAdmin = true,
                isRegistered = true,
                isProvider = false
            )
        )

        val mallRoleNotif = NotificationEntity(
            id = "n_mall",
            title = "إعلان للتجار",
            message = "تحديثات المتاجر",
            targetType = "ROLE",
            targetAudience = "SPECIFIC_ROLES",
            targetRoles = listOf("MALL"),
            senderId = "SYSTEM"
        )
        assertTrue(
            NotificationAudienceFilter.isAudienceMatched(
                notif = mallRoleNotif,
                cleanPhone = "771234567",
                cleanUserId = "m1",
                isAdmin = false,
                isRegistered = true,
                isProvider = true
            )
        )

        val expiredNotif = mallRoleNotif.copy(
            id = "n_exp",
            expiryTimestamp = System.currentTimeMillis() - 60_000L
        )
        assertFalse(
            NotificationAudienceFilter.isAudienceMatched(
                notif = expiredNotif,
                cleanPhone = "771234567",
                cleanUserId = "m1",
                isAdmin = false,
                isRegistered = true,
                isProvider = true
            )
        )
    }

    @Test
    fun assistantBrain_translatesYemeniDialectAndFiltersApprovedActiveJobs() {
        val brain = LocalGuideBrain(engine = null)
        val translated = brain.translateDialect("ابغى سباك بزبوز في حده")
        assertTrue(translated.contains("سباك"))
        assertTrue(translated.contains("صنعاء"))

        val approvedJob = JobEntity(
            id = "j1",
            title = "مطلوب فني تكييف محترف",
            companyName = "شركة النور",
            isApproved = true,
            isActive = true,
            isBlocked = false,
            isDeleted = false
        )
        val pendingJob = JobEntity(
            id = "j2",
            title = "وظيفة غير معتمدة",
            companyName = "جهة تجريبية",
            isApproved = false,
            isActive = true,
            isBlocked = false,
            isDeleted = false
        )
        val snapshot = AssistantDirectorySnapshot(
            providers = emptyList(),
            stores = emptyList(),
            properties = emptyList(),
            categories = emptyList(),
            settings = AdminSettingsEntity(),
            currentCityName = "صنعاء",
            jobs = listOf(approvedJob, pendingJob)
        )

        val response = brain.answerSync(
            prompt = "ابحث عن وظيفة متاحة",
            isOnline = false,
            snapshot = snapshot
        )

        assertTrue(response.matchedEntities.any { (it as? JobEntity)?.id == "j1" })
        assertFalse(response.matchedEntities.any { (it as? JobEntity)?.id == "j2" })
    }

    @Test
    fun phoneAndCouponValidation_acceptValidYemeniPrefixesAndEnforceCouponQuota() {
        val validator = ValidatePhoneUseCase()
        assertTrue(validator("781234567").isValid)
        assertTrue(validator("+967 771234567").isValid)
        assertTrue(validator("٧٣١٢٣٤٥٦٧").isValid)
        assertFalse(validator("751234567").isValid)

        val futureExpiry = System.currentTimeMillis() + 86_400_000L
        val validCoupon = CouponEntity(
            id = "c1",
            code = "YEMEN15",
            status = "ACTIVE",
            discountPercentage = 15,
            expiryTimestamp = futureExpiry,
            maxUsageCount = 10,
            usedCount = 3
        )
        val exhaustedCoupon = validCoupon.copy(id = "c2", usedCount = 10)

        assertTrue(validCoupon.isValidCoupon())
        assertFalse(exhaustedCoupon.isValidCoupon())
    }
}
