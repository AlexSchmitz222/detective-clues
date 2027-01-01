// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EntryDraftTest {
    private val game = sample(4)
    private val named = EntryDraft().by(2).naming(Category.PERSON, THREE[0]).naming(Category.WEAPON, THREE[1]).naming(Category.ROOM, THREE[2])

    @Test fun `says what is missing until it can be saved`() {
        assertEquals(Missing.entries, EntryDraft().missing())
        assertNull(EntryDraft().entry(game))
        assertEquals(listOf(Missing.ANSWER), named.missing())
        assertNull(named.entry(game))
        assertEquals(Suspicion(1, 2, THREE, 3, null), named.answered(3).entry(game))
        assertEquals(Suspicion(1, 2, THREE, null, null), named.answered(NOBODY).entry(game))
    }

    @Test fun `an accusation needs no answer`() =
        assertEquals(Accusation(1, 2, THREE), named.copy(accusation = true).entry(game))

    @Test fun `the shown card is kept only if I took part and it was named`() {
        val shown = named.by(1).answered(3).copy(shown = THREE[0])
        assertEquals(THREE[0], (shown.entry(game) as Suspicion).shown)
        assertNull(shown.naming(Category.PERSON, "person.gatow").shown)
        assertNull(shown.answered(NOBODY).shown)
        assertNull((named.answered(3).copy(shown = THREE[0]).entry(game) as Suspicion).shown)
    }

    @Test fun `who asks does not answer`() {
        assertNull(named.answered(3).by(3).answer)
        assertEquals(3, named.answered(3).by(4).answer)
    }

    @Test fun `a new entry finishes with the last choice, in any order`() {
        assertEquals(true, named.answered(3).finishes(named, asksCard = false))
        assertEquals(false, named.answered(3).finishes(named, asksCard = true))
        val early = EntryDraft().by(2).answered(3).naming(Category.PERSON, THREE[0]).naming(Category.WEAPON, THREE[1])
        assertEquals(true, early.naming(Category.ROOM, THREE[2]).finishes(early, asksCard = false))
        assertEquals(false, early.finishes(EntryDraft(), asksCard = false))
        // An old one is only changed when the user says so.
        val old = EntryDraft.of(Suspicion(7, 1, THREE, 3, null))!!
        assertEquals(false, old.answered(2).finishes(old, asksCard = false))
    }

    @Test fun `editing keeps the entry`() {
        for (entry in listOf(Suspicion(7, 1, THREE, 3, THREE[0]), Suspicion(7, 2, THREE, null, null), Accusation(7, 3, THREE)))
            assertEquals(entry, EntryDraft.of(entry)!!.entry(game))
    }

    @Test fun `names must be there and differ`() {
        assertEquals(listOf(null, NameProblem.EMPTY, NameProblem.TWICE, null), Names.problems(listOf("Anna", " ", "anna ", "Ben")))
    }
}
