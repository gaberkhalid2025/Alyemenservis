@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.ui.screens.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.screens.map.components.PrimaryLayersBottomSheet
import com.example.ui.screens.map.components.UnifiedLayersSheet
import com.example.ui.theme.MapUi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun MapLayersAndServicesSheetsHost(
    coroutineScope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    state: MapScreenState,
    showServicesSheet: Boolean,
    onDismissServicesSheet: () -> Unit,
    companionFilter: String?,
    onSelectCompanionFilter: (String?) -> Unit,
    isTilesDownloaded: Boolean,
    valhallaSizeMb: Int,
    onClearTilesFailing: () -> Unit,
    onOpenDownloadDialog: () -> Unit,
    is3DAvailable: Boolean,
    onPrepare3DToggle: (Boolean) -> Unit,
    showMoreLayersSheet: Boolean,
    onDismissMoreLayersSheet: () -> Unit,
    showZones: Boolean,
    onSetShowZones: (Boolean) -> Unit,
    onCoverageCleared: () -> Unit,
    adminRole: String,
    isRegisteredUser: Boolean,
    isProvider: Boolean,
    enableLiveTrafficByAdmin: Boolean
) {
    if (state.showLayerDialog) {
        PrimaryLayersBottomSheet(
            mapLayer = state.mapLayer,
            onToggleMapLayer = { layer ->
                state.mapLayer = layer
                if (layer == MapLayer.VALHALLA_OFFLINE) {
                    state.clearOpaqueSatelliteOverlays()
                    state.currentMapMode = MapMode.OSM
                }
            },
            isValhallaDownloaded = isTilesDownloaded,
            valhallaSizeMb = valhallaSizeMb,
            onOpenValhallaDownload = onOpenDownloadDialog,
            currentMapMode = state.currentMapMode,
            onSelectMapMode = { mode ->
                state.clearOpaqueSatelliteOverlays()
                state.currentMapMode = mode
                onClearTilesFailing()
            },
            is3DAvailable = is3DAvailable,
            is3DTerrainEnabled = state.is3DTerrainEnabled,
            onToggle3DTerrain = { enabled ->
                onPrepare3DToggle(enabled)
                state.is3DTerrainEnabled = enabled
            },
            includeTacticalMode = true,
            onDismiss = { state.showLayerDialog = false }
        )
    }

    if (showMoreLayersSheet) {
        UnifiedLayersSheet(
            mapLayer = state.mapLayer,
            onToggleMapLayer = { layer ->
                state.mapLayer = layer
                if (layer == MapLayer.VALHALLA_OFFLINE) state.clearOpaqueSatelliteOverlays()
            },
            isValhallaDownloaded = isTilesDownloaded,
            valhallaSizeMb = valhallaSizeMb,
            onOpenValhallaDownload = onOpenDownloadDialog,
            currentMapMode = state.currentMapMode,
            onSelectMapMode = { mode ->
                state.clearOpaqueSatelliteOverlays()
                state.currentMapMode = mode
                onClearTilesFailing()
            },
            is3DAvailable = is3DAvailable,
            is3DTerrainEnabled = state.is3DTerrainEnabled,
            onToggle3DTerrain = { enabled ->
                onPrepare3DToggle(enabled)
                state.is3DTerrainEnabled = enabled
            },
            gibsEnabled = state.gibsEnabled,
            gibsProduct = state.gibsProduct,
            onToggleGibs = { enabled ->
                if (enabled) state.activateOverlayOnly("gibs") else state.gibsEnabled = false
            },
            onSelectGibsProduct = { state.gibsProduct = it },
            realTimeSatEnabled = state.realTimeSatEnabled,
            realTimeSatFeed = state.realTimeSatFeed,
            onToggleRealTimeSat = { enabled ->
                if (enabled) state.activateOverlayOnly("rtsat") else state.realTimeSatEnabled = false
            },
            onSelectRealTimeSatFeed = { state.realTimeSatFeed = it },
            eoxEnabled = state.eoxEnabled,
            onToggleEox = { enabled ->
                if (enabled) state.activateOverlayOnly("eox") else state.eoxEnabled = false
            },
            nightMode = state.nightMode,
            onToggleNight = { state.nightMode = it },
            quakesEnabled = state.quakesEnabled,
            onToggleQuakes = { state.quakesEnabled = it },
            rainEnabled = state.rainEnabled,
            onToggleRain = { state.rainEnabled = it },
            reliabilityEnabled = state.reliabilityEnabled,
            onToggleReliability = { state.reliabilityEnabled = it },
            peakEnabled = state.peakEnabled,
            onTogglePeak = { state.peakEnabled = it },
            coverageEnabled = state.coverageEnabled,
            onToggleCoverage = { state.coverageEnabled = it },
            hazardEnabled = showZones || state.hazardEnabled,
            onToggleHazard = { enabled ->
                onSetShowZones(enabled)
                state.hazardEnabled = enabled
            },
            eumetEnabled = state.eumetEnabled,
            onToggleEumet = { enabled ->
                if (enabled) state.activateOverlayOnly("eumet") else state.eumetEnabled = false
            },
            eumetLayerName = state.eumetLayerName,
            onSelectEumetLayer = { state.eumetLayerName = it },
            onCoverageCleared = onCoverageCleared,
            initialTab = 1,
            adminRole = adminRole,
            isRegisteredUser = isRegisteredUser,
            isProvider = isProvider,
            liveTrafficEnabled = state.liveTrafficEnabled,
            onToggleLiveTraffic = { state.liveTrafficEnabled = it },
            enableLiveTrafficByAdmin = enableLiveTrafficByAdmin,
            onDismiss = onDismissMoreLayersSheet
        )
    }

    if (showServicesSheet) {
        val quickFilters = listOf(
            "بنشر" to "🔧 بنشر وإطارات",
            "كهرباء" to "⚡ كهرباء سيارات",
            "ميكانيك" to "🛠️ ميكانيك وورش",
            "سطحة" to "🚚 سطحة وإنقاذ",
            "صيدلية" to "💊 صيدلية ومركز طبي",
            "مطعم" to "🍽️ مطعم وتموينات"
        )
        ModalBottomSheet(
            onDismissRequest = onDismissServicesSheet,
            containerColor = MapUi.SurfaceSolid,
            contentColor = Color.White,
            modifier = Modifier.testTag("map_road_services_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("خدمات الطريق القريبة", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    if (companionFilter != null) {
                        TextButton(onClick = {
                            onSelectCompanionFilter(null)
                            onDismissServicesSheet()
                            coroutineScope.launch { snackbarHostState.showSnackbar("تم إلغاء فلتر خدمات الطريق") }
                        }) {
                            Text("عرض الكل", color = Color(0xFFEF4444), fontSize = 12.sp)
                        }
                    }
                }
                quickFilters.forEach { (key, label) ->
                    val selected = companionFilter == key
                    Surface(
                        onClick = {
                            val next = if (selected) null else key
                            onSelectCompanionFilter(next)
                            onDismissServicesSheet()
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(
                                    if (next != null) "تمت تصفية الخريطة على: $label" else "تم عرض جميع الخدمات"
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) Color(0xFF0EA5E9).copy(alpha = 0.2f) else Color(0xFF1E293B),
                        border = BorderStroke(1.dp, if (selected) Color(0xFF38BDF8) else Color(0xFF334155)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            if (selected) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
