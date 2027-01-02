package com.example

import com.example.ui.screens.map.splitDistance
import com.example.ui.screens.map.utils.MapDistanceCalculator
import com.example.utils.AuthSessionHelper
import com.example.utils.NavRouteResult
import com.example.utils.OfflineYemenGazetteer
import com.example.utils.YemenEmergencyNumbers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LatestBatchFixesTest {

    @Test
    fun distanceFormattingUsesThousandsSeparatorAndExactMeters() {
        assertEquals("16,463.7\u00A0كم", MapDistanceCalculator.formatDistance(16_463_700.0))
        assertEquals("667\u00A0م", MapDistanceCalculator.formatDistance(667.0))
        assertEquals("667" to "م", splitDistance(667.0))
        assertEquals("16,463.7" to "كم", splitDistance(16_463_700.0))
    }

    @Test
    fun durationFormattingUsesExplicitArabicUnits() {
        val text = MapDistanceCalculator.formatDuration(383 * 3600.0 + 36 * 60.0)
        assertTrue(text.contains("ساعة"))
        assertTrue(text.contains("دقيقة"))
        assertFalse(text.contains(" س "))

        val route = NavRouteResult(
            totalDistanceMeters = 16_463_700.0,
            totalDurationSeconds = 383 * 3600.0 + 36 * 60.0,
            coordinates = emptyList(),
            legs = emptyList(),
            waypoints = emptyList(),
            isOffline = false,
            engineSource = "OSRM"
        )
        assertEquals("16,463.7 كم", route.formattedDistance)
        assertEquals("383 ساعة و36 دقيقة", route.formattedDuration)
    }

    @Test
    fun yemenEmergencyNumbersMatchOfficialDirectory() {
        assertEquals("191", YemenEmergencyNumbers.CIVIL_DEFENSE)
        assertEquals("177", YemenEmergencyNumbers.ELECTRICITY)
        assertEquals("171", YemenEmergencyNumbers.WATER)
        assertEquals("195", YemenEmergencyNumbers.AMBULANCE)
        assertEquals("199", YemenEmergencyNumbers.POLICE_OPERATIONS)
        assertTrue(YemenEmergencyNumbers.formattedList().contains("177"))
        assertTrue(YemenEmergencyNumbers.formattedList().contains("171"))
        assertTrue(YemenEmergencyNumbers.formattedList().contains("195"))
    }

    @Test
    fun guestDetectionHelperCoversAllGuestIdPrefixes() {
        assertTrue(AuthSessionHelper.isGuestUserId(""))
        assertTrue(AuthSessionHelper.isGuestUserId("guest"))
        assertTrue(AuthSessionHelper.isGuestUserId("USR_GUEST_123456"))
        assertTrue(AuthSessionHelper.isGuestUserId("guest_xyz"))
        assertFalse(AuthSessionHelper.isGuestUserId("firebase_uid_abc123"))
        assertFalse(AuthSessionHelper.isGuestUserId("USR-771234"))
    }

    @Test
    fun verifiedHubsIncludeKentuckyRoundaboutSanaa() {
        val hit = OfflineYemenGazetteer.VERIFIED_HUBS.find { it.name == "جولة كنتاكي" }
        assertTrue("Expected جولة كنتاكي in VERIFIED_HUBS", hit != null)
        assertEquals("صنعاء", hit?.city)
    }
}
