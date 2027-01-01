// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.alexschmitz222.detective.core.Cell
import io.github.alexschmitz222.detective.core.Deal
import io.github.alexschmitz222.detective.core.Deduction
import io.github.alexschmitz222.detective.core.Entry
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.Help
import io.github.alexschmitz222.detective.core.SOLUTION
import io.github.alexschmitz222.detective.core.answering
import io.github.alexschmitz222.detective.core.card
import io.github.alexschmitz222.detective.core.handSize
import io.github.alexschmitz222.detective.core.player
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What follows from the notes, if the app is to fill it in. Worked out in the background; until then the last result stays. */
@Composable
fun deductionOf(game: Game): Deduction.Result? {
    val result by produceState<Deduction.Result?>(null, game) {
        value = if (game.help == Help.COMBINE) withContext(Dispatchers.Default) { Deduction.solve(game) } else null
    }
    return result.takeIf { game.help == Help.COMBINE }
}

/** Why the app has filled in [cell]: the notes it needs for that, and no others. A tap opens an entry, if [onOpen] is given. */
@Composable
fun WhySheet(game: Game, cell: Cell, onDismiss: () -> Unit, onOpen: ((Entry) -> Unit)?) {
    val answer by produceState<Deduction.Reason?>(null, game, cell) {
        value = withContext(Dispatchers.Default) { Deduction.why(game, cell) }
        // The field has become open since it was tapped.
        if (value == null) onDismiss()
    }
    val reason = answer ?: return
    AppSheet(fieldText(game, cell, stringResource(fieldState(reason.has, cell.owner == SOLUTION))), onDismiss) {
        val alone = reason.entries.isEmpty() && reason.marks.isEmpty() && !reason.handSizes
        Text(stringResource(if (alone) R.string.why_cards else R.string.why_notes), style = MaterialTheme.typography.bodyMedium)
        game.entries.forEachIndexed { index, entry -> if (entry.id in reason.entries) EntryRow(game, entry, index + 1, onOpen?.let { { it(entry) } }) }
        for (marked in reason.marks) game.marks[marked]?.let { mark ->
            NoteRow(markIcon(mark), stringResource(R.string.your_mark), fieldText(game, marked, stringResource(fieldState(mark, marked.owner == SOLUTION))))
        }
        if (reason.handSizes) NoteRow(R.drawable.ic_cards_outline, stringResource(R.string.hand_sizes), handSizes(game))
    }
}

@Composable
private fun handSizes(game: Game): String = game.players.mapNotNull { player ->
    game.handSize(player.id)?.let {
        if (it.first == it.last) stringResource(R.string.hand_size, player.name, it.first) else stringResource(R.string.hand_size_range, player.name, it.first, it.last)
    }
}.joinToString()

/** Which field it is, without what stands in it. */
@Composable
fun fieldName(game: Game, cell: Cell): String = stringResource(R.string.field_name, game.card(cell.card).name, ownerName(game, cell.owner))

@Composable
fun fieldText(game: Game, cell: Cell, state: String): String =
    stringResource(R.string.field, game.card(cell.card).name, ownerName(game, cell.owner), state)

@Composable
fun ownerName(game: Game, id: Int): String = if (id == SOLUTION) stringResource(R.string.solution) else game.player(id).name

/** Asks which [count] of the others were dealt one card more. The last choice answers; it can also stay open. */
@Composable
fun MoreCardsSheet(game: Game, count: Int, onDismiss: () -> Unit, onAnswer: (Map<Int, Int>) -> Unit) {
    var chosen by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    fun choose(id: Int) {
        chosen = if (id in chosen) chosen - id else chosen + id
        if (chosen.size == count) onAnswer(Deal.sizes(game.cards.size, game.openCards.size, game.players.map { it.id }, game.me, game.myCards.size, chosen.toSet()))
    }
    AppSheet(
        stringResource(R.string.who_has_more), onDismiss,
        footer = { PillButton(stringResource(R.string.not_known), { onAnswer(emptyMap()) }) },
    ) {
        Text(stringResource(R.string.who_has_more_text, count), style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
            for (id in game.answering(game.me)) PickChip(game.player(id).name, id in chosen) { choose(id) }
        }
    }
}

/** Says from where on the notes contradict each other. A tap opens the entry, if [onOpen] is given. */
@Composable
fun ConflictNote(game: Game, conflict: Deduction.Conflict, onOpen: ((Entry) -> Unit)?) {
    val index = game.entries.indexOfFirst { it.id == conflict.entry }
    val mark = conflict.mark
    val text = when {
        index >= 0 -> stringResource(R.string.conflict_entry, index + 1)
        mark != null -> stringResource(R.string.conflict_mark, game.card(mark.card).name, ownerName(game, mark.owner))
        else -> stringResource(R.string.conflict_sizes)
    }
    val open = onOpen?.takeIf { index >= 0 }
    val colors = MaterialTheme.colorScheme
    val change = stringResource(R.string.change)
    Row(
        Modifier.fillMaxWidth().background(colors.errorContainer)
            .then(if (open == null) Modifier else Modifier.clickable(onClickLabel = change, role = Role.Button) { open(game.entries[index]) })
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = Spacing.medium, vertical = Spacing.small),
        horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalAlignment = Alignment.CenterVertically,
    ) {
        SymbolIcon(R.drawable.ic_alert_outline, null, tint = colors.onErrorContainer)
        Text(text, Modifier.weight(1f), color = colors.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
        if (open != null) SymbolIcon(R.drawable.ic_pencil_outline, null, tint = colors.onErrorContainer)
    }
}
