package com.example

import com.example.utils.ImageUploadClient
import com.example.utils.ResilientImageDns
import com.example.utils.TrustedBackendClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppwriteBackendIntegrationTest {

    @Test
    fun `ImageUploadClient orders Appwrite first and Cloudflare Worker as backup`() {
        val defaults = ImageUploadClient.candidateBaseUrls()
        assertEquals(
            listOf(
                "https://alyemen-backend.fra.appwrite.run",
                "https://image-upload.maa736462.workers.dev"
            ),
            defaults
        )

        val deduped = ImageUploadClient.candidateBaseUrls(
            primary = "https://same.example.com",
            backup = "https://same.example.com/"
        )
        assertEquals(listOf("https://same.example.com"), deduped)

        val primaryOnly = ImageUploadClient.candidateBaseUrls(
            primary = "https://alyemen-backend.fra.appwrite.run",
            backup = ""
        )
        assertEquals(listOf("https://alyemen-backend.fra.appwrite.run"), primaryOnly)
    }

    @Test
    fun `ResilientImageDns guards Appwrite hosts against poisoned local IPs`() {
        assertTrue(ResilientImageDns.isPublicServiceHost("fra.cloud.appwrite.io"))
        assertTrue(ResilientImageDns.isPublicServiceHost("alyemen-backend.fra.appwrite.run"))
        assertFalse(ResilientImageDns.isPublicServiceHost("localhost"))
    }

    @Test
    fun `TrustedBackendClient validates HTTPS endpoint configuration and defaults to live Appwrite`() {
        assertTrue(TrustedBackendClient.isConfigured())
        assertEquals("https://alyemen-backend.fra.appwrite.run", TrustedBackendClient.baseUrl())
        assertTrue(TrustedBackendClient.isValidHttpsEndpoint("https://alyemen-backend.fra.appwrite.run"))
        assertFalse(TrustedBackendClient.isValidHttpsEndpoint("http://insecure.appwrite.run"))
        assertFalse(TrustedBackendClient.isValidHttpsEndpoint(""))
    }

    @Test
    fun `BuildConfig carries Appwrite project ID, Frankfurt endpoint, and live function URL`() {
        assertEquals("6b292e86002d9ddb0954", BuildConfig.APPWRITE_PROJECT_ID)
        assertEquals("https://fra.cloud.appwrite.io/v1", BuildConfig.APPWRITE_ENDPOINT)
        assertEquals("https://alyemen-backend.fra.appwrite.run", BuildConfig.APPWRITE_FUNCTION_URL)
    }

    @Test
    fun `TrustedBackendClient treats 4xx as authoritative rejections and 5xx or IO as transient`() {
        listOf(400, 401, 403, 404, 409).forEach { code ->
            assertTrue(
                "Expected $code to be authoritative",
                TrustedBackendClient.isAuthoritativeRejection(TrustedBackendClient.ServerException(code, "rejected"))
            )
        }
        listOf(500, 502, 503, 504).forEach { code ->
            assertFalse(
                "Expected $code to be transient",
                TrustedBackendClient.isAuthoritativeRejection(TrustedBackendClient.ServerException(code, "down"))
            )
        }
        assertFalse(TrustedBackendClient.isAuthoritativeRejection(java.io.IOException("timeout")))
        assertFalse(TrustedBackendClient.isAuthoritativeRejection(null))
    }
}
