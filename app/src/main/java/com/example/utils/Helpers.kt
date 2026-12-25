package com.example.utils

import com.example.utils.*

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import com.example.data.AdminSettingsEntity
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.data.PropertyEntity
import java.io.ByteArrayOutputStream

data class VisualThemePalette(
    val activeId: String,
    val primary: Color,
    val secondary: Color,
    val background: Color,
    val surface: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val gradientBrush: Brush,
    val scheme: ColorScheme,
    val border: Color = Color(0xFFC9A44C).copy(alpha = 0.50f),
    val isDark: Boolean = true,
    val themeNameAr: String = "الزيتوني الذهبي الفاخر",
    val modeDesc: String = "الثيم الأساسي • داكن ملكي",
    val iconBadgeGradient: List<Color> = listOf(Color(0xFFF2C55F), Color(0xFFD89A34), Color(0xFF6B4C13)),
    val iconSymbol: String = "crescent",
    
    // Section Identity Colors (BOLD & VIVID)
    val colorMedical: Color = Color(0xFF0D9488),
    val colorRestaurant: Color = Color(0xFFE85D04),
    val colorStore: Color = Color(0xFF10B981),
    val colorRealEstate: Color = Color(0xFF1E3A8A),
    val colorJob: Color = Color(0xFF6C5CE7),
    val colorTechnician: Color = Color(0xFF4A3FCC),
    val colorDelivery: Color = Color(0xFF64748B),
    
    // Light Tints for Category Backgrounds
    val tintMedical: Color = Color(0xFFD8F3DC),
    val tintRestaurant: Color = Color(0xFFFFF3E0),
    val tintStore: Color = Color(0xFFFFD1DC),
    val tintRealEstate: Color = Color(0xFFFFF3E0), // Gold/Cream tint
    val tintJob: Color = Color(0xFFE0F2FE),
    val tintTechnician: Color = Color(0xFFFFEDD5), // Orange/Cream tint
    val tintDelivery: Color = Color(0xFFF1F5F9)
)

data class PresetPalette(
    val name: String,
    val primaryHex: String,
    val secondaryHex: String,
    val bgHex: String,
    val surfaceHex: String
)

val colorsPresetsList = listOf(
    PresetPalette("🌌 الكوني الفضي", "#9CA3AF", "#374151", "#111827", "#1F2937"),
    PresetPalette("✨ ذهبي فاخر", "#D4AF37", "#FFD700", "#1A1A1A", "#2D2D2D"),
    PresetPalette("🟢 زمردي راقي", "#004B49", "#50C878", "#0C1814", "#152A20"),
    PresetPalette("⚫ الأسود الدخاني", "#121212", "#333333", "#080808", "#101010")
)

fun getBookingTimestamp(): Long = System.currentTimeMillis()

private fun isLightColor(color: Color): Boolean {
    return androidx.core.graphics.ColorUtils.calculateLuminance(
        android.graphics.Color.argb(
            (color.alpha * 255).toInt(),
            (color.red * 255).toInt(),
            (color.green * 255).toInt(),
            (color.blue * 255).toInt()
        )
    ) > 0.45
}

private fun buildThemeColorScheme(
    primary: Color,
    secondary: Color,
    background: Color,
    surface: Color,
    textPrimary: Color,
    textSecondary: Color,
    accent: Color,
    border: Color
): ColorScheme {
    val onPrimaryColor = if (isLightColor(primary)) Color(0xFF0B1120) else Color.White
    val onSecondaryColor = if (isLightColor(secondary)) Color(0xFF0B1120) else Color.White
    return darkColorScheme(
        primary = primary,
        onPrimary = onPrimaryColor,
        primaryContainer = accent.copy(alpha = 0.22f),
        onPrimaryContainer = textPrimary,
        secondary = secondary,
        onSecondary = onSecondaryColor,
        secondaryContainer = secondary.copy(alpha = 0.7f),
        onSecondaryContainer = textPrimary,
        tertiary = accent,
        onTertiary = if (isLightColor(accent)) Color(0xFF0B1120) else Color.White,
        background = background,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = secondary,
        onSurfaceVariant = textSecondary,
        outline = border
    )
}

