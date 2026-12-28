package com.example.data.sync

import android.content.Context
import android.content.SharedPreferences
import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.CatalogDao
import com.example.data.local.CatalogItemEntity
import com.example.data.local.CatalogMapper
import com.example.data.local.CatalogParser
import com.example.data.local.CatalogSection
import com.example.utils.FsMeter
import com.example.utils.QuotaGuard
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStreamReader
import java.util.Date

class DeltaPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("catalog_delta_prefs", Context.MODE_PRIVATE)

    fun lastUpdated(section: CatalogSection): Long =
        prefs.getLong("last_updated_${section.name}", 0L)

    fun setLastUpdated(section: CatalogSection, timestampMs: Long) {
        if (timestampMs > lastUpdated(section)) {
            prefs.edit().putLong("last_updated_${section.name}", timestampMs).apply()
        }
    }

    fun lastRun(section: CatalogSection): Long =
        prefs.getLong("last_run_${section.name}", 0L)

    fun setLastRun(section: CatalogSection, timestampMs: Long) {
        prefs.edit().putLong("last_run_${section.name}", timestampMs).apply()
    }
}

/**
 * ⚡ CatalogDeltaSync
 * Spark free-tier differential sync:
 * - Reads ONLY documents changed since `lastUpdated - 2_000ms` (with cursor pagination).
 * - Soft-deleted or unverified items (`isActive == false` or `isVerified == false`) are removed atomically.
 * - Advances local watermark ONLY after the Room transaction commits cleanly.
 * - Circuit-breaks cleanly via [QuotaGuard] on RESOURCE_EXHAUSTED so local Room data stays usable.
 */
class CatalogDeltaSync(
    private val db: AppDatabase,
    private val dao: CatalogDao,
    private val prefs: DeltaPrefs,
    private val fs: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val mutex = Mutex()

    suspend fun seedSectionFromAssetsIfEmpty(context: Context, section: CatalogSection): Int = withContext(Dispatchers.IO) {
        if (dao.countBySection(section.name) > 0) return@withContext 0
        val stream = runCatching { context.assets.open("seed/${section.seedFile}") }.getOrNull() ?: return@withContext 0
        val allItems = mutableListOf<CatalogItemEntity>()
        stream.use { input ->
            val result = CatalogParser.parse(InputStreamReader(input, Charsets.UTF_8), expectedSection = section.name) { batch ->
                allItems.addAll(batch)
            }
            if (allItems.isNotEmpty()) {
                db.withTransaction {
                    allItems.chunked(200).forEach { dao.insertAll(it) }
                }
                if (result.header.maxUpdatedAt > 0L) {
                    prefs.setLastUpdated(section, result.header.maxUpdatedAt)
                }
                return@withContext allItems.size
            }
        }
        0
    }

    suspend fun sync(section: CatalogSection, force: Boolean = false): Int = withContext(Dispatchers.IO) {
        mutex.withLock {
            val now = System.currentTimeMillis()
            if (!force && now - prefs.lastRun(section) < MIN_INTERVAL_MS) return@withLock 0
            if (QuotaGuard.isExhausted(now)) return@withLock 0

            var read = 0
            try {
                val sinceMs = maxOf(0L, prefs.lastUpdated(section) - OVERLAP_MS)
                var lastDoc: DocumentSnapshot? = null
                var maxMs = prefs.lastUpdated(section)

                while (true) {
                    var q = fs.collection(section.collection)
                        .whereGreaterThan("updatedAt", Timestamp(Date(sinceMs)))
                        .orderBy("updatedAt")
                        .limit(PAGE_SIZE)
                    if (lastDoc != null) {
                        q = q.startAfter(lastDoc)
                    }
                    val snap = q.get(Source.SERVER).await()
                    if (snap.isEmpty) break

                    val upserts = ArrayList<CatalogItemEntity>()
                    val deletes = ArrayList<String>()
                    for (doc in snap.documents) {
                        val ms = doc.getTimestamp("updatedAt")?.toDate()?.time
                            ?: doc.getLong("updatedAt")
                            ?: continue
                        if (ms > maxMs) maxMs = ms
                        val key = "${section.name}:${doc.id}"
                        if (doc.getBoolean("isActive") == false ||
                            doc.getBoolean("isVerified") == false ||
                            doc.getBoolean("isDeleted") == true ||
                            doc.getBoolean("deleted") == true
                        ) {
                            deletes.add(key)
                        } else {
                            CatalogMapper.fromDoc(section, doc)?.let { upserts.add(it) }
                        }
                    }

                    db.withTransaction {
                        deletes.chunked(500).forEach { dao.deleteByKeys(it) }
                        if (upserts.isNotEmpty()) {
                            upserts.chunked(200).forEach { dao.insertAll(it) }
                        }
                    }

                    read += snap.size()
                    lastDoc = snap.documents.last()
                    FsMeter.add("catalog:${section.name}", snap.size())
                    prefs.setLastUpdated(section, maxMs)

                    if (snap.size() < PAGE_SIZE) break
                }
                prefs.setLastRun(section, now)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED) {
                    QuotaGuard.markExhausted()
                }
            } catch (e: Exception) {
                // Keep existing Room catalog intact on transient network failure
                com.example.utils.SafeLog.warnHandled("CatalogDeltaSync", e)
            }
            read
        }
    }

    companion object {
        const val PAGE_SIZE = 300L
        const val OVERLAP_MS = 2_000L
        const val MIN_INTERVAL_MS = 6L * 60L * 60L * 1000L
    }
}

