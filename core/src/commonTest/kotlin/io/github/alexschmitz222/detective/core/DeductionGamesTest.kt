// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Whole games with all 21 cards: no conclusion may contradict the real deal. */
class DeductionGamesTest {
    @Test fun `never says anything wrong`() {
        val random = Random(3)
        var open = 0
        repeat(200) { round ->
            val played = Simulation.play(random, Editions.builtIn.first().cards, 2 + round % 5, 5 + random.nextInt(36), sizes = random.nextBoolean())
            val result = Deduction.solve(played.game)
            assertNull(result.conflict, "round $round")
            for ((cell, has) in result.cells) assertTrue(played.holds(cell, has), "round $round: $cell is not $has")
            if (result.cells.size < played.game.cards.size * (played.game.players.size + 1)) open++
        }
        assertTrue(open in 20..199, "$open games with open fields")
    }
}
