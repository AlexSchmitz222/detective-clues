// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import io.github.alexschmitz222.detective.core.Cell
import io.github.alexschmitz222.detective.core.Deal
import io.github.alexschmitz222.detective.core.Entry
import io.github.alexschmitz222.detective.core.EntryDraft
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.Help
import io.github.alexschmitz222.detective.core.Library
import io.github.alexschmitz222.detective.core.NoteSheet
import io.github.alexschmitz222.detective.core.OneOf
import io.github.alexschmitz222.detective.core.OneOfDraft
import io.github.alexschmitz222.detective.core.OneOfSigns
import io.github.alexschmitz222.detective.core.Origin
import io.github.alexschmitz222.detective.core.SOLUTION
import io.github.alexschmitz222.detective.core.card
import io.github.alexschmitz222.detective.core.mark
import io.github.alexschmitz222.detective.core.nextAsker
import io.github.alexschmitz222.detective.core.nextEntryId
import io.github.alexschmitz222.detective.core.player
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

private val OneOfSaver = listSaver<OneOfDraft?, Any?>(
    save = { draft -> if (draft == null) emptyList() else listOf(draft.player, draft.id) + draft.cards },
    restore = { s -> OneOfDraft(s[0] as Int, s.drop(2).map { it as String? }, s[1] as Int?) },
)

private val CellSaver = listSaver<Cell?, Any>(save = { cell -> if (cell == null) emptyList() else listOf(cell.card, cell.owner) }, restore = { Cell(it[0] as String, it[1] as Int) })

/**
 * A running game: the table and what happened so far. While [hidden], nothing of either is on the screen, not even how far it
 * was scrolled, but new entries can still be made. Without [suspicions] only the table is offered, until there are entries.
 * A [fresh] game in which the app works things out asks first who has one card more. A finished one is only to look at, until it is continued.
 */
