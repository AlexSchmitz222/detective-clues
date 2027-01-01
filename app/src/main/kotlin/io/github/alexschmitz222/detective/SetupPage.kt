// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.zIndex
import io.github.alexschmitz222.detective.core.Aim
import io.github.alexschmitz222.detective.core.Card
import io.github.alexschmitz222.detective.core.Category
import io.github.alexschmitz222.detective.core.Deal
import io.github.alexschmitz222.detective.core.Edition
import io.github.alexschmitz222.detective.core.Editions
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.Help
import io.github.alexschmitz222.detective.core.Library
import io.github.alexschmitz222.detective.core.NameProblem
import io.github.alexschmitz222.detective.core.Names
import io.github.alexschmitz222.detective.core.Player
import io.github.alexschmitz222.detective.core.Seats
import io.github.alexschmitz222.detective.core.Sleuth
import io.github.alexschmitz222.detective.core.withCards

private const val MIN_PLAYERS = 2
private const val MAX_PLAYERS = 6
private const val MAX_ROUNDS = 5

private val PlayersSaver = listSaver<List<Player>, Any>(
    save = { players -> players.flatMap { listOf(it.id, it.name) } },
    restore = { saved -> saved.chunked(2) { (id, name) -> Player(id as Int, name as String) } },
)

/**
 * The page before a new game, or for changing the names and cards of a running [game]. A new one starts like the first of
 * the [rounds] that were played before, with the [usual] help, and any other can be chosen. While [hidden], the cards are left out. The edition of a new game
 * can come from a [photo]; [onEdition] gets one that did not exist before, and is null if it cannot be stored.
 */
@Composable
fun SetupPage(
    rounds: List<Game>, game: Game?, library: Library, hidden: Boolean, usual: Help, onBack: () -> Unit, photo: PhotoSearch? = null, onEdition: ((Edition) -> Unit)? = null,
    onDone: (Game) -> Unit,
) {
    val from = game ?: rounds.firstOrNull()
    fun known(key: String?) = library.edition(key ?: "") ?: Editions.builtIn.first()
    var edition by rememberSaveable { mutableStateOf(known(from?.edition).key) }
    var players by rememberSaveable(stateSaver = PlayersSaver) { mutableStateOf(from?.players ?: Names.nobody()) }
    var me by rememberSaveable { mutableIntStateOf(from?.me ?: 1) }
    var mine by rememberSaveable { mutableStateOf(game?.myCards.orEmpty().toList()) }
    var open by rememberSaveable { mutableStateOf(game?.openCards.orEmpty().toList()) }
    var help by rememberSaveable { mutableStateOf(usual) }
    var tried by rememberSaveable { mutableStateOf(false) }
    var photographing by rememberSaveable { mutableStateOf(false) }

    val cards = game?.cards ?: known(edition).cards
    val problems = Names.problems(players.map { it.name })
    val impossible = Deal.impossible(cards, (mine + open).toSet())
    val sound = problems.all { it == null } && mine.isNotEmpty() && impossible.isEmpty()

    fun done() {
        tried = true
        if (!sound) return
        val named = players.map { it.copy(name = it.name.trim()) }
        if (game != null) onDone(game.copy(players = named).withCards(mine.toSet(), open.toSet()))
        else {
            val now = System.currentTimeMillis()
            onDone(Game("g$now", now, known(edition).key, cards, named, me, mine.toSet(), open.toSet(), help = help))
        }
    }
    /** With other cards in the game, what was chosen from the old ones can be gone. */
    fun choose(chosen: Edition) {
        edition = chosen.key
        val keys = chosen.cards.map { it.key }.toSet()
        mine = mine.filter { it in keys }
        open = open.filter { it in keys }
    }

    SubPage(stringResource(if (game == null) R.string.new_game else R.string.names_and_cards), onBack, Modifier.pageWidth()) {
        if (game == null) {
            if (rounds.isNotEmpty()) Rounds(rounds.take(MAX_ROUNDS), players, me, { players = Names.nobody(); me = players.first().id }) { round ->
                choose(known(round.edition))
                players = round.players
                me = round.me
                help = round.help
            }
            EditionChoice(library.allEditions, known(edition), rounds.isEmpty(), ::choose) { photographing = true }
        }
        Heading(stringResource(R.string.players))
        Hint(stringResource(if (game == null) R.string.players_hint else R.string.seats_hint))
        PlayerFields(players, me, problems.takeIf { tried }, game == null, { players = it }) { me = it }
        if (game == null && players.size < MAX_PLAYERS) PillButton(
            stringResource(R.string.add_player), { players = players + Player(players.maxOf { it.id } + 1, "") }, icon = R.drawable.ic_plus,
        )
        Heading(stringResource(R.string.my_cards))
        if (hidden) Hint(stringResource(R.string.cards_hidden))
        else {
            Hint(cardCount(mine.size, Deal.usual(cards.size, open.size, players.size)))
            CardChoice(cards, mine) { mine = it; open = open - it.toSet() }
            OpenCards(cards.filter { it.key !in mine }, open) { open = it }
            for (category in impossible) Problem(stringResource(allTaken(category)))
            if (tried && mine.isEmpty()) Problem(stringResource(R.string.no_cards_chosen))
        }
        if (game == null) {
            Heading(stringResource(R.string.help_level))
            HelpChoice(help) { help = it }
        }
        if (tried && problems.any { it != null }) Problem(stringResource(R.string.names_missing))
        PillButton(stringResource(if (game == null) R.string.start_game else R.string.save), ::done, kind = PillKind.Primary)
    }
    if (photographing && photo != null) PhotoSheet(photo, library.allEditions, { photographing = false }, ::choose, onEdition?.let { { new -> choose(new); it(new) } })
}

