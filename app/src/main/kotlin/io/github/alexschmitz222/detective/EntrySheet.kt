// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.alexschmitz222.detective.core.Category
import io.github.alexschmitz222.detective.core.Cell
import io.github.alexschmitz222.detective.core.Entry
import io.github.alexschmitz222.detective.core.EntryDraft
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.Missing
import io.github.alexschmitz222.detective.core.NOBODY
import io.github.alexschmitz222.detective.core.OneOfDraft
import io.github.alexschmitz222.detective.core.answering
import io.github.alexschmitz222.detective.core.card
import io.github.alexschmitz222.detective.core.player
import io.github.alexschmitz222.detective.core.seen
import io.github.alexschmitz222.detective.core.visible

/** A suspicion or a wrong accusation, all on one sheet and only to tap. */
@Composable
fun EntrySheet(game: Game, draft: EntryDraft, hidden: Boolean, onChange: (EntryDraft) -> Unit, onDismiss: () -> Unit, onSave: (Entry) -> Unit) {
    val title = when {
        draft.accusation -> R.string.wrong_accusation
        draft.id == null -> R.string.add_suspicion
        else -> R.string.change_suspicion
    }
    /** Takes a choice over. The last one that is needed saves a new entry at once: at the table every tap counts. */
    fun choose(next: EntryDraft) {
        val entry = next.entry(game).takeIf { next.finishes(draft, seenCards(game, next, hidden).isNotEmpty()) }
        if (entry != null) onSave(entry) else onChange(next)
    }
    /** While [hidden] the sheet does not show which card it is, so there is nothing to look at before it is saved. */
    fun chooseCard(key: String?) {
        val next = draft.copy(shown = key)
        val entry = next.entry(game).takeIf { draft.id == null || hidden }
        if (entry != null) onSave(entry) else onChange(next)
    }

    val missing = draft.missing()
    val scroll = rememberScrollState()
    // The next question can be below the edge: go there once it can be answered, but not when an old entry is opened.
    val step = when {
        draft.accusation || draft.cards.any { it == null } -> 0
        seenCards(game, draft, hidden).isEmpty() -> 1
        else -> 2
    }
    var reached by remember { mutableIntStateOf(step) }
    LaunchedEffect(step) {
        if (step > reached) {
            // Only after the next frame the sheet knows how long it has become.
            repeat(2) { withFrameNanos {} }
            scroll.animateScrollTo(scroll.maxValue)
        }
        reached = step
    }
    val roomy = symbolsFit()
    AppSheet(
        stringResource(title), onDismiss, scroll,
        footer = {
            if (missing.isNotEmpty()) Text(
                stringResource(R.string.still_missing, missing.map { stringResource(missingName(it)) }.joinToString()),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PillButton(stringResource(R.string.save), { draft.entry(game)?.let(onSave) }, kind = PillKind.Primary, enabled = missing.isEmpty())
        },
    ) {
        Group(stringResource(if (draft.accusation) R.string.who_accuses else R.string.who_asks)) {
            for (player in game.players) PickChip(playerName(game, player.id), player.id == draft.who) { choose(draft.by(player.id)) }
        }
        for (category in Category.entries) CardGroup(game, category, draft.cards[category.ordinal], roomy) { choose(draft.naming(category, it)) }
        val who = draft.who
        if (!draft.accusation && who != null) {
            Group(stringResource(R.string.who_shows)) {
                for (id in game.answering(who)) PickChip(playerName(game, id), id == draft.answer) { choose(draft.answered(id)) }
                PickChip(stringResource(R.string.nobody), draft.answer == NOBODY) { choose(draft.answered(NOBODY)) }
            }
            val seen = seenCards(game, draft, hidden)
            val mine = draft.answer == game.me
            if (seen.isNotEmpty()) Group(stringResource(if (mine) R.string.which_card_shown else R.string.which_card_seen)) {
                for (key in seen) CardChip(game.card(key), key == draft.shown && !hidden, roomy) { chooseCard(key) }
                PickChip(stringResource(R.string.not_known), draft.shown == null && !hidden) { chooseCard(null) }
            }
            // Helps to show the same card again. Not while hidden: it would tell which cards I have.
            val known = if (mine && !hidden) seen.filter { Cell(it, who) in game.seen() } else emptyList()
            if (known.isNotEmpty()) Text(
                stringResource(R.string.already_seen, game.player(who).name, known.joinToString { game.card(it).name }),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * For those who do not enter whole suspicions: three cards were asked for, and this player has one of them, or none. All of it was
 * said at the table, so it can stay open while the notes are covered.
 */
@Composable
fun OneOfSheet(game: Game, draft: OneOfDraft, onChange: (OneOfDraft) -> Unit, onDismiss: () -> Unit, onAnswer: (Boolean) -> Unit) = AppSheet(
    stringResource(R.string.one_of_title, game.player(draft.player).name), onDismiss,
    footer = {
        PillButton(stringResource(R.string.one_of_yes), { onAnswer(true) }, kind = PillKind.Primary, enabled = draft.complete)
        PillButton(stringResource(R.string.one_of_no), { onAnswer(false) }, enabled = draft.complete)
    },
) {
    val roomy = symbolsFit()
    Text(stringResource(R.string.one_of_text), style = MaterialTheme.typography.bodyMedium)
    for (category in Category.entries) CardGroup(game, category, draft.cards[category.ordinal], roomy) { onChange(draft.naming(category, it)) }
}

/** The cards of one kind, of which one is [chosen]. */
@Composable
private fun CardGroup(game: Game, category: Category, chosen: String?, roomy: Boolean, onChoose: (String) -> Unit) = Group(stringResource(categoryName(category))) {
    for (card in game.cards.filter { it.category == category }) CardChip(card, card.key == chosen, roomy || category == Category.PERSON) { onChoose(card.key) }
}

/** Narrow or with a large font, the symbols would push the last questions out of sight. */
@Composable
private fun symbolsFit(): Boolean =
    with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } / LocalDensity.current.fontScale >= ChipSymbolsWidth

/** The cards of which I may have seen one. While [hidden], all three are offered: a shorter list would tell which of them I have. */
private fun seenCards(game: Game, draft: EntryDraft, hidden: Boolean): List<String> {
    val named = draft.cards.filterNotNull()
    val who = draft.who
    val shower = draft.answer.takeIf { it != NOBODY }
    if (who == null || shower == null || named.size < draft.cards.size) return emptyList()
    return if (hidden && (who == game.me || shower == game.me)) named else game.visible(named, who, shower)
}

/** Marks my own name, so that it is clear which one to tap when I show a card. */
@Composable
fun playerName(game: Game, id: Int): String =
    game.player(id).name.let { if (id == game.me) stringResource(R.string.name_me, it) else it }

@Composable
private fun Group(title: String, chips: @Composable () -> Unit) = Column {
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) { chips() }
}

private fun missingName(missing: Missing): Int = when (missing) {
    Missing.WHO -> R.string.missing_who
    Missing.PERSON -> R.string.missing_person
    Missing.WEAPON -> R.string.missing_weapon
    Missing.ROOM -> R.string.missing_room
    Missing.ANSWER -> R.string.missing_answer
}
