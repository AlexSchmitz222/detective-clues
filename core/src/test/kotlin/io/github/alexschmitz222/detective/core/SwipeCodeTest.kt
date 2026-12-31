// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.test.Test
import kotlin.test.assertEquals

class SwipeCodeTest {
    /** How often the code was noticed in the swipes [ways]; a dot is only a tap. */
    private fun noticed(ways: String): Int {
        val code = SwipeCode()
        return ways.count { way ->
            when (way) {
                'U' -> code.swipe(20f, -300f, 80f)
                'D' -> code.swipe(-20f, 300f, 80f)
                'L' -> code.swipe(-300f, 20f, 80f)
                'R' -> code.swipe(300f, -20f, 80f)
                else -> code.swipe(3f, -5f, 80f)
            }
        }
    }

    @Test fun `the whole code counts once`() {
        assertEquals(1, noticed("UUDDLRLR"))
        assertEquals(1, noticed("UUDDLRLRLR"))
        assertEquals(2, noticed("UUDDLRLRUUDDLRLR"))
    }

    @Test fun `what came before and taps in between do not matter`() = assertEquals(1, noticed("DDUUU.DD.LRLR"))

    @Test fun `half of it or another order is nothing`() {
        assertEquals(0, noticed("UUDDLRL"))
        assertEquals(0, noticed("UDUDLRLR"))
        assertEquals(0, noticed("UUUUDDDD"))
    }
}
