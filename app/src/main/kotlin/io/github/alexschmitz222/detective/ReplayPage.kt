// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.alexschmitz222.detective.core.Accusation
import io.github.alexschmitz222.detective.core.BasisChange
import io.github.alexschmitz222.detective.core.Category
import io.github.alexschmitz222.detective.core.Cell
import io.github.alexschmitz222.detective.core.Change
import io.github.alexschmitz222.detective.core.Entry
import io.github.alexschmitz222.detective.core.EntryChange
import io.github.alexschmitz222.detective.core.Field
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.Library
import io.github.alexschmitz222.detective.core.MarkChange
import io.github.alexschmitz222.detective.core.Marks
import io.github.alexschmitz222.detective.core.Moment
import io.github.alexschmitz222.detective.core.Origin
import io.github.alexschmitz222.detective.core.Replay
import io.github.alexschmitz222.detective.core.SOLUTION
import io.github.alexschmitz222.detective.core.SeenChange
import io.github.alexschmitz222.detective.core.Suspicion
import io.github.alexschmitz222.detective.core.card
import io.github.alexschmitz222.detective.core.player
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Long enough to read what happened and to see where. */
private const val STEP_MILLIS = 1800L

@Composable
private fun replayOf(game: Game): Replay? {
    val replay by produceState<Replay?>(null, game) { value = withContext(Dispatchers.Default) { Replay.of(game) } }
    return replay
}

/**
 * The game once more, step by step in the table. It begins at step [start], or at the beginning and then runs by itself.
 * In a running game the notes can be [hidden] here too; there the game can be finished, so that nothing is in the way any more.
 */
@Composable
fun ReplayPage(
    game: Game, library: Library, hidden: Boolean, start: Int?, onHide: (Boolean) -> Unit, onFinish: (Int?) -> Unit, onBack: () -> Unit,
) {
    val moments = replayOf(game)?.moments
    var step by rememberSaveable { mutableIntStateOf(start ?: 0) }
    var playing by rememberSaveable { mutableStateOf(start == null) }
    var finishing by rememberSaveable { mutableStateOf(false) }
    val list = rememberLazyListState()
    val last = moments?.lastIndex ?: 0
    LaunchedEffect(playing, step, last, hidden) {
        if (hidden) playing = false
        if (!playing || moments == null) return@LaunchedEffect
        if (step < last) { delay(STEP_MILLIS); step++ } else playing = false
    }
    KeepScreenOn()
    val moment = moments?.getOrNull(step)
    LaunchedEffect(moment) { if (moment != null) list.show(moment) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val low = maxHeight < LowHeight
        Column {
            Column(Modifier.padding(horizontal = Spacing.medium)) { PageHeader(stringResource(R.string.replay), onBack) { if (!game.finished) HideButton(hidden, onHide) } }
            when {
                hidden -> Covered { finishing = true }
                moment == null -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                last == 0 -> Box(Modifier.fillMaxSize(), Alignment.Center) { EmptyState(R.drawable.ic_movie_play_outline, stringResource(R.string.replay_empty)) }
                else -> {
                    val table = @Composable { TablePage(moment.sheet, library, list, null, moment.changed) }
                    val controls = @Composable {
                        Controls(step, last, playing, { step = it; playing = false }) {
                            if (!playing && step == last) step = 0
                            playing = !playing
                        }
                    }
                    if (low) Row {
                        Box(Modifier.weight(3f)) { table() }
                        Column(Modifier.weight(2f).fillMaxHeight().padding(horizontal = Spacing.medium)) {
                            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { StepText(moment) }
                            controls()
                        }
                    } else {
                        Box(Modifier.weight(1f)) { table() }
                        Column(Modifier.pageWidth().padding(horizontal = Spacing.medium)) {
                            Box(Modifier.heightIn(min = ReplayText)) { StepText(moment) }
                            controls()
                        }
                    }
                }
            }
        }
    }
    if (finishing) FinishSheet(game, { finishing = false }) { winner ->
        finishing = false
        onFinish(winner)
        playing = true
    }
}