@Composable
fun GamePage(
    game: Game, library: Library, hidden: Boolean, suspicions: Boolean, signs: OneOfSigns, fresh: Boolean, onHide: (Boolean) -> Unit, onChange: (Game) -> Unit,
    onSetup: () -> Unit, onMarks: () -> Unit, onReplay: (Int?) -> Unit, onSettings: () -> Unit, onGuide: () -> Unit, onTick: () -> Unit,
    onFinish: (Int?) -> Unit, onBack: () -> Unit,
) {
    var chosenTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = suspicions && !game.finished || game.entries.isNotEmpty()
    val tab = if (tabs) chosenTab else 0
    // Kept when the sheet is closed by accident; forgotten once it is saved.
    var draft by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf<EntryDraft?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    /** The field of which the user wants to know why the app has filled it in. */
    var asked by rememberSaveable(stateSaver = CellSaver) { mutableStateOf<Cell?>(null) }
    /** The field for which a mark is being chosen. */
    var marking by rememberSaveable(stateSaver = CellSaver) { mutableStateOf<Cell?>(null) }
    val more = Deal.othersWithMore(game.cards.size, game.openCards.size, game.players.size, game.myCards.size)
    var askingMore by rememberSaveable { mutableStateOf(fresh && game.help.deduces && more > 0) }
    var helping by rememberSaveable { mutableStateOf(false) }
    var choosingHelp by rememberSaveable { mutableStateOf(false) }
    /** What is being noted about one player. */
    var oneOf by rememberSaveable(stateSaver = OneOfSaver) { mutableStateOf<OneOfDraft?>(null) }
    /** One had none of these cards, so probably the next one is asked for the same. */
    var passedOn by rememberSaveable(stateSaver = OneOfSaver) { mutableStateOf<OneOfDraft?>(null) }
    /** What the user has asked the hint for, see [HintNote]. */
    var told by rememberSaveable { mutableStateOf<String?>(null) }
    var finishing by rememberSaveable { mutableStateOf(false) }
    val deduction = deductionOf(game)
    val sheet = remember(game, deduction, signs) { NoteSheet(game, deduction?.cells.orEmpty(), signs) }
    val actions = TableActions(
        onName = { oneOf = (passedOn ?: OneOfDraft(it)).copy(player = it) }, onSeen = { onChange(game.toggleSeen(it)) }, onWhy = { asked = it },
        onHold = { marking = it }, onMark = { cell, mark -> onChange(game.mark(cell, mark)) },
    )
    // Kept here, so that the notes are where they were when they are shown again.
    val tableList = rememberLazyListState()
    val historyList = rememberLazyListState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // The snackbar stays for seconds; by then the game can have changed.
    val current by rememberUpdatedState(game)
    if (!game.finished) KeepScreenOn()

    fun edit(wanted: EntryDraft) { draft = wanted; editing = true }
    /** Goes on with the entry that was begun, if it is of the same kind. */
    fun begin(accusation: Boolean) =
        edit(draft?.takeIf { it.id == null && it.accusation == accusation } ?: EntryDraft(accusation = accusation, who = if (accusation) null else game.nextAsker()))

    fun change(entry: Entry) {
        if (entry is OneOf) oneOf = OneOfDraft(entry.player, entry.cards, entry.id) else EntryDraft.of(entry)?.let(::edit)
    }

    val saved = stringResource(R.string.entry_saved)
    val toChange = stringResource(R.string.change)
    /** A new entry closes its sheet by itself, so a slip must be easy to correct. */
    fun offerChange(id: Int) = scope.launch {
        snackbar.currentSnackbarData?.dismiss()
        if (snackbar.showSnackbar(saved, toChange, duration = SnackbarDuration.Long) != SnackbarResult.ActionPerformed) return@launch
        current.entries.firstOrNull { it.id == id }?.let(::change)
    }

    fun saved(entry: Entry, new: Boolean) {
        onChange(game.put(entry))
        editing = false
        draft = null
        onTick()
        if (new) offerChange(entry.id)
    }

    val undo = stringResource(R.string.undo)
    val resources = LocalResources.current
    /** The message on the screen names a card that only I have seen, so it goes when the notes are covered. */
    var telling by remember { mutableStateOf(false) }
    LaunchedEffect(hidden) { if (hidden && telling) snackbar.currentSnackbarData?.dismiss() }
    /** "None" can replace marks and an entry, so it can be taken back. It is also told if the player has shown one of the cards already. */
    fun offerUndo(asked: OneOfDraft, before: Game) {
        val shown = asked.shown(before)
        val name = before.player(asked.player).name
        val text = when {
            shown.isEmpty() -> resources.getString(R.string.none_noted, name)
            // Which card was shown is one of the notes.
            hidden -> resources.getString(R.string.hint_conflict)
            else -> resources.getString(R.string.none_shown, name, shown.joinToString { before.card(it).name })
        }
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            telling = shown.isNotEmpty() && !hidden
            val result = snackbar.showSnackbar(text, undo, duration = SnackbarDuration.Long)
            telling = false
            if (result != SnackbarResult.ActionPerformed) return@launch
            onChange(asked.undone(current, before))
            passedOn = null
        }
    }

    fun answered(asked: OneOfDraft, has: Boolean) {
        if (!has) offerUndo(asked, game) else if (asked.id == null) offerChange(game.nextEntryId())
        onChange(asked.noted(game, has))
        passedOn = asked.copy(id = null).takeIf { !has }
        oneOf = null
        onTick()
    }

    val undone = stringResource(R.string.entry_deleted)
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

    val combining = stringResource(R.string.combine_on)
    fun help(help: Help) {
        choosingHelp = false
        if (help == game.help) return
        askingMore = help.deduces && !game.help.deduces && more > 0
        onChange(game.copy(help = help))
        if (help == Help.COMBINE) scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(combining, duration = SnackbarDuration.Long)
        }
    }

    fun showHint(where: String) {
        told = where
        if (where == CONFLICT) return
        chosenTab = 0
        scope.launch { tableList.show(game, setOf(where)) }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val low = maxHeight < LowHeight
        Column {
            Column(Modifier.padding(horizontal = Spacing.medium)) {
                PageHeader(formatDate(game.created), onBack) {
                    if (low && suspicions && !game.finished) ToolButton(R.drawable.ic_plus, stringResource(R.string.add_suspicion), { begin(false) })
                    if (!game.finished) HideButton(hidden, onHide)
                    GameMenu(
                        game, onSetup, { begin(true) },
                        onHelpLevel = { choosingHelp = true },
                        onFinish = { if (game.finished) onChange(game.copy(finished = false, winner = null)) else finishing = true },
                        onReplay = { onReplay(null) },
                        onSettings = onSettings,
                        onHelp = { helping = true },
                    )
                }
            }
            if (!hidden) {
                val tabRow = @Composable {
                    PrimaryTabRow(tab) {
                        Tab(tab == 0, { chosenTab = 0 }, text = { Text(stringResource(R.string.table)) })
                        Tab(tab == 1, { chosenTab = 1 }, text = { Text(stringResource(R.string.history)) })
                    }
                }
                val conflict = deduction?.conflict
                val note: (@Composable () -> Unit)? = when {
                    conflict != null -> { { ConflictNote(game, conflict, ::change.takeIf { !game.finished }) } }
                    game.finished -> null
                    game.help == Help.HINTS -> { { HintNote(game, told, { told = null }, ::showHint, ::change) } }
                    game.help == Help.COMBINE -> sheet.solution?.let { cards -> { SolutionNote(cards.joinToString { it.name }) } }
                    else -> null
                }
                if (low && tabs && note != null) Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { tabRow() }
                    Box(Modifier.weight(1f)) { note() }
                } else {
                    if (tabs) tabRow()
                    note?.invoke()
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (hidden) EmptyState(R.drawable.ic_eye_off_outline, stringResource(R.string.hidden_note), Modifier.align(Alignment.Center))
                else if (tab == 0) TablePage(sheet, library, tableList, actions)
                else HistoryPage(game, historyList, ::change.takeIf { !game.finished }, ::delete.takeIf { !game.finished })
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
            }
            // Where there is little room for the table, the header and the menu have them.
            if (!low) Row(
                Modifier.fillMaxWidth().padding(Spacing.medium),
                horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalAlignment = Alignment.CenterVertically,
            ) {
                val wide = Modifier.weight(1f)
                val finish = stringResource(R.string.finish_game)
                when {
                    game.finished -> PillButton(stringResource(R.string.replay), { onReplay(null) }, wide, PillKind.Primary, R.drawable.ic_movie_play_outline)
                    suspicions -> {
                        PillButton(stringResource(R.string.add_suspicion), { begin(false) }, wide, PillKind.Primary, R.drawable.ic_plus)
                        ToolButton(R.drawable.ic_flag_checkered, finish, { finishing = true })
                    }
                    else -> PillButton(finish, { finishing = true }, wide, icon = R.drawable.ic_flag_checkered)
                }
            }
        }
    }
    draft?.takeIf { editing }?.let { shown ->
        EntrySheet(game, shown, hidden, { draft = it }, { editing = false; if (shown.id != null) draft = null }) { saved(it, shown.id == null) }
    }
    asked?.takeIf { !hidden }?.let { cell -> WhySheet(game, cell, { asked = null }, { it: Entry -> asked = null; change(it) }.takeIf { !game.finished }) }
    marking?.takeIf { !hidden }?.let { cell ->
        val history = @Composable { FieldHistory(game, cell, library, signs) { marking = null; onReplay(it) } }
        // Beside a card of mine there is nothing to mark, only who saw it, and that takes a tap.
        if (game.finished || cell.card in game.myCards && cell.owner != game.me) AppSheet(fieldName(game, cell), { marking = null }) { history() }
        else MarkSheet(fieldName(game, cell), library, game.marks[cell], sheet[cell].origin != Origin.MINE, cell.owner == SOLUTION, { marking = null }, onMarks, {
            marking = null
            onChange(game.mark(cell, it))
        }, history)
    }
    oneOf?.let { asked -> OneOfSheet(game, asked, { oneOf = it }, { oneOf = null }) { answered(asked, it) } }
    if (askingMore) MoreCardsSheet(game, more, { askingMore = false }) { onChange(game.copy(handSizes = it)); askingMore = false }
    if (choosingHelp) HelpSheetFor(game, { choosingHelp = false }, ::help)
    if (helping) HelpSheet({ helping = false; onGuide() }) { helping = false }
    if (finishing) FinishSheet(game, { finishing = false }) { winner ->
        finishing = false
        onFinish(winner)
    }
}

