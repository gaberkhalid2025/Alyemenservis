package com.example.utils

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MapNavigationFixesUnitTest {

    @Test
    fun verifiedHubsOnly_rejectsUnverifiedMosqueAndSchoolGuesses() {
        assertFalse("Handwritten unverified gazetteer must remain disabled", NavConfig.USE_HANDWRITTEN_GAZETTEER)
        assertTrue("VERIFIED_HUBS should contain major cities", OfflineYemenGazetteer.VERIFIED_HUBS.any { it.name == "صنعاء" })
        assertTrue(
            "VERIFIED_HUBS must only contain cities and airports",
            OfflineYemenGazetteer.VERIFIED_HUBS.all { it.category == "مدينة" || it.category == "مطار" }
        )

        val mosqueSearch = OfflineYemenGazetteer.search("جامع الانصار")
        val schoolSearch = OfflineYemenGazetteer.search("مدرسة رابعة")
        assertTrue("Unverified mosque guess must not be returned offline", mosqueSearch.isEmpty())
        assertTrue("Unverified school guess must not be returned offline", schoolSearch.isEmpty())
    }

    @Test
    fun reverseGeocoder_parsesNominatimAndMatchesRouteStreets() {
        val sampleJson = """
            {
              "name": "مجمع السعيد",
              "type": "clinic",
              "address": {
                "road": "شارع الزبيري",
                "neighbourhood": "المعلا",
                "city": "صنعاء"
              }
            }
        """.trimIndent()
        val parsed = ReverseGeocoder.parseNominatimReverseJson(sampleJson)
        assertNotNull(parsed)
        assertEquals("مجمع السعيد — شارع الزبيري", parsed!!.title)
        assertTrue(parsed.isVerified)

        val steps = listOf(
            NavStep("اتجه يميناً نحو شارع حدة", 250.0, 20.0, ManeuverType.RIGHT, streetName = "شارع حدة", polylineIndex = 1)
        )
        val coords = listOf(15.3440 to 44.2020, 15.3245 to 44.1920, 15.3185 to 44.1912)
        val matched = ReverseGeocoder.matchNearestRouteStreet(15.3246, 44.1921, steps, coords)
        assertNotNull(matched)
        assertEquals("شارع حدة", matched!!.title)
    }

    @Test
    fun offlineSavedRouteStore_roundTripSerializationAndPersistence() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val startWp = NavWaypoint("start1", "موقعي", 15.3694, 44.1910, type = WaypointType.START)
        val destWp = NavWaypoint("dest1", "ميدان التحرير", 15.3547, 44.2067, type = WaypointType.BREAK)
        val sampleRoute = NavRouteResult(
            totalDistanceMeters = 2450.0,
            totalDurationSeconds = 360.0,
            coordinates = listOf(15.3694 to 44.1910, 15.3620 to 44.1990, 15.3547 to 44.2067),
            legs = listOf(
                NavLeg(
                    fromWaypointId = startWp.id,
                    toWaypointId = destWp.id,
                    distanceMeters = 2450.0,
                    durationSeconds = 360.0,
                    steps = listOf(
                        NavStep("اتجه نحو شارع جمال", 1200.0, 180.0, ManeuverType.STRAIGHT, "شارع جمال", 0),
                        NavStep("وصلت إلى الوجهة", 1250.0, 180.0, ManeuverType.DESTINATION, "ميدان التحرير", 2)
                    )
                )
            ),
            waypoints = listOf(startWp, destWp),
            isOffline = true,
            engineSource = "Valhalla"
        )

        val saved = OfflineSavedRouteStore.save(context, "رحلة التحرير", sampleRoute, hasOfflineTiles = true)
        assertNotNull(saved)
        val loaded = OfflineSavedRouteStore.getAll(context)
        assertTrue(loaded.any { it.id == saved!!.id && it.title == "رحلة التحرير" })
        val fetched = loaded.first { it.id == saved!!.id }
        assertEquals(3, fetched.routeResult.coordinates.size)
        assertEquals(2, fetched.routeResult.getAllSteps().size)

        OfflineSavedRouteStore.delete(context, saved!!.id)
        val afterDelete = OfflineSavedRouteStore.getAll(context)
        assertFalse(afterDelete.any { it.id == saved.id })
    }

    @Test
    fun onlineOsrmNavigator_parsesMultipleRouteAlternatives() {
        val osrmPayload = """
            {
              "code": "Ok",
              "routes": [
                {
                  "distance": 1800.0,
                  "duration": 210.0,
                  "geometry": { "coordinates": [[44.1910, 15.3694], [44.2067, 15.3547]] },
                  "legs": [
                    {
                      "distance": 1800.0,
                      "duration": 210.0,
                      "steps": [
                        {
                          "distance": 1800.0,
                          "duration": 210.0,
                          "name": "شارع القيادة",
                          "maneuver": { "type": "depart", "location": [44.1910, 15.3694] }
                        }
                      ]
                    }
                  ]
                },
                {
                  "distance": 2300.0,
                  "duration": 260.0,
                  "geometry": { "coordinates": [[44.1910, 15.3694], [44.2000, 15.3600], [44.2067, 15.3547]] },
                  "legs": [
                    {
                      "distance": 2300.0,
                      "duration": 260.0,
                      "steps": [
                        {
                          "distance": 2300.0,
                          "duration": 260.0,
                          "name": "شارع الزبيري",
                          "maneuver": { "type": "depart", "location": [44.1910, 15.3694] }
                        }
                      ]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()
        val wps = listOf(
            NavWaypoint("s", "البداية", 15.3694, 44.1910, type = WaypointType.START),
            NavWaypoint("e", "الوجهة", 15.3547, 44.2067, type = WaypointType.BREAK)
        )
        val parsed = OnlineOsrmNavigator.parseOsrmRoutesJson(osrmPayload, wps)
        assertEquals(2, parsed.size)
        assertEquals(1800.0, parsed[0].totalDistanceMeters, 0.1)
        assertEquals(2300.0, parsed[1].totalDistanceMeters, 0.1)
        assertEquals("شارع الزبيري", parsed[1].legs.first().steps.first().streetName)
    }
}
