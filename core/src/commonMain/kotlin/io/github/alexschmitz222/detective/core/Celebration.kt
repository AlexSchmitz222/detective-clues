// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** One piece shot from a horn at the bottom: where it starts, how fast and in which direction it leaves, when it goes off. */
class ConfettiPiece internal constructor(
    private val originX: Double, private val vx: Double, private val vy: Double, private val wobble: Double, private val spin: Double, private val delay: Double,
    /** Its width in pixels. */
    val size: Double,
    /** Chooses the colour: any number from 0 on. */
    val colour: Int,
) {
    /** Where the middle of the piece is, how far it has turned in degrees, and how clearly it is seen, from 0 to 1. */
    class Place(val x: Double, val y: Double, val turn: Double, val alpha: Double)

    /** Null before it is shot and after it is gone. [flutter] is how far it sways. */
    fun at(seconds: Double, width: Double, height: Double, flutter: Double): Place? {
        val t = seconds - delay
        if (t <= 0) return null
        // Thrown up with the start speed, pulled down by gravity, slowed sideways by the air; a flutter on top.
        val x = originX * width + vx * height * (1 - exp(-1.6 * t)) / 1.6 + sin(t * 5 + wobble * 3) * flutter * wobble
        val y = height - vy * height * t + 0.5 * GRAVITY * height * t * t
        val fade = ((Confetti.SECONDS - seconds) / 1.2).coerceIn(0.0, 1.0)
        return Place(x, y, spin * t * 360, fade).takeIf { y <= height * 1.05 && fade > 0 }
    }

    private companion object {
        const val GRAVITY = 1.35
    }
}

/** Confetti shot up from three horns at the bottom edge. */
object Confetti {
    const val SECONDS = 4.8
    private const val PIECES = 180

    fun pieces(random: Random = Random): List<ConfettiPiece> = List(PIECES) { number ->
        val (x, lean) = listOf(0.12 to 12.0, 0.5 to 0.0, 0.88 to -12.0)[number % 3]
        val angle = (lean + (random.nextDouble() * 2 - 1) * 24) * PI / 180
        val speed = 0.95 + random.nextDouble() * 0.75
        // Two bursts: the horns fire, then once more a moment later.
        val delay = (if (number < PIECES * 0.6) 0.0 else 0.9) + random.nextDouble() * 0.25
        ConfettiPiece(
            x, sin(angle) * speed * 0.55, cos(angle) * speed, random.nextDouble() * 2 - 1, 0.5 + random.nextDouble() * 2.5, delay,
            9 + random.nextDouble() * 10, random.nextInt(0, 1000),
        )
    }
}

/** A party-horn style pop and a rising little fanfare, synthesised here (no sound file, no licence to track). */
object Fanfare {
    const val RATE = 22050

    /** From -1 to 1, one after the other at [RATE]. */
    fun samples(): FloatArray {
        val out = FloatArray((RATE * 1.1).toInt())
        val random = Random(7)
        // The pop: a short burst of noise that dies away at once.
        for (i in 0 until (RATE * 0.12).toInt()) out[i] += ((random.nextDouble() * 2 - 1) * exp(-i / (RATE * 0.02)) * 0.7).toFloat()
        // The horn: C5 E5 G5 C6, the last note longer than the others.
        for ((pitch, start) in listOf(523.25 to 0.0, 659.25 to 0.11, 783.99 to 0.22, 1046.5 to 0.33)) {
            val from = (start * RATE).toInt()
            val last = pitch > 1000
            for (i in 0 until min(((if (last) 0.7 else 0.22) * RATE).toInt(), out.size - from)) {
                val t = i.toDouble() / RATE
                val envelope = min(1.0, i / (RATE * 0.01)) * exp(-t * if (last) 3.5 else 9.0)
                val tone = sin(2 * PI * pitch * t) + 0.35 * sin(4 * PI * pitch * t)
                out[from + i] += (tone * envelope * 0.3).toFloat()
            }
        }
        for (i in out.indices) out[i] = out[i].coerceIn(-1f, 1f) * LOUDNESS
        return out
    }

    private const val LOUDNESS = 0.6f
}
