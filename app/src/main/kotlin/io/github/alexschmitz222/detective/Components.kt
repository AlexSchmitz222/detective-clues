// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.alexschmitz222.detective.core.Card
import io.github.alexschmitz222.detective.core.Editions
import io.github.alexschmitz222.detective.core.Tint

/** A Material Design Icon from `res/drawable`. */
@Composable
fun SymbolIcon(
    @DrawableRes id: Int,
    description: String?,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = LocalContentColor.current,
) = Icon(painterResource(id), description, modifier.size(size), tint)

/** As wide as there is room, but at most [PageWidth], and then in the middle. */
fun Modifier.pageWidth(): Modifier = fillMaxWidth().wrapContentWidth().widthIn(max = PageWidth).fillMaxWidth()

/** A scrolling page: its title, a back button if [onBack] is set, [actions] (each a [ToolButton]) and its blocks. */
@Composable
fun SubPage(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.statusBarsPadding().padding(horizontal = Spacing.medium)) {
        PageHeader(title, onBack, actions)
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = Spacing.medium),
            verticalArrangement = Arrangement.spacedBy(Spacing.medium), content = content,
        )
    }
}

/** [SubPage] for many rows: only those in sight are composed. */
@Composable
fun ListPage(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    Column(modifier.statusBarsPadding().padding(horizontal = Spacing.medium)) {
        PageHeader(title, onBack, actions)
        LazyColumn(
            Modifier.fillMaxWidth(), state, contentPadding = PaddingValues(bottom = Spacing.medium),
            verticalArrangement = Arrangement.spacedBy(Spacing.small), content = content,
        )
    }
}

/** The first line of a page. [SubPage] and [ListPage] bring it along. */
@Composable
fun PageHeader(title: String, onBack: (() -> Unit)?, actions: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = Spacing.small),
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) ToolButton(R.drawable.ic_arrow_left, stringResource(R.string.back), onBack)
        Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
        actions()
    }
}

@Composable
fun EmptyState(@DrawableRes icon: Int, text: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(Spacing.large),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        SymbolIcon(icon, null, size = 48.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/** List rows take the colour of what they lie on, so the same row looks right on a page and in a card. */
@Composable
fun rowColors() = ListItemDefaults.colors(containerColor = Color.Transparent)

/** A row that cannot be used right now: grey, yet still to be read, since it tells why. */
@Composable
fun greyRowColors() = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = GREY).let {
    ListItemDefaults.colors(containerColor = Color.Transparent, headlineColor = it, supportingColor = it, leadingIconColor = it)
}

/**
 * The one look of a tappable list row (settings, links, switches): a filled, rounded surface, so that a row is recognised as
 * a button. [action] is the clickable or toggleable of the row; [content] has to put it on its outermost element. Around a
 * [ListItem], which keeps its texts to itself, TalkBack would find a button without a name and beside it the texts.
 */
@Composable
fun FilledRow(action: Modifier, content: @Composable (Modifier) -> Unit) {
    Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainer)) { content(action) }
}

/** The colour of a person, only beside the name: nothing depends on seeing it. */
@Composable
fun PersonDot(tint: Tint) = Box(
    Modifier.size(TintDot).clip(CircleShape).background(tint.color()).border(Spacing.hair, MaterialTheme.colorScheme.outline, CircleShape),
)

/** The [name] of a card, or of several of which [card] is the first, behind its symbol, or behind its colour if it is a person. */
@Composable
fun CardName(card: Card, modifier: Modifier = Modifier, name: String = card.name, style: TextStyle = LocalTextStyle.current) =
    Row(modifier, Arrangement.spacedBy(Spacing.tiny), Alignment.CenterVertically) {
        CardSign(card)
        Text(name, style = style)
    }

/** What stands before the name of a card, if it has anything. All are equally wide, so that the names stand in one line. */
@Composable
fun CardSign(card: Card) {
    val tint = Editions.tint(card)
    val symbol = card.symbol
    if (symbol != null || tint != null) Box(Modifier.widthIn(min = SmallIcon), Alignment.Center) {
        if (symbol != null) CardSymbol(symbol) else if (tint != null) PersonDot(tint)
    }
}

/** What came of something the user asked for, read out as soon as it is there. */
@Composable
fun Outcome(good: Boolean, text: String) =
    Row(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(Spacing.small), Alignment.CenterVertically) {
        SymbolIcon(if (good) R.drawable.ic_check_circle_outline else R.drawable.ic_alert_outline, null)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
