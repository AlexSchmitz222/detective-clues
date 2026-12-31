// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The rules one by one, in games that can be followed by hand. */
class DeductionTest {
    private val mine = setOf("person.gloria", "weapon.rope", "room.kitchen", "room.hall", "room.lounge", "weapon.pistol")
    private val game = sample(3, me = 1, mine = mine)
    private val bloom = listOf("person.bloom", "weapon.dagger", "room.study")

    @Test fun `without entries only my own cards are known`() {
        val result = Deduction.solve(game)
        assertNull(result.conflict)
        assertEquals(game.fixed().mapValues { it.value == Marks.YES }, result.cells)
    }

    @Test fun `who shows one of three and has not two of them has the third`() {
        // B showed one of three cards; two of them are mine.
        val asked = game.put(Suspicion(1, 1, listOf("person.bloom", "weapon.rope", "room.kitchen"), shower = 2, shown = null))
        assertEquals(true, Deduction.solve(asked).cells[Cell("person.bloom", 2)])
        assertEquals(false, Deduction.solve(asked).cells[Cell("person.bloom", SOLUTION)])
        assertEquals(Deduction.Reason(true, listOf(1), emptyList(), false), Deduction.why(asked, Cell("person.bloom", 2)))
    }

    @Test fun `what nobody has is the solution`() {
        val asked = game.put(Suspicion(1, 1, bloom, null, null))
        val cells = Deduction.solve(asked).cells
        for (card in bloom) assertEquals(true, cells[Cell(card, SOLUTION)])
        // Then all others of the kind are not.
        assertEquals(false, cells[Cell("person.gatow", SOLUTION)])
    }

    @Test fun `an accusation with two right cards excludes the third`() {
        val marked = game.mark(Cell("person.bloom", SOLUTION), Marks.YES).mark(Cell("weapon.dagger", SOLUTION), Marks.YES).put(Accusation(1, 2, bloom))
        assertEquals(false, Deduction.solve(marked).cells[Cell("room.study", SOLUTION)])
        val reason = assertNotNull(Deduction.why(marked, Cell("room.study", SOLUTION)))
        assertEquals(listOf(1), reason.entries)
        assertEquals(2, reason.marks.size)
    }

    @Test fun `a full hand has no other card`() {
        var full = game
        for (card in listOf("person.gatow", "person.weiss", "person.gruen", "weapon.dagger", "room.study", "room.library")) full = full.mark(Cell(card, 2), Marks.YES)
        assertEquals(false, Deduction.solve(full).cells[Cell("person.bloom", 2)])
        assertEquals(true, Deduction.why(full, Cell("person.bloom", 2))?.handSizes)
    }

    @Test fun `a question mark is only a note`() {
        val marked = game.mark(Cell("person.bloom", 2), Marks.MAYBE)
        assertEquals(Deduction.solve(game), Deduction.solve(marked))
        assertNull(Deduction.why(marked, Cell("person.bloom", 2)))
    }

    @Test fun `names the entry that does not fit`() {
        val asked = game.put(Suspicion(4, 1, bloom, shower = 2, shown = "weapon.dagger")).put(Accusation(5, 3, bloom))
            .put(Suspicion(6, 3, bloom, null, null)).put(Suspicion(7, 1, bloom, null, null))
        val result = Deduction.solve(asked)
        assertEquals(Deduction.Conflict(6, null), result.conflict)
        assertTrue(result.cells.isEmpty())
    }

    @Test fun `names the mark that does not fit`() {
        val wrong = Cell("person.bloom", 3)
        val marked = game.mark(Cell("person.bloom", 2), Marks.YES).mark(wrong, Marks.YES)
        assertEquals(Deduction.Conflict(null, wrong), Deduction.solve(marked).conflict)
    }

    @Test fun `blames no entry for wrong numbers of cards`() {
        val wrong = game.copy(handSizes = mapOf(2 to 9, 3 to 9)).put(Suspicion(1, 1, bloom, null, null))
        assertEquals(Deduction.Conflict(null, null), Deduction.solve(wrong).conflict)
    }

    @Test fun `a mark that is covered by an entry does not count`() {
        val covered = game.mark(Cell("weapon.dagger", 3), Marks.YES).put(Suspicion(1, 1, bloom, shower = 2, shown = "weapon.dagger"))
        assertNull(Deduction.solve(covered).conflict)
    }

    @Test fun `open cards belong to nobody`() {
        val open = sample(4, me = 1, mine = setOf("weapon.rope", "room.kitchen", "room.hall", "person.bloom"), open = setOf("room.study", "room.library"))
        val asked = open.put(Suspicion(1, 1, listOf("person.bloom", "weapon.rope", "room.study"), null, null))
        val result = Deduction.solve(asked)
        assertNull(result.conflict)
        for (owner in 0..4) assertEquals(false, result.cells[Cell("room.study", owner)])
        // Shown cannot be what lies on the table.
        assertEquals(1, Deduction.solve(open.put(Suspicion(1, 1, bloom, shower = 2, shown = "room.study"))).conflict?.entry)
    }

    @Test fun `every reason is enough and nothing in it is superfluous`() {
        val random = Random(5)
        repeat(60) {
            val played = Simulation.play(random, Simulation.small, 3, 6, sizes = random.nextBoolean()).game
            val certain = played.certain()
            for ((cell, value) in Deduction.solve(played).cells) if (cell !in certain) {
                val reason = assertNotNull(Deduction.why(played, cell))
                fun follows(entries: List<Int>) = Simulation.deals(played.copy(entries = played.entries.filter { it.id in entries })).all { (it[cell.card] == cell.owner) == value }
                assertTrue(follows(reason.entries))
                for (entry in reason.entries) assertTrue(!follows(reason.entries - entry) || !reason.handSizes, "entry $entry is superfluous for $cell")
                return@repeat
            }
        }
    }
}
