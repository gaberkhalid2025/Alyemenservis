package com.example.ui.screens.map

import android.annotation.SuppressLint
import android.content.Context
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.ui.screens.map.utils.MapCustomLayerPrefs
import com.example.ui.screens.map.utils.MapFlags
import com.example.ui.screens.map.utils.OfflineTileInterceptor
import com.example.utils.NavWaypoint
import org.json.JSONArray
import org.json.JSONObject

object Nav3D {
    fun isAvailable(context: Context): Boolean = try {
        val names = context.assets.list("")?.toSet().orEmpty()
        "nav3d.html" in names && "maplibre-gl.js" in names && "maplibre-gl.css" in names
    } catch (_: Throwable) {
        false
    }
}

private fun encodeNavB64(text: String): String =
    Base64.encodeToString(text.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun Nav3DView(
    userLat: Double,
    userLng: Double,
    bearing: Float,
    followUser: Boolean,
    mapMode: MapMode = MapMode.SATELLITE,
    offlineOnly: Boolean = false,
    is3DTiltEnabled: Boolean = true,
    showLabelsOnMap: Boolean = true,
    nearbyPoisJson: String = "[]",
    routeCoordinates: List<Pair<Double, Double>> = emptyList(),
    altRouteCoordinatesList: List<List<Pair<Double, Double>>> = emptyList(),
    traveledSplitIndex: Int = 0,
    waypoints: List<NavWaypoint> = emptyList(),
    tapPin: Triple<Double, Double, String>? = null,
    recenterTick: Int = 0,
    fitRouteBoundsTick: Int = 0,
    zoomInTick: Int = 0,
    zoomOutTick: Int = 0,
    focusRoutePoint: Pair<Double, Double>? = null,
    focusRouteTick: Int = 0,
    onUserPanned: () -> Unit = {},
    onMapTap: (Double, Double) -> Unit = { _, _ -> },
    onMapLongPressed: (Double, Double) -> Unit = { _, _ -> },
    onUnavailable: (String) -> Unit = {},
    modifier: Modifier = Modifier.fillMaxSize()
) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val pannedCb by rememberUpdatedState(onUserPanned)
    val tapCb by rememberUpdatedState(onMapTap)
    val longPressedCb by rememberUpdatedState(onMapLongPressed)
    val unavailableCb by rememberUpdatedState(onUnavailable)
    val offlineOnlyState by rememberUpdatedState(offlineOnly)
    val tileConfigVersion by MapCustomLayerPrefs.configVersion.collectAsStateWithLifecycle()

    var webView by remember { mutableStateOf<WebView?>(null) }
    var ready by remember { mutableStateOf(false) }
    var perfStatsText by remember { mutableStateOf("") }
    var fallbackFired by remember { mutableStateOf(false) }

    val modeKey = when (mapMode) {
        MapMode.NAV_TACTICAL -> "NAV_TACTICAL"
        MapMode.CUSTOM_SERVER -> "CUSTOM_SERVER"
        MapMode.SATELLITE -> "SATELLITE"
        MapMode.SATELLITE_CLARITY -> "SATELLITE_CLARITY"
        MapMode.TOPO -> "TOPO"
        MapMode.HOT -> "HOT"
        MapMode.VELA -> "VELA"
        MapMode.OSM -> "OSM"
        else -> "SATELLITE"
    }
    val isTacticalLayer = modeKey == "NAV_TACTICAL"
    val isSatLayer = modeKey == "SATELLITE" || modeKey == "SATELLITE_CLARITY"
    val containerBgColor = when {
        isTacticalLayer -> Color(0xFFF1F3F4)
        isSatLayer -> Color(0xFF153252)
        else -> Color(0xFFECE9E1)
    }
    val webBgHex = when {
        isTacticalLayer -> "#F1F3F4"
        isSatLayer -> "#153252"
        else -> "#ECE9E1"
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

    LaunchedEffect(ready) {
        if (!ready) {
            kotlinx.coroutines.delay(12_000L)
            if (!ready && !fallbackFired) {
                fallbackFired = true
                unavailableCb("timeout")
            }
        }
    }

    Box(modifier = modifier.background(containerBgColor)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(android.graphics.Color.parseColor(webBgHex))
                    setLayerType(View.LAYER_TYPE_HARDWARE, null)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        cacheMode = WebSettings.LOAD_DEFAULT
                        allowFileAccess = false
                        allowContentAccess = false
                        @Suppress("DEPRECATION")
                        allowFileAccessFromFileURLs = false
                        @Suppress("DEPRECATION")
                        allowUniversalAccessFromFileURLs = false
                        javaScriptCanOpenWindowsAutomatically = false
                        userAgentString = "AlYemenServicesApp/1.0 (Android; OpenStreetMap)"
                    }
                    addJavascriptInterface(object {
                        @JavascriptInterface
                        fun onNavReady() {
                            mainHandler.post { ready = true }
                        }

                        @JavascriptInterface
                        fun onNavUnavailable(reason: String) {
                            mainHandler.post {
                                if (!fallbackFired) {
                                    fallbackFired = true
                                    unavailableCb(reason)
                                }
                            }
                        }

                        @JavascriptInterface
                        fun onUserPanned() {
                            mainHandler.post { pannedCb() }
                        }

                        @JavascriptInterface
                        fun onMapTap(lat: Double, lng: Double) {
                            mainHandler.post { tapCb(lat, lng) }
                        }

                        @JavascriptInterface
                        fun onMapLongPressed(lat: Double, lng: Double) {
                            mainHandler.post { longPressedCb(lat, lng) }
                        }

                        @JavascriptInterface
                        fun onPerfStats(fps: Int, avgTileMs: Int, tileErrors: Int, markerCount: Int) {
                            if (!MapFlags.perfHud) return
                            mainHandler.post {
                                perfStatsText = "3D ${fps} FPS · ${avgTileMs}ms · err:${tileErrors} · poi:${markerCount}"
                            }
                        }
                    }, "AndroidBridge")

                    webViewClient = object : WebViewClient() {
                        private val allowedLocalAssets = mapOf(
                            "/assets/nav3d.html" to ("text/html" to "nav3d.html"),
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
                                return runCatching {
                                    WebResourceResponse(
                                        assetSpec.first,
                                        "UTF-8",
                                        200,
                                        "OK",
                                        mapOf("Access-Control-Allow-Origin" to "https://appassets.local"),
                                        context.assets.open(assetSpec.second)
                                    )
                                }.getOrNull()
                            }
                            return runCatching {
                                OfflineTileInterceptor.intercept(context, uri.toString(), offlineOnly = offlineOnlyState)
                            }.getOrNull()
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            val flagsB64 = encodeNavB64(MapFlags.toJsonString())
                            val cfgB64 = encodeNavB64(MapCustomLayerPrefs.buildTileConfigJson(context))
                            view?.evaluateJavascript(
                                "if (window.setMapFlagsBase64) { window.setMapFlagsBase64('$flagsB64'); } " +
                                    "if (window.setTileProviderConfigBase64) { window.setTileProviderConfigBase64('$cfgB64'); } " +
                                    "if (window.initNav3D) { window.initNav3D($userLat, $userLng, $bearing, '$modeKey'); }",
                                null
                            )
                        }

                        override fun onRenderProcessGone(view: WebView?, detail: android.webkit.RenderProcessGoneDetail?): Boolean {
                            val crashed = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) detail?.didCrash() else null
                            com.example.utils.SafeLog.warnHandled("Nav3DView", IllegalStateException("Nav 3D WebView render process exited (didCrash=$crashed)"))
                            view?.let {
                                (it.parent as? android.view.ViewGroup)?.removeView(it)
                                it.destroy()
                            }
                            mainHandler.post {
                                if (!fallbackFired) {
                                    fallbackFired = true
                                    unavailableCb("crash_recovered")
                                }
                            }
                            return true
                        }
                    }

                    loadUrl("https://appassets.local/assets/nav3d.html")
                    webView = this
                }
            },
            onRelease = { w ->
                w.stopLoading()
                runCatching { w.loadUrl("about:blank") }
                w.clearHistory()
                w.removeJavascriptInterface("AndroidBridge")
                w.removeAllViews()
                w.destroy()
                if (webView === w) webView = null
            }
        )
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
            val flagsB64 = encodeNavB64(MapFlags.toJsonString())
            webView?.evaluateJavascript("if (window.setMapFlagsBase64) { window.setMapFlagsBase64('$flagsB64'); }", null)
        }
    }

    LaunchedEffect(ready, modeKey) {
        if (ready) {
            webView?.setBackgroundColor(android.graphics.Color.parseColor(webBgHex))
            val mB64 = encodeNavB64(modeKey)
            webView?.evaluateJavascript("if (window.setNavBaseModeBase64) { window.setNavBaseModeBase64('$mB64'); }", null)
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
            val cfgB64 = encodeNavB64(MapCustomLayerPrefs.buildTileConfigJson(context))
            webView?.evaluateJavascript("if (window.setTileProviderConfigBase64) { window.setTileProviderConfigBase64('$cfgB64'); }", null)
        }
    }

    LaunchedEffect(ready, is3DTiltEnabled) {
        if (ready) {
            webView?.evaluateJavascript("if (window.setCamera3DMode) { window.setCamera3DMode($is3DTiltEnabled); }", null)
        }
    }

    LaunchedEffect(ready, userLat, userLng, bearing, followUser) {
        if (ready) {
            webView?.evaluateJavascript("if (window.updateNavUser) { window.updateNavUser($userLat, $userLng, $bearing, $followUser); }", null)
        }
    }

    LaunchedEffect(ready, nearbyPoisJson, showLabelsOnMap) {
        if (!ready) return@LaunchedEffect
        val payload = if (showLabelsOnMap && nearbyPoisJson.isNotBlank()) nearbyPoisJson else "[]"
        val b64 = encodeNavB64(payload)
        webView?.evaluateJavascript("if (window.setNavPoisBase64) { window.setNavPoisBase64('$b64'); }", null)
    }

    LaunchedEffect(ready, routeCoordinates, traveledSplitIndex) {
        if (!ready) return@LaunchedEffect
        val mainArr = JSONArray()
        val step = maxOf(1, routeCoordinates.size / 1800)
        var i = 0
        while (i < routeCoordinates.size) {
            val pt = routeCoordinates[i]
            mainArr.put(JSONArray().put(pt.first).put(pt.second))
            i += step
        }
        routeCoordinates.lastOrNull()?.let { mainArr.put(JSONArray().put(it.first).put(it.second)) }

        val travArr = JSONArray()
        val split = traveledSplitIndex.coerceIn(0, routeCoordinates.size)
        for (j in 0 until split step maxOf(1, split / 600)) {
            val pt = routeCoordinates[j]
            travArr.put(JSONArray().put(pt.first).put(pt.second))
        }
        val mB64 = encodeNavB64(mainArr.toString())
        val tB64 = encodeNavB64(travArr.toString())
        webView?.evaluateJavascript("if (window.setNavRouteBase64) { window.setNavRouteBase64('$mB64', '$tB64'); }", null)
    }

    LaunchedEffect(ready, altRouteCoordinatesList) {
        if (!ready) return@LaunchedEffect
        val outer = JSONArray()
        altRouteCoordinatesList.forEach { pts ->
            if (pts.size >= 2) {
                val arr = JSONArray()
                val step = maxOf(1, pts.size / 600)
                var i = 0
                while (i < pts.size) {
                    val pt = pts[i]
                    arr.put(JSONArray().put(pt.first).put(pt.second))
                    i += step
                }
                pts.lastOrNull()?.let { arr.put(JSONArray().put(it.first).put(it.second)) }
                outer.put(arr)
            }
        }
        val b64 = encodeNavB64(outer.toString())
        webView?.evaluateJavascript("if (window.setAltRoutesBase64) { window.setAltRoutesBase64('$b64'); }", null)
    }

    LaunchedEffect(ready, waypoints) {
        if (!ready) return@LaunchedEffect
        val arr = JSONArray()
        waypoints.forEachIndexed { idx, wp ->
            arr.put(
                JSONObject()
                    .put("index", idx + 1)
                    .put("name", wp.name)
                    .put("lat", wp.latitude)
                    .put("lng", wp.longitude)
            )
        }
        val b64 = encodeNavB64(arr.toString())
        webView?.evaluateJavascript("if (window.setNavWaypointsBase64) { window.setNavWaypointsBase64('$b64'); }", null)
    }

    LaunchedEffect(ready, tapPin) {
        if (!ready) return@LaunchedEffect
        if (tapPin == null) {
            webView?.evaluateJavascript("if (window.clearTapPin) { window.clearTapPin(); }", null)
        } else {
            val obj = JSONObject()
                .put("lat", tapPin.first)
                .put("lng", tapPin.second)
                .put("label", tapPin.third)
            val b64 = encodeNavB64(obj.toString())
            webView?.evaluateJavascript("if (window.setTapPinBase64) { window.setTapPinBase64('$b64'); }", null)
        }
    }

    var lastRecenter by remember { mutableIntStateOf(recenterTick) }
    LaunchedEffect(recenterTick) {
        if (recenterTick != lastRecenter) {
            lastRecenter = recenterTick
            if (ready) {
                webView?.evaluateJavascript("if (window.recenterNav) { window.recenterNav($userLat, $userLng, $bearing); }", null)
            }
        }
    }

    var lastFitBounds by remember { mutableIntStateOf(fitRouteBoundsTick) }
    LaunchedEffect(fitRouteBoundsTick) {
        if (fitRouteBoundsTick != lastFitBounds) {
            lastFitBounds = fitRouteBoundsTick
            if (ready) {
                webView?.evaluateJavascript("if (window.fitNavRouteBounds) { window.fitNavRouteBounds(); }", null)
            }
        }
    }

    var lastZoomIn by remember { mutableIntStateOf(zoomInTick) }
    LaunchedEffect(zoomInTick) {
        if (zoomInTick != lastZoomIn) {
            lastZoomIn = zoomInTick
            if (ready) {
                webView?.evaluateJavascript("if (window.zoomInNav) { window.zoomInNav(); }", null)
            }
        }
    }

    var lastZoomOut by remember { mutableIntStateOf(zoomOutTick) }
    LaunchedEffect(zoomOutTick) {
        if (zoomOutTick != lastZoomOut) {
            lastZoomOut = zoomOutTick
            if (ready) {
                webView?.evaluateJavascript("if (window.zoomOutNav) { window.zoomOutNav(); }", null)
            }
        }
    }

    var lastFocusRoute by remember { mutableIntStateOf(focusRouteTick) }
    LaunchedEffect(focusRouteTick) {
        if (focusRouteTick != lastFocusRoute) {
            lastFocusRoute = focusRouteTick
            val pt = focusRoutePoint
            if (ready && pt != null) {
                webView?.evaluateJavascript("if (window.focusNavRoutePoint) { window.focusNavRoutePoint(${pt.first}, ${pt.second}); }", null)
            }
        }
    }
}
