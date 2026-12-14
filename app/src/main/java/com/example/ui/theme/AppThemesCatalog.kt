package com.example.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material3.Icon
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.utils.VisualThemePalette

/**
 * 🎨 كتالوج الثيمات الفاخرة الـ 28 (داكنة وفاتحة) بأيقونات 3D
 */
data class ThemeSpecItem(
    val id: String,
    val nameAr: String,
    val modeDesc: String,
    val isDark: Boolean,
    val primary: Color,
    val secondary: Color,
    val background: Color,
    val surface: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val border: Color,
    val radioColor: Color,
    val badgeGradient: List<Color>,
    val iconSymbol: String // "crescent" or "sparkles"
) {
    fun toVisualPalette(): VisualThemePalette {
        val onPrimary = if (isDark) Color.White else Color(0xFF0F172A)
        val scheme = if (isDark) {
            darkColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                secondary = secondary,
                onSecondary = Color.White,
                background = background,
                onBackground = textPrimary,
                surface = surface,
                onSurface = textPrimary,
                tertiary = accent,
                outline = border
            )
        } else {
            lightColorScheme(
                primary = primary,
                onPrimary = Color.White,
                secondary = secondary,
                onSecondary = Color.White,
                background = background,
                onBackground = textPrimary,
                surface = surface,
                onSurface = textPrimary,
                tertiary = accent,
                outline = border
            )
        }
        return VisualThemePalette(
            activeId = id,
            primary = primary,
            secondary = secondary,
            background = background,
            surface = surface,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            accent = accent,
            border = border,
            gradientBrush = Brush.verticalGradient(listOf(surface, background)),
            scheme = scheme,
            isDark = isDark,
            themeNameAr = nameAr,
            modeDesc = modeDesc,
            iconBadgeGradient = badgeGradient,
            iconSymbol = iconSymbol
        )
    }
}

