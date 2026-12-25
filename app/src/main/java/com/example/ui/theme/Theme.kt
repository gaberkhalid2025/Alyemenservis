package com.example.ui.theme

import com.example.utils.*
import com.example.ui.*

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = OliveGoldPrimary,
    onPrimary = OliveOnGoldDark,
    secondary = OliveMedallionFill,
    onSecondary = OliveTextIvory,
    tertiary = OliveGoldAccent,
    onTertiary = OliveOnGoldDark,
    background = OliveObsidianBackground,
    onBackground = OliveTextIvory,
    surface = OliveSurfaceCard,
    onSurface = OliveTextIvory,
    surfaceVariant = OliveMedallionFill,
    onSurfaceVariant = OliveTextSand,
    outline = OliveGoldBorder.copy(alpha = 0.52f),
  )

private val LightColorScheme =
  lightColorScheme(
    primary = EmeraldGreen,
    onPrimary = White,
    secondary = Gold,
    onSecondary = Black,
    background = White,
    onBackground = Black,
    surface = White,
    onSurface = Black,
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  // Dynamic color is available on Android 12+
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }

      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
