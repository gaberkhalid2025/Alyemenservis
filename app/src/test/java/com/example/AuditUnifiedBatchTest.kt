package com.example

import com.example.data.BookingEntity
import com.example.data.NotificationEntity
import com.example.utils.BookingUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuditUnifiedBatchTest {

    @Test
    fun buildSlotId_isDeterministicAndSanitized() {
        val id1 = BookingUtils.buildSlotId("prov_123", "2027-01-05", "10:30 AM")
        val id2 = BookingUtils.buildSlotId(" prov_123 ", "2027-01-05", "10:30 AM")
        val id3 = BookingUtils.buildSlotId("prov_123", "2027-01-05", "11:00 AM")

        assertTrue(id1.isNotBlank())
        assertEquals(id1, id2)
        assertNotEquals(id1, id3)
        assertTrue(!id1.contains("/"))
    }

    @Test
    fun bookingEntity_slotIdDefaultsToEmptyAndPreservesCopy() {
        val booking = BookingEntity(id = "b_1", providerId = "prov_1", date = "2027-01-05", time = "09:00")
        assertEquals("", booking.slotId)
        val locked = booking.copy(slotId = BookingUtils.buildSlotId(booking.providerId, booking.date, booking.time))
        assertTrue(locked.slotId.isNotBlank())
    }

    @Test
    fun notificationEntity_exposesRuleRequiredReferenceFields() {
        val notif = NotificationEntity(
            id = "n_1",
            title = "عرض جديد",
            message = "وصلك عرض سعر جديد",
            targetType = "USER",
            targetValue = "771234567",
            bookingId = "b_1",
            requestId = "req_1",
            orderId = "ord_1",
            offerId = "off_1"
        )
        assertEquals("b_1", notif.bookingId)
        assertEquals("req_1", notif.requestId)
        assertEquals("ord_1", notif.orderId)
        assertEquals("off_1", notif.offerId)
    }

    @Test
    fun buildSlotId_returnsBlankWhenRequiredPartsMissing() {
        assertEquals("", BookingUtils.buildSlotId("", "2027-01-05", "10:00"))
        assertEquals("", BookingUtils.buildSlotId("prov_1", "", "10:00"))
        assertEquals("", BookingUtils.buildSlotId("prov_1", "2027-01-05", "   "))
    }
}
