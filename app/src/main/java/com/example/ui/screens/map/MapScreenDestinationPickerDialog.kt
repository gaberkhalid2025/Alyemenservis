package com.example.ui.screens.map

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.utils.*
import kotlinx.coroutines.delay

@Composable
internal fun MapDestinationPickerDialog(
    context: Context,
    state: MapScreenState,
    providers: List<ProviderEntity>,
    stores: List<StoreEntity>,
    savedAddresses: List<LandmarkAddress>,
    hasRealLocation: Boolean,
    safeUserLat: Double,
    safeUserLng: Double,
    onEnablePinPickMode: () -> Unit,
    onOpenCoordinateDialog: () -> Unit,
    onDismiss: () -> Unit,
    onStartRoutePreview: ((NavWaypoint) -> Unit)? = null
) {
    var pickerQuery by remember { mutableStateOf("") }
    var pickerResults by remember { mutableStateOf<List<RealValhallaNavigator.SearchAddressResult>>(emptyList()) }
    var pickerBusy by remember { mutableStateOf(false) }
    var savedOfflineRoutes by remember {
        mutableStateOf(OfflineSavedRouteStore.getAll(context))
    }
    val filteredSavedRoutes = remember(savedOfflineRoutes, pickerQuery) {
        val q = pickerQuery.trim()
        if (q.length < 2) savedOfflineRoutes
        else savedOfflineRoutes.filter { it.title.contains(q, ignoreCase = true) }
    }
    val defaultSuggestions = remember(safeUserLat, safeUserLng, savedAddresses) {
        val saved = savedAddresses.map {
            RealValhallaNavigator.SearchAddressResult(
                displayName = "عنوان محفوظ • ${it.landmarkName}",
                shortName = it.label,
                latitude = it.pointLat,
                longitude = it.pointLng,
                type = "saved",
                icon = "🏠"
            )
        }
        (saved + OfflineYemenGazetteer.suggestionsNear(safeUserLat, safeUserLng, limit = 12))
            .distinctBy { "${it.shortName}_${it.latitude}" }
    }

    LaunchedEffect(pickerQuery) {
        val q = pickerQuery.trim()
        if (q.length < 2) {
            pickerResults = emptyList()
            pickerBusy = false
            return@LaunchedEffect
        }
        delay(250)
        pickerBusy = true
        PlaceSearchV2.search(
            query = q,
            userLat = if (hasRealLocation) safeUserLat else null,
            userLng = if (hasRealLocation) safeUserLng else null,
            providers = providers,
            stores = stores,
            properties = emptyList(),
            context = context
        ).collect { hits ->
            pickerResults = hits.map { it.toSearchAddressResult() }
        }
        pickerBusy = false
    }

    val visibleList = if (pickerQuery.trim().length >= 2) pickerResults else defaultSuggestions

    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = scheme.surface,
        titleContentColor = scheme.onSurface,
        title = { Text("🧭 اختر وجهتك للملاحة", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = pickerQuery,
                    onValueChange = { pickerQuery = it },
                    singleLine = true,
                    placeholder = { Text("ابحث عن شارع، جولة، فندق، معلم أو الصق إحداثيات…", fontSize = 12.sp, color = scheme.onSurfaceVariant) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = scheme.onSurface,
                        unfocusedTextColor = scheme.onSurface,
                        focusedBorderColor = scheme.primary,
                        unfocusedBorderColor = scheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onEnablePinPickMode()
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("📍 دبوس الخريطة", fontSize = 11.sp, color = scheme.primary, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenCoordinateDialog()
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("🔢 إحداثيات يدوياً", fontSize = 11.sp, color = scheme.tertiary, maxLines = 1)
                    }
                }
                if (pickerBusy) {
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = scheme.primary)
                }
                if (filteredSavedRoutes.isEmpty() && visibleList.isEmpty() && pickerQuery.trim().length >= 2 && !pickerBusy) {
                    Text(
                        text = "لم يتم العثور على «${pickerQuery.trim()}» — حدد المكان بدبوس الخريطة أو بالإحداثيات أعلاه",
                        color = scheme.tertiary,
                        fontSize = 12.sp
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                        if (filteredSavedRoutes.isNotEmpty()) {
                            item(key = "saved_offline_header") {
                                Text(
                                    text = "💾 المسارات المحفوظة للعمل أوفلاين",
                                    color = scheme.tertiary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                            items(filteredSavedRoutes, key = { "saved_${it.id}" }) { saved ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable {
                                            onDismiss()
                                            state.startSavedOfflineRoute(saved)
                                        }
                                        .padding(vertical = 6.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("💾", fontSize = 16.sp)
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = saved.title,
                                            color = scheme.onSurface,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${saved.routeResult.formattedDistance} • ${saved.routeResult.formattedDuration}",
                                            color = scheme.primary,
                                            fontSize = 11.sp,
                                            maxLines = 1
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            OfflineSavedRouteStore.delete(context, saved.id)
                                            savedOfflineRoutes = OfflineSavedRouteStore.getAll(context)
                                        },
                                        modifier = Modifier.size(48.dp).testTag("delete_saved_route_${saved.id}")
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "حذف المسار المحفوظ", tint = scheme.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.6f))
                            }
                        }
                        items(visibleList) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        val wp = NavWaypoint(
                                            name = item.shortName,
                                            latitude = item.latitude,
                                            longitude = item.longitude
                                        )
                                        onDismiss()
                                        if (onStartRoutePreview != null) {
                                            onStartRoutePreview(wp)
                                        } else {
                                            state.startNavigation(wp)
                                        }
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(item.icon, fontSize = 16.sp)
                                Column(Modifier.weight(1f)) {
                                    Text(item.shortName, color = scheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.displayName, color = scheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("إغلاق", color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
            }
        }
    )
}
