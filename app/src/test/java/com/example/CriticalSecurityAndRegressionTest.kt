package com.example

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.example.data.AdminSettingsEntity
import com.example.ui.helpers.AppPreferenceHelper
import com.example.ui.screens.map.utils.OfflineTileInterceptor
import com.example.ui.theme.BookingStatusColors
import com.example.utils.DateFormatter
import com.example.utils.PermissionManager
import com.example.utils.SecurityCryptoUtils
import com.google.firebase.firestore.Exclude
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CriticalSecurityAndRegressionTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `generateStrongTempPassword produces policy-compliant strong password`() {
        val passwords = (1..10).map { SecurityCryptoUtils.generateStrongTempPassword(10) }
        passwords.forEach { pw ->
            assertTrue("Length must be >= 10", pw.length >= 10)
            assertNotEquals("1234", pw)
            assertTrue("Must contain uppercase", pw.any { it.isUpperCase() })
            assertTrue("Must contain lowercase", pw.any { it.isLowerCase() })
            assertTrue("Must contain digit", pw.any { it.isDigit() })
            assertTrue("Must pass validatePasswordPolicy", SecurityCryptoUtils.validatePasswordPolicy(pw).first)
        }
        assertTrue("Generated passwords should be randomized", passwords.distinct().size > 5)
    }

    @Test
    fun `SecurityCryptoUtils encrypt and decrypt cross-device round-trip succeeds with random IV`() {
        val plain = "AlYemen_Secret_2026_صنعاء"
        val enc1 = SecurityCryptoUtils.encrypt(plain)
        val enc2 = SecurityCryptoUtils.encrypt(plain)
        assertNotEquals(plain, enc1)
        assertNotEquals("Same plaintext must produce distinct ciphertexts via random IV", enc1, enc2)
        assertEquals(plain, SecurityCryptoUtils.decrypt(enc1))
        assertEquals(plain, SecurityCryptoUtils.decrypt(enc2))

        val crossEnc = SecurityCryptoUtils.encryptCrossDevice(plain)
        assertNotEquals(plain, crossEnc)
        assertTrue("Cross-device cipher must use gcm3:", crossEnc.startsWith("gcm3:"))
        assertTrue(SecurityCryptoUtils.isEncryptedPayload(crossEnc))
        assertTrue(SecurityCryptoUtils.isEncryptedPayload("gcm2:abc"))
        assertEquals(plain, SecurityCryptoUtils.decryptCrossDevice(crossEnc))
    }

    @Test
    fun `AppPreferenceHelper normalizePhoneNumber normalizes all Yemeni formats consistently`() {
        val expected = "777123456"
        assertEquals(expected, AppPreferenceHelper.normalizePhoneNumber("777123456"))
        assertEquals(expected, AppPreferenceHelper.normalizePhoneNumber("+967777123456"))
        assertEquals(expected, AppPreferenceHelper.normalizePhoneNumber("00967777123456"))
        assertEquals(expected, AppPreferenceHelper.normalizePhoneNumber("967777123456"))
        assertEquals(expected, AppPreferenceHelper.normalizePhoneNumber("0777123456"))
        assertEquals(expected, AppPreferenceHelper.normalizePhoneNumber(" +967 777-123-456 "))
    }

    @Test
    fun `OfflineTileInterceptor blocks legacy Carto and map assets use MapLibre GL with zero Leaflet`() {
        val blockedBasemaps = OfflineTileInterceptor.intercept(
            context,
            "https://a.basemaps.cartocdn.com/light_all/15/19200/14100.png"
        )
        assertEquals(404, blockedBasemaps?.statusCode)

        val blockedCartoApi = OfflineTileInterceptor.intercept(
            context,
            "https://carto.com/basemaps/rastertiles/voyager/10/100/100.png"
        )
        assertEquals(404, blockedCartoApi?.statusCode)

        val assets = context.assets.list("")?.toSet() ?: emptySet()
        assertFalse("leaflet.js must be removed", assets.contains("leaflet.js"))
        assertFalse("leaflet.css must be removed", assets.contains("leaflet.css"))
        assertFalse("leaflet.markercluster.js must be removed", assets.contains("leaflet.markercluster.js"))
        assertTrue("maplibre-gl.js must exist", assets.contains("maplibre-gl.js"))
        assertTrue("maplibre-gl.css must exist", assets.contains("maplibre-gl.css"))

        val mapHtml = context.assets.open("map.html").bufferedReader().use { it.readText() }
        assertTrue("map.html must initialize MapLibre GL", mapHtml.contains("maplibregl", ignoreCase = true))
        assertFalse("map.html must not contain Leaflet references", mapHtml.contains("leaflet", ignoreCase = true))
        assertFalse("map.html must not contain cartocdn URLs", mapHtml.contains("cartocdn.com", ignoreCase = true))
        assertFalse("map.html must not contain carto basemap URLs", mapHtml.contains("carto.com/basemaps", ignoreCase = true))
    }

    @Test
    fun `PaymentGatewayIntegration rejects non-positive amounts and unsupported methods`() {
        val gateway = com.example.utils.PaymentGatewayIntegration(context)
        val zeroResult = gateway.processPayment(com.example.utils.Payment(userId = "u1", amount = 0.0, method = "CASH"))
        assertTrue("Non-positive payment amount must fail", zeroResult.isFailure)
        val badMethod = gateway.processPayment(com.example.utils.Payment(userId = "u1", amount = 1000.0, method = "INVALID_GATEWAY"))
        assertTrue("Unsupported payment method must fail", badMethod.isFailure)
    }

    @Test
    fun `PermissionManager and manifest comply with Play Policy photo picker without broad storage perms`() {
        val forbidden = setOf(
            "android.permission.READ_MEDIA_IMAGES",
            "android.permission.READ_MEDIA_VIDEO",
            "android.permission.READ_EXTERNAL_STORAGE"
        )
        val hasStorageField = PermissionManager::class.java.declaredFields.any { field ->
            field.name.contains("STORAGE", ignoreCase = true) || field.name.contains("READ_MEDIA", ignoreCase = true)
        }
        assertFalse("PermissionManager must not expose broad storage permissions", hasStorageField)

        val pkgInfo = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val requested = pkgInfo.requestedPermissions?.toSet() ?: emptySet()
        assertTrue(
            "AndroidManifest must not request broad storage media permissions: ${requested.intersect(forbidden)}",
            requested.intersect(forbidden).isEmpty()
        )
    }

    @Test
    fun `DateFormatter US and UTC formatters output expected canonical strings`() {
        val fixedEpochMs = 1767225600000L // 2026-01-01T00:00:00Z
        assertEquals("2026-01-01T00:00:00Z", DateFormatter.formatIsoUtc(fixedEpochMs))
        assertTrue(DateFormatter.formatDateDashUs(fixedEpochMs).matches(Regex("\\d{4}-\\d{2}-\\d{2}")))
        assertTrue(DateFormatter.formatDateKeyUs(fixedEpochMs).matches(Regex("\\d{8}")))
    }

    @Test
    fun `AdminSettingsEntity excludes ownerPassword and omits adminPassword`() {
        val hasAdminPasswordGetter = try {
            AdminSettingsEntity::class.java.getDeclaredMethod("getAdminPassword")
            true
        } catch (_: NoSuchMethodException) {
            false
        }
        assertFalse(hasAdminPasswordGetter)

        val ownerPassMethod = AdminSettingsEntity::class.java.getDeclaredMethod("getOwnerPassword")
        assertTrue(ownerPassMethod.isAnnotationPresent(Exclude::class.java))
    }

    @Test
    fun `BookingStatusColors unifies ACCEPTED and APPROVED status styling and labels`() {
        assertEquals(
            BookingStatusColors.getBookingStatusLabel("ACCEPTED"),
            BookingStatusColors.getBookingStatusLabel("APPROVED")
        )
        assertEquals(
            BookingStatusColors.getBookingStatusColor("ACCEPTED"),
            BookingStatusColors.getBookingStatusColor("APPROVED")
        )
    }

    @Test
    fun `SecureAdminStorage revokes previous password hash immediately when rotated`() {
        val storedFirst = com.example.utils.SecureAdminStorage.storeCredentials(
            context = context,
            ownerEmail = com.example.utils.SecureAdminStorage.DEFAULT_OWNER_EMAIL,
            ownerPassword = "InitialVaultPass2026"
        )
        assertTrue(storedFirst)
        assertTrue(
            com.example.utils.SecureAdminStorage.verifyFallbackCredentials(
                context = context,
                email = com.example.utils.SecureAdminStorage.DEFAULT_OWNER_EMAIL,
                password = "InitialVaultPass2026",
                role = "OWNER"
            )
        )

        val rotated = com.example.utils.SecureAdminStorage.storeCredentials(
            context = context,
            ownerEmail = com.example.utils.SecureAdminStorage.DEFAULT_OWNER_EMAIL,
            ownerPassword = "RotatedVaultPass99"
        )
        assertTrue(rotated)
        assertFalse(
            "Old rotated password must be revoked",
            com.example.utils.SecureAdminStorage.verifyFallbackCredentials(
                context = context,
                email = com.example.utils.SecureAdminStorage.DEFAULT_OWNER_EMAIL,
                password = "InitialVaultPass2026",
                role = "OWNER"
            )
        )
        assertTrue(
            com.example.utils.SecureAdminStorage.verifyFallbackCredentials(
                context = context,
                email = com.example.utils.SecureAdminStorage.DEFAULT_OWNER_EMAIL,
                password = "RotatedVaultPass99",
                role = "OWNER"
            )
        )
    }

    @Test
    fun `AdminPermissionsViewModel fails closed for unknown or untrusted roles`() {
        val permissionsVm = com.example.ui.screens.admin.permissions.AdminPermissionsViewModel()
        permissionsVm.selectRole("UNKNOWN_UNTRUSTED_ROLE")
        assertTrue(
            "Unknown role must resolve to empty permissions set",
            permissionsVm.activePermissions.value.isEmpty()
        )
        permissionsVm.selectRole("GUEST")
        assertTrue(
            "GUEST role must resolve to empty permissions set",
            permissionsVm.activePermissions.value.isEmpty()
        )
    }

    @Test
    fun `SecurityCryptoUtils validatePasswordPolicy enforces letters and digits and rejects weak passwords`() {
        assertFalse(SecurityCryptoUtils.validatePasswordPolicy("12345678").first)
        assertFalse(SecurityCryptoUtils.validatePasswordPolicy("abcdefg").first)
        assertFalse(SecurityCryptoUtils.validatePasswordPolicy("Abc12").first)
        assertFalse(SecurityCryptoUtils.validatePasswordPolicy("yemen2026").first)
        assertTrue(SecurityCryptoUtils.validatePasswordPolicy("YemenApp77").first)
    }

    @Test
    fun `SecurityCryptoUtils sanitizeInput preserves Arabic text and quotes while stripping script and HTML payloads`() {
        val raw = "مرحبا 'أحمد' \"صنعاء\" <script>alert(1)</script> <b>اختبار</b> javascript:void(0)"
        val cleaned = SecurityCryptoUtils.sanitizeInput(raw)
        assertTrue(cleaned.contains("مرحبا 'أحمد' \"صنعاء\""))
        assertTrue(cleaned.contains("اختبار"))
        assertFalse(cleaned.contains("<script", ignoreCase = true))
        assertFalse(cleaned.contains("alert(1)"))
        assertFalse(cleaned.contains("javascript:", ignoreCase = true))
        assertFalse(cleaned.contains("<b>"))
    }
}
