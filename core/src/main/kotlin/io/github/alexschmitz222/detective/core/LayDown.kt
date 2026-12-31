// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sqrt

/**
 * Notices that the phone is being laid down, from its acceleration in m/s² along its width, its height and out of the screen.
 * It says so on the way, as soon as the phone leans further back than anyone holds it to read, so that nobody sees the notes when
 * it reaches the table. It counts once: only after the phone was lifted can it be laid down again. If it is lying when the watch
 * begins, nothing happens, so whoever opens the notes on the table can read them.
 */
class LayDown {
    private var lifted = false
    private var last: Long? = null
    private var x = 0.0
    private var y = 0.0
    private var z = 0.0

    /** True at the moment the phone is laid down, with the screen up or down. */
    fun sample(millis: Long, x: Double, y: Double, z: Double): Boolean {
        smooth(millis, x, y, z)
        val force = sqrt(this.x * this.x + this.y * this.y + this.z * this.z)
        // Falling or thrown: the rest says nothing about where down is.
        if (force < WEAK) return false
        val flat = abs(this.z) / force
        if (flat < LIFTED) lifted = true
        if (!lifted || flat < LEANING) return false
        lifted = false
        return true
    }

    /** A tap or a jolt is over in a moment and must not look like another direction. */
    private fun smooth(millis: Long, x: Double, y: Double, z: Double) {
        val passed = last?.let { millis - it }
        last = millis
        val share = if (passed == null || passed > GAP) 1.0 else passed.coerceAtLeast(0) / (passed.coerceAtLeast(0) + SMOOTHING)
        this.x += share * (x - this.x)
        this.y += share * (y - this.y)
        this.z += share * (z - this.z)
    }

    private companion object {
        /** In milliseconds; the notes are covered later by about as much. */
        const val SMOOTHING = 60.0
        /** After a pause as long as this, what was before counts no more. */
        const val GAP = 1000L
        const val WEAK = 3.0

        /** The cosine of the angle to the table: laid down below 25 degrees, lifted above 32. In between nothing changes. */
        val LEANING = cos(25 * kotlin.math.PI / 180)
        val LIFTED = cos(32 * kotlin.math.PI / 180)
    }
}
