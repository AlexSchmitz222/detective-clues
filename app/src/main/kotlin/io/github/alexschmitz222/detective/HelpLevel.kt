// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.alexschmitz222.detective.core.Deduction
import io.github.alexschmitz222.detective.core.Entry
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.Help
import io.github.alexschmitz222.detective.core.Hints
import io.github.alexschmitz222.detective.core.NoteSheet
import io.github.alexschmitz222.detective.core.card
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@StringRes
fun helpName(help: Help): Int = when (help) {
    Help.PAPER -> R.string.level_paper
    Help.FILL -> R.string.level_fill
    Help.HINTS -> R.string.level_hints
    Help.COMBINE -> R.string.combine
}

@StringRes
fun helpText(help: Help): Int = when (help) {
    Help.PAPER -> R.string.level_paper_text
    Help.FILL -> R.string.level_fill_text
    Help.HINTS -> R.string.level_hints_text
    Help.COMBINE -> R.string.level_combine_text
}

/** Enough for the longest explanation at normal font size, so that nothing below it jumps while the slider moves. */
private const val EXPLANATION_LINES = 3

/** A small stroke under each of the [count] stops of a slider. */
private fun Modifier.stopMarks(count: Int, color: Color) = drawBehind {
    val last = count - 1
    val top = center.y + SliderMarks.away.toPx()
    for (stop in 0..last) {
        val edge = SliderMarks.handle.toPx() / 2 + if (stop in 1 until last) SliderMarks.end.toPx() else 0f
        val x = edge + (size.width - 2 * edge) * stop / last
        drawLine(color, Offset(x, top), Offset(x, top + SliderMarks.height.toPx()), SliderMarks.width.toPx())
    }
}

/** How much the app does by itself: a slider with a stop for each level, and what the level means. */
@Composable
fun HelpChoice(help: Help, onChange: (Help) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
    val title = stringResource(R.string.help_level)
    val level = stringResource(R.string.level_of, help.ordinal + 1, Help.entries.size, stringResource(helpName(help)))
    Text(level, style = MaterialTheme.typography.bodyLarge)
    val mark = MaterialTheme.colorScheme.outline
    val state = remember { SliderState(help.ordinal.toFloat(), Help.entries.size - 2, trackRange = 0f..Help.entries.lastIndex.toFloat()) }
    state.value = help.ordinal.toFloat()
    Slider(
        state, { onChange(Help.entries[it.roundToInt()]) },
        Modifier.stopMarks(Help.entries.size, mark).semantics { contentDescription = title; stateDescription = level },
        // The strokes below show the stops; the dots of Material would only say it a second time.
        track = { SliderDefaults.Track(it, drawStopIndicator = null, drawTick = { _, _ -> }) },
    )
    Text(stringResource(helpText(help)), minLines = EXPLANATION_LINES, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Another level for a game that was begun already. */
@Composable
fun HelpSheetFor(game: Game, onDismiss: () -> Unit, onSave: (Help) -> Unit) {
    var help by rememberSaveable { mutableStateOf(game.help) }
    AppSheet(
        stringResource(R.string.help_level), onDismiss, footer = { PillButton(stringResource(R.string.save), { onSave(help) }, kind = PillKind.Primary) },
    ) { HelpChoice(help) { help = it } }
}

/** In place of a card: the user has asked where the contradiction is. */
const val CONFLICT = ""

/** What can be told without giving the answer away: the [card] to look at, or that the notes contradict each other. */
private class Hint(val card: String?, val conflict: Deduction.Conflict?)

/**
 * Tells only that something can be worked out; where, when the user asks for it with [onAsk]. [told]: the card the user has asked for, or
 * [CONFLICT]; once there is something else to tell, it is forgotten with [onForget], or the next hint for it would come without being asked for.
 * There is always a line, so that the table does not jump under the finger with every mark.
 */
@Composable
fun HintNote(game: Game, told: String?, onForget: () -> Unit, onAsk: (String) -> Unit, onOpen: (Entry) -> Unit) {
    // Worked out in the background; until then the last one stays.
    val hint by produceState<Hint?>(null, game) {
        value = withContext(Dispatchers.Default) { Deduction.solve(game).let { Hint(Hints.card(NoteSheet(game, emptyMap()), it.cells), it.conflict) } }
    }
    val now = hint
    val card = now?.card
    val conflict = now?.conflict
    val about = if (conflict != null) CONFLICT else card
    LaunchedEffect(now, told) { if (now != null && told != null && told != about) onForget() }
    if (conflict != null && told == CONFLICT) return ConflictNote(game, conflict, onOpen)
    val colors = MaterialTheme.colorScheme
    Note(
        if (conflict != null) R.drawable.ic_alert_outline else R.drawable.ic_lightbulb_on_outline,
        when {
            conflict != null -> stringResource(R.string.hint_conflict)
            card == null -> stringResource(R.string.hint_none)
            card == told -> stringResource(R.string.hint_card, game.card(card).name)
            else -> stringResource(R.string.hint_some)
        },
        colors.surfaceContainerHigh, colors.onSurface,
        if (conflict != null) { { onAsk(CONFLICT) } } else if (card != null && card != told) { { onAsk(card) } } else null,
    )
}

/** Once the app knows all three cards. */
@Composable
fun SolutionNote(names: String) = MaterialTheme.colorScheme.let { colors ->
    Note(R.drawable.ic_trophy_outline, stringResource(R.string.solution_known, names), colors.primaryContainer, colors.onPrimaryContainer, null)
}

/** A line above the table that is read out when it changes. [onWhere]: there is more to tell. */
@Composable
private fun Note(icon: Int, text: String, background: Color, content: Color, onWhere: (() -> Unit)?) = Row(
    Modifier.fillMaxWidth().background(background).padding(horizontal = Spacing.medium, vertical = Spacing.tiny).heightIn(min = TouchTarget),
    horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalAlignment = Alignment.CenterVertically,
) {
    SymbolIcon(icon, null, tint = content)
    // With a large font the text scrolls, so that there is room for the table.
    Text(
        text, Modifier.weight(1f).heightIn(max = NoteHeight).verticalScroll(rememberScrollState()).semantics { liveRegion = LiveRegionMode.Polite },
        color = content, style = MaterialTheme.typography.bodyMedium,
    )
    if (onWhere != null) PillButton(stringResource(R.string.hint_where), onWhere, Modifier)
}
