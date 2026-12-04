package com.example.utils

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat

sealed interface LocationStatus {
    data object NoPermission : LocationStatus
    data object ProviderOff : LocationStatus
    data object Searching : LocationStatus
    data class Weak(val accuracyM: Int) : LocationStatus
    data class Good(val accuracyM: Int) : LocationStatus
}

object LocationHealth {
    const val GOOD_MAX_ACCURACY_M = 100f
    const val MAX_DISPLAY_AGE_MS = 120_000L

    fun evaluate(context: Context, last: Location?): LocationStatus {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return LocationStatus.NoPermission

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val anyOn = lm != null && (
            runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false) ||
                runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)
            )
        if (!anyOn) return LocationStatus.ProviderOff

        if (last == null) return LocationStatus.Searching
        val age = System.currentTimeMillis() - last.time
        if (age > MAX_DISPLAY_AGE_MS) return LocationStatus.Searching
        val acc = if (last.hasAccuracy()) last.accuracy.toInt() else 999
        return if (acc <= GOOD_MAX_ACCURACY_M) LocationStatus.Good(acc) else LocationStatus.Weak(acc)
    }

    fun evaluateFromState(
        context: Context,
        hasRealLocation: Boolean,
        accuracyM: Float,
        lastFixAtMs: Long
    ): LocationStatus {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return LocationStatus.NoPermission

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val anyOn = lm != null && (
            runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false) ||
                runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)
            )
        if (!anyOn) return LocationStatus.ProviderOff

        if (!hasRealLocation) return LocationStatus.Searching
        if (lastFixAtMs > 0L && (System.currentTimeMillis() - lastFixAtMs) > MAX_DISPLAY_AGE_MS) {
            return LocationStatus.Searching
        }
        val acc = if (accuracyM < Float.MAX_VALUE && !accuracyM.isNaN()) accuracyM.toInt() else 999
        return if (acc <= GOOD_MAX_ACCURACY_M) LocationStatus.Good(acc) else LocationStatus.Weak(acc)
    }
}
