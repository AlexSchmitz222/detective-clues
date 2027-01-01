// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/** The file was written by a newer version of the app and must not be touched. */
class NewerVersionException(val version: Int) : Exception("written by a newer version of the app (format $version)")

/**
 * The stored form of a [Game]. Files of every released version must stay readable: add keys, never rename or reuse one, and
 * raise [VERSION] only if an old app would misread the file.
 */
object GameJson {
    const val VERSION = 2

    /** The format of all files without an [OneOf], which apps before 0.9.0 do not know. They can go on reading these. */
    private const val FIRST_VERSION = 1

    fun write(game: Game): String = Json.write(content(game), indent = 1)

    internal fun content(game: Game): Map<String, Any?> =
        linkedMapOf(
            "version" to if (game.entries.any { it is OneOf } || game.changes.any { it is EntryChange && (it.before is OneOf || it.after is OneOf) }) VERSION else FIRST_VERSION,
            "id" to game.id,
            "created" to game.created,
            "edition" to game.edition,
            "cards" to game.cards.map { writeCard(it, game.edition) },
            "players" to game.players.map { linkedMapOf("id" to it.id, "name" to it.name) },
            "me" to game.me,
            "my_cards" to game.cards.map { it.key }.filter { it in game.myCards },
            "open_cards" to game.cards.map { it.key }.filter { it in game.openCards },
            "hand_sizes" to handSizes(game.handSizes),
            "entries" to game.entries.map(::entry),
            "marks" to game.marks.map { (cell, mark) -> linkedMapOf("card" to cell.card, "owner" to cell.owner, "mark" to mark) },
            "shown_cards" to game.shownCards.map { linkedMapOf("card" to it.card, "owner" to it.owner) },
            "help" to game.help.id,
            "combine" to (game.help == Help.COMBINE),
            "finished" to game.finished,
            "winner" to game.winner,
            "changes" to game.changes.map(::change),
        )

    /** The name only where it is not the one of the edition: that one may be corrected in a later version. */
    internal fun writeCard(card: Card, edition: String): Map<String, Any?> {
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
        is OneOf -> linkedMapOf("type" to "one_of", "id" to entry.id, "player" to entry.player, "cards" to entry.cards)
    }

    private fun change(change: Change): Map<String, Any?> = when (change) {
        is MarkChange -> linkedMapOf(
            "at" to change.at, "type" to "mark", "card" to change.cell.card, "owner" to change.cell.owner, "before" to change.before, "after" to change.after,
        )
        is SeenChange -> linkedMapOf("at" to change.at, "type" to "seen", "card" to change.cell.card, "owner" to change.cell.owner, "seen" to change.seen)
        is EntryChange -> linkedMapOf(
            "at" to change.at, "type" to "entry", "index" to change.index, "before" to change.before?.let(::entry), "after" to change.after?.let(::entry),
        )
        is BasisChange -> linkedMapOf("at" to change.at, "type" to "basis", "before" to basis(change.before), "after" to basis(change.after))
    }

    private fun basis(basis: Basis): Map<String, Any?> = linkedMapOf(
        "my_cards" to basis.myCards.toList(), "open_cards" to basis.openCards.toList(), "hand_sizes" to handSizes(basis.handSizes),
        "help" to basis.help.id, "combine" to (basis.help == Help.COMBINE),
    )

    private fun handSizes(sizes: Map<Int, Int>) = sizes.map { (player, size) -> linkedMapOf("player" to player, "size" to size) }

    /** Throws a [JsonException] for anything that is not a sound game, a [NewerVersionException] for a file from the future. */
    fun read(text: String): Game = readContent(Json.parse(text))

