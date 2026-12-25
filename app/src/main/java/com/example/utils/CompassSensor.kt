package com.example.utils

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * 🧭 اتجاه الجهاز بالدرجات (0 = شمال حقيقي، يزداد مع عقارب الساعة).
 * [إصلاح 18] بوصلة حقيقية باستخدام حساس تدوير الجهاز (Rotation Vector) مع حساب زاوية الميل المغناطيسي
 * ومواءمة محاور الشاشة عبر DisplayManager.
 */
@Composable
fun rememberHeadingDegrees(enabled: Boolean, lat: Double, lng: Double, cameraMode: Boolean = false): Float {
    val context = LocalContext.current
    var heading by remember { mutableFloatStateOf(0f) }
    val latNow by rememberUpdatedState(lat)
    val lngNow by rememberUpdatedState(lng)
    DisposableEffect(enabled, cameraMode) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (!enabled || sm == null || sensor == null) return@DisposableEffect onDispose { }
        val rot = FloatArray(9)
        val remapped = FloatArray(9)
        val orient = FloatArray(3)
        var smoothed = 0f
        var first = true
        var declination = 0f
        var declinationAt = 0L
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val now = System.currentTimeMillis()
                if (now - declinationAt > 60_000L) {                       // مرة كل دقيقة فقط
                    declination = GeomagneticField(latNow.toFloat(), lngNow.toFloat(), 0f, now).declination
                    declinationAt = now
                }
                SensorManager.getRotationMatrixFromVector(rot, e.values)
                val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
                val (axisX, axisY) = if (cameraMode) {
                    when (rotation) {
                        Surface.ROTATION_90 -> SensorManager.AXIS_Z to SensorManager.AXIS_MINUS_X
                        Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Z
                        Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Z to SensorManager.AXIS_X
                        else -> SensorManager.AXIS_X to SensorManager.AXIS_Z
                    }
                } else {
                    when (rotation) {
                        Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                        Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                        Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                        else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                    }
                }
                val matrix = if (cameraMode || rotation != Surface.ROTATION_0) {
                    SensorManager.remapCoordinateSystem(rot, axisX, axisY, remapped)
                    remapped
                } else {
                    rot
                }
                SensorManager.getOrientation(matrix, orient)
                val az = (Math.toDegrees(orient[0].toDouble()).toFloat() + declination + 360f) % 360f
                if (first) {
                    smoothed = az
                    first = false
                    heading = smoothed
                } else {
                    var d = az - smoothed
                    if (d > 180f) d -= 360f
                    if (d < -180f) d += 360f
                    smoothed = (smoothed + 0.15f * d + 360f) % 360f
                    val diff = kotlin.math.abs(smoothed - heading)
                    val angularDiff = minOf(diff, 360f - diff)
                    if (angularDiff >= 1.5f) {
                        heading = smoothed
                    }
                }
            }
            override fun onAccuracyChanged(s: Sensor?, accuracy: Int) {}
        }
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }
    return heading
}