@Composable
fun Heading(text: String) = Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)

@Composable
private fun Hint(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** Read out as soon as it appears. */
@Composable
fun Problem(text: String) = Text(
    text, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
)

@Composable
private fun cardCount(chosen: Int, usual: IntRange): String =
    if (usual.first == usual.last) stringResource(R.string.cards_chosen, chosen, usual.first)
    else stringResource(R.string.cards_chosen_range, chosen, usual.first, usual.last)

private fun allTaken(category: Category): Int = when (category) {
    Category.PERSON -> R.string.all_persons_taken
    Category.WEAPON -> R.string.all_weapons_taken
    Category.ROOM -> R.string.all_rooms_taken
}

fun categoryName(category: Category): Int = when (category) {
    Category.PERSON -> R.string.persons
    Category.WEAPON -> R.string.weapons
    Category.ROOM -> R.string.rooms
}

/** The [rounds] by their names, and a new one without names; the one that is entered now has a tick. */
@Composable
private fun Rounds(rounds: List<Game>, players: List<Player>, me: Int, onNew: () -> Unit, onChoose: (Game) -> Unit) = Column {
    Heading(stringResource(R.string.play_again))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
        PickChip(stringResource(R.string.new_players), players.all { it.name.isBlank() }, onNew)
        for (round in rounds) PickChip(round.players.joinToString { it.name }, round.players == players && round.me == me) { onChoose(round) }
    }
}

/** One edition is chosen; the others are out of the way until they are wanted. The [first] time a photo can tell which one it is without looking for that. */
@Composable
private fun EditionChoice(editions: List<Edition>, selected: Edition, first: Boolean, onSelect: (Edition) -> Unit, onPhoto: () -> Unit) =
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
        var shown by rememberSaveable { mutableStateOf(false) }
        FoldRow(stringResource(R.string.edition), shown, { shown = it }, editionTitle(selected))
        if (shown) Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
            for (edition in editions) ChoiceRow(editionTitle(edition), edition.key == selected.key, { onSelect(edition); shown = false })
        }
        if (shown || first) PillButton(stringResource(R.string.photo_title), onPhoto, icon = R.drawable.ic_camera_outline)
    }

/** A small surprise beside the name of a famous colleague. */
private val Sleuth.symbol: Int
    get() = when (this) {
        Sleuth.HOLMES -> R.drawable.ic_smoking_pipe
        Sleuth.POIROT -> R.drawable.ic_mustache
        Sleuth.MARPLE -> R.drawable.ic_tea
        Sleuth.HAT -> R.drawable.ic_hat_fedora
    }