fun resolveThemePalette(settings: AdminSettingsEntity): VisualThemePalette {
    val activeId = settings.activeThemeId.trim()

    // 1. Check exact match in the 28 Luxury 3D Themes Catalog
    val catalogMatch = com.example.ui.theme.APP_THEMES_28_LIST.firstOrNull {
        it.id.equals(activeId, ignoreCase = true)
    }
    if (catalogMatch != null) {
        return catalogMatch.toVisualPalette()
    }

    // 2. Legacy alias check
    if (activeId.equals("YEMEN_EMERALD", ignoreCase = true) || activeId.equals("HERITAGE_EMERALD", ignoreCase = true)) {
        return com.example.ui.theme.APP_THEMES_28_LIST.first { it.id == "EMERALD_YEMEN" }.toVisualPalette()
    }

    val parseColorSafely = { hex: String, defaultColor: Color ->
        try {
            Color(android.graphics.Color.parseColor(hex))
        } catch (e: Exception) {
            defaultColor
        }
    }

    return when (activeId) {
        "COSMIC_SILVER" -> {
            val primary = Color(0xFF9CA3AF)
            val secondary = Color(0xFF374151)
            val background = Color(0xFF111827)
            val surface = Color(0xFF1F2937)
            val textPrimary = Color(0xFFF9FAFB)
            val textSecondary = Color(0xFFD1D5DB)
            val accent = Color(0xFFE5E7EB)
            val border = Color.White.copy(alpha = 0.14f)
            VisualThemePalette(
                activeId = "COSMIC_SILVER",
                primary = primary,
                secondary = secondary,
                background = background,
                surface = surface,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                accent = accent,
                border = border,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFF1F2937), Color(0xFF111827))),
                scheme = buildThemeColorScheme(primary, secondary, background, surface, textPrimary, textSecondary, accent, border)
            )
        }
        "LUXURY_GOLD" -> {
            val primary = Color(0xFFD97706)
            val secondary = Color(0xFF451A03)
            val background = Color(0xFF0F0F10)
            val surface = Color(0xFF1C1917)
            val textPrimary = Color(0xFFFFFAFA)
            val textSecondary = Color(0xFFE7E5E4)
            val accent = Color(0xFFFBBF24)
            val border = Color(0xFFFBBF24).copy(alpha = 0.2f)
            VisualThemePalette(
                activeId = "LUXURY_GOLD",
                primary = primary,
                secondary = secondary,
                background = background,
                surface = surface,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                accent = accent,
                border = border,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFF292524), Color(0xFF0F0F10))),
                scheme = buildThemeColorScheme(primary, secondary, background, surface, textPrimary, textSecondary, accent, border)
            )
        }
        "ELITE_EMERALD" -> {
            val primary = Color(0xFF10B981)
            val secondary = Color(0xFF065F46)
            val background = Color(0xFF022C22)
            val surface = Color(0xFF064E3B)
            val textPrimary = Color(0xFFF0FDF4)
            val textSecondary = Color(0xFFA7F3D0)
            val accent = Color(0xFF34D399)
            val border = Color(0xFF34D399).copy(alpha = 0.22f)
            VisualThemePalette(
                activeId = "ELITE_EMERALD",
                primary = primary,
                secondary = secondary,
                background = background,
                surface = surface,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                accent = accent,
                border = border,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFF064E3B), Color(0xFF022C22))),
                scheme = buildThemeColorScheme(primary, secondary, background, surface, textPrimary, textSecondary, accent, border)
            )
        }
        "EMERALD_YEMEN", "YEMEN_EMERALD" -> {
            val primary = Color(0xFF10B981)
            val secondary = Color(0xFF134E4A)
            val background = Color(0xFF042624)
            val surface = Color(0xFF0A3D3A)
            val textPrimary = Color(0xFFF0FDF4)
            val textSecondary = Color(0xFFCCFBF1)
            val accent = Color(0xFF2DD4BF)
            val border = Color(0xFF2DD4BF).copy(alpha = 0.24f)
            VisualThemePalette(
                activeId = "EMERALD_YEMEN",
                primary = primary,
                secondary = secondary,
                background = background,
                surface = surface,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                accent = accent,
                border = border,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFF0F4C48), Color(0xFF042624))),
                scheme = buildThemeColorScheme(primary, secondary, background, surface, textPrimary, textSecondary, accent, border)
            )
        }
        "CUSTOM" -> {
            val rawPrimary = parseColorSafely(settings.customPrimaryHex, Color(0xFF10B981))
            val secondary = parseColorSafely(settings.customSecondaryHex, Color(0xFF115E59))
            val background = parseColorSafely(settings.customBackgroundHex, Color(0xFF042F2E))
            val surface = parseColorSafely(settings.customSurfaceHex, Color(0xFF0A3D3A))
            val primary = if (rawPrimary == surface) Color(0xFF2DD4BF) else rawPrimary
            val textPrimary = if (isLightColor(background)) Color(0xFF0F172A) else Color(0xFFF9FAFB)
            val textSecondary = if (isLightColor(background)) Color(0xFF334155) else Color(0xFFE5E7EB)
            val accent = primary
            val border = textSecondary.copy(alpha = 0.25f)
            VisualThemePalette(
                activeId = "CUSTOM",
                primary = primary,
                secondary = secondary,
                background = background,
                surface = surface,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                accent = accent,
                border = border,
                gradientBrush = Brush.verticalGradient(listOf(surface, background)),
                scheme = buildThemeColorScheme(primary, secondary, background, surface, textPrimary, textSecondary, accent, border)
            )
        }
        else -> {
            val olivePrimary = com.example.ui.theme.APP_THEMES_28_LIST.firstOrNull {
                it.id == "OLIVE_GOLD_LUXURY"
            }
            if (olivePrimary != null) {
                olivePrimary.toVisualPalette()
            } else {
                val primary = Color(0xFFD89A34)
                val secondary = Color(0xFF2A301F)
                val background = Color(0xFF0B120C)
                val surface = Color(0xFF1C2418)
                val textPrimary = Color(0xFFF5EBD0)
                val textSecondary = Color(0xFFC0B28A)
                val accent = Color(0xFFE5B95C)
                val border = Color(0xFFC9A44C).copy(alpha = 0.50f)
                VisualThemePalette(
                    activeId = "OLIVE_GOLD_LUXURY",
                    primary = primary,
                    secondary = secondary,
                    background = background,
                    surface = surface,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    accent = accent,
                    border = border,
                    gradientBrush = Brush.verticalGradient(listOf(surface, background)),
                    scheme = buildThemeColorScheme(primary, secondary, background, surface, textPrimary, textSecondary, accent, border)
                )
            }
        }
    }
}

