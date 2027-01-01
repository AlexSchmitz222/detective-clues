// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LayDownTest {
    private var watch = LayDown()
    private var now = 0L
    /** The angle to the table at each time it was noticed. */
    private val laid = mutableListOf<Double>()
    private val picked = mutableListOf<Double>()
    private val random = Random(1)

    /** Moves the phone from one angle to the table to another, with the unrest of a hand. */
    private fun move(from: Double, to: Double, millis: Long, up: Boolean = true, unrest: Double = 0.4, step: Long = 20) {
        val start = now
        while (now < start + millis) {
            val angle = from + (to - from) * (now - start) / millis
            fun noise() = (random.nextDouble() * 2 - 1) * unrest
            val z = 9.81 * cos(angle * PI / 180)
            when (watch.sample(now, noise(), 9.81 * sin(angle * PI / 180) + noise(), (if (up) z else -z) + noise())) {
                LayDown.Move.DOWN -> laid += angle
                LayDown.Move.UP -> picked += angle
                null -> Unit
            }
            now += step
        }
    }

    private fun hold(angle: Double, millis: Long, up: Boolean = true, unrest: Double = 0.4, step: Long = 20) = move(angle, angle, millis, up, unrest, step)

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
        repeat(20) { assertNull(watch.sample(now, 0.0, 0.0, 0.3)); now += 20 }
        assertEquals(0, laid.size)
    }

    @Test fun `picked up`() {
        hold(50.0, 1000); move(50.0, 0.0, 600); hold(0.0, 5000)
        for (millis in listOf(300L, 600L, 1500L)) for (angle in listOf(45.0, 60.0, 85.0)) for (step in listOf(20L, 60L)) {
            laid.clear(); picked.clear()
            move(0.0, angle, millis, step = step)
            hold(angle, 600, step = step)
            assertEquals(1, picked.size, "$millis ms to $angle degrees")
            assertTrue(picked.single() >= 38)
            hold(angle, 10_000)
            move(angle, 0.0, 600); hold(0.0, 1000)
            assertEquals(1 to 1, picked.size to laid.size)
        }
    }

    @Test fun `touched on the table is not picked up`() {
        hold(50.0, 500); move(50.0, 0.0, 500); picked.clear()
        repeat(20) {
            // Tapped, pushed, raised a little to look below it, and tipped up for a moment.
            hold(0.0, 60, unrest = 4.0); hold(0.0, 300); move(0.0, 28.0, 300); hold(28.0, 1000); move(28.0, 0.0, 300)
            move(0.0, 45.0, 150); move(45.0, 0.0, 150); hold(0.0, 500)
        }
        assertEquals(0, picked.size)
    }

    @Test fun `picked up with the screen to the floor`() {
        hold(50.0, 500); move(50.0, 0.0, 500); picked.clear()
        hold(0.0, 500, up = false); move(0.0, 60.0, 500, up = false); hold(60.0, 2000, up = false)
        assertEquals(0, picked.size)
        // Turned to the face.
        move(60.0, 90.0, 300, up = false); move(90.0, 60.0, 300); hold(60.0, 500)
        assertEquals(1, picked.size)
    }

    @Test fun `with an angle of one's own`() {
        for (angle in listOf(LayDown.ANGLES.first, 18, 40, LayDown.ANGLES.last)) for (millis in listOf(300L, 1000L)) {
            watch = LayDown(angle); laid.clear(); picked.clear()
            hold(85.0, 1000); hold(angle + 10.0, 3000)
            assertEquals(0, laid.size, "held above $angle degrees")
            move(angle + 10.0, 0.0, millis); hold(0.0, 1000)
            assertEquals(1, laid.size)
            // Slower, it is noticed close to the angle.
            if (millis == 1000L) assertTrue(laid.single() in angle - 8.0..angle + 3.0, "$angle: ${laid.single()}")
            move(0.0, 85.0, 600); hold(85.0, 500)
            assertEquals(2, picked.size, "picked up with $angle degrees")
        }
    }

    @Test fun `shown from an angle of one's own`() {
        for ((hide, show) in listOf(25 to 30, 25 to 60, 10 to 15, 60 to 75, 20 to 32)) {
            watch = LayDown(hide, show); laid.clear(); picked.clear()
            hold(85.0, 1000); move(85.0, 0.0, 600); hold(0.0, 500); laid.clear(); picked.clear()
            move(0.0, show - 3.0, 600); hold(show - 3.0, 3000, unrest = 0.1)
            assertEquals(0, picked.size, "held below $show degrees")
            move(show - 3.0, show + 3.0, 100); hold(show + 3.0, 600, unrest = 0.1)
            assertEquals(1, picked.size, "held above $show degrees")
            // What is shown can be covered again at once, also if both angles are close together.
            laid.clear(); move(show + 3.0, 0.0, 600)
            assertEquals(1, laid.size, "$hide and $show")
        }
    }

    @Test fun `the angle for showing fits to the one for covering`() {
        assertEquals(LayDown.ANGLE + 13, LayDown.showFrom(LayDown.ANGLE, null))
        assertEquals(40, LayDown.showFrom(25, 40))
        assertEquals(30, LayDown.showFrom(25, 12))
        assertEquals(LayDown.SHOW_ANGLES.last, LayDown.showFrom(25, 90))
        for (hide in LayDown.ANGLES) for (chosen in listOf(null, 0, 90)) assertTrue(LayDown.showFrom(hide, chosen) in hide + LayDown.GAP_TO_SHOW..LayDown.SHOW_ANGLES.last)
    }

    @Test fun `tells the angle`() {
        assertNull(watch.angle)
        for (angle in listOf(0.0, 25.0, 60.0, 90.0)) { hold(angle, 1000, unrest = 0.0); assertEquals(angle, watch.angle!!, 0.5) }
        hold(30.0, 1000, up = false, unrest = 0.0)
        assertEquals(30.0, watch.angle!!, 0.5)
    }

    @Test fun `in the hand from the start`() {
        hold(50.0, 5000)
        assertEquals(1, picked.size)
    }
}
