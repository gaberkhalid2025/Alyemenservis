package com.example.data.local

import android.util.JsonReader
import android.util.JsonToken
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import com.example.utils.ArabicNormalizer
import com.example.utils.ImageKitUrl
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.flow.Flow
import java.io.Reader

enum class CatalogSection(val collection: String, val seedFile: String) {
    STORES("stores", "stores.json"),
    PROVIDERS("providers", "providers.json"),
    PROPERTIES("properties", "properties.json"),
    JOBS("jobs", "jobs.json"),
    CATEGORIES("categories", "categories.json"),
    CITIES("cities", "cities.json")
}

@Entity(
    tableName = "catalog_items",
    indices = [
        Index(value = ["section", "categoryId"]),
        Index(value = ["section", "cityId"]),
        Index(value = ["section", "normalizedName"]),
        Index(value = ["section", "sortOrder"]),
        Index(value = ["updatedAt"])
    ]
)
data class CatalogItemEntity(
    @PrimaryKey val key: String,
    val section: String,
    val id: String,
    val name: String,
    val normalizedName: String,
    val categoryId: String,
    val cityId: String,
    val lat: Double?,
    val lng: Double?,
    val phone: String?,
    val whatsapp: String?,
    val address: String?,
    val imageUrl: String?,
    val isVerified: Boolean,
    val sortOrder: Int,
    val updatedAt: Long,
    val extraJson: String?
)

@Dao
interface CatalogDao {
    @Query("SELECT * FROM catalog_items WHERE section = :section ORDER BY sortOrder ASC, name ASC")
    fun observeSection(section: String): Flow<List<CatalogItemEntity>>

    @Query("SELECT * FROM catalog_items WHERE section = :section AND (:cityId = '' OR cityId = :cityId) AND (:categoryId = '' OR categoryId = :categoryId) ORDER BY sortOrder ASC, name ASC LIMIT :limit")
    fun observeFiltered(
        section: String,
        cityId: String = "",
        categoryId: String = "",
        limit: Int = 200
    ): Flow<List<CatalogItemEntity>>

    @Query("SELECT * FROM catalog_items WHERE section = :section AND normalizedName LIKE '%' || :normalizedQuery || '%' ORDER BY sortOrder ASC, name ASC LIMIT :limit")
    suspend fun searchByName(section: String, normalizedQuery: String, limit: Int = 50): List<CatalogItemEntity>

    @Query("SELECT * FROM catalog_items WHERE `key` = :key LIMIT 1")
    suspend fun getByKey(key: String): CatalogItemEntity?

    @Query("SELECT COUNT(*) FROM catalog_items WHERE section = :section")
    suspend fun countBySection(section: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CatalogItemEntity>)

    @Query("DELETE FROM catalog_items WHERE `key` IN (:keys)")
    suspend fun deleteByKeys(keys: List<String>)

    @Query("DELETE FROM catalog_items WHERE section = :section")
    suspend fun deleteSection(section: String)

    @Transaction
    suspend fun replaceSection(section: String, items: List<CatalogItemEntity>) {
        deleteSection(section)
        if (items.isNotEmpty()) {
            items.chunked(200).forEach { insertAll(it) }
        }
    }
}

/**
 * Streaming JSON parser for catalog seed/bundle files so large catalogs never load fully into RAM.
 */
object CatalogParser {
    data class Header(
        var version: Int = 1,
        var section: String = "",
        var maxUpdatedAt: Long = 0L
    )

    data class ParseResult(
        val header: Header,
        val count: Int
    )

