package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewModelScope
import com.example.utils.OfflineRequest
import com.example.utils.CoverageLog
import com.example.utils.LandmarkAddress
import com.example.utils.MapPowerDataPrefs
import com.example.utils.NavWaypoint
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun persistLastValidLocation(ctx: android.content.Context, lat: Double, lng: Double, acc: Float) {
    try {
        ctx.getSharedPreferences("loc_cache", android.content.Context.MODE_PRIVATE)
            .edit()
            .putString("lat", lat.toString())
            .putString("lng", lng.toString())
            .putFloat("acc", acc)
            .putLong("ts", System.currentTimeMillis())
            .apply()
    } catch (ignoredErr: Throwable) { com.example.utils.SafeLog.warnHandled("MainViewModelLocationDelegates", ignoredErr) }
}

private fun restoreCachedLocation(ctx: android.content.Context): Triple<Double, Double, Float>? {
    return try {
        val sp = ctx.getSharedPreferences("loc_cache", android.content.Context.MODE_PRIVATE)
        val lat = sp.getString("lat", null)?.toDoubleOrNull() ?: return null
        val lng = sp.getString("lng", null)?.toDoubleOrNull() ?: return null
        if (!LandmarkAddress.isValid(lat, lng)) return null
        val acc = sp.getFloat("acc", 45f).takeIf { !it.isNaN() && it > 0f } ?: 45f
        Triple(lat, lng, acc)
    } catch (_: Throwable) {
        null
    }
}

internal fun MainViewModel.markFixHelper() {
    _lastFixAtMs.value = System.currentTimeMillis()
    _isUserLocationReal.value = true
}

internal fun MainViewModel.startFreshnessWatchdogHelper() {
    if (freshnessJob?.isActive == true) return
    freshnessJob = viewModelScope.launch {
        while (true) {
            delay(5_000L)
            val ctx = appContext
            val fineOk = ctx != null && ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val coarseOk = ctx != null && ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val lm = ctx?.getSystemService(android.content.Context.LOCATION_SERVICE) as? android.location.LocationManager
            val providerOn = lm != null && (
                runCatching { lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) }.getOrDefault(false) ||
                    runCatching { lm.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)
                )
            if (ctx != null && (!fineOk && !coarseOk || !providerOn)) {
                if (!_isManualLocationSet.value && _isUserLocationReal.value) {
                    _isUserLocationReal.value = false
                }
                continue
            }
            val limit = if (navTrackingJob?.isActive == true) 45_000L else 120_000L
            if (!_isManualLocationSet.value && _isUserLocationReal.value && _lastFixAtMs.value > 0L &&
                System.currentTimeMillis() - _lastFixAtMs.value > limit
            ) {
                // نُبقي آخر موقع موثق ظاهراً على الخريطة مع تخفيض الدقة بدل إخفاء النقطة الزرقاء عند السكون أو وضع الطيران
                if (_userLocationAccuracyM.value < 120f) {
                    _userLocationAccuracyM.value = 120f
                }
            }
        }
    }
}

internal fun MainViewModel.openInAppMapHelper(
    latitude: Double,
    longitude: Double,
    label: String = "موقع مشارك",
    startNavigation: Boolean = false
) {
    if (!LandmarkAddress.isValid(latitude, longitude)) {
        triggerToast("⚠️ تعذر قراءة إحداثيات الموقع")
        return
    }
    pendingMapFocusPoint = NavWaypoint(
        name = label.ifBlank { "موقع مشارك" },
        latitude = latitude,
        longitude = longitude
    )
    pendingMapAutoNavigate = startNavigation
    selectedProvider = null
    selectedStore = null
    selectedProperty = null
    selectedJob = null
    navigateToScreen(AppScreens.MAP_VIEW)
}

internal fun MainViewModel.updateUserLocationHelper(lat: Double, lng: Double) {
    _userLatitude.value = lat
    _userLongitude.value = lng
    if (!_isManualLocationSet.value && LandmarkAddress.isValid(lat, lng)) {
        appContext?.let { ctx ->
            persistLastValidLocation(ctx, lat, lng, _userLocationAccuracyM.value.takeIf { it < 10_000f } ?: 35f)
            try {
                CoverageLog.sample(ctx, lat, lng, com.example.NetworkUtils.hasInternetTransport(ctx))
            } catch (ignoredErr: Throwable) { com.example.utils.SafeLog.warnHandled("MainViewModelLocationDelegates", ignoredErr) }
        }
    }
}

