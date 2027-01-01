// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.alexschmitz222.detective.core.Accusation
import io.github.alexschmitz222.detective.core.Entry
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.OneOf
import io.github.alexschmitz222.detective.core.Suspicion
import io.github.alexschmitz222.detective.core.card
import io.github.alexschmitz222.detective.core.passed
import io.github.alexschmitz222.detective.core.player

/** Everything that happened, the latest first. A tap opens an entry to change it; without [onOpen] and [onDelete] it is only to read. */
@Composable
fun HistoryPage(game: Game, list: LazyListState, onOpen: ((Entry) -> Unit)?, onDelete: ((Int) -> Unit)?) {
    if (game.entries.isEmpty()) EmptyState(R.drawable.ic_pencil_outline, stringResource(R.string.no_entries))
    else LazyColumn(
        Modifier.fillMaxSize().pageWidth(), list, contentPadding = PaddingValues(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        itemsIndexed(game.entries.asReversed(), { _, entry -> entry.id }) { index, entry ->
            EntryRow(game, entry, game.entries.size - index, onOpen?.let { { it(entry) } }, onDelete?.let { { it(entry.id) } })
        }
    }
}

/** One entry. A tap opens it, if [onOpen] is given; without [onDelete] it cannot be deleted from here. */
@Composable
fun EntryRow(game: Game, entry: Entry, number: Int, onOpen: (() -> Unit)?, onDelete: (() -> Unit)? = null) {
    val change = stringResource(R.string.change)
    FilledRow(if (onOpen == null) Modifier else Modifier.clickable(onClickLabel = change, role = Role.Button, onClick = onOpen)) {
        ListItem(
            headlineContent = { CardName(game.card(entry.cards.first()), name = entry.cards.joinToString { key -> game.card(key).name }) },
            modifier = it,
            overlineContent = {
                Text(
                    when (entry) {
                        is Suspicion -> stringResource(R.string.entry_asks, number, game.player(entry.asker).name)
                        is Accusation -> stringResource(R.string.entry_accuses, number, game.player(entry.player).name)
                        is OneOf -> stringResource(R.string.entry_one_of, number, game.player(entry.player).name)
                    },
                )
            },
            supportingContent = if (entry is Suspicion) { { Answers(game, entry) } } else null,
            trailingContent = onDelete?.let { delete -> { DeleteButton(stringResource(R.string.delete_entry, number), delete) } },
            colors = rowColors(),
        )
    }
}

@Composable
private fun Answers(game: Game, suspicion: Suspicion) = Column {
    val passed = game.passed(suspicion)
    val shower = suspicion.shower
    if (shower != null && passed.isNotEmpty()) Text(stringResource(R.string.entry_passed, passed.joinToString { game.player(it).name }))
    val shown = suspicion.shown
    Text(
        when {
            shower == null -> stringResource(R.string.entry_nobody)
            shown == null -> stringResource(R.string.entry_shows, game.player(shower).name)
            shower == game.me -> stringResource(R.string.entry_i_showed, game.player(suspicion.asker).name, game.card(shown).name)
            suspicion.asker == game.me -> stringResource(R.string.entry_showed_me, game.player(shower).name, game.card(shown).name)
            else -> stringResource(R.string.entry_shows_card, game.player(shower).name, game.card(shown).name)
        },
    )
}
