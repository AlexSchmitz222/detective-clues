// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/** The owner of the three hidden cards. The ids of players start at 1. */
const val SOLUTION = 0

data class Player(val id: Int, val name: String)

/** One field of the table: a card and who may have it, a player or [SOLUTION]. */
data class Cell(val card: String, val owner: Int)

/** What can stand in a [Cell]. The keys are stored, never change them. */
object Marks {
    const val YES = "yes"
    const val NO = "no"
    const val MAYBE = "maybe"
    val builtIn = listOf(NO, YES, MAYBE)

    /** A tap on a field goes round: empty, no, yes, maybe, empty. An unknown mark becomes empty. */
    fun next(mark: String?): String? = if (mark == null) builtIn.first() else builtIn.getOrNull(builtIn.indexOf(mark) + 1).takeIf { mark in builtIn }
}

/** Something that happened at the table. [cards] are the keys of a person, a weapon and a room, in this order. */
sealed interface Entry {
    val id: Int
    val cards: List<String>
}

/** [asker] named three cards; [shower] showed one of them ([shown], if I saw it), or nobody could. */
data class Suspicion(
    override val id: Int, val asker: Int, override val cards: List<String>, val shower: Int?, val shown: String?,
) : Entry

/** [player] has at least one of these cards, such as somebody who showed one to another player. */
data class OneOf(override val id: Int, val player: Int, override val cards: List<String>) : Entry

/** [player] accused and was wrong: not all three cards are the solution. */
data class Accusation(override val id: Int, val player: Int, override val cards: List<String>) : Entry

/**
 * One game as the user noted it. The order of [players] is the order of the seats. [entries] and [marks] are the truth;
 * whatever follows from them is worked out anew and never stored.
 */
data class Game(
    val id: String,
    val created: Long,
    val edition: String,
    val cards: List<Card>,
    val players: List<Player>,
    val me: Int,
    val myCards: Set<String>,
    /** Cards that lie open on the table because they could not be dealt evenly. */
    val openCards: Set<String> = emptySet(),
    val handSizes: Map<Int, Int> = emptyMap(),
    val entries: List<Entry> = emptyList(),
    val marks: Map<Cell, String> = emptyMap(),
    /** Cards of mine that another player saw without a suspicion in [entries] that says so; see [seen]. */
    val shownCards: Set<Cell> = emptySet(),
    val help: Help = Help.FILL,
    val finished: Boolean = false,
    /** Who solved the case in a [finished] game; null: nobody, or it was not said. */
    val winner: Int? = null,
    /** What the user did, the oldest first; see [record]. Games from before 0.4.0 begin without. */
    val changes: List<Change> = emptyList(),
)

/** Who has one of the three cards, without anybody saying which; null if the [entry] does not say that. */
fun Game.holder(entry: Entry): Int? = when (entry) {
    is OneOf -> entry.player
    is Suspicion -> entry.shower.takeIf { entry.shown == null && it != me }
    is Accusation -> null
}

/** Whether the notes are covered, if the user or the phone has [hidden] them. Nothing in a finished game is a secret any more. */
fun Game.covered(hidden: Boolean): Boolean = hidden && !finished

fun Game.card(key: String): Card = cards.first { it.key == key }

fun Game.player(id: Int): Player = players.first { it.id == id }

/** Everybody but [asker], in the order in which they answer. */
fun Game.answering(asker: Int): List<Int> {
    val seat = players.indexOfFirst { it.id == asker }
    return List(players.size - 1) { players[(seat + 1 + it) % players.size].id }
}

/** Who had none of the three cards: the players after the asker up to the one who showed, or all others if nobody did. */
fun Game.passed(suspicion: Suspicion): List<Int> = answering(suspicion.asker).takeWhile { it != suspicion.shower }

/** Who probably asks next: the player after the last one who did, at first the first player. */
fun Game.nextAsker(): Int {
    val last = entries.lastOrNull { it is Suspicion } as Suspicion? ?: return players.first().id
    return answering(last.asker).first()
}

