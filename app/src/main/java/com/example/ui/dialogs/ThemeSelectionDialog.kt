package com.example.ui.dialogs

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.APP_THEMES_28_LIST
import com.example.ui.theme.Theme3DIconBadge
import com.example.utils.VisualThemePalette

/**
 * 🎨 حوار مظهر التطبيق والثيمات 3D
 * يتيح للمستخدم الاختيار من بين 28 ثيماً فاخراً بأيقونات 3D حقيقية مجسمة
 */
@Composable
fun ThemeSelectionDialog(
    currentThemeId: String,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit,
    onSelectTheme: (String) -> Unit
) {
    val context = LocalContext.current
    val normalizedCurrentId = currentThemeId.trim().ifEmpty { "OLIVE_GOLD_LUXURY" }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.65f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 520.dp)
                    .fillMaxHeight(0.88f)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(enabled = false) {}
                    .testTag("theme_selection_dialog"),
                shape = RoundedCornerShape(24.dp),
                color = themeColors.background,
                border = BorderStroke(1.2.dp, themeColors.border),
                shadowElevation = 16.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    // Header Bar with Close (X), Title, Subtitle, and 3D Palette Badge
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Close 'X' Button on Start (Left)
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("theme_dialog_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "إغلاق",
                                tint = themeColors.textPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        // Title and Subtitle in Center
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "مظهر التطبيق والثيمات 3D",
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = themeColors.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "اختر من بين ${APP_THEMES_28_LIST.size} ثيماً فاخراً (داكنة وفاتحة) بأيقونات 3D",
                                fontSize = 11.sp,
                                color = themeColors.textSecondary,
                                textAlign = TextAlign.Center
                            )
                        }

                        // 3D Palette Badge on End (Right)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .shadow(elevation = 6.dp, shape = RoundedCornerShape(12.dp))
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(listOf(themeColors.secondary, themeColors.surface))
                                )
                                .border(1.dp, themeColors.border, RoundedCornerShape(12.dp))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Palette,
                                contentDescription = "ثيمات 3D",
                                tint = themeColors.accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    HorizontalDivider(
                        color = themeColors.border.copy(alpha = 0.5f),
                        thickness = 1.dp,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )

                    // 28 Themes List
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(APP_THEMES_28_LIST, key = { it.id }) { themeItem ->
                            val isActive = normalizedCurrentId.equals(themeItem.id, ignoreCase = true) ||
                                (normalizedCurrentId.equals("YEMEN_EMERALD", ignoreCase = true) && themeItem.id == "EMERALD_YEMEN")

                            Card(
                                onClick = {
                                    // Save preference locally and trigger selection
                                    try {
                                        val prefs = context.getSharedPreferences("app_theme_prefs", Context.MODE_PRIVATE)
                                        prefs.edit().putString("active_theme_id", themeItem.id).apply()
                                    } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("ThemeSelectionDialog", ignoredErr) }
                                    onSelectTheme(themeItem.id)
                                },
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isActive) themeColors.secondary else themeColors.surface
                                ),
                                border = if (isActive) {
                                    BorderStroke(1.6.dp, themeColors.accent)
                                } else {
                                    BorderStroke(0.9.dp, themeColors.border.copy(alpha = 0.45f))
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("theme_item_${themeItem.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Left side: Active Pill "نشط ✓" OR Radio Circle
                                    if (isActive) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(themeColors.accent)
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = "نشط ✓",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = themeColors.scheme.onTertiary
                                            )
                                        }
                                    } else {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(Color.Transparent)
                                                .border(2.dp, themeItem.radioColor, CircleShape)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(themeItem.radioColor.copy(alpha = 0.3f))
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(14.dp))

                                    // Center: Theme Name and Mode Description
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = themeItem.nameAr,
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = themeColors.textPrimary
                                        )
                                        Text(
                                            text = themeItem.modeDesc,
                                            fontSize = 12.sp,
                                            color = themeColors.textSecondary
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))

                                    // Right side: 3D Glossy Icon Badge
                                    Theme3DIconBadge(
                                        gradientColors = themeItem.badgeGradient,
                                        iconSymbol = themeItem.iconSymbol
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
