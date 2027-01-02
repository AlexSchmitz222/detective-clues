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

    @Test fun `an empty field that can be the one of three gets a question mark, if the user wants that`() {
        val cards = listOf("person.gatow", "weapon.pipe", "room.study")
        val fields = cards.map { Cell(it, 3) }
        val game = sample().put(OneOf(1, 3, cards))
        fun marks(game: Game, questions: Boolean = true) = fields.map { NoteSheet(game, emptyMap(), OneOfSigns(questions = questions))[it].mark }
        for (help in Help.entries) {
            assertEquals(listOf<String?>(null, null, null), marks(game.with(help), questions = false), "$help")
            assertEquals(List<String?>(3) { Marks.MAYBE }, marks(game.with(help)), "$help")
        }
        // It gives way by itself, and is not in the file.
        assertEquals(listOf(Marks.NO, Marks.MAYBE, Marks.MAYBE), marks(game.mark(fields[0], Marks.NO)))
        assertEquals(listOf(null, Marks.YES, null), marks(game.mark(fields[1], Marks.YES)))
        assertEquals(emptyMap(), game.marks)
        // What the user put there stays.
        val own = NoteSheet(game.mark(fields[0], "own.1"), emptyMap(), OneOfSigns(questions = true))[fields[0]]
        assertEquals(listOf<Any?>(null, "own.1", listOf(1)), listOf(own.mark, own.note, own.among))
        // When the game is played back it stands there too.
        val played = Replay.of(sample().record(game, 1), OneOfSigns(questions = true)).moments.last()
        assertEquals(fields.toSet(), played.changed)
        assertEquals(Marks.MAYBE, played.sheet[fields[0]].mark)
    }

    /** Else there would be a tap after which the field looks as before. */
    @Test fun `every tap on such a field changes what stands there`() {
        val cell = Cell("weapon.pipe", 3)
        val game = sample().put(OneOf(1, 3, listOf("person.gatow", "weapon.pipe", "room.study")))
        fun taps(start: Game, questions: Boolean, numbers: Boolean = true): List<String?> {
            val signs = OneOfSigns(numbers, questions)
            return generateSequence(start) { it.mark(cell, NoteSheet(it, emptyMap(), signs).next(cell)) }.take(5).map { NoteSheet(it, emptyMap(), signs)[cell].mark }.toList()
        }
        assertEquals(listOf(Marks.MAYBE, Marks.NO, Marks.YES, Marks.MAYBE, Marks.NO), taps(game, true))
        assertEquals(listOf(Marks.MAYBE, Marks.NO, Marks.YES, Marks.MAYBE, Marks.NO), taps(game.mark(cell, Marks.MAYBE), true))
        assertEquals(listOf(null, Marks.NO, Marks.YES, Marks.MAYBE, null), taps(game, false))
        assertEquals(listOf(null, Marks.NO, Marks.YES, Marks.MAYBE, null), taps(sample(), true))
        for (questions in listOf(true, false)) assertEquals(taps(game, questions), taps(game, questions, numbers = false))
    }

    @Test fun `the numbers and the question marks are there or not, each for itself`() {
        val cell = Cell("weapon.pipe", 3)
        val game = sample().put(OneOf(1, 3, listOf("person.gatow", "weapon.pipe", "room.study")))
        fun shown(signs: OneOfSigns) = NoteSheet(game, emptyMap(), signs)[cell].let { it.mark to it.numbers.firstOrNull() }
        assertEquals(null to "1", shown(OneOfSigns()))
        assertEquals(Marks.MAYBE to "1", shown(OneOfSigns(numbers = true, questions = true)))
        assertEquals(Marks.MAYBE to null, shown(OneOfSigns(numbers = false, questions = true)))
        assertEquals(null to null, shown(OneOfSigns(numbers = false, questions = false)))
        // What nobody can see is no step in the history of the field either.
        val played = Replay.of(sample().record(game, 1), OneOfSigns(numbers = false))
        assertEquals(emptySet(), played.moments.last().changed)
        // Combining uses the entry all the same.
        val known = game.copy(help = Help.COMBINE).mark(Cell("person.gatow", 3), Marks.NO).mark(Cell("room.study", 3), Marks.NO)
        assertEquals(Marks.YES, NoteSheet(known, Deduction.solve(known).cells, OneOfSigns(numbers = false))[cell].mark)
    }

    /** A number that is cut off would be the one of another entry. */
    @Test fun `where there is little room fewer numbers are shown`() {
        fun numbers(vararg among: Int) = Field(null, Origin.MINE, among = among.toList()).numbers
        assertEquals(emptyList(), numbers())
        assertEquals(listOf("7", "…"), numbers(7))
        assertEquals(listOf("10 11", "… 11", "…"), numbers(10, 11))
        assertEquals(listOf("10 11 12", "… 11 12", "… 12", "…"), numbers(10, 11, 12))
        assertEquals(listOf("… 12 13", "… 13", "…"), numbers(10, 11, 12, 13))
    }

    @Test fun `none of three can be taken back, with the marks and the entry that were there`() {
        val cards = listOf("person.bloom", "weapon.pipe", "room.study")
        val before = sample().put(OneOf(1, 2, cards)).put(Accusation(2, 3, THREE)).mark(Cell("person.bloom", 2), Marks.YES).mark(Cell("weapon.pipe", 2), "own.1")
        val draft = OneOfDraft(2, cards, 1)
        val none = draft.noted(before, false)
        assertEquals(cards.associate { Cell(it, 2) to Marks.NO }, none.marks)
        assertEquals(before, draft.undone(none, before))
        // What was done meanwhile stays.
        val later = none.mark(Cell("room.hall", 3), Marks.NO)
        assertEquals(before.marks + (Cell("room.hall", 3) to Marks.NO), draft.undone(later, before).marks)
        assertEquals(before.copy(entries = before.entries.drop(1)), draft.copy(id = null).let { it.undone(it.noted(before.copy(entries = before.entries.drop(1)), false), before) })
    }

    @Test fun `a card that was shown cannot be one of none, and no cross is hidden under its tick`() {
        val game = sample().put(asked)
        val draft = OneOfDraft(3, listOf("person.bloom", "weapon.pipe", "room.study"))
        assertEquals(listOf("room.study"), draft.shown(game))
        assertEquals(setOf(Cell("person.bloom", 3), Cell("weapon.pipe", 3)), draft.noted(game, false).marks.keys)
        assertEquals(emptyList(), draft.copy(player = 2).shown(game))
        // On paper the app does not know it, so the cross is in sight.
        assertEquals(emptyList(), draft.shown(game.with(Help.PAPER)))
        assertEquals(3, draft.noted(game.with(Help.PAPER), false).marks.size)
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
