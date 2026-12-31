// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LayDownTest {
    private val watch = LayDown()
    private var now = 0L
    /** The angle to the table at each time it was noticed. */
    private val laid = mutableListOf<Double>()
    private val random = Random(1)

    /** Moves the phone from one angle to the table to another, with the unrest of a hand. */
    private fun move(from: Double, to: Double, millis: Long, up: Boolean = true, unrest: Double = 0.4, step: Long = 20) {
        val start = now
        while (now < start + millis) {
            val angle = from + (to - from) * (now - start) / millis
            fun noise() = (random.nextDouble() * 2 - 1) * unrest
            val z = 9.81 * cos(angle * PI / 180)
            if (watch.sample(now, noise(), 9.81 * sin(angle * PI / 180) + noise(), (if (up) z else -z) + noise())) laid += angle
            now += step
        }
    }

    private fun hold(angle: Double, millis: Long, up: Boolean = true, unrest: Double = 0.4) = move(angle, angle, millis, up, unrest)

    @Test fun `noticed on the way down`() {
        for (millis in listOf(300L, 500L, 1000L, 2500L)) for (step in listOf(20L, 60L)) {
            laid.clear()
            hold(50.0, 1000)
            assertEquals(0, laid.size)
            move(50.0, 0.0, millis, step = step)
            assertEquals(1, laid.size, "$millis ms")
            assertTrue(laid.single() > 8, "in $millis ms noticed at ${laid.single()} degrees")
            // It counts once, however long it lies there.
            hold(0.0, 20_000)
            assertEquals(1, laid.size)
        }
    }

    @Test fun `with the screen down too`() {
        hold(50.0, 500); move(50.0, 90.0, 300); move(90.0, 0.0, 600, up = false)
        assertEquals(1, laid.size)
    }

    @Test fun `lying from the start`() {
        hold(0.0, 10_000)
        assertEquals(0, laid.size)
        move(0.0, 45.0, 500); move(45.0, 0.0, 500)
        assertEquals(1, laid.size)
    }

    @Test fun `held to read and tapped`() {
        for (angle in listOf(35.0, 45.0, 60.0, 80.0)) {
            hold(angle, 5000, unrest = 1.0)
            repeat(20) { hold(angle, 40, unrest = 4.0); hold(angle, 400) }
        }
        assertEquals(0, laid.size)
    }

    @Test fun `tapping on it while it lies`() {
        hold(50.0, 500); move(50.0, 0.0, 500)
        repeat(10) { hold(4.0, 120); hold(10.0, 60); hold(0.0, 60, unrest = 4.0); hold(0.0, 1500) }
        assertEquals(1, laid.size)
    }

    @Test fun `falling says nothing`() {
        hold(50.0, 500)
        repeat(20) { watch.sample(now, 0.0, 0.0, 0.3).let { if (it) laid += 0.0 }; now += 20 }
        assertEquals(0, laid.size)
    }
}
