package com.example.ui.screens.map

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.PropertyEntity
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.ui.screens.map.components.OfflineInteractiveMap
import com.example.ui.screens.map.engine.MapLibreMapController
import com.example.ui.screens.map.utils.MapCustomLayerPrefs
import com.example.ui.screens.map.utils.MapFlags
import com.example.ui.screens.map.utils.MapJsonBuilder
import com.example.ui.screens.map.utils.OfflineMapManager
import com.example.ui.screens.map.utils.OfflineTileInterceptor
import com.example.utils.NavWaypoint
import org.json.JSONArray
import org.json.JSONObject

data class MapZone(
    val lat: Double,
    val lng: Double,
    val radiusM: Int,
    val colorHex: String
)

private fun isValidMapCoord(lat: Double, lng: Double): Boolean =
    !lat.isNaN() && !lng.isNaN() &&
        lat in -90.0..90.0 && lng in -180.0..180.0 &&
        (kotlin.math.abs(lat) > 0.0001 || kotlin.math.abs(lng) > 0.0001)

private fun encodeB64(text: String): String =
    Base64.encodeToString(text.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

private fun extractFocusTriple(focusPoint: Any?): Triple<String, Double, Double>? = when (focusPoint) {
    is Triple<*, *, *> -> {
        val label = focusPoint.first?.toString().orEmpty().ifBlank { "الموقع المحدد" }
        val lat = (focusPoint.second as? Number)?.toDouble()
        val lng = (focusPoint.third as? Number)?.toDouble()
        if (lat != null && lng != null && isValidMapCoord(lat, lng)) Triple(label, lat, lng) else null
    }
    is Pair<*, *> -> {
        val lat = (focusPoint.first as? Number)?.toDouble()
        val lng = (focusPoint.second as? Number)?.toDouble()
        if (lat != null && lng != null && isValidMapCoord(lat, lng)) Triple("الموقع المحدد", lat, lng) else null
    }
    else -> null
}

private fun extractPointPair(pt: Any?): Pair<Double, Double>? = when (pt) {
    is Pair<*, *> -> {
        val lat = (pt.first as? Number)?.toDouble()
        val lng = (pt.second as? Number)?.toDouble()
        if (lat != null && lng != null && isValidMapCoord(lat, lng)) lat to lng else null
    }
    is Triple<*, *, *> -> {
        val lat = (pt.second as? Number)?.toDouble()
        val lng = (pt.third as? Number)?.toDouble()
        if (lat != null && lng != null && isValidMapCoord(lat, lng)) lat to lng else null
    }
    else -> null
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MapLibreMapView(
    userCoords: Pair<Double, Double> = Pair(15.3694, 44.1910),
    hasUserLocation: Boolean = true,
    nearbyProviders: List<ProviderEntity> = emptyList(),
    nearbyStores: List<StoreEntity> = emptyList(),
    nearbyProperties: List<PropertyEntity> = emptyList(),
    selectedCity: String = "الكل",
    onMarkerSelected: (String, String) -> Unit = { _, _ -> },
    onMapClicked: () -> Unit = {},
    onMapLongPressed: (Double, Double) -> Unit = { _, _ -> },
    onMapTap: ((Double, Double) -> Unit)? = null,
    onMapCenterChanged: (Double, Double) -> Unit = { _, _ -> },
    dynamicOffsets: Map<String, Pair<Double, Double>> = emptyMap(),
    currentMapMode: MapMode = MapMode.OSM,
    selectedEntity: Any? = null,
    onProviderSelected: (ProviderEntity) -> Unit = {},
    onStoreSelected: (StoreEntity) -> Unit = {},
    onPropertySelected: (PropertyEntity) -> Unit = {},
    onDeselect: () -> Unit = {},
    waypointMarkers: List<Any> = emptyList(),
    focusPoint: Any? = null,
    pickMode: Boolean = false,
    hybridLabels: Boolean = true,
    ecoMode: Boolean = false,
    onMapPicked: (Double, Double) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier.fillMaxSize(),
    tilt: Float = 0f,
    zoomScale: Float = 1f,
    onZoomScaleChange: (Float) -> Unit = {},
    panOffset: Offset = Offset.Zero,
    onPanOffsetChange: (Offset) -> Unit = {},
    onSwitchToRadar: (() -> Unit)? = null,
    onTilesStatus: ((Boolean) -> Unit)? = null,
    osmPoisJson: String? = "[]",
    onOsmPoiSelected: ((String, String, Double, Double) -> Unit)? = null,
    nightMode: Boolean = false,
    gibsEnabled: Boolean = false,
    gibsProduct: String? = "",
    onGibsStatus: ((Boolean) -> Unit)? = null,
    zoomInTick: Int = 0,
    zoomOutTick: Int = 0,
    useZoomTicks: Boolean = false,
    zones: List<MapZone> = emptyList(),
    hazardZones: List<MapZone> = emptyList(),
    eoxEnabled: Boolean = false,
    quakesJson: String? = "[]",
    rainUrl: String? = "",
    eumetEnabled: Any = false,
    eumetLayer: String? = "",
    onOverlayStatus: ((String, Boolean, String) -> Unit)? = null,
    offlineOnly: Boolean = false,
    isValhallaDownloaded: Boolean = false,
    valhallaSizeMb: Any = 0.0,
    realTimeSatEnabled: Boolean = false,
    realTimeSatFeed: String = "",
    showLabelsOnMap: Boolean = true,
    recenterTick: Any = 0L,
    fitRouteBoundsTick: Int = 0,
    bottomInsetDp: Int = 0,
    topInsetDp: Int = 0,
    routeCoordinates: List<Pair<Double, Double>> = emptyList(),
    altRouteCoordinatesList: List<List<Pair<Double, Double>>> = emptyList(),
    routeKey: Any = "",
    followUser: Boolean = true,
    onUserPanned: (() -> Unit)? = null,
    navZoom: Any? = 15f,
    routeStreetsJson: String = "[]",
    focusRoutePoint: Any? = null,
    focusRouteTick: Any = 0L,
    navRoute: Any? = null,
    onFallbackCss3D: ((String) -> Unit)? = null,
    onUnavailable: ((String) -> Unit)? = null,
    controller: MapLibreMapController? = null,
    userAccuracyM: Float = 25f,
    fitOnRouteUpdate: Boolean = true,
    onLayerUnavailable: ((String) -> Unit)? = null,
    navBearing: Float? = null
) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val providersState by rememberUpdatedState(nearbyProviders)
    val storesState by rememberUpdatedState(nearbyStores)
    val propertiesState by rememberUpdatedState(nearbyProperties)
    val markerSelectedCb by rememberUpdatedState(onMarkerSelected)
    val providerSelectedCb by rememberUpdatedState(onProviderSelected)
    val storeSelectedCb by rememberUpdatedState(onStoreSelected)
    val propertySelectedCb by rememberUpdatedState(onPropertySelected)
    val deselectCb by rememberUpdatedState(onDeselect)
    val mapClickedCb by rememberUpdatedState(onMapClicked)
    val mapPickedCb by rememberUpdatedState(onMapPicked)
    val longPressedCb by rememberUpdatedState(onMapLongPressed)
    val mapTapCb by rememberUpdatedState(onMapTap)
    val centerChangedCb by rememberUpdatedState(onMapCenterChanged)
    val tilesStatusCb by rememberUpdatedState(onTilesStatus)
    val poiSelectedCb by rememberUpdatedState(onOsmPoiSelected)
    val userPannedCb by rememberUpdatedState(onUserPanned)
    val unavailableCb by rememberUpdatedState(onUnavailable)
    val layerUnavailableCb by rememberUpdatedState(onLayerUnavailable)
    val offlineOnlyState by rememberUpdatedState(offlineOnly)
    val tileConfigVersion by MapCustomLayerPrefs.configVersion.collectAsStateWithLifecycle()

    var webView by remember { mutableStateOf<WebView?>(null) }
    var ready by remember { mutableStateOf(false) }
    var perfStatsText by remember { mutableStateOf("") }
    var webGlUnavailable by remember { mutableStateOf(false) }
    var fallbackZoom by remember { mutableFloatStateOf(zoomScale) }
    var fallbackPan by remember { mutableStateOf(panOffset) }

    if (webGlUnavailable) {
        var fbZoomIn by remember { mutableIntStateOf(zoomInTick) }
        LaunchedEffect(zoomInTick) {
            if (zoomInTick != fbZoomIn) {
                fbZoomIn = zoomInTick
                fallbackZoom = (fallbackZoom * 1.25f).coerceIn(0.6f, 6f)
                onZoomScaleChange(fallbackZoom)
            }
        }
        var fbZoomOut by remember { mutableIntStateOf(zoomOutTick) }
        LaunchedEffect(zoomOutTick) {
            if (zoomOutTick != fbZoomOut) {
                fbZoomOut = zoomOutTick
                fallbackZoom = (fallbackZoom / 1.25f).coerceIn(0.6f, 6f)
                onZoomScaleChange(fallbackZoom)
            }
        }
        var fbRecenter by remember { mutableStateOf(recenterTick) }
        LaunchedEffect(recenterTick) {
            if (recenterTick != fbRecenter) {
                fbRecenter = recenterTick
                fallbackPan = Offset.Zero
                onPanOffsetChange(Offset.Zero)
            }
        }
        OfflineInteractiveMap(
            userCoords = userCoords,
            hasUserLocation = hasUserLocation,
            nearbyProviders = nearbyProviders,
            nearbyStores = nearbyStores,
            nearbyProperties = nearbyProperties,
            selectedCity = selectedCity,
            zoomScale = fallbackZoom,
            onZoomScaleChange = {
                fallbackZoom = it
                onZoomScaleChange(it)
            },
            panOffset = fallbackPan,
            onPanOffsetChange = {
                fallbackPan = it
                onPanOffsetChange(it)
            },
            selectedEntity = selectedEntity,
            onProviderSelected = onProviderSelected,
            onStoreSelected = onStoreSelected,
            onPropertySelected = onPropertySelected,
            onDeselect = onDeselect,
            dynamicOffsets = dynamicOffsets,
            onSwitchToRadar = onSwitchToRadar,
            modifier = modifier
        )
        return
    }

    val modeKey = when (currentMapMode) {
        MapMode.NAV_TACTICAL -> "NAV_TACTICAL"
        MapMode.CUSTOM_SERVER -> "CUSTOM_SERVER"
        MapMode.OSM -> "OSM"
        MapMode.HOT -> "HOT"
        MapMode.TOPO -> "TOPO"
        MapMode.VELA -> "VELA"
        MapMode.SATELLITE_CLARITY -> "SATELLITE_CLARITY"
        MapMode.SATELLITE -> "SATELLITE"
        else -> "OSM"
    }
    val isTacticalCanvas = modeKey == "NAV_TACTICAL"
    val useDarkCanvas = nightMode || modeKey == "SATELLITE" || modeKey == "SATELLITE_CLARITY"
    val canvasBgColor = when {
        isTacticalCanvas -> Color(0xFFF1F3F4)
        useDarkCanvas -> Color(0xFF0F172A)
        else -> Color(0xFFEAE6DF)
    }
    val canvasBgHex = when {
        isTacticalCanvas -> "#F1F3F4"
        useDarkCanvas -> "#0F172A"
        else -> "#EAE6DF"
    }

    val cityFallback = remember(selectedCity) { OfflineMapManager.getCityCoordinates(selectedCity) }
    val initFocus = remember { extractFocusTriple(focusPoint) }
    val initLat = remember {
        when {
            isValidMapCoord(userCoords.first, userCoords.second) -> userCoords.first
            initFocus != null -> initFocus.second
            else -> cityFallback.latitude
        }
    }
    val initLng = remember {
        when {
            isValidMapCoord(userCoords.first, userCoords.second) -> userCoords.second
            initFocus != null -> initFocus.third
            else -> cityFallback.longitude
        }
    }
    val initZoom = remember {
        if (isValidMapCoord(userCoords.first, userCoords.second) || initFocus != null) 15 else cityFallback.defaultZoom
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, webView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    webView?.onPause()
                    webView?.pauseTimers()
                }
                Lifecycle.Event.ON_RESUME -> {
                    webView?.onResume()
                    webView?.resumeTimers()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(modifier = modifier.background(canvasBgColor)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(android.graphics.Color.parseColor(canvasBgHex))
                    setLayerType(View.LAYER_TYPE_HARDWARE, null)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        cacheMode = WebSettings.LOAD_DEFAULT
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        allowFileAccess = false
                        allowContentAccess = false
                        @Suppress("DEPRECATION")
                        allowFileAccessFromFileURLs = false
                        @Suppress("DEPRECATION")
                        allowUniversalAccessFromFileURLs = false
                        javaScriptCanOpenWindowsAutomatically = false
                        userAgentString = "AlYemenServicesApp/1.0 (Android; MapLibreGL)"
                    }

                    addJavascriptInterface(object {
                        @JavascriptInterface
                        fun onMapReady() {
                            mainHandler.post {
                                ready = true
                                controller?.onReady()
                            }
                        }

                        @JavascriptInterface
                        fun onWebGlUnavailable(reason: String) {
                            mainHandler.post {
                                webGlUnavailable = true
                                unavailableCb?.invoke(reason)
                            }
                        }

                        @JavascriptInterface
                        fun onLayerUnavailable(mode: String) {
                            mainHandler.post {
                                layerUnavailableCb?.invoke(mode)
                            }
                        }

                        @JavascriptInterface
                        fun onMarkerClicked(id: String, type: String) {
                            mainHandler.post {
                                markerSelectedCb(id, type)
                                when (type) {
                                    "PROVIDER" -> providersState.find { it.id == id }?.let { providerSelectedCb(it) }
                                    "STORE", "RESTAURANT", "MEDICAL" -> storesState.find { it.id == id }?.let { storeSelectedCb(it) }
                                    "PROPERTY" -> propertiesState.find { it.id == id }?.let { propertySelectedCb(it) }
                                    else -> {
                                        providersState.find { it.id == id }?.let { providerSelectedCb(it) }
                                            ?: storesState.find { it.id == id }?.let { storeSelectedCb(it) }
                                            ?: propertiesState.find { it.id == id }?.let { propertySelectedCb(it) }
                                    }
                                }
                            }
                        }

                        @JavascriptInterface
                        fun onOsmPoiClicked(name: String, kind: String, lat: Double, lng: Double) {
                            mainHandler.post { poiSelectedCb?.invoke(name, kind, lat, lng) }
                        }

                        @JavascriptInterface
                        fun onMapClicked() {
                            mainHandler.post {
                                mapClickedCb()
                                deselectCb()
                            }
                        }

                        @JavascriptInterface
                        fun onMapPicked(lat: Double, lng: Double) {
                            mainHandler.post { mapPickedCb(lat, lng) }
                        }

                        @JavascriptInterface
                        fun onMapLongPressed(lat: Double, lng: Double) {
                            mainHandler.post { longPressedCb(lat, lng) }
                        }

                        @JavascriptInterface
                        fun onMapTap(lat: Double, lng: Double) {
                            mainHandler.post { mapTapCb?.invoke(lat, lng) }
                        }

                        @JavascriptInterface
                        fun onMapCenterChanged(lat: Double, lng: Double) {
                            mainHandler.post { centerChangedCb(lat, lng) }
                        }

                        @JavascriptInterface
                        fun onUserPanned() {
                            mainHandler.post { userPannedCb?.invoke() }
                        }

                        @JavascriptInterface
                        fun onTilesStatus(areFailing: Boolean) {
                            mainHandler.post { tilesStatusCb?.invoke(areFailing) }
                        }

                        @JavascriptInterface
                        fun onProviderFallback(newMode: String) {
                            mainHandler.post {
                                com.example.utils.SafeLog.debug("MapLibreMapView", "Tile provider auto-fallback to: $newMode")
                            }
                        }

                        @JavascriptInterface
                        fun onPerfStats(fps: Int, avgTileMs: Int, tileErrors: Int, markerCount: Int) {
                            if (!MapFlags.perfHud) return
                            mainHandler.post {
                                perfStatsText = "${fps} FPS · ${avgTileMs}ms · err:${tileErrors} · poi:${markerCount}"
                            }
                        }
                    }, "AndroidBridge")

                    webViewClient = object : WebViewClient() {
                        private val allowedLocalAssets = mapOf(
                            "/assets/map.html" to ("text/html" to "map.html"),
                            "/assets/maplibre-gl.js" to ("application/javascript" to "maplibre-gl.js"),
                            "/assets/maplibre-gl.css" to ("text/css" to "maplibre-gl.css")
                        )

                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val uri = request?.url ?: return true
                            val isAllowed = (uri.scheme == "https" && uri.host == "appassets.local") || uri.toString() == "about:blank"
                            return !isAllowed
                        }

                        override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                            val uri = request?.url ?: return null
                            if (uri.scheme == "https" && uri.host == "appassets.local") {
                                val assetSpec = allowedLocalAssets[uri.path] ?: return null
                                return try {
                                    WebResourceResponse(
                                        assetSpec.first,
                                        "UTF-8",
                                        200,
                                        "OK",
                                        mapOf("Access-Control-Allow-Origin" to "https://appassets.local"),
                                        context.assets.open(assetSpec.second)
                                    )
                                } catch (_: Throwable) {
                                    null
                                }
                            }
                            return try {
                                OfflineTileInterceptor.intercept(context, uri.toString(), offlineOnly = offlineOnlyState)
                            } catch (_: Throwable) {
                                null
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            val flagsB64 = encodeB64(MapFlags.toJsonString())
                            val cfgB64 = encodeB64(MapCustomLayerPrefs.buildTileConfigJson(context))
                            view?.evaluateJavascript(
                                "if (window.setMapFlagsBase64) { window.setMapFlagsBase64('$flagsB64'); } " +
                                    "if (window.setTileProviderConfigBase64) { window.setTileProviderConfigBase64('$cfgB64'); } " +
                                    "if (window.initMap) { window.initMap($initLat, $initLng, $initZoom, '$modeKey'); }",
                                null
                            )
                        }

                        override fun onRenderProcessGone(view: WebView?, detail: android.webkit.RenderProcessGoneDetail?): Boolean {
                            val crashed = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) detail?.didCrash() else null
                            com.example.utils.SafeLog.warnHandled("MapLibreMapView", IllegalStateException("WebView render process exited (didCrash=$crashed)"))
                            view?.let {
                                (it.parent as? android.view.ViewGroup)?.removeView(it)
                                it.destroy()
                            }
                            mainHandler.post {
                                webGlUnavailable = true
                                unavailableCb?.invoke("render_process_gone")
                            }
                            return true
                        }
                    }

                    val cachePrefs = ctx.getSharedPreferences("tile_cache_meta", android.content.Context.MODE_PRIVATE)
                    if (cachePrefs.getBoolean("clear_webview", false)) {
                        runCatching { clearCache(true) }
                        cachePrefs.edit().putBoolean("clear_webview", false).apply()
                    }
                    onResume()
                    resumeTimers()
                    loadUrl("https://appassets.local/assets/map.html")
                    webView = this
                    controller?.attach(this)
                }
            },
            onRelease = { w ->
                controller?.detach(w)
                w.stopLoading()
                runCatching { w.loadUrl("about:blank") }
                w.clearHistory()
                w.removeJavascriptInterface("AndroidBridge")
                w.removeAllViews()
                w.destroy()
                if (webView === w) webView = null
            }
        )
        if (!ready) {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color(0xD90F172A), RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
            ) {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = Color(0xFF00E5FF)
                )
                Text(
                    text = "جاري تحميل الخريطة...",
                    color = Color.White,
                    fontSize = 13.sp
                )
            }
        }
        if (MapFlags.perfHud && perfStatsText.isNotEmpty()) {
            Text(
                text = perfStatsText,
                color = Color(0xFF00E5FF),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 10.dp, top = 4.dp)
                    .background(Color(0xB80F172A), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }

    LaunchedEffect(ready) {
        if (ready) {
            val flagsB64 = encodeB64(MapFlags.toJsonString())
            webView?.evaluateJavascript("if (window.setMapFlagsBase64) { window.setMapFlagsBase64('$flagsB64'); }", null)
        }
    }

    LaunchedEffect(ready, modeKey) {
        if (ready) {
            webView?.setBackgroundColor(android.graphics.Color.parseColor(canvasBgHex))
            webView?.evaluateJavascript("if (window.setBaseMode) { window.setBaseMode('$modeKey'); }", null)
        }
    }
    var prevOfflineOnly by remember { mutableStateOf(offlineOnly) }
    LaunchedEffect(ready, offlineOnly) {
        if (ready && prevOfflineOnly && !offlineOnly) {
            webView?.evaluateJavascript("if (window.refreshBaseLayer) { window.refreshBaseLayer(); }", null)
        }
        prevOfflineOnly = offlineOnly
    }
    LaunchedEffect(ready, tileConfigVersion) {
        if (ready) {
            val cfgB64 = encodeB64(MapCustomLayerPrefs.buildTileConfigJson(context))
            webView?.evaluateJavascript("if (window.setTileProviderConfigBase64) { window.setTileProviderConfigBase64('$cfgB64'); }", null)
        }
    }
    LaunchedEffect(ready, hybridLabels) {
        if (ready) webView?.evaluateJavascript("if (window.setHybridLabels) { window.setHybridLabels($hybridLabels); }", null)
    }
    LaunchedEffect(ready, nightMode) {
        if (ready) webView?.evaluateJavascript("if (window.setNightMode) { window.setNightMode($nightMode); }", null)
    }
    LaunchedEffect(ready, pickMode) {
        if (ready) webView?.evaluateJavascript("if (window.setPickMode) { window.setPickMode($pickMode); }", null)
    }
    LaunchedEffect(ready, showLabelsOnMap) {
        if (ready) webView?.evaluateJavascript("if (window.setShowLabels) { window.setShowLabels($showLabelsOnMap); }", null)
    }
    LaunchedEffect(ready, followUser) {
        if (ready) webView?.evaluateJavascript("if (window.setFollowUser) { window.setFollowUser($followUser); }", null)
    }

    val selectedId = when (selectedEntity) {
        is ProviderEntity -> selectedEntity.id
        is StoreEntity -> selectedEntity.id
        is PropertyEntity -> selectedEntity.id
        else -> ""
    }
    LaunchedEffect(ready, selectedId) {
        if (ready) {
            val idB64 = encodeB64(selectedId)
            webView?.evaluateJavascript("if (window.setSelectedMarkerBase64) { window.setSelectedMarkerBase64('$idB64'); }", null)
        }
    }

    val markersJson = remember(nearbyProviders, nearbyStores, nearbyProperties, dynamicOffsets, userCoords.first, userCoords.second) {
        MapJsonBuilder.buildMarkersJson(
            nearbyProviders = nearbyProviders.take(MapJsonBuilder.MAX_PER_TYPE),
            nearbyStores = nearbyStores.take(MapJsonBuilder.MAX_PER_TYPE),
            nearbyProperties = nearbyProperties.take(MapJsonBuilder.MAX_PER_TYPE),
            dynamicOffsets = dynamicOffsets,
            safeUserLat = userCoords.first,
            safeUserLng = userCoords.second
        )
    }
    var lastSentMarkersHash by remember { mutableIntStateOf(0) }
    LaunchedEffect(ready, markersJson) {
        if (!ready) return@LaunchedEffect
        kotlinx.coroutines.delay(250)
        val h = markersJson.hashCode()
        if (h == lastSentMarkersHash) return@LaunchedEffect
        lastSentMarkersHash = h
        val b64 = encodeB64(markersJson)
        webView?.evaluateJavascript("if (window.setMarkersBase64) { window.setMarkersBase64('$b64'); }", null)
    }

    LaunchedEffect(ready, osmPoisJson, showLabelsOnMap) {
        if (!ready) return@LaunchedEffect
        val payload = if (showLabelsOnMap) osmPoisJson.orEmpty().ifBlank { "[]" } else "[]"
        val b64 = encodeB64(payload)
        webView?.evaluateJavascript("if (window.setOsmPoisBase64) { window.setOsmPoisBase64('$b64'); }", null)
    }

    val resolvedFocus = remember(focusPoint) { extractFocusTriple(focusPoint) }
    val validUser = isValidMapCoord(userCoords.first, userCoords.second)
    var centeredOnFirstFix by remember { mutableStateOf(false) }
    LaunchedEffect(ready, hasUserLocation, userCoords.first, userCoords.second, userAccuracyM, validUser, followUser, pickMode) {
        if (ready && validUser && hasUserLocation) {
            val centerNow = followUser || (!centeredOnFirstFix && !pickMode && resolvedFocus == null)
            if (centerNow) centeredOnFirstFix = true
            val acc = userAccuracyM.coerceIn(5f, 1500f)
            webView?.evaluateJavascript(
                "if (window.setUser) { window.setUser(${userCoords.first}, ${userCoords.second}, $centerNow, $acc); }",
                null
            )
        }
    }

    LaunchedEffect(ready, navBearing) {
        if (ready) {
            val arg = navBearing?.takeIf { !it.isNaN() && !it.isInfinite() }?.toString() ?: "null"
            webView?.evaluateJavascript("if (window.setNavHeading) { window.setNavHeading($arg); }", null)
        }
    }

    LaunchedEffect(ready, tilt) {
        if (ready) {
            val deg = tilt.coerceIn(0f, 65f)
            webView?.evaluateJavascript("if (window.setPitchDeg) { window.setPitchDeg($deg); }", null)
        }
    }

    LaunchedEffect(ready, selectedCity) {
        if (ready && selectedCity != "الكل") {
            val c = OfflineMapManager.getCityCoordinates(selectedCity)
            webView?.evaluateJavascript("if (window.setCity) { window.setCity(${c.latitude}, ${c.longitude}, ${c.defaultZoom}); }", null)
        }
    }

    LaunchedEffect(ready, resolvedFocus) {
        if (!ready) return@LaunchedEffect
        if (resolvedFocus == null) {
            webView?.evaluateJavascript("if (window.clearSearchPin) { window.clearSearchPin(); }", null)
        } else {
            val obj = JSONObject()
                .put("name", resolvedFocus.first)
                .put("lat", resolvedFocus.second)
                .put("lng", resolvedFocus.third)
            val b64 = encodeB64(obj.toString())
            webView?.evaluateJavascript("if (window.showSearchPinBase64) { window.showSearchPinBase64('$b64'); }", null)
        }
    }

    val waypointsJson = remember(waypointMarkers) {
        val arr = JSONArray()
        waypointMarkers.forEachIndexed { index, item ->
            when (item) {
                is Triple<*, *, *> -> {
                    val lat = (item.second as? Number)?.toDouble()
                    val lng = (item.third as? Number)?.toDouble()
                    if (lat != null && lng != null && isValidMapCoord(lat, lng)) {
                        arr.put(JSONObject().put("name", item.first?.toString().orEmpty().ifBlank { "${index + 1}" }).put("lat", lat).put("lng", lng))
                    }
                }
                is NavWaypoint -> {
                    if (isValidMapCoord(item.latitude, item.longitude)) {
                        arr.put(JSONObject().put("name", item.name.ifBlank { "${index + 1}" }).put("lat", item.latitude).put("lng", item.longitude))
                    }
                }
            }
        }
        arr.toString()
    }
    LaunchedEffect(ready, waypointsJson) {
        if (!ready) return@LaunchedEffect
        val b64 = encodeB64(waypointsJson)
        webView?.evaluateJavascript("if (window.setWaypointsBase64) { window.setWaypointsBase64('$b64'); }", null)
    }

    LaunchedEffect(ready, routeCoordinates, routeKey) {
        if (!ready) return@LaunchedEffect
        if (routeCoordinates.size < 2) {
            webView?.evaluateJavascript("if (window.clearRoute) { window.clearRoute(); }", null)
            return@LaunchedEffect
        }
        val arr = JSONArray()
        val step = maxOf(1, routeCoordinates.size / 1800)
        var i = 0
        while (i < routeCoordinates.size) {
            val pt = routeCoordinates[i]
            if (isValidMapCoord(pt.first, pt.second)) {
                arr.put(JSONArray().put(pt.first).put(pt.second))
            }
            i += step
        }
        val last = routeCoordinates.last()
        if (isValidMapCoord(last.first, last.second)) {
            arr.put(JSONArray().put(last.first).put(last.second))
        }
        val b64 = encodeB64(arr.toString())
        val rkB64 = encodeB64(routeKey.toString())
        webView?.evaluateJavascript("if (window.setRouteBase64) { window.setRouteBase64('$b64', '$rkB64', $fitOnRouteUpdate); }", null)
    }

    LaunchedEffect(ready, altRouteCoordinatesList) {
        if (!ready) return@LaunchedEffect
        if (altRouteCoordinatesList.isEmpty()) {
            webView?.evaluateJavascript("if (window.setAltRoutesBase64) { window.setAltRoutesBase64(''); }", null)
            return@LaunchedEffect
        }
        val topArr = JSONArray()
        altRouteCoordinatesList.forEach { list ->
            if (list.size >= 2) {
                val sub = JSONArray()
                val step = maxOf(1, list.size / 600)
                var i = 0
                while (i < list.size) {
                    val pt = list[i]
                    if (isValidMapCoord(pt.first, pt.second)) {
                        sub.put(JSONArray().put(pt.first).put(pt.second))
                    }
                    i += step
                }
                val last = list.last()
                if (isValidMapCoord(last.first, last.second)) {
                    sub.put(JSONArray().put(last.first).put(last.second))
                }
                topArr.put(sub)
            }
        }
        val b64 = encodeB64(topArr.toString())
        webView?.evaluateJavascript("if (window.setAltRoutesBase64) { window.setAltRoutesBase64('$b64'); }", null)
    }

    LaunchedEffect(ready, routeStreetsJson) {
        if (!ready) return@LaunchedEffect
        val payload = routeStreetsJson.ifBlank { "[]" }
        val b64 = encodeB64(payload)
        webView?.evaluateJavascript("if (window.setRouteStreetsBase64) { window.setRouteStreetsBase64('$b64'); }", null)
    }

    LaunchedEffect(ready, focusRoutePoint, focusRouteTick) {
        if (!ready) return@LaunchedEffect
        val pt = extractPointPair(focusRoutePoint) ?: return@LaunchedEffect
        webView?.evaluateJavascript("if (window.focusRoutePoint) { window.focusRoutePoint(${pt.first}, ${pt.second}); }", null)
    }

    LaunchedEffect(ready, navZoom, followUser) {
        if (!ready || !followUser) return@LaunchedEffect
        val z = (navZoom as? Number)?.toDouble() ?: return@LaunchedEffect
        webView?.evaluateJavascript("if (window.applyNavZoom) { window.applyNavZoom($z); }", null)
    }

    val combinedZonesJson = remember(zones, hazardZones) {
        val arr = JSONArray()
        (zones + hazardZones).forEach { z ->
            if (isValidMapCoord(z.lat, z.lng)) {
                arr.put(
                    JSONObject()
                        .put("lat", z.lat)
                        .put("lng", z.lng)
                        .put("radiusM", z.radiusM)
                        .put("colorHex", z.colorHex)
                )
            }
        }
        arr.toString()
    }
    LaunchedEffect(ready, combinedZonesJson) {
        if (!ready) return@LaunchedEffect
        val b64 = encodeB64(combinedZonesJson)
        webView?.evaluateJavascript("if (window.setZonesBase64) { window.setZonesBase64('$b64'); }", null)
    }

    LaunchedEffect(ready, quakesJson) {
        if (!ready) return@LaunchedEffect
        val payload = quakesJson.orEmpty().ifBlank { "{}" }
        val b64 = encodeB64(payload)
        webView?.evaluateJavascript("if (window.setQuakesBase64) { window.setQuakesBase64('$b64'); }", null)
    }

    LaunchedEffect(ready, rainUrl) {
        if (!ready) return@LaunchedEffect
        val urlB64 = encodeB64(rainUrl.orEmpty())
        webView?.evaluateJavascript("if (window.setRainUrlBase64) { window.setRainUrlBase64('$urlB64'); }", null)
    }

    LaunchedEffect(ready, eoxEnabled) {
        if (!ready) return@LaunchedEffect
        webView?.evaluateJavascript("if (window.setEoxEnabled) { window.setEoxEnabled($eoxEnabled); }", null)
    }

    LaunchedEffect(ready, gibsEnabled, gibsProduct) {
        if (!ready) return@LaunchedEffect
        val b64 = encodeB64(JSONObject().put("enabled", gibsEnabled).put("product", gibsProduct.orEmpty()).toString())
        webView?.evaluateJavascript("if (window.setGibsConfigBase64) { window.setGibsConfigBase64('$b64'); }", null)
    }

    LaunchedEffect(ready, realTimeSatEnabled, realTimeSatFeed) {
        if (!ready) return@LaunchedEffect
        val b64 = encodeB64(JSONObject().put("enabled", realTimeSatEnabled).put("feed", realTimeSatFeed).toString())
        webView?.evaluateJavascript("if (window.setRealEarthConfigBase64) { window.setRealEarthConfigBase64('$b64'); }", null)
    }

    LaunchedEffect(ready, eumetEnabled, eumetLayer) {
        if (!ready) return@LaunchedEffect
        val enabledBool = (eumetEnabled as? Boolean) == true
        val b64 = encodeB64(JSONObject().put("enabled", enabledBool).put("layer", eumetLayer.orEmpty()).toString())
        webView?.evaluateJavascript("if (window.setEumetConfigBase64) { window.setEumetConfigBase64('$b64'); }", null)
    }

    val handleTicksWithoutController = useZoomTicks && controller == null
    var lastZoomIn by remember { mutableIntStateOf(zoomInTick) }
    LaunchedEffect(zoomInTick) {
        if (zoomInTick != lastZoomIn) {
            lastZoomIn = zoomInTick
            if (handleTicksWithoutController && ready) {
                webView?.evaluateJavascript("if (window.zoomIn) { window.zoomIn(); }", null)
            }
        }
    }

    var lastZoomOut by remember { mutableIntStateOf(zoomOutTick) }
    LaunchedEffect(zoomOutTick) {
        if (zoomOutTick != lastZoomOut) {
            lastZoomOut = zoomOutTick
            if (handleTicksWithoutController && ready) {
                webView?.evaluateJavascript("if (window.zoomOut) { window.zoomOut(); }", null)
            }
        }
    }

    var lastRecenter by remember { mutableStateOf(recenterTick) }
    LaunchedEffect(recenterTick) {
        if (recenterTick != lastRecenter) {
            lastRecenter = recenterTick
            if (controller == null && ready) {
                val targetLat = if (validUser) userCoords.first else cityFallback.latitude
                val targetLng = if (validUser) userCoords.second else cityFallback.longitude
                val targetZ = if (validUser) 16 else cityFallback.defaultZoom
                webView?.evaluateJavascript("if (window.recenter) { window.recenter($targetLat, $targetLng, $targetZ); }", null)
            }
        }
    }

    var lastFitBounds by remember { mutableIntStateOf(fitRouteBoundsTick) }
    LaunchedEffect(fitRouteBoundsTick) {
        if (fitRouteBoundsTick != lastFitBounds) {
            lastFitBounds = fitRouteBoundsTick
            if (ready) {
                webView?.evaluateJavascript("if (window.fitRouteBounds) { window.fitRouteBounds(); }", null)
            }
        }
    }
}
