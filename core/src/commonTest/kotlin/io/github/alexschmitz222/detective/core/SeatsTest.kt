// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.test.Test
import kotlin.test.assertEquals

class SeatsTest {
    private val even = List(4) { 80.0 }

    @Test fun `lands where it is halfway over`() {
        for ((moved, seat) in listOf(0.0 to 1, 39.0 to 1, 41.0 to 2, 119.0 to 2, 121.0 to 3, 900.0 to 3, -39.0 to 1, -41.0 to 0, -900.0 to 0))
            assertEquals(seat, Seats.landing(even, 1, moved), "moved by $moved")
    }

    @Test fun `a higher row takes longer to pass`() {
        val uneven = listOf(80.0, 120.0, 80.0)
        assertEquals(0, Seats.landing(uneven, 0, 59.0))
        assertEquals(1, Seats.landing(uneven, 0, 61.0))
        assertEquals(1, Seats.landing(uneven, 0, 159.0))
        assertEquals(2, Seats.landing(uneven, 0, 161.0))
    }

    @Test fun `a single row stays`() = assertEquals(0, Seats.landing(listOf(80.0), 0, 500.0))

    @Test fun `the others make way`() {
        fun ways(from: Int, to: Int) = even.indices.map { Seats.way(even, it, from, to) }
        assertEquals(listOf(0.0, 0.0, -80.0, -80.0), ways(1, 3))
        assertEquals(listOf(80.0, 80.0, 0.0, 0.0), ways(2, 0))
        assertEquals(listOf(0.0, 0.0, 0.0, 0.0), ways(2, 2))
    }

    @Test fun `the order afterwards`() {
        val rows = listOf("a", "b", "c", "d")
        assertEquals(listOf("b", "c", "a", "d"), Seats.moved(rows, 0, 2))
        assertEquals(listOf("d", "a", "b", "c"), Seats.moved(rows, 3, 0))
        assertEquals(rows, Seats.moved(rows, 1, 1))
    }
}
