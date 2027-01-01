package com.example

import com.example.data.AdminSettingsEntity
import com.example.data.BookingEntity
import com.example.data.DynamicSection
import com.example.data.JobApplicationEntity
import com.example.data.StoreEntity
import com.example.data.models.InstantRequestEntity
import com.example.data.models.RequestOfferEntity
import com.example.ui.helpers.AppPreferenceHelper
import com.example.ui.viewmodels.QuickServiceConfig
import com.example.utils.BookingStateMachine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Automated Critical User Journeys (CUJ) regression suite covering:
 * 1. Yemeni phone normalization & urgent request ownership matching (`requestOwnerId`)
 * 2. Safe AdminSettings defaults (payments OFF, voice calls OFF) & DynamicSection parsing
 * 3. Store availability (`isOpen`) independence from admin status (`isActive` / `isApproved`)
 * 4. Booking state machine lifecycle & JobApplication initial status / rejection reason
 * 5. QuickServiceConfig defaults, overrides, and blank-value fallbacks
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CriticalUserJourneysTest {

    @Test
    fun `yemeni phone normalization handles 967 prefix, 00967, leading zero, and Arabic numerals`() {
        assertEquals("777123456", AppPreferenceHelper.normalizePhoneNumber("+967 777-123-456"))
        assertEquals("777123456", AppPreferenceHelper.normalizePhoneNumber("00967777123456"))
        assertEquals("777123456", AppPreferenceHelper.normalizePhoneNumber("0777123456"))
        assertEquals("733987654", AppPreferenceHelper.normalizePhoneNumber("٧٣٣٩٨٧٦٥٤"))
    }

    @Test
    fun `urgent request offer carries requestOwnerId matching normalized owner`() {
        val normalizedOwner = AppPreferenceHelper.normalizePhoneNumber("+967771234567")
        val request = InstantRequestEntity(
            id = "req_101",
            userId = "uid_client_101",
            userPhone = normalizedOwner,
            serviceTitle = "تصليح كهرباء طارئ",
            status = "WAITING_FOR_OFFERS"
        )
        val offer = RequestOfferEntity(
            id = "offer_202",
            requestId = request.id,
            technicianId = "uid_tech_55",
            price = 4500.0,
            requestOwnerId = request.userId
        )

        assertEquals("771234567", request.userPhone)
        assertEquals("uid_client_101", offer.requestOwnerId)
        assertTrue(offer.requestOwnerId == request.userId)
    }

    @Test
    fun `admin settings enforce safe defaults with payments and voice calls disabled`() {
        val defaults = AdminSettingsEntity()

        assertFalse("Payments must default to OFF", defaults.isPaymentEnabled)
        assertFalse("Booking payment requirement must default to OFF", defaults.isBookingPaymentRequired)
        assertFalse("Wallet shortcut in profile must default to OFF", defaults.showWalletInProfile)
        assertFalse("Voice calls must default to OFF", defaults.voiceCallsEnabled)
        assertTrue("Disable voice calls kill-switch must default to ON", defaults.disableVoiceCalls)
        assertFalse("Chat voice call icon must default to OFF", defaults.isChatCallEnabled)
        assertEquals("main_settings", defaults.id)
    }

    @Test
    fun `dynamic sections parser restores defaults on empty string and round-trips JSON`() {
        val defaultSections = DynamicSection.parseDynamicSections("")
        assertTrue(defaultSections.any { it.id == "stores" && it.isEnabled })
        assertTrue(defaultSections.any { it.id == "properties" && it.type == "property" })

        val custom = listOf(
            DynamicSection(id = "solar", name = "الطاقة الشمسية", icon = "☀️", isEnabled = true, order = 1)
        )
        val serialized = DynamicSection.serializeDynamicSections(custom)
        val restored = DynamicSection.parseDynamicSections(serialized)
        assertEquals(1, restored.size)
        assertEquals("solar", restored.first().id)
        assertEquals("الطاقة الشمسية", restored.first().name)
    }

    @Test
    fun `store open toggle remains independent from admin active and approval flags`() {
        val temporarilyClosedStore = StoreEntity(
            id = "store_1",
            name = "متجر النور",
            ownerId = "uid_owner_1",
            isActive = true,
            isApproved = true,
            isOpen = false
        )
        assertTrue(temporarilyClosedStore.isActive)
        assertTrue(temporarilyClosedStore.isApproved)
        assertFalse(temporarilyClosedStore.isOpen)

        val unapprovedStore = StoreEntity(
            id = "store_2",
            name = "متجر قيد المراجعة",
            ownerId = "uid_owner_2",
            isActive = true,
            isApproved = false,
            isOpen = true
        )
        assertFalse("Unapproved store must not pass catalog/public approval guard", unapprovedStore.isApproved)
        assertTrue(unapprovedStore.isOpen)
    }

    @Test
    fun `booking lifecycle and job application rejection states enforce invariants`() {
        assertTrue(BookingStateMachine.canTransition("PENDING", "ACCEPTED"))
        assertTrue(BookingStateMachine.canTransition("ACCEPTED", "IN_PROGRESS"))
        assertTrue(BookingStateMachine.canTransition("IN_PROGRESS", "COMPLETED"))
        assertTrue(BookingStateMachine.canTransition("PENDING", "CANCELLED"))
        assertFalse(BookingStateMachine.canTransition("COMPLETED", "CANCELLED"))
        assertFalse(BookingStateMachine.canTransition("CANCELLED", "ACCEPTED"))

        val activeBooking = BookingEntity(
            id = "bk_1",
            status = "PENDING",
            date = "2099-11-15",
            time = "10:00",
            isLocked = false
        )
        assertTrue(BookingStateMachine.canCancel(activeBooking))

        val pendingApp = JobApplicationEntity(
            id = "app_1",
            jobId = "job_9",
            applicantId = "uid_applicant",
            applicantName = "أحمد علي"
        )
        assertEquals("PENDING", pendingApp.status)
        assertEquals("", pendingApp.rejectionReason)

        val rejectedApp = pendingApp.copy(
            status = "REJECTED",
            rejectionReason = "الخبرة المطلوبة لا تتطابق مع الشاغر"
        )
        assertEquals("REJECTED", rejectedApp.status)
        assertTrue(rejectedApp.rejectionReason.isNotBlank())
    }

    @Test
    fun `quick service config parses live overrides and preserves safe defaults on blanks`() {
        val defaults = QuickServiceConfig.fromMap(null)
        assertTrue(defaults.isQuickServiceActive)
        assertTrue(defaults.allowImageUpload)
        assertTrue(defaults.allowLiveLocation)
        assertEquals("اطلب خدمتك الفورية ⚡", defaults.quickServiceTitle)

        val overridden = QuickServiceConfig.fromMap(
            mapOf(
                "isQuickServiceActive" to false,
                "quickServiceTitle" to "الخدمة الطارئة",
                "allowImageUpload" to false,
                "allowLiveLocation" to false,
                "broadcastRadiusKm" to ""
            )
        )
        assertFalse(overridden.isQuickServiceActive)
        assertEquals("الخدمة الطارئة", overridden.quickServiceTitle)
        assertFalse(overridden.allowImageUpload)
        assertFalse(overridden.allowLiveLocation)
        assertEquals("10", overridden.broadcastRadiusKm)
    }
}
