package com.example.ui.screens.map.engine

import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.json.JSONArray
import org.json.JSONObject

/**
 * Typed controller decoupling Compose UI state from WebView/MapLibre JS bridges.
 * Commands issued before [onReady] are queued in order and flushed once the style initializes.
 */
interface MapController {
    val isReady: Boolean
    fun setBaseMode(modeKey: String)
    fun setUser(lat: Double, lng: Double, accuracyM: Float = 25f, pan: Boolean = false)
    fun recenter(lat: Double, lng: Double, zoom: Int = 16)
    fun zoomIn()
    fun zoomOut()
    fun flyTo(lat: Double, lng: Double, zoom: Int = 16)
    fun showSearchPin(name: String, lat: Double, lng: Double)
    fun clearSearchPin()
    fun setRoute(coords: List<Pair<Double, Double>>, routeKey: String, fitBounds: Boolean = true)
    fun clearRoute()
    fun fitRoute()
    fun setPitch(degrees: Float)
    fun setPreviewCursor(lat: Double, lng: Double)
    fun setPreviewCursorFollow(lat: Double, lng: Double, follow: Boolean = true)
    fun clearPreviewCursor()
    fun setAltRoutes(routes: List<List<Pair<Double, Double>>>)
}

class MapLibreMapController : MapController {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val pendingQueue = ArrayDeque<String>(64)
    private var attachedWebView: WebView? = null
    @Volatile
    private var ready: Boolean = false

    override val isReady: Boolean
        get() = ready

    fun attach(webView: WebView) {
        mainHandler.post {
            if (attachedWebView !== webView) {
                attachedWebView = webView
                ready = false
            }
        }
    }

    fun detach(webView: WebView) {
        mainHandler.post {
            if (attachedWebView === webView) {
                attachedWebView = null
                ready = false
                pendingQueue.clear()
            }
        }
    }

    fun onReady() {
        mainHandler.post {
            ready = true
            val wv = attachedWebView ?: return@post
            while (pendingQueue.isNotEmpty()) {
                val js = pendingQueue.removeFirst()
                wv.evaluateJavascript(js, null)
            }
        }
    }

    private fun evalOrQueue(js: String, allowBeforeStyleReady: Boolean = false) {
        mainHandler.post {
            val wv = attachedWebView
            if (wv != null && (ready || allowBeforeStyleReady)) {
                wv.evaluateJavascript(js, null)
            } else {
                if (pendingQueue.size >= 64) {
                    pendingQueue.removeFirst()
                }
                pendingQueue.addLast(js)
            }
        }
    }

    override fun setBaseMode(modeKey: String) {
        val safe = modeKey.replace("'", "")
        evalOrQueue("if (window.setBaseMode) { window.setBaseMode('$safe'); }")
    }

    override fun setUser(lat: Double, lng: Double, accuracyM: Float, pan: Boolean) {
        if (!isValidCoord(lat, lng)) return
        val acc = accuracyM.coerceIn(5f, 1500f)
        evalOrQueue("if (window.setUser) { window.setUser($lat, $lng, $pan, $acc); }")
    }

    override fun recenter(lat: Double, lng: Double, zoom: Int) {
        if (!isValidCoord(lat, lng)) return
        val z = zoom.coerceIn(4, 20)
        evalOrQueue(
            "if (window.recenter) { window.recenter($lat, $lng, $z); }",
            allowBeforeStyleReady = true
        )
    }

    override fun zoomIn() {
        evalOrQueue("if (window.zoomIn) { window.zoomIn(); }", allowBeforeStyleReady = true)
    }

    override fun zoomOut() {
        evalOrQueue("if (window.zoomOut) { window.zoomOut(); }", allowBeforeStyleReady = true)
    }

    override fun flyTo(lat: Double, lng: Double, zoom: Int) {
        if (!isValidCoord(lat, lng)) return
        val z = zoom.coerceIn(4, 20)
        evalOrQueue(
            "if (window.flyToPoint) { window.flyToPoint($lat, $lng, $z); }",
            allowBeforeStyleReady = false
        )
    }