/** In place of the table while the notes are hidden. Who watches it after the game may have forgotten to finish it. */
@Composable
private fun Covered(onFinish: () -> Unit) = Box(Modifier.fillMaxSize(), Alignment.Center) {
    Column(Modifier.pageWidth().verticalScroll(rememberScrollState()).padding(Spacing.medium)) {
        EmptyState(R.drawable.ic_eye_off_outline, stringResource(R.string.hidden_note) + "\n\n" + stringResource(R.string.replay_hidden))
        PillButton(stringResource(R.string.finish_game), onFinish, icon = R.drawable.ic_flag_checkered)
    }
}

/** Scrolls to the first field that changed, unless one of them is in sight. */
private suspend fun LazyListState.show(moment: Moment) {
    val cards = moment.sheet.game.cards
    // In front of each kind stands its heading.
    val rows = Category.entries.flatMap { category -> listOf(null) + cards.filter { it.category == category }.map { it.key } }
    val changed = moment.changed.map { rows.indexOf(it.card) }.ifEmpty { return }
    val shown = layoutInfo.visibleItemsInfo.filter { it.offset >= 0 && it.offset + it.size <= layoutInfo.viewportEndOffset }.map { it.index }
    if (changed.none { it in shown }) animateScrollToItem((changed.min() - 1).coerceAtLeast(0))
}

@Composable
private fun StepText(moment: Moment) = Column(
    Modifier.fillMaxWidth().padding(vertical = Spacing.small).semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(Spacing.tiny),
) {
    val change = moment.done.firstOrNull()
    val entry = (change as? EntryChange)?.let { it.after ?: it.before }
    Text(listOfNotNull(clock(moment), momentText(moment, entry == null)).joinToString("  ·  "), style = MaterialTheme.typography.titleSmall)
    if (change is EntryChange && entry != null) EntryRow(moment.sheet.game, entry, change.index + 1, null)
}

@Composable
private fun Controls(step: Int, last: Int, playing: Boolean, onStep: (Int) -> Unit, onPlay: () -> Unit) = Column(Modifier.padding(bottom = Spacing.small)) {
    val position = stringResource(R.string.replay_step, step, last)
    val label = stringResource(R.string.replay_position)
    Slider(
        step.toFloat(), { onStep(it.roundToInt()) }, Modifier.semantics { contentDescription = label; stateDescription = position },
        valueRange = 0f..last.toFloat(),
    )
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Spacing.medium), Alignment.CenterVertically) {
        Text(position, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        ToolButton(R.drawable.ic_chevron_left, stringResource(R.string.replay_back), { onStep(step - 1) }, enabled = step > 0)
        ToolButton(
            if (playing) R.drawable.ic_pause else R.drawable.ic_play, stringResource(if (playing) R.string.replay_pause else R.string.replay_play), onPlay, active = playing,
        )
        ToolButton(R.drawable.ic_chevron_right, stringResource(R.string.replay_next), { onStep(step + 1) }, enabled = step < last)
    }
}

/** What became of one field, the oldest first. A tap shows the whole table at that time. */
@Composable
fun FieldHistory(game: Game, cell: Cell, library: Library, onOpen: (Int) -> Unit) {
    val moments = replayOf(game)?.of(cell) ?: return
    Heading(stringResource(R.string.field_history))
    val shown = moments.filter { it.step > 0 || it.field.mark != null }
    if (shown.isEmpty()) Text(stringResource(R.string.field_history_empty), style = MaterialTheme.typography.bodyMedium)
    val action = stringResource(R.string.replay_open)
    for (one in shown) FilledRow(Modifier.clickable(onClickLabel = action, role = Role.Button) { onOpen(one.step) }) {
        ListItem(
            headlineContent = { Text(fieldText(one.field, cell, library)) }, modifier = it,
            overlineContent = clock(one.moment)?.let { time -> { Text(time) } },
            supportingContent = { Text(momentText(one.moment, true, cell)) },
            leadingContent = { FieldSign(one.field, library) }, colors = rowColors(),
        )
    }
}

