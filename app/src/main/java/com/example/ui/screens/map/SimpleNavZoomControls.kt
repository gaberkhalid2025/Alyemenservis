package com.example.ui.screens.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LtrText

/**
 * 🔍 أزرار التحكم الجانبية الأنيقة أثناء الملاحة (تكبير/تصغير، 3D/2D، قمر صناعي/خريطة شوارع، إعادة التمركز)
 */
@Composable
fun NavZoomAndRecenterCluster(
    followUser: Boolean,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onRecenter: () -> Unit,
    canUse3D: Boolean = false,
    use3DNav: Boolean = true,
    onToggle3D: (() -> Unit)? = null,
    isSatellite: Boolean = false,
    onToggleSatellite: (() -> Unit)? = null,
    isLightTheme: Boolean = false,
    modifier: Modifier = Modifier
) {
    val iconTint = if (isLightTheme) Color(0xFF1E293B) else Color(0xFF7DD3FC)
    val accentTint = if (isLightTheme) Color(0xFF1A73E8) else Color(0xFF00E5FF)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (onToggleSatellite != null) {
            NavSleekCircleIconButton(
                onClick = onToggleSatellite,
                active = isSatellite,
                isLightTheme = isLightTheme,
                testTag = "nav_toggle_sat_tactical_btn"
            ) {
                Icon(
                    imageVector = if (isSatellite) Icons.Default.Map else Icons.Default.SatelliteAlt,
                    contentDescription = if (isSatellite) "خريطة الملاحة الواضحة" else "طبقة الأقمار الصناعية",
                    tint = if (isSatellite) accentTint else iconTint,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        if (canUse3D && onToggle3D != null) {
            NavSleekCircleIconButton(
                onClick = onToggle3D,
                active = use3DNav,
                isLightTheme = isLightTheme,
                testTag = "nav_toggle_2d_3d_btn"
            ) {
                LtrText(
                    text = if (use3DNav) "3D" else "2D",
                    color = if (use3DNav) accentTint else (if (isLightTheme) Color(0xFF334155) else Color(0xFFE2E8F0)),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        NavSleekCircleIconButton(
            onClick = onZoomIn,
            active = false,
            isLightTheme = isLightTheme,
            testTag = "nav_zoom_in_btn"
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "تكبير الخريطة",
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }

        NavSleekCircleIconButton(
            onClick = onZoomOut,
            active = false,
            isLightTheme = isLightTheme,
            testTag = "nav_zoom_out_btn"
        ) {
            Icon(
                imageVector = Icons.Default.Remove,
                contentDescription = "تصغير الخريطة",
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }

        if (!followUser) {
            NavSleekCircleIconButton(
                onClick = onRecenter,
                active = true,
                isLightTheme = isLightTheme,
                testTag = "nav_recenter_pill"
            ) {
                Icon(
                    imageVector = Icons.Default.MyLocation,
                    contentDescription = "إعادة التمركز",
                    tint = accentTint,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun NavSleekCircleIconButton(
    onClick: () -> Unit,
    active: Boolean,
    isLightTheme: Boolean,
    testTag: String,
    content: @Composable () -> Unit
) {
    val bg = if (isLightTheme) {
        if (active) Color(0xFAFFFFFF) else Color(0xF2FFFFFF)
    } else {
        if (active) Color(0xEA0C243D) else Color(0xDB0B1526)
    }
    val borderColor = if (isLightTheme) {
        if (active) Color(0xFF1A73E8) else Color(0x381E293B)
    } else {
        if (active) Color(0xFF00E5FF) else Color(0x6638BDF8)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Surface(
            shape = CircleShape,
            color = bg,
            border = BorderStroke(
                width = if (active) 1.4.dp else 1.dp,
                color = borderColor
            ),
            shadowElevation = 6.dp,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                content()
            }
        }
    }
}
