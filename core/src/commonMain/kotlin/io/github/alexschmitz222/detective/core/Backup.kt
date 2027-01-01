// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/** What a backup file holds: all games, and the user's own marks and editions. */
data class Backup(val games: List<Game>, val library: Library)

/** What comes of an import: the [library] with what was added to it, the [added] games, and how many were there already. */
data class Merged(val library: Library, val added: List<Game>, val known: Int)

/**
 * Adds a backup to the [games] and the [own] library that are there. Nothing that is there changes: a game that went on since,
 * or on another phone, comes as one more game, and a mark or an edition whose key is taken gets a new one.
 */
fun Backup.mergeInto(games: List<Game>, own: Library): Merged {
    var result = own
    val marks = library.marks.associate { mark ->
        val same = result.marks.firstOrNull { it.sign == mark.sign && it.meaning == mark.meaning }
        if (same == null) result = if (result.mark(mark.key) == null) result.copy(marks = result.marks + mark)
        else result.addMark(mark.sign, mark.meaning).let { if (mark.deleted) it.deleteMark(it.marks.last().key) else it }
        mark.key to (same ?: result.marks.last()).key
    }
    val editions = library.editions.associate { edition ->
        val same = result.editions.firstOrNull { it.name == edition.name && it.cards == edition.cards }
        if (same == null) result = result.putEdition(edition.copy(key = freeKey(edition.key, result.editions.map { it.key })))
        edition.key to (same ?: result.editions.last()).key
    }
    val all = games.toMutableList()
    val added = this.games.mapNotNull { game ->
        fun moved(mark: String?): String? = marks[mark] ?: mark
        val moved = game.copy(
            edition = editions[game.edition] ?: game.edition, marks = game.marks.mapValues { (_, mark) -> marks[mark] ?: mark },
            changes = game.changes.map { if (it is MarkChange) it.copy(before = moved(it.before), after = moved(it.after)) else it },
        )
        if (all.any { it.copy(id = moved.id) == moved }) return@mapNotNull null
        // The id becomes the name of a file, and this one comes from outside.
        val id = if (GAME_ID.matches(moved.id)) moved.id else "g${moved.created}"
        moved.copy(id = freeKey(id, all.map { it.id })).also { all += it }
    }
    return Merged(result, added, this.games.size - added.size)
}

private val GAME_ID = Regex("[A-Za-z0-9]{1,40}(-[0-9]{1,6})?")

private fun freeKey(wanted: String, taken: List<String>): String =
    if (wanted !in taken) wanted else generateSequence(2) { it + 1 }.map { "${wanted.substringBefore('-')}-$it" }.first { it !in taken }

/** The backup file; the same rules as for [GameJson], and its games and library are written in the same way as in the app. */
object BackupJson {
    const val VERSION = 1
    /** With the first name of the app: backups of that time can still be read, and the other way round. */
    private const val KIND = "clue-detective-backup"

    fun write(backup: Backup): String = Json.write(
        linkedMapOf(
            "kind" to KIND, "version" to VERSION,
            "library" to LibraryJson.content(backup.library), "games" to backup.games.map(GameJson::content),
        ),
        indent = 1,
    )

    /** Throws a [JsonException] for anything that is not a sound backup, a [NewerVersionException] for a file from the future. */
    fun read(text: String): Backup {
        val root = Fields(Json.parse(text), "backup")
        if (root.string("kind") != KIND) unsound("not a backup of this app")
        val version = root.int("version")
        if (version > VERSION) throw NewerVersionException(version)
        return Backup(root.list("games", GameJson::readContent), LibraryJson.readContent(root.value("library")))
    }
}