internal fun MainViewModel.setManualUserLocationHelper(lat: Double, lng: Double) {
    if (!LandmarkAddress.isValid(lat, lng)) return
    _isManualLocationSet.value = true
    _userLatitude.value = lat
    _userLongitude.value = lng
    _userLocationAccuracyM.value = 5f
    markFixHelper()
}

internal fun MainViewModel.clearManualUserLocationHelper() {
    _isManualLocationSet.value = false
}

internal fun MainViewModel.startLocationUpdatesHelper() {
    val ctx = appContext ?: return
    try {
        val fine = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) return

        val eco = MapPowerDataPrefs.isEcoMode(ctx)
        val fusedClient = LocationServices.getFusedLocationProviderClient(ctx)

        // 1) جلب فوري من الكاش المحلي ثم من LocationManager حتى تظهر نقطة المستخدم الزرقاء لحظة فتح الخريطة أو في وضع الطيران
        if (!_isManualLocationSet.value) {
            restoreCachedLocation(ctx)?.let { (cLat, cLng, cAcc) ->
                _userLatitude.value = cLat
                _userLongitude.value = cLng
                _userLocationAccuracyM.value = cAcc
                _isUserLocationReal.value = true
            }
        }

        val locMgr = ctx.getSystemService(android.content.Context.LOCATION_SERVICE) as? android.location.LocationManager
        if (locMgr != null && !_isManualLocationSet.value) {
            try {
                val gps = locMgr.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER)
                val net = locMgr.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER)
                val passive = runCatching { locMgr.getLastKnownLocation(android.location.LocationManager.PASSIVE_PROVIDER) }.getOrNull()
                val best = listOfNotNull(gps, net, passive).maxByOrNull { it.time }
                if (best != null && LandmarkAddress.isValid(best.latitude, best.longitude)) {
                    val acc = if (best.hasAccuracy()) best.accuracy else 30f
                    _userLocationAccuracyM.value = acc
                    updateUserLocation(best.latitude, best.longitude)
                    markFixHelper()
                }
            } catch (ignoredErr: SecurityException) { com.example.utils.SafeLog.warnHandled("MainViewModelLocationDelegates", ignoredErr) }
        }

        fusedClient.lastLocation.addOnSuccessListener { loc ->
            if (loc == null || _isManualLocationSet.value) return@addOnSuccessListener
            val isMock = if (Build.VERSION.SDK_INT >= 31) loc.isMock else @Suppress("DEPRECATION") loc.isFromMockProvider
            val allowMock = com.example.BuildConfig.DEBUG
            if ((!isMock || allowMock) && LandmarkAddress.isValid(loc.latitude, loc.longitude)) {
                _userLocationAccuracyM.value = if (loc.hasAccuracy()) loc.accuracy else 25f
                updateUserLocation(loc.latitude, loc.longitude)
                markFixHelper()
            }
        }

        val intervalMs = if (eco) 12_000L else 5_000L
        val minDistM = if (eco) 15f else 6f
        val priority = if (eco) Priority.PRIORITY_BALANCED_POWER_ACCURACY else Priority.PRIORITY_HIGH_ACCURACY

        val request = LocationRequest.Builder(priority, intervalMs)
            .setMinUpdateIntervalMillis(if (eco) 6_000L else 2_500L)
            .setMinUpdateDistanceMeters(minDistM)
            .setWaitForAccurateLocation(false)
            .build()

        val cb = locationCallback ?: object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                if (navTrackingJob?.isActive == true || _isManualLocationSet.value) return
                val loc = result.lastLocation ?: return
                val isMock = if (Build.VERSION.SDK_INT >= 31) loc.isMock else @Suppress("DEPRECATION") loc.isFromMockProvider
                val allowMock = com.example.BuildConfig.DEBUG
                if ((!isMock || allowMock) && LandmarkAddress.isValid(loc.latitude, loc.longitude)) {
                    _userLocationAccuracyM.value = if (loc.hasAccuracy()) loc.accuracy else 20f
                    updateUserLocation(loc.latitude, loc.longitude)
                    markFixHelper()
                }
            }
        }.also { locationCallback = it }
        fusedClient.requestLocationUpdates(request, cb, Looper.getMainLooper())
            .addOnSuccessListener { _isGpsTrackingActive.value = true }
            .addOnFailureListener { _isGpsTrackingActive.value = false }

        // 2) مستمع GPS_PROVIDER مباشر لضمان العمل الكامل في وضع الطيران بدون إنترنت
        if (locMgr != null && fine && runCatching { locMgr.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
            if (gpsLocationListener == null) {
                val gListener = object : android.location.LocationListener {
                    override fun onLocationChanged(loc: android.location.Location) {
                        if (navTrackingJob?.isActive == true || _isManualLocationSet.value) return
                        if (LandmarkAddress.isValid(loc.latitude, loc.longitude)) {
                            _userLocationAccuracyM.value = if (loc.hasAccuracy()) loc.accuracy else 20f
                            updateUserLocation(loc.latitude, loc.longitude)
                            markFixHelper()
                        }
                    }
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {}
                }.also { gpsLocationListener = it }
                try {
                    locMgr.requestLocationUpdates(
                        android.location.LocationManager.GPS_PROVIDER,
                        intervalMs,
                        minDistM,
                        gListener,
                        Looper.getMainLooper()
                    )
                    _isGpsTrackingActive.value = true
                } catch (ignoredErr: SecurityException) { com.example.utils.SafeLog.warnHandled("MainViewModelLocationDelegates", ignoredErr) }
            }
        }
        startFreshnessWatchdogHelper()
    } catch (e: Exception) {
        _isGpsTrackingActive.value = false
        com.example.utils.SafeLog.error("MainViewModel", "Location updates error: ", e)
    }
}

