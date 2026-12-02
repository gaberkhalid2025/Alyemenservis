package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val TajawalFontFamily = FontFamily(Font(R.font.tajawal, FontWeight.Normal))
val CairoFontFamily = FontFamily(Font(R.font.cairo, FontWeight.Normal))
val IBMPlexSansArabicFontFamily = FontFamily(Font(R.font.ibm_plex_sans_arabic, FontWeight.Normal))
val InterFontFamily = FontFamily(Font(R.font.inter, FontWeight.Normal))

fun resolveAppFontFamily(activeFontKey: String): FontFamily = when (activeFontKey.lowercase().trim()) {
    "tajawal" -> TajawalFontFamily
    "ibm_plex", "ibm", "amiri" -> IBMPlexSansArabicFontFamily
    "system" -> FontFamily.Default
    "inter" -> InterFontFamily
    else -> CairoFontFamily
}

fun buildAppTypography(activeFontKey: String = "cairo"): Typography {
    val primaryFamily = resolveAppFontFamily(activeFontKey)
    val bodyFamily = if (activeFontKey.lowercase().trim() == "system") FontFamily.Default else IBMPlexSansArabicFontFamily
    val labelFamily = if (activeFontKey.lowercase().trim() == "system") FontFamily.Default else TajawalFontFamily

    return Typography(
        displayLarge = TextStyle(fontFamily = primaryFamily, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 44.sp, letterSpacing = (-0.25).sp),
        displayMedium = TextStyle(fontFamily = primaryFamily, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 40.sp),
        displaySmall = TextStyle(fontFamily = primaryFamily, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 36.sp),
        headlineLarge = TextStyle(fontFamily = primaryFamily, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 34.sp),
        headlineMedium = TextStyle(fontFamily = primaryFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 30.sp),
        headlineSmall = TextStyle(fontFamily = primaryFamily, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp),
        titleLarge = TextStyle(fontFamily = primaryFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 26.sp),
        titleMedium = TextStyle(fontFamily = primaryFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp),
        titleSmall = TextStyle(fontFamily = labelFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
        bodyLarge = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
        labelLarge = TextStyle(fontFamily = labelFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
        labelMedium = TextStyle(fontFamily = labelFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
        labelSmall = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp)
    )
}

val Typography = buildAppTypography("cairo")
