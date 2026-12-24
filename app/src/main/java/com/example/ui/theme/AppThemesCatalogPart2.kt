package com.example.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * 🎨 الجزء الثاني من كتالوج الثيمات الفاخرة (15 إلى 28)
 */
internal val APP_THEMES_PART_2: List<ThemeSpecItem> = listOf(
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
