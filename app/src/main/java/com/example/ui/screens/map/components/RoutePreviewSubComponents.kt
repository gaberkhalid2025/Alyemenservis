package com.example.ui.screens.map.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.screens.map.state.NavPhase
import com.example.ui.screens.map.utils.OfflineTileInterceptor
import com.example.ui.screens.map.utils.RouteShareHelper
import com.example.ui.theme.MapUi
import com.example.utils.NavRouteResult
import com.example.utils.OfflineSavedRouteStore
import kotlinx.coroutines.launch

@Composable
internal fun RoutePreviewCompactCard(
    destName: String,
    distText: String,
    etaText: String,
    currDistText: String,
    isPlayingSimulation: Boolean,
    speedLabel: String,
    scrubProgress: Float,
    coords: List<Pair<Double, Double>>,
    onToggleSimulation: () -> Unit,
    onCycleSpeed: () -> Unit,
    onExpand: () -> Unit,
    onCancel: () -> Unit,
    onScrubChange: (Float) -> Unit,
    onStartTrip: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surface.copy(alpha = 0.96f),
        border = BorderStroke(1.2.dp, scheme.primary.copy(alpha = 0.7f)),
        shadowElevation = 14.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("route_preview_card")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onToggleSimulation,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("preview_sim_play_btn")
                ) {
                    Icon(
                        imageVector = if (isPlayingSimulation) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlayingSimulation) "إيقاف المعاينة" else "تشغيل المعاينة",
                        tint = scheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPlayingSimulation) "تتبع المسار • $currDistText / $distText" else "$distText • $etaText",
                        color = scheme.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = destName,
                        color = scheme.onSurfaceVariant,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    onClick = onCycleSpeed,
                    shape = RoundedCornerShape(8.dp),
                    color = scheme.surfaceVariant,
                    border = BorderStroke(1.dp, scheme.primary),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("preview_sim_speed_btn")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                        Text(speedLabel, color = scheme.primary, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
                IconButton(
                    onClick = onExpand,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("preview_collapse_btn")
                ) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "توسيع الخيارات", tint = scheme.onSurface, modifier = Modifier.size(22.dp))
                }
                IconButton(onClick = onCancel, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق المعاينة", tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }

            Slider(
                value = scrubProgress,
                onValueChange = { frac ->
                    if (coords.isNotEmpty()) {
                        onScrubChange(frac)
                    } else {
                        onScrubChange(frac)
                    }
                },
                colors = SliderDefaults.colors(
                    thumbColor = scheme.primary,
                    activeTrackColor = scheme.primary,
                    inactiveTrackColor = scheme.surfaceVariant
                ),
                modifier = Modifier.heightIn(min = 32.dp)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = { onStartTrip(false) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = scheme.surfaceVariant.copy(alpha = 0.6f),
                        contentColor = scheme.primary
                    ),
                    border = BorderStroke(1.dp, scheme.primary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("route_preview_start_2d_btn")
                ) {
                    Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ابدأ عادي", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1)
                }
                Button(
                    onClick = { onStartTrip(true) },
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("route_preview_start_btn")
                ) {
                    Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ابدأ 3D", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
internal fun RoutePreviewToolbarRow(
    landmarks: List<RouteLandmarkItem>,
    destName: String,
    route: NavRouteResult,
    onFocusLandmark: (Double, Double, String) -> Unit,
    onScrubPreviewCursor: (Pair<Double, Double>?) -> Unit,
    onSaveStatusMessage: (String?) -> Unit,
    onOpenShareSheet: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var showLandmarksMenu by remember { mutableStateOf(false) }
    var isSavingOffline by remember { mutableStateOf(false) }

    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        if (landmarks.isNotEmpty()) {
            Box {
                OutlinedButton(
                    onClick = { showLandmarksMenu = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = scheme.onSurface),
                    border = BorderStroke(1.dp, scheme.outlineVariant),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("preview_landmarks_dropdown_btn")
                ) {
                    Icon(Icons.Default.Place, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("معالم (${landmarks.size})", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(14.dp))
                }
                DropdownMenu(
                    expanded = showLandmarksMenu,
                    onDismissRequest = { showLandmarksMenu = false },
                    containerColor = scheme.surface,
                    modifier = Modifier.border(1.dp, scheme.outlineVariant, RoundedCornerShape(12.dp))
                ) {
                    landmarks.forEach { lm ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "${lm.icon} ${lm.name}",
                                    color = scheme.onSurface,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            onClick = {
                                showLandmarksMenu = false
                                onFocusLandmark(lm.lat, lm.lng, lm.name)
                                onScrubPreviewCursor(lm.lat to lm.lng)
                            }
                        )
                    }
                }
            }
        }

        OutlinedButton(
            onClick = {
                if (!isSavingOffline) {
                    isSavingOffline = true
                    scope.launch {
                        val saved = OfflineSavedRouteStore.save(
                            context = context,
                            title = destName,
                            routeResult = route,
                            hasOfflineTiles = true
                        )
                        val tileCount = runCatching {
                            OfflineTileInterceptor.prefetchCorridorTiles(
                                context = context,
                                coords = route.coordinates,
                                baseMode = "SATELLITE"
                            )
                        }.getOrDefault(0)
                        isSavingOffline = false
                        onSaveStatusMessage(
                            if (saved != null) {
                                "✓ تم حفظ المسار أوفلاين ($tileCount بلاطة)"
                            } else {
                                "تعذر حفظ المسار أوفلاين"
                            }
                        )
                    }
                }
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = scheme.secondary),
            border = BorderStroke(1.dp, scheme.secondary),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("save_offline_btn")
        ) {
            if (isSavingOffline) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), color = scheme.secondary, strokeWidth = 2.dp)
            } else {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("حفظ أوفلاين", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }

        OutlinedButton(
            onClick = onOpenShareSheet,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = scheme.primary),
            border = BorderStroke(1.dp, scheme.primary),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("share_route_btn")
        ) {
            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text("مشاركة", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
internal fun RouteShareSheetDialog(
    phase: NavPhase.Preview,
    destName: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val route = phase.activeRoute
    val shareText = remember(route, phase.travelMode, destName) {
        RouteShareHelper.buildRouteShareText(route, phase.travelMode, destName)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("مشاركة خط السير مع الأصدقاء", fontWeight = FontWeight.Bold, fontSize = 15.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("اختر التطبيق لمشاركة تفاصيل الوجهة والمسار والخريطة:", fontSize = 12.sp, color = scheme.onSurfaceVariant)
                Surface(
                    onClick = {
                        onDismiss()
                        RouteShareHelper.shareToWhatsApp(context, shareText)
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = scheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp)) {
                        Text("💬", fontSize = 18.sp)
                        Spacer(Modifier.width(10.dp))
                        Text("واتساب (WhatsApp)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = scheme.onSurface)
                    }
                }
                Surface(
                    onClick = {
                        onDismiss()
                        RouteShareHelper.shareToTelegram(context, shareText)
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = scheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp)) {
                        Text("✈️", fontSize = 18.sp)
                        Spacer(Modifier.width(10.dp))
                        Text("تليجرام (Telegram)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = scheme.onSurface)
                    }
                }
                Surface(
                    onClick = {
                        onDismiss()
                        RouteShareHelper.shareGeneral(context, shareText, "مشاركة خط السير")
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = scheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp)) {
                        Text("📤", fontSize = 18.sp)
                        Spacer(Modifier.width(10.dp))
                        Text("مشاركة عبر تطبيقات أخرى...", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = scheme.onSurface)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("إلغاء", color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
            }
        },
        containerColor = scheme.surface,
        textContentColor = scheme.onSurface,
        titleContentColor = scheme.onSurface,
        shape = RoundedCornerShape(20.dp)
    )
}
