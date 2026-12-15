package com.example

import com.example.data.CategoryEntity
import com.example.data.CityEntity
import com.example.data.ProductEntity
import com.example.data.models.ChatMessage
import com.example.data.sync.CatalogBundleSyncEngine
import com.example.data.sync.CdnCatalogSyncManager
import com.example.data.sync.FirestoreDeltaSyncManager
import com.example.data.sync.FirestoreDeltaSyncManager.SyncStrategy
import com.example.data.sync.SeedDatabaseManager
import com.example.data.sync.StatsAggregationManager
import com.example.ui.helpers.RealtimeSyncHelper
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

class QuotaOptimizationPlanTest {

    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    @Test
    fun layer1_seedDatabaseManager_parsesValidAndInvalidPayloadsSafely() {
        val raw = """
            {
              "version": 1,
              "categories": [
                {"id": "cat_001", "name": "سباكة منزلية", "icon": "🚰", "order": 1, "isMainCategory": true}
              ],
              "cities": [
                {"id": "ye_san", "nameAr": "صنعاء", "nameEn": "Sanaa", "icon": "🏔️", "sortOrder": 2}
              ]
            }
        """.trimIndent()
        val parsed = SeedDatabaseManager.parseSeedJson(moshi, raw)
        assertEquals(1, parsed.categories.size)
        assertEquals("cat_001", parsed.categories.first().id)
        assertEquals(1, parsed.cities.size)
        assertEquals("صنعاء", parsed.cities.first().nameAr)

        val empty = SeedDatabaseManager.parseSeedJson(moshi, null)
        assertTrue(empty.categories.isEmpty())
        assertTrue(empty.cities.isEmpty())
    }

    @Test
    fun layer2_catalogBundleSyncEngine_parsesBundleJsonAndHandlesNull() {
        val raw = """
            [
              {"id": "c1", "name": "سباكة", "icon": "🚰", "order": 1},
              {"id": "c2", "name": "كهرباء", "icon": "⚡", "order": 2}
            ]
        """.trimIndent()
        val items = CatalogBundleSyncEngine.parseBundleJson(moshi, raw, CategoryEntity::class.java)
        assertEquals(2, items.size)
        assertEquals("كهرباء", items[1].name)

        val nullSafe = CatalogBundleSyncEngine.parseBundleJson(moshi, null, ProductEntity::class.java)
        assertTrue(nullSafe.isEmpty())
    }

    @Test
    fun layer3_cdnCatalogSyncManager_decodesGzipAndPlainJson() {
        val json = """[{"id":"prod_1","name":"مكيف سبليت","price":120000.0}]"""
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { it.write(json.toByteArray(Charsets.UTF_8)) }
        val gzipBytes = bos.toByteArray()

        val decodedGzip = CdnCatalogSyncManager.decodeCdnPayload(gzipBytes)
        val decodedPlain = CdnCatalogSyncManager.decodeCdnPayload(json.toByteArray(Charsets.UTF_8))

        assertEquals(json, decodedGzip)
        assertEquals(json, decodedPlain)
        val parsed = CatalogBundleSyncEngine.parseBundleJson(moshi, decodedGzip, ProductEntity::class.java)
        assertEquals(1, parsed.size)
        assertEquals("prod_1", parsed.first().id)
    }

    @Test
    fun layer4_deltaSyncDecisionAndBounds_preserveFreeTierQuota() {
        assertEquals(
            SyncStrategy.SKIP,
            FirestoreDeltaSyncManager.decideSyncStrategy(
                localVersion = 3L,
                localFullVersion = 1L,
                remoteVersion = 3L,
                remoteFullVersion = 1L,
                lastSyncAt = 1_700_000_000_000L,
                isCacheEmpty = false
            )
        )
        assertEquals(
            SyncStrategy.DELTA,
            FirestoreDeltaSyncManager.decideSyncStrategy(
                localVersion = 3L,
                localFullVersion = 1L,
                remoteVersion = 4L,
                remoteFullVersion = 1L,
                lastSyncAt = 1_700_000_000_000L,
                isCacheEmpty = false
            )
        )
        assertTrue(RealtimeSyncHelper.REALTIME_QUERY_LIMIT <= 20L)
        assertTrue(RealtimeSyncHelper.ON_DEMAND_FETCH_LIMIT <= 50L)
    }

    @Test
    fun layer5_denormalizedChatParticipantUidsAndStatsConstants() {
        val msg = ChatMessage(
            id = "m1",
            channelId = "ch1",
            senderId = "u1",
            message = "مرحباً",
            participantUids = listOf("u1", "u2")
        )
        assertEquals(listOf("u1", "u2"), msg.participantUids)
        assertEquals("agg_stats", StatsAggregationManager.AGG_COLLECTION)
        assertEquals("global", StatsAggregationManager.GLOBAL_DOC)
        assertEquals("catalogs", CatalogBundleSyncEngine.BUNDLES_COLLECTION)
    }
}