/**
 * Admin/Debug helper: exports verified catalog snapshots into cacheDir/exports/<section>.json
 * ready to be bundled into app/src/main/assets/seed/ before a release build.
 */
object SeedExporter {
    suspend fun export(
        context: Context,
        fs: FirebaseFirestore = FirebaseFirestore.getInstance()
    ): List<File> = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        CatalogSection.values().map { section ->
            val docs = mutableListOf<DocumentSnapshot>()
            var last: DocumentSnapshot? = null
            while (true) {
                var q = fs.collection(section.collection).orderBy("updatedAt").limit(500)
                if (last != null) q = q.startAfter(last)
                val snap = q.get().await()
                if (snap.isEmpty) break
                docs.addAll(snap.documents)
                last = snap.documents.last()
                FsMeter.add("seed_export:${section.name}", snap.size())
                if (snap.size() < 500) break
            }

            val items = JSONArray()
            var maxMs = 0L
            docs.filter { it.getBoolean("isActive") != false && it.getBoolean("isVerified") != false }
                .forEach { doc ->
                    CatalogMapper.fromDoc(section, doc)?.let { entity ->
                        maxMs = maxOf(maxMs, entity.updatedAt)
                        items.put(
                            JSONObject()
                                .put("id", entity.id)
                                .put("name", entity.name)
                                .put("categoryId", entity.categoryId)
                                .put("cityId", entity.cityId)
                                .put("lat", entity.lat ?: JSONObject.NULL)
                                .put("lng", entity.lng ?: JSONObject.NULL)
                                .put("phone", entity.phone ?: JSONObject.NULL)
                                .put("whatsapp", entity.whatsapp ?: JSONObject.NULL)
                                .put("address", entity.address ?: JSONObject.NULL)
                                .put("imageUrl", entity.imageUrl ?: JSONObject.NULL)
                                .put("isVerified", true)
                                .put("sortOrder", entity.sortOrder)
                                .put("updatedAt", entity.updatedAt)
                        )
                    }
                }
            val payload = JSONObject()
                .put("version", 1)
                .put("section", section.name)
                .put("maxUpdatedAt", maxMs)
                .put("items", items)
            File(dir, section.seedFile).also { it.writeText(payload.toString()) }
        }
    }
}
