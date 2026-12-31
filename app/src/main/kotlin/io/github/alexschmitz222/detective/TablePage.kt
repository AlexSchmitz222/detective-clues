// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.min
import io.github.alexschmitz222.detective.core.Category
import io.github.alexschmitz222.detective.core.Cell
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.Marks
import io.github.alexschmitz222.detective.core.SOLUTION
import io.github.alexschmitz222.detective.core.answering
import io.github.alexschmitz222.detective.core.certain
import io.github.alexschmitz222.detective.core.player
import io.github.alexschmitz222.detective.core.seenByAll
import io.github.alexschmitz222.detective.core.seenInEntries

/** Who a column belongs to. */
private data class Owner(val id: Int, val name: String, val me: Boolean)

/**
 * The note sheet: a row for each card, a column for the solution, for me and for the others in the order they sit after me.
 * The names of the cards and the head stay in place; the columns scroll together where they do not fit. What the app has
 * [derived] fills the fields that are open otherwise; a tap on one of those asks why.
 */
@Composable
fun TablePage(game: Game, derived: Map<Cell, Boolean>, hidden: Boolean, onSeen: (Cell) -> Unit, onWhy: (Cell) -> Unit, onMark: (Cell, String?) -> Unit) {
    val solution = stringResource(R.string.solution)
    val owners = remember(game.players, game.me, solution) {
        listOf(Owner(SOLUTION, solution, false)) + (listOf(game.me) + game.answering(game.me)).map { Owner(it, game.player(it).name, it == game.me) }
    }
    val certainly = remember(game) { game.certain() }
    val inEntries = remember(game.entries, game.me) { game.seenInEntries() }
    val seenByAll = remember(game) { game.seenByAll() }
    val scroll = rememberScrollState()
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = Spacing.small)) {
        val font = LocalDensity.current.fontScale
        val nameWidth = min(TableSizes.name * font, maxWidth * TableSizes.NAME_SHARE)
        val smallest = TableSizes.field * font.coerceIn(1f, TableSizes.MAX_COLUMN_SCALE)
        val column = maxOf(smallest, (maxWidth - nameWidth) / owners.size)
        Column {
            // Not in the list: that would keep its place and leave the note above it, out of sight.
            if (hidden) HiddenNote()
            Head(owners, nameWidth, column, scroll)
            LazyColumn(Modifier.fillMaxSize()) {
                for (category in Category.entries) {
                    item(category.id) {
                        Text(
                            stringResource(categoryName(category)),
                            Modifier.padding(horizontal = Spacing.small, vertical = Spacing.small).semantics { heading() },
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    items(game.cards.filter { it.category == category }, { it.key }) { card ->
                        Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
                            CardName(card, Modifier.width(nameWidth).padding(horizontal = Spacing.small), style = MaterialTheme.typography.bodyMedium)
                            Row(Modifier.weight(1f).horizontalScroll(scroll)) {
                                for (owner in owners) {
                                    val cell = Cell(card.key, owner.id)
                                    val certain = certainly[cell]
                                    val size = Modifier.width(column).fillMaxHeight().heightIn(min = TableSizes.field)
                                    // Nobody else has a card of mine; there it counts who saw it.
                                    if (card.key in game.myCards && owner.id != SOLUTION && !owner.me) {
                                        val shown = cell in inEntries
                                        SeenField(card.name, owner.name, shown || cell in game.shownCards, hidden, size, { onSeen(cell) }.takeIf { !shown })
                                    } else if (owner.id == SOLUTION && card.key in seenByAll) {
                                        SeenField(card.name, owner.name, true, hidden, size, null, R.string.solution_seen)
                                    } else {
                                        val own = game.marks[cell]
                                        val found = derived[cell]?.takeIf { certain == null && own != Marks.YES && own != Marks.NO }
                                        if (found != null) DerivedField(card.name, owner, found, hidden, size) { onWhy(cell) }
                                        else Field(card.name, owner, certain ?: own, certain != null, hidden, size) { onMark(cell, Marks.next(own)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Head(owners: List<Owner>, nameWidth: Dp, column: Dp, scroll: ScrollState) =
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.small), verticalAlignment = Alignment.Bottom) {
        Box(Modifier.width(nameWidth))
        Row(Modifier.weight(1f).horizontalScroll(scroll), verticalAlignment = Alignment.Bottom) {
            for (owner in owners) Text(
                owner.name, Modifier.width(column).padding(horizontal = Spacing.hair),
                color = if (owner.me) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (owner.me) FontWeight.Bold else null,
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }

/** One field. What is [certain] looks sunk in and cannot be tapped; a tap on any other takes the next mark. */
@Composable
private fun Field(card: String, owner: Owner, mark: String?, certain: Boolean, hidden: Boolean, modifier: Modifier, onTap: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val (background, content) = when {
        hidden -> colors.surfaceContainerHigh to colors.onSurfaceVariant
        certain -> colors.surfaceContainerHighest to colors.onSurfaceVariant
        mark == Marks.YES -> colors.primaryContainer to colors.onPrimaryContainer
        mark == Marks.MAYBE -> colors.tertiaryContainer to colors.onTertiaryContainer
        else -> colors.surfaceContainerLow to colors.onSurface
    }
    val state = stringResource(if (hidden) R.string.field_hidden else fieldState(mark, owner.id == SOLUTION))
    FieldBox(
        stringResource(R.string.field, card, owner.name, state), background, content, mark?.let(::markIcon).takeIf { !hidden },
        stringResource(R.string.change), modifier, onTap.takeIf { !hidden && !certain },
    )
}

/** A field that the app has worked out: the sign stands in a circle, and a tap tells why. */
@Composable
private fun DerivedField(card: String, owner: Owner, has: Boolean, hidden: Boolean, modifier: Modifier, onWhy: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val (background, content) = when {
        hidden -> colors.surfaceContainerHigh to colors.onSurfaceVariant
        has -> colors.primaryContainer to colors.onPrimaryContainer
        else -> colors.surfaceContainerLow to colors.onSurface
    }
    val state = if (hidden) stringResource(R.string.field_hidden) else stringResource(R.string.field_derived, stringResource(fieldState(has, owner.id == SOLUTION)))
    FieldBox(
        stringResource(R.string.field, card, owner.name, state), background, content, derivedIcon(has).takeIf { !hidden },
        stringResource(R.string.why), modifier, onWhy.takeIf { !hidden },
    )
}

/**
 * The field of another player beside a card of mine: a cross, or an eye once the player has [seen] the card. In the column
 * of the solution the eye says that all have; [seenText] tells what it means.
 */
@Composable
private fun SeenField(
    card: String, owner: String, seen: Boolean, hidden: Boolean, modifier: Modifier, onTap: (() -> Unit)?, @StringRes seenText: Int = R.string.player_seen,
) {
    val colors = MaterialTheme.colorScheme
    val (background, content) = when {
        hidden -> colors.surfaceContainerHigh to colors.onSurfaceVariant
        seen -> colors.secondaryContainer to colors.onSecondaryContainer
        else -> colors.surfaceContainerHighest to colors.onSurfaceVariant
    }
    val state = stringResource(if (hidden) R.string.field_hidden else if (seen) seenText else R.string.player_no)
    FieldBox(
        stringResource(R.string.field, card, owner, state), background, content,
        (if (seen) R.drawable.ic_eye_outline else R.drawable.ic_close_thick).takeIf { !hidden },
        stringResource(if (seen) R.string.not_shown else R.string.shown), modifier, onTap.takeIf { !hidden },
    )
}

/** What all fields look like. Without [onTap] it cannot be tapped. */
@Composable
private fun FieldBox(
    description: String, background: Color, content: Color, @DrawableRes icon: Int?, action: String, modifier: Modifier, onTap: (() -> Unit)?,
) {
    val shape = MaterialTheme.shapes.extraSmall
    Box(
        modifier.padding(Spacing.hair).clip(shape).background(background)
            // The frame says what can be tapped; the fill alone has too little contrast for that.
            .then(
                if (onTap == null) Modifier
                else Modifier.border(Spacing.hair, MaterialTheme.colorScheme.outline, shape).clickable(onClickLabel = action, role = Role.Button, onClick = onTap),
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) SymbolIcon(icon, null, tint = content)
    }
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

@Composable
private fun HiddenNote() = Text(
    stringResource(R.string.hidden_note), Modifier.fillMaxWidth().padding(Spacing.small),
    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
)
