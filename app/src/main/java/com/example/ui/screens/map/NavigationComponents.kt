package com.example.ui.screens.map

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.utils.ManeuverType

import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp

// [نظام خرائط وملاحة عالمي - ملكنا]
@Composable
fun NavTopCard(
    maneuver: ManeuverType,
    distanceMeters: Double,
    instruction: String,
    thenText: String?,
    statusText: String?,
    statusColor: Color = MapUi.Warn,
    speedKmh: Int = 0,
    onExpand: () -> Unit,
    isCollapsed: Boolean = false,
    onToggleCollapse: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val (num, unit) = splitDistance(distanceMeters)
    val haptic = LocalHapticFeedback.current
    var lastHapticKey by remember { mutableStateOf("") }
    LaunchedEffect(maneuver, instruction, distanceMeters <= 30.0) {
        val key = "${maneuver.name}_${instruction.take(18)}"
        if (distanceMeters in 1.0..30.0 && lastHapticKey != key) {
            lastHapticKey = key
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    if (isCollapsed) {
        // نمط مطوي مدمج علوي (~36dp) لتوسيع خريطة الملاحة 3D
        GlassPanel(
            modifier = modifier
                .wrapContentWidth()
                .clickable { onToggleCollapse() }
                .testTag("nav_top_collapsed_pill"),
            shape = RoundedCornerShape(20.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MapUi.RoyalMid),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = maneuverVector(maneuver),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
                LtrText(num, MapUi.TextPrimary, 15.sp, fontWeight = FontWeight.ExtraBold)
                Text(unit, color = MapUi.TextMuted, fontSize = 12.sp)
                Text(
                    text = instruction,
                    color = MapUi.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 140.dp)
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "توسيع",
                    tint = MapUi.Accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        return
    }

    // نمط مدمج منخفض الارتفاع بنسبة 65% (~56dp)
    GlassPanel(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            statusText?.let { StatusPill(it, statusColor) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val maneuverShape = RoundedCornerShape(10.dp)
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(maneuverShape)
                        .background(MapUi.RoyalMid)
                        .border(1.dp, Color.White.copy(alpha = 0.5f), maneuverShape),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = maneuver,
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(initialScale = 0.88f, animationSpec = tween(180))) togetherWith
                                fadeOut(tween(140))
                        },
                        label = "nav_maneuver_icon"
                    ) { m ->
                        Icon(
                            imageVector = maneuverVector(m),
                            contentDescription = instruction,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        LtrText(num, MapUi.TextPrimary, 26.sp, fontWeight = FontWeight.ExtraBold)
                        Text(unit, color = MapUi.TextMuted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 3.dp))
                    }
                    AnimatedContent(
                        targetState = instruction,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                        label = "nav_instruction_text"
                    ) { text ->
                        Text(
                            text = text,
                            color = MapUi.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                // زر طي/تصغير اللوحة العلوية
                IconButton(
                    onClick = onToggleCollapse,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("nav_top_toggle_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = "تصغير",
                        tint = MapUi.Accent,
                        modifier = Modifier.size(24.dp)
                    )
                }

                IconButton(
                    onClick = onExpand,
                    modifier = Modifier.size(48.dp).testTag("nav_expand_steps_btn")
                ) {
                    Icon(Icons.Default.ExpandMore, contentDescription = "تفاصيل الخطوات", tint = MapUi.TextSecondary)
                }
            }
            if (thenText != null && speedKmh <= 15) {
                HorizontalDivider(color = MapUi.Border)
                Text("ثم: $thenText", color = MapUi.TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun Metric(value: String, label: String, valueColor: Color, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        LtrText(value, valueColor, 17.sp, fontWeight = FontWeight.Bold)
        Text(label, color = MapUi.TextMuted, fontSize = 10.5.sp)
    }
}

@Composable
fun NavBottomPanel(
    arrivalClock: String,
    durationText: String,
    distanceText: String,
    destinationName: String,
    progress: Float,
    isApproximate: Boolean,
    onEnd: () -> Unit,
    onMore: () -> Unit,
    isCollapsed: Boolean = false,
    onToggleCollapse: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (isCollapsed) {
        // نمط مطوي مصغر في الأسفل (~36dp)
        GlassPanel(
            modifier = modifier
                .wrapContentWidth()
                .clickable { onToggleCollapse() }
                .testTag("nav_bottom_collapsed_pill"),
            shape = RoundedCornerShape(20.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowUp,
                    contentDescription = "توسيع",
                    tint = MapUi.Accent,
                    modifier = Modifier.size(20.dp)
                )
                LtrText(durationText, MapUi.Ok, 15.sp, fontWeight = FontWeight.ExtraBold)
                Text("•", color = MapUi.TextMuted, fontSize = 12.sp)
                LtrText(distanceText, MapUi.TextPrimary, 14.sp, fontWeight = FontWeight.Bold)
                RedGemButton(
                    text = "إنهاء",
                    icon = Icons.Default.Close,
                    onClick = onEnd,
                    modifier = Modifier.testTag("nav_end_btn")
                )
            }
        }
        return
    }

    // نمط مدمج منخفض الارتفاع بنسبة 50% (~68dp)
    GlassPanel(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = MapUi.RadiusL, topEnd = MapUi.RadiusL, bottomStart = MapUi.RadiusM, bottomEnd = MapUi.RadiusM)
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // شريط التقدم النحيف
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MapUi.Border)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp))
                        .background(Brush.horizontalGradient(listOf(MapUi.RoyalMid, MapUi.Accent)))
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Metric(durationText, "المدة", MapUi.Ok)
                    Metric(distanceText, "المسافة", MapUi.TextPrimary)
                    Metric(arrivalClock, "الوصول", MapUi.TextPrimary)
                }

                // زر طي + مزيد + إنهاء
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onToggleCollapse,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("nav_bottom_toggle_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "تصغير",
                            tint = MapUi.TextSecondary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    IconButton(
                        onClick = onMore,
                        modifier = Modifier.size(48.dp).testTag("nav_more_menu_btn")
                    ) {
                        Icon(Icons.Default.MoreHoriz, contentDescription = "المزيد", tint = MapUi.TextSecondary)
                    }
                    RedGemButton(
                        text = "إنهاء",
                        icon = Icons.Default.Close,
                        onClick = onEnd,
                        modifier = Modifier.testTag("nav_end_btn")
                    )
                }
            }
        }
    }
}
