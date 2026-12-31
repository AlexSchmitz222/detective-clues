// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import io.github.alexschmitz222.detective.core.Card
import io.github.alexschmitz222.detective.core.Category
import io.github.alexschmitz222.detective.core.Deal
import io.github.alexschmitz222.detective.core.Edition
import io.github.alexschmitz222.detective.core.Editions
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.Library
import io.github.alexschmitz222.detective.core.NameProblem
import io.github.alexschmitz222.detective.core.Names
import io.github.alexschmitz222.detective.core.Player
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
 * the [rounds] that were played before, and any other can be chosen. While [hidden], the cards are left out.
 */
@Composable
fun SetupPage(rounds: List<Game>, game: Game?, library: Library, hidden: Boolean, onBack: () -> Unit, onDone: (Game) -> Unit) {
    val from = game ?: rounds.firstOrNull()
    fun known(key: String?) = library.edition(key ?: "") ?: Editions.builtIn.first()
    var edition by rememberSaveable { mutableStateOf(known(from?.edition).key) }
    var players by rememberSaveable(stateSaver = PlayersSaver) { mutableStateOf(from?.players ?: List(3) { Player(it + 1, "") }) }
    var me by rememberSaveable { mutableIntStateOf(from?.me ?: 1) }
    var mine by rememberSaveable { mutableStateOf(game?.myCards.orEmpty().toList()) }
    var open by rememberSaveable { mutableStateOf(game?.openCards.orEmpty().toList()) }
    var combine by rememberSaveable { mutableStateOf(from?.combine ?: false) }
    var tried by rememberSaveable { mutableStateOf(false) }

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
            onDone(Game("g$now", now, known(edition).key, cards, named, me, mine.toSet(), open.toSet(), combine = combine))
        }
    }
    /** With other cards in the game, what was chosen from the old ones can be gone. */
    fun chooseEdition(key: String) {
        edition = key
        val keys = known(key).cards.map { it.key }.toSet()
        mine = mine.filter { it in keys }
        open = open.filter { it in keys }
    }

    SubPage(stringResource(if (game == null) R.string.new_game else R.string.names_and_cards), onBack, Modifier.pageWidth()) {
        if (game == null) {
            if (rounds.isNotEmpty()) Rounds(rounds.take(MAX_ROUNDS), players, me) { round ->
                chooseEdition(known(round.edition).key)
                players = round.players
                me = round.me
                combine = round.combine
            }
            EditionChoice(library.allEditions, known(edition), ::chooseEdition)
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
        if (game == null) SettingToggle(R.drawable.ic_lightbulb_on_outline, R.string.combine, combine, { combine = it }, R.string.combine_hint)
        if (tried && problems.any { it != null }) Problem(stringResource(R.string.names_missing))
        PillButton(stringResource(if (game == null) R.string.start_game else R.string.save), ::done, kind = PillKind.Primary)
    }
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

/** The [rounds] by their names; the one that is entered now has a tick. */
@Composable
private fun Rounds(rounds: List<Game>, players: List<Player>, me: Int, onChoose: (Game) -> Unit) = Column {
    Heading(stringResource(R.string.play_again))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
        for (round in rounds) PickChip(round.players.joinToString { it.name }, round.players == players && round.me == me) { onChoose(round) }
    }
}

/** One edition is chosen; the others are out of the way until they are wanted. */
@Composable
private fun EditionChoice(editions: List<Edition>, selected: Edition, onSelect: (String) -> Unit) =
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
        var shown by rememberSaveable { mutableStateOf(false) }
        FoldRow(stringResource(R.string.edition), shown, { shown = it }, editionTitle(selected))
        if (shown) for (edition in editions) ChoiceRow(editionTitle(edition), edition.key == selected.key, { onSelect(edition.key); shown = false })
    }

/** A small surprise beside the name of a famous colleague. */
private val Sleuth.symbol: Int
    get() = when (this) {
        Sleuth.HOLMES -> R.drawable.ic_smoking_pipe
        Sleuth.POIROT -> R.drawable.ic_mustache
        Sleuth.MARPLE -> R.drawable.ic_tea
        Sleuth.HAT -> R.drawable.ic_hat_fedora
    }

