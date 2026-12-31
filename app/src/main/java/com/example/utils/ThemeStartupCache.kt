package com.example.utils

import android.content.Context
import com.example.data.AdminSettingsEntity

/**
 * Persists the last confirmed theme & custom surface/footer palette locally
 * so cold starts render the exact active theme on frame 1 without flashing
 * from the default OLIVE_GOLD_LUXURY palette to the saved server theme.
 */
object ThemeStartupCache {
    const val PREFS_NAME = "app_theme_prefs"
    private const val KEY_ACTIVE_THEME_ID = "active_theme_id"
    private const val KEY_CUSTOM_PRIMARY = "custom_primary_hex"
    private const val KEY_CUSTOM_SECONDARY = "custom_secondary_hex"
    private const val KEY_CUSTOM_BACKGROUND = "custom_background_hex"
    private const val KEY_CUSTOM_SURFACE = "custom_surface_hex"
    private const val KEY_FOOTER_BG = "footer_bg_color_hex"
    private const val KEY_HAS_SAVED = "has_saved_theme_snapshot"

    fun save(context: Context?, settings: AdminSettingsEntity) {
        if (context == null) return
        try {
            val themeId = settings.activeThemeId.trim()
            if (themeId.isBlank()) return
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ACTIVE_THEME_ID, themeId)
                .putString(KEY_CUSTOM_PRIMARY, settings.customPrimaryHex.trim())
                .putString(KEY_CUSTOM_SECONDARY, settings.customSecondaryHex.trim())
                .putString(KEY_CUSTOM_BACKGROUND, settings.customBackgroundHex.trim())
                .putString(KEY_CUSTOM_SURFACE, settings.customSurfaceHex.trim())
                .putString(KEY_FOOTER_BG, settings.footerBgColorHex.trim())
                .putBoolean(KEY_HAS_SAVED, true)
                .apply()
        } catch (e: Exception) {
            SafeLog.warnHandled("ThemeStartupCache", e)
        }
    }

    fun readThemeId(context: Context?): String? {
        if (context == null) return null
        return try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_ACTIVE_THEME_ID, null)
                ?.trim()
                ?.takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            SafeLog.warnHandled("ThemeStartupCache", e)
            null
        }
    }

    fun applyCachedTheme(context: Context?, base: AdminSettingsEntity): AdminSettingsEntity {
        if (context == null) return base
        return try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val cachedThemeId = prefs.getString(KEY_ACTIVE_THEME_ID, null)?.trim()
            if (cachedThemeId.isNullOrBlank()) return base

            if (!prefs.getBoolean(KEY_HAS_SAVED, false)) {
                return base.copy(activeThemeId = cachedThemeId)
            }

            base.copy(
                activeThemeId = cachedThemeId,
                customPrimaryHex = prefs.getString(KEY_CUSTOM_PRIMARY, base.customPrimaryHex).orEmpty()
                    .ifBlank { base.customPrimaryHex },
                customSecondaryHex = prefs.getString(KEY_CUSTOM_SECONDARY, base.customSecondaryHex).orEmpty()
                    .ifBlank { base.customSecondaryHex },
                customBackgroundHex = prefs.getString(KEY_CUSTOM_BACKGROUND, base.customBackgroundHex).orEmpty()
                    .ifBlank { base.customBackgroundHex },
                customSurfaceHex = prefs.getString(KEY_CUSTOM_SURFACE, base.customSurfaceHex).orEmpty()
                    .ifBlank { base.customSurfaceHex },
                footerBgColorHex = prefs.getString(KEY_FOOTER_BG, base.footerBgColorHex).orEmpty()
            )
        } catch (e: Exception) {
            SafeLog.warnHandled("ThemeStartupCache", e)
            base
        }
    }
}
