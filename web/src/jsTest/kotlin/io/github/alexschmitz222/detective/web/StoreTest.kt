// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.Editions
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.Library
import io.github.alexschmitz222.detective.core.OwnMark
import io.github.alexschmitz222.detective.core.Player
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StoreTest {
    private class Memory(val texts: MutableMap<String, String> = linkedMapOf(), var full: Boolean = false) : Shelf {
        override val names get() = texts.keys.toList()
        override fun get(name: String) = texts[name]
        override fun put(name: String, text: String) = !full.also { if (!it) texts[name] = text }
        override fun remove(name: String) { texts.remove(name) }
    }

    private val shelf = Memory()
    private val store = Store(shelf)

    private fun game(id: String, created: Long) = Editions.builtIn.first().let { edition ->
        Game(id, created, edition.key, edition.cards, listOf(Player(1, "Anna"), Player(2, "Ben")), me = 1, myCards = setOf("weapon.rope"))
    }

    @Test
    fun gamesComeBackTheLatestFirst() {
        val games = listOf(game("a", 1), game("b", 3), game("c", 2))
        for (game in games) assertTrue(store.save(game))
        assertEquals(listOf("b", "c", "a"), store.games().map { it.id })
        assertEquals(games[1], (store.games().first() as Readable).game)
        store.delete("b")
        assertEquals(listOf("c", "a"), store.games().map { it.id })
    }

    /** They are stored on the devices of the users; a change here would lose their games. */
    @Test
    fun theNamesNeverChange() {
        store.save(game("g1", 1))
        store.save(Library())
        store.set("theme", "dark")
        assertEquals(setOf("clue-detective.game.g1", "clue-detective.library", "clue-detective.setting.theme"), shelf.texts.keys)
    }

    @Test
    fun whatOtherPagesOfTheAddressKeepIsNotTouched() {
        shelf.texts["other.game.x"] = "theirs"
        assertEquals(emptyList(), store.games())
        assertEquals("theirs", shelf.texts["other.game.x"])
    }

    @Test
    fun whatCannotBeReadIsShownLastAndLeftAlone() {
        store.save(game("good", 1))
        val broken = mapOf("damaged" to "{\"version\": 1", "empty" to "", "newer" to "{\"version\": 999}")
        for ((id, text) in broken) shelf.texts["clue-detective.game.$id"] = text
        assertEquals(listOf("good", "damaged", "empty", "newer"), store.games().map { it.id })
        assertEquals(listOf(false, false, true), store.games().drop(1).map { (it as Unreadable).newer })
        for ((id, text) in broken) assertEquals(text, shelf.texts["clue-detective.game.$id"])
    }

    @Test
    fun aGameUnderTheNameOfAnotherIsNotTakenForIt() {
        store.save(game("a", 1))
        shelf.texts["clue-detective.game.b"] = shelf.texts.getValue("clue-detective.game.a")
        assertEquals(listOf(Readable(game("a", 1)), Unreadable("b", newer = false)), store.games())
    }

    @Test
    fun aFullShelfIsToldAndKeepsWhatWasThere() {
        store.save(game("a", 1))
        shelf.full = true
        assertFalse(store.save(game("a", 2)))
        assertEquals(Readable(game("a", 1)), store.games().single())
    }

    @Test
    fun theLibraryIsEmptyAtFirstAndNullWhenItCannotBeRead() {
        assertEquals(Library(), store.library())
        val library = Library(marks = listOf(OwnMark("own.1", "🔍", "asked twice")))
        store.save(library)
        assertEquals(library, store.library())
        shelf.texts["clue-detective.library"] = "{\"version\": 999}"
        assertNull(store.library())
        // Nor is it overwritten: a newer version of the app can still read it.
        assertFalse(store.save(library))
        assertEquals("{\"version\": 999}", shelf.texts["clue-detective.library"])
    }

    @Test
    fun aSettingCanBeTakenBack() {
        store.set("language", "de")
        assertEquals("de", store.setting("language"))
        store.set("language", null)
        assertNull(store.setting("language"))
    }
}
