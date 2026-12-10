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

    @Test
    fun customTileServerPrefsAndOfflineTileInterceptor_supportCustomAndBlockCartoStadia() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val initialVer = com.example.ui.screens.map.utils.MapCustomLayerPrefs.configVersion.value

        assertEquals("", com.example.ui.screens.map.utils.MapCustomLayerPrefs.sanitizeTileTemplateUrl("ftp://bad.example/{z}/{x}/{y}.png"))
        assertEquals("", com.example.ui.screens.map.utils.MapCustomLayerPrefs.sanitizeTileTemplateUrl("https://no-coords.example/tiles.png"))

        val customTpl = "https://maps.myhost.example/tiles/{z}/{x}/{y}.pbf"
        com.example.ui.screens.map.utils.MapCustomLayerPrefs.setCustomTileUrl(context, customTpl)
        assertEquals(initialVer + 1, com.example.ui.screens.map.utils.MapCustomLayerPrefs.configVersion.value)
        assertEquals(customTpl, com.example.ui.screens.map.utils.MapCustomLayerPrefs.getCustomTileUrl(context))
        assertTrue(com.example.ui.screens.map.utils.MapCustomLayerPrefs.isCustomVector(context))

        val customMatch = com.example.ui.screens.map.utils.MapCustomLayerPrefs.parseCustomTileCoords(
            context,
            "https://maps.myhost.example/tiles/15/20420/14962.pbf"
        )
        assertNotNull(customMatch)
        assertEquals(15, customMatch!!.z)
        assertEquals(20420, customMatch.x)
        assertEquals(14962, customMatch.y)
        assertEquals("pbf", customMatch.ext)

        assertTrue(
            com.example.ui.screens.map.utils.OfflineTileInterceptor.isSupportedRemoteTileUrl(
                "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/15/14962/20420",
                context
            )
        )
        assertTrue(
            com.example.ui.screens.map.utils.OfflineTileInterceptor.isSupportedRemoteTileUrl(
                "https://tiles.maps.eox.at/wmts/1.0.0/s2cloudless_3857/default/GoogleMapsCompatible/10/468/638.jpg",
                context
            )
        )
        assertTrue(
            com.example.ui.screens.map.utils.OfflineTileInterceptor.isSupportedRemoteTileUrl(
                "https://maps.myhost.example/tiles/15/20420/14962.pbf",
                context
            )
        )
        assertEquals(
            404,
            com.example.ui.screens.map.utils.OfflineTileInterceptor.intercept(
                context,
                "https://a.basemaps.cartocdn.com/rastertiles/voyager/14/10212/7481.png"
            )?.statusCode
        )
        assertEquals(
            404,
            com.example.ui.screens.map.utils.OfflineTileInterceptor.intercept(
                context,
                "https://tiles.stadiamaps.com/tiles/osm_bright/14/10212/7481@2x.png"
            )?.statusCode
        )

        com.example.ui.screens.map.utils.MapCustomLayerPrefs.setCustomTileUrl(context, "")
    }

    @Test
    fun mapAndNavHtmlAssets_defaultToSatelliteAndAvoidApiWatermarksOrBrokenArabic() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val navHtml = context.assets.open("nav3d.html").bufferedReader().use { it.readText() }
        val mapHtml = context.assets.open("map.html").bufferedReader().use { it.readText() }

        assertTrue(navHtml.contains("https://tiles.openfreemap.org/planet/latest/{z}/{x}/{y}.pbf"))
        assertFalse("Old broken /planet/{z}/{x}/{y}.pbf URL must not remain", navHtml.contains("https://tiles.openfreemap.org/planet/{z}/{x}/{y}.pbf"))
        assertTrue("3D navigation must allow interactive pitch/rotation", navHtml.contains("touchPitch: true"))
        assertTrue("3D navigation must default to 62deg pitch", navHtml.contains("pitch: is3DEnabled ? 62 : 0"))
        assertTrue("Map user location dot layers must exist", mapHtml.contains("user-acc-src"))
        assertFalse("Leaflet must not appear in map.html", mapHtml.contains("leaflet", ignoreCase = true))
        assertTrue(navHtml.contains("currentMode = 'SATELLITE'"))
        assertTrue(mapHtml.contains("baseMode: 'SATELLITE'"))
        assertTrue(mapHtml.contains("sat-underlay-src"))
        assertTrue(navHtml.contains("sat-underlay"))
        assertFalse("Carto must not appear in map.html", mapHtml.contains("cartocdn.com", ignoreCase = true))
        assertFalse("Stadia must not appear in map.html", mapHtml.contains("stadiamaps.com", ignoreCase = true))
        assertFalse("Carto must not appear in nav3d.html", navHtml.contains("cartocdn.com", ignoreCase = true))
        assertFalse("Stadia must not appear in nav3d.html", navHtml.contains("stadiamaps.com", ignoreCase = true))
        assertFalse("Unshaped WebGL road labels must be disabled in map.html", mapHtml.contains("ofm-road-labels"))
        assertFalse("Unshaped WebGL road labels must be disabled in nav3d.html", navHtml.contains("ofm-road-labels"))

        assertTrue("map.html SATELLITE must use sharp Google Hybrid", mapHtml.contains("mt0.google.com/vt/lyrs=y&hl=ar"))
        assertTrue("map.html must hide orange Esri hybrid-trans-layer", mapHtml.contains("map.setLayoutProperty('hybrid-trans-layer', 'visibility', 'none')"))
        assertTrue("map.html must support NAV_TACTICAL mode", mapHtml.contains("NAV_TACTICAL"))

        assertTrue("nav3d.html SATELLITE must use sharp Google Hybrid", navHtml.contains("mt0.google.com/vt/lyrs=y&hl=ar"))
        assertTrue("nav3d.html must hide orange Esri hybrid-trans-layer", navHtml.contains("map.setLayoutProperty('hybrid-trans-layer', 'visibility', 'none')"))
        assertTrue("nav3d.html NAV_TACTICAL must use Google street tiles and light theme", navHtml.contains("NAV_TACTICAL") && navHtml.contains("#F1F3F4") && navHtml.contains("lyrs=m&hl=ar") && navHtml.contains("#1A73E8"))
        assertTrue("map.html NAV_TACTICAL must use Google street tiles and light theme", mapHtml.contains("NAV_TACTICAL") && mapHtml.contains("#F1F3F4") && mapHtml.contains("lyrs=m&hl=ar") && mapHtml.contains("#1A73E8") && mapHtml.contains("setNavHeading"))
        assertTrue("nav3d.html must provide offline tactical roads & parks fallback", navHtml.contains("offline-tactical-roads") && navHtml.contains("offline-tactical-parks"))
    }

    @Test
    fun reverseGeocoder_ensureArabicText_localizesLatinNamesToArabic() {
        assertEquals("شارع على مسار الرحلة", ReverseGeocoder.ensureArabicText("Vista del Lago Road", onRoute = true))
        assertEquals("شارع فرعي", ReverseGeocoder.ensureArabicText("Al-Zubayri St"))
        assertEquals("شارع الستين", ReverseGeocoder.ensureArabicText("شارع الستين"))
    }

    @Test
    fun offlineTileInterceptor_supportsGoogleHybridUrls() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(
            com.example.ui.screens.map.utils.OfflineTileInterceptor.isSupportedRemoteTileUrl(
                "https://mt0.google.com/vt/lyrs=y&hl=ar&x=20420&y=14962&z=15",
                context
            )
        )
        assertTrue(
            com.example.ui.screens.map.utils.OfflineTileInterceptor.isSupportedRemoteTileUrl(
                "https://mt2.google.com/vt/lyrs=y&hl=ar&x=20420&y=14962&z=15",
                context
            )
        )
        assertTrue(
            com.example.ui.screens.map.utils.OfflineTileInterceptor.isSupportedRemoteTileUrl(
                "https://mt0.google.com/vt/lyrs=m&hl=ar&x=20420&y=14962&z=15",
                context
            )
        )
    }

    @Test
    fun yemenSearchIntentAndBounds_coverMissingCategoriesAndRejectNonYemenEmulatorGps() {
        assertEquals("post_office", CategoryIntent.detect("مكتب بريد حدة")?.osmVal)
        assertEquals("police", CategoryIntent.detect("قسم شرطة الثورة")?.osmVal)
        assertEquals("park|garden", CategoryIntent.detect("حديقة السبعين")?.osmVal)
        assertEquals("school|kindergarten|college", CategoryIntent.detect("مدرسة الكويت")?.osmVal)
        assertEquals("hospital|clinic|doctors", CategoryIntent.detect("مستشفى الثورة")?.osmVal)
        assertEquals("place_of_worship", CategoryIntent.detect("جامع الصالح")?.osmVal)
        assertEquals("roundabout", CategoryIntent.detect("جولة الرويشان")?.osmVal)

        assertEquals("حدة", QueryRewriter.extractDistinctiveTerm("مكتب بريد حدة"))
        assertEquals("الكويت", QueryRewriter.extractDistinctiveTerm("مدرسة الكويت"))
        assertEquals("السبعين", QueryRewriter.extractDistinctiveTerm("حديقة السبعين"))

        assertTrue(PlaceSearchV2.inYemenBounds(15.3694, 44.1910))
        assertTrue(PlaceSearchV2.inYemenBounds(12.7855, 45.0187))
        assertFalse(PlaceSearchV2.inYemenBounds(37.422, -122.084))
    }

    @Test
    fun yemeniPhrases_formatsNaturalArabicAndCleansStreets() {
        assertEquals("ميتين متر", YemeniPhrases.distance(200.0))
        assertEquals("كيلو ونص", YemeniPhrases.distance(1500.0))
        assertEquals("عند الجولة، اطلع من المخرج الثاني", YemeniPhrases.roundaboutExit(2))
        assertNull(YemeniPhrases.cleanStreet("unnamed road"))
        assertEquals("شارع الزبيري الرئيسي", YemeniPhrases.cleanStreet("شارع الزبيري الرئيسي الطويل جداً"))
        assertTrue(YemeniPhrases.startTrip("جولة المصباحي").contains("جولة المصباحي"))
        assertEquals("خرجت عن الخط، نعيد لك المسار", YemeniPhrases.rerouting())
    }

    @Test
    fun routeRepository_buildApproximateRouteProducesValidNavigableResult() {
        val dest = NavWaypoint(name = "جولة المصباحي", latitude = 15.332, longitude = 44.198)
        val approx = com.example.ui.screens.map.nav.RouteRepository.buildApproximateRoute(
            originLat = 15.3694,
            originLng = 44.1910,
            waypoints = listOf(dest),
            driving = true
        )
        assertEquals(2, approx.coordinates.size)
        assertTrue(approx.totalDistanceMeters > 3000.0)
        assertTrue(approx.totalDurationSeconds >= 30.0)
        assertNull(approx.error)
        assertEquals(1, approx.getAllSteps().size)
    }

    @Test
    fun mapFlagsAndSearchEnhancements_exposeExpectedDefaultsAndWebGlHooks() {
        assertTrue(com.example.ui.screens.map.utils.MapFlags.singleVisibleBase)
        assertTrue(com.example.ui.screens.map.utils.MapFlags.rasterFadeZero)
        assertTrue(com.example.ui.screens.map.utils.MapFlags.capMaxZoomToNative)
        assertTrue(com.example.ui.screens.map.utils.MapFlags.poiAsSymbolLayer)
        assertTrue(com.example.ui.screens.map.utils.MapFlags.hideFabricated3dBlocks)
        assertTrue(com.example.ui.screens.map.utils.MapFlags.placesDbSearch)
        assertEquals(com.example.BuildConfig.DEBUG, com.example.ui.screens.map.utils.MapFlags.allowUnofficialGoogleTiles)

        val jsonStr = com.example.ui.screens.map.utils.MapFlags.toJsonString()
        val obj = org.json.JSONObject(jsonStr)
        assertTrue(obj.has("perfHud"))
        assertTrue(obj.getBoolean("singleVisibleBase"))
        assertTrue(obj.getBoolean("rasterFadeZero"))
        assertTrue(obj.getBoolean("capMaxZoomToNative"))
        assertTrue(obj.getBoolean("poiAsSymbolLayer"))
        assertTrue(obj.getBoolean("hideFabricated3dBlocks"))

        val expanded = QueryRewriter.expand("حديقة السبعين")
        assertTrue("QueryRewriter.expand must add Al-stripped variant 'سبعين'", expanded.contains("سبعين"))
        assertEquals("السبعين", QueryRewriter.extractDistinctiveTerm("حديقة السبعين"))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val mapHtml = context.assets.open("map.html").bufferedReader().use { it.readText() }
        val navHtml = context.assets.open("nav3d.html").bufferedReader().use { it.readText() }
        assertTrue(mapHtml.contains("setMapFlagsBase64") && mapHtml.contains("poi-src") && mapHtml.contains("poi-layer"))
        assertTrue(navHtml.contains("setMapFlagsBase64") && navHtml.contains("nav-poi-src") && navHtml.contains("nav-poi-layer") && navHtml.contains("hideFabricated3dBlocks"))

        val prevAllow = com.example.ui.screens.map.utils.MapFlags.allowUnofficialGoogleTiles
        try {
            com.example.ui.screens.map.utils.MapFlags.allowUnofficialGoogleTiles = false
            val offlineResp = com.example.ui.screens.map.utils.OfflineTileInterceptor.intercept(
                context,
                "https://mt0.google.com/vt/lyrs=y&hl=ar&x=20420&y=14962&z=15",
                offlineOnly = true
            )
            assertNotNull(offlineResp)
            assertEquals(404, offlineResp!!.statusCode)
        } finally {
            com.example.ui.screens.map.utils.MapFlags.allowUnofficialGoogleTiles = prevAllow
        }

        assertTrue("map.html must frame routes above bottom sheets via safeRoutePadding", mapHtml.contains("safeRoutePadding"))
        assertTrue("map.html setPreviewCursor must support smooth camera follow", mapHtml.contains("setPreviewCursor = function(lat, lng, pan)") && mapHtml.contains("easeTo"))
    }
}
