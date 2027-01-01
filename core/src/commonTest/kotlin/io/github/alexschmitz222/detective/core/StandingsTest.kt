// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.test.Test
import kotlin.test.assertEquals

class StandingsTest {
    private fun game(created: Long, winner: Int?, vararg names: String, finished: Boolean = true) =
        sample(names.size).copy(created = created, players = names.mapIndexed { index, name -> Player(index + 1, name) }, winner = winner, finished = finished)

    @Test fun `counts games with a winner by name`() {
        val games = listOf(
            game(4, 1, "anna ", "Ben"), game(3, 2, "Anna", "Ben", "Clara"), game(2, 1, "Anna", "Ben"), game(1, 3, "Anna", "Ben", "Clara"),
            game(5, null, "Anna", "Ben"), game(6, null, "Dora", "Ben", finished = false),
        )
        assertEquals(
            listOf(Standing(1, "anna", 2, 4), Standing(2, "Clara", 1, 2), Standing(2, "Ben", 1, 4)),
            Standings.of(games),
        )
    }

    @Test fun `nobody has won yet`() {
        assertEquals(emptyList(), Standings.of(emptyList()))
        assertEquals(emptyList(), Standings.of(listOf(game(1, null, "Anna", "Ben"))))
    }
}
