// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/** The [EntryDraft.answer] when no player could show a card. */
const val NOBODY = 0

/** What still has to be chosen before an entry can be saved. */
enum class Missing { WHO, PERSON, WEAPON, ROOM, ANSWER }

/** An [Entry] while the user fills it in; everything can still be open. [id] is null for a new one. */
data class EntryDraft(
    val id: Int? = null,
    val accusation: Boolean = false,
    val who: Int? = null,
    /** A person, a weapon and a room. */
    val cards: List<String?> = listOf(null, null, null),
    /** A player or [NOBODY]. */
    val answer: Int? = null,
    val shown: String? = null,
) {
    /** The player who asks cannot answer too. */
    fun by(player: Int) = copy(who = player, answer = answer.takeIf { it != player }, shown = null)

    fun naming(category: Category, card: String): EntryDraft {
        val named = cards.toMutableList().also { it[category.ordinal] = card }
        return copy(cards = named, shown = shown.takeIf { it in named })
    }

    fun answered(answer: Int) = copy(answer = answer, shown = null)

    fun missing(): List<Missing> = buildList {
        if (who == null) add(Missing.WHO)
        for ((index, card) in cards.withIndex()) if (card == null) add(listOf(Missing.PERSON, Missing.WEAPON, Missing.ROOM)[index])
        if (!accusation && answer == null) add(Missing.ANSWER)
    }

    /**
     * Whether a new entry is finished with the step from [before] to this one, so that it need not be saved by hand.
     * [asksCard]: the question which card it was is on the screen and must be answered first.
     */
    fun finishes(before: EntryDraft, asksCard: Boolean): Boolean = id == null && before.missing().isNotEmpty() && missing().isEmpty() && !asksCard

    /** Null while something is [missing]. */
    fun entry(game: Game): Entry? {
        val player = who
        val named = cards.filterNotNull()
        if (player == null || missing().isNotEmpty()) return null
        val number = id ?: game.nextEntryId()
        if (accusation) return Accusation(number, player, named)
        val shower = answer.takeIf { it != NOBODY }
        val seen = shown.takeIf { shower != null && it in named && (game.me == player || game.me == shower) }
        return Suspicion(number, player, named, shower, seen)
    }

    companion object {
        /** Null for an entry that is not made of these questions. */
        fun of(entry: Entry): EntryDraft? = when (entry) {
            is Suspicion -> EntryDraft(entry.id, false, entry.asker, entry.cards, entry.shower ?: NOBODY, entry.shown)
            is Accusation -> EntryDraft(entry.id, true, entry.player, entry.cards)
            is OneOf -> null
        }
    }
}

/** What is being noted about a [player] after three cards were asked for. [id]: of the entry that is changed; null for a new one. */
data class OneOfDraft(val player: Int, val cards: List<String?> = listOf(null, null, null), val id: Int? = null) {
    val complete get() = null !in cards

    fun naming(category: Category, card: String): OneOfDraft = copy(cards = cards.toMutableList().also { it[category.ordinal] = card })

    /** The [game] with the answer: the player [has] one of the cards, or none. Only when [complete]. */
    fun noted(game: Game, has: Boolean): Game {
        val named = cards.filterNotNull()
        return if (has) game.put(OneOf(id ?: game.nextEntryId(), player, named)) else game.copy(entries = game.entries.filter { it.id != id }).without(player, named)
    }

    /** The cards that the player has shown already, so that "none of them" cannot be right. */
    fun shown(game: Game): List<String> = game.certain().let { certain -> cards.filterNotNull().filter { certain[Cell(it, player)] == Marks.YES } }

    /** The [game] without the answer "none" that was given in the game [before]: the marks in the three fields and the entry are back. */
    fun undone(game: Game, before: Game): Game {
        val cells = cards.filterNotNull().map { Cell(it, player) }.toSet()
        val marks = game.copy(marks = game.marks - cells + before.marks.filterKeys { it in cells })
        val index = before.entries.indexOfFirst { it.id == id }
        return if (index < 0) marks else marks.restore(before.entries[index], index)
    }
}
