// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sqrt

/**
 * Notices that the phone is being laid down or picked up, from its acceleration in m/s² along its width, its height and out of the
 * screen. Laying down shows on the way, as soon as the phone leans further back than anyone holds it to read, so that nobody sees
 * the notes when it reaches the table. It counts once: only after the phone was lifted can it be laid down again. If it is lying
 * when the watch begins, nothing happens, so whoever opens the notes on the table can read them.
 * Picking up takes longer on purpose: the phone has to be held for a moment as one holds it to read.
 * [hideBelow] is the angle to the table in degrees below which it counts as laid down, [showFrom] the one from which on it counts as
 * held to read; how steep one holds it is a matter of habit.
 */
class LayDown(hideBelow: Int = ANGLE, showFrom: Int = showFrom(hideBelow, null)) {
    enum class Move { DOWN, UP }

    // The cosines of the angles. Between laid down and lifted nothing changes, so that an unsteady hand does not count twice.
    private val leaning = cosine(hideBelow)
    // Whoever sees the notes again must be able to cover them again, so lifting never takes more than that.
    private val lifting = cosine(minOf(hideBelow + 7, showFrom))
    private val upright = cosine(showFrom)

    /** Between the screen and the table in degrees, from 0 to 90; null as long as nothing is known. */
    var angle: Double? = null
        private set

    private var lifted = false
    /** Since when it is held to read; null if it is not. */
    private var heldSince: Long? = null
    private var pickedUp = false
    private var last: Long? = null
    private var x = 0.0
    private var y = 0.0
    private var z = 0.0

    /**
     * [Move.DOWN] at the moment the phone is laid down, with the screen up or down. [Move.UP] once it is held to read, for the first
     * time since the watch began or since it was laid down. Otherwise null.
     */
    fun sample(millis: Long, x: Double, y: Double, z: Double): Move? {
        smooth(millis, x, y, z)
        val force = sqrt(this.x * this.x + this.y * this.y + this.z * this.z)
        // Falling or thrown: the rest says nothing about where down is.
        if (force < WEAK) return null
        val flat = abs(this.z) / force
        angle = acos(flat.coerceAtMost(1.0)) * 180 / PI
        if (flat < lifting) lifted = true
        if (lifted && flat >= leaning) {
            lifted = false
            pickedUp = false
            heldSince = null
            return Move.DOWN
        }
        return Move.UP.takeIf { !pickedUp && held(millis, toRead = flat < upright && this.z / force > OVERHEAD) }?.also { pickedUp = true }
    }

    private fun held(millis: Long, toRead: Boolean): Boolean {
        if (!toRead) heldSince = null else if (heldSince == null) heldSince = millis
        return heldSince?.let { millis - it >= HOLDING } ?: false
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

    companion object {
        /** Below it nobody holds a phone to read, as far as is known. */
        const val ANGLE = 25
        /** What can be chosen: flatter, a phone in a thick case would not count as lying; steeper, hardly any hold would show the notes. */
        val ANGLES = 10..60
        /** The notes are shown again at least so much steeper than they are covered, or else they would flicker in an unsteady hand. */
        const val GAP_TO_SHOW = 5
        /** What can be chosen for showing them; further up, hardly anyone holds a phone at a table. */
        val SHOW_ANGLES = ANGLES.first + GAP_TO_SHOW..75

        /** From which angle on the notes are shown again: as [chosen], if that fits to [hideBelow]; without a choice a little above it. */
        fun showFrom(hideBelow: Int, chosen: Int?): Int = (chosen ?: (hideBelow + 13)).coerceIn(hideBelow + GAP_TO_SHOW, SHOW_ANGLES.last)

        /** In milliseconds; the notes are covered later by about as much. */
        private const val SMOOTHING = 60.0
        /** After a pause as long as this, what was before counts no more. */
        private const val GAP = 1000L
        private const val WEAK = 3.0
        /** In milliseconds; so long the phone is held before it counts as picked up. */
        private const val HOLDING = 250L

        private fun cosine(degrees: Int): Double = cos(degrees * PI / 180)
        /** A little beyond upright. Further on, the screen looks to the floor. */
        private val OVERHEAD = cosine(105)
    }
}
