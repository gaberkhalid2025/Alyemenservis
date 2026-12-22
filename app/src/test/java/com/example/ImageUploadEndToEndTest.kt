package com.example

import com.example.sync.SyncWorker.Companion.toFirestoreMap
import com.example.utils.ImageUploadClient
import com.sun.net.httpserver.HttpServer
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ImageUploadEndToEndTest {

    private lateinit var server: HttpServer
    private lateinit var baseUrl: String
    private val hitPaths = CopyOnWriteArrayList<String>()

    private var authStatus = 200
    private var directIkStatus = 200
    private var proxyStatus = 200
    private var backupStatus = 200
    private var lastProxyContentType = ""
    private var lastDirectHasSignature = false
    private var lastProxyHasBase64 = false

    @Before
    fun setUp() {
        hitPaths.clear()
        authStatus = 200
        directIkStatus = 200
        proxyStatus = 200
        backupStatus = 200
        lastProxyContentType = ""
        lastDirectHasSignature = false
        lastProxyHasBase64 = false

        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val port = server.address.port
        baseUrl = "http://127.0.0.1:$port"

        server.createContext("/primary/auth") { ex ->
            hitPaths.add("/primary/auth")
            val body = if (authStatus == 200) {
                """{"token":"tok_1","expire":1999999999,"signature":"abc123","publicKey":"pub_1","folder":"/alyemenservices/stores/logos","fileName":"shop_1.webp","ownerTag":"owner_u1"}"""
            } else {
                """{"error":"auth failed"}"""
            }
            sendJson(ex, authStatus, body)
        }

        server.createContext("/ik-upload") { ex ->
            hitPaths.add("/ik-upload")
            val raw = ex.requestBody.readBytes().toString(StandardCharsets.UTF_8)
            lastDirectHasSignature = raw.contains("signature") && raw.contains("abc123") && raw.contains("owner_u1")
            val body = if (directIkStatus == 200) {
                """{"url":"https://ik.imagekit.io/alyemenservices/stores/logos/shop_1.webp","fileId":"ik_direct_01"}"""
            } else {
                """{"message":"upstream blocked"}"""
            }
            sendJson(ex, directIkStatus, body)
        }

        server.createContext("/primary/upload") { ex ->
            hitPaths.add("/primary/upload")
            lastProxyContentType = ex.requestHeaders.getFirst("Content-Type").orEmpty()
            val raw = ex.requestBody.readBytes().toString(StandardCharsets.UTF_8)
            lastProxyHasBase64 = raw.contains("fileBase64")
            val body = if (proxyStatus == 200) {
                """{"url":"https://ik.imagekit.io/alyemenservices/stores/photos/proxy_1.webp","fileId":"ik_proxy_02"}"""
            } else {
                """{"error":"proxy down"}"""
            }
            sendJson(ex, proxyStatus, body)
        }

        server.createContext("/backup/auth") { ex ->
            hitPaths.add("/backup/auth")
            sendJson(ex, 404, """{"error":"not found"}""")
        }

        server.createContext("/backup/upload") { ex ->
            hitPaths.add("/backup/upload")
            val body = if (backupStatus == 200) {
                """{"url":"https://ik.imagekit.io/alyemenservices/restaurants/menu_1.webp","fileId":"ik_backup_03"}"""
            } else {
                """{"error":"backup down"}"""
            }
            sendJson(ex, backupStatus, body)
        }

        server.start()
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    private fun sendJson(ex: com.sun.net.httpserver.HttpExchange, code: Int, body: String) {
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        ex.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
        ex.sendResponseHeaders(code, bytes.size.toLong())
        ex.responseBody.use { it.write(bytes) }
    }

    @Test
    fun `store logo uploads directly to ImageKit using backend HMAC signature`() {
        val res = ImageUploadClient.executeUploadPipeline(
            bytes = "RIFFfakewebp".toByteArray(),
            safeFolder = "stores/logos",
            safeFile = "shop_1.webp",
            mimeType = "image/webp",
            token = "valid_firebase_jwt",
            baseUrls = listOf("$baseUrl/primary", "$baseUrl/backup"),
            imageKitUploadUrl = "$baseUrl/ik-upload"
        )
        assertTrue(res.isSuccess)
        assertEquals("ik_direct_01", res.getOrThrow().fileId)
        assertTrue(lastDirectHasSignature)
        assertEquals(listOf("/primary/auth", "/ik-upload"), hitPaths.toList())
    }

    @Test
    fun `when direct ImageKit fails app falls back seamlessly to JSON Base64 proxy`() {
        directIkStatus = 502
        val res = ImageUploadClient.executeUploadPipeline(
            bytes = "RIFFfakewebp".toByteArray(),
            safeFolder = "stores/photos",
            safeFile = "shop_2.webp",
            mimeType = "image/webp",
            token = "valid_firebase_jwt",
            baseUrls = listOf("$baseUrl/primary", "$baseUrl/backup"),
            imageKitUploadUrl = "$baseUrl/ik-upload",
            forceJsonProxy = true
        )
        assertTrue(res.isSuccess)
        assertEquals("ik_proxy_02", res.getOrThrow().fileId)
        assertTrue(lastProxyContentType.contains("application/json"))
        assertTrue(lastProxyHasBase64)
        assertEquals(listOf("/primary/auth", "/ik-upload", "/primary/upload"), hitPaths.toList())
    }

    @Test
    fun `when primary backend returns 503 upload fails over to secondary backup backend`() {
        authStatus = 503
        val res = ImageUploadClient.executeUploadPipeline(
            bytes = "RIFFfakewebp".toByteArray(),
            safeFolder = "restaurants/menus",
            safeFile = "menu_1.webp",
            mimeType = "image/webp",
            token = "valid_firebase_jwt",
            baseUrls = listOf("$baseUrl/primary", "$baseUrl/backup"),
            imageKitUploadUrl = "$baseUrl/ik-upload"
        )
        assertTrue(res.isSuccess)
        assertEquals("ik_backup_03", res.getOrThrow().fileId)
        assertEquals(listOf("/primary/auth", "/backup/auth", "/backup/upload"), hitPaths.toList())
    }

    @Test
    fun `when server rejects caller with 401 upload stops immediately without failover`() {
        authStatus = 401
        val res = ImageUploadClient.executeUploadPipeline(
            bytes = "RIFFfakewebp".toByteArray(),
            safeFolder = "medical/clinics",
            safeFile = "clinic_1.webp",
            mimeType = "image/webp",
            token = "expired_token",
            baseUrls = listOf("$baseUrl/primary", "$baseUrl/backup"),
            imageKitUploadUrl = "$baseUrl/ik-upload"
        )
        assertFalse(res.isSuccess)
        assertEquals(listOf("/primary/auth"), hitPaths.toList())
    }

    @Test
    fun `SyncWorker toFirestoreMap recursively unwraps nested JSON objects and arrays`() {
        val json = JSONObject()
            .put("customerName", "علي")
            .put("nullField", JSONObject.NULL)
            .put("meta", JSONObject().put("source", "offline").put("attempt", 2))
            .put("tags", JSONArray().put("urgent").put("sanaa"))

        val map = json.toFirestoreMap()
        assertEquals("علي", map["customerName"])
        assertEquals(null, map["nullField"])
        @Suppress("UNCHECKED_CAST")
        val meta = map["meta"] as Map<String, Any?>
        assertEquals("offline", meta["source"])
        assertEquals(2, meta["attempt"])
        assertEquals(listOf("urgent", "sanaa"), map["tags"])
    }
}
