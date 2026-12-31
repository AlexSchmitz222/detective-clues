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
        fun of(entry: Entry): EntryDraft = when (entry) {
            is Suspicion -> EntryDraft(entry.id, false, entry.asker, entry.cards, entry.shower ?: NOBODY, entry.shown)
            is Accusation -> EntryDraft(entry.id, true, entry.player, entry.cards)
        }
    }
}
