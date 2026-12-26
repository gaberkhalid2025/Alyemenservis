package com.example.ui.screens.map

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.utils.TrackingShareManager
import com.example.utils.TrackingSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TrackingViewerScreen(token: String, onClose: () -> Unit) {
    val db = remember { FirebaseFirestore.getInstance() }
    val scope = rememberCoroutineScope()
    var snap by remember { mutableStateOf<TrackingSnapshot?>(null) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var cooldown by remember { mutableIntStateOf(0) }
    var mapMode by remember { mutableStateOf(MapMode.SATELLITE) }

    BackHandler { onClose() }

    fun load() {
        scope.launch {
            loading = true
            val s = TrackingShareManager.fetch(db, token)
            snap = s
            failed = s == null
            loading = false
            cooldown = 15
            while (cooldown > 0) {
                delay(1000L)
                cooldown--
            }
        }
    }
    LaunchedEffect(token) { load() }

    Box(Modifier.fillMaxSize().background(com.example.ui.theme.MapUi.Bg)) {
        val s = snap
        MapLibreMapView(
            userCoords = Pair(0.0, 0.0),
            nearbyProviders = emptyList(),
            nearbyStores = emptyList(),
            nearbyProperties = emptyList(),
            dynamicOffsets = emptyMap(),
            currentMapMode = mapMode,
            hybridLabels = true,
            selectedCity = "الكل",
            selectedEntity = null,
            onProviderSelected = {},
            onStoreSelected = {},
            onPropertySelected = {},
            onDeselect = {},
            waypointMarkers = if (s != null) listOf(Triple(s.label.ifBlank { "الموقع" }, s.lat, s.lng)) else emptyList(),
            focusPoint = s?.let { Triple(it.label.ifBlank { "الموقع" }, it.lat, it.lng) },
            modifier = Modifier.fillMaxSize()
        )
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = { mapMode = if (mapMode == MapMode.SATELLITE) MapMode.OSM else MapMode.SATELLITE },
                shape = RoundedCornerShape(14.dp),
                color = com.example.ui.theme.MapUi.Surface,
                border = BorderStroke(1.dp, com.example.ui.theme.MapUi.Border),
                modifier = Modifier.heightIn(min = 48.dp).testTag("tracking_viewer_layer_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Layers, contentDescription = "تبديل نوع الخريطة", tint = com.example.ui.theme.MapUi.Accent, modifier = Modifier.size(18.dp))
                    Text(if (mapMode == MapMode.SATELLITE) "شوارع" else "أقمار", color = com.example.ui.theme.MapUi.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Surface(
                onClick = onClose,
                shape = RoundedCornerShape(14.dp),
                color = com.example.ui.theme.MapUi.Surface,
                border = BorderStroke(1.dp, com.example.ui.theme.MapUi.Border),
                modifier = Modifier.size(48.dp).testTag("tracking_viewer_top_close")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = com.example.ui.theme.MapUi.TextPrimary)
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            color = com.example.ui.theme.MapUi.SurfaceSolid.copy(alpha = 0.97f),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    loading && s == null -> LinearProgressIndicator(Modifier.fillMaxWidth(), color = com.example.ui.theme.MapUi.Accent)
                    failed -> Text("الرمز غير صالح أو انتهت المشاركة.", color = com.example.ui.theme.MapUi.Warn, fontSize = 14.sp)
                    s != null -> {
                        val ageMin = ((System.currentTimeMillis() - s.updatedAt) / 60_000L).coerceAtLeast(0)
                        Text(
                            s.label.ifBlank { "الموقع المشترك" } + " • منذ $ageMin دقيقة",
                            color = com.example.ui.theme.MapUi.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            com.example.utils.OfflineYemenGazetteer.formatCoordinates(s.lat, s.lng),
                            color = com.example.ui.theme.MapUi.Accent,
                            fontSize = 12.sp
                        )
                        if (ageMin >= 5) Text("الموقع قديم؛ اضغط «تحديث» أو اتصل بالمرسل.", color = com.example.ui.theme.MapUi.Warn, fontSize = 12.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { load() },
                        enabled = !loading && cooldown == 0,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("tracking_viewer_refresh")
                    ) {
                        Text(if (cooldown > 0) "تحديث ($cooldown)" else "تحديث")
                    }
                    OutlinedButton(
                        onClick = onClose,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("tracking_viewer_close")
                    ) { Text("إغلاق") }
                }
                Text("هذه المشاركة مؤقتة وتنتهي تلقائياً.", color = com.example.ui.theme.MapUi.TextSecondary, fontSize = 11.sp)
            }
        }
    }
}
