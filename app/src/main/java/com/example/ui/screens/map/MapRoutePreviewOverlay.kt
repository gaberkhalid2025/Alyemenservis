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
    onSelectTravelMode: (com.example.utils.NavTravelMode) -> Unit = {},
    onSelectAlternative: (Int) -> Unit,
    onScrubPreviewCursor: (Pair<Double, Double>?) -> Unit = {},
    onFocusLandmark: (Double, Double, String) -> Unit = { _, _, _ -> },
    onStartTrip: (NavPhase.Preview, Boolean) -> Unit,
    onCancel: () -> Unit,
    onRetry: (NavPhase.Failed) -> Unit,
    onUseApproximate: (NavPhase.Failed) -> Unit,
    onOpenDownloadPack: () -> Unit,
    tapPointInfo: com.example.utils.PointInfo? = null,
    onDismissTapPoint: () -> Unit = {}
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
                            text = "نبحث عن أفضل طريق مرصود (${phase.travelMode.labelAr})",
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
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(14.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tapPointInfo?.let { info ->
                    NavigationTapPointCard(
                        info = info,
                        onDismiss = onDismissTapPoint,
                        hintText = "انقر على أي نقطة في المسار لمعرفة الشارع والمسافة"
                    )
                }
                com.example.ui.screens.map.components.RoutePreviewExplorerCard(
                    phase = phase,
                    onSelectTravelMode = onSelectTravelMode,
                    onSelectAlternative = onSelectAlternative,
                    onScrubPreviewCursor = onScrubPreviewCursor,
                    onFocusLandmark = onFocusLandmark,
                    onStartTrip = { use3D -> onStartTrip(phase, use3D) },
                    onCancel = onCancel
                )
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
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("إعادة المحاولة", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                        if (phase.canDownloadOfflinePack) {
                            OutlinedButton(
                                onClick = onOpenDownloadPack,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFFF59E0B))
                                Spacer(Modifier.width(4.dp))
                                Text("تنزيل الخريطة", fontSize = 11.5.sp, color = Color(0xFFF59E0B), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onUseApproximate(phase) },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("مسار تقريبي", fontSize = 12.sp, color = Color(0xFF94A3B8), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (phase.canDownloadOfflinePack) {
                        TextButton(
                            onClick = { onUseApproximate(phase) },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text("الانتقال مؤقتاً بخط مستقيم تقريبي", color = Color(0xFF94A3B8), fontSize = 11.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        else -> {}
    }
}
