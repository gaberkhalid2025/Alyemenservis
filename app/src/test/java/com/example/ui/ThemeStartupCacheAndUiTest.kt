package com.example.ui

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.example.data.AdminSettingsEntity
import com.example.data.BookingEntity
import com.example.data.StoreEntity
import com.example.ui.screens.bookings.BookingCardActionButtons
import com.example.ui.screens.entities.RestaurantCard
import com.example.ui.screens.entities.StoreItemCard
import com.example.utils.ThemeStartupCache
import com.example.utils.resolveThemePalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemeStartupCacheAndUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(ThemeStartupCache.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun themeStartupCache_restoresEmeraldThemeBeforeRemoteLoad_withoutGoldFlash() {
        val serverSettings = AdminSettingsEntity(
            activeThemeId = "EMERALD_YEMEN",
            footerBgColorHex = "#064E3B"
        )
        ThemeStartupCache.save(context, serverSettings)

        val coldStartDefaults = AdminSettingsEntity()
        assertEquals("OLIVE_GOLD_LUXURY", coldStartDefaults.activeThemeId)

        val hydrated = ThemeStartupCache.applyCachedTheme(context, coldStartDefaults)
        assertEquals("EMERALD_YEMEN", hydrated.activeThemeId)
        assertEquals("#064E3B", hydrated.footerBgColorHex)

        val goldPalette = resolveThemePalette(coldStartDefaults)
        val emeraldPalette = resolveThemePalette(hydrated)
        assertNotEquals(goldPalette.primary, emeraldPalette.primary)
    }

    @Test
    fun themeStartupCache_preservesCustomHexPalette() {
        val custom = AdminSettingsEntity(
            activeThemeId = "CUSTOM_THEME",
            customPrimaryHex = "#0F766E",
            customSecondaryHex = "#115E59",
            customBackgroundHex = "#042F2E",
            customSurfaceHex = "#134E4A"
        )
        ThemeStartupCache.save(context, custom)

        val hydrated = ThemeStartupCache.applyCachedTheme(context, AdminSettingsEntity())
        assertEquals("CUSTOM_THEME", hydrated.activeThemeId)
        assertEquals("#0F766E", hydrated.customPrimaryHex)
        assertEquals("#115E59", hydrated.customSecondaryHex)
        assertEquals("#042F2E", hydrated.customBackgroundHex)
        assertEquals("#134E4A", hydrated.customSurfaceHex)
    }

    @Test
    fun storeItemCard_rendersAllButtonsCleanly_atLargeFontScale() {
        val palette = resolveThemePalette(AdminSettingsEntity(activeThemeId = "EMERALD_YEMEN"))
        val store = StoreEntity(
            id = "store-1",
            name = "متجر النخبة اليمنية للإلكترونيات",
            description = "أجهزة وخدمات معتمدة",
            localNeighborhood = "صنعاء - حدة",
            phone = "777000111",
            isVerified = true,
            isApproved = true
        )

        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.5f)
            ) {
                MaterialTheme(colorScheme = palette.scheme) {
                    StoreItemCard(
                        store = store,
                        themeColors = palette,
                        onClick = {},
                        onChatClick = {},
                        onRequestServiceClick = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("التفاصيل 📋").assertIsDisplayed()
        composeTestRule.onNodeWithText("محادثة 💬").assertIsDisplayed()
        composeTestRule.onNodeWithText("اتصال 📞").assertIsDisplayed()
    }

    @Test
    fun restaurantCard_rendersAllButtonsCleanly_atLargeFontScale() {
        val palette = resolveThemePalette(AdminSettingsEntity(activeThemeId = "OLIVE_GOLD_LUXURY"))
        val restaurant = StoreEntity(
            id = "rest-1",
            name = "مطعم الشيباني الملكي",
            description = "مأكولات يمنية تقليدية",
            localNeighborhood = "صنعاء - التحرير",
            sectionId = "restaurants",
            isVerified = true,
            isApproved = true
        )

        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.5f)
            ) {
                MaterialTheme(colorScheme = palette.scheme) {
                    RestaurantCard(
                        restaurant = restaurant,
                        themeColors = palette,
                        onClick = {},
                        onChatClick = {},
                        onOrderMealClick = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("التفاصيل 📋").assertIsDisplayed()
        composeTestRule.onNodeWithText("محادثة 💬").assertIsDisplayed()
        composeTestRule.onNodeWithText("اطلب 🍕").assertIsDisplayed()
    }

    @Test
    fun bookingCardActionButtons_renderAllProviderActions_atLargeFontScale() {
        val palette = resolveThemePalette(AdminSettingsEntity(activeThemeId = "EMERALD_YEMEN"))
        val booking = BookingEntity(
            id = "b-1",
            serviceName = "صيانة كهرباء",
            status = "PENDING",
            customerName = "أحمد علي",
            customerPhone = "777123456"
        )

        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.5f)
            ) {
                MaterialTheme(colorScheme = palette.scheme) {
                    BookingCardActionButtons(
                        booking = booking,
                        isAdmin = false,
                        isUserTheClient = false,
                        isTerminalState = false,
                        canModifyOrCancel = true,
                        isPaymentFeatureEnabled = false,
                        onStatusChange = { _, _ -> },
                        onEditClick = {},
                        onCancelClick = {},
                        onDeleteClick = {},
                        onOpenChatClick = {},
                        onTrackStatusClick = null,
                        onSubmitPaymentClick = null
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("العميل").assertIsDisplayed()
        composeTestRule.onNodeWithText("قبول الحجز").assertIsDisplayed()
        composeTestRule.onNodeWithText("اعتذار").assertIsDisplayed()
    }
}
