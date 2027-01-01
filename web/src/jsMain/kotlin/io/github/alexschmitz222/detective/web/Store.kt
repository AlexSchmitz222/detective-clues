// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.GameJson
import io.github.alexschmitz222.detective.core.JsonException
import io.github.alexschmitz222.detective.core.Library
import io.github.alexschmitz222.detective.core.LibraryJson
import io.github.alexschmitz222.detective.core.NewerVersionException

/** Texts by name, as the browser keeps them for this website. */
interface Shelf {
    val names: List<String>
    operator fun get(name: String): String?

    /** False: it could not be stored, and what was there before is still there. */
    fun put(name: String, text: String): Boolean
    fun remove(name: String)
}

/** A game on the [Shelf]. */
sealed interface Stored {
    val id: String
}

data class Readable(val game: Game) : Stored {
    override val id get() = game.id
}

/** Damaged, or of a [newer] version of the app. It is shown and never overwritten. */
data class Unreadable(override val id: String, val newer: Boolean) : Stored

/** Everything the app keeps. The names are stored and never change. They begin with the app: other pages of the address share the [shelf]. */
class Store(private val shelf: Shelf) {
    /** The latest first; what cannot be read comes last. */
    fun games(): List<Stored> = shelf.names.filter { it.startsWith(GAME) }.map { read(it.removePrefix(GAME)) }
        .sortedWith(compareByDescending<Stored> { (it as? Readable)?.game?.created ?: Long.MIN_VALUE }.thenBy { it.id })

    private fun read(id: String): Stored = try {
        val game = GameJson.read(shelf[GAME + id].orEmpty())
        if (game.id == id) Readable(game) else Unreadable(id, newer = false)
    } catch (e: NewerVersionException) {
        Unreadable(id, newer = true)
    } catch (e: JsonException) {
        Unreadable(id, newer = false)
    }

    fun save(game: Game): Boolean = shelf.put(GAME + game.id, GameJson.write(game))

    fun delete(id: String) = shelf.remove(GAME + id)

    /** Null: there is one, but this version cannot read it. It must not be overwritten then. */
    fun library(): Library? = try {
        shelf[LIBRARY]?.let(LibraryJson::read) ?: Library()
    } catch (e: NewerVersionException) {
        null
    } catch (e: JsonException) {
        null
    }

    /** False as well if there is one that this version cannot read. */
    fun save(library: Library): Boolean = library() != null && shelf.put(LIBRARY, LibraryJson.write(library))

    fun setting(name: String): String? = shelf[SETTING + name]

    fun set(name: String, value: String?) {
        if (value == null) shelf.remove(SETTING + name) else shelf.put(SETTING + name, value)
    }

    /** Nothing of the app is left; what other pages of the address keep stays. */
    fun clear() = shelf.names.filter { it.startsWith(APP) }.forEach(shelf::remove)

    companion object {
        /** The first name of the app. */
        const val APP = "clue-detective."
        private const val GAME = APP + "game."
        private const val LIBRARY = APP + "library"
        private const val SETTING = APP + "setting."
    }
}
