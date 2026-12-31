// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/** The file was written by a newer version of the app and must not be touched. */
class NewerVersionException(val version: Int) : Exception("written by a newer version of the app (format $version)")

/**
 * The stored form of a [Game]. Files of every released version must stay readable: add keys, never rename or reuse one, and
 * raise [VERSION] only if an old app would misread the file.
 */
object GameJson {
    const val VERSION = 1

    fun write(game: Game): String = Json.write(
        linkedMapOf(
            "version" to VERSION,
            "id" to game.id,
            "created" to game.created,
            "edition" to game.edition,
            "cards" to game.cards.map { card(it, game.edition) },
            "players" to game.players.map { linkedMapOf("id" to it.id, "name" to it.name) },
            "me" to game.me,
            "my_cards" to game.cards.map { it.key }.filter { it in game.myCards },
            "open_cards" to game.cards.map { it.key }.filter { it in game.openCards },
            "hand_sizes" to game.handSizes.map { (player, size) -> linkedMapOf("player" to player, "size" to size) },
            "entries" to game.entries.map(::entry),
            "marks" to game.marks.map { (cell, mark) -> linkedMapOf("card" to cell.card, "owner" to cell.owner, "mark" to mark) },
            "shown_cards" to game.shownCards.map { linkedMapOf("card" to it.card, "owner" to it.owner) },
            "combine" to game.combine,
            "finished" to game.finished,
        ),
        indent = 1,
    )

    /** The name only where it is not the one of the edition: that one may be corrected in a later version. */
    private fun card(card: Card, edition: String): Map<String, Any?> {
        val original = builtIn(edition, card.key)
        return buildMap {
            put("key", card.key)
            if (original?.category != card.category) put("category", card.category.id)
            if (original?.name != card.name) put("name", card.name)
            if (original?.symbol != card.symbol) put("symbol", card.symbol)
        }
    }

    private fun builtIn(edition: String, key: String): Card? = Editions.of(edition)?.cards?.firstOrNull { it.key == key }

    private fun entry(entry: Entry): Map<String, Any?> = when (entry) {
        is Suspicion -> linkedMapOf(
            "type" to "suspicion", "id" to entry.id, "asker" to entry.asker, "cards" to entry.cards,
            "shower" to entry.shower, "shown" to entry.shown,
        )
        is Accusation -> linkedMapOf("type" to "accusation", "id" to entry.id, "player" to entry.player, "cards" to entry.cards)
    }

    /** Throws a [JsonException] for anything that is not a sound game, a [NewerVersionException] for a file from the future. */
    fun read(text: String): Game {
        val root = Fields(Json.parse(text), "game")
        val version = root.int("version")
        if (version > VERSION) throw NewerVersionException(version)
        val edition = root.string("edition")
        val cards = root.list("cards") { readCard(Fields(it, "card"), edition) }
        val players = root.list("players") { value -> Fields(value, "player").let { Player(it.int("id"), it.string("name")) } }
        val check = Check(cards, players)
        return Game(
            id = root.string("id"),
            created = root.long("created"),
            edition = edition,
            cards = cards,
            players = players,
            me = check.player(root.int("me")),
            myCards = root.list("my_cards") { check.card(it) }.toSet(),
            openCards = root.list("open_cards") { check.card(it) }.toSet(),
            handSizes = root.list("hand_sizes") { value -> Fields(value, "hand size").let { check.player(it.int("player")) to it.int("size") } }.toMap(),
            entries = root.list("entries") { check.entry(Fields(it, "entry")) }.also { check.unique("entry", it.map(Entry::id)) },
            marks = root.list("marks") { value -> Fields(value, "mark").let { check.cell(it) to it.string("mark") } }.toMap(),
            shownCards = root.list("shown_cards") { check.cell(Fields(it, "shown card")) }.toSet(),
            combine = root.boolean("combine"),
            finished = root.boolean("finished"),
        )
    }

    private fun readCard(fields: Fields, edition: String): Card {
        val key = fields.string("key")
        val original = builtIn(edition, key)
        val category = fields.stringOrNull("category")
        return Card(
            key,
            if (category != null) Category.of(category) ?: fail("unknown category $category") else original?.category ?: fail("card $key has no category"),
            fields.stringOrNull("name") ?: original?.name ?: fail("card $key has no name"),
            fields.stringOrNull("symbol") ?: original?.symbol,
        )
    }

    private fun fail(message: String): Nothing = throw JsonException(message)

    /** Makes sure that everything that is named exists. */
    private class Check(cards: List<Card>, players: List<Player>) {
        private val categories = cards.associate { it.key to it.category }
        private val ids = players.map { it.id }.toSet()

        init {
            unique("card", cards.map { it.key })
            unique("player", players.map { it.id })
            if (players.size < 2) fail("a game needs two players")
            if (ids.any { it <= SOLUTION }) fail("invalid id of a player")
            for (category in Category.entries) if (category !in categories.values) fail("no card of the kind ${category.id}")
        }

        fun unique(what: String, keys: List<Any>) {
            val seen = HashSet<Any>()
            for (key in keys) if (!seen.add(key)) fail("$what $key exists twice")
        }

        fun card(key: Any?): String = (key as? String)?.takeIf { it in categories } ?: fail("unknown card $key")

        fun player(id: Int): Int = if (id in ids) id else fail("unknown player $id")

        fun cell(fields: Fields) = Cell(card(fields.string("card")), fields.int("owner").also { if (it != SOLUTION) player(it) })

        fun entry(fields: Fields): Entry {
            val id = fields.int("id")
            val cards = fields.list("cards", ::card)
            if (cards.map { categories[it] } != Category.entries.toList()) fail("entry $id does not name a person, a weapon and a room")
            return when (val type = fields.string("type")) {
                "accusation" -> Accusation(id, player(fields.int("player")), cards)
                "suspicion" -> {
                    val asker = player(fields.int("asker"))
                    val shower = fields.intOrNull("shower")?.let(::player)
                    val shown = fields.stringOrNull("shown")
                    if (shower == asker) fail("entry $id: the asker cannot show a card")
                    if (shown != null && (shower == null || shown !in cards)) fail("entry $id: $shown cannot have been shown")
                    Suspicion(id, asker, cards, shower, shown)
                }
                else -> fail("unknown type of entry $type")
            }
        }
    }

    /** Typed access to a JSON object; [what] names it in messages. */
    private class Fields(value: Any?, private val what: String) {
        private val map = value as? Map<*, *> ?: fail("$what is not an object")

        fun stringOrNull(key: String): String? = map[key]?.let { it as? String ?: fail("$key of $what is not a text") }
        fun string(key: String): String = stringOrNull(key) ?: fail("$what has no $key")
        fun long(key: String): Long = longOrNull(key) ?: fail("$what has no $key")
        fun int(key: String): Int = intOrNull(key) ?: fail("$what has no $key")
        fun intOrNull(key: String): Int? = longOrNull(key)?.let { if (it in Int.MIN_VALUE..Int.MAX_VALUE) it.toInt() else fail("$key of $what is too large") }
        fun boolean(key: String): Boolean = map[key]?.let { it as? Boolean ?: fail("$key of $what is not true or false") } ?: false
        fun <T> list(key: String, read: (Any?) -> T): List<T> =
            (map[key] ?: emptyList<Any?>()).let { it as? List<*> ?: fail("$key of $what is not a list") }.map(read)

        private fun longOrNull(key: String): Long? = map[key]?.let {
            val number = it as? Double ?: fail("$key of $what is not a number")
            number.toLong().takeIf { whole -> whole.toDouble() == number } ?: fail("$key of $what is not a whole number")
        }
    }
}
