package com.qingke.timetable.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import kotlin.math.abs

/**
 * Holds a State<Offset> via staticCompositionLocalOf so reading `LocalLiquidTilt.current.value`
 * inside `drawBehind` / `Canvas` ONLY invalidates the Draw Phase — NEVER triggering
 * Composition or Layout passes!
 */
private val ZeroTiltState: State<Offset> = mutableStateOf(Offset.Zero)
val LocalLiquidTilt = staticCompositionLocalOf<State<Offset>> { ZeroTiltState }
val LocalGlassIntensity = staticCompositionLocalOf { 0.78f }

@Composable
fun rememberDeviceTiltState(enabled: Boolean): State<Offset> {
    val context = LocalContext.current
    val tiltState = remember { mutableStateOf(Offset.Zero) }

    DisposableEffect(context, enabled) {
        if (!enabled) {
            tiltState.value = Offset.Zero
            return@DisposableEffect onDispose {}
        }

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (sensorManager == null || sensor == null) {
            return@DisposableEffect onDispose {}
        }

        var smoothX = 0f
        var smoothY = 0f
        var lastPublishedX = 0f
        var lastPublishedY = 0f
        val alpha = 0.14f
        val deadzone = 0.025f // Ignore tiny hand jitter so idle screens stay at 0% redraw

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val targetX = (-event.values[0] / 4.5f).coerceIn(-1f, 1f)
                val targetY = ((event.values[1] - 4.5f) / 4.5f).coerceIn(-1f, 1f)
                smoothX += alpha * (targetX - smoothX)
                smoothY += alpha * (targetY - smoothY)

                if (abs(smoothX - lastPublishedX) >= deadzone || abs(smoothY - lastPublishedY) >= deadzone) {
                    lastPublishedX = smoothX
                    lastPublishedY = smoothY
                    tiltState.value = Offset(smoothX, smoothY)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        // SENSOR_DELAY_NORMAL (~5Hz–10Hz) is gentle on CPU/battery while smooth for rim sheen
        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)

        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    return tiltState
}
