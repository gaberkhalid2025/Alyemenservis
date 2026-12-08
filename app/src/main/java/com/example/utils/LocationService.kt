package com.example.utils

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.*

/**
 * 📍 LocationCoordinates - Data model holding geo coordinates with metadata
 */
data class LocationCoordinates(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float = 0f,
    val isMock: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * 🛰️ LocationPermissionState - Permission statuses for GPS
 */
enum class LocationPermissionState {
    GRANTED_FINE,
    GRANTED_COARSE,
    DENIED,
    GPS_DISABLED
}

/**
 * 🌐 LocationResult - Sealed class representing location acquisition result
 */
sealed class LocationResult {
    data class Success(val coordinates: LocationCoordinates) : LocationResult()
    data class Error(val message: String, val cause: Throwable? = null) : LocationResult()
    object PermissionDenied : LocationResult()
    object GpsDisabled : LocationResult()
}

/**
 * 🧭 LocationService
 * Professional location provider service handling GPS coordinates, permission checks,
 * fallback mechanism (Default Sana'a / Yemen coordinates), and distance calculations.
 */
class LocationService(
    private val context: Context,
    private val fusedClient: FusedLocationProviderClient? = null,
    private val customLocationManager: LocationManager? = null
) {
    private val locationManager: LocationManager by lazy {
        customLocationManager ?: (context.getSystemService(Context.LOCATION_SERVICE) as LocationManager)
    }

    private val client: FusedLocationProviderClient by lazy {
        fusedClient ?: LocationServices.getFusedLocationProviderClient(context)
    }

    companion object {
        // Default Yemen coordinates reference NavConfig
        const val DEFAULT_YEMEN_LAT = NavConfig.DEFAULT_YEMEN_LAT
        const val DEFAULT_YEMEN_LNG = NavConfig.DEFAULT_YEMEN_LNG
        const val EARTH_RADIUS_KM = 6371.0
    }

    /**
     * Check current GPS permission status
     */
    fun checkPermissionState(): LocationPermissionState {
        val hasFine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val hasCoarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) {
            return LocationPermissionState.DENIED
        }

        if (!isGpsEnabled()) {
            return LocationPermissionState.GPS_DISABLED
        }

        return if (hasFine) LocationPermissionState.GRANTED_FINE else LocationPermissionState.GRANTED_COARSE
    }

    /**
     * Checks if GPS provider or Network provider is active
     */
    fun isGpsEnabled(): Boolean {
        return try {
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Fetch current device coordinates with permission awareness and graceful fallbacks
     */
    @SuppressLint("MissingPermission")
    suspend fun getCurrentCoordinates(useHighAccuracy: Boolean = true): LocationResult {
        val permissionState = checkPermissionState()
        if (permissionState == LocationPermissionState.DENIED) {
            return LocationResult.PermissionDenied
        }
        if (permissionState == LocationPermissionState.GPS_DISABLED) {
            return LocationResult.GpsDisabled
        }

        return try {
            val priority = if (useHighAccuracy && permissionState == LocationPermissionState.GRANTED_FINE) {
                Priority.PRIORITY_HIGH_ACCURACY
            } else {
                Priority.PRIORITY_BALANCED_POWER_ACCURACY
            }

            val cts = CancellationTokenSource()
            val location: Location? = suspendCancellableCoroutine { continuation ->
                continuation.invokeOnCancellation { cts.cancel() }
                try {
                    val directExecutor = java.util.concurrent.Executor { command -> command.run() }
                    client.getCurrentLocation(priority, cts.token)
                        .addOnSuccessListener(directExecutor) { loc ->
                            if (continuation.isActive) continuation.resume(loc)
                        }
                        .addOnFailureListener(directExecutor) { _ ->
                            if (continuation.isActive) continuation.resume(null)
                        }
                } catch (e: SecurityException) {
                    if (continuation.isActive) continuation.resume(null)
                }
            }

            if (location != null) {
                LocationResult.Success(
                    LocationCoordinates(
                        latitude = location.latitude,
                        longitude = location.longitude,
                        accuracyMeters = location.accuracy,
                        timestamp = location.time
                    )
                )
            } else {
                // Fallback to last known location from LocationManager if available
                val lastKnown = getLastKnownLocationFromManager()
                if (lastKnown != null && System.currentTimeMillis() - lastKnown.time <= 60 * 60_000L) {
                    LocationResult.Success(
                        LocationCoordinates(
                            latitude = lastKnown.latitude,
                            longitude = lastKnown.longitude,
                            accuracyMeters = if (lastKnown.hasAccuracy()) lastKnown.accuracy else 35f,
                            timestamp = lastKnown.time
                        )
                    )
                } else if (lastKnown != null) {
                    // موقع قديم لكنه صالح كتقدير أولي ريثما تتوفر إشارة حديثة
                    LocationResult.Success(
                        LocationCoordinates(
                            latitude = lastKnown.latitude,
                            longitude = lastKnown.longitude,
                            accuracyMeters = 100f,
                            timestamp = lastKnown.time
                        )
                    )
                } else {
                    LocationResult.Error("تعذر تحديد موقعك حالياً. تأكد من تشغيل GPS ثم أعد المحاولة")
                }
            }
        } catch (e: SecurityException) {
            LocationResult.PermissionDenied
        } catch (e: Exception) {
            LocationResult.Error(e.message ?: "Failed to retrieve location", e)
        }
    }

    @SuppressLint("MissingPermission")
    private fun getLastKnownLocationFromManager(): Location? {
        return try {
            val gpsLoc = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            val netLoc = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            when {
                gpsLoc != null && netLoc != null -> if (gpsLoc.time > netLoc.time) gpsLoc else netLoc
                gpsLoc != null -> gpsLoc
                else -> netLoc
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * [إصلاح 17] تدفق مستمر لموقع GPS مع فلترة الدقة والمواقع الوهمية والقفزات
     */
    @SuppressLint("MissingPermission")
    fun locationUpdates(
        intervalMs: Long = 1500L,
        maxAccuracyM: Float = 120f,
        minDistanceMeters: Float = 3f
    ): kotlinx.coroutines.flow.Flow<LocationCoordinates> = kotlinx.coroutines.flow.callbackFlow {
        val permission = checkPermissionState()
        if (permission == LocationPermissionState.DENIED || permission == LocationPermissionState.GPS_DISABLED) {
            close()
            return@callbackFlow
        }

        // إرسال فوري لآخر موقع مسجل لظهور النقطة الزرقاء دون تأخير
        val initialLoc = getLastKnownLocationFromManager()
        if (initialLoc != null) {
            trySend(LocationCoordinates(
                latitude = initialLoc.latitude,
                longitude = initialLoc.longitude,
                accuracyMeters = if (initialLoc.hasAccuracy()) initialLoc.accuracy else 30f,
                timestamp = initialLoc.time
            ))
        }

        val request = com.google.android.gms.location.LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateIntervalMillis((intervalMs / 2).coerceAtLeast(800L))
            .setMinUpdateDistanceMeters(minDistanceMeters)
            .setWaitForAccurateLocation(false)
            .build()

        var last: Location? = null
        val kalman = LatLngKalman()
        val kalmanLock = Any()

        fun handleNewLocation(loc: Location) {
            val isMock = if (android.os.Build.VERSION.SDK_INT >= 31) loc.isMock else @Suppress("DEPRECATION") loc.isFromMockProvider
            if (isMock && !com.example.BuildConfig.DEBUG) return // تجاهل مواقع المحاكاة في الإنتاج فقط
            if (!LandmarkAddress.isValid(loc.latitude, loc.longitude)) return
            synchronized(kalmanLock) {
                val threshold = if (last == null) 180f else maxAccuracyM
                if (loc.hasAccuracy() && loc.accuracy > threshold) return
                val prev = last
                if (prev != null) {
                    val dt = (loc.time - prev.time) / 1000.0
                    if (dt > 0 && prev.distanceTo(loc) / dt > 70.0) return
                }
                last = loc
                val acc = if (loc.hasAccuracy()) loc.accuracy else 20f
                val (sLat, sLng) = kalman.update(loc.latitude, loc.longitude, acc, loc.time)
                trySend(
                    LocationCoordinates(
                        latitude = sLat,
                        longitude = sLng,
                        accuracyMeters = acc,
                        timestamp = loc.time
                    )
                )
            }
        }

        val callback = object : com.google.android.gms.location.LocationCallback() {
            override fun onLocationResult(result: com.google.android.gms.location.LocationResult) {
                val loc = result.lastLocation ?: return
                handleNewLocation(loc)
            }
        }
        client.requestLocationUpdates(request, callback, android.os.Looper.getMainLooper())

        var nativeGpsListener: android.location.LocationListener? = null
        if (permission == LocationPermissionState.GRANTED_FINE &&
            runCatching { locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
        ) {
            nativeGpsListener = object : android.location.LocationListener {
                override fun onLocationChanged(loc: Location) {
                    handleNewLocation(loc)
                }
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }
            try {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    intervalMs,
                    minDistanceMeters,
                    nativeGpsListener,
                    android.os.Looper.getMainLooper()
                )
            } catch (_: SecurityException) {
                nativeGpsListener = null
            }
        }

        awaitClose {
            client.removeLocationUpdates(callback)
            nativeGpsListener?.let { l ->
                runCatching { locationManager.removeUpdates(l) }
            }
        }
    }

    /**
     * Calculate precise Haversine distance in kilometers between two lat/lng coordinates
     */
    fun calculateHaversineDistanceKm(
        lat1: Double, lon1: Double,
        lat2: Double, lon2: Double
    ): Double {
        if (lat1 == 0.0 && lon1 == 0.0) return 0.0
        if (lat2 == 0.0 && lon2 == 0.0) return 0.0

        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_KM * c
    }
}
