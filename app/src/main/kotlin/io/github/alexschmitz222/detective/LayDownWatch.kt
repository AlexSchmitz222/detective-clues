// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.alexschmitz222.detective.core.LayDown

private fun Context.accelerometer(): Sensor? = getSystemService(SensorManager::class.java).getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

/** A short vibration when something is done without looking, if the user wants it. */
@Composable
fun rememberTick(settings: AppSettings): () -> Unit {
    val haptic = LocalHapticFeedback.current
    return { if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.Confirm) }
}

/** Whether this device can tell that it is laid down. */
fun Context.noticesLayingDown(): Boolean = accelerometer() != null

/** Calls [onLaidDown] as soon as the phone is on its way down to the table, as long as this is on the screen. */
@Composable
fun LayDownWatch(onLaidDown: () -> Unit) {
    val context = LocalContext.current
    val current by rememberUpdatedState(onLaidDown)
    LifecycleResumeEffect(Unit) {
        val sensors = context.getSystemService(SensorManager::class.java)
        val rule = LayDown()
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val (x, y, z) = event.values
                if (rule.sample(event.timestamp / 1_000_000, x.toDouble(), y.toDouble(), z.toDouble())) current()
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        context.accelerometer()?.let { sensors.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
        onPauseOrDispose { sensors.unregisterListener(listener) }
    }
}
