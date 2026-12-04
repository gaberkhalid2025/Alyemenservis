package com.example.ui.screens.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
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

@Composable
fun SimpleNavTopCard(
    maneuver: ManeuverType,
    distanceMeters: Double,
    instruction: String,
    statusText: String?,
    onExpandSteps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (num, unit) = splitDistance(distanceMeters)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0F172A),
        border = BorderStroke(1.5.dp, Color(0xFF00E5FF)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!statusText.isNullOrBlank()) {
                Text(
                    text = statusText,
                    color = Color(0xFFF59E0B),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0284C7))
                        .border(2.dp, Color.White, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = maneuverVector(maneuver),
                        contentDescription = instruction,
                        tint = Color.White,
                        modifier = Modifier.size(56.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LtrText(
                            text = num,
                            color = Color.White,
                            fontSize = 52.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = unit,
                            color = Color(0xFF94A3B8),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                    }
                    Text(
                        text = simplifyNavInstruction(instruction, maneuver),
                        color = Color(0xFFE2E8F0),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onExpandSteps,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.MoreVert, contentDescription = "خطوات المسار", tint = Color(0xFFCBD5E1))
                }
            }
        }
    }
}

@Composable
fun SimpleNavBottomBar(
    durationSeconds: Double,
    remainingMeters: Double,
    speedKmh: Int,
    voiceEnabled: Boolean,
    onToggleVoice: () -> Unit,
    onEnd: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF0F172A),
        border = BorderStroke(1.2.dp, Color(0xFF334155)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LtrText(
                    text = MapDistanceCalculator.formatDuration(durationSeconds),
                    color = Color(0xFF10B981),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                LtrText(
                    text = MapDistanceCalculator.formatDistance(remainingMeters),
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1E293B))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    LtrText(
                        text = "$speedKmh كم/س",
                        color = Color(0xFF00E5FF),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledIconButton(
                    onClick = onToggleVoice,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (voiceEnabled) Color(0xFF1E293B) else Color(0xFF7F1D1D)
                    ),
                    modifier = Modifier.size(64.dp).testTag("simple_nav_mute_btn")
                ) {
                    Icon(
                        imageVector = if (voiceEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                        contentDescription = if (voiceEnabled) "كتم الصوت" else "تفعيل الصوت",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }

                FilledIconButton(
                    onClick = onMore,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFF1E293B)),
                    modifier = Modifier.size(64.dp).testTag("simple_nav_more_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "خيارات",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Button(
                    onClick = onEnd,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp)
                        .testTag("simple_nav_end_btn")
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("إنهاء", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}