    internal fun readContent(content: Any?): Game {
        val root = Fields(content, "game")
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
            handSizes = check.handSizes(root),
            entries = root.list("entries") { check.entry(Fields(it, "entry")) }.also { check.unique("entry", it.map(Entry::id)) },
            marks = root.list("marks") { value -> Fields(value, "mark").let { check.cell(it) to it.string("mark") } }.toMap(),
            shownCards = root.list("shown_cards") { check.cell(Fields(it, "shown card")) }.toSet(),
            help = help(root),
            finished = root.boolean("finished"),
            winner = root.intOrNull("winner")?.let(check::player),
            changes = root.list("changes") { check.change(Fields(it, "change")) },
        )
    }

    /** Until 0.8.0 there was only "combine", and apps of that time still read it. */
    private fun help(fields: Fields): Help = Help.of(fields.stringOrNull("help")) ?: if (fields.boolean("combine")) Help.COMBINE else Help.FILL

    internal fun readCard(fields: Fields, edition: String): Card {
        val key = fields.string("key")
        val original = builtIn(edition, key)
        val category = fields.stringOrNull("category")
        return Card(
            key,
            if (category != null) Category.of(category) ?: unsound("unknown category $category") else original?.category ?: unsound("card $key has no category"),
            fields.stringOrNull("name") ?: original?.name ?: unsound("card $key has no name"),
            fields.stringOrNull("symbol") ?: original?.symbol,
        )
    }

    /** Makes sure that everything that is named exists. */
    private class Check(cards: List<Card>, players: List<Player>) {
        private val categories = cards.associate { it.key to it.category }
        private val ids = players.map { it.id }.toSet()

        init {
            unique("card", cards.map { it.key })
            unique("player", players.map { it.id })
            if (players.size < 2) unsound("a game needs two players")
            if (ids.any { it <= SOLUTION }) unsound("invalid id of a player")
            for (category in Category.entries) if (category !in categories.values) unsound("no card of the kind ${category.id}")
        }

        fun unique(what: String, keys: List<Any>) {
            val seen = HashSet<Any>()
            for (key in keys) if (!seen.add(key)) unsound("$what $key exists twice")
        }

        fun card(key: Any?): String = (key as? String)?.takeIf { it in categories } ?: unsound("unknown card $key")

        fun player(id: Int): Int = if (id in ids) id else unsound("unknown player $id")

        fun cell(fields: Fields) = Cell(card(fields.string("card")), fields.int("owner").also { if (it != SOLUTION) player(it) })

        fun handSizes(fields: Fields): Map<Int, Int> =
            fields.list("hand_sizes") { value -> Fields(value, "hand size").let { player(it.int("player")) to it.int("size") } }.toMap()

        private fun basis(fields: Fields) =
            Basis(fields.list("my_cards", ::card).toSet(), fields.list("open_cards", ::card).toSet(), handSizes(fields), help(fields))

        fun change(fields: Fields): Change {
            val at = fields.long("at")
            fun entryOrNull(key: String) = fields.valueOrNull(key)?.let { entry(Fields(it, "entry")) }
            return when (val type = fields.string("type")) {
                "mark" -> MarkChange(at, cell(fields), fields.stringOrNull("before"), fields.stringOrNull("after"))
                "seen" -> SeenChange(at, cell(fields), fields.boolean("seen"))
                "entry" -> EntryChange(at, fields.int("index"), entryOrNull("before"), entryOrNull("after"))
                "basis" -> BasisChange(at, basis(Fields(fields.value("before"), "basis")), basis(Fields(fields.value("after"), "basis")))
                else -> unsound("unknown type of change $type")
            }
        }

        fun entry(fields: Fields): Entry {
            val id = fields.int("id")
            val cards = fields.list("cards", ::card)
            if (cards.map { categories[it] } != Category.entries.toList()) unsound("entry $id does not name a person, a weapon and a room")
            return when (val type = fields.string("type")) {
                "accusation" -> Accusation(id, player(fields.int("player")), cards)
                "one_of" -> OneOf(id, player(fields.int("player")), cards)
                "suspicion" -> {
                    val asker = player(fields.int("asker"))
                    val shower = fields.intOrNull("shower")?.let(::player)
                    val shown = fields.stringOrNull("shown")
                    if (shower == asker) unsound("entry $id: the asker cannot show a card")
                    if (shown != null && (shower == null || shown !in cards)) unsound("entry $id: $shown cannot have been shown")
                    Suspicion(id, asker, cards, shower, shown)
                }
                else -> unsound("unknown type of entry $type")
            }
        }
    }
}
