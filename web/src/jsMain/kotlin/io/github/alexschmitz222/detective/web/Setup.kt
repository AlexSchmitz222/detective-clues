// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.Card
import io.github.alexschmitz222.detective.core.Category
import io.github.alexschmitz222.detective.core.Deal
import io.github.alexschmitz222.detective.core.Edition
import io.github.alexschmitz222.detective.core.Editions
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.NameProblem
import io.github.alexschmitz222.detective.core.Names
import io.github.alexschmitz222.detective.core.Player
import io.github.alexschmitz222.detective.core.withCards
import kotlinx.browser.document
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLInputElement
import org.w3c.dom.events.KeyboardEvent

private const val MIN_PLAYERS = 2
private const val MAX_PLAYERS = 6
private const val MAX_ROUNDS = 5

/** What was chosen on the page before a game until it begins, or until a running one is changed. */
class SetupState(from: Game?, running: Boolean) {
    var edition = from?.edition ?: ""
    var players = from?.players ?: List(3) { Player(it + 1, "") }
    var me = from?.me ?: 1
    var mine = if (running) from?.myCards.orEmpty() else emptySet()
    var open = if (running) from?.openCards.orEmpty() else emptySet()
    var combine = from?.combine ?: false

    /** Only after a try to go on one is told what is missing. */
    var tried = false
}

private fun nameId(player: Int) = "name-$player"

/** A new game, or the names and cards of the running [game]. A new one begins like the latest round. */
fun Node.setupPage(app: App, game: Game?) {
    val rounds = Names.rounds(app.games.mapNotNull { (it as? Readable)?.game })
    val state = app.setup ?: SetupState(game ?: rounds.firstOrNull(), game != null).also { app.setup = it }
    fun change(what: SetupState.() -> Unit) { state.what(); app.draw() }
    fun known(key: String) = app.library.edition(key) ?: Editions.builtIn.first()
    val cards = game?.cards ?: known(state.edition).cards
    val problems = Names.problems(state.players.map { it.name })
    val impossible = Deal.impossible(cards, state.mine + state.open)

    fun chooseEdition(key: String) = change {
        edition = key
        // With other cards in the game, what was chosen from the old ones can be gone.
        val keys = known(key).cards.map { it.key }.toSet()
        mine = mine.intersect(keys)
        open = open.intersect(keys)
    }

    fun done() {
        if (problems.any { it != null } || state.mine.isEmpty() || impossible.isNotEmpty()) return change { tried = true }
        val named = state.players.map { it.copy(name = it.name.trim()) }
        if (game != null) {
            app.save(game.copy(players = named).withCards(state.mine, state.open))
            app.back()
            return
        }
        val at = now()
        val new = Game("g$at", at, known(state.edition).key, cards, named, state.me, state.mine, state.open, combine = state.combine)
        app.save(new)
        app.replace(Route.Play(new.id))
        if (new.combine && moreCards(new) > 0 && app.sheet == null) app.open(Sheet.MoreCards())
    }

    header(if (game == null) Texts.new_game() else Texts.names_and_cards(), app::back)
    el("div", "scroll") {
        keepScroll(app, "setup")
        if (game == null) {
            if (rounds.isNotEmpty()) group(Texts.play_again()) {
                for (round in rounds.take(MAX_ROUNDS)) chip(round.players.joinToString { it.name }, round.players == state.players && round.me == state.me, round.id) {
                    chooseEdition(known(round.edition).key)
                    change { players = round.players; me = round.me; combine = round.combine }
                }
            }
            el("details", "fold") {
                el("summary") {
                    el("span", "row-title", Texts.edition())
                    el("span", "small", editionTitle(known(state.edition)))
                }
                el("div", "chips") {
                    for (edition in app.library.allEditions) chip(editionTitle(edition), edition.key == known(state.edition).key, edition.key) { chooseEdition(edition.key) }
                }
            }
        }
        el("section", "group") {
            el("h2", text = Texts.players())
            el("p", "small", if (game == null) Texts.players_hint() else Texts.seats_hint())
            state.players.forEachIndexed { index, player -> playerField(app, state, index, player, problems[index].takeIf { state.tried }, game == null) }
            if (game == null && state.players.size < MAX_PLAYERS) button("pill", Texts.add_player(), Icons.plus) {
                change { players = players + Player(players.maxOf { it.id } + 1, "") }
            }
        }
        el("section", "group") {
            el("h2", text = Texts.my_cards())
            if (game != null && app.hidden) el("p", text = Texts.cards_hidden())
            else {
                val usual = Deal.usual(cards.size, state.open.size, state.players.size)
                el("p", "small") {
                    this["role"] = "status"
                    text = if (usual.first == usual.last) Texts.cards_chosen(state.mine.size, usual.first) else Texts.cards_chosen_range(state.mine.size, usual.first, usual.last)
                }
                cardChoice(cards, state.mine) { change { mine = it; open = open - it } }
                el("details", "fold") {
                    el("summary") {
                        el("span", "row-title", Texts.open_cards())
                        el("span", "small", Texts.open_cards_hint())
                    }
                    this["open"] = state.open.isNotEmpty()
                    cardChoice(cards.filter { it.key !in state.mine }, state.open) { change { open = it } }
                }
                for (category in impossible) problem(
                    when (category) {
                        Category.PERSON -> Texts.all_persons_taken()
                        Category.WEAPON -> Texts.all_weapons_taken()
                        Category.ROOM -> Texts.all_rooms_taken()
                    },
                )
                if (state.tried && state.mine.isEmpty()) problem(Texts.no_cards_chosen())
            }
        }
        if (game == null) switch(Texts.combine(), Texts.combine_hint(), state.combine) { change { combine = it } }
        if (state.tried && problems.any { it != null }) problem(Texts.names_missing())
    }
    el("footer", "foot") { button("pill primary", if (game == null) Texts.start_game() else Texts.save(), onTap = ::done) }
}

