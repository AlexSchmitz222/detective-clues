// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CelebrationTest {
    private val pieces = Confetti.pieces(Random(3))

    @Test fun `flies up from the bottom and is gone in the end`() {
        for (piece in pieces) {
            assertNull(piece.at(0.0, 400.0, 800.0, 14.0))
            val flying = (1..40).mapNotNull { piece.at(it * 0.1, 400.0, 800.0, 14.0) }
            assertTrue(flying.minOf { it.y } < 600, "it never rises")
            assertNull(piece.at(Confetti.SECONDS, 400.0, 800.0, 14.0))
        }
        assertNotNull(pieces.firstNotNullOfOrNull { it.at(1.0, 400.0, 800.0, 14.0) })
    }

    @Test fun `the fanfare is never too loud and ends quietly`() {
        val sound = Fanfare.samples()
        assertEquals((Fanfare.RATE * 1.1).toInt(), sound.size)
        assertTrue(sound.all { it in -1f..1f })
        assertTrue(sound.maxOf { it } > 0.3f)
        assertTrue(sound.takeLast(100).all { it in -0.05f..0.05f })
    }
}
