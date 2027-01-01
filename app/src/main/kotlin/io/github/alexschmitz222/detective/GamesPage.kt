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
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import io.github.alexschmitz222.detective.core.player

/** The name of an edition; its key is what is stored. */
@StringRes
fun editionName(key: String): Int = when (key) {
    "classic-de" -> R.string.edition_classic
    "2015-de" -> R.string.edition_2015
    "2023-de" -> R.string.edition_2023
    "2008-de" -> R.string.edition_2008
    "classic-en" -> R.string.edition_classic_en
    else -> R.string.edition_unknown
}

@Composable
fun formatDate(millis: Long): String =
    DateUtils.formatDateTime(LocalContext.current, millis, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH)

/** The first page: all games, and the way to a new one. [onWins]: null as long as nobody has won. [onCode]: somebody knows the hidden surprise. */
@Composable
fun GamesPage(
    games: List<Stored>, updates: Updates, onNew: () -> Unit, onOpen: (String) -> Unit, onDelete: (String) -> Unit, onSettings: () -> Unit,
    onWins: (() -> Unit)?,
    onGuide: () -> Unit,
    onCode: () -> Unit,
) {
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().swipeCode(onCode).pageWidth()) {
        ListPage(
            stringResource(R.string.app_name), null, Modifier.weight(1f),
            actions = {
                if (onWins != null) ToolButton(R.drawable.ic_trophy_outline, stringResource(R.string.wins), onWins)
                ToolButton(R.drawable.ic_cog_outline, stringResource(R.string.settings), onSettings)
            },
        ) {
            if (games.isEmpty()) item {
                EmptyState(R.drawable.ic_cards_outline, stringResource(R.string.no_games))
                PillButton(stringResource(R.string.guide), onGuide, icon = R.drawable.ic_play)
            }
            items(games, { it.id }) { stored ->
                when (stored) {
                    is Readable -> GameRow(stored.game, { onOpen(stored.id) }) { deleting = stored.id }
                    is Unreadable -> UnreadableRow(stored) { deleting = stored.id }
                }
            }
        }
        // Below the list: above it, everything would jump away from the finger when GitHub answers.
        updates.announced?.let { UpdateRow(it, Modifier.padding(start = Spacing.medium, top = Spacing.small, end = Spacing.medium), updates::dismiss) }
        PillButton(
            stringResource(R.string.new_game), onNew, Modifier.fillMaxWidth().padding(Spacing.medium), PillKind.Primary, R.drawable.ic_plus,
        )
    }
    deleting?.let { id ->
        DeleteDialog(stringResource(R.string.delete_game), stringResource(R.string.delete_game_text), { deleting = null }) { onDelete(id) }
    }
}

@Composable
private fun GameRow(game: Game, onOpen: () -> Unit, onDelete: () -> Unit) = FilledRow(Modifier.clickable(role = Role.Button, onClick = onOpen)) {
    val names = game.players.joinToString { player -> player.name }
    val date = formatDate(game.created)
    ListItem(
        headlineContent = { Text(names) },
        modifier = it,
        supportingContent = {
            val winner = game.winner
            Text(
                if (!game.finished) date else if (winner == null) stringResource(R.string.finished_on, date)
                else if (winner == game.me) stringResource(R.string.won_by_me, date) else stringResource(R.string.won_by, date, game.player(winner).name),
            )
        },
        leadingContent = if (game.winner == game.me) { { SymbolIcon(R.drawable.ic_trophy_outline, null, tint = MaterialTheme.colorScheme.primary) } } else null,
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