/** The cards of which I may have seen one when [shower] showed something to [asker]; empty if I was not part of it. */
fun Game.visible(cards: List<String>, asker: Int, shower: Int?): List<String> = when (me) {
    shower -> cards.filter { it in myCards }
    asker -> if (shower == null) emptyList() else cards.filter { it !in myCards && it !in openCards }
    else -> emptyList()
}

/** What is certain from the cards in my hand and on the table alone. */
fun Game.fixed(): Map<Cell, String> = buildMap {
    val owners = listOf(SOLUTION) + players.map { it.id }
    for (card in cards) {
        val mine = card.key in myCards
        val known = mine || card.key in openCards
        for (owner in owners) when {
            owner == me -> put(Cell(card.key, owner), if (mine) Marks.YES else Marks.NO)
            known -> put(Cell(card.key, owner), Marks.NO)
        }
    }
}

/**
 * What the entries say directly: who passed has none of the three cards, and who showed me one has it. Nothing is combined
 * here; that would be more than keeping the notes.
 */
fun Game.noted(): Map<Cell, String> {
    val none = HashMap<Cell, String>()
    val has = HashMap<Cell, String>()
    for (suspicion in entries.filterIsInstance<Suspicion>()) {
        for (player in passed(suspicion)) for (card in suspicion.cards) none[Cell(card, player)] = Marks.NO
        val shown = suspicion.shown
        val shower = suspicion.shower
        if (shown == null || shower == null || shower == me) continue
        for (owner in listOf(SOLUTION) + players.map { it.id }) if (owner != shower) none[Cell(shown, owner)] = Marks.NO
        has[Cell(shown, shower)] = Marks.YES
    }
    return none + has
}

/**
 * The rest of the row beside a tick of mine: a card is only in one place. My other ticks and crosses in the row stay as they
 * are, so that a contradiction can be seen and corrected. [known]: a mark under such a field is not on the screen.
 */
private fun Game.besideTicks(known: Set<Cell>): Map<Cell, String> = buildMap {
    for ((ticked, mark) in marks) if (mark == Marks.YES && ticked !in known) for (owner in listOf(SOLUTION) + players.map { it.id }) {
        val cell = Cell(ticked.card, owner)
        if (marks[cell] != Marks.YES && marks[cell] != Marks.NO) put(cell, Marks.NO)
    }
}

/** Every field that needs no mark of mine: [fixed], [noted], and the crosses beside my own ticks. As on paper only the first. */
fun Game.certain(): Map<Cell, String> = if (help == Help.PAPER) fixed() else (noted() + fixed()).let { known -> besideTicks(known.keys) + known }

/** Which of my cards I showed to whom because of a suspicion. As on paper, one has to keep that in mind. */
fun Game.seenInEntries(): Set<Cell> = if (help == Help.PAPER) emptySet() else
    entries.filterIsInstance<Suspicion>().filter { it.shower == me }.mapNotNull { s -> s.shown?.let { Cell(it, s.asker) } }.toSet()

/** Which of my cards another player knows. To show the same one again tells nothing new. */
fun Game.seen(): Set<Cell> = shownCards + seenInEntries()

/** Which of my cards all others know: nobody takes them for the solution any more. */
fun Game.seenByAll(): Set<String> = seen().let { seen -> myCards.filter { card -> answering(me).all { Cell(card, it) in seen } }.toSet() }

/** Notes that the player of [cell] saw this card of mine, or takes the note back. */
fun Game.toggleSeen(cell: Cell): Game = copy(shownCards = if (cell in shownCards) shownCards - cell else shownCards + cell)

fun Game.nextEntryId(): Int = (entries.maxOfOrNull { it.id } ?: 0) + 1

