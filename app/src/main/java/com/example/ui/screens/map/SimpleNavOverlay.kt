package com.example.ui.screens.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.screens.map.utils.MapDistanceCalculator
import com.example.ui.theme.LtrText
import com.example.utils.ManeuverType

private fun simplifyNavInstruction(raw: String, maneuver: ManeuverType): String {
    val clean = raw.trim()
    if (clean.length <= 24) return clean
    return when (maneuver) {
        ManeuverType.LEFT -> "اتجه يساراً"
        ManeuverType.RIGHT -> "اتجه يميناً"
        ManeuverType.SLIGHT_LEFT -> "انحرف يساراً"
        ManeuverType.SLIGHT_RIGHT -> "انحرف يميناً"
        ManeuverType.SHARP_LEFT -> "انعطاف حاد يسار"
        ManeuverType.SHARP_RIGHT -> "انعطاف حاد يمين"
        ManeuverType.UTURN -> "استدر للخلف"
        ManeuverType.ROUNDABOUT -> "ادخل الجولة"
        ManeuverType.DESTINATION -> "اقتربت من الوجهة"
        ManeuverType.START -> "ابدأ السير"
        ManeuverType.HIGHWAY_ENTER -> "ادخل الطريق"
        ManeuverType.HIGHWAY_EXIT -> "اخرج من المخرج"
        ManeuverType.MERGE -> "اندمج بالمسار"
        ManeuverType.STRAIGHT -> "استمر للأمام"
    }
}

/**
 * 🧭 بطاقة المناورة العلوية بنمط بسيط مدمج (-65% ارتفاع) مع دعم طي/توسيع
 */
@Composable
fun SimpleNavTopCard(
    maneuver: ManeuverType,
    distanceMeters: Double,
    instruction: String,
    statusText: String?,
    onExpandSteps: () -> Unit,
    isCollapsed: Boolean = false,
    onToggleCollapse: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val (num, unit) = splitDistance(distanceMeters)

    if (isCollapsed) {
        // نمط مطوي فائق النحافة (~36dp) لتوسيع شاشة الملاحة بالكامل
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xF00F172A),
            border = BorderStroke(1.2.dp, Color(0xFF00E5FF)),
            modifier = modifier
                .wrapContentWidth()
                .clickable { onToggleCollapse() }
                .testTag("simple_nav_top_collapsed_pill")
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
                        .background(Color(0xFF0284C7)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = maneuverVector(maneuver),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
                LtrText(
                    text = "$num $unit",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = simplifyNavInstruction(instruction, maneuver),
                    color = Color(0xFFE2E8F0),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 140.dp)
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "توسيع",
                    tint = Color(0xFF00E5FF),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        return
    }

    // نمط مدمج منخفض الارتفاع بنسبة 65% (~56dp)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xF00F172A),
        border = BorderStroke(1.2.dp, Color(0xFF00E5FF)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (!statusText.isNullOrBlank()) {
                Text(
                    text = statusText,
                    color = Color(0xFFF59E0B),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0284C7))
                        .border(1.2.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = maneuverVector(maneuver),
                        contentDescription = instruction,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LtrText(
                            text = num,
                            color = Color.White,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = unit,
                            color = Color(0xFF94A3B8),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 3.dp)
                        )
                    }
                    Text(
                        text = simplifyNavInstruction(instruction, maneuver),
                        color = Color(0xFFE2E8F0),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // زر تصغير/طي الشاشة العلوية لتوسيع الخريطة
                IconButton(
                    onClick = onToggleCollapse,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("simple_nav_top_toggle_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = "تصغير",
                        tint = Color(0xFF00E5FF),
                        modifier = Modifier.size(24.dp)
                    )
                }

                IconButton(
                    onClick = onExpandSteps,
                    modifier = Modifier.size(48.dp).testTag("simple_nav_steps_btn")
                ) {
                    Icon(Icons.Default.MoreVert, contentDescription = "خطوات المسار", tint = Color(0xFFCBD5E1))
                }
            }
        }
    }
}

/**
 * 🧭 الشريط السفلي للملاحة بنمط بسيط مدمج (-50% ارتفاع) مع دعم طي/توسيع
 */
@Composable
fun SimpleNavBottomBar(
    durationSeconds: Double,
    remainingMeters: Double,
    speedKmh: Int,
    voiceEnabled: Boolean,
    onToggleVoice: () -> Unit,
    onEnd: () -> Unit,
    onMore: () -> Unit,
    isCollapsed: Boolean = false,
    onToggleCollapse: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (isCollapsed) {
        // شريط مطوي مصغر في الأسفل (~36dp) مع تفاصيل سريعة
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xF00F172A),
            border = BorderStroke(1.2.dp, Color(0xFF334155)),
            modifier = modifier
                .wrapContentWidth()
                .clickable { onToggleCollapse() }
                .testTag("simple_nav_bottom_collapsed_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowUp,
                    contentDescription = "توسيع اللوحة السفلية",
                    tint = Color(0xFF00E5FF),
                    modifier = Modifier.size(20.dp)
                )
                LtrText(
                    text = MapDistanceCalculator.formatDuration(durationSeconds),
                    color = Color(0xFF10B981),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text("•", color = Color(0xFF64748B), fontSize = 13.sp)
                LtrText(
                    text = MapDistanceCalculator.formatDistance(remainingMeters),
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF1E293B))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    LtrText(
                        text = "$speedKmh كم/س",
                        color = Color(0xFF00E5FF),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFDC2626),
                    modifier = Modifier
                        .clickable { onEnd() }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("simple_nav_end_btn")
                ) {
                    Text(
                        text = "إنهاء",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        return
    }

    // نمط مدمج منخفض الارتفاع بنسبة 50% (~66dp) في صف واحد أنيق ومتكامل
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xF00F172A),
        border = BorderStroke(1.2.dp, Color(0xFF334155)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // مؤشرات المسافة والوقت مكدسة بأناقة
            Column(
                modifier = Modifier.padding(end = 6.dp),
                verticalArrangement = Arrangement.Center
            ) {
                LtrText(
                    text = MapDistanceCalculator.formatDuration(durationSeconds),
                    color = Color(0xFF10B981),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                LtrText(
                    text = MapDistanceCalculator.formatDistance(remainingMeters),
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // سرعة + زر طي/تصغير
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF1E293B))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    LtrText(
                        text = "$speedKmh كم/س",
                        color = Color(0xFF00E5FF),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(
                    onClick = onToggleCollapse,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("simple_nav_bottom_toggle_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "تصغير اللوحة",
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // أزرار التحكم: صوت، خيارات، إنهاء
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledIconButton(
                    onClick = onToggleVoice,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (voiceEnabled) Color(0xFF1E293B) else Color(0xFF7F1D1D)
                    ),
                    modifier = Modifier.size(48.dp).testTag("simple_nav_mute_btn")
                ) {
                    Icon(
                        imageVector = if (voiceEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                        contentDescription = if (voiceEnabled) "كتم الصوت" else "تفعيل الصوت",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                FilledIconButton(
                    onClick = onMore,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFF1E293B)),
                    modifier = Modifier.size(48.dp).testTag("simple_nav_more_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "خيارات",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Button(
                    onClick = onEnd,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("simple_nav_end_btn")
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("إنهاء", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