internal fun MainViewModel.stopLocationUpdatesHelper() {
    val ctx = appContext
    val cb = locationCallback
    if (ctx != null && cb != null) {
        try {
            LocationServices.getFusedLocationProviderClient(ctx).removeLocationUpdates(cb)
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("MainViewModelLocationDelegates", ignoredErr) }
    }
    val gl = gpsLocationListener
    if (ctx != null && gl != null) {
        try {
            val locMgr = ctx.getSystemService(android.content.Context.LOCATION_SERVICE) as? android.location.LocationManager
            locMgr?.removeUpdates(gl)
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("MainViewModelLocationDelegates", ignoredErr) }
        gpsLocationListener = null
    }
    _isGpsTrackingActive.value = false
}

internal fun MainViewModel.startNavigationTrackingHelper() {
    if (navTrackingJob?.isActive == true) return
    startFreshnessWatchdogHelper()
    val eco = appContext?.let { MapPowerDataPrefs.isEcoMode(it) } == true
    navTrackingJob = viewModelScope.launch {
        try {
            locationService.locationUpdates(
                intervalMs = if (eco) 2_500L else 1_500L,
                maxAccuracyM = 120f,
                minDistanceMeters = if (eco) 5f else 3f
            ).collect { c ->
                _isManualLocationSet.value = false
                updateUserLocation(c.latitude, c.longitude)
                _userLocationAccuracyM.value = c.accuracyMeters
                markFixHelper()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            com.example.utils.SafeLog.error("MainViewModel", "Navigation tracking error: ", e)
        }
    }
}

internal fun MainViewModel.stopNavigationTrackingHelper() {
    navTrackingJob?.cancel()
    navTrackingJob = null
}

internal fun MainViewModel.enqueueSosHelper(
    lat: Double,
    lng: Double,
    accuracyM: Float?,
    message: String
): Boolean {
    if (lat.isNaN() || lng.isNaN() || (lat == 0.0 && lng == 0.0)) return false
    return try {
        val data = mutableMapOf<String, Any>(
            "lat" to lat,
            "lng" to lng,
            "message" to message,
            "createdAt" to System.currentTimeMillis(),
            "status" to "OPEN",
            "uid" to (auth.currentUser?.uid ?: ""),
            "phone" to (auth.currentUser?.phoneNumber ?: currentUserPhone.value)
        )
        if (accuracyM != null && accuracyM < Float.MAX_VALUE) {
            data["accuracyM"] = accuracyM.toDouble()
        }
        offlineQueueManager.addToQueue(
            OfflineRequest(
                type = "SOS",
                priority = 1,
                data = data
            )
        )
        true
    } catch (e: Exception) {
        com.example.utils.SafeLog.error("MainViewModel", "Failed to enqueue SOS: ", e)
        false
    }
}