/** One line per player in the order of the seats. [free]: players can come and go, and I can say who I am. */
@Composable
private fun PlayerFields(
    players: List<Player>, me: Int, problems: List<NameProblem?>?, free: Boolean, onChange: (List<Player>) -> Unit, onMe: (Int) -> Unit,
) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
    val focus = LocalFocusManager.current
    players.forEachIndexed { index, player ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val plain = stringResource(R.string.player_number, index + 1)
            val label = if (player.id == me) stringResource(R.string.player_me, index + 1) else plain
            if (free) {
                val description = stringResource(R.string.this_is_me, player.name.ifBlank { plain })
                RadioButton(player.id == me, { onMe(player.id) }, Modifier.semantics { contentDescription = description })
            }
            val problem = problems?.get(index)
            OutlinedTextField(
                player.name,
                { name -> onChange(players.map { if (it.id == player.id) it.copy(name = name.take(Names.MAX_LENGTH)) else it }) },
                Modifier.weight(1f),
                label = { Text(label) },
                isError = problem != null,
                supportingText = problem?.let {
                    { Text(stringResource(if (it == NameProblem.EMPTY) R.string.name_empty else R.string.name_twice)) }
                },
                trailingIcon = Names.sleuth(player.name)?.let { { SymbolIcon(it.symbol, stringResource(R.string.sleuth)) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words, imeAction = if (index == players.lastIndex) ImeAction.Done else ImeAction.Next,
                ),
                // Down, not next: beside the field stands a menu.
                keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
            )
            PlayerMenu(
                stringResource(R.string.more_for, player.name.ifBlank { plain }),
                onUp = { onChange(players.swapped(index, index - 1)) }.takeIf { index > 0 },
                onDown = { onChange(players.swapped(index, index + 1)) }.takeIf { index < players.lastIndex },
                onRemove = {
                    val left = players - player
                    if (player.id == me) onMe(left.first().id)
                    onChange(left)
                }.takeIf { free && players.size > MIN_PLAYERS },
            )
        }
    }
}

private fun <T> List<T>.swapped(a: Int, b: Int): List<T> = toMutableList().also { it[a] = this[b]; it[b] = this[a] }

@Composable
private fun PlayerMenu(description: String, onUp: (() -> Unit)?, onDown: (() -> Unit)?, onRemove: (() -> Unit)?) = Box {
    var shown by remember { mutableStateOf(false) }
    IconButton({ shown = true }) { SymbolIcon(R.drawable.ic_dots_vertical, description) }
    DropdownMenu(shown, { shown = false }) {
        for ((text, icon, action) in listOf(
            Triple(R.string.move_up, R.drawable.ic_arrow_up, onUp),
            Triple(R.string.move_down, R.drawable.ic_arrow_down, onDown),
            Triple(R.string.remove_player, R.drawable.ic_delete_outline, onRemove),
        )) if (action != null) DropdownMenuItem(
            { Text(stringResource(text)) }, { shown = false; action() }, leadingIcon = { SymbolIcon(icon, null) },
        )
    }
}

/** All [cards] by kind, any number of them [chosen]. */
@Composable
private fun CardChoice(cards: List<Card>, chosen: List<String>, onChange: (List<String>) -> Unit) {
    for (category in Category.entries) Column(Modifier.fillMaxWidth()) {
        Text(stringResource(categoryName(category)), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
            for (card in cards.filter { it.category == category }) CardChip(card, card.key in chosen) {
                onChange(if (card.key in chosen) chosen - card.key else chosen + card.key)
            }
        }
    }
}

@Composable
fun PickChip(text: String, selected: Boolean, onClick: () -> Unit) = PickChip(selected, onClick) { Text(text) }

@Composable
fun CardChip(card: Card, selected: Boolean, symbol: Boolean = true, onClick: () -> Unit) =
    PickChip(selected, onClick, if (symbol && (card.symbol != null || Editions.tint(card) != null)) { { CardSign(card) } } else null) { Text(card.name) }

/** A chip that shows with a tick, not only with its colour, that it is [selected]. */
@Composable
private fun PickChip(selected: Boolean, onClick: () -> Unit, symbol: @Composable (() -> Unit)? = null, label: @Composable () -> Unit) = FilterChip(
    selected, onClick, label,
    // The tick takes the place of the symbol, so the chips stay where they are.
    leadingIcon = if (selected) { { SymbolIcon(R.drawable.ic_check_bold, null, size = SmallIcon) } } else symbol,
)

@Composable
private fun OpenCards(cards: List<Card>, chosen: List<String>, onChange: (List<String>) -> Unit) {
    var shown by rememberSaveable { mutableStateOf(chosen.isNotEmpty()) }
    FoldRow(stringResource(R.string.open_cards), shown, { shown = it }, stringResource(R.string.open_cards_hint))
    if (shown) Column(Modifier.padding(horizontal = Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
        CardChoice(cards, chosen, onChange)
    }
}
