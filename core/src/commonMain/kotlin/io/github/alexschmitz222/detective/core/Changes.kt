// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/**
 * Something the user changed in a game, with what was there before, so that the game can be gone through again. [at] is the time in
 * milliseconds. Only what the user did is kept; what followed from it is worked out anew, see [Replay].
 */
sealed interface Change {
    val at: Long
}

data class MarkChange(override val at: Long, val cell: Cell, val before: String?, val after: String?) : Change

/** The user noted by hand that a player has [seen] a card, or took that back. */
data class SeenChange(override val at: Long, val cell: Cell, val seen: Boolean) : Change

/** An entry at this place of the list was added (nothing [before]), changed, or deleted (nothing [after]). */
data class EntryChange(override val at: Long, val index: Int, val before: Entry?, val after: Entry?) : Change

/** Everything else that decides about the table. */
data class Basis(val myCards: Set<String>, val openCards: Set<String>, val handSizes: Map<Int, Int>, val help: Help)

data class BasisChange(override val at: Long, val before: Basis, val after: Basis) : Change

private val Game.basis get() = Basis(myCards, openCards, handSizes, help)

/** [next] with everything noted that is different from this game, as done at the time [at]. */
fun Game.record(next: Game, at: Long): Game {
    val new = buildList {
        if (basis != next.basis) add(BasisChange(at, basis, next.basis))
        addAll(entryChanges(entries, next.entries, at))
        for (cell in marks.keys + next.marks.keys) if (marks[cell] != next.marks[cell]) add(MarkChange(at, cell, marks[cell], next.marks[cell]))
        for (cell in shownCards + next.shownCards) if ((cell in shownCards) != (cell in next.shownCards)) add(SeenChange(at, cell, cell in next.shownCards))
    }
    return next.copy(changes = new.fold(changes, ::append))
}

private fun entryChanges(before: List<Entry>, after: List<Entry>, at: Long): List<Change> {
    val kept = after.map { it.id }.toSet()
    // From the back, so that the places of those in front stay right.
    val deleted = before.withIndex().filter { it.value.id !in kept }.reversed().map { EntryChange(at, it.index, it.value, null) }
    val old = before.associateBy { it.id }
    val rest = after.withIndex().filter { old[it.value.id] != it.value }.map { EntryChange(at, it.index, old[it.value.id], it.value) }
    return deleted + rest
}

/** Until then a correction belongs to the change before: tapping through the marks to the one that is meant, or "undo". */
private const val CORRECTION_MILLIS = 10_000L

private fun append(changes: List<Change>, new: Change): List<Change> {
    val last = changes.lastOrNull()
    if (last == null || new.at - last.at !in 0..CORRECTION_MILLIS) return changes + new
    val both = when {
        last is MarkChange && new is MarkChange && last.cell == new.cell -> MarkChange(new.at, new.cell, last.before, new.after).takeIf { it.before != it.after }
        last is SeenChange && new is SeenChange && last.cell == new.cell -> null
        last is EntryChange && new is EntryChange && last.index == new.index && last.after == new.before ->
            EntryChange(new.at, new.index, last.before, new.after).takeIf { it.before != it.after }
        else -> return changes + new
    }
    return changes.dropLast(1) + listOfNotNull(both)
}

/** The game as it was before this [change], the last one of it. */
private fun Game.without(change: Change): Game = when (change) {
    is MarkChange -> mark(change.cell, change.before)
    is SeenChange -> copy(shownCards = if (change.seen) shownCards - change.cell else shownCards + change.cell)
    is BasisChange -> change.before.let { copy(myCards = it.myCards, openCards = it.openCards, handSizes = it.handSizes, help = it.help) }
    is EntryChange -> {
        val list = entries.toMutableList()
        val before = change.before
        if (change.after != null) list.removeAll { it.id == change.after.id }
        if (before != null) list.add(change.index.coerceIn(0, list.size), before)
        copy(entries = list)
    }
}

/** The table at one time of a game: what the user did then, all at once, and the fields that are [changed] by it. */
class Moment(val at: Long?, val done: List<Change>, val sheet: NoteSheet, val changed: Set<Cell>)

/** What became of one field, and when. */
class FieldMoment(val step: Int, val moment: Moment, val field: Field)

/** A whole game to go through again, from the dealt cards to the last note. */
class Replay(val moments: List<Moment>) {
    /** Every time at which something else stood in the field, the first one included. */
    fun of(cell: Cell): List<FieldMoment> = moments.withIndex()
        .filter { (step, moment) -> step == 0 || cell in moment.changed }.map { (step, moment) -> FieldMoment(step, moment, moment.sheet[cell]) }

    companion object {
        /** Works out the table for every step: not for the main thread. [signs]: see [NoteSheet]. */
        fun of(game: Game, signs: OneOfSigns = OneOfSigns()): Replay = Replay(moments(game, signs).toList())

        /** The same one by one, for those who have only one thread. */
        fun moments(game: Game, signs: OneOfSigns = OneOfSigns()): Sequence<Moment> = sequence {
            var last: NoteSheet? = null
            for (state in states(game)) {
                val sheet = NoteSheet(state.game, if (state.game.help == Help.COMBINE) Deduction.solve(state.game).cells else emptyMap(), signs)
                yield(Moment(state.at, state.done, sheet, last?.let { before -> sheet.cells.filter { sheet[it] != before[it] }.toSet() }.orEmpty()))
                last = sheet
            }
        }

        private class State(val at: Long?, val done: List<Change>, val game: Game)

        private fun states(game: Game): List<State> {
            // Backwards from what is there now; changes of the same time were one step.
            val recorded = ArrayDeque<State>()
            var state = game.copy(changes = emptyList())
            var rest = game.changes
            while (rest.isNotEmpty()) {
                val done = rest.takeLastWhile { it.at == rest.last().at }
                recorded.addFirst(State(done.first().at, done, state))
                state = done.asReversed().fold(state, Game::without)
                rest = rest.dropLast(done.size)
            }
            return earlier(state) + recorded
        }

        /** What was there before the app noted changes: the entries one after the other, then all marks. Nobody knows when. */
        private fun earlier(game: Game): List<State> {
            val dealt = game.copy(entries = emptyList(), marks = emptyMap(), shownCards = emptySet())
            val states = mutableListOf(State(null, emptyList(), dealt))
            game.entries.forEachIndexed { index, entry ->
                states += State(null, listOf(EntryChange(game.created, index, null, entry)), dealt.copy(entries = game.entries.take(index + 1)))
            }
            val marked = dealt.record(game.copy(entries = emptyList()), game.created).changes
            if (marked.isNotEmpty()) states += State(null, marked, game)
            return states
        }
    }
}
