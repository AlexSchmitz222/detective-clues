// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

/** One paw print: its middle, and how far it is turned clockwise from pointing up. */
data class Paw(val x: Float, val y: Float, val degrees: Float)

/** The way a cat took through the dark. */
object Prowl {
    /** How many short pieces the curve is measured in. */
    private const val PIECES = 400

    /** Beside the way, as a share of a step: left and right paws take turns. */
    private const val STRADDLE = 0.3f

    /**
     * The prints from the bottom edge of a room of [width] and [height] to the cat at [catX], [catY], one every [step]. It came in
     * on the other side of the room, went up and turned towards its place. The last print is at least [room] away from the cat.
     */
    fun paws(width: Float, height: Float, catX: Float, catY: Float, step: Float, room: Float): List<Paw> {
        val startX = width - catX
        fun x(t: Float) = (1 - t * t) * startX + t * t * catX
        fun y(t: Float) = (1 - t) * (1 - t) * height + (1 - (1 - t) * (1 - t)) * catY
        val paws = mutableListOf<Paw>()
        var gone = 0f
        for (piece in 1..PIECES) {
            val t = piece.toFloat() / PIECES
            val before = (piece - 1f) / PIECES
            val dx = x(t) - x(before)
            val dy = y(t) - y(before)
            val length = hypot(dx, dy)
            gone += length
            if (hypot(catX - x(t), catY - y(t)) < room) break
            if (length == 0f || gone < step) continue
            gone -= step
            val side = if (paws.size % 2 == 0) STRADDLE * step else -STRADDLE * step
            paws += Paw(x(t) - dy / length * side, y(t) + dx / length * side, (atan2(dy, dx) * 180 / PI).toFloat() + 90f)
        }
        return paws
    }
}
