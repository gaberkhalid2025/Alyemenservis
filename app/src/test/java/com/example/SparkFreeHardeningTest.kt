package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AdminSettingsEntity
import com.example.data.repositories.ApiKeyRepositoryImpl
import com.example.utils.AssistantDirectorySnapshot
import com.example.utils.LocalGuideBrain
import com.example.utils.Payment
import com.example.utils.PaymentGatewayIntegration
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SparkFreeHardeningTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("1:896795585945:android:fa9e452a045b811dca7708")
                    .setApiKey("AIzaSyDummyTestKeyForRobolectric123456")
                    .setProjectId("al-yemen-services")
                    .build()
            )
        }
    }

    @Test
    fun `ApiKeyRepositoryImpl stores and retrieves AES-GCM encrypted keys locally on Spark without Cloud Functions`() = runBlocking {
        val repo = ApiKeyRepositoryImpl(FirebaseFirestore.getInstance(), context)
        assertTrue(repo.setApiKey("", "val").isFailure)
        assertTrue(repo.getApiKey("").isFailure)

        val saveRes = repo.setApiKey("SPARK_TEST_KEY", "secret-token-9912")
        assertTrue(saveRes.isSuccess)

        val readRes = repo.getApiKey("SPARK_TEST_KEY")
        assertTrue(readRes.isSuccess)
        assertEquals("secret-token-9912", readRes.getOrNull())

        // Clearing removes the key cleanly
        assertTrue(repo.setApiKey("SPARK_TEST_KEY", "").isSuccess)
        assertEquals("", repo.getApiKey("SPARK_TEST_KEY").getOrNull())
    }

    @Test
    fun `PaymentGatewayIntegration distinguishes local sandbox transactions from live verified payments`() {
        val gateway = PaymentGatewayIntegration(context)
        val payResult = gateway.processPayment(
            Payment(
                userId = "user_777000111",
                amount = 5000.0,
                method = "JEEB",
                currency = "YER",
                transferId = "TRF-102"
            )
        )
        assertTrue(payResult.isSuccess)
        val txId = payResult.getOrNull()?.transactionId
        assertNotNull(txId)
        assertTrue(txId!!.startsWith("TXN-LOCAL-"))

        val verification = gateway.verifyPayment(txId).getOrNull()
        assertNotNull(verification)
        assertFalse("Local sandbox TXN must not masquerade as live verified", verification!!.isValid)
        assertEquals("PENDING_MANUAL_TRANSFER", verification.status)

        val confirmation = gateway.confirmPayment(txId).getOrNull()
        assertNotNull(confirmation)
        assertTrue(confirmation!!.isConfirmed)
    }

    @Test
    fun `LocalGuideBrain answers diverse general and directory queries offline with zero errors`() {
        val brain = LocalGuideBrain(engine = null)
        val snapshot = AssistantDirectorySnapshot(
            providers = emptyList(),
            stores = emptyList(),
            properties = emptyList(),
            categories = emptyList(),
            settings = AdminSettingsEntity(supportPhone = "777000111"),
            currentCityName = "صنعاء",
            jobs = emptyList()
        )

        val queries = listOf(
            "مرحبا كيف حالك",
            "ماذا تستطيع ان تفعل",
            "مشكلة واي فاي بطيء في الهاتف",
            "كيف ابدأ مشروع تجاري ناجح",
            "نصائح للمذاكرة قبل الامتحان",
            "اكلة مندي سريعة للعشاء",
            "سؤال عام عن الطقس والترحيب"
        )

        queries.forEach { q ->
            val msg = brain.answerSync(q, isOnline = false, snapshot = snapshot)
            assertFalse("Reply must never set isError for: $q", msg.isError)
            assertTrue("Reply must be non-empty for: $q", msg.text.isNotBlank())
            assertFalse("Reply must not leak error codes for: $q", msg.text.contains("403") || msg.text.contains("429"))
        }
    }
}