private fun Node.playerField(app: App, state: SetupState, index: Int, player: Player, problem: NameProblem?, free: Boolean) = el("div", "player", key = nameId(player.id)) {
    val plain = Texts.player_number(index + 1)
    if (free) el("input") {
        this["type"] = "radio"
        this["name"] = "me"
        this["aria-label"] = Texts.this_is_me(player.name.ifBlank { plain })
        this["checked"] = player.id == state.me
        on("change") { state.me = player.id; app.draw() }
    }
    el("label", "text-field") {
        el("span", "small", if (player.id == state.me) Texts.player_me(index + 1) else plain)
        el("input") {
            this["id"] = nameId(player.id)
            this["type"] = "text"
            this["value"] = player.name
            this["maxlength"] = Names.MAX_LENGTH.toString()
            this["autocapitalize"] = "words"
            this["autocomplete"] = "off"
            this["enterkeyhint"] = if (index == state.players.lastIndex) "done" else "next"
            this["aria-invalid"] = (problem != null).toString()
            on("input") { event ->
                val name = (event.target as HTMLInputElement).value
                state.players = state.players.map { if (it.id == player.id) it.copy(name = name) else it }
                app.draw()
            }
            on("keydown") { event ->
                if ((event as KeyboardEvent).key == "Enter" && !event.isComposing) {
                    val next = state.players.getOrNull(index + 1)
                    val field = document.getElementById(nameId(next?.id ?: player.id)) as? HTMLElement
                    if (next == null) field?.blur() else field?.focus()
                }
            }
        }
        if (problem != null) el("span", "problem", if (problem == NameProblem.EMPTY) Texts.name_empty() else Texts.name_twice())
    }
    tool(Icons.dots_vertical, Texts.more_for(player.name.ifBlank { plain })) { app.open(Sheet.PlayerMenu(player.id)) }
}

/** What can be done with the player: another seat, or out of the round. */
fun Node.playerMenu(app: App, id: Int) {
    val state = app.setup ?: return
    val index = state.players.indexOfFirst { it.id == id }
    val player = state.players.getOrNull(index) ?: return
    fun change(players: List<Player>) {
        state.players = players
        if (players.none { it.id == state.me }) state.me = players.first().id
        app.closeSheet()
    }
    fun swapped(other: Int) = state.players.toMutableList().also { it[index] = state.players[other]; it[other] = player }
    sheet(player.name.ifBlank { Texts.player_number(index + 1) }, app::closeSheet, "player-menu") {
        if (index > 0) button("row action", Texts.move_up(), Icons.arrow_up) { change(swapped(index - 1)) }
        if (index < state.players.lastIndex) button("row action", Texts.move_down(), Icons.arrow_down) { change(swapped(index + 1)) }
        if (app.current == null && state.players.size > MIN_PLAYERS) button("row action", Texts.remove_player(), Icons.delete_outline) { change(state.players - player) }
    }
}

/** All [cards] by kind, any number of them [chosen]. */
private fun Node.cardChoice(cards: List<Card>, chosen: Set<String>, onChange: (Set<String>) -> Unit) {
    for (category in Category.entries) group(categoryName(category)) {
        for (card in cards.filter { it.category == category }) cardChip(card, card.key in chosen) { onChange(if (card.key in chosen) chosen - card.key else chosen + card.key) }
    }
}

fun categoryName(category: Category): String = when (category) {
    Category.PERSON -> Texts.persons()
    Category.WEAPON -> Texts.weapons()
    Category.ROOM -> Texts.rooms()
}

private fun editionTitle(edition: Edition): String = edition.name ?: when (edition.key) {
    "classic-de" -> Texts.edition_classic()
    "2015-de" -> Texts.edition_2015()
    "2023-de" -> Texts.edition_2023()
    "2008-de" -> Texts.edition_2008()
    "classic-en" -> Texts.edition_classic_en()
    else -> Texts.edition_unknown()
}
