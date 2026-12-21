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
    fun `ImageUploadClient orders unique HTTPS backends for automatic failover`() {
        val both = ImageUploadClient.candidateBaseUrls(
            primary = "https://image-upload.maa736462.workers.dev/",
            backup = "https://6b292e.fra.appwrite.run/"
        )
        assertEquals(
            listOf("https://image-upload.maa736462.workers.dev", "https://6b292e.fra.appwrite.run"),
            both
        )

        val deduped = ImageUploadClient.candidateBaseUrls(
            primary = "https://same.example.com",
            backup = "https://same.example.com/"
        )
        assertEquals(listOf("https://same.example.com"), deduped)

        val primaryOnly = ImageUploadClient.candidateBaseUrls(
            primary = "https://image-upload.maa736462.workers.dev",
            backup = ""
        )
        assertEquals(listOf("https://image-upload.maa736462.workers.dev"), primaryOnly)
    }

    @Test
    fun `ResilientImageDns guards Appwrite hosts against poisoned local IPs`() {
        assertTrue(ResilientImageDns.isPublicServiceHost("fra.cloud.appwrite.io"))
        assertTrue(ResilientImageDns.isPublicServiceHost("alyemen-img.fra.appwrite.run"))
        assertFalse(ResilientImageDns.isPublicServiceHost("localhost"))
    }

    @Test
    fun `TrustedBackendClient validates HTTPS endpoint configuration`() {
        assertTrue(TrustedBackendClient.isValidHttpsEndpoint("https://alyemen.fra.appwrite.run"))
        assertFalse(TrustedBackendClient.isValidHttpsEndpoint("http://insecure.appwrite.run"))
        assertFalse(TrustedBackendClient.isValidHttpsEndpoint(""))
    }

    @Test
    fun `BuildConfig carries Appwrite project ID and Frankfurt endpoint`() {
        assertEquals("6b292e86002d9ddb0954", BuildConfig.APPWRITE_PROJECT_ID)
        assertEquals("https://fra.cloud.appwrite.io/v1", BuildConfig.APPWRITE_ENDPOINT)
    }
}
