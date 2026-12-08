package com.example.ui.screens.map.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.utils.LandmarkAddress
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LocFix(
    val lat: Double,
    val lng: Double,
    val accuracyM: Float,
    val speedMps: Float,
    val bearing: Float,
    val timestampMs: Long
)

/**
 * Dual-provider (Fused + native GPS_PROVIDER) location tracker that works in Airplane Mode
 * and never stalls on strict accuracy gates or cached warm-ups.
 */
class LocationController(context: Context) {
    private val appContext = context.applicationContext
    private val fused: FusedLocationProviderClient = LocationServices.getFusedLocationProviderClient(appContext)
    private val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private val _fix = MutableStateFlow<LocFix?>(null)
    val fix: StateFlow<LocFix?> = _fix.asStateFlow()

    private val _isPermissionGranted = MutableStateFlow(checkPermission())
    val isPermissionGranted: StateFlow<Boolean> = _isPermissionGranted.asStateFlow()

    private var fusedCallback: LocationCallback? = null
    private var gpsListener: LocationListener? = null
    private var started = false

    fun checkPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val ok = fine || coarse
        _isPermissionGranted.value = ok
        return ok
    }

    @SuppressLint("MissingPermission")
    fun start() {
        if (!checkPermission()) return
        if (started) return
        started = true

        // Instant warm-up from last known hardware fixes (works immediately in Airplane Mode).
        runCatching {
            val gps = locationManager?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            val net = locationManager?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            val passive = locationManager?.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
            listOfNotNull(gps, net, passive).maxByOrNull { it.time }?.let { accept(it) }
        }
        runCatching {
            fused.lastLocation.addOnSuccessListener { loc -> if (loc != null) accept(loc) }
        }

        val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1500L)
            .setMinUpdateIntervalMillis(800L)
            .setMinUpdateDistanceMeters(3f)
            .setWaitForAccurateLocation(false)
            .build()

        val cb = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { accept(it) }
            }
        }.also { fusedCallback = it }
        runCatching { fused.requestLocationUpdates(req, cb, Looper.getMainLooper()) }

        val fine = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val lm = locationManager
        if (fine && lm != null && runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
            val gl = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    accept(location)
                }
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }.also { gpsListener = it }
            runCatching {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1500L, 3f, gl, Looper.getMainLooper())
            }
        }
    }

    fun stop() {
        started = false
        fusedCallback?.let { runCatching { fused.removeLocationUpdates(it) } }
        fusedCallback = null
        gpsListener?.let { runCatching { locationManager?.removeUpdates(it) } }
        gpsListener = null
    }

    fun injectForDebug(lat: Double, lng: Double, accuracyM: Float = 15f) {
        if (!BuildConfig.DEBUG || !LandmarkAddress.isValid(lat, lng)) return
        _fix.value = LocFix(
            lat = lat,
            lng = lng,
            accuracyM = accuracyM,
            speedMps = 0f,
            bearing = 0f,
            timestampMs = System.currentTimeMillis()
        )
    }

    private fun accept(loc: Location) {
        val isMock = if (Build.VERSION.SDK_INT >= 31) loc.isMock else @Suppress("DEPRECATION") loc.isFromMockProvider
        if (isMock && !BuildConfig.DEBUG) return
        if (!LandmarkAddress.isValid(loc.latitude, loc.longitude)) return
        val acc = if (loc.hasAccuracy()) loc.accuracy else 35f
        val cur = _fix.value
        if (cur != null && acc > 180f && cur.accuracyM <= 120f) return
        _fix.value = LocFix(
            lat = loc.latitude,
            lng = loc.longitude,
            accuracyM = acc,
            speedMps = if (loc.hasSpeed()) loc.speed else 0f,
            bearing = if (loc.hasBearing()) loc.bearing else 0f,
            timestampMs = loc.time
        )
    }
}
