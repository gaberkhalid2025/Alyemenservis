package com.example.data.sync

import android.content.Context
import androidx.annotation.Keep
import com.example.data.CategoryEntity
import com.example.data.CityEntity
import com.example.data.LocalAppCacheManager
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.InputStream

/**
 * 🥇 الطبقة 1: SeedDatabaseManager
 * تحميل قاعدة البيانات المدمجة (initial_catalog.json) عند التثبيت الأول
 * لتقليل القراءات الابتدائية إلى 0 قراءة وفتح التطبيق فوراً.
 */
object SeedDatabaseManager {

    private const val TAG = "SeedDatabaseManager"
    const val SEED_ASSET_NAME = "initial_catalog.json"
    private val seedScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Keep
    data class SeedPayload(
        val version: Int = 1,
        val categories: List<CategoryEntity> = emptyList(),
        val cities: List<CityEntity> = emptyList()
    )

    @Keep
    data class SeedResult(
        val seededCategories: Int = 0,
        val seededCities: Int = 0,
        val skippedAlreadyPopulated: Boolean = false
    )

    /**
     * تهيئة غير متزامنة في الخلفية عند إقلاع التطبيق لملء الكاش المحلي من الأصول المدمجة
     * بدون أي قراءات سحابية وبدون حظر خيط الواجهة الرئيسي.
     */
    fun seedIfEmptyAsync(context: Context): Job {
        val appContext = context.applicationContext ?: context
        return seedScope.launch {
            try {
                val cache = LocalAppCacheManager.getShared(appContext)
                seedIfCold(appContext, cache)
            } catch (e: Throwable) {
                com.example.utils.SafeLog.warn(TAG, "seedIfEmptyAsync skipped: ${e.message}")
            }
        }
    }

    fun parseSeedJson(moshi: Moshi, rawJson: String?): SeedPayload {
        if (rawJson.isNullOrBlank()) return SeedPayload()
        return try {
            val adapter = moshi.adapter(SeedPayload::class.java)
            adapter.fromJson(rawJson) ?: SeedPayload()
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn(TAG, "parseSeedJson failed: ${e.message}")
            SeedPayload()
        }
    }

    /**
     * يملأ الكاش المحلي لـ categories و cities فقط عندما يكون فارغاً تماماً (أول تشغيل)،
     * مع تعيين version=0 لكي تكتمل المزامنة التفاضلية/التجميعية عند اتصال الشبكة.
     */
    fun seedIfCold(context: Context, cache: LocalAppCacheManager): SeedResult {
        return try {
            val existingCats = cache.readTypedCache("categories", CategoryEntity::class.java)
            val existingCities = cache.readTypedCache("cities", CityEntity::class.java)
            if (existingCats.isNotEmpty() && existingCities.isNotEmpty()) {
                return SeedResult(skippedAlreadyPopulated = true)
            }

            val rawJson = runCatching {
                context.assets.open(SEED_ASSET_NAME).use { stream: InputStream ->
                    stream.bufferedReader(Charsets.UTF_8).readText()
                }
            }.getOrNull() ?: return SeedResult()

            val payload = parseSeedJson(cache.moshi, rawJson)
            var catsCount = 0
            var citiesCount = 0

            if (existingCats.isEmpty() && payload.categories.isNotEmpty()) {
                cache.saveTypedCache(
                    key = "categories",
                    items = payload.categories,
                    clazz = CategoryEntity::class.java,
                    version = 0L,
                    fullVersion = 0L,
                    syncedAt = 0L
                )
                catsCount = payload.categories.size
            }
            if (existingCities.isEmpty() && payload.cities.isNotEmpty()) {
                cache.saveTypedCache(
                    key = "cities",
                    items = payload.cities,
                    clazz = CityEntity::class.java,
                    version = 0L,
                    fullVersion = 0L,
                    syncedAt = 0L
                )
                citiesCount = payload.cities.size
            }
            SeedResult(seededCategories = catsCount, seededCities = citiesCount)
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn(TAG, "seedIfCold error: ${e.message}")
            SeedResult()
        }
    }
}