val APP_THEMES_28_LIST: List<ThemeSpecItem> = listOf(
    // 1. الزمردي التراثي (النشط افتراضياً)
    ThemeSpecItem(
        id = "EMERALD_YEMEN",
        nameAr = "الزمردي التراثي",
        modeDesc = "وضع داكن فاخر",
        isDark = true,
        primary = Color(0xFF10B981),
        secondary = Color(0xFF134E4A),
        background = Color(0xFF042624),
        surface = Color(0xFF0A3D3A),
        textPrimary = Color(0xFFF0FDF4),
        textSecondary = Color(0xFFCCFBF1),
        accent = Color(0xFF2DD4BF),
        border = Color(0xFF2DD4BF).copy(alpha = 0.28f),
        radioColor = Color(0xFF10B981),
        badgeGradient = listOf(Color(0xFF34D399), Color(0xFF10B981), Color(0xFF064E3B)),
        iconSymbol = "crescent"
    ),

    // 2. البحري الملكي والذهب
    ThemeSpecItem(
        id = "ROYAL_NAVY_GOLD",
        nameAr = "البحري الملكي والذهب",
        modeDesc = "وضع داكن فاخر",
        isDark = true,
        primary = Color(0xFF1D4ED8),
        secondary = Color(0xFF1E3A8A),
        background = Color(0xFF0A192F),
        surface = Color(0xFF112240),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFF94A3B8),
        accent = Color(0xFFFBBF24),
        border = Color(0xFFFBBF24).copy(alpha = 0.32f),
        radioColor = Color(0xFFFBBF24),
        badgeGradient = listOf(Color(0xFFFDE68A), Color(0xFFF59E0B), Color(0xFFB45309)),
        iconSymbol = "crescent"
    ),

    // 3. المريمية الزيتونية الفاتحة
    ThemeSpecItem(
        id = "LIGHT_SAGE_OLIVE",
        nameAr = "المريمية الزيتونية الفاتحة",
        modeDesc = "وضع فاتح مشرق",
        isDark = false,
        primary = Color(0xFF3B5B43),
        secondary = Color(0xFF62826A),
        background = Color(0xFFF4F7F4),
        surface = Color(0xFFFFFFFF),
        textPrimary = Color(0xFF1E2D22),
        textSecondary = Color(0xFF4E6353),
        accent = Color(0xFF2E4F37),
        border = Color(0xFF4A6B53).copy(alpha = 0.22f),
        radioColor = Color(0xFF4A6B53),
        badgeGradient = listOf(Color(0xFFE2EBE3), Color(0xFFA8BFA9), Color(0xFF527357)),
        iconSymbol = "sparkles"
    ),

    // 4. الصحراوي الذهبي الدافئ
    ThemeSpecItem(
        id = "WARM_DESERT_GOLD",
        nameAr = "الصحراوي الذهبي الدافئ",
        modeDesc = "وضع فاتح مشرق",
        isDark = false,
        primary = Color(0xFFD97706),
        secondary = Color(0xFFF59E0B),
        background = Color(0xFFFDF8F0),
        surface = Color(0xFFFFFFFF),
        textPrimary = Color(0xFF291804),
        textSecondary = Color(0xFF63431B),
        accent = Color(0xFFB45309),
        border = Color(0xFFD97706).copy(alpha = 0.22f),
        radioColor = Color(0xFFD97706),
        badgeGradient = listOf(Color(0xFFFEF3C7), Color(0xFFFBBF24), Color(0xFFD97706)),
        iconSymbol = "sparkles"
    ),

    // 5. السماوي الثلجي النقي
    ThemeSpecItem(
        id = "PURE_ICE_SKY",
        nameAr = "السماوي الثلجي النقي",
        modeDesc = "وضع فاتح مشرق",
        isDark = false,
        primary = Color(0xFF0284C7),
        secondary = Color(0xFF38BDF8),
        background = Color(0xFFF0F8FF),
        surface = Color(0xFFFFFFFF),
        textPrimary = Color(0xFF082F49),
        textSecondary = Color(0xFF334155),
        accent = Color(0xFF0EA5E9),
        border = Color(0xFF0284C7).copy(alpha = 0.22f),
        radioColor = Color(0xFF0284C7),
        badgeGradient = listOf(Color(0xFFE0F2FE), Color(0xFF38BDF8), Color(0xFF0284C7)),
        iconSymbol = "sparkles"
    ),

    // 6. الياقوت الأزرق والحواف الذهبية
    ThemeSpecItem(
        id = "SAPPHIRE_GOLD_EDGE",
        nameAr = "الياقوت الأزرق والحواف الذهبية",
        modeDesc = "وضع داكن فاخر",
        isDark = true,
        primary = Color(0xFF2563EB),
        secondary = Color(0xFF1E3A8A),
        background = Color(0xFF0B1938),
        surface = Color(0xFF132752),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFF94A3B8),
        accent = Color(0xFFEAB308),
        border = Color(0xFFEAB308).copy(alpha = 0.34f),
        radioColor = Color(0xFFEAB308),
        badgeGradient = listOf(Color(0xFFFEF08A), Color(0xFFEAB308), Color(0xFF854D0E)),
        iconSymbol = "crescent"
    ),

    // 7. البرونز الداكن وتوهج النحاس
    ThemeSpecItem(
        id = "DARK_BRONZE_COPPER",
        nameAr = "البرونز الداكن وتوهج النحاس",
        modeDesc = "وضع داكن فاخر",
        isDark = true,
        primary = Color(0xFFEA580C),
        secondary = Color(0xFF9A3412),
        background = Color(0xFF1E1510),
        surface = Color(0xFF2D1F17),
        textPrimary = Color(0xFFFFF7ED),
        textSecondary = Color(0xFFFED7AA),
        accent = Color(0xFFF97316),
        border = Color(0xFFF97316).copy(alpha = 0.30f),
        radioColor = Color(0xFFEA580C),
        badgeGradient = listOf(Color(0xFFFDBA74), Color(0xFFEA580C), Color(0xFF7C2D12)),
        iconSymbol = "crescent"
    ),

    // 8. الزيتوني العتيق والذهب التراثي
    ThemeSpecItem(
        id = "ANTIQUE_OLIVE_GOLD",
        nameAr = "الزيتوني العتيق والذهب التراثي",
        modeDesc = "وضع داكن فاخر",
        isDark = true,
        primary = Color(0xFF65A30D),
        secondary = Color(0xFF365314),
        background = Color(0xFF141E10),
        surface = Color(0xFF1F2E19),
        textPrimary = Color(0xFFF7FEE7),
        textSecondary = Color(0xFFBEF264),
        accent = Color(0xFFCA8A04),
        border = Color(0xFFCA8A04).copy(alpha = 0.30f),
        radioColor = Color(0xFFCA8A04),
        badgeGradient = listOf(Color(0xFFFEF08A), Color(0xFFCA8A04), Color(0xFF713F12)),
        iconSymbol = "crescent"
    ),

    // 9. الزمرد المحيطي والذهب
    ThemeSpecItem(
        id = "OCEANIC_EMERALD_GOLD",
        nameAr = "الزمرد المحيطي والذهب",
        modeDesc = "وضع داكن فاخر",
        isDark = true,
        primary = Color(0xFF0D9488),
        secondary = Color(0xFF115E59),
        background = Color(0xFF042628),
        surface = Color(0xFF0A3C3E),
        textPrimary = Color(0xFFF0FDFA),
        textSecondary = Color(0xFF99F6E4),
        accent = Color(0xFFF59E0B),
        border = Color(0xFFF59E0B).copy(alpha = 0.28f),
        radioColor = Color(0xFF0D9488),
        badgeGradient = listOf(Color(0xFF5EEAD4), Color(0xFF0D9488), Color(0xFF115E59)),
        iconSymbol = "crescent"
    ),

    // 10. الأكوا الكريستالي المثلج
    ThemeSpecItem(
        id = "CRYSTAL_AQUA_ICE",
        nameAr = "الأكوا الكريستالي المثلج",
        modeDesc = "وضع داكن فاخر",
        isDark = true,
        primary = Color(0xFF06B6D4),
        secondary = Color(0xFF0891B2),
        background = Color(0xFF05232A),
        surface = Color(0xFF0C353F),
        textPrimary = Color(0xFFECFEFF),
        textSecondary = Color(0xFFA5F3FC),
        accent = Color(0xFF22D3EE),
        border = Color(0xFF22D3EE).copy(alpha = 0.26f),
        radioColor = Color(0xFF06B6D4),
        badgeGradient = listOf(Color(0xFFA5F3FC), Color(0xFF06B6D4), Color(0xFF0E7490)),
        iconSymbol = "sparkles"
    ),

    // 11. الأسود الملكي والبلاتين
    ThemeSpecItem(
        id = "ROYAL_OBSIDIAN_PLATINUM",
        nameAr = "الأسود الملكي والبلاتين",
        modeDesc = "وضع داكن فاخر",
        isDark = true,
        primary = Color(0xFF94A3B8),
        secondary = Color(0xFF334155),
        background = Color(0xFF0B0F19),
        surface = Color(0xFF151D2C),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFFCBD5E1),
        accent = Color(0xFFE2E8F0),
        border = Color(0xFFE2E8F0).copy(alpha = 0.22f),
        radioColor = Color(0xFFE2E8F0),
        badgeGradient = listOf(Color(0xFFF1F5F9), Color(0xFF94A3B8), Color(0xFF1E293B)),
        iconSymbol = "crescent"
    ),

    // 12. عقيق صنعاء العتيق
    ThemeSpecItem(
        id = "SANAANI_AGATE_AMBER",
        nameAr = "عقيق صنعاء العتيق",
        modeDesc = "وضع داكن فاخر",
        isDark = true,
        primary = Color(0xFFDC2626),
        secondary = Color(0xFF7F1D1D),
        background = Color(0xFF1A0D0D),
        surface = Color(0xFF281414),
        textPrimary = Color(0xFFFEF2F2),
        textSecondary = Color(0xFFFECACA),
        accent = Color(0xFFF59E0B),
        border = Color(0xFFF59E0B).copy(alpha = 0.30f),
        radioColor = Color(0xFFDC2626),
        badgeGradient = listOf(Color(0xFFFCA5A5), Color(0xFFDC2626), Color(0xFF7F1D1D)),
        iconSymbol = "crescent"
    ),

    // 13. الليلي البنفسجي الإمبراطوري
    ThemeSpecItem(
        id = "IMPERIAL_MIDNIGHT_PURPLE",
        nameAr = "الليلي البنفسجي الإمبراطوري",
        modeDesc = "وضع داكن فاخر",
        isDark = true,
        primary = Color(0xFF8B5CF6),
        secondary = Color(0xFF5B21B6),
        background = Color(0xFF130B24),
        surface = Color(0xFF1E1238),
        textPrimary = Color(0xFFFAF5FF),
        textSecondary = Color(0xFFE9D5FF),
        accent = Color(0xFFA78BFA),
        border = Color(0xFFA78BFA).copy(alpha = 0.28f),
        radioColor = Color(0xFF8B5CF6),
        badgeGradient = listOf(Color(0xFFDDD6FE), Color(0xFF8B5CF6), Color(0xFF4C1D95)),
        iconSymbol = "crescent"
    ),

    // 14. كاربون الفضاء الكوني
    ThemeSpecItem(
        id = "COSMIC_CARBON_SILVER",
        nameAr = "كاربون الفضاء الكوني",
        modeDesc = "وضع داكن فاخر",
        isDark = true,
        primary = Color(0xFF9CA3AF),
        secondary = Color(0xFF374151),
        background = Color(0xFF111827),
        surface = Color(0xFF1F2937),
        textPrimary = Color(0xFFF9FAFB),
        textSecondary = Color(0xFFD1D5DB),
        accent = Color(0xFFE5E7EB),
        border = Color(0xFFE5E7EB).copy(alpha = 0.20f),
        radioColor = Color(0xFF9CA3AF),
        badgeGradient = listOf(Color(0xFFD1D5DB), Color(0xFF4B5563), Color(0xFF111827)),
        iconSymbol = "crescent"
    ),

    // 15. الياقوت الأحمر الدموي
    ThemeSpecItem(
        id = "CRIMSON_RUBY_LUXURY",
        nameAr = "الياقوت الأحمر الدموي",
        modeDesc = "وضع داكن فاخر",
        isDark = true,
        primary = Color(0xFFE11D48),
        secondary = Color(0xFF881337),
        background = Color(0xFF1F0D14),
        surface = Color(0xFF2D141E),
        textPrimary = Color(0xFFFFF1F2),
        textSecondary = Color(0xFFFECDD3),
        accent = Color(0xFFFB7185),
        border = Color(0xFFFB7185).copy(alpha = 0.28f),
        radioColor = Color(0xFFE11D48),
        badgeGradient = listOf(Color(0xFFFDA4AF), Color(0xFFE11D48), Color(0xFF4C0519)),
        iconSymbol = "crescent"
    ),

    // 16. أزرق المحيط العميق
    ThemeSpecItem(
        id = "DEEP_OCEAN_ABYSS",
        nameAr = "أزرق المحيط العميق",
        modeDesc = "وضع داكن فاخر",
        isDark = true,
        primary = Color(0xFF2563EB),
        secondary = Color(0xFF1D4ED8),
        background = Color(0xFF03142B),
        surface = Color(0xFF0A2244),
        textPrimary = Color(0xFFEFF6FF),
        textSecondary = Color(0xFFBFDBFE),
        accent = Color(0xFF60A5FA),
        border = Color(0xFF60A5FA).copy(alpha = 0.26f),
        radioColor = Color(0xFF2563EB),
        badgeGradient = listOf(Color(0xFF93C5FD), Color(0xFF2563EB), Color(0xFF1E3A8A)),
        iconSymbol = "crescent"
    ),

    // 17. الأخضر الغابي العتيق
    ThemeSpecItem(
        id = "VINTAGE_FOREST_BRASS",
        nameAr = "الأخضر الغابي العتيق",
        modeDesc = "وضع داكن فاخر",
        isDark = true,
        primary = Color(0xFF15803D),
        secondary = Color(0xFF14532D),
        background = Color(0xFF091C10),
        surface = Color(0xFF122B1A),
        textPrimary = Color(0xFFF0FDF4),
        textSecondary = Color(0xFFBBF7D0),
        accent = Color(0xFF86EFAC),
        border = Color(0xFF86EFAC).copy(alpha = 0.26f),
        radioColor = Color(0xFF15803D),
        badgeGradient = listOf(Color(0xFF86EFAC), Color(0xFF15803D), Color(0xFF052E16)),
        iconSymbol = "crescent"
    ),

    // 18. المرمر الأبيض الكريستالي
    ThemeSpecItem(
        id = "PURE_CRYSTAL_MARBLE",
        nameAr = "المرمر الأبيض الكريستالي",
        modeDesc = "وضع فاتح مشرق",
        isDark = false,
        primary = Color(0xFF2563EB),
        secondary = Color(0xFF3B82F6),
        background = Color(0xFFF8FAFC),
        surface = Color(0xFFFFFFFF),
        textPrimary = Color(0xFF0F172A),
        textSecondary = Color(0xFF475569),
        accent = Color(0xFF0284C7),
        border = Color(0xFF2563EB).copy(alpha = 0.20f),
        radioColor = Color(0xFF2563EB),
        badgeGradient = listOf(Color(0xFFFFFFFF), Color(0xFFE2E8F0), Color(0xFF94A3B8)),
        iconSymbol = "sparkles"
    ),

    // 19. الياسمين الدمشقي الفاتح
    ThemeSpecItem(
        id = "LIGHT_DAMASCUS_JASMINE",
        nameAr = "الياسمين الدمشقي الفاتح",
        modeDesc = "وضع فاتح مشرق",
        isDark = false,
        primary = Color(0xFF059669),
        secondary = Color(0xFF10B981),
        background = Color(0xFFF6FBF8),
        surface = Color(0xFFFFFFFF),
        textPrimary = Color(0xFF064E3B),
        textSecondary = Color(0xFF374151),
        accent = Color(0xFF10B981),
        border = Color(0xFF059669).copy(alpha = 0.20f),
        radioColor = Color(0xFF059669),
        badgeGradient = listOf(Color(0xFFECFDF5), Color(0xFFA7F3D0), Color(0xFF059669)),
        iconSymbol = "sparkles"
    ),

    // 20. الخزامى الملكي الفاتح
    ThemeSpecItem(
        id = "ROYAL_LAVENDER_MIST",
        nameAr = "الخزامى الملكي الفاتح",
        modeDesc = "وضع فاتح مشرق",
        isDark = false,
        primary = Color(0xFF7C3AED),
        secondary = Color(0xFF8B5CF6),
        background = Color(0xFFF7F5FC),
        surface = Color(0xFFFFFFFF),
        textPrimary = Color(0xFF2E1065),
        textSecondary = Color(0xFF4C1D95),
        accent = Color(0xFF8B5CF6),
        border = Color(0xFF7C3AED).copy(alpha = 0.20f),
        radioColor = Color(0xFF7C3AED),
        badgeGradient = listOf(Color(0xFFF5F3FF), Color(0xFFDDD6FE), Color(0xFF7C3AED)),
        iconSymbol = "sparkles"
    ),

    // 21. الفيروزي المنعش الفاتح
    ThemeSpecItem(
        id = "FRESH_TURQUOISE_BREEZE",
        nameAr = "الفيروزي المنعش الفاتح",
        modeDesc = "وضع فاتح مشرق",
        isDark = false,
        primary = Color(0xFF0D9488),
        secondary = Color(0xFF14B8A6),
        background = Color(0xFFF0FDF9),
        surface = Color(0xFFFFFFFF),
        textPrimary = Color(0xFF134E4A),
        textSecondary = Color(0xFF334155),
        accent = Color(0xFF14B8A6),
        border = Color(0xFF0D9488).copy(alpha = 0.20f),
        radioColor = Color(0xFF0D9488),
        badgeGradient = listOf(Color(0xFFCCFBF1), Color(0xFF5EEAD4), Color(0xFF0D9488)),
        iconSymbol = "sparkles"
    ),

    // 22. القهوة الخولانية الفاخرة
    ThemeSpecItem(
        id = "KHAWLAN_LUXURY_COFFEE",
        nameAr = "القهوة الخولانية الفاخرة",
        modeDesc = "وضع فاتح مشرق",
        isDark = false,
        primary = Color(0xFF78350F),
        secondary = Color(0xFF92400E),
        background = Color(0xFFFDFBF7),
        surface = Color(0xFFFFFFFF),
        textPrimary = Color(0xFF451A03),
        textSecondary = Color(0xFF78350F),
        accent = Color(0xFFB45309),
        border = Color(0xFF78350F).copy(alpha = 0.20f),
        radioColor = Color(0xFF78350F),
        badgeGradient = listOf(Color(0xFFFEF3C7), Color(0xFFD97706), Color(0xFF78350F)),
        iconSymbol = "sparkles"
    ),

    // 23. العاجي الرملي الملكي
    ThemeSpecItem(
        id = "ROYAL_IVORY_SAND",
        nameAr = "العاجي الرملي الملكي",
        modeDesc = "وضع فاتح مشرق",
        isDark = false,
        primary = Color(0xFF92400E),
        secondary = Color(0xFFB45309),
        background = Color(0xFFFAF7F2),
        surface = Color(0xFFFFFFFF),
        textPrimary = Color(0xFF3F2008),
        textSecondary = Color(0xFF78350F),
        accent = Color(0xFFD97706),
        border = Color(0xFF92400E).copy(alpha = 0.20f),
        radioColor = Color(0xFF92400E),
        badgeGradient = listOf(Color(0xFFFFFBEB), Color(0xFFFDE68A), Color(0xFFB45309)),
        iconSymbol = "sparkles"
    ),

    // 24. البلاتيني الحديث الفاتح
    ThemeSpecItem(
        id = "MODERN_LIGHT_PLATINUM",
        nameAr = "البلاتيني الحديث الفاتح",
        modeDesc = "وضع فاتح مشرق",
        isDark = false,
        primary = Color(0xFF334155),
        secondary = Color(0xFF475569),
        background = Color(0xFFF1F5F9),
        surface = Color(0xFFFFFFFF),
        textPrimary = Color(0xFF0F172A),
        textSecondary = Color(0xFF475569),
        accent = Color(0xFF0284C7),
        border = Color(0xFF475569).copy(alpha = 0.20f),
        radioColor = Color(0xFF475569),
        badgeGradient = listOf(Color(0xFFF8FAFC), Color(0xFFCBD5E1), Color(0xFF475569)),
        iconSymbol = "sparkles"
    ),

    // 25. الغروب الذهبي الساحر
    ThemeSpecItem(
        id = "SUNSET_AMBER_ROSE",
        nameAr = "الغروب الذهبي الساحر",
        modeDesc = "وضع فاتح مشرق",
        isDark = false,
        primary = Color(0xFFEA580C),
        secondary = Color(0xFFF97316),
        background = Color(0xFFFFF8F6),
        surface = Color(0xFFFFFFFF),
        textPrimary = Color(0xFF431407),
        textSecondary = Color(0xFF9A3412),
        accent = Color(0xFFF97316),
        border = Color(0xFFEA580C).copy(alpha = 0.20f),
        radioColor = Color(0xFFEA580C),
        badgeGradient = listOf(Color(0xFFFFEDD5), Color(0xFFFB923C), Color(0xFFC2410C)),
        iconSymbol = "sparkles"
    ),

    // 26. أفق الفجر الهادئ
    ThemeSpecItem(
        id = "DAWN_HORIZON_MIST",
        nameAr = "أفق الفجر الهادئ",
        modeDesc = "وضع فاتح مشرق",
        isDark = false,
        primary = Color(0xFF0F766E),
        secondary = Color(0xFF14B8A6),
        background = Color(0xFFF2FBF9),
        surface = Color(0xFFFFFFFF),
        textPrimary = Color(0xFF134E4A),
        textSecondary = Color(0xFF334155),
        accent = Color(0xFF06B6D4),
        border = Color(0xFF0F766E).copy(alpha = 0.20f),
        radioColor = Color(0xFF0F766E),
        badgeGradient = listOf(Color(0xFFE0F2FE), Color(0xFF99F6E4), Color(0xFF0F766E)),
        iconSymbol = "sparkles"
    ),

    // 27. شفق عدن الوردي
    ThemeSpecItem(
        id = "ADEN_TWILIGHT_CORAL",
        nameAr = "شفق عدن الوردي",
        modeDesc = "وضع فاتح مشرق",
        isDark = false,
        primary = Color(0xFFBE185D),
        secondary = Color(0xFFDB2777),
        background = Color(0xFFFDF2F8),
        surface = Color(0xFFFFFFFF),
        textPrimary = Color(0xFF500724),
        textSecondary = Color(0xFF831843),
        accent = Color(0xFFDB2777),
        border = Color(0xFFBE185D).copy(alpha = 0.20f),
        radioColor = Color(0xFFBE185D),
        badgeGradient = listOf(Color(0xFFFCE7F3), Color(0xFFF472B6), Color(0xFF9D174D)),
        iconSymbol = "sparkles"
    ),

    // 28. اللؤلؤي الرمادي الفاخر
    ThemeSpecItem(
        id = "LUXURY_PEARL_SLATE",
        nameAr = "اللؤلؤي الرمادي الفاخر",
        modeDesc = "وضع فاتح مشرق",
        isDark = false,
        primary = Color(0xFF374151),
        secondary = Color(0xFF4B5563),
        background = Color(0xFFF9FAFB),
        surface = Color(0xFFFFFFFF),
        textPrimary = Color(0xFF111827),
        textSecondary = Color(0xFF4B5563),
        accent = Color(0xFF4B5563),
        border = Color(0xFF374151).copy(alpha = 0.20f),
        radioColor = Color(0xFF374151),
        badgeGradient = listOf(Color(0xFFF3F4F6), Color(0xFFE5E7EB), Color(0xFF6B7280)),
        iconSymbol = "sparkles"
    )
)

