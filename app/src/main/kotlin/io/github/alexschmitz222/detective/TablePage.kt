// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.min
import io.github.alexschmitz222.detective.core.Aim
import io.github.alexschmitz222.detective.core.Category
import io.github.alexschmitz222.detective.core.Cell
import io.github.alexschmitz222.detective.core.Field
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.Library
import io.github.alexschmitz222.detective.core.Marks
import io.github.alexschmitz222.detective.core.NoteSheet
import io.github.alexschmitz222.detective.core.Origin
import io.github.alexschmitz222.detective.core.OwnMark
import io.github.alexschmitz222.detective.core.SOLUTION
import io.github.alexschmitz222.detective.core.answering
import io.github.alexschmitz222.detective.core.numbers
import io.github.alexschmitz222.detective.core.player
import io.github.alexschmitz222.detective.core.seenInEntries
import kotlin.math.roundToInt

/** Who a column belongs to. */
private data class Owner(val id: Int, val name: String, val me: Boolean)

/**
 * What can be done with a field: note that a player saw my card, ask why the app has filled it in, hold it, and take the next mark. A
 * tap on the name of another player notes something about that one.
 */
class TableActions(
    val onName: (Int) -> Unit, val onSeen: (Cell) -> Unit, val onWhy: (Cell) -> Unit, val onHold: (Cell) -> Unit, val onMark: (Cell, String?) -> Unit,
)

/**
 * The note sheet: a row for each card, a column for the solution, for me and for the others in the order they sit after me.
 * The names of the cards and the head stay in place; the columns scroll together where they do not fit. Without [actions] it
 * is only to look at. The [changed] fields stand out. [target]: what the finger of the guide points at.
 */
