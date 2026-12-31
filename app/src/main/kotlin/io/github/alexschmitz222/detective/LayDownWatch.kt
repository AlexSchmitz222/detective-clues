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
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.alexschmitz222.detective.core.LayDown

private fun Context.accelerometer(): Sensor? = getSystemService(SensorManager::class.java).getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

/** Whether this device can tell that it is laid down. */
fun Context.noticesLayingDown(): Boolean = accelerometer() != null

/** Calls [onLaidDown] when the phone is laid down, as long as this is on the screen. */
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
        context.accelerometer()?.let { sensors.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onPauseOrDispose { sensors.unregisterListener(listener) }
    }
}
