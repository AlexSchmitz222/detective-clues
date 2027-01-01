// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LibraryTest {
    private val classic = Editions.of("classic-de")!!
    private val copy = classic.copy(key = "own.7", name = "Mit Hund")

    @Test fun `the number of a deleted mark is not given again`() {
        val two = Library().addMark("🐶", "Hund").addMark("!", "wichtig")
        assertEquals(listOf("own.1", "own.2"), two.marks.map { it.key })
        val deleted = two.deleteMark("own.2").addMark("?!", "gefragt")
        assertEquals(listOf("own.1", "own.3"), deleted.offered.map { it.key })
        // An old game still finds it.
        assertEquals("wichtig", deleted.mark("own.2")?.meaning)
    }

    @Test fun `own marks are only notes`() {
        val game = sample(3, mine = setOf("weapon.rope")).mark(Cell("room.study", 2), "own.1")
        assertNull(Marks.next("own.1"))
        assertEquals(Deduction.solve(game.copy(marks = emptyMap())), Deduction.solve(game))
        assertNull(game.certain()[Cell("room.study", SOLUTION)])
        // Beside a tick the field is certain all the same; the note stays.
        val ticked = game.mark(Cell("room.study", 3), Marks.YES)
        assertEquals(Marks.NO, ticked.certain()[Cell("room.study", 2)])
        assertEquals("own.1", GameJson.read(GameJson.write(ticked)).marks[Cell("room.study", 2)])
    }

    @Test fun `there and back again`() {
        val dog = Editions.newCard(copy, Category.PERSON).copy(name = "Bello", symbol = Symbols.EMOJI + "🐶")
        val library = Library().addMark("🐶", "Hund").addMark("x", "weg").deleteMark("own.2").putEdition(copy.copy(cards = copy.cards + dog))
        assertEquals(library, LibraryJson.read(LibraryJson.write(library)))
        assertEquals(Library(), LibraryJson.read(LibraryJson.write(Library())))
    }

    /** Must stay as it is: it stands for the files on the phones. */
    @Test fun `reads a file of version 0_3_0`() {
        val cards = Category.entries.joinToString(",") { """{"key":"${it.id}.own1","category":"${it.id}","name":"A"},{"key":"${it.id}.own2","category":"${it.id}","name":"B","symbol":"emoji:🐶"}""" }
        val text = """{"version":1,"marks":[{"key":"own.1","sign":"!","meaning":"wichtig","deleted":false}],
            "editions":[{"key":"own.1798000000000","name":"Meine","cards":[$cards]}]}"""
        val library = LibraryJson.read(text)
        assertEquals("wichtig", library.mark("own.1")?.meaning)
        assertEquals("emoji:🐶", library.edition("own.1798000000000")!!.cards[1].symbol)
    }

    @Test fun `damaged files are refused`() {
        for (text in listOf(
            "{}", """{"version":1,"marks":[{"key":"yes","sign":"!","meaning":"m"}]}""",
            """{"version":1,"marks":[{"key":"own.1","sign":"!","meaning":"m"},{"key":"own.1","sign":"!","meaning":"m"}]}""",
            """{"version":1,"editions":[{"key":"own.1","name":"n","cards":[]}]}""",
        )) assertFailsWith<JsonException>(text) { LibraryJson.read(text) }
        assertFailsWith<NewerVersionException> { LibraryJson.read("""{"version":2}""") }
    }

    @Test fun `a game with an edition of my own keeps its cards`() {
        val own = copy.copy(cards = copy.cards.map { if (it.key == "weapon.rope") it.copy(name = "Kabel", symbol = null) else it })
        val game = sample(3).copy(edition = own.key, cards = own.cards)
        assertEquals(game, GameJson.read(GameJson.write(game)))
    }

    @Test fun `what is wrong with an edition`() {
        assertEquals(emptySet(), Editions.problems(copy))
        assertEquals(setOf(EditionProblem.NO_NAME), Editions.problems(copy.copy(name = " ")))
        assertEquals(setOf(EditionProblem.CARD_WITHOUT_NAME), Editions.problems(copy.copy(cards = copy.cards + Editions.newCard(copy, Category.ROOM))))
        assertEquals(setOf(EditionProblem.CARD_TWICE), Editions.problems(copy.copy(cards = copy.cards + Card("room.own1", Category.ROOM, "küche "))))
        assertEquals(setOf(EditionProblem.TOO_FEW_CARDS), Editions.problems(copy.copy(cards = copy.cards.filter { it.category != Category.ROOM || it.key == "room.hall" })))
        val one = copy.copy(cards = copy.cards + Editions.newCard(copy, Category.ROOM))
        assertEquals("room.own2", Editions.newCard(one, Category.ROOM).key)
    }

    @Test fun `built-in editions are sound`() {
        for (edition in Editions.builtIn) {
            assertEquals(emptySet(), Editions.problems(edition.copy(name = "x")), edition.key)
            assertEquals(edition.cards.size, edition.cards.map { it.key }.toSet().size)
            assertTrue(!edition.key.startsWith(Library.OWN))
        }
    }

    @Test fun `reads the changelog`() {
        val releases = Changelog.parse("# C\n\n## [Unreleased]\n\n### Added\n\n- Later\n\n## [0.2.0] - 2026-12-31\n\n### Added\n\n- One\n  more [link](x)\n- `Two`\n")
        assertEquals(listOf(ChangelogRelease("0.2.0", "2026-12-31", listOf(ChangelogSection("Added", listOf("One more link", "Two"))))), releases)
    }
}
