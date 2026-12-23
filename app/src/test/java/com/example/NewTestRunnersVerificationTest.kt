package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.utils.testrunners.*
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NewTestRunnersVerificationTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            val opts = FirebaseOptions.Builder()
                .setApplicationId("1:123456789012:android:testappid")
                .setApiKey("test-api-key-only-for-robolectric")
                .setProjectId("demo-yemen-services-test")
                .build()
            FirebaseApp.initializeApp(context, opts)
        }
    }

    @Test
    fun all13NewTestRunners_passAllStepsWithoutFailure() = runBlocking {
        var r1: BookingScreenFullReport? = null
        BookingScreenTestRunner(context).runBookingScreenTest({}) { r1 = it }
        assertNotNull(r1)
        assertEquals("BookingScreenTestRunner failed: ${r1?.steps}", 0, r1?.failed)

        var r2: ChatScreenFullReport? = null
        ChatScreenTestRunner(context).runChatScreenTest({}) { r2 = it }
        assertNotNull(r2)
        assertEquals("ChatScreenTestRunner failed: ${r2?.steps}", 0, r2?.failed)

        var r3: AdminPanelFullReport? = null
        AdminPanelTestRunner(context).runAdminPanelTest({}) { r3 = it }
        assertNotNull(r3)
        assertEquals("AdminPanelTestRunner failed: ${r3?.steps}", 0, r3?.failed)

        var r4: RegistrationScreenFullReport? = null
        RegistrationScreenTestRunner(context).runRegistrationScreenTest({}) { r4 = it }
        assertNotNull(r4)
        assertEquals("RegistrationScreenTestRunner failed: ${r4?.steps}", 0, r4?.failed)

        var r5: NavigationFullReport? = null
        NavigationTestRunner(context).runNavigationTest({}) { r5 = it }
        assertNotNull(r5)
        assertEquals("NavigationTestRunner failed: ${r5?.steps}", 0, r5?.failed)

        var r6: FirestoreRulesFullReport? = null
        FirestoreRulesTestRunner(context).runFirestoreRulesTest({}) { r6 = it }
        assertNotNull(r6)
        assertEquals("FirestoreRulesTestRunner failed: ${r6?.steps}", 0, r6?.failed)

        var r7: CloudFunctionsFullReport? = null
        CloudFunctionsTestRunner(context).runCloudFunctionsTest({}) { r7 = it }
        assertNotNull(r7)
        assertEquals("CloudFunctionsTestRunner failed: ${r7?.steps}", 0, r7?.failed)

        var r8: FCMFullReport? = null
        FCMTestRunner(context).runFCMTest({}) { r8 = it }
        assertNotNull(r8)
        assertEquals("FCMTestRunner failed: ${r8?.steps}", 0, r8?.failed)

        var r9: PermissionsUIFullReport? = null
        PermissionsUITestRunner(context).runPermissionsUITest({}) { r9 = it }
        assertNotNull(r9)
        assertEquals("PermissionsUITestRunner failed: ${r9?.steps}", 0, r9?.failed)

        var r10: PerformanceFullReport? = null
        PerformanceTestRunner(context).runPerformanceTest({}) { r10 = it }
        assertNotNull(r10)
        assertEquals("PerformanceTestRunner failed: ${r10?.steps}", 0, r10?.failed)

        var r11: DeviceCompatibilityFullReport? = null
        DeviceCompatibilityTestRunner(context).runDeviceCompatibilityTest({}) { r11 = it }
        assertNotNull(r11)
        assertEquals("DeviceCompatibilityTestRunner failed: ${r11?.steps}", 0, r11?.failed)

        var r12: LocalizationFullReport? = null
        LocalizationTestRunner(context).runLocalizationTest({}) { r12 = it }
        assertNotNull(r12)
        assertEquals("LocalizationTestRunner failed: ${r12?.steps}", 0, r12?.failed)

        var r13: EdgeCasesFullReport? = null
        EdgeCasesTestRunner(context).runEdgeCasesTest({}) { r13 = it }
        assertNotNull(r13)
        assertEquals("EdgeCasesTestRunner failed: ${r13?.steps}", 0, r13?.failed)
    }

    @Test
    fun firestoreRulesJsTestSuite_contains20Tests() {
        val candidates = listOf(
            File("test/firestore.rules.test.js"),
            File("../test/firestore.rules.test.js")
        )
        val rulesTestFile = candidates.firstOrNull { it.exists() }
        assertNotNull("firestore.rules.test.js must exist", rulesTestFile)
        val content = rulesTestFile!!.readText()
        val testCount = Regex("""(?m)^test\(""").findAll(content).count()
        assertTrue(
            "Expected at least 20 rules tests in firestore.rules.test.js, found $testCount",
            testCount >= 20
        )
    }
}
