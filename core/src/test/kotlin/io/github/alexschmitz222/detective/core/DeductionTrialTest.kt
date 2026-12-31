// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Finds exactly what trying out every deal finds: nothing wrong, and nothing missing. */
class DeductionTrialTest {
    private fun compare(game: Game, what: String): Boolean {
        val deals = Simulation.deals(game)
        val result = Deduction.solve(game)
        assertEquals(deals.isEmpty(), result.conflict != null, "$what: ${GameJson.write(game)}")
        if (deals.isNotEmpty()) assertEquals(Simulation.common(game, deals), result.cells, "$what: ${GameJson.write(game)}")
        return deals.isEmpty()
    }

    @Test fun `true notes`() {
        val random = Random(1)
        repeat(300) { round ->
            val played = Simulation.play(random, Simulation.small, 3, random.nextInt(8), sizes = round % 2 == 0)
            assertTrue(!compare(played.game, "round $round"))
        }
    }

    @Test fun `notes with marks and mistakes`() {
        val random = Random(2)
        var conflicts = 0
        repeat(300) { round ->
            var game = Simulation.play(random, Simulation.small, 3, random.nextInt(6), sizes = round % 2 == 0).game
            repeat(random.nextInt(3)) {
                game = game.mark(Cell(game.cards.random(random).key, random.nextInt(4)), Marks.builtIn.random(random))
            }
            // Somebody noted the wrong player.
            game.entries.filterIsInstance<Suspicion>().randomOrNull(random)?.takeIf { random.nextBoolean() }?.let {
                game = game.put(it.copy(shower = game.answering(it.asker).random(random), shown = null))
            }
            if (compare(game, "round $round")) conflicts++
        }
        // Both must have occurred, or the test shows nothing.
        assertTrue(conflicts in 30..270, "$conflicts conflicts")
    }
}
