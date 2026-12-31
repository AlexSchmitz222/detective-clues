// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.alexschmitz222.detective.core.Game

/** The name of an edition; its key is what is stored. */
@StringRes
fun editionName(key: String): Int = when (key) {
    "classic-de" -> R.string.edition_classic
    "2015-de" -> R.string.edition_2015
    "2023-de" -> R.string.edition_2023
    else -> R.string.edition_unknown
}

@Composable
fun formatDate(millis: Long): String =
    DateUtils.formatDateTime(LocalContext.current, millis, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH)

/** The first page: all games, and the way to a new one. */
@Composable
fun GamesPage(games: List<Stored>, onNew: () -> Unit, onOpen: (String) -> Unit, onDelete: (String) -> Unit) {
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().pageWidth()) {
        ListPage(stringResource(R.string.app_name), null, Modifier.weight(1f)) {
            if (games.isEmpty()) item { EmptyState(R.drawable.ic_cards_outline, stringResource(R.string.no_games)) }
            items(games, { it.id }) { stored ->
                when (stored) {
                    is Readable -> GameRow(stored.game, { onOpen(stored.id) }) { deleting = stored.id }
                    is Unreadable -> UnreadableRow(stored) { deleting = stored.id }
                }
            }
        }
        PillButton(
            stringResource(R.string.new_game), onNew, Modifier.fillMaxWidth().padding(Spacing.medium), PillKind.Primary, R.drawable.ic_plus,
        )
    }
    deleting?.let { id ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            confirmButton = { TextButton({ deleting = null; onDelete(id) }) { Text(stringResource(R.string.delete)) } },
            dismissButton = { TextButton({ deleting = null }) { Text(stringResource(R.string.cancel)) } },
            title = { Text(stringResource(R.string.delete_game)) },
            text = { Text(stringResource(R.string.delete_game_text)) },
        )
    }
}

@Composable
private fun GameRow(game: Game, onOpen: () -> Unit, onDelete: () -> Unit) = FilledRow(Modifier.clickable(role = Role.Button, onClick = onOpen)) {
    val names = game.players.joinToString { player -> player.name }
    val date = formatDate(game.created)
    ListItem(
        headlineContent = { Text(names) },
        modifier = it,
        supportingContent = { Text(if (game.finished) stringResource(R.string.finished_on, date) else date) },
        trailingContent = { DeleteButton(stringResource(R.string.delete_game_of, names), onDelete) },
        colors = rowColors(),
    )
}

@Composable
private fun UnreadableRow(stored: Unreadable, onDelete: () -> Unit) = FilledRow(Modifier) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.unreadable)) },
        modifier = it,
        supportingContent = { Text(stringResource(if (stored.newer) R.string.unreadable_newer else R.string.unreadable_damaged)) },
        leadingContent = { SymbolIcon(R.drawable.ic_alert_outline, null) },
        trailingContent = { DeleteButton(stringResource(R.string.delete_unreadable), onDelete) },
        colors = rowColors(),
    )
}

@Composable
fun DeleteButton(description: String, onDelete: () -> Unit) = IconButton(onDelete) { SymbolIcon(R.drawable.ic_delete_outline, description) }