/** Takes the place of the entry with the same id, or comes last. */
fun Game.put(entry: Entry): Game =
    if (entries.any { it.id == entry.id }) copy(entries = entries.map { if (it.id == entry.id) entry else it })
    else copy(entries = entries + entry)

/** Puts a deleted [entry] back to where it was. Its number can have been given to another one meanwhile; then it gets a new one. */
fun Game.restore(entry: Entry, index: Int): Game {
    val free = entries.none { it.id == entry.id }
    val back = if (free) entry else when (entry) {
        is Suspicion -> entry.copy(id = nextEntryId())
        is Accusation -> entry.copy(id = nextEntryId())
        is OneOf -> entry.copy(id = nextEntryId())
    }
    return copy(entries = entries.toMutableList().apply { add(index.coerceIn(0, size), back) })
}

/**
 * Crosses these [cards] out for a [player] who has none of them. One that the player has shown keeps its tick, see [OneOfDraft.shown]: a cross
 * under it would not be on the screen.
 */
fun Game.without(player: Int, cards: List<String>): Game {
    val fixed = fixed()
    val certain = certain()
    return copy(marks = marks + cards.map { Cell(it, player) }.filter { it !in fixed && certain[it] != Marks.YES }.associateWith { Marks.NO })
}

fun Game.mark(cell: Cell, mark: String?): Game = copy(marks = if (mark == null) marks - cell else marks + (cell to mark))

/**
 * Other cards in my hand or on the table: what I had marked in fields that are certain now would only be in the way. With
 * another number of cards it is open again who has how many.
 */
fun Game.withCards(mine: Set<String>, open: Set<String>): Game {
    val sameNumber = mine.size == myCards.size && open.size == openCards.size
    val changed = copy(myCards = mine, openCards = open, handSizes = if (sameNumber) handSizes else emptyMap())
    return changed.copy(marks = changed.marks - changed.fixed().keys, shownCards = shownCards.filter { it.card in mine }.toSet())
}

/**
 * How many cards this player has; null if that cannot be told. If the cards cannot be dealt evenly and nobody said who got
 * one more, both numbers are possible. An unusual number in my own hand says that the cards were dealt in another way.
 */
fun Game.handSize(player: Int): IntRange? {
    handSizes[player]?.let { return it..it }
    if (player == me) return myCards.size..myCards.size
    return Deal.usual(cards.size, openCards.size, players.size).takeIf { myCards.size in it }
}

/** How the cards are dealt, and what can be wrong with the ones somebody says to have. */
object Deal {
    private fun dealt(cards: Int, open: Int) = (cards - Category.entries.size - open).coerceAtLeast(0)

    /** How many cards each player gets if they are dealt as evenly as possible. */
    fun usual(cards: Int, open: Int, players: Int): IntRange = dealt(cards, open).let { it / players..(it + players - 1) / players }

    /** How many of the others have one card more, if I have [mine]; 0 if there is nothing to ask. */
    fun othersWithMore(cards: Int, open: Int, players: Int, mine: Int): Int {
        val usual = usual(cards, open, players)
        if (usual.first == usual.last || mine !in usual) return 0
        return dealt(cards, open) % players - if (mine == usual.last) 1 else 0
    }

    /** The number of cards of each of the [players], if [more] names all others who have one more; else empty. */
    fun sizes(cards: Int, open: Int, players: List<Int>, me: Int, mine: Int, more: Set<Int>): Map<Int, Int> {
        val others = more - me
        val asked = othersWithMore(cards, open, players.size, mine)
        if (asked == 0 || others.size != asked) return emptyMap()
        val least = usual(cards, open, players.size).first
        return players.associateWith { if (it == me) mine else if (it in others) least + 1 else least }
    }

    /** The kinds of which all cards are [known], although one of them must be the solution. */
    fun impossible(cards: List<Card>, known: Set<String>): List<Category> =
        Category.entries.filter { category -> cards.filter { it.category == category }.all { it.key in known } }
}
