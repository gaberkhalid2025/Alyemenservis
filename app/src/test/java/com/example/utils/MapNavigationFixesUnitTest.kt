package com.example.utils

import com.example.domain.YemenCities
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MapNavigationFixesUnitTest {

    private fun readProjectFile(relPath: String): String {
        val candidates = listOf(
            File(relPath),
            File("app/$relPath"),
            File("../$relPath")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate $relPath from ${File(".").absolutePath}")
        return file.readText()
    }

    @Test
    fun `map3d html injects legal Esri fallback and setMapFlagsBase64`() {
        val html = readProjectFile("src/main/assets/map3d.html")
        assertTrue(html.contains("allowUnofficialGoogleTiles"))
        assertTrue(html.contains("window.setMapFlagsBase64"))
        assertTrue(html.contains("server.arcgisonline.com/ArcGIS/rest/services/World_Imagery"))
        assertTrue(html.contains("useEsriOverlay = on && (currentMode === 'SATELLITE_CLARITY' || (!allowGoogle && currentMode === 'SATELLITE'))"))
    }

    @Test
    fun `offline tile interceptor mirrors match sat vs sat_clarity accurately`() {
        val code = readProjectFile("src/main/java/com/example/ui/screens/map/utils/OfflineTileInterceptor.kt")
        val satBlock = code.substringAfter("\"sat\" -> listOf(").substringBefore(")")
        val clarityBlock = code.substringAfter("\"sat_clarity\" -> listOf(").substringBefore(")")
        val satArcIndex = satBlock.indexOf("server.arcgisonline.com")
        val satClarityIndex = satBlock.indexOf("clarity.maptiles.arcgis.com")
        val clarityArcIndex = clarityBlock.indexOf("server.arcgisonline.com")
        val clarityClarityIndex = clarityBlock.indexOf("clarity.maptiles.arcgis.com")
        assertTrue(satArcIndex in 0 until satClarityIndex)
        assertTrue(clarityClarityIndex in 0 until clarityArcIndex)
    }

    @Test
    fun `landmark coordinate validation rejects zero and non finite values`() {
        assertFalse(LandmarkAddress.isValid(0.0, 0.0))
        assertFalse(LandmarkAddress.isValid(Double.NaN, 44.19))
        assertFalse(LandmarkAddress.isValid(15.36, Double.NaN))
        assertFalse(LandmarkAddress.isValid(95.0, 44.19))
        assertTrue(LandmarkAddress.isValid(15.3694, 44.1910))
    }

    @Test
    fun `city filter matches both ye_ codes and Arabic city names consistently`() {
        assertTrue(YemenCities.matchesCityFilter("ye_san", "", "صنعاء"))
        assertTrue(YemenCities.matchesCityFilter("صنعاء", "", "ye_san"))
        assertTrue(YemenCities.matchesCityFilter("ye_ade", "خور مكسر", "عدن"))
        assertTrue(YemenCities.matchesCityFilter("", "عدن - المنصورة", "ye_ade"))
        assertTrue(YemenCities.matchesCityFilter("ye_tai", "", "الكل"))
        assertFalse(YemenCities.matchesCityFilter("ye_ade", "خور مكسر", "صنعاء"))
        assertFalse(YemenCities.matchesCityFilter("ye_san", "حده", "ye_ade"))
    }
}