@Composable
fun TablePage(sheet: NoteSheet, library: Library, list: LazyListState, actions: TableActions?, changed: Set<Cell> = emptySet(), target: Target? = null) {
    val game = sheet.game
    val solution = stringResource(R.string.solution)
    val owners = remember(game.players, game.me, solution) {
        listOf(Owner(SOLUTION, solution, false)) + (listOf(game.me) + game.answering(game.me)).map { Owner(it, game.player(it).name, it == game.me) }
    }
    val inEntries = remember(game.entries, game.me) { game.seenInEntries() }
    val scroll = rememberScrollState()
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = Spacing.small)) {
        val font = LocalDensity.current.fontScale
        val smallest = TableSizes.field * font.coerceIn(1f, TableSizes.MAX_COLUMN_SCALE)
        val nameWidth = min(TableSizes.name * font, maxWidth * TableSizes.NAME_SHARE)
            .coerceAtMost(maxOf(maxWidth - smallest * owners.size, TableSizes.nameMin * font))
        val column = maxOf(smallest, (maxWidth - nameWidth) / owners.size)
        val step = with(LocalDensity.current) { column.toPx() }
        LaunchedEffect(changed) { scroll.show(owners.indices.filter { index -> changed.any { it.owner == owners[index].id } }, step) }
        Column {
            Head(owners, nameWidth, column, scroll, target, actions?.onName?.takeIf { !game.finished })
            LazyColumn(Modifier.fillMaxSize(), list) {
                for (category in Category.entries) {
                    item(category.id) {
                        Row(
                            Modifier.padding(Spacing.small).semantics(mergeDescendants = true) { heading() },
                            Arrangement.spacedBy(Spacing.small), Alignment.CenterVertically,
                        ) {
                            Text(stringResource(categoryName(category)), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            if (game.help.deduces) Text(
                                if (sheet.found(category)) stringResource(R.string.solution_found) else stringResource(R.string.still_possible, sheet.candidates(category).size),
                                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(game.cards.filter { it.category == category }, { it.key }) { card ->
                        Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
                            CardName(card, Modifier.width(nameWidth).padding(horizontal = Spacing.small), style = MaterialTheme.typography.bodyMedium)
                            Row(Modifier.weight(1f).horizontalScroll(scroll)) {
                                for (owner in owners) {
                                    val cell = Cell(card.key, owner.id)
                                    val size = Modifier.width(column).fillMaxHeight().heightIn(min = TableSizes.field).aimedAt(target, Aim.Field(cell))
                                    // Nobody else has a card of mine; there it counts who saw it. What stands in an entry is changed there.
                                    val mine = card.key in game.myCards && !owner.me && owner.id != SOLUTION
                                    SheetField(
                                        card.name, owner, sheet[cell], mine, game.finished, library, if (cell in changed) size.standOut(sheet) else size,
                                        onTap = actions?.tapOn(sheet, cell, mine, cell in inEntries),
                                        onHold = actions?.let { { it.onHold(cell) } },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Scrolls to the first of the rows of these [wanted] cards, unless one of them is in sight. */
suspend fun LazyListState.show(game: Game, wanted: Set<String>) {
    // In front of each kind stands its heading.
    val rows = Category.entries.flatMap { category -> listOf(null) + game.cards.filter { it.category == category }.map { it.key } }
    val places = wanted.map { rows.indexOf(it) }.ifEmpty { return }
    val shown = layoutInfo.visibleItemsInfo.filter { it.offset >= 0 && it.offset + it.size <= layoutInfo.viewportEndOffset }.map { it.index }
    if (places.none { it in shown }) animateScrollToItem((places.min() - 1).coerceAtLeast(0))
}

/** Scrolls to the first of these [columns], each [width] wide, unless one of them is in sight. */
private suspend fun ScrollState.show(columns: List<Int>, width: Float) {
    if (columns.isNotEmpty() && columns.none { it * width >= value - 1 && (it + 1) * width <= value + viewportSize + 1 })
        animateScrollTo((columns.first() * width).roundToInt())
}

/** What a tap on a field does; null if there is nothing to do. A finished game goes from hand to hand: there it only tells the history. */
private fun TableActions.tapOn(sheet: NoteSheet, cell: Cell, mine: Boolean, inEntry: Boolean): (() -> Unit)? {
    val origin = sheet[cell].origin
    return when {
        mine && inEntry || !mine && origin == Origin.CERTAIN -> null
        !mine && origin == Origin.DERIVED -> ({ onWhy(cell) })
        sheet.game.finished -> ({ onHold(cell) })
        mine -> ({ onSeen(cell) })
        else -> ({ onMark(cell, sheet.next(cell)) })
    }
}

/** A frame around a field that has just changed, which also grows into its place. */
@Composable
private fun Modifier.standOut(sheet: NoteSheet): Modifier {
    val motion = rememberMotion()
    val scale = remember(sheet) { Animatable(if (motion) CHANGED_SCALE else 1f) }
    LaunchedEffect(sheet) { scale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)) }
    val changed = stringResource(R.string.field_changed)
    return semantics { stateDescription = changed }.graphicsLayer { scaleX = scale.value; scaleY = scale.value }
        .border(TableSizes.changedFrame, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraSmall)
}

private const val CHANGED_SCALE = 0.5f

/** One field in the look that says where its sign comes from. */
@Composable
private fun SheetField(
    card: String, owner: Owner, field: Field, mine: Boolean, finished: Boolean, library: Library, modifier: Modifier, onTap: (() -> Unit)?, onHold: (() -> Unit)?,
) {
    val note = field.note?.let { library.mark(it) ?: OwnMark(it, UNKNOWN_SIGN, stringResource(R.string.own_mark)) }
    val mark = field.mark
    when {
        mine || field.seen -> SeenField(
            card, owner.name, field.seen, modifier,
            if (finished) R.string.field_history else if (field.seen) R.string.not_shown else R.string.shown, onTap, onHold,
            if (mine) R.string.player_seen else R.string.solution_seen,
        )
        mark != null && field.origin == Origin.CERTAIN -> CertainField(card, owner, mark, note, modifier, onHold)
        field.origin == Origin.DERIVED -> DerivedField(card, owner, mark == Marks.YES, note, modifier, onTap, onHold)
        else -> OpenField(card, owner, field, note, modifier, if (finished) R.string.field_history else R.string.change, onTap, onHold)
    }
}

/** For a mark of the user's own that is not in the library, such as after the app was installed anew. */
private const val UNKNOWN_SIGN = "•"

@Composable
private fun Head(owners: List<Owner>, nameWidth: Dp, column: Dp, scroll: ScrollState, target: Target?, onName: ((Int) -> Unit)?) =
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.small), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(nameWidth))
        Row(Modifier.weight(1f).horizontalScroll(scroll), verticalAlignment = Alignment.CenterVertically) {
            for (owner in owners) Box(
                Modifier.width(column).aimedAt(target, Aim.Name(owner.id)).padding(horizontal = Spacing.hair).then(if (onName == null || owner.me || owner.id == SOLUTION) Modifier else Modifier.named(onName, owner.id)),
                Alignment.Center,
            ) { Text(
                owner.name,
                color = if (owner.me) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (owner.me) FontWeight.Bold else null,
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium,
            ) }
        }
    }

/** A name that can be tapped has a frame like a field. */
@Composable
private fun Modifier.named(onName: (Int) -> Unit, id: Int): Modifier {
    val shape = MaterialTheme.shapes.extraSmall
    return heightIn(min = TouchTarget).clip(shape).border(Spacing.hair, MaterialTheme.colorScheme.outline, shape)
        .clickable(onClickLabel = stringResource(R.string.one_of_note), role = Role.Button) { onName(id) }
}

/** A field that is up to me, with the small numbers of the entries it can be meant by; a [tap] takes the next mark, or what it says instead. */
@Composable
private fun OpenField(
    card: String, owner: Owner, field: Field, note: OwnMark?, modifier: Modifier, @StringRes tap: Int, onTap: (() -> Unit)?, onHold: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    val mark = field.mark
    val (background, content) = when {
        mark == Marks.YES -> colors.primaryContainer to colors.onPrimaryContainer
        mark == Marks.MAYBE || note != null -> colors.tertiaryContainer to colors.onTertiaryContainer
        else -> colors.surfaceContainerLow to colors.onSurface
    }
    val state = among(note?.meaning ?: stringResource(fieldState(mark, owner.id == SOLUTION)), field)
    FieldBox(
        stringResource(R.string.field, card, owner.name, state), background, content, mark?.takeIf { note == null }?.let(::markIcon),
        modifier, stringResource(tap), onTap, onHold, sign = note?.sign, corner = field.numbers,
    )
}

/** Adds to the [state] of a field the entries that say it is one of three. */
@Composable
fun among(state: String, field: Field): String =
    if (field.among.isEmpty()) state else stringResource(R.string.field_among, state, field.among.joinToString())

/** A field that needs no mark of mine. It looks sunk in and cannot be tapped; a [note] stands small in its corner. */
@Composable
private fun CertainField(card: String, owner: Owner, mark: String, note: OwnMark?, modifier: Modifier, onHold: (() -> Unit)?) = FieldBox(
    stringResource(R.string.field, card, owner.name, noted(stringResource(fieldState(mark, owner.id == SOLUTION)), note)),
    MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant, markIcon(mark), modifier, onHold = onHold, corner = listOfNotNull(note?.sign),
)

/** A field that the app has worked out: the sign stands in a circle, and a tap tells why. */
@Composable
private fun DerivedField(card: String, owner: Owner, has: Boolean, note: OwnMark?, modifier: Modifier, onWhy: (() -> Unit)?, onHold: (() -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    val (background, content) = if (has) colors.primaryContainer to colors.onPrimaryContainer else colors.surfaceContainerLow to colors.onSurface
    val state = stringResource(R.string.field_derived, stringResource(fieldState(has, owner.id == SOLUTION)))
    FieldBox(
        stringResource(R.string.field, card, owner.name, noted(state, note)), background, content, derivedIcon(has),
        modifier, stringResource(R.string.why), onWhy, onHold, corner = listOfNotNull(note?.sign),
    )
}

@Composable
private fun noted(state: String, note: OwnMark?): String = if (note == null) state else stringResource(R.string.field_noted, state, note.meaning)

/**
 * The field of another player beside a card of mine: a cross, or an eye once the player has [seen] the card. In the column
 * of the solution the eye says that all have; [seenText] tells what it means.
 */
@Composable
private fun SeenField(
    card: String, owner: String, seen: Boolean, modifier: Modifier, @StringRes tap: Int, onTap: (() -> Unit)?, onHold: (() -> Unit)?, @StringRes seenText: Int,
) {
    val colors = MaterialTheme.colorScheme
    val (background, content) =
        if (seen) colors.secondaryContainer to colors.onSecondaryContainer else colors.surfaceContainerHighest to colors.onSurfaceVariant
    FieldBox(
        stringResource(R.string.field, card, owner, stringResource(if (seen) seenText else R.string.player_no)), background, content,
        if (seen) R.drawable.ic_eye_outline else R.drawable.ic_close_thick, modifier,
        stringResource(tap), onTap, onHold,
    )
}

/**
 * What all fields look like: an [icon] or a [sign] of the user's own in the middle, another one small in the [corner], the first that fits.
 * Without [onTap] it cannot be tapped, but perhaps still be held.
 */
@Composable
private fun FieldBox(
    description: String, background: Color, content: Color, @DrawableRes icon: Int?, modifier: Modifier,
    action: String? = null, onTap: (() -> Unit)? = null, onHold: (() -> Unit)? = null, sign: String? = null, corner: List<String> = emptyList(),
) {
    val shape = MaterialTheme.shapes.extraSmall
    val all = stringResource(R.string.all_marks)
    val hold by rememberUpdatedState(onHold)
    val touch = when {
        // The frame says what can be tapped; the fill alone has too little contrast for that.
        onTap != null -> Modifier.border(Spacing.hair, MaterialTheme.colorScheme.outline, shape)
            .combinedClickable(onClickLabel = action, role = Role.Button, onLongClickLabel = all.takeIf { onHold != null }, onLongClick = onHold, onClick = onTap)
        // Not a button: a tap does nothing here, and TalkBack must not say otherwise.
        onHold != null -> Modifier.pointerInput(Unit) { detectTapGestures(onLongPress = { hold?.invoke() }) }
            .semantics { onLongClick(all) { hold?.invoke(); true } }
        else -> Modifier
    }
    Box(
        modifier.padding(Spacing.hair).clip(shape).background(background).then(touch).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) SymbolIcon(icon, null, tint = content)
        if (sign != null) Text(sign, Modifier.clearAndSetSemantics {}, color = content, style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false)
        if (corner.isNotEmpty()) FirstThatFits(corner, content, Modifier.align(Alignment.TopEnd).padding(horizontal = Spacing.tiny).clearAndSetSemantics {})
    }
}

/** Of these [texts] the first one that is not too wide, else the last one. */
@Composable
private fun FirstThatFits(texts: List<String>, color: Color, modifier: Modifier) = Layout(
    { for (text in texts) Text(text, color = color, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) }, modifier,
) { all, limits ->
    val measured = all.map { it.measure(Constraints()) }
    val fits = measured.firstOrNull { it.width <= limits.maxWidth } ?: measured.last()
    layout(fits.width, fits.height) { fits.place(0, 0) }
}

@DrawableRes
fun derivedIcon(has: Boolean): Int = if (has) R.drawable.ic_check_circle_outline else R.drawable.ic_close_circle_outline

@StringRes
fun fieldState(has: Boolean, solution: Boolean): Int = fieldState(if (has) Marks.YES else Marks.NO, solution)

@DrawableRes
fun markIcon(mark: String): Int = when (mark) {
    Marks.YES -> R.drawable.ic_check_bold
    Marks.NO -> R.drawable.ic_close_thick
    else -> R.drawable.ic_help
}

@StringRes
fun fieldState(mark: String?, solution: Boolean): Int = when (mark) {
    null -> R.string.field_empty
    Marks.YES -> if (solution) R.string.solution_yes else R.string.player_yes
    Marks.NO -> if (solution) R.string.solution_no else R.string.player_no
    else -> if (solution) R.string.solution_maybe else R.string.player_maybe
}
