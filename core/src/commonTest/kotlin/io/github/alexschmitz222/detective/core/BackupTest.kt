// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BackupTest {
    private val mine = Editions.of("classic-de")!!.copy(key = "own.7", name = "Mit Hund")
    private val library = Library().addMark("!", "wichtig").addMark("x", "weg").deleteMark("own.2").putEdition(mine)
    private val game = sample(3, mine = setOf("weapon.rope")).copy(id = "g5", edition = "own.7").mark(Cell("room.study", 2), "own.1")
    private val backup = Backup(listOf(game, game.copy(id = "g4", finished = true, winner = 2)), library)

    @Test fun `there and back again`() = assertEquals(backup, BackupJson.read(BackupJson.write(backup)))

    @Test fun `into an empty app`() {
        val merged = backup.mergeInto(emptyList(), Library())
        assertEquals(backup, Backup(merged.added, merged.library))
        assertEquals(0, merged.known)
    }

    @Test fun `a second time nothing is added`() {
        assertEquals(Merged(library, emptyList(), 2), backup.mergeInto(backup.games, library))
    }

    @Test fun `what went on since stays beside the older state`() {
        val later = game.copy(finished = true)
        val merged = backup.mergeInto(listOf(later), library)
        assertEquals(listOf("g5-2", "g4"), merged.added.map { it.id })
        assertEquals(game.copy(id = "g5-2"), merged.added.first())
        // Once more: both are there now.
        assertEquals(emptyList(), backup.mergeInto(listOf(later) + merged.added, merged.library).added)
    }

    @Test fun `taken keys get a new one, also in the games`() {
        val other = Library().addMark("?!", "gefragt").putEdition(mine.copy(name = "Andere"))
        val merged = backup.mergeInto(emptyList(), other)
        val added = merged.added.first()
        assertEquals("wichtig", merged.library.mark(added.marks.getValue(Cell("room.study", 2)))?.meaning)
        assertEquals("Mit Hund", merged.library.edition(added.edition)?.name)
        assertEquals("gefragt", merged.library.mark("own.1")?.meaning)
        assertEquals("Andere", merged.library.edition("own.7")?.name)
        assertEquals(listOf(false, false, true), merged.library.marks.map { it.deleted })
        assertEquals(merged.library, LibraryJson.read(LibraryJson.write(merged.library)))
    }

    @Test fun `an id never leads out of the folder`() {
        val evil = Backup(listOf(game.copy(id = "../../library"), game.copy(id = "a/b", me = 2)), Library())
        for (added in evil.mergeInto(emptyList(), Library()).added) assertEquals(added.id, Regex("g[0-9]+(-[0-9]+)?").find(added.id)?.value)
    }

    @Test fun `other files are refused`() {
        for (text in listOf("", "[]", "{}", GameJson.write(game), """{"kind":"clue-detective-backup","version":1}""")) assertFailsWith<JsonException>(text) { BackupJson.read(text) }
        assertFailsWith<NewerVersionException> { BackupJson.read("""{"kind":"clue-detective-backup","version":2}""") }
    }

    /** Must stay as it is: it stands for the files of the users. */
    @Test fun `reads a file of version 0_4_0`() {
        val cards = Editions.of("classic-de")!!.cards.joinToString(",") { """{"key":"${it.key}"}""" }
        val text = """{"kind":"clue-detective-backup","version":1,"library":{"version":1,"marks":[],"editions":[]},
            "games":[{"version":1,"id":"g1798000000000","created":1798000000000,"edition":"classic-de","cards":[$cards],
            "players":[{"id":1,"name":"Anna"},{"id":2,"name":"Ben"}],"me":1,"my_cards":["weapon.rope"],"finished":true,"winner":2}]}"""
        assertEquals(2, BackupJson.read(text).games.single().winner)
    }
}