    fun parse(reader: Reader, expectedSection: String? = null, onBatch: (List<CatalogItemEntity>) -> Unit): ParseResult {
        val header = Header()
        val batch = ArrayList<CatalogItemEntity>(200)
        var total = 0

        JsonReader(reader).use { r ->
            r.beginObject()
            while (r.hasNext()) {
                when (r.nextName()) {
                    "version" -> header.version = r.nextIntSafe(1)
                    "section" -> header.section = r.nextStringSafe()
                    "maxUpdatedAt" -> header.maxUpdatedAt = r.nextLongSafe(0L)
                    "items" -> {
                        val sec = (expectedSection ?: header.section).trim().uppercase()
                        r.beginArray()
                        while (r.hasNext()) {
                            readItem(r, sec)?.let { item ->
                                if (item.updatedAt > header.maxUpdatedAt) {
                                    header.maxUpdatedAt = item.updatedAt
                                }
                                batch.add(item)
                                total++
                                if (batch.size >= 200) {
                                    onBatch(batch.toList())
                                    batch.clear()
                                }
                            }
                        }
                        r.endArray()
                    }
                    else -> r.skipValue()
                }
            }
            r.endObject()
        }
        if (batch.isNotEmpty()) {
            onBatch(batch.toList())
            batch.clear()
        }
        return ParseResult(header = header, count = total)
    }

    private fun readItem(r: JsonReader, section: String): CatalogItemEntity? {
        var id = ""
        var name = ""
        var categoryId = ""
        var cityId = ""
        var lat: Double? = null
        var lng: Double? = null
        var phone: String? = null
        var whatsapp: String? = null
        var address: String? = null
        var imageUrl: String? = null
        var isVerified = true
        var sortOrder = 0
        var updatedAt = 0L

        r.beginObject()
        while (r.hasNext()) {
            when (r.nextName()) {
                "id" -> id = r.nextStringSafe()
                "name", "nameAr" -> if (name.isBlank()) name = r.nextStringSafe() else r.skipValue()
                "categoryId", "profession" -> if (categoryId.isBlank()) categoryId = r.nextStringSafe() else r.skipValue()
                "cityId", "city" -> if (cityId.isBlank()) cityId = r.nextStringSafe() else r.skipValue()
                "lat", "latitude" -> lat = r.nextDoubleOrNull()
                "lng", "longitude" -> lng = r.nextDoubleOrNull()
                "phone" -> phone = r.nextStringOrNull()
                "whatsapp" -> whatsapp = r.nextStringOrNull()
                "address" -> address = r.nextStringOrNull()
                "imageUrl" -> imageUrl = r.nextStringOrNull()
                "isVerified" -> isVerified = r.nextBooleanSafe(true)
                "sortOrder" -> sortOrder = r.nextIntSafe(0)
                "updatedAt" -> updatedAt = r.nextLongSafe(0L)
                else -> r.skipValue()
            }
        }
        r.endObject()

        val cleanId = id.trim()
        val cleanName = name.trim()
        if (section.isBlank() || cleanId.isBlank() || cleanName.isBlank()) return null

        val validImage = imageUrl?.trim()?.takeIf { ImageKitUrl.isImageKitUrl(it) }
        val okGeo = lat != null && lng != null && lat in -90.0..90.0 && lng in -180.0..180.0 && !(lat == 0.0 && lng == 0.0)

        return CatalogItemEntity(
            key = "$section:$cleanId",
            section = section,
            id = cleanId,
            name = cleanName.take(160),
            normalizedName = ArabicNormalizer.normalize(cleanName),
            categoryId = categoryId.trim(),
            cityId = cityId.trim(),
            lat = if (okGeo) lat else null,
            lng = if (okGeo) lng else null,
            phone = sanitizePhone(phone),
            whatsapp = sanitizePhone(whatsapp),
            address = address?.trim()?.take(200),
            imageUrl = validImage,
            isVerified = isVerified,
            sortOrder = sortOrder,
            updatedAt = updatedAt,
            extraJson = null
        )
    }

    private fun sanitizePhone(raw: String?): String? {
        return raw?.filter { it.isDigit() || it == '+' }?.takeIf { it.length in 6..16 }
    }