fun getCityCenterCoords(cityId: String): Pair<Double, Double> {
    return when (cityId) {
        "ye_san" -> Pair(15.3694, 44.1910)
        "ye_ade" -> Pair(12.7855, 45.0186)
        "ye_tai" -> Pair(13.5794, 44.0205)
        "ye_hod" -> Pair(14.7979, 42.9530)
        else -> Pair(15.3694, 44.1910)
    }
}

fun calculateDistanceInMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
    val results = FloatArray(1)
    return try {
        android.location.Location.distanceBetween(lat1, lon1, lat2, lon2, results)
        results[0]
    } catch (e: Exception) {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                Math.sin(dLon / 2) * Math.sin(dLon / 2)
        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        (6371000 * c).toFloat()
    }
}

fun formatDistance(meters: Float): String {
    return if (meters < 1000f) {
        "${meters.toInt()} م"
    } else {
        val km = meters / 1000f
        String.format(java.util.Locale.US, "%.1f كم", km)
    }
}

fun getAreaCoords(areaName: String): Pair<Double, Double> {
    val norm = areaName.lowercase().trim()
    return when {
        norm.contains("تعز") || norm.contains("taiz") || norm.contains("ye_tai") -> Pair(13.5794, 44.0135)
        norm.contains("عدن") || norm.contains("aden") || norm.contains("ye_ade") -> Pair(12.7855, 45.0186)
        norm.contains("الحديدة") || norm.contains("hodeidah") || norm.contains("ye_hud") || norm.contains("hod") -> Pair(14.7979, 42.9530)
        norm.contains("حضرموت") || norm.contains("المكلا") || norm.contains("mukalla") || norm.contains("ye_had") -> Pair(14.5424, 49.1242)
        norm.contains("إب") || norm.contains("ibb") || norm.contains("ye_ibb") -> Pair(13.9667, 44.1833)
        norm.contains("ذمار") || norm.contains("dhamar") || norm.contains("ye_dha") -> Pair(14.5428, 44.4051)
        norm.contains("مأرب") || norm.contains("marib") || norm.contains("ye_mar") -> Pair(15.4542, 45.3262)
        norm.contains("شبوة") || norm.contains("عتق") || norm.contains("shabwah") || norm.contains("ye_sha") -> Pair(14.5377, 46.8319)
        norm.contains("صعدة") || norm.contains("saada") || norm.contains("ye_saa") -> Pair(16.9402, 43.7639)
        norm.contains("لحج") || norm.contains("lahej") || norm.contains("ye_lah") -> Pair(13.0582, 44.8838)
        norm.contains("أبين") || norm.contains("زنجبار") || norm.contains("abyan") || norm.contains("ye_aby") -> Pair(13.1287, 45.3807)
        norm.contains("المهرة") || norm.contains("الغيضة") || norm.contains("mahra") || norm.contains("ye_mah") -> Pair(16.2079, 52.1760)
        norm.contains("حجة") || norm.contains("hajja") || norm.contains("ye_haj") -> Pair(15.6917, 43.6028)
        norm.contains("البيضاء") || norm.contains("bayda") || norm.contains("ye_bay") -> Pair(13.9852, 45.5727)
        norm.contains("عمران") || norm.contains("amran") || norm.contains("ye_amr") -> Pair(15.6594, 43.9439)
        norm.contains("سيئون") || norm.contains("sayun") -> Pair(15.9432, 48.7871)
        else -> Pair(15.3694, 44.1910) // Sana'a default center
    }
}

