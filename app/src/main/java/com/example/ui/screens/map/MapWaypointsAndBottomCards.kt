@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.example.ui.screens.map

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PropertyEntity
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.ui.MainViewModel
import com.example.ui.screens.map.components.MapBottomSheet
import com.example.ui.screens.map.utils.MapDistanceCalculator
import com.example.ui.theme.MapUi
import com.example.utils.NavWaypoint
import com.example.utils.OfflineYemenGazetteer
import com.example.utils.RealValhallaNavigator
import com.example.utils.SosDispatcher
import com.example.utils.VisualThemePalette
import com.example.utils.WaypointOptimizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun BoxScope.MapWaypointsAndBottomCards(
    context: Context,
    coroutineScope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    viewModel: MainViewModel,
    state: MapScreenState,
    themeColors: VisualThemePalette,
    hasRealLocation: Boolean,
    safeUserLat: Double,
    safeUserLng: Double,
    isTilesDownloaded: Boolean,
    searchedPlace: RealValhallaNavigator.SearchAddressResult?,
    onDismissSearchedPlace: () -> Unit,
    pinnedPoint: Pair<Double, Double>?,
    onDismissPinnedPoint: () -> Unit,
    onAddLandmarkForPin: (Pair<Double, Double>) -> Unit,
    onOpenLandmarkForPin: (Pair<Double, Double>) -> Unit,
    onOpenProviderDetails: (ProviderEntity) -> Unit,
    onOpenStoreDetails: (StoreEntity) -> Unit,
    onOpenPropertyDetails: (PropertyEntity) -> Unit,
    onRequestBooking: (Any) -> Unit,
    onStartRoutePreview: ((NavWaypoint) -> Unit)? = null,
    onViewOnMapOnly: ((Double, Double, String) -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    // 📍 8.5. Multi-Stop Waypoints Management Bar
    if (state.selectedWaypoints.isNotEmpty()) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = scheme.surface.copy(alpha = 0.94f),
            border = BorderStroke(1.2.dp, scheme.primary.copy(alpha = 0.6f)),
            shadowElevation = 10.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (state.selectedEntity != null) 250.dp else 90.dp)
                .fillMaxWidth(0.92f)
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "محطات التوقف المحددة (${state.selectedWaypoints.size})",
                        color = scheme.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (state.selectedWaypoints.size >= 3 && hasRealLocation) {
                            TextButton(onClick = {
                                val origin = safeUserLat to safeUserLng
                                val before = WaypointOptimizer.pathLength(origin, state.selectedWaypoints.toList())
                                val opt = WaypointOptimizer.optimize(origin, state.selectedWaypoints.toList())
                                val after = WaypointOptimizer.pathLength(origin, opt)
                                if (after + 1.0 < before) {
                                    state.selectedWaypoints.clear()
                                    state.selectedWaypoints.addAll(opt)
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("تم الترتيب: توفير ≈ ${MapDistanceCalculator.formatDistance(before - after)} (بالخط المستقيم)")
                                    }
                                } else {
                                    coroutineScope.launch { snackbarHostState.showSnackbar("ترتيبك الحالي هو الأقرب") }
                                }
                            }) {
                                Text("ترتيب أذكى", color = scheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        TextButton(onClick = { state.clearWaypoints() }) {
                            Text("مسح الكل", color = scheme.error, fontSize = 11.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 4.dp)
                ) {
                    items(
                        items = state.selectedWaypoints,
                        key = { "${it.name}_${it.latitude}_${it.longitude}" }
                    ) { wp ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = scheme.surfaceVariant,
                            border = BorderStroke(1.dp, scheme.outlineVariant)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(wp.name, color = scheme.onSurface, fontSize = 11.sp, maxLines = 1)
                                Spacer(Modifier.width(4.dp))
                                IconButton(
                                    onClick = { state.removeWaypoint(wp) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "حذف المحطة", tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 📋 9. Bottom Sheet for clicked place
    state.selectedEntity?.let { entity ->
        MapBottomSheet(
            entity = entity,
            userLat = if (hasRealLocation) safeUserLat else 0.0,
            userLng = if (hasRealLocation) safeUserLng else 0.0,
            onDismiss = { state.selectedEntity = null },
            onAddStop = { target ->
                state.addWaypoint(target)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("📍 تمت إضافة المحطة للمسار")
                }
            },
            onRequestBooking = { target ->
                state.selectedEntity = null
                if (com.example.utils.AuthSessionHelper.isGuest(viewModel.currentUserId.value, requireFirebaseUser = true)) {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("🔒 يرجى تسجيل الدخول أو إنشاء حساب أولاً لإتمام الحجز")
                    }
                    return@MapBottomSheet
                }
                when (target) {
                    is ProviderEntity -> state.bookingProviderTarget = target
                    is StoreEntity -> onRequestBooking(target)
                    is PropertyEntity -> onRequestBooking(target)
                    else -> onRequestBooking(target)
                }
            },
            onOpenDetails = { ent ->
                state.selectedEntity = null
                when (ent) {
                    is ProviderEntity -> onOpenProviderDetails(ent)
                    is StoreEntity -> onOpenStoreDetails(ent)
                    is PropertyEntity -> onOpenPropertyDetails(ent)
                }
            },
            themeColors = themeColors,
            onStartNavigation = { target ->
                val targetWp = when (target) {
                    is NavWaypoint -> target
                    is ProviderEntity -> NavWaypoint(name = target.name, latitude = target.latitude, longitude = target.longitude)
                    is StoreEntity -> NavWaypoint(name = target.name, latitude = target.latitude, longitude = target.longitude)
                    is PropertyEntity -> NavWaypoint(name = target.title, latitude = target.latitude, longitude = target.longitude)
                    else -> null
                }
                when {
                    !hasRealLocation -> {
                        viewModel.startLocationUpdates()
                        coroutineScope.launch { snackbarHostState.showSnackbar("فعّل GPS وانتظر تحديد موقعك") }
                    }
                    onStartRoutePreview != null && targetWp != null && com.example.utils.LandmarkAddress.isValid(targetWp.latitude, targetWp.longitude) -> {
                        state.selectedEntity = null
                        onStartRoutePreview(targetWp)
                    }
                    !state.startNavigation(target) -> {
                        coroutineScope.launch { snackbarHostState.showSnackbar("موقع هذا المكان غير محدد بدقة، لا يمكن الملاحة إليه") }
                    }
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        )
    }

    // 📍 بطاقة المكان المختار من البحث
    searchedPlace?.let { place ->
        val dist = MapDistanceCalculator.calculateDistanceMeters(safeUserLat, safeUserLng, place.latitude, place.longitude)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = scheme.surface.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, scheme.outlineVariant),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(12.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(place.shortName, color = scheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(place.displayName, color = scheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = onDismissSearchedPlace, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = scheme.onSurfaceVariant)
                    }
                }
                Text(
                    text = if (isTilesDownloaded)
                        "المسافة المباشرة: ${MapDistanceCalculator.formatDistance(dist)} • توجيه أوفلاين جاهز ✓"
                    else
                        "المسافة المباشرة: ${MapDistanceCalculator.formatDistance(dist)} (تقريبي)",
                    color = scheme.primary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Button(
                    onClick = {
                        val wp = NavWaypoint(name = place.shortName, latitude = place.latitude, longitude = place.longitude)
                        if (!hasRealLocation) {
                            viewModel.startLocationUpdates()
                            coroutineScope.launch { snackbarHostState.showSnackbar("فعّل GPS وانتظر تحديد موقعك") }
                        } else if (onStartRoutePreview != null) {
                            onDismissSearchedPlace()
                            onStartRoutePreview(wp)
                        } else if (state.startNavigation(wp)) {
                            onDismissSearchedPlace()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("بدء الملاحة", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (onViewOnMapOnly != null) {
                        OutlinedButton(
                            onClick = {
                                onViewOnMapOnly(place.latitude, place.longitude, place.shortName)
                                onDismissSearchedPlace()
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("👁️ على الخريطة", fontSize = 12.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            state.addWaypoint(NavWaypoint(name = place.shortName, latitude = place.latitude, longitude = place.longitude))
                            coroutineScope.launch { snackbarHostState.showSnackbar("تمت إضافة المحطة للمسار") }
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("+ محطة", fontSize = 12.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    // 📌 بطاقة النقطة المحددة يدوياً
    pinnedPoint?.let { (pLat, pLng) ->
        if (state.selectedEntity == null && searchedPlace == null) {
            val dist = MapDistanceCalculator.calculateDistanceMeters(safeUserLat, safeUserLng, pLat, pLng)
            var refSummary by remember(pLat, pLng) { mutableStateOf("") }
            LaunchedEffect(pLat, pLng) {
                refSummary = withContext(Dispatchers.IO) {
                    OfflineYemenGazetteer.nearestReferenceSummary(context, pLat, pLng)
                }
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = scheme.surface.copy(alpha = 0.97f),
                border = BorderStroke(1.2.dp, scheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(12.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text("📌 نقطة محددة يدوياً", color = scheme.onSurface, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "\u200E${OfflineYemenGazetteer.formatCoordinates(pLat, pLng)}\u200E",
                                color = scheme.secondary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onDismissPinnedPoint,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق النقطة", tint = scheme.onSurfaceVariant)
                        }
                    }
                    if (refSummary.isNotBlank()) {
                        Text("أقرب مرجع: $refSummary", color = scheme.primary, fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (hasRealLocation) {
                        Text(
                            "المسافة من موقعك: ${MapDistanceCalculator.formatDistance(dist)}",
                            color = scheme.onSurfaceVariant,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                val wp = NavWaypoint(name = "نقطة محددة", latitude = pLat, longitude = pLng)
                                if (!hasRealLocation) {
                                    viewModel.startLocationUpdates()
                                    coroutineScope.launch { snackbarHostState.showSnackbar("فعّل GPS أو حدد موقعك يدوياً من «اعتمد كموقعي» للبدء") }
                                } else if (onStartRoutePreview != null) {
                                    onDismissPinnedPoint()
                                    onStartRoutePreview(wp)
                                } else if (state.startNavigation(wp)) {
                                    onDismissPinnedPoint()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1.2f).heightIn(min = 48.dp)
                        ) {
                            Text("🧭 ابدأ الملاحة", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                state.addWaypoint(NavWaypoint(name = "نقطة (${OfflineYemenGazetteer.formatCoordinates(pLat, pLng)})", latitude = pLat, longitude = pLng))
                                coroutineScope.launch { snackbarHostState.showSnackbar("📍 تمت إضافة النقطة كمحطة") }
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(0.9f).heightIn(min = 48.dp)
                        ) {
                            Text("➕ كمحطة", fontSize = 12.sp, color = scheme.onSurface, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AssistChip(
                            onClick = {
                                viewModel.setManualUserLocation(pLat, pLng)
                                onDismissPinnedPoint()
                                coroutineScope.launch { snackbarHostState.showSnackbar("✓ تم اعتماد هذه النقطة كموقعك اليدوي للانطلاق والتوصيل") }
                            },
                            label = { Text("📍 اعتمد كموقعي", fontSize = 11.sp, color = scheme.secondary, maxLines = 1, softWrap = false) }
                        )
                        AssistChip(
                            onClick = { onAddLandmarkForPin(pLat to pLng) },
                            label = { Text("➕ احفظ كمعلم", fontSize = 11.sp, color = scheme.tertiary, maxLines = 1, softWrap = false) }
                        )
                        AssistChip(
                            onClick = {
                                onOpenLandmarkForPin(pLat to pLng)
                                onDismissPinnedPoint()
                            },
                            label = { Text("🏠 عنوان بالمعلم", fontSize = 11.sp, color = scheme.primary, maxLines = 1, softWrap = false) }
                        )
                        AssistChip(
                            onClick = {
                                val shareText = "موقعي المحدد:\n$refSummary\n${OfflineYemenGazetteer.formatCoordinates(pLat, pLng)}\n${SosDispatcher.mapLink(pLat, pLng)}"
                                SosDispatcher.safeStart(context, SosDispatcher.shareIntent(shareText))
                            },
                            label = { Text("📤 مشاركة", fontSize = 11.sp, color = scheme.onSurface, maxLines = 1, softWrap = false) }
                        )
                    }
                }
            }
        }
    }
}
