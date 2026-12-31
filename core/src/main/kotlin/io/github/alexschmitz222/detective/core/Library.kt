// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/** A symbol is stored with its kind in front: a Material Design Icon by its name, or any sign the user typed. */
object Symbols {
    const val MDI = "mdi:"
    const val EMOJI = "emoji:"
}

/** A mark for the table that the user made up: a [sign], usually an emoji, and what it means. [key] is stored in games. */
data class OwnMark(val key: String, val sign: String, val meaning: String, val deleted: Boolean = false)

/** What the user added to the app and can use in every game. */
data class Library(val marks: List<OwnMark> = emptyList(), val editions: List<Edition> = emptyList()) {
    /** The marks that can still be chosen. */
    val offered: List<OwnMark> get() = marks.filter { !it.deleted }

    fun mark(key: String?): OwnMark? = marks.firstOrNull { it.key == key }

    /** All editions, the user's own first: whoever made one plays with it. */
    val allEditions: List<Edition> get() = editions + Editions.builtIn

    fun edition(key: String): Edition? = allEditions.firstOrNull { it.key == key }

    fun addMark(sign: String, meaning: String): Library {
        // Deleted ones stay in the list, so a number is never given twice.
        val number = (marks.mapNotNull { it.key.removePrefix(OWN).toIntOrNull() }.maxOrNull() ?: 0) + 1
        return copy(marks = marks + OwnMark(OWN + number, sign, meaning))
    }

    fun changeMark(mark: OwnMark): Library = copy(marks = marks.map { if (it.key == mark.key) mark else it })

    /** Old games still show it. */
    fun deleteMark(key: String): Library = copy(marks = marks.map { if (it.key == key) it.copy(deleted = true) else it })

    /** Takes the place of the edition with the same key, or comes last. Games that were begun with it keep their cards. */
    fun putEdition(edition: Edition): Library =
        if (editions.any { it.key == edition.key }) copy(editions = editions.map { if (it.key == edition.key) edition else it })
        else copy(editions = editions + edition)

    fun deleteEdition(key: String): Library = copy(editions = editions.filter { it.key != key })

    companion object {
        /** The keys of everything the user made begin with it; no built-in key does. */
        const val OWN = "own."
    }
}

/** The stored form of the [Library]; the same rules as for [GameJson]. */
object LibraryJson {
    const val VERSION = 1

    fun write(library: Library): String = Json.write(content(library), indent = 1)

    internal fun content(library: Library): Map<String, Any?> =
        linkedMapOf(
            "version" to VERSION,
            "marks" to library.marks.map { linkedMapOf("key" to it.key, "sign" to it.sign, "meaning" to it.meaning, "deleted" to it.deleted) },
            "editions" to library.editions.map { edition ->
                linkedMapOf("key" to edition.key, "name" to edition.name, "cards" to edition.cards.map { GameJson.writeCard(it, edition.key) })
            },
        )

    /** Throws a [JsonException] for anything that is not sound, a [NewerVersionException] for a file from the future. */
    fun read(text: String): Library = readContent(Json.parse(text))

    internal fun readContent(content: Any?): Library {
        val root = Fields(content, "library")
        val version = root.int("version")
        if (version > VERSION) throw NewerVersionException(version)
        val marks = root.list("marks") { value -> Fields(value, "mark").let { OwnMark(own(it), it.string("sign"), it.string("meaning"), it.boolean("deleted")) } }
        val editions = root.list("editions") { value ->
            val fields = Fields(value, "edition")
            val key = own(fields)
            Edition(key, fields.list("cards") { GameJson.readCard(Fields(it, "card"), key) }, fields.string("name"))
        }
        for (keys in listOf(marks.map { it.key }, editions.map { it.key }) + editions.map { edition -> edition.cards.map { it.key } })
            if (keys.size != keys.toSet().size) unsound("a key exists twice")
        for (edition in editions) for (category in Category.entries)
            if (edition.cards.none { it.category == category }) unsound("edition ${edition.key} has no card of the kind ${category.id}")
        return Library(marks, editions)
    }

    private fun own(fields: Fields): String = fields.string("key").also { if (!it.startsWith(Library.OWN)) unsound("$it is not a key of the user's own") }
}
