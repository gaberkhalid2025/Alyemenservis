package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.CatalogItemEntity
import com.example.data.local.CatalogParser
import com.example.utils.ArabicNormalizer
import com.example.utils.FsMeter
import com.example.utils.ImageKitUrl
import com.example.utils.ImageUploadClient
import com.example.utils.QuotaGuard
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.StringReader

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ImageKitAndSparkQuotaUnitTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        QuotaGuard.reset()
        FsMeter.forceEnabledForTest = true
        FsMeter.reset()
    }

    @After
    fun tearDown() {
        db.close()
        QuotaGuard.reset()
        FsMeter.forceEnabledForTest = false
        FsMeter.reset()
    }

    @Test
    fun `ImageKitUrl detects endpoint and builds idempotent webp thumbnail URLs`() {
        val raw = "https://ik.imagekit.io/alyemenservices/stores/logos/s1.webp"
        assertTrue(ImageKitUrl.isImageKitUrl(raw))
        val thumb = ImageKitUrl.thumb(raw, widthPx = 400, quality = 78)
        assertEquals("$raw?tr=w-400,f-webp,q-78", thumb)
        // Idempotent when tr= already exists
        assertEquals(thumb, ImageKitUrl.thumb(thumb, widthPx = 200))

        // Non-ImageKit URLs and data URLs must pass through unchanged
        val external = "https://example.com/photo.jpg"
        assertFalse(ImageKitUrl.isImageKitUrl(external))
        assertEquals(external, ImageKitUrl.thumb(external))

        val dataUrl = "data:image/webp;base64,UklGRh4="
        assertFalse(ImageKitUrl.isImageKitUrl(dataUrl))
        assertEquals(dataUrl, ImageKitUrl.thumb(dataUrl))
    }

    @Test
    fun `ImageUploadClient blocks sensitive KYC paths from public CDN`() {
        assertTrue(ImageUploadClient.isSensitivePath("providers/p1/id_card.webp"))
        assertTrue(ImageUploadClient.isSensitivePath("providers/p1/selfie.jpg"))
        assertTrue(ImageUploadClient.isSensitivePath("users/u1/kyc/passport.webp"))
        assertTrue(ImageUploadClient.isSensitivePath("drivers/d1/license.png"))

        assertFalse(ImageUploadClient.isSensitivePath("providers/p1/profile.webp"))
        assertFalse(ImageUploadClient.isSensitivePath("stores/s1/products/item.webp"))
        assertFalse(ImageUploadClient.isSensitivePath("chat/c1/msg1.webp"))
    }

    @Test
    fun `ImageUploadClient maps storage paths to safe folders and file kinds`() {
        assertEquals(
            ImageUploadClient.ImageKinds.CHAT_IMAGE,
            ImageUploadClient.ImageKinds.fromStoragePath("chat/room1/m1.webp")
        )
        assertEquals(
            ImageUploadClient.ImageKinds.STORE_LOGO,
            ImageUploadClient.ImageKinds.fromStoragePath("stores/s1/logo.webp")
        )
        assertEquals(
            ImageUploadClient.ImageKinds.STORE_PRODUCT,
            ImageUploadClient.ImageKinds.fromStoragePath("stores/s1/products/p1.webp")
        )
        assertEquals("stores/s1/products", ImageUploadClient.folderFromStoragePath("stores/s1/products/p1.webp"))
        assertEquals("uploads", ImageUploadClient.folderFromStoragePath("../.."))
    }

    @Test
    fun `QuotaGuard trips circuit breaker and resets cleanly`() {
        val now = 1_000_000L
        assertFalse(QuotaGuard.isExhausted(now))
        QuotaGuard.markExhausted(cooldownMs = 30_000L, nowMs = now)
        assertTrue(QuotaGuard.isExhausted(now + 10_000L))
        assertTrue(QuotaGuard.isExhaustedFlow.value)
        assertTrue(QuotaGuard.remainingCooldownSeconds(now + 10_000L) in 19L..20L)
        assertFalse(QuotaGuard.isExhausted(now + 31_000L))
        assertFalse(QuotaGuard.isExhaustedFlow.value)
    }

    @Test
    fun `FsMeter tracks per-tag and total reads only when enabled`() {
        FsMeter.add("catalog:STORES", 12)
        FsMeter.add("catalog:STORES", 8)
        FsMeter.add("catalog:PROVIDERS", 5)
        assertEquals(25, FsMeter.totalReads())
        assertEquals(20, FsMeter.snapshot()["catalog:STORES"])
        assertEquals(5, FsMeter.snapshot()["catalog:PROVIDERS"])
        FsMeter.reset()
        assertEquals(0, FsMeter.totalReads())
    }

    @Test
    fun `CatalogParser streams items, tracks maxUpdatedAt, and rejects untrusted image hosts`() {
        val json = """
            {
              "version": 1,
              "section": "STORES",
              "maxUpdatedAt": 1000,
              "items": [
                {
                  "id": "s1",
                  "name": "سوبر ماركت الأمل",
                  "categoryId": "grocery",
                  "cityId": "sanaa",
                  "lat": 15.3694,
                  "lng": 44.1910,
                  "phone": "+967-777-111-222",
                  "imageUrl": "https://ik.imagekit.io/alyemenservices/stores/s1.webp",
                  "updatedAt": 5000
                },
                {
                  "id": "s2",
                  "name": "مطعم غير موثوق الصورة",
                  "categoryId": "food",
                  "cityId": "aden",
                  "lat": 0.0,
                  "lng": 0.0,
                  "imageUrl": "https://evil.example.com/pixel.png",
                  "updatedAt": 4000
                }
              ]
            }
        """.trimIndent()

        val parsed = mutableListOf<CatalogItemEntity>()
        val result = CatalogParser.parse(StringReader(json)) { parsed.addAll(it) }

        assertEquals(2, result.count)
        assertEquals(5000L, result.header.maxUpdatedAt)
        assertEquals(2, parsed.size)

        val s1 = parsed[0]
        assertEquals("STORES:s1", s1.key)
        assertEquals("https://ik.imagekit.io/alyemenservices/stores/s1.webp", s1.imageUrl)
        assertEquals("+967777111222", s1.phone)
        assertEquals(ArabicNormalizer.normalize("سوبر ماركت الأمل"), s1.normalizedName)

        val s2 = parsed[1]
        assertNull("Untrusted host imageUrl must be rejected", s2.imageUrl)
        assertNull("Zero lat/lng must be treated as missing", s2.lat)
        assertNull("Zero lat/lng must be treated as missing", s2.lng)
    }

    @Test
    fun `CatalogDao inserts filters searches and deletes items cleanly`() = runBlocking {
        val dao = db.catalogDao()
        val items = listOf(
            CatalogItemEntity(
                key = "STORES:a",
                section = "STORES",
                id = "a",
                name = "صيدلية الشفاء",
                normalizedName = ArabicNormalizer.normalize("صيدلية الشفاء"),
                categoryId = "pharmacy",
                cityId = "sanaa",
                lat = 15.35,
                lng = 44.20,
                phone = "777000111",
                whatsapp = null,
                address = "شارع حدة",
                imageUrl = "https://ik.imagekit.io/alyemenservices/stores/a.webp",
                isVerified = true,
                sortOrder = 2,
                updatedAt = 100L,
                extraJson = null
            ),
            CatalogItemEntity(
                key = "STORES:b",
                section = "STORES",
                id = "b",
                name = "مطعم عدن",
                normalizedName = ArabicNormalizer.normalize("مطعم عدن"),
                categoryId = "food",
                cityId = "aden",
                lat = 12.80,
                lng = 45.03,
                phone = "777000222",
                whatsapp = null,
                address = "كريتر",
                imageUrl = null,
                isVerified = true,
                sortOrder = 1,
                updatedAt = 200L,
                extraJson = null
            )
        )
        dao.insertAll(items)
        assertEquals(2, dao.countBySection("STORES"))

        val sanaaOnly = dao.observeFiltered("STORES", cityId = "sanaa").first()
        assertEquals(1, sanaaOnly.size)
        assertEquals("a", sanaaOnly.first().id)

        val searchHits = dao.searchByName("STORES", ArabicNormalizer.normalize("الشفاء"))
        assertEquals(1, searchHits.size)
        assertEquals("a", searchHits.first().id)

        dao.deleteByKeys(listOf("STORES:b"))
        assertEquals(1, dao.countBySection("STORES"))
        assertNull(dao.getByKey("STORES:b"))
    }

    @Test
    fun `CatalogRepository seeds real bundled categories and cities from assets with zero network`() = runBlocking {
        val repo = com.example.data.repositories.CatalogRepository(
            context = context,
            db = db,
            prefs = com.example.data.sync.DeltaPrefs(context)
        )
        val counts = repo.seedAllFromAssetsIfEmpty()
        assertEquals(16, counts[com.example.data.local.CatalogSection.CATEGORIES])
        assertEquals(22, counts[com.example.data.local.CatalogSection.CITIES])
        assertEquals(0, counts[com.example.data.local.CatalogSection.STORES])

        // Re-running must be a no-op since tables are already populated
        val secondRun = repo.seedAllFromAssetsIfEmpty()
        assertEquals(0, secondRun[com.example.data.local.CatalogSection.CATEGORIES])
        assertEquals(0, secondRun[com.example.data.local.CatalogSection.CITIES])

        // Arabic search works offline immediately
        val cityHits = repo.searchByName(com.example.data.local.CatalogSection.CITIES, "صنعاء")
        assertTrue(cityHits.isNotEmpty())
        val catHits = repo.searchByName(com.example.data.local.CatalogSection.CATEGORIES, "شمسيه")
        assertTrue("Normalized Arabic search must match شمسية/شمسيه", catHits.isNotEmpty())
    }

    @Test
    fun `ImageUploadClient uses live HTTPS worker URL and validates ImageKit upload JSON`() {
        assertTrue(ImageUploadClient.isConfigured())
        assertTrue(ImageUploadClient.workerBaseUrl().startsWith("https://"))

        val valid = ImageUploadClient.parseUploadResponse(
            """{"url":"https://ik.imagekit.io/alyemenservices/stores/s1.webp","fileId":"file_12345678"}"""
        )
        assertTrue(valid.isSuccess)
        assertEquals("file_12345678", valid.getOrThrow().fileId)

        val evil = ImageUploadClient.parseUploadResponse(
            """{"url":"https://evil.example.com/x.webp","fileId":"file_12345678"}"""
        )
        assertTrue("Non-ImageKit URL must be rejected", evil.isFailure)

        val missingId = ImageUploadClient.parseUploadResponse(
            """{"url":"https://ik.imagekit.io/alyemenservices/stores/s1.webp","fileId":""}"""
        )
        assertTrue("Missing fileId must be rejected", missingId.isFailure)
    }

    @Test
    fun `ResilientImageDns parses DoH A records and detects poisoned local IPs`() {
        val sampleDoh = """
            {"Status":0,"Answer":[
              {"name":"image-upload.maa736462.workers.dev","type":5,"TTL":300,"data":"example.edge."},
              {"name":"image-upload.maa736462.workers.dev","type":1,"TTL":300,"data":"104.21.51.75"},
              {"name":"image-upload.maa736462.workers.dev","type":1,"TTL":300,"data":"172.67.177.64"},
              {"name":"bad","type":1,"TTL":300,"data":"999.1.1.1"}
            ]}
        """.trimIndent()
        val ips = com.example.utils.ResilientImageDns.parseDnsJsonAddresses(sampleDoh)
        assertEquals(listOf("104.21.51.75", "172.67.177.64"), ips)

        assertTrue(com.example.utils.ResilientImageDns.isPublicServiceHost("image-upload.maa736462.workers.dev"))
        assertTrue(com.example.utils.ResilientImageDns.isPublicServiceHost("ik.imagekit.io"))
        assertTrue(com.example.utils.ResilientImageDns.isPublicServiceHost("d28h3jm4r3crf8.cloudfront.net"))
        assertTrue(com.example.utils.ResilientImageDns.isLiteralIp("1.1.1.1"))
        assertFalse(com.example.utils.ResilientImageDns.isLiteralIp("ik.imagekit.io"))

        assertTrue(com.example.utils.ResilientImageDns.isSuspiciousPublicIp(java.net.InetAddress.getByName("127.0.0.1")))
        assertTrue(com.example.utils.ResilientImageDns.isSuspiciousPublicIp(java.net.InetAddress.getByName("0.0.0.0")))
        assertFalse(com.example.utils.ResilientImageDns.isSuspiciousPublicIp(java.net.InetAddress.getByName("104.21.51.75")))
    }
}
