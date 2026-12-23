package com.example.ui.viewmodels

import android.content.Context
import com.example.ui.helpers.AppPreferenceHelper
import com.example.utils.SecurityCryptoUtils
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CriticalFlowsRegressionTest {

    private val firestoreRulesRecoveryNotifAllowlist = setOf(
        "id", "title", "message", "targetType", "targetValue", "targetAudience",
        "notificationType", "timestamp", "createdAt", "dedupKey", "senderId",
        "isRead", "fcmSent"
    )

    @Test
    fun `password recovery admin notification map strictly matches firestore rules allowlist`() {
        val delegate = SettingsPasswordRecoveryAndCleanupDelegate(mockk<SettingsViewModel>(relaxed = true))
        val notif = delegate.buildPasswordRecoveryAdminNotifMap(
            notifId = "reset_abc12345",
            cleanPhone = "771234567",
            now = 1_700_000_000_000L
        )

        assertTrue("Expected <= 14 keys, got ${notif.keys.size}", notif.keys.size <= 14)
        assertTrue(
            "Unexpected keys outside firestore.rules allowlist: ${notif.keys - firestoreRulesRecoveryNotifAllowlist}",
            firestoreRulesRecoveryNotifAllowlist.containsAll(notif.keys)
        )
        assertEquals("ADMIN_ONLY", notif["targetType"])
        assertEquals("ADMIN", notif["targetValue"])
        assertEquals("ADMIN_ONLY", notif["targetAudience"])
        assertEquals("PASSWORD_RECOVERY", notif["notificationType"])
        assertEquals(false, notif["isRead"])
        assertEquals(false, notif["fcmSent"])
        assertTrue((notif["title"] as String).length <= 140)
        assertTrue((notif["message"] as String).length <= 500)
    }

    @Test
    fun `join_request_phone persists encrypted with enc prefix and survives restart decrypt`() {
        val context: Context = RuntimeEnvironment.getApplication()
        val prefs = AppPreferenceHelper()
        prefs.clearJoinRequestPhone(context)

        prefs.setJoinRequestPhone(context, "771234567")

        val rawStored = context.getSharedPreferences("yemen_service_prefs", Context.MODE_PRIVATE)
            .getString("join_request_phone", "")
            .orEmpty()
        assertTrue("Expected enc:: prefix on stored join_request_phone", rawStored.startsWith("enc::"))
        assertEquals("771234567", prefs.getJoinRequestPhone(context))
        // Verifies AuthSessionAndFcmHelper path (SecurityCryptoUtils.decrypt without manual strip)
        assertEquals("771234567", SecurityCryptoUtils.decrypt(rawStored))
    }

    @Test
    fun `password_recovery_waiting_phone persists encrypted and clears cleanly`() {
        val context: Context = RuntimeEnvironment.getApplication()
        val prefs = AppPreferenceHelper()
        prefs.setPasswordRecoveryWaitingPhone(context, "")

        prefs.setPasswordRecoveryWaitingPhone(context, "733221100")

        val rawStored = context.getSharedPreferences("yemen_service_prefs", Context.MODE_PRIVATE)
            .getString("password_recovery_waiting_phone", "")
            .orEmpty()
        assertTrue("Expected enc:: prefix on stored waiting phone", rawStored.startsWith("enc::"))
        assertEquals("733221100", prefs.getPasswordRecoveryWaitingPhone(context))
        assertEquals("733221100", SecurityCryptoUtils.decrypt(rawStored))

        prefs.setPasswordRecoveryWaitingPhone(context, "")
        assertFalse(
            context.getSharedPreferences("yemen_service_prefs", Context.MODE_PRIVATE)
                .contains("password_recovery_waiting_phone")
        )
    }

    @Test
    fun `resetAccountPassword fails honestly and invokes callback false when unauthorized`() {
        val mockVm = mockk<SettingsViewModel>(relaxed = true)
        io.mockk.every { mockVm.mainViewModel.adminViewModel.adminRole.value } returns "GUEST"
        val delegate = SettingsPasswordRecoveryAndCleanupDelegate(mockVm)

        var callbackCalled = false
        var callbackOk = true
        var callbackMsg: String? = null
        delegate.resetAccountPassword("STORE", "770111666", "StrongPass1") { ok, msg ->
            callbackCalled = true
            callbackOk = ok
            callbackMsg = msg
        }

        assertTrue(callbackCalled)
        assertFalse(callbackOk)
        assertTrue(callbackMsg?.contains("غير مصرح") == true)
    }
}
