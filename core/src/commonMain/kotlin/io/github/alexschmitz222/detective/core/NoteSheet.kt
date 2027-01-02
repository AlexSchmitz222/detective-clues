// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/** Who says what stands in a field: the user, the cards and entries by themselves, or combining. */
enum class Origin { MINE, CERTAIN, DERIVED }

/**
 * What stands in a field: one of the built-in [Marks] or nothing, and a [note], the key of a mark of the user's own. [seen]: it is
 * a card of mine and this player has seen it, or in the column of the solution all have. [among]: the numbers of the entries that say
 * that this player has one of three cards, as long as it can be this one; empty if the user does not want them.
 */
data class Field(val mark: String?, val origin: Origin, val note: String? = null, val seen: Boolean = false, val among: List<Int> = emptyList())

private const val MAX_NUMBERS = 3

/**
 * What the app writes by itself into the fields of somebody who has one of three cards: the small [numbers] of the entries, and [questions]
 * marks in the empty ones. Both only repeat what was entered, so they are there on every level of help, and the user decides about each.
 */
data class OneOfSigns(val numbers: Boolean = true, val questions: Boolean = false)

/**
 * What can stand in the corner of a field for [Field.among], the longest first: the first one that fits is taken, as a number that is cut off
 * would be the one of another entry. Empty if there is nothing.
 */
val Field.numbers: List<String>
    get() {
        if (among.isEmpty()) return emptyList()
        val all = among.takeIf { it.size <= MAX_NUMBERS }?.joinToString(" ")
        return listOfNotNull(all) + (MAX_NUMBERS - 1 downTo 1).filter { it < among.size }.map { among.takeLast(it).joinToString(" ", prefix = "… ") } + "…"
    }

/**
 * The whole table of a [game] as it is shown. [derived] is what combining has found, empty without it. [signs]: how it shows that a field can
 * be the one of three.
 */
class NoteSheet(val game: Game, private val derived: Map<Cell, Boolean>, private val signs: OneOfSigns = OneOfSigns()) {
    private val certain = game.certain()
    private val seen = game.seen() + game.seenByAll().map { Cell(it, SOLUTION) }

    /** As it is done on paper: the same small number with each of the three cards, until one of them has a tick. */
    private val among: Map<Cell, List<Int>> = buildMap<Cell, MutableList<Int>> {
        game.entries.forEachIndexed { index, entry ->
            val cells = game.holder(entry)?.let { player -> entry.cards.map { Cell(it, player) } }.orEmpty()
            if (cells.none { plain(it).mark == Marks.YES }) for (cell in cells) if (plain(cell).mark != Marks.NO) getOrPut(cell, ::mutableListOf).add(index + 1)
        }
    }

    operator fun get(cell: Cell): Field {
        val field = plain(cell)
        val numbers = among[cell] ?: return field
        return field.copy(mark = field.mark ?: Marks.MAYBE.takeIf { signs.questions && field.note == null }, among = numbers.takeIf { signs.numbers }.orEmpty())
    }

    /** The mark that a tap puts into this field. The question mark that stands there by itself is not offered a second time. */
    fun next(cell: Cell): String? {
        val own = game.marks[cell]
        if (!signs.questions || NoteSheet(game.mark(cell, null), derived, signs)[cell].mark != Marks.MAYBE) return Marks.next(own)
        return Marks.next(own.takeIf { it != Marks.MAYBE }).takeIf { it != Marks.MAYBE }
    }

    private fun plain(cell: Cell): Field {
        val own = game.marks[cell]
        val note = own?.takeIf { it !in Marks.builtIn }
        val known = certain[cell]
        val found = derived[cell]
        return when {
            known != null -> Field(known, Origin.CERTAIN, note, cell in seen)
            found != null && own != Marks.YES && own != Marks.NO -> Field(if (found) Marks.YES else Marks.NO, Origin.DERIVED, note)
            else -> Field(own.takeIf { note == null }, Origin.MINE, note)
        }
    }

    /** The cards of this [category] that can still be the solution, as far as the table says; one with a tick is the only one. */
    fun candidates(category: Category): List<Card> {
        val cards = game.cards.filter { it.category == category }
        fun marked(card: Card) = plain(Cell(card.key, SOLUTION)).mark
        return cards.filter { marked(it) == Marks.YES }.ifEmpty { cards.filter { marked(it) != Marks.NO } }
    }

    /** Whether the solution has exactly one tick in this [category]. */
    fun found(category: Category): Boolean = game.cards.count { it.category == category && plain(Cell(it.key, SOLUTION)).mark == Marks.YES } == 1

    /** The three cards of the solution, once each of them has a tick. */
    val solution: List<Card>? get() = if (Category.entries.all(::found)) Category.entries.flatMap(::candidates) else null

    /** All fields, card by card. */
    val cells: List<Cell> get() = game.cards.flatMap { card -> (listOf(SOLUTION) + game.players.map { it.id }).map { Cell(card.key, it) } }
}