    override fun showSearchPin(name: String, lat: Double, lng: Double) {
        if (!isValidCoord(lat, lng)) return
        val obj = JSONObject()
            .put("name", name.ifBlank { "الموقع المحدد" })
            .put("lat", lat)
            .put("lng", lng)
        val b64 = encodeB64(obj.toString())
        evalOrQueue("if (window.showSearchPinBase64) { window.showSearchPinBase64('$b64'); }")
    }

    override fun clearSearchPin() {
        evalOrQueue("if (window.clearSearchPin) { window.clearSearchPin(); }")
    }

    override fun setRoute(coords: List<Pair<Double, Double>>, routeKey: String, fitBounds: Boolean) {
        if (coords.size < 2) {
            clearRoute()
            return
        }
        val arr = JSONArray()
        val step = maxOf(1, coords.size / 1800)
        var i = 0
        while (i < coords.size) {
            val pt = coords[i]
            if (isValidCoord(pt.first, pt.second)) {
                arr.put(JSONArray().put(pt.first).put(pt.second))
            }
            i += step
        }
        val last = coords.last()
        if (isValidCoord(last.first, last.second)) {
            arr.put(JSONArray().put(last.first).put(last.second))
        }
        val b64 = encodeB64(arr.toString())
        val rkB64 = encodeB64(routeKey)
        evalOrQueue("if (window.setRouteBase64) { window.setRouteBase64('$b64', '$rkB64', $fitBounds); }")
    }

    override fun clearRoute() {
        evalOrQueue("if (window.clearRoute) { window.clearRoute(); }")
    }

    override fun fitRoute() {
        evalOrQueue("if (window.fitRouteBounds) { window.fitRouteBounds(); }")
    }

    override fun setPitch(degrees: Float) {
        val clamped = degrees.coerceIn(0f, 65f)
        evalOrQueue("if (window.setPitchDeg) { window.setPitchDeg($clamped); }", allowBeforeStyleReady = true)
    }

    override fun setPreviewCursor(lat: Double, lng: Double) {
        if (!isValidCoord(lat, lng)) return
        evalOrQueue("if (window.setPreviewCursor) { window.setPreviewCursor($lat, $lng, false); }")
    }

    override fun setPreviewCursorFollow(lat: Double, lng: Double, follow: Boolean) {
        if (!isValidCoord(lat, lng)) return
        evalOrQueue("if (window.setPreviewCursor) { window.setPreviewCursor($lat, $lng, $follow); }")
    }

    override fun clearPreviewCursor() {
        evalOrQueue("if (window.clearPreviewCursor) { window.clearPreviewCursor(); }")
    }

    override fun setAltRoutes(routes: List<List<Pair<Double, Double>>>) {
        if (routes.isEmpty()) {
            evalOrQueue("if (window.setAltRoutesBase64) { window.setAltRoutesBase64(''); }")
            return
        }
        val topArr = JSONArray()
        routes.forEach { list ->
            if (list.size >= 2) {
                val sub = JSONArray()
                val step = maxOf(1, list.size / 600)
                var i = 0
                while (i < list.size) {
                    val pt = list[i]
                    if (isValidCoord(pt.first, pt.second)) {
                        sub.put(JSONArray().put(pt.first).put(pt.second))
                    }
                    i += step
                }
                val last = list.last()
                if (isValidCoord(last.first, last.second)) {
                    sub.put(JSONArray().put(last.first).put(last.second))
                }
                topArr.put(sub)
            }
        }
        val b64 = encodeB64(topArr.toString())
        evalOrQueue("if (window.setAltRoutesBase64) { window.setAltRoutesBase64('$b64'); }")
    }

    private fun isValidCoord(lat: Double, lng: Double): Boolean =
        !lat.isNaN() && !lng.isNaN() &&
            lat in -90.0..90.0 && lng in -180.0..180.0 &&
            (kotlin.math.abs(lat) > 0.0001 || kotlin.math.abs(lng) > 0.0001)

    private fun encodeB64(text: String): String =
        Base64.encodeToString(text.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
}

@Composable
fun rememberMapController(): MapLibreMapController = remember { MapLibreMapController() }