/**
 * 🌟 مكون الأيقونة ثلاثية الأبعاد 3D البارزة اللامعة
 */
@Composable
fun Theme3DIconBadge(
    gradientColors: List<Color>,
    iconSymbol: String,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(52.dp)
            .shadow(elevation = 6.dp, shape = RoundedCornerShape(14.dp), ambientColor = gradientColors.first().copy(alpha = 0.4f), spotColor = Color.Black.copy(alpha = 0.5f))
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(gradientColors))
            .border(
                width = 1.2.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.55f),
                        Color.White.copy(alpha = 0.15f),
                        Color.Black.copy(alpha = 0.25f)
                    )
                ),
                shape = RoundedCornerShape(14.dp)
            )
    ) {
        // Specular 3D Highlight Oval at the top
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(0.85f)
                .height(18.dp)
                .clip(RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.35f), Color.Transparent)
                    )
                )
        )

        // The Emblem Icon
        if (iconSymbol == "crescent") {
            Icon(
                imageVector = Icons.Default.NightlightRound,
                contentDescription = "ثيم ليلي داكن",
                tint = Color.White.copy(alpha = 0.95f),
                modifier = Modifier
                    .size(24.dp)
                    .shadow(elevation = 3.dp, shape = RoundedCornerShape(12.dp))
            )
        } else {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = "ثيم نهاري مشرق",
                tint = Color.White.copy(alpha = 0.95f),
                modifier = Modifier
                    .size(24.dp)
                    .shadow(elevation = 3.dp, shape = RoundedCornerShape(12.dp))
            )
        }
    }
}
