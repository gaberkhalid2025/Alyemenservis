package com.example.utils

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

class BearingTracker {
    private var prevLat = Double.NaN
    private var prevLng = Double.NaN
    var currentBearing: Float = 0f
        private set

    fun update(lat: Double, lng: Double, gpsBearing: Float? = null, speedMps: Float = 0f): Float {
        if (gpsBearing != null && !gpsBearing.isNaN() && speedMps >= 1.5f) {
            currentBearing = smooth(currentBearing, gpsBearing)
            prevLat = lat
            prevLng = lng
            return currentBearing
        }
        if (!prevLat.isNaN() && HaversinePrecisionNavigator.calculateDistance(prevLat, prevLng, lat, lng) >= 4.0) {
            val raw = bearing(prevLat, prevLng, lat, lng)
            currentBearing = smooth(currentBearing, raw)
            prevLat = lat
            prevLng = lng
        } else if (prevLat.isNaN()) {
            prevLat = lat
            prevLng = lng
        }
        return currentBearing
    }

    private fun smooth(old: Float, neu: Float): Float {
        var diff = ((neu - old + 540f) % 360f) - 180f
        if (diff < -180f) diff += 360f
        return ((old + diff * 0.35f) + 360f) % 360f
    }

    private fun bearing(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Float {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dl = Math.toRadians(lng2 - lng1)
        val y = sin(dl) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dl)
        return ((Math.toDegrees(atan2(y, x)).toFloat()) + 360f) % 360f
    }
}