    private fun JsonReader.nextStringSafe(): String {
        return if (peek() == JsonToken.NULL) {
            nextNull(); ""
        } else {
            nextString()
        }
    }

    private fun JsonReader.nextStringOrNull(): String? {
        return if (peek() == JsonToken.NULL) {
            nextNull(); null
        } else {
            nextString()
        }
    }

    private fun JsonReader.nextDoubleOrNull(): Double? {
        return when (peek()) {
            JsonToken.NULL -> { nextNull(); null }
            JsonToken.NUMBER, JsonToken.STRING -> runCatching { nextString().toDouble() }.getOrNull()
            else -> { skipValue(); null }
        }
    }

    private fun JsonReader.nextIntSafe(default: Int): Int {
        return when (peek()) {
            JsonToken.NULL -> { nextNull(); default }
            JsonToken.NUMBER, JsonToken.STRING -> runCatching { nextString().toDouble().toInt() }.getOrDefault(default)
            else -> { skipValue(); default }
        }
    }

    private fun JsonReader.nextLongSafe(default: Long): Long {
        return when (peek()) {
            JsonToken.NULL -> { nextNull(); default }
            JsonToken.NUMBER, JsonToken.STRING -> runCatching { nextString().toDouble().toLong() }.getOrDefault(default)
            else -> { skipValue(); default }
        }
    }

    private fun JsonReader.nextBooleanSafe(default: Boolean): Boolean {
        return when (peek()) {
            JsonToken.NULL -> { nextNull(); default }
            JsonToken.BOOLEAN -> nextBoolean()
            else -> { skipValue(); default }
        }
    }
}

/**
 * Maps public Firestore catalog documents into Room [CatalogItemEntity].
 * Strictly excludes private/financial/credential fields and enforces ImageKit URL allowlisting.
 */
object CatalogMapper {
    fun fromDoc(section: CatalogSection, d: DocumentSnapshot): CatalogItemEntity? {
        val name = (d.getString("name") ?: d.getString("nameAr") ?: d.getString("title"))
            ?.trim()
            .orEmpty()
        if (name.isBlank() || name.length > 160) return null

        val gp = runCatching { d.getGeoPoint("location") }.getOrNull()
        val lat = d.getDouble("lat") ?: d.getDouble("latitude") ?: gp?.latitude
        val lng = d.getDouble("lng") ?: d.getDouble("longitude") ?: gp?.longitude
        val okGeo = lat != null && lng != null && lat in -90.0..90.0 && lng in -180.0..180.0 && !(lat == 0.0 && lng == 0.0)

        fun tel(s: String?) = s?.filter { it.isDigit() || it == '+' }?.takeIf { it.length in 6..16 }
        val rawImg = d.getString("imageUrl") ?: d.getString("logoImage") ?: d.getString("profileImage")
        val updatedMs = d.getTimestamp("updatedAt")?.toDate()?.time
            ?: d.getLong("updatedAt")
            ?: 0L

        return CatalogItemEntity(
            key = "${section.name}:${d.id}",
            section = section.name,
            id = d.id,
            name = name,
            normalizedName = ArabicNormalizer.normalize(name),
            categoryId = (d.getString("categoryId") ?: d.getString("profession")).orEmpty().trim(),
            cityId = (d.getString("cityId") ?: d.getString("city")).orEmpty().trim(),
            lat = if (okGeo) lat else null,
            lng = if (okGeo) lng else null,
            phone = tel(d.getString("phone")),
            whatsapp = tel(d.getString("whatsapp")),
            address = (d.getString("address") ?: d.getString("area"))?.trim()?.take(200),
            imageUrl = rawImg?.trim()?.takeIf { ImageKitUrl.isImageKitUrl(it) },
            isVerified = d.getBoolean("isVerified") != false,
            sortOrder = (d.getLong("sortOrder") ?: d.getLong("order") ?: 0L).toInt(),
            updatedAt = updatedMs,
            extraJson = null
        )
    }
}
