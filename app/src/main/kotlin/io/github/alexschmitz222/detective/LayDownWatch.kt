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

/**
 * Calls [onMove] when the phone is on its way down to the table, below the angle [hideBelow], or was picked up and is held from
 * [showFrom] on, as long as this is on the screen. [onAngle] gets the angle all the time.
 */
@Composable
fun LayDownWatch(hideBelow: Int, showFrom: Int, onAngle: (Double) -> Unit = {}, onMove: (LayDown.Move) -> Unit) {
    val context = LocalContext.current
    val current by rememberUpdatedState(onMove)
    val telling by rememberUpdatedState(onAngle)
    LifecycleResumeEffect(hideBelow, showFrom) {
        val sensors = context.getSystemService(SensorManager::class.java)
        val rule = LayDown(hideBelow, showFrom)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val (x, y, z) = event.values
                rule.sample(event.timestamp / 1_000_000, x.toDouble(), y.toDouble(), z.toDouble())?.let { current(it) }
                rule.angle?.let { telling(it) }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        context.accelerometer()?.let { sensors.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
        onPauseOrDispose { sensors.unregisterListener(listener) }
    }
}

/** Covers the notes when the phone is laid down and shows them when it is picked up, as the user has chosen. */
@Composable
fun AutoHide(settings: AppSettings, onDone: () -> Unit) {
    if (!settings.autoHide || settings.hidden && !(settings.autoShow && settings.hiddenByLaying)) return
    LayDownWatch(settings.hideAngle, settings.showAngle) { move ->
        val hide = move == LayDown.Move.DOWN
        if (hide != settings.hidden) {
            settings.hide(hide, byLaying = true)
            onDone()
        }
    }
}