/** One line per player in the order of the seats, which the handle changes. [free]: players can come and go, and I can say who I am. */
@Composable
private fun PlayerFields(
    players: List<Player>, me: Int, problems: List<NameProblem?>?, free: Boolean, onChange: (List<Player>) -> Unit, onMe: (Int) -> Unit,
) {
    val gap = with(LocalDensity.current) { Spacing.small.toPx() }
    val heights = remember { mutableStateMapOf<Int, Int>() }
    /** The player whose row is being dragged, and how far. */
    var dragged by remember { mutableStateOf<Int?>(null) }
    var moved by remember { mutableFloatStateOf(0f) }
    val rows = players.map { (heights[it.id] ?: 0) + gap.toDouble() }
    val from = players.indexOfFirst { it.id == dragged }
    val to = if (from < 0) from else Seats.landing(rows, from, moved.toDouble())
    val drop by rememberUpdatedState { if (from >= 0 && to != from) onChange(Seats.moved(players, from, to)) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        players.forEachIndexed { index, player -> key(player.id) {
            val way by animateFloatAsState(if (from < 0) 0f else Seats.way(rows, index, from, to).toFloat(), label = "way")
            val lifted = index == from
            // Dropped, every row stands in its new place at once; an animation on top would throw it back first.
            val shift = if (lifted) moved else if (from < 0) 0f else way
            Row(
                Modifier.fillMaxWidth().onSizeChanged { heights[player.id] = it.height }.zIndex(if (lifted) 1f else 0f).graphicsLayer { translationY = shift }
                    .background(if (lifted) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent, MaterialTheme.shapes.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayerField(index, player, player.id == me, problems?.get(index), free, index == players.lastIndex, { onMe(player.id) }, { name ->
                    onChange(players.map { if (it.id == player.id) it.copy(name = name) else it })
                }, {
                    val left = players - player
                    if (player.id == me) onMe(left.first().id)
                    onChange(left)
                }.takeIf { free && players.size > MIN_PLAYERS }) {
                    SeatHandle(it, index, players.size, { to -> onChange(Seats.moved(players, index, to)) }, Modifier.pointerInput(player.id) {
                        detectVerticalDragGestures(
                            onDragStart = { dragged = player.id; moved = 0f }, onDragEnd = { drop(); dragged = null }, onDragCancel = { dragged = null },
                        ) { change, by -> change.consume(); moved += by }
                    })
                }
            }
        } }
    }
}

/** The line of one player, which begins with the [handle]; it gets the name to speak of. */
@Composable
private fun RowScope.PlayerField(
    index: Int, player: Player, mine: Boolean, problem: NameProblem?, free: Boolean, last: Boolean, onMe: () -> Unit, onName: (String) -> Unit,
    onRemove: (() -> Unit)?, handle: @Composable (String) -> Unit,
) {
    val focus = LocalFocusManager.current
    val plain = stringResource(R.string.player_number, index + 1)
    val name = player.name.ifBlank { plain }
    handle(name)
    if (free) {
        val description = stringResource(R.string.this_is_me, name)
        RadioButton(mine, onMe, Modifier.semantics { contentDescription = description })
    }
    OutlinedTextField(
        player.name, { onName(it.take(Names.MAX_LENGTH)) }, Modifier.weight(1f),
        label = { Text(if (mine) stringResource(R.string.player_me, index + 1) else plain) },
        isError = problem != null,
        supportingText = problem?.let { { Text(stringResource(if (it == NameProblem.EMPTY) R.string.name_empty else R.string.name_twice)) } },
        trailingIcon = Names.sleuth(player.name)?.let { { SymbolIcon(it.symbol, stringResource(R.string.sleuth)) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = if (last) ImeAction.Done else ImeAction.Next),
        // Down, not next: beside the field stand other controls.
        keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
    )
    if (onRemove != null) IconButton(onRemove) { SymbolIcon(R.drawable.ic_close, stringResource(R.string.remove_named, name)) }
}

/** Drags the row of [name] to another seat. Whoever cannot drag, as with TalkBack, moves it with an action by one seat. */
@Composable
private fun SeatHandle(name: String, index: Int, count: Int, onMove: (Int) -> Unit, drag: Modifier) {
    val description = stringResource(R.string.seat_of, name)
    val up = stringResource(R.string.move_up)
    val down = stringResource(R.string.move_down)
    Box(
        drag.minimumInteractiveComponentSize().semantics {
            contentDescription = description
            customActions = listOfNotNull(
                CustomAccessibilityAction(up) { onMove(index - 1); true }.takeIf { index > 0 },
                CustomAccessibilityAction(down) { onMove(index + 1); true }.takeIf { index < count - 1 },
            )
        },
        contentAlignment = Alignment.Center,
    ) { SymbolIcon(R.drawable.ic_drag, null) }
}

/** All [cards] by kind, any number of them [chosen]. [target]: what the finger of the guide points at. */
@Composable
fun CardChoice(cards: List<Card>, chosen: List<String>, target: Target? = null, onChange: (List<String>) -> Unit) {
    for (category in Category.entries) Column(Modifier.fillMaxWidth()) {
        Text(stringResource(categoryName(category)), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
            for (card in cards.filter { it.category == category }) CardChip(card, card.key in chosen, modifier = Modifier.aimedAt(target, Aim.Choice(card.key))) {
                onChange(if (card.key in chosen) chosen - card.key else chosen + card.key)
            }
        }
    }
}

@Composable
fun PickChip(text: String, selected: Boolean, onClick: () -> Unit) = PickChip(selected, onClick) { Text(text) }

@Composable
fun CardChip(card: Card, selected: Boolean, symbol: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) =
    PickChip(selected, onClick, modifier, if (symbol && (card.symbol != null || Editions.tint(card) != null)) { { CardSign(card) } } else null) { Text(card.name) }

/** A chip that shows with a tick, not only with its colour, that it is [selected]. */
@Composable
private fun PickChip(
    selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, symbol: @Composable (() -> Unit)? = null, label: @Composable () -> Unit,
) = FilterChip(
    selected, onClick, label, modifier,
    // The tick takes the place of the symbol, so the chips stay where they are.
    leadingIcon = if (selected) { { SymbolIcon(R.drawable.ic_check_bold, null, size = SmallIcon) } } else symbol,
)

@Composable
private fun OpenCards(cards: List<Card>, chosen: List<String>, onChange: (List<String>) -> Unit) {
    var shown by rememberSaveable { mutableStateOf(chosen.isNotEmpty()) }
    FoldRow(stringResource(R.string.open_cards), shown, { shown = it }, stringResource(R.string.open_cards_hint))
    if (shown) Column(Modifier.padding(horizontal = Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
        CardChoice(cards, chosen, onChange = onChange)
    }
}
