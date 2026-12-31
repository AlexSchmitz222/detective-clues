// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Notices that the phone is laid down, from its acceleration in m/s² along its width, its height and out of the screen.
 * It counts once: only after the phone was lifted can it be laid down again. If it is lying when the watch begins, nothing
 * happens, so whoever opens the notes on the table can read them.
 */
class LayDown {
    private var lifted = false
    private var flatSince: Long? = null

    /** True at the moment the phone has been lying still for [STILL] milliseconds, with the screen up or down. */
    fun sample(millis: Long, x: Double, y: Double, z: Double): Boolean {
        val force = sqrt(x * x + y * y + z * z)
        // While it is moved, the force is not that of gravity, and its direction says nothing.
        val steady = abs(force - GRAVITY) < TOLERANCE
        val upright = if (force == 0.0) 0.0 else abs(z) / force
        if (steady && upright < LIFTED) lifted = true
        if (!steady || upright < FLAT) {
            flatSince = null
            return false
        }
        val since = flatSince ?: millis.also { flatSince = it }
        if (!lifted || millis - since < STILL) return false
        lifted = false
        return true
    }

    private companion object {
        const val GRAVITY = 9.81
        const val TOLERANCE = 1.0
        const val STILL = 1000L

        /** The cosine of the angle to the table: flat up to 8 degrees, lifted from 20 degrees on. In between nothing changes. */
        const val FLAT = 0.990
        const val LIFTED = 0.940
    }
}
