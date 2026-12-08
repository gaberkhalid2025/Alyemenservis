package com.example.ui.screens.map.utils

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 🌐 MapCustomLayerPrefs
 * حفظ وإدارة إعدادات طبقات الخرائط المجانية والخاصة (بدون استنزاف حصة مشتركة):
 * - مفتاح Stadia Maps المجاني (200,000 طلب/شهر لكل مستخدم أو مفتاح)
 * - رابط خادم خرائط ذاتي (Protomaps / TileServer GL / XYZ / MVT)
 */
object MapCustomLayerPrefs {
    private const val PREFS_NAME = "map_custom_layer_prefs"
    private const val KEY_STADIA_API_KEY = "stadia_api_key"
    private const val KEY_CUSTOM_TILE_URL = "custom_tile_url"
    private const val KEY_CUSTOM_IS_VECTOR = "custom_is_vector"

    private val _configVersion = MutableStateFlow(0)
    val configVersion: StateFlow<Int> = _configVersion.asStateFlow()

    fun getStadiaApiKey(context: Context): String = ""

    fun setStadiaApiKey(context: Context, key: String) {
        // Stadia removed - no-op
    }

    fun getCustomTileUrl(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CUSTOM_TILE_URL, "")
            .orEmpty()
            .trim()

    fun setCustomTileUrl(context: Context, url: String) {
        val clean = sanitizeTileTemplateUrl(url)
        val isVec = isVectorTemplate(clean)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CUSTOM_TILE_URL, clean)
            .putBoolean(KEY_CUSTOM_IS_VECTOR, isVec)
            .apply()
        _configVersion.value = _configVersion.value + 1
    }

    fun isCustomVector(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val url = prefs.getString(KEY_CUSTOM_TILE_URL, "").orEmpty()
        return prefs.getBoolean(KEY_CUSTOM_IS_VECTOR, false) || isVectorTemplate(url)
    }

    fun sanitizeTileTemplateUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        val lower = trimmed.lowercase()
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) return ""
        if (!trimmed.contains("{z}") || !trimmed.contains("{x}") || !trimmed.contains("{y}")) return ""
        return trimmed
    }

    fun isVectorTemplate(url: String): Boolean {
        val clean = url.lowercase().substringBefore('?')
        return clean.endsWith(".pbf") || clean.endsWith(".mvt")
    }

    fun buildTileConfigJson(context: Context): String {
        val obj = org.json.JSONObject()
        obj.put("customUrl", getCustomTileUrl(context))
        obj.put("customVector", isCustomVector(context))
        return obj.toString()
    }

    /**
     * يحلل رابط البلاطة المخصص (TileServer GL / Protomaps / XYZ) لاستخراج (z, x, y, ext, mime)
     * حتى يتم تخزينها في الكاش المحلي بشكل آمن والعمل أوفلاين عند إعادة الزيارة.
     */
    fun parseCustomTileCoords(context: Context, url: String): TileTemplateMatch? {
        val template = getCustomTileUrl(context)
        if (template.isBlank()) return null
        val tplUri = runCatching { Uri.parse(template.replace("{z}", "0").replace("{x}", "0").replace("{y}", "0")) }.getOrNull()
            ?: return null
        val reqUri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        val tplHost = tplUri.host?.lowercase() ?: return null
        val reqHost = reqUri.host?.lowercase() ?: return null
        if (tplHost != reqHost) return null

        val baseTpl = template.substringBefore('?')
        val regexBuilder = StringBuilder("^")
        var idxTpl = 0
        while (idxTpl < baseTpl.length) {
            when {
                baseTpl.startsWith("{z}", idxTpl) ||
                    baseTpl.startsWith("{x}", idxTpl) ||
                    baseTpl.startsWith("{y}", idxTpl) -> {
                    regexBuilder.append("""(\d+)""")
                    idxTpl += 3
                }
                baseTpl.startsWith("{s}", idxTpl) -> {
                    regexBuilder.append("""[a-z0-9]""")
                    idxTpl += 3
                }
                else -> {
                    val nextSpecial = listOf("{z}", "{x}", "{y}", "{s}")
                        .map { baseTpl.indexOf(it, idxTpl) }
                        .filter { it >= 0 }
                        .minOrNull() ?: baseTpl.length
                    regexBuilder.append(Regex.escape(baseTpl.substring(idxTpl, nextSpecial)))
                    idxTpl = nextSpecial
                }
            }
        }
        regexBuilder.append("""(?:\?.*)?$""")
        val fullRegex = Regex(regexBuilder.toString())
        val m = fullRegex.matchEntire(url) ?: return null

        val order = listOf(
            "z" to template.indexOf("{z}"),
            "x" to template.indexOf("{x}"),
            "y" to template.indexOf("{y}")
        ).sortedBy { it.second }
        val vals = HashMap<String, Int>(3)
        order.forEachIndexed { idx, (k, _) ->
            vals[k] = m.groupValues.getOrNull(idx + 1)?.toIntOrNull() ?: return null
        }
        val z = vals["z"] ?: return null
        val x = vals["x"] ?: return null
        val y = vals["y"] ?: return null
        val cleanPath = url.substringBefore('?').lowercase()
        val (ext, mime) = when {
            cleanPath.endsWith(".pbf") -> "pbf" to "application/x-protobuf"
            cleanPath.endsWith(".mvt") -> "mvt" to "application/vnd.mapbox-vector-tile"
            cleanPath.endsWith(".jpg") || cleanPath.endsWith(".jpeg") -> "jpg" to "image/jpeg"
            cleanPath.endsWith(".webp") -> "webp" to "image/webp"
            else -> "png" to "image/png"
        }
        val hostHash = tplHost.hashCode().toUInt().toString(16)
        return TileTemplateMatch("custom_$hostHash", tplHost, z, x, y, ext, mime)
    }

    data class TileTemplateMatch(
        val source: String,
        val host: String,
        val z: Int,
        val x: Int,
        val y: Int,
        val ext: String,
        val mime: String
    )
}
