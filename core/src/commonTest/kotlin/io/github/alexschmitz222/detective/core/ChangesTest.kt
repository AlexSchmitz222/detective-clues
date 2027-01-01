// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChangesTest {
    private val start = sample(4, mine = setOf("weapon.rope", "room.hall"))
    private val field = Cell("room.study", 2)
    private val asked = Suspicion(1, 2, listOf("person.gatow", "weapon.pipe", "room.study"), 4, null)

    /** What is left if the changes themselves are not looked at. */
    private fun Game.bare() = copy(changes = emptyList())

    @Test fun `tapping through the marks is one change`() {
        var game = start
        for ((time, mark) in listOf(1000L to Marks.NO, 1500L to Marks.YES, 1800L to Marks.MAYBE)) game = game.record(game.mark(field, mark), time)
        assertEquals(listOf<Change>(MarkChange(1800, field, null, Marks.MAYBE)), game.changes)
        assertEquals(emptyList(), game.record(game.mark(field, null), 2500).changes)
        // Later it is another decision.
        assertEquals(2, game.record(game.mark(field, Marks.NO), 60_000).changes.size)
    }

    @Test fun `undo leaves no trace, a late change does`() {
        val entered = start.record(start.put(asked), 1000)
        val deleted = entered.record(entered.copy(entries = emptyList()), 50_000)
        assertEquals(listOf<Change>(EntryChange(1000, 0, null, asked), EntryChange(50_000, 0, asked, null)), deleted.changes)
        assertEquals(entered.changes, deleted.record(deleted.restore(asked, 0), 54_000).changes)
        val changed = entered.record(entered.put(asked.copy(shower = 3)), 90_000)
        assertEquals(EntryChange(90_000, 0, asked, asked.copy(shower = 3)), changed.changes.last())
    }

    @Test fun `what did not change is not noted`() = assertEquals(emptyList(), start.record(start.copy(finished = true, winner = 2), 5).changes)

    @Test fun `a field tells what became of it and why`() {
        var game = start.copy(help = Help.COMBINE)
        game = game.record(game.mark(field, Marks.MAYBE), 100_000)
        game = game.record(game.put(asked), 200_000)
        game = game.record(game.put(Suspicion(2, 1, listOf("person.gatow", "weapon.pipe", "room.study"), 2, "room.study")), 300_000)
        val moments = Replay.of(game).of(field)
        assertEquals(listOf(null, Marks.MAYBE, Marks.YES), moments.map { it.field.mark })
        assertEquals(listOf(null, 100_000L, 300_000L), moments.map { it.moment.at })
        assertEquals(EntryChange(300_000, 1, null, game.entries[1]), moments.last().moment.done.single())
        // Player 3 had none of the three when player 2 asked: that follows from the entry alone.
        val passed = Replay.of(game).of(Cell("room.study", 3))
        assertEquals(listOf(null, Marks.NO), passed.map { it.field.mark })
        assertEquals(Origin.CERTAIN, passed.last().field.origin)
    }

    @Test fun `a game from before is gone through by its entries`() {
        val old = start.put(asked).put(asked.copy(id = 2, asker = 3)).mark(field, Marks.MAYBE).toggleSeen(Cell("weapon.rope", 3))
        val moments = Replay.of(old).moments
        assertEquals(listOf(0, 1, 2, 2), moments.map { it.sheet.game.entries.size })
        assertTrue(moments.all { it.at == null })
        assertEquals(old, moments.last().sheet.game)
        assertTrue(Cell("weapon.rope", 3) in moments.last().changed)
        assertEquals(1, Replay.of(start).moments.size)
    }

    @Test fun `every state of random games comes back`() {
        val random = Random(3)
        repeat(200) {
            var game = start
            var time = 0L
            val states = mutableListOf(game)
            repeat(25) {
                time += 20_000
                val cell = Cell(game.cards.random(random).key, random.nextInt(0, 5))
                val next = when (random.nextInt(9)) {
                    0, 1 -> game.put(Suspicion(game.nextEntryId(), 1 + random.nextInt(4), Category.entries.map { c -> game.cards.filter { it.category == c }.random(random).key }, null, null))
                    2 -> if (game.entries.isEmpty()) game else game.copy(entries = game.entries - game.entries.random(random))
                    3 -> game.entries.randomOrNull(random)?.let { game.put(Accusation(it.id, 3, it.cards)) } ?: game
                    4 -> game.copy(help = Help.entries.random(random))
                    5 -> game.withCards(game.cards.shuffled(random).take(5).map { it.key }.toSet(), emptySet())
                    6 -> game.toggleSeen(cell)
                    7 -> game.put(OneOf(game.nextEntryId(), 1 + random.nextInt(4), Category.entries.map { c -> game.cards.filter { it.category == c }.random(random).key }))
                    else -> game.mark(cell, Marks.builtIn.random(random))
                }
                val recorded = game.record(next, time)
                if (recorded.changes.size != game.changes.size) states += recorded
                game = recorded
            }
            assertEquals(game, GameJson.read(GameJson.write(game)))
            val replay = Replay.of(game).moments
            assertEquals(states.size, replay.size)
            for ((step, state) in states.withIndex()) {
                val shown = replay[step].sheet.game
                assertEquals(state.entries, shown.entries, "step $step")
                assertEquals(state.marks, shown.marks, "step $step")
                assertEquals(state.shownCards, shown.shownCards, "step $step")
                assertEquals(state.bare(), shown.bare(), "step $step")
            }
        }
    }

    @Test fun `what is shown in a field`() {
        val game = start.put(asked.copy(asker = 3, cards = listOf("person.gatow", "weapon.rope", "room.study"), shower = 1, shown = "weapon.rope")).mark(field, "own.1")
        val sheet = NoteSheet(game, mapOf(field to true))
        assertEquals(Field(Marks.NO, Origin.CERTAIN, seen = true), sheet[Cell("weapon.rope", 3)])
        assertEquals(Field(Marks.NO, Origin.CERTAIN), sheet[Cell("weapon.rope", 2)])
        assertEquals(Field(Marks.YES, Origin.CERTAIN), sheet[Cell("weapon.rope", 1)])
        assertEquals(Field(Marks.YES, Origin.DERIVED, "own.1"), sheet[field])
        assertEquals(Field(null, Origin.MINE, "own.1"), NoteSheet(game, emptyMap())[field])
        assertNull(sheet[Cell("room.study", SOLUTION)].mark)
    }
}