@Composable
private fun FieldSign(field: Field, library: Library) {
    val mark = field.mark
    val note = field.note
    when {
        field.seen -> SymbolIcon(R.drawable.ic_eye_outline, null)
        field.origin == Origin.DERIVED -> SymbolIcon(derivedIcon(mark == Marks.YES), null)
        mark != null -> SymbolIcon(markIcon(mark), null)
        note != null -> MarkSign(library.mark(note)?.sign.orEmpty())
        else -> Spacer(Modifier.size(SmallIcon))
    }
}

@Composable
private fun fieldText(field: Field, cell: Cell, library: Library): String {
    val solution = cell.owner == SOLUTION
    val note = field.note
    val state = when {
        field.seen -> stringResource(if (solution) R.string.solution_seen else R.string.player_seen)
        field.mark == null && note != null -> return library.mark(note)?.meaning ?: stringResource(R.string.own_mark)
        else -> stringResource(fieldState(field.mark, solution))
    }
    return if (field.origin == Origin.DERIVED) stringResource(R.string.field_derived, state) else state
}

/** The time of day; null if nobody knows it. */
@Composable
private fun clock(moment: Moment): String? = moment.at?.let { DateUtils.formatDateTime(LocalContext.current, it, DateUtils.FORMAT_SHOW_TIME) }

/**
 * What the user did at this [moment]. If an entry was made and it is not [full], the entry itself stands beside it. A mark in the
 * field [of] whose history this is needs no name.
 */
@Composable
private fun momentText(moment: Moment, full: Boolean, of: Cell? = null): String {
    val game = moment.sheet.game
    val change = moment.done.firstOrNull() ?: return stringResource(R.string.step_start)
    if (moment.done.any { it is MarkChange && it.cell == of }) return stringResource(R.string.step_here)
    if (moment.done.size > 1 && moment.done.all { it is MarkChange || it is SeenChange }) return stringResource(R.string.step_marks)
    return when (change) {
        is MarkChange -> markText(game, change)
        is SeenChange -> stringResource(if (change.seen) R.string.step_seen else R.string.step_not_seen, game.player(change.cell.owner).name, game.card(change.cell.card).name)
        is BasisChange -> stringResource(basisText(change))
        is EntryChange -> entryText(game, change, full)
    }
}

@Composable
private fun markText(game: Game, change: MarkChange): String {
    val after = change.after ?: return stringResource(R.string.step_mark_removed, fieldName(game, change.cell))
    if (after !in Marks.builtIn) return stringResource(R.string.step_own_mark, fieldName(game, change.cell))
    return stringResource(R.string.step_mark, fieldText(game, change.cell, stringResource(fieldState(after, change.cell.owner == SOLUTION))))
}

private fun basisText(change: Change): Int = when {
    change !is BasisChange || change.before.copy(combine = change.after.combine, handSizes = change.after.handSizes) != change.after -> R.string.step_cards
    change.before.combine == change.after.combine -> R.string.step_hand_sizes
    change.after.combine -> R.string.step_combine_on
    else -> R.string.step_combine_off
}

@Composable
private fun entryText(game: Game, change: EntryChange, full: Boolean): String {
    val entry: Entry = change.after ?: change.before ?: return ""
    val number = change.index + 1
    val what = when {
        change.after == null -> stringResource(R.string.step_entry_deleted, number)
        change.before != null -> stringResource(R.string.step_entry_changed, number)
        else -> stringResource(R.string.step_entry, number)
    }
    if (!full) return what
    val who = when (entry) {
        is Suspicion -> stringResource(R.string.entry_asks, number, game.player(entry.asker).name)
        is Accusation -> stringResource(R.string.entry_accuses, number, game.player(entry.player).name)
    }
    val cards = entry.cards.joinToString { game.card(it).name }
    return if (change.after != null && change.before == null) stringResource(R.string.step_entry_full, who, cards) else what
}
