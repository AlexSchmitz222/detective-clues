// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals

class LayDownTest {
    private val watch = LayDown()
    private var now = 0L
    private var laid = 0

    /** Holds the phone at this [angle] to the table for a while. */
    private fun hold(angle: Double, millis: Long, up: Boolean = true, force: Double = 9.81) {
        val radians = angle * kotlin.math.PI / 180
        val end = now + millis
        while (now < end) {
            val z = force * cos(radians)
            if (watch.sample(now, 0.0, force * sin(radians), if (up) z else -z)) laid++
            now += 60
        }
    }

    @Test fun `laid down after it was held`() {
        hold(50.0, 2000); assertEquals(0, laid)
        hold(1.0, 900); assertEquals(0, laid)
        hold(1.0, 300); assertEquals(1, laid)
        // It counts once, however long it lies there.
        hold(1.0, 60_000); assertEquals(1, laid)
    }

    @Test fun `with the screen down too`() {
        hold(50.0, 500); hold(2.0, 1500, up = false)
        assertEquals(1, laid)
    }

    @Test fun `lying from the start`() {
        hold(0.0, 10_000)
        assertEquals(0, laid)
        hold(45.0, 500); hold(0.0, 1500)
        assertEquals(1, laid)
    }

    @Test fun `tapping on it while it lies`() {
        hold(50.0, 500); hold(0.0, 1500)
        repeat(10) { hold(4.0, 120); hold(10.0, 60); hold(0.0, 60, force = 12.0); hold(0.0, 1500) }
        assertEquals(1, laid)
    }

    @Test fun `flat only for a moment`() {
        repeat(5) { hold(50.0, 500); hold(0.0, 600) }
        assertEquals(0, laid)
    }
}
