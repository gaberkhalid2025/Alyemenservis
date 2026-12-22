package com.example.data.repositories

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.CatalogItemEntity
import com.example.data.local.CatalogSection
import com.example.data.sync.CatalogDeltaSync
import com.example.data.sync.DeltaPrefs
import com.example.utils.ArabicNormalizer
import com.example.utils.QuotaGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/**
 * Offline-first repository over the Room `catalog_items` table with differential
 * Spark-friendly Firestore sync ([CatalogDeltaSync]) and quota protection ([QuotaGuard]).
 */
class CatalogRepository(
    private val context: Context,
    private val db: AppDatabase = AppDatabase.getInstance(context.applicationContext),
    private val prefs: DeltaPrefs = DeltaPrefs(context.applicationContext)
) {
    private val appContext = context.applicationContext ?: context
    private val dao = db.catalogDao()
    private val deltaSync by lazy { CatalogDeltaSync(db = db, dao = dao, prefs = prefs) }

    val isQuotaExhausted: StateFlow<Boolean> = QuotaGuard.isExhaustedFlow

    fun observeSection(section: CatalogSection): Flow<List<CatalogItemEntity>> {
        return dao.observeSection(section.name)
    }

    fun observeFiltered(
        section: CatalogSection,
        cityId: String = "",
        categoryId: String = "",
        limit: Int = 200
    ): Flow<List<CatalogItemEntity>> {
        return dao.observeFiltered(
            section = section.name,
            cityId = cityId.trim(),
            categoryId = categoryId.trim(),
            limit = limit.coerceIn(1, 500)
        )
    }

    suspend fun searchByName(
        section: CatalogSection,
        rawQuery: String,
        limit: Int = 50
    ): List<CatalogItemEntity> = withContext(Dispatchers.IO) {
        val normalized = ArabicNormalizer.normalize(rawQuery)
        if (normalized.isBlank()) return@withContext emptyList()
        dao.searchByName(section.name, normalized, limit.coerceIn(1, 200))
    }

    suspend fun countBySection(section: CatalogSection): Int = withContext(Dispatchers.IO) {
        dao.countBySection(section.name)
    }

    suspend fun seedAllFromAssetsIfEmpty(): Map<CatalogSection, Int> = withContext(Dispatchers.IO) {
        val results = LinkedHashMap<CatalogSection, Int>()
        for (section in CatalogSection.values()) {
            results[section] = runCatching {
                deltaSync.seedSectionFromAssetsIfEmpty(appContext, section)
            }.getOrDefault(0)
        }
        results
    }

    suspend fun syncSection(section: CatalogSection, force: Boolean = false): Int = withContext(Dispatchers.IO) {
        deltaSync.sync(section, force = force)
    }

    suspend fun syncAllSections(force: Boolean = false): Int = withContext(Dispatchers.IO) {
        var totalRead = 0
        for (section in CatalogSection.values()) {
            if (QuotaGuard.isExhausted()) break
            totalRead += runCatching { deltaSync.sync(section, force = force) }.getOrDefault(0)
        }
        totalRead
    }

    companion object {
        @Volatile
        private var INSTANCE: CatalogRepository? = null

        fun getInstance(context: Context): CatalogRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: CatalogRepository(context.applicationContext ?: context).also {
                    INSTANCE = it
                }
            }
        }
    }
}
