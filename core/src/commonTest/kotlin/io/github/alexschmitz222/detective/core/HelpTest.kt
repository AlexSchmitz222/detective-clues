// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HelpTest {
    private val asked = Suspicion(1, 1, listOf("person.gatow", "weapon.pipe", "room.study"), 3, "room.study")
    private fun Game.with(help: Help) = copy(help = help)
    private fun sheet(game: Game) = NoteSheet(game, if (game.help == Help.COMBINE) Deduction.solve(game).cells else emptyMap())

    @Test fun `the stored names never change`() = assertEquals(listOf("paper", "fill", "hints", "combine"), Help.entries.map { it.id })

    @Test fun `as on paper only my cards are filled in`() {
        val game = sample().put(asked).put(Suspicion(2, 2, THREE, 1, "weapon.rope")).mark(Cell("weapon.knife", 2), Marks.YES)
        assertEquals(game.fixed(), game.with(Help.PAPER).certain())
        assertEquals(Field(null, Origin.MINE), sheet(game.with(Help.PAPER))[Cell("person.gatow", 2)])
        assertEquals(Field(null, Origin.MINE), sheet(game.with(Help.PAPER))[Cell("weapon.knife", 3)])
        assertFalse(sheet(game.with(Help.PAPER))[Cell("weapon.rope", 2)].seen)
        assertEquals(Field(Marks.NO, Origin.CERTAIN), sheet(game)[Cell("person.gatow", 2)])
        assertEquals(Field(Marks.NO, Origin.CERTAIN), sheet(game)[Cell("weapon.knife", 3)])
        assertTrue(sheet(game)[Cell("weapon.rope", 2)].seen)
        // What I noted by hand counts on paper too.
        assertTrue(sheet(sample().with(Help.PAPER).toggleSeen(Cell("weapon.rope", 2)))[Cell("weapon.rope", 2)].seen)
    }

    @Test fun `one of three has a number until it is clear which one`() {
        val cards = listOf("person.gatow", "weapon.pipe", "room.study")
        val fields = cards.map { Cell(it, 3) }
        for (help in listOf(Help.PAPER, Help.FILL, Help.HINTS)) {
            val game = sample().with(help).put(Accusation(1, 2, THREE)).put(OneOf(2, 3, cards))
            assertEquals(List(3) { listOf(2) }, fields.map { sheet(game)[it].among }, "$help")
            val crossed = game.mark(fields[0], Marks.NO)
            assertEquals(listOf(emptyList(), listOf(2), listOf(2)), fields.map { sheet(crossed)[it].among }, "$help")
            val ticked = game.mark(fields[1], Marks.YES)
            assertEquals(List(3) { emptyList() }, fields.map { sheet(ticked)[it].among }, "$help")
        }
        // The same is known if somebody shows a card to another player, but not if I have seen which one.
        assertEquals(listOf(1), sheet(sample().put(asked.copy(asker = 2, shown = null)))[fields[0]].among)
        assertEquals(emptyList(), sheet(sample().put(asked))[fields[0]].among)
        // What I show myself is no news.
        assertEquals(emptyList(), sheet(sample().put(Suspicion(1, 2, THREE, 1, null)))[Cell("weapon.rope", 1)].among)
    }

    @Test fun `none of three is three crosses`() {
        val game = sample().mark(Cell("person.bloom", 2), Marks.MAYBE).without(2, listOf("person.bloom", "weapon.rope", "room.study"))
        assertEquals(mapOf(Cell("person.bloom", 2) to Marks.NO, Cell("room.study", 2) to Marks.NO), game.marks)
    }

    @Test fun `counts what can still be the solution`() {
        val game = sample(mine = setOf("person.bloom", "person.gatow"))
        assertEquals(4, sheet(game).candidates(Category.PERSON).size)
        val weapons = game.cards.filter { it.category == Category.WEAPON }.map { it.key }
        val crossed = weapons.drop(1).fold(game) { g, card -> g.mark(Cell(card, SOLUTION), Marks.NO) }
        assertEquals(listOf(weapons[0]), sheet(crossed).candidates(Category.WEAPON).map { it.key })
        assertFalse(sheet(crossed).found(Category.WEAPON))
        val ticked = crossed.mark(Cell(weapons[0], SOLUTION), Marks.YES)
        assertTrue(sheet(ticked).found(Category.WEAPON))
        assertNull(sheet(ticked).solution)
        val all = ticked.mark(Cell("person.weiss", SOLUTION), Marks.YES).mark(Cell("room.study", SOLUTION), Marks.YES)
        assertEquals(listOf("person.weiss", weapons[0], "room.study"), sheet(all).solution?.map { it.key })
    }

    @Test fun `a hint names a card until everything that follows from it is in the table`() {
        val fields = listOf(2, 3, 4).map { Cell("weapon.pipe", it) }
        val start = sample().with(Help.HINTS)
        fun hint(game: Game) = Hints.card(sheet(game), Deduction.solve(game).cells)
        assertNull(hint(start))
        val crossed = fields.fold(start) { game, field -> game.mark(field, Marks.NO) }
        assertEquals("weapon.pipe", hint(crossed))
        val ticked = crossed.mark(Cell("weapon.pipe", SOLUTION), Marks.YES)
        // Now every other weapon is out as the solution.
        assertTrue(hint(ticked)!!.startsWith("weapon."))
        val done = ticked.cards.filter { it.category == Category.WEAPON && it.key != "weapon.pipe" }.fold(ticked) { game, card -> game.mark(Cell(card.key, SOLUTION), Marks.NO) }
        assertNull(hint(done))
    }
}
