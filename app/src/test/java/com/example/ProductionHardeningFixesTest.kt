package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AdminSettingsEntity
import com.example.data.sync.CatalogBundleSyncEngine
import com.example.utils.AnalyticsConsent
import com.example.utils.ManeuverType
import com.example.utils.NavRouteResult
import com.example.utils.NavStep
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE)
class ProductionHardeningFixesTest {

    @Test
    fun analyticsConsent_defaultsFalse_syncsPrefs_andMigratesLegacy() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val unified = ctx.getSharedPreferences("privacy", Context.MODE_PRIVATE)
        val legacy = ctx.getSharedPreferences("yemen_service_prefs", Context.MODE_PRIVATE)
        unified.edit().clear().commit()
        legacy.edit().clear().commit()

        assertFalse(AnalyticsConsent.isEnabled(ctx))

        // Legacy opt-in migration when unified key is absent
        legacy.edit().putBoolean("user_diagnostics_consent", true).commit()
        assertTrue(AnalyticsConsent.isEnabled(ctx))

        // Explicit opt-out writes false to both unified and legacy stores
        AnalyticsConsent.set(ctx, false)
        assertFalse(AnalyticsConsent.isEnabled(ctx))
        assertFalse(unified.getBoolean("analytics_consent", true))
        assertFalse(legacy.getBoolean("user_diagnostics_consent", true))

        // Explicit opt-in writes true to both stores
        AnalyticsConsent.set(ctx, true)
        assertTrue(AnalyticsConsent.isEnabled(ctx))
        assertTrue(unified.getBoolean("analytics_consent", false))
        assertTrue(legacy.getBoolean("user_diagnostics_consent", false))
    }

    @Test
    fun catalogBundleSyncEngine_parseBundleJson_handlesValidBlankAndMalformedInput() {
        val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
        val parsed = CatalogBundleSyncEngine.parseBundleJson(
            moshi = moshi,
            rawJson = """[{"id":"s1","name":"متجر النور"}]""",
            clazz = SampleBundleItem::class.java
        )
        assertEquals(1, parsed.size)
        assertEquals("s1", parsed.first().id)

        assertTrue(CatalogBundleSyncEngine.parseBundleJson(moshi, "", SampleBundleItem::class.java).isEmpty())
        assertTrue(CatalogBundleSyncEngine.parseBundleJson(moshi, null, SampleBundleItem::class.java).isEmpty())
        assertTrue(CatalogBundleSyncEngine.parseBundleJson(moshi, "{bad-json", SampleBundleItem::class.java).isEmpty())
    }

    @Test
    fun navigationModels_formatDistance_usesAsciiDigitsUnderArabicLocale() {
        val prev = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-YE"))
            val step = NavStep(
                instruction = "تابع السير",
                distanceMeters = 2450.0,
                durationSeconds = 180.0,
                maneuverType = ManeuverType.STRAIGHT
            )
            assertEquals("2.5 كم", step.distanceText)

            val route = NavRouteResult(
                totalDistanceMeters = 12340.0,
                totalDurationSeconds = 900.0,
                coordinates = emptyList(),
                legs = emptyList(),
                waypoints = emptyList(),
                isOffline = true,
                engineSource = "VALHALLA"
            )
            assertEquals("12.3 كم", route.formattedDistance)
        } finally {
            Locale.setDefault(prev)
        }
    }

    @Test
    fun adminSettingsEntity_defaultAboutCoverContent_hasNoHardcodedStockUrl() {
        val defaults = AdminSettingsEntity()
        assertEquals("", defaults.aboutCoverContent)
    }

    data class SampleBundleItem(
        val id: String = "",
        val name: String = ""
    )
}
