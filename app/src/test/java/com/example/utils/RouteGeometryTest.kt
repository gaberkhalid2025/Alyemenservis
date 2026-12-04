package com.example.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteGeometryTest {

    private val straightRoute = listOf(
        15.3500 to 44.1900,
        15.3600 to 44.1900
    )

    @Test
    fun `point on midpoint of route reports half distance and onRoute true`() {
        val total = RouteGeometry.totalLength(straightRoute)
        val info = PointInfoBuilder.build(
            lat = 15.3550,
            lng = 44.1900,
            name = "نقطة الوسط",
            category = "شارع",
            route = straightRoute,
            userLat = 15.3500,
            userLng = 44.1900
        )
        assertTrue(info.onRoute)
        assertEquals(total / 2.0, info.fromStartM ?: 0.0, 15.0)
        assertEquals(total / 2.0, info.toEndM ?: 0.0, 15.0)
        assertEquals(total / 2.0, info.fromUserM ?: 0.0, 15.0)
    }

    @Test
    fun `point far off route reports onRoute false and null along distances`() {
        val info = PointInfoBuilder.build(
            lat = 15.3550,
            lng = 44.2100, // > 2 km away
            name = null,
            category = null,
            route = straightRoute,
            userLat = 15.3500,
            userLng = 44.1900
        )
        assertFalse(info.onRoute)
        assertNull(info.fromStartM)
        assertNull(info.toEndM)
        assertTrue((info.fromUserM ?: 0.0) > 1500.0)
    }

    @Test
    fun `bearing tracker computes north bearing when moving north`() {
        val tracker = BearingTracker()
        tracker.update(15.3500, 44.1900)
        val b = tracker.update(15.3510, 44.1900)
        assertTrue("Expected roughly north bearing, got $b", b < 10f || b > 350f)
    }
}