@Composable
fun HideButton(hidden: Boolean, onHide: (Boolean) -> Unit) = ToolButton(
    if (hidden) R.drawable.ic_eye_off_outline else R.drawable.ic_eye_outline,
    stringResource(if (hidden) R.string.show_notes else R.string.hide_notes), { onHide(!hidden) }, active = hidden,
)

/** Ends the game with one tap. */
@Composable
fun FinishSheet(game: Game, onDismiss: () -> Unit, onFinish: (Int?) -> Unit) = AppSheet(stringResource(R.string.who_won), onDismiss) {
    for (player in game.players) PillButton(playerName(game, player.id), { onFinish(player.id) })
    PillButton(stringResource(R.string.nobody_won), { onFinish(null) })
}

/** The phone lies on the table for an hour and is touched now and then; it should not have to be unlocked each time. */
@Composable
fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun GameMenu(
    game: Game, onSetup: () -> Unit, onAccuse: () -> Unit, onHelpLevel: () -> Unit, onFinish: () -> Unit, onReplay: () -> Unit, onSettings: () -> Unit,
    onHelp: () -> Unit,
) = Box {
    var shown by remember { mutableStateOf(false) }
    ToolButton(R.drawable.ic_dots_vertical, stringResource(R.string.more), { shown = true })
    DropdownMenu(shown, { shown = false }) {
        DropdownMenuItem(
            { Text(stringResource(R.string.names_and_cards)) }, { shown = false; onSetup() },
            leadingIcon = { SymbolIcon(R.drawable.ic_account_multiple_outline, null) },
        )
        if (!game.finished) DropdownMenuItem(
            { Text(stringResource(R.string.wrong_accusation)) }, { shown = false; onAccuse() },
            leadingIcon = { SymbolIcon(R.drawable.ic_gavel, null) },
        )
        DropdownMenuItem(
            { Text(stringResource(R.string.help_level)) }, { shown = false; onHelpLevel() },
            leadingIcon = { SymbolIcon(R.drawable.ic_lightbulb_on_outline, null) },
        )
        DropdownMenuItem(
            { Text(stringResource(if (game.finished) R.string.continue_game else R.string.finish_game)) }, { shown = false; onFinish() },
            leadingIcon = { SymbolIcon(if (game.finished) R.drawable.ic_play else R.drawable.ic_flag_checkered, null) },
        )
        DropdownMenuItem(
            { Text(stringResource(R.string.replay)) }, { shown = false; onReplay() },
            leadingIcon = { SymbolIcon(R.drawable.ic_movie_play_outline, null) },
        )
        DropdownMenuItem(
            { Text(stringResource(R.string.settings)) }, { shown = false; onSettings() },
            leadingIcon = { SymbolIcon(R.drawable.ic_cog_outline, null) },
        )
        DropdownMenuItem(
            { Text(stringResource(R.string.help)) }, { shown = false; onHelp() },
            leadingIcon = { SymbolIcon(R.drawable.ic_help_circle_outline, null) },
        )
    }
}
