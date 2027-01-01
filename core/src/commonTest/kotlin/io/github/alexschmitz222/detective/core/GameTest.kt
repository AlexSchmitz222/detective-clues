// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameTest {
    @Test fun `only the notes of a running game can be covered`() {
        val game = sample(4)
        assertTrue(game.covered(hidden = true))
        assertFalse(game.covered(hidden = false))
        assertFalse(game.copy(finished = true).covered(hidden = true))
    }

    @Test fun `everybody between asker and shower passed`() {
        val game = sample(4)
        assertEquals(listOf(2), game.passed(Suspicion(1, 1, THREE, shower = 3, shown = null)))
        assertEquals(emptyList(), game.passed(Suspicion(1, 1, THREE, shower = 2, shown = null)))
        // Round the end of the table.
        assertEquals(listOf(4, 1), game.passed(Suspicion(1, 3, THREE, shower = 2, shown = null)))
    }

    @Test fun `all others passed if nobody showed a card, with two to six players`() {
        for (count in 2..6) for (asker in 1..count) {
            val passed = sample(count).passed(Suspicion(1, asker, THREE, shower = null, shown = null))
            assertEquals((1..count).toSet() - asker, passed.toSet())
            assertEquals(count - 1, passed.size)
            assertEquals(asker % count + 1, passed.first())
        }
    }

    @Test fun `the order of the seats counts, not the ids`() {
        val game = sample(4).run { copy(players = listOf(players[2], players[0], players[3], players[1])) }
        assertEquals(listOf(1, 4, 2), game.answering(3))
        assertEquals(listOf(4), game.passed(Suspicion(1, 1, THREE, shower = 2, shown = null)))
    }

    @Test fun `the next asker sits after the last one`() {
        assertEquals(1, sample(3).nextAsker())
        val asked = sample(3).put(Suspicion(1, 3, THREE, null, null))
        assertEquals(1, asked.nextAsker())
        assertEquals(1, asked.put(Accusation(2, 2, THREE)).nextAsker())
    }

    @Test fun `my cards and the open ones fill the table`() {
        val fixed = sample(3, open = setOf("room.hall")).fixed()
        assertEquals(Marks.YES, fixed[Cell("weapon.rope", 1)])
        for (owner in listOf(SOLUTION, 2, 3)) assertEquals(Marks.NO, fixed[Cell("weapon.rope", owner)])
        for (owner in listOf(SOLUTION, 1, 2, 3)) assertEquals(Marks.NO, fixed[Cell("room.hall", owner)])
        assertEquals(Marks.NO, fixed[Cell("person.bloom", 1)])
        for (owner in listOf(SOLUTION, 2, 3)) assertNull(fixed[Cell("person.bloom", owner)])
    }

    @Test fun `a tap goes round`() {
        assertEquals(listOf(Marks.NO, Marks.YES, Marks.MAYBE, null), generateSequence(Marks.next(null)) { Marks.next(it) }.toList() + null)
        assertNull(Marks.next("own.1"))
    }

    @Test fun `only who took part saw the card`() {
        val game = sample(4)
        assertEquals(listOf("weapon.rope", "room.kitchen"), game.visible(THREE, asker = 3, shower = 1))
        assertEquals(listOf("person.bloom"), game.visible(THREE, asker = 1, shower = 2))
        assertEquals(emptyList(), game.visible(THREE, asker = 1, shower = null))
        assertEquals(emptyList(), game.visible(THREE, asker = 2, shower = 3))
    }

    @Test fun `an entry is replaced in its place`() {
        val game = sample().put(Suspicion(1, 1, THREE, null, null)).put(Suspicion(2, 2, THREE, 3, null))
        assertEquals(3, game.nextEntryId())
        val changed = game.put(Suspicion(1, 4, THREE, null, null))
        assertEquals(listOf(1, 2), changed.entries.map { it.id })
        assertEquals(4, (changed.entries[0] as Suspicion).asker)
    }

    @Test fun `a deleted entry comes back to its place`() {
        val first = Suspicion(1, 1, THREE, null, null)
        val second = Accusation(2, 2, THREE)
        val game = sample().put(first).put(second)
        val without = game.copy(entries = listOf(second))
        assertEquals(game, without.restore(first, 0))
        // The number of the deleted one was free and is taken now.
        val busy = sample().put(first).put(Suspicion(2, 3, THREE, null, null))
        assertEquals(listOf(1, 3, 2), busy.restore(second, 1).entries.map { it.id })
        assertEquals(listOf(second), sample().restore(second, 5).entries)
    }

    @Test fun `changing my cards drops marks in fields that are certain now`() {
        val open = Cell("person.bloom", 2)
        val game = sample().mark(open, Marks.MAYBE).mark(Cell("weapon.pistol", 2), Marks.YES)
        val changed = game.withCards(setOf("weapon.pistol"), emptySet())
        assertEquals(mapOf(open to Marks.MAYBE), changed.marks)
        assertEquals(emptyMap(), changed.mark(open, null).marks)
    }

    @Test fun `the entries fill in what was seen`() {
        val three = listOf("person.bloom", "weapon.pistol", "room.hall")
        val game = sample(4).put(Suspicion(1, 1, three, shower = 3, shown = "weapon.pistol")).put(Accusation(2, 4, three))
        val noted = game.noted()
        assertEquals(Marks.YES, noted[Cell("weapon.pistol", 3)])
        // Player 2 passed; the solution and all others cannot have the card I saw.
        for (cell in three.map { Cell(it, 2) } + listOf(SOLUTION, 1, 4).map { Cell("weapon.pistol", it) }) assertEquals(Marks.NO, noted[cell])
        // Three for the one who passed, three for the card I saw, and the one who has it.
        assertEquals(7, noted.size)
        assertNull(noted[Cell("person.bloom", 3)])
        assertNull(noted[Cell("person.bloom", 4)])
    }

    @Test fun `an entry without a card I saw says only who passed`() {
        val three = listOf("person.bloom", "weapon.pistol", "room.hall")
        val noted = sample(4).put(Suspicion(1, 2, three, shower = 4, shown = null)).noted()
        assertEquals(three.map { Cell(it, 3) }.toSet(), noted.keys)
        assertEquals(9, sample(4).put(Suspicion(1, 2, three, null, null)).noted().size)
    }

    @Test fun `my own cards count more than an entry that contradicts them`() {
        // I am said to have passed although the rope is mine.
        val game = sample(3).put(Suspicion(1, 3, THREE, shower = 2, shown = null))
        assertEquals(Marks.NO, game.noted()[Cell("weapon.rope", 1)])
        assertEquals(Marks.YES, game.certain()[Cell("weapon.rope", 1)])
    }

    @Test fun `knows who saw which of my cards`() {
        val rope = Cell("weapon.rope", 2)
        val game = sample().put(Suspicion(1, 2, THREE, shower = 1, shown = "weapon.rope"))
            .put(Suspicion(2, 3, THREE, shower = 1, shown = null)).put(Suspicion(3, 1, THREE, shower = 2, shown = "person.bloom"))
        assertEquals(setOf(rope), game.seen())
        val kitchen = Cell("room.kitchen", 4)
        assertEquals(setOf(rope, kitchen), game.toggleSeen(kitchen).seen())
        assertEquals(setOf(rope), game.toggleSeen(kitchen).toggleSeen(kitchen).seen())
        // A card that is no longer mine cannot have been shown by me.
        assertEquals(emptySet(), game.toggleSeen(kitchen).withCards(setOf("weapon.rope"), emptySet()).shownCards)
    }

    @Test fun `usual number of cards`() {
        assertEquals(6..6, Deal.usual(21, 0, 3))
        assertEquals(4..5, Deal.usual(21, 0, 4))
        assertEquals(4..4, Deal.usual(21, 2, 4))
        assertEquals(0..0, Deal.usual(3, 5, 2))
    }

    @Test fun `a tick crosses out the rest of the row`() {
        val game = sample(3, mine = setOf("weapon.rope")).mark(Cell("room.study", 2), Marks.YES).mark(Cell("room.study", 3), Marks.MAYBE)
        val certain = game.certain()
        assertEquals(Marks.NO, certain[Cell("room.study", SOLUTION)])
        assertEquals(Marks.NO, certain[Cell("room.study", 3)])
        // The tick itself is mine to change, and so is another tick or cross in the row.
        assertNull(certain[Cell("room.study", 2)])
        assertNull(game.mark(Cell("room.study", 3), Marks.YES).certain()[Cell("room.study", 3)])
        assertNull(game.mark(Cell("room.study", SOLUTION), Marks.NO).certain()[Cell("room.study", SOLUTION)])
        // Without the tick all of it is open again.
        assertNull(game.mark(Cell("room.study", 2), null).certain()[Cell("room.study", SOLUTION)])
    }

    @Test fun `a tick that is covered crosses nothing out`() {
        // Clara passed, so the tick beside her name is not on the screen any more.
        val game = sample(3, mine = setOf("weapon.rope")).mark(Cell("room.study", 3), Marks.YES)
            .put(Suspicion(1, 2, listOf("person.bloom", "weapon.dagger", "room.study"), null, null))
        assertEquals(Marks.NO, game.certain()[Cell("room.study", 3)])
        assertNull(game.certain()[Cell("room.study", SOLUTION)])
    }

    @Test fun `every person has a colour of its own`() {
        for (edition in Editions.builtIn) {
            val (persons, others) = edition.cards.partition { it.category == Category.PERSON }
            assertEquals(persons.size, persons.mapNotNull(Editions::tint).toSet().size, edition.key)
            assertTrue(others.all { Editions.tint(it) == null && it.symbol!!.startsWith(Symbols.MDI) })
        }
    }

    @Test fun `a card that all others have seen`() {
        val game = sample(3, me = 1, mine = setOf("weapon.rope", "room.hall")).toggleSeen(Cell("weapon.rope", 2))
        assertEquals(emptySet(), game.seenByAll())
        // It counts the same whether it was noted by hand or follows from an entry.
        val shown = game.put(Suspicion(1, 3, listOf("person.bloom", "weapon.rope", "room.study"), shower = 1, shown = "weapon.rope"))
        assertEquals(setOf("weapon.rope"), shown.seenByAll())
        assertEquals(emptySet(), shown.toggleSeen(Cell("weapon.rope", 2)).seenByAll())
    }

    @Test fun `every round once, the latest first`() {
        fun played(id: String, me: Int, vararg names: String) = sample(names.size, me = me).copy(id = id, players = names.mapIndexed { i, name -> Player(i + 1, name) })
        val games = listOf(played("g5", 1, "Anna", "Ben"), played("g4", 1, "Anna", "Clara", "Ben"), played("g3", 1, "Anna", "Ben"), played("g2", 2, "Anna", "Ben"))
        assertEquals(listOf("g5", "g4", "g2"), Names.rounds(games).map { it.id })
    }

    @Test fun `who has one card more`() {
        // 18 cards for 4 players: two of them have 5.
        assertEquals(2, Deal.othersWithMore(21, 0, 4, mine = 4))
        assertEquals(1, Deal.othersWithMore(21, 0, 4, mine = 5))
        assertEquals(0, Deal.othersWithMore(21, 0, 4, mine = 7))
        assertEquals(0, Deal.othersWithMore(21, 0, 3, mine = 6))
        val players = listOf(1, 2, 3, 4)
        assertEquals(mapOf(1 to 5, 2 to 4, 3 to 5, 4 to 4), Deal.sizes(21, 0, players, 1, 5, setOf(3)))
        assertEquals(mapOf(1 to 4, 2 to 5, 3 to 5, 4 to 4), Deal.sizes(21, 0, players, 1, 4, setOf(2, 3)))
        assertEquals(emptyMap(), Deal.sizes(21, 0, players, 1, 4, setOf(2)))
    }

    @Test fun `the size of a hand`() {
        val four = sample(4, mine = setOf("weapon.rope", "room.kitchen", "room.hall", "person.bloom"))
        assertEquals(4..4, four.handSize(1))
        assertEquals(4..5, four.handSize(2))
        assertEquals(5..5, four.copy(handSizes = mapOf(2 to 5)).handSize(2))
        assertNull(sample(4).handSize(2))
    }

    @Test fun `another number of cards makes the sizes of the hands open again`() {
        val game = sample(4, mine = setOf("weapon.rope", "room.kitchen", "room.hall", "person.bloom")).copy(handSizes = mapOf(1 to 4, 2 to 5, 3 to 5, 4 to 4))
        val same = setOf("weapon.pistol", "room.kitchen", "room.hall", "person.bloom")
        assertEquals(game.handSizes, game.withCards(same, emptySet()).handSizes)
        assertEquals(emptyMap(), game.withCards(same + "room.study", emptySet()).handSizes)
        assertEquals(emptyMap(), game.withCards(same, setOf("room.study")).handSizes)
    }

    @Test fun `one card of every kind must stay unknown`() {
        val cards = sample().cards
        val weapons = cards.filter { it.category == Category.WEAPON }.map { it.key }
        assertEquals(listOf(Category.WEAPON), Deal.impossible(cards, weapons.toSet() + "room.hall"))
        assertTrue(Deal.impossible(cards, weapons.drop(1).toSet()).isEmpty())
    }

    @Test fun `built-in editions are complete`() {
        for (edition in Editions.builtIn) {
            val weapons = if (edition.key == "2008-de") 9 else 6
            assertEquals(listOf(6, weapons, 9), Category.entries.map { c -> edition.cards.count { it.category == c } }, edition.key)
            assertEquals(15 + weapons, edition.cards.map { it.key }.toSet().size)
            assertEquals(15 + weapons, edition.cards.map { it.name }.toSet().size)
        }
    }
}
