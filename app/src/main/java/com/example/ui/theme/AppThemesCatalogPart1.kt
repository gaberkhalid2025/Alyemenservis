package com.example.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * 🎨 الجزء الأول من كتالوج الثيمات الفاخرة (1 إلى 14)
 */
internal val APP_THEMES_PART_1: List<ThemeSpecItem> = listOf(
    // 0. الزيتوني الذهبي الفاخر (الثيم الأساسي النشط افتراضياً)
    ThemeSpecItem(
        id = "OLIVE_GOLD_LUXURY",
        nameAr = "الزيتوني الذهبي الفاخر",
        modeDesc = "الثيم الأساسي • داكن ملكي",
        isDark = true,
        primary = Color(0xFFD89A34),
        secondary = Color(0xFF2A301F),
        background = Color(0xFF0B120C),
        surface = Color(0xFF1C2418),
        textPrimary = Color(0xFFF5EBD0),
        textSecondary = Color(0xFFC0B28A),
        accent = Color(0xFFE5B95C),
        border = Color(0xFFC9A44C).copy(alpha = 0.50f),
        radioColor = Color(0xFFE5B95C),
        badgeGradient = listOf(Color(0xFFF2C55F), Color(0xFFD89A34), Color(0xFF6B4C13)),
        iconSymbol = "crescent"
    ),

    // 1. الزمردي التراثي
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
    )
)
