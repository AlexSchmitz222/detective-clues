// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ProwlTest {
    private val paws = Prowl.paws(1000f, 2000f, 800f, 600f, 100f, 150f)

    @Test fun `leads from the bottom to the cat and stops before it`() {
        assertTrue(paws.first().y > 1800f && abs(paws.first().x - 200f) < 60f)
        val left = hypot(paws.last().x - 800f, paws.last().y - 600f)
        assertTrue(left in 120f..300f, "$left")
    }

    @Test fun `the prints are a step apart and point where it went`() {
        assertTrue(paws.size in 12..20, "${paws.size}")
        for ((a, b) in paws.zipWithNext()) assertTrue(hypot(b.x - a.x, b.y - a.y) in 80f..140f)
        assertEquals(0f, paws.first().degrees, 10f)
        assertEquals(90f, paws.last().degrees, 25f)
    }

    @Test fun `straight up when the cat sits in the middle`() {
        for (paw in Prowl.paws(1000f, 2000f, 500f, 600f, 100f, 150f)) assertEquals(0f, paw.degrees, 0.1f)
    }

    @Test fun `no prints in a room without a size`() = assertEquals(emptyList(), Prowl.paws(0f, 0f, 0f, 0f, 100f, 150f))
}
