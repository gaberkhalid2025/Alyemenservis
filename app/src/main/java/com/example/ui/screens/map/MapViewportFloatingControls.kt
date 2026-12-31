package com.example.ui.screens.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.GlassIconButton
import com.example.ui.theme.MapUi
import com.example.utils.LandmarkAddress
import com.example.utils.OfflineYemenGazetteer

@Composable
internal fun BoxScope.MapViewportFloatingControls(
    state: MapScreenState,
    safeUserLat: Double,
    safeUserLng: Double,
    isPinPickMode: Boolean,
    centerCoords: Pair<Double, Double>?,
    areTilesFailing: Boolean,
    onTilesStatus: (Boolean) -> Unit,
    gpsWeak: Boolean,
    accuracyForBanner: Float,
    sosPending: Boolean,
    savedAddresses: List<LandmarkAddress>,
    onMapPicked: (Double, Double) -> Unit,
    onCancelPinPick: () -> Unit,
    onOpenLandmarkAddress: () -> Unit,
    onOpenSavedAddresses: () -> Unit,
    hideBottomOrb: Boolean = false
) {
    // 🌐 زر كرية زجاجية أنيقة لنمط الخريطة (قياسي / قمر صناعي / تضاريس / أوفلاين) مع قائمة منسدلة
    val scheme = MaterialTheme.colorScheme
    var showMapTypeDropdown by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .statusBarsPadding()
            .padding(top = 74.dp, end = 14.dp)
    ) {
        GlassIconButton(
            icon = when (state.currentMapMode) {
                MapMode.SATELLITE, MapMode.SATELLITE_CLARITY -> Icons.Default.SatelliteAlt
                MapMode.TOPO -> Icons.Default.Terrain
                else -> Icons.Default.Public
            },
            description = "نمط الخريطة",
            onClick = { showMapTypeDropdown = true },
            active = true,
            tint = scheme.tertiary,
            size = 48.dp,
            modifier = Modifier.testTag("map_type_dropdown_btn")
        )

        DropdownMenu(
            expanded = showMapTypeDropdown,
            onDismissRequest = { showMapTypeDropdown = false },
            containerColor = scheme.surface,
            modifier = Modifier
                .border(1.dp, scheme.outline.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                .widthIn(min = 210.dp)
        ) {
            val isSat = state.currentMapMode == MapMode.SATELLITE &&
                state.mapLayer != MapLayer.VALHALLA_OFFLINE
            DropdownMenuItem(
                text = {
                    Text(
                        "🛰️ قمر صناعي (أقمار حقيقية)",
                        fontWeight = if (isSat) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSat) scheme.tertiary else scheme.onSurface
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.SatelliteAlt, contentDescription = null, tint = if (isSat) scheme.tertiary else scheme.onSurfaceVariant)
                },
                trailingIcon = if (isSat) {
                    { Icon(Icons.Default.Check, contentDescription = null, tint = scheme.tertiary, modifier = Modifier.size(16.dp)) }
                } else null,
                onClick = {
                    state.currentMapMode = MapMode.SATELLITE
                    state.mapLayer = MapLayer.STANDARD
                    showMapTypeDropdown = false
                }
            )

            val isClarity = state.currentMapMode == MapMode.SATELLITE_CLARITY &&
                state.mapLayer != MapLayer.VALHALLA_OFFLINE
            DropdownMenuItem(
                text = {
                    Text(
                        "💎 قمر فائق الوضوح (Clarity)",
                        fontWeight = if (isClarity) FontWeight.Bold else FontWeight.Normal,
                        color = if (isClarity) scheme.tertiary else scheme.onSurface
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.SatelliteAlt, contentDescription = null, tint = if (isClarity) scheme.tertiary else scheme.onSurfaceVariant)
                },
                trailingIcon = if (isClarity) {
                    { Icon(Icons.Default.Check, contentDescription = null, tint = scheme.tertiary, modifier = Modifier.size(16.dp)) }
                } else null,
                onClick = {
                    state.currentMapMode = MapMode.SATELLITE_CLARITY
                    state.mapLayer = MapLayer.STANDARD
                    showMapTypeDropdown = false
                }
            )

            val isVela = (state.currentMapMode == MapMode.VELA || state.currentMapMode == MapMode.VELA_3D) &&
                state.mapLayer != MapLayer.VALHALLA_OFFLINE
            DropdownMenuItem(
                text = {
                    Text(
                        "✨ خريطة شوارع (Esri VELA)",
                        fontWeight = if (isVela) FontWeight.Bold else FontWeight.Normal,
                        color = if (isVela) scheme.tertiary else scheme.onSurface
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.Map, contentDescription = null, tint = if (isVela) scheme.tertiary else scheme.onSurfaceVariant)
                },
                trailingIcon = if (isVela) {
                    { Icon(Icons.Default.Check, contentDescription = null, tint = scheme.tertiary, modifier = Modifier.size(16.dp)) }
                } else null,
                onClick = {
                    state.currentMapMode = MapMode.VELA
                    state.mapLayer = MapLayer.STANDARD
                    showMapTypeDropdown = false
                }
            )

            val isStandard = state.currentMapMode == MapMode.OSM &&
                state.mapLayer != MapLayer.VALHALLA_OFFLINE
            DropdownMenuItem(
                text = {
                    Text(
                        "🌐 خريطة OSM القياسية",
                        fontWeight = if (isStandard) FontWeight.Bold else FontWeight.Normal,
                        color = if (isStandard) scheme.tertiary else scheme.onSurface
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.Layers, contentDescription = null, tint = if (isStandard) scheme.tertiary else scheme.onSurfaceVariant)
                },
                trailingIcon = if (isStandard) {
                    { Icon(Icons.Default.Check, contentDescription = null, tint = scheme.tertiary, modifier = Modifier.size(16.dp)) }
                } else null,
                onClick = {
                    state.currentMapMode = MapMode.OSM
                    state.mapLayer = MapLayer.STANDARD
                    showMapTypeDropdown = false
                }
            )

            val isHot = state.currentMapMode == MapMode.HOT &&
                state.mapLayer != MapLayer.VALHALLA_OFFLINE
            DropdownMenuItem(
                text = {
                    Text(
                        "🗺️ شوارع HOT الميدانية",
                        fontWeight = if (isHot) FontWeight.Bold else FontWeight.Normal,
                        color = if (isHot) scheme.tertiary else scheme.onSurface
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.Public, contentDescription = null, tint = if (isHot) scheme.tertiary else scheme.onSurfaceVariant)
                },
                trailingIcon = if (isHot) {
                    { Icon(Icons.Default.Check, contentDescription = null, tint = scheme.tertiary, modifier = Modifier.size(16.dp)) }
                } else null,
                onClick = {
                    state.currentMapMode = MapMode.HOT
                    state.mapLayer = MapLayer.STANDARD
                    showMapTypeDropdown = false
                }
            )

            val isTopo = state.currentMapMode == MapMode.TOPO &&
                state.mapLayer != MapLayer.VALHALLA_OFFLINE
            DropdownMenuItem(
                text = {
                    Text(
                        "⛰️ خريطة تضاريس (Topo)",
                        fontWeight = if (isTopo) FontWeight.Bold else FontWeight.Normal,
                        color = if (isTopo) scheme.tertiary else scheme.onSurface
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.Terrain, contentDescription = null, tint = if (isTopo) scheme.tertiary else scheme.onSurfaceVariant)
                },
                trailingIcon = if (isTopo) {
                    { Icon(Icons.Default.Check, contentDescription = null, tint = scheme.tertiary, modifier = Modifier.size(16.dp)) }
                } else null,
                onClick = {
                    state.currentMapMode = MapMode.TOPO
                    state.mapLayer = MapLayer.STANDARD
                    showMapTypeDropdown = false
                }
            )

            val isOffline = state.mapLayer == MapLayer.VALHALLA_OFFLINE
            DropdownMenuItem(
                text = {
                    Text(
                        "وضع أوفلاين بدون إنترنت",
                        fontWeight = if (isOffline) FontWeight.Bold else FontWeight.Normal,
                        color = if (isOffline) scheme.tertiary else scheme.onSurface
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.CloudOff, contentDescription = null, tint = if (isOffline) scheme.tertiary else scheme.onSurfaceVariant)
                },
                trailingIcon = if (isOffline) {
                    { Icon(Icons.Default.Check, contentDescription = null, tint = scheme.tertiary, modifier = Modifier.size(16.dp)) }
                } else null,
                onClick = {
                    state.mapLayer = if (isOffline) MapLayer.STANDARD else MapLayer.VALHALLA_OFFLINE
                    showMapTypeDropdown = false
                }
            )

            HorizontalDivider(color = scheme.outline.copy(alpha = 0.25f))

            DropdownMenuItem(
                text = {
                    Text(
                        if (state.showLabelsOnMap) "إخفاء أسماء الشوارع" else "إظهار أسماء الشوارع",
                        color = scheme.onSurface
                    )
                },
                leadingIcon = {
                    Icon(
                        if (state.showLabelsOnMap) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = null,
                        tint = scheme.tertiary
                    )
                },
                onClick = {
                    state.showLabelsOnMap = !state.showLabelsOnMap
                    showMapTypeDropdown = false
                }
            )

            DropdownMenuItem(
                text = {
                    Text("تصفية معالم الخريطة", color = scheme.onSurface)
                },
                leadingIcon = {
                    Icon(Icons.Default.Place, contentDescription = null, tint = scheme.tertiary)
                },
                onClick = {
                    state.showLandmarkFilterSheet = true
                    showMapTypeDropdown = false
                }
            )
        }
    }

    // لافتة فزعة معلّقة فقط — حالات GPS والبلاطات موحّدة في MapContextBanner منعاً للتداخل
    if (sosPending) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 122.dp, start = 24.dp, end = 76.dp)
        ) {
            Surface(
                color = Color(0xFF7F1D1D),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFFEF4444)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "🚨 نداء الفزعة محفوظ وقيد الإرسال تلقائياً…",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }

    // 🎯 وضع تحديد نقطة بدبوس المنتصف أو النقر
    if (isPinPickMode) {
        Box(
            modifier = Modifier.align(Alignment.Center),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = "مؤشر تحديد النقطة",
                tint = Color(0xFFEF4444),
                modifier = Modifier.size(42.dp).offset(y = (-16).dp)
            )
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(scheme.tertiary)
            )
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = scheme.surface.copy(alpha = 0.96f),
            border = BorderStroke(1.2.dp, scheme.tertiary),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 90.dp)
                .fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val active = centerCoords ?: (safeUserLat to safeUserLng)
                Text("📌 تحديد نقطة يدوياً على الخريطة", color = scheme.tertiary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(
                    "حرّك الخريطة لوضع المؤشر على المكان المطلوب أو اضغط مباشرة فوقه (${OfflineYemenGazetteer.formatCoordinates(active.first, active.second)})",
                    color = scheme.onSurfaceVariant,
                    fontSize = 11.5.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onMapPicked(active.first, active.second) },
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("تثبيت هذه النقطة ✓", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onCancelPinPick,
                        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("إلغاء", color = scheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    // 🏠 زر كرية زجاجية «عنواني بالمعلم» (في الجانب المقابل لشريط الأدوات لتجنب التداخل)
    if (!hideBottomOrb) {
        GlassIconButton(
            icon = Icons.Default.HomeWork,
            description = "عنواني بالمعلم",
            onClick = {
                if (savedAddresses.isEmpty()) onOpenLandmarkAddress()
                else onOpenSavedAddresses()
            },
            tint = scheme.tertiary,
            size = 48.dp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 16.dp, bottom = 84.dp)
                .testTag("map_landmark_address_orb_btn")
        )
    }
}