fun getProviderCoords(provider: ProviderEntity): Pair<Double, Double> {
    if (provider.latitude != 0.0 && provider.longitude != 0.0) {
        return Pair(provider.latitude, provider.longitude)
    }
    val baseStr = when {
        provider.localNeighborhood.isNotEmpty() -> provider.localNeighborhood
        provider.area.isNotEmpty() -> provider.area
        provider.cityId.isNotEmpty() -> provider.cityId
        else -> "صنعاء"
    }
    val base = getAreaCoords(baseStr)
    // تطبيق الإزاحة الحتمية (Deterministic Hash Offset) بين 40 و 160 متر
    val idHash = (provider.id.ifEmpty { provider.name }).hashCode().toLong()
    val hashAngle = (kotlin.math.abs(idHash) % 360).toDouble() * (Math.PI / 180.0)
    val hashOffsetMeters = 40.0 + (kotlin.math.abs(idHash ushr 16) % 120)
    val metersPerDegreeLat = 110540.0
    val metersPerDegreeLng = 111320.0 * kotlin.math.cos(Math.toRadians(base.first))
    val offsetLat = (hashOffsetMeters * kotlin.math.sin(hashAngle)) / metersPerDegreeLat
    val offsetLng = (hashOffsetMeters * kotlin.math.cos(hashAngle)) / metersPerDegreeLng
    return Pair(base.first + offsetLat, base.second + offsetLng)
}

fun getStoreCoords(store: StoreEntity): Pair<Double, Double> {
    if (store.latitude != 0.0 && store.longitude != 0.0) {
        return Pair(store.latitude, store.longitude)
    }
    val baseStr = when {
        store.localNeighborhood.isNotEmpty() -> store.localNeighborhood
        store.cityId.isNotEmpty() -> store.cityId
        else -> "صنعاء"
    }
    val base = getAreaCoords(baseStr)
    // تطبيق الإزاحة الحتمية (Deterministic Hash Offset) بين 40 و 160 متر
    val idHash = (store.id.ifEmpty { store.name }).hashCode().toLong()
    val hashAngle = (kotlin.math.abs(idHash) % 360).toDouble() * (Math.PI / 180.0)
    val hashOffsetMeters = 40.0 + (kotlin.math.abs(idHash ushr 16) % 120)
    val metersPerDegreeLat = 110540.0
    val metersPerDegreeLng = 111320.0 * kotlin.math.cos(Math.toRadians(base.first))
    val offsetLat = (hashOffsetMeters * kotlin.math.sin(hashAngle)) / metersPerDegreeLat
    val offsetLng = (hashOffsetMeters * kotlin.math.cos(hashAngle)) / metersPerDegreeLng
    return Pair(base.first + offsetLat, base.second + offsetLng)
}

