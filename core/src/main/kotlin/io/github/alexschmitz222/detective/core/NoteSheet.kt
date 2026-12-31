// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/** Who says what stands in a field: the user, the cards and entries by themselves, or combining. */
enum class Origin { MINE, CERTAIN, DERIVED }

/**
 * What stands in a field: one of the built-in [Marks] or nothing, and a [note], the key of a mark of the user's own. [seen]: it is
 * a card of mine and this player has seen it, or in the column of the solution all have.
 */
data class Field(val mark: String?, val origin: Origin, val note: String? = null, val seen: Boolean = false)

/** The whole table of a [game] as it is shown. [derived] is what combining has found, empty without it. */
class NoteSheet(val game: Game, private val derived: Map<Cell, Boolean>) {
    private val certain = game.certain()
    private val seen = game.seen() + game.seenByAll().map { Cell(it, SOLUTION) }

    operator fun get(cell: Cell): Field {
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

    /** All fields, card by card. */
    val cells: List<Cell> get() = game.cards.flatMap { card -> (listOf(SOLUTION) + game.players.map { it.id }).map { Cell(card.key, it) } }
}
