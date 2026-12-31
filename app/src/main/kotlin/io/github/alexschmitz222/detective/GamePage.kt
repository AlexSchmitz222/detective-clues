// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import io.github.alexschmitz222.detective.core.Entry
import io.github.alexschmitz222.detective.core.EntryDraft
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.mark
import io.github.alexschmitz222.detective.core.nextAsker
import io.github.alexschmitz222.detective.core.put
import io.github.alexschmitz222.detective.core.restore
import io.github.alexschmitz222.detective.core.toggleSeen
import kotlinx.coroutines.launch

private val DraftSaver = listSaver<EntryDraft?, Any?>(
    save = { draft -> if (draft == null) emptyList() else listOf(draft.id, draft.accusation, draft.who, draft.answer, draft.shown) + draft.cards },
    restore = { s ->
        EntryDraft(s[0] as Int?, s[1] as Boolean, s[2] as Int?, s.drop(5).map { it as String? }, s[3] as Int?, s[4] as String?)
    },
)

/** A running game: the table and what happened so far. While [hidden], both are covered, but new entries can still be made. */
@Composable
fun GamePage(game: Game, hidden: Boolean, onHide: (Boolean) -> Unit, onChange: (Game) -> Unit, onSetup: () -> Unit, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    // Kept when the sheet is closed by accident; forgotten once it is saved.
    var draft by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf<EntryDraft?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // The snackbar stays for seconds; by then the game can have changed.
    val current by rememberUpdatedState(game)
    KeepScreenOn()

    fun edit(wanted: EntryDraft) { draft = wanted; editing = true }
    /** Goes on with the entry that was begun, if it is of the same kind. */
    fun begin(accusation: Boolean) =
        edit(draft?.takeIf { it.id == null && it.accusation == accusation } ?: EntryDraft(accusation = accusation, who = if (accusation) null else game.nextAsker()))

    val saved = stringResource(R.string.entry_saved)
    val change = stringResource(R.string.change)
    /** A new entry closes the sheet by itself, so a slip must be easy to correct. */
    fun saved(entry: Entry, new: Boolean) {
        onChange(game.put(entry))
        editing = false
        draft = null
        if (new) scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            if (snackbar.showSnackbar(saved, change, duration = SnackbarDuration.Long) != SnackbarResult.ActionPerformed) return@launch
            current.entries.firstOrNull { it.id == entry.id }?.let { edit(EntryDraft.of(it)) }
        }
    }

    val undone = stringResource(R.string.entry_deleted)
    val undo = stringResource(R.string.undo)
    fun delete(id: Int) {
        val index = game.entries.indexOfFirst { it.id == id }
        val entry = game.entries[index]
        onChange(game.copy(entries = game.entries - entry))
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(undone, undo, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) onChange(current.restore(entry, index))
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val low = maxHeight < LowHeight
        Column {
            Column(Modifier.padding(horizontal = Spacing.medium)) {
                PageHeader(formatDate(game.created), onBack) {
                    if (low) ToolButton(R.drawable.ic_plus, stringResource(R.string.add_suspicion), { begin(false) })
                    ToolButton(
                        if (hidden) R.drawable.ic_eye_off_outline else R.drawable.ic_eye_outline,
                        stringResource(if (hidden) R.string.show_notes else R.string.hide_notes), { onHide(!hidden) }, active = hidden,
                    )
                    GameMenu(game.finished, onSetup, { begin(true) }) { onChange(game.copy(finished = !game.finished)) }
                }
            }
            PrimaryTabRow(tab) {
                Tab(tab == 0, { tab = 0 }, text = { Text(stringResource(R.string.table)) })
                Tab(tab == 1, { tab = 1 }, text = { Text(stringResource(R.string.history)) })
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (tab == 0) TablePage(game, hidden, { onChange(game.toggleSeen(it)) }) { cell, mark -> onChange(game.mark(cell, mark)) }
                else HistoryPage(game, hidden, { edit(EntryDraft.of(it)) }, ::delete)
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
            }
            if (!low) PillButton(
                stringResource(R.string.add_suspicion), { begin(false) }, Modifier.fillMaxWidth().padding(Spacing.medium), PillKind.Primary, R.drawable.ic_plus,
            )
        }
    }
    draft?.takeIf { editing }?.let { shown ->
        EntrySheet(game, shown, hidden, { draft = it }, { editing = false; if (shown.id != null) draft = null }) { saved(it, shown.id == null) }
    }
}

/** The phone lies on the table for an hour and is touched now and then; it should not have to be unlocked each time. */
@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun GameMenu(finished: Boolean, onSetup: () -> Unit, onAccuse: () -> Unit, onFinish: () -> Unit) = Box {
    var shown by remember { mutableStateOf(false) }
    ToolButton(R.drawable.ic_dots_vertical, stringResource(R.string.more), { shown = true })
    DropdownMenu(shown, { shown = false }) {
        DropdownMenuItem(
            { Text(stringResource(R.string.names_and_cards)) }, { shown = false; onSetup() },
            leadingIcon = { SymbolIcon(R.drawable.ic_account_multiple_outline, null) },
        )
        DropdownMenuItem(
            { Text(stringResource(R.string.wrong_accusation)) }, { shown = false; onAccuse() },
            leadingIcon = { SymbolIcon(R.drawable.ic_gavel, null) },
        )
        DropdownMenuItem(
            { Text(stringResource(if (finished) R.string.continue_game else R.string.finish_game)) }, { shown = false; onFinish() },
            leadingIcon = { SymbolIcon(if (finished) R.drawable.ic_play else R.drawable.ic_flag_checkered, null) },
        )
    }
}