fun getPropertyCoords(property: PropertyEntity): Pair<Double, Double> {
    if (property.latitude != 0.0 && property.longitude != 0.0) {
        return Pair(property.latitude, property.longitude)
    }
    val baseStr = when {
        property.localNeighborhood.isNotEmpty() -> property.localNeighborhood
        property.cityId.isNotEmpty() -> property.cityId
        else -> "صنعاء"
    }
    val base = getAreaCoords(baseStr)
    // تطبيق الإزاحة الحتمية (Deterministic Hash Offset) بين 40 و 160 متر
    val idHash = (property.id.ifEmpty { property.title }).hashCode().toLong()
    val hashAngle = (kotlin.math.abs(idHash) % 360).toDouble() * (Math.PI / 180.0)
    val hashOffsetMeters = 40.0 + (kotlin.math.abs(idHash ushr 16) % 120)
    val metersPerDegreeLat = 110540.0
    val metersPerDegreeLng = 111320.0 * kotlin.math.cos(Math.toRadians(base.first))
    val offsetLat = (hashOffsetMeters * kotlin.math.sin(hashAngle)) / metersPerDegreeLat
    val offsetLng = (hashOffsetMeters * kotlin.math.cos(hashAngle)) / metersPerDegreeLng
    return Pair(base.first + offsetLat, base.second + offsetLng)
}

fun getProviderCoords(providerId: String): Pair<Double, Double> {
    return when (providerId) {
        "p_amin" -> Pair(15.3694, 44.1910)
        else -> {
            val idHash = providerId.hashCode().toLong()
            val hashAngle = (kotlin.math.abs(idHash) % 360).toDouble() * (Math.PI / 180.0)
            val hashOffsetMeters = 40.0 + (kotlin.math.abs(idHash ushr 16) % 120)
            val metersPerDegreeLat = 110540.0
            val metersPerDegreeLng = 111320.0 * kotlin.math.cos(Math.toRadians(15.3694))
            val offsetLat = (hashOffsetMeters * kotlin.math.sin(hashAngle)) / metersPerDegreeLat
            val offsetLng = (hashOffsetMeters * kotlin.math.cos(hashAngle)) / metersPerDegreeLng
            Pair(15.3694 + offsetLat, 44.1910 + offsetLng)
        }
    }
}

fun getDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    return calculateDistanceInMeters(lat1, lon1, lat2, lon2) / 1000.0
}

@Deprecated("Use FirebaseStorageUploader.uploadImageUri instead")
fun convertUriToBase64(@Suppress("UNUSED_PARAMETER") context: Context, uri: Uri): String {
    return uri.toString()
}

fun Color.luminance(): Float {
    return (0.2126f * this.red + 0.7152f * this.green + 0.0722f * this.blue)
}

fun isMoreThan8HoursBefore(timestamp: Long): Boolean {
    val diff = timestamp - System.currentTimeMillis()
    return diff > (8 * 60 * 60 * 1000)
}

fun formatCurrencyYer(amount: Double, suffix: String = "ر.ي"): String {
    val formatted = java.text.NumberFormat.getNumberInstance(java.util.Locale.US).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }.format(amount)
    return "$formatted $suffix"
}

fun formatCurrencyWithUnit(amount: Double, currency: String = "YER"): String {
    val normalized = currency.trim().uppercase(java.util.Locale.ROOT).ifBlank { "YER" }
    val unitLabel = when (normalized) {
        "YER", "ر.ي", "ريال", "ريال يمني" -> "ر.ي"
        else -> normalized
    }
    val formatted = java.text.NumberFormat.getNumberInstance(java.util.Locale.US).apply {
        maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
        minimumFractionDigits = 0
    }.format(amount)
    return "$formatted $unitLabel"
}
