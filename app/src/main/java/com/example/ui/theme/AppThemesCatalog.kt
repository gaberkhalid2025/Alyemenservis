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
        fun isBright(c: Color): Boolean =
            androidx.core.graphics.ColorUtils.calculateLuminance(
                android.graphics.Color.argb(
                    (c.alpha * 255).toInt(),
                    (c.red * 255).toInt(),
                    (c.green * 255).toInt(),
                    (c.blue * 255).toInt()
                )
            ) > 0.22
        val onPrimary = if (isBright(primary)) Color(0xFF1A1408) else Color.White
        val onSecondary = if (isBright(secondary)) Color(0xFF1A1408) else textPrimary
        val onTertiary = if (isBright(accent)) Color(0xFF1A1408) else Color.White
        val scheme = if (isDark) {
            darkColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                secondary = secondary,
                onSecondary = onSecondary,
                background = background,
                onBackground = textPrimary,
                surface = surface,
                onSurface = textPrimary,
                surfaceVariant = secondary,
                onSurfaceVariant = textSecondary,
                tertiary = accent,
                onTertiary = onTertiary,
                outline = border
            )
        } else {
            lightColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                secondary = secondary,
                onSecondary = onSecondary,
                background = background,
                onBackground = textPrimary,
                surface = surface,
                onSurface = textPrimary,
                surfaceVariant = secondary,
                onSurfaceVariant = textSecondary,
                tertiary = accent,
                onTertiary = onTertiary,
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

val APP_THEMES_28_LIST: List<ThemeSpecItem> = APP_THEMES_PART_1 + APP_THEMES_PART_2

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
