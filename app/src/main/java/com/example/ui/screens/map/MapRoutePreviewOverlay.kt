package com.example.ui.screens.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.screens.map.state.NavPhase
import com.example.ui.screens.map.utils.MapDistanceCalculator
import com.example.ui.theme.MapUi

@Composable
internal fun BoxScope.MapRoutePreviewOverlay(
    phase: NavPhase,
    onSelectAlternative: (Int) -> Unit,
    onStartTrip: (NavPhase.Preview) -> Unit,
    onCancel: () -> Unit,
    onRetry: (NavPhase.Failed) -> Unit,
    onUseApproximate: (NavPhase.Failed) -> Unit,
    onOpenDownloadPack: () -> Unit
) {
    when (phase) {
        is NavPhase.Computing -> {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MapUi.SurfaceSolid,
                border = BorderStroke(1.2.dp, MapUi.RoyalTop.copy(alpha = 0.6f)),
                shadowElevation = 14.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(14.dp)
                    .fillMaxWidth()
                    .testTag("route_computing_card")
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = MapUi.RoyalTop,
                        strokeWidth = 3.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "جارٍ رسم المسار إلى ${phase.waypoints.lastOrNull()?.name ?: "الوجهة"}…",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "نبحث عن أسرع طريق مرصود على الشوارع",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.5.sp
                        )
                    }
                    IconButton(onClick = onCancel, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "إلغاء", tint = Color(0xFF94A3B8))
                    }
                }
            }
        }

        is NavPhase.Preview -> {
            val route = phase.activeRoute
            val distText = MapDistanceCalculator.formatDistance(route.totalDistanceMeters)
            val mins = (route.totalDurationSeconds / 60.0).toInt().coerceAtLeast(1)
            val etaText = if (mins >= 60) "${mins / 60} س ${mins % 60} د" else "$mins دقيقة"
            val destName = phase.waypoints.lastOrNull()?.name ?: "الوجهة المحددة"

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MapUi.SurfaceSolid,
                border = BorderStroke(1.2.dp, Color(0xFF2563EB).copy(alpha = 0.7f)),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(14.dp)
                    .fillMaxWidth()
                    .testTag("route_preview_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "معاينة المسار • $destName",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$distText • $etaText · ${route.engineSource}",
                                color = Color(0xFF38BDF8),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        IconButton(onClick = onCancel, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق المعاينة", tint = Color(0xFF94A3B8))
                        }
                    }

                    if (phase.alternatives.size > 1) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            phase.alternatives.forEachIndexed { idx, alt ->
                                val selected = idx == phase.selectedAltIndex
                                val altDist = MapDistanceCalculator.formatDistance(alt.route.totalDistanceMeters)
                                val altMins = (alt.route.totalDurationSeconds / 60.0).toInt().coerceAtLeast(1)
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectAlternative(idx) },
                                    label = {
                                        Text(
                                            "${alt.label} ($altDist · ${altMins}د)",
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onStartTrip(phase) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("route_preview_start_btn")
                        ) {
                            Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("ابدأ الرحلة (3D)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        OutlinedButton(
                            onClick = onCancel,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.heightIn(min = 50.dp)
                        ) {
                            Text("إلغاء", color = Color(0xFFCBD5E1))
                        }
                    }
                }
            }
        }

        is NavPhase.Failed -> {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MapUi.SurfaceSolid,
                border = BorderStroke(1.2.dp, Color(0xFFF59E0B).copy(alpha = 0.7f)),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(14.dp)
                    .fillMaxWidth()
                    .testTag("route_failed_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFF59E0B))
                        Text(
                            text = "تعذر حساب المسار",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onCancel, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = Color(0xFF94A3B8))
                        }
                    }
                    Text(
                        text = phase.reasonAr,
                        color = Color(0xFFCBD5E1),
                        fontSize = 12.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onRetry(phase) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("إعادة المحاولة", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        if (phase.canDownloadOfflinePack) {
                            OutlinedButton(
                                onClick = onOpenDownloadPack,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFFF59E0B))
                                Spacer(Modifier.width(4.dp))
                                Text("تنزيل الخريطة", fontSize = 11.5.sp, color = Color(0xFFF59E0B))
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onUseApproximate(phase) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("مسار تقريبي", fontSize = 12.sp, color = Color(0xFF94A3B8))
                            }
                        }
                    }
                    if (phase.canDownloadOfflinePack) {
                        TextButton(
                            onClick = { onUseApproximate(phase) },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text("الانتقال مؤقتاً بخط مستقيم تقريبي", color = Color(0xFF94A3B8), fontSize = 11.5.sp)
                        }
                    }
                }
            }
        }

        else -> {}
    }
}
