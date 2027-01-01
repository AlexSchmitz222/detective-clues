// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.Aim
import io.github.alexschmitz222.detective.core.Card
import io.github.alexschmitz222.detective.core.Category
import io.github.alexschmitz222.detective.core.Deal
import io.github.alexschmitz222.detective.core.Edition
import io.github.alexschmitz222.detective.core.Editions
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.Help
import io.github.alexschmitz222.detective.core.NameProblem
import io.github.alexschmitz222.detective.core.Names
import io.github.alexschmitz222.detective.core.Player
import io.github.alexschmitz222.detective.core.Seats
import io.github.alexschmitz222.detective.core.Sleuth
import io.github.alexschmitz222.detective.core.withCards
import kotlinx.browser.document
import org.w3c.dom.HTMLElement
import org.w3c.dom.asList
import org.w3c.dom.events.KeyboardEvent
import org.w3c.dom.events.MouseEvent

private const val MIN_PLAYERS = 2
private const val MAX_PLAYERS = 6
private const val MAX_ROUNDS = 5

/** What was chosen on the page before a game until it begins, or until a running one is changed. */
class SetupState(from: Game?, running: Boolean, usual: Help) {
    var edition = from?.edition ?: ""
    var players = from?.players ?: Names.nobody()
    var me = from?.me ?: 1
    var mine = if (running) from?.myCards.orEmpty() else emptySet()
    var open = if (running) from?.openCards.orEmpty() else emptySet()
    var help = usual

    /** Only after a try to go on one is told what is missing. */
    var tried = false

    /** The row that is on its way to another seat. */
    var drag: Drag? = null

    fun choose(chosen: Edition) {
        edition = chosen.key
        // With other cards in the game, what was chosen from the old ones can be gone.
        val keys = chosen.cards.map { it.key }.toSet()
        mine = mine.intersect(keys)
        open = open.intersect(keys)
    }
}

/** [heights]: of all rows with the gap below them, when it began. */
class Drag(val player: Int, val heights: List<Double>, val startY: Double) {
    var moved = 0.0
}

private fun nameId(player: Int) = "name-$player"

/** A new game, or the names and cards of the running [game]. A new one begins like the latest round. */
fun Node.setupPage(app: App, game: Game?) {
    val rounds = Names.rounds(app.games.mapNotNull { (it as? Readable)?.game })
    val state = app.setup ?: SetupState(game ?: rounds.firstOrNull(), game != null, app.usualHelp).also { app.setup = it }
    fun change(what: SetupState.() -> Unit) { state.what(); app.draw() }
    fun known(key: String) = app.library.edition(key) ?: Editions.builtIn.first()
    val cards = game?.cards ?: known(state.edition).cards
    val problems = Names.problems(state.players.map { it.name })
    val impossible = Deal.impossible(cards, state.mine + state.open)

    fun Node.photoButton() = button("pill", Texts.photo_title(), Icons.camera_outline) { app.open(Sheet.Photo) }

    fun done() {
        if (problems.any { it != null } || state.mine.isEmpty() || impossible.isNotEmpty()) return change { tried = true }
        val named = state.players.map { it.copy(name = it.name.trim()) }
        if (game != null) {
            app.save(game.copy(players = named).withCards(state.mine, state.open))
            app.back()
            return
        }
        // What was covered belongs to an earlier game, and the cards of this one were just chosen in the open.
        app.settings.hide(false)
        val at = now()
        val new = Game("g$at", at, known(state.edition).key, cards, named, state.me, state.mine, state.open, help = state.help)
        app.settings.help = new.help
        app.save(new)
        app.replace(Route.Play(new.id))
        if (new.help.deduces && moreCards(new) > 0 && app.sheet == null) app.open(Sheet.MoreCards())
    }

    header(if (game == null) Texts.new_game() else Texts.names_and_cards(), app::back)
    el("div", "scroll") {
        keepScroll(app, "setup")
        if (game == null) {
            if (rounds.isNotEmpty()) group(Texts.play_again()) {
                chip(Texts.new_players(), state.players.all { it.name.isBlank() }, "new") { change { players = Names.nobody(); me = players.first().id } }
                for (round in rounds.take(MAX_ROUNDS)) chip(round.players.joinToString { it.name }, round.players == state.players && round.me == state.me, round.id) {
                    change { choose(known(round.edition)); players = round.players; me = round.me; help = round.help }
                }
            }
            el("details", "fold") {
                el("summary") {
                    el("span", "row-title", Texts.edition())
                    el("span", "small", editionTitle(known(state.edition)))
                }
                el("div", "chips") {
                    for (edition in app.library.allEditions) chip(editionTitle(edition), edition.key == known(state.edition).key, edition.key) { change { choose(edition) } }
                }
                if (rounds.isNotEmpty()) photoButton()
            }
            // The first time it can tell which edition it is without being looked for.
            if (rounds.isEmpty()) photoButton()
        }
        el("section", "group") {
            el("h2", text = Texts.players())
            el("p", "small", if (game == null) Texts.players_hint() else Texts.seats_hint())
            el("div", if (state.drag == null) "players" else "players dragging") {
                state.players.forEachIndexed { index, player -> playerField(app, state, index, player, problems[index].takeIf { state.tried }, game == null) }
            }
            if (game == null && state.players.size < MAX_PLAYERS) button("pill", Texts.add_player(), Icons.plus) {
                change { players = players + Player(players.maxOf { it.id } + 1, "") }
            }
        }
        el("section", "group") {
            el("h2", text = Texts.my_cards())
            if (app.covered) el("p", text = Texts.cards_hidden())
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
        if (game == null) section(Texts.help_level()) { helpChoice(state.help) { change { help = it } } }
        if (state.tried && problems.any { it != null }) problem(Texts.names_missing())
    }
    el("footer", "foot") { button("pill primary", if (game == null) Texts.start_game() else Texts.save(), onTap = ::done) }
}

private fun Node.playerField(app: App, state: SetupState, index: Int, player: Player, problem: NameProblem?, free: Boolean) {
    val drag = state.drag
    val from = state.players.indexOfFirst { it.id == drag?.player }
    val plain = Texts.player_number(index + 1)
    val name = player.name.ifBlank { plain }
    el("div", if (index == from) "player lifted" else "player", key = nameId(player.id)) {
        if (drag != null) shift = if (index == from) drag.moved else Seats.way(drag.heights, index, from, Seats.landing(drag.heights, from, drag.moved))
        seatHandle(app, state, index, player, name)
        if (free) el("input") {
            this["type"] = "radio"
            this["name"] = "me"
            this["aria-label"] = Texts.this_is_me(name)
            this["checked"] = player.id == state.me
            on("change") { state.me = player.id; app.draw() }
        }
        textField(
            if (player.id == state.me) Texts.player_me(index + 1) else plain, player.name, Names.MAX_LENGTH, nameId(player.id), problem != null,
            build = {
                this["autocapitalize"] = "words"
                this["enterkeyhint"] = if (index == state.players.lastIndex) "done" else "next"
                on("keydown") { event ->
                    if ((event as KeyboardEvent).key == "Enter" && !event.isComposing) {
                        val next = state.players.getOrNull(index + 1)
                        val field = document.getElementById(nameId(next?.id ?: player.id)) as? HTMLElement
                        if (next == null) field?.blur() else field?.focus()
                    }
                }
            },
            below = {
                if (problem != null) el("span", "problem", if (problem == NameProblem.EMPTY) Texts.name_empty() else Texts.name_twice())
                Names.sleuth(player.name)?.let { el("span", "sleuth") { icon(sleuthIcon(it)); el("span", "unseen", Texts.sleuth()) } }
            },
        ) { typed -> state.players = state.players.map { if (it.id == player.id) it.copy(name = typed) else it }; app.draw() }
        if (free && state.players.size > MIN_PLAYERS) tool(Icons.close, Texts.remove_named(name)) {
            state.players -= player
            if (player.id == state.me) state.me = state.players.first().id
            app.draw()
        }
    }
}

/** A small surprise beside the name of a famous colleague. */
private fun sleuthIcon(sleuth: Sleuth): String = when (sleuth) {
    Sleuth.HOLMES -> Icons.smoking_pipe
    Sleuth.POIROT -> Icons.mustache
    Sleuth.MARPLE -> Icons.tea
    Sleuth.HAT -> Icons.hat_fedora
}

/** Drags a row to another seat. For the keyboard and for screen readers it is a slider, which the arrow keys move by one seat. */
private fun Node.seatHandle(app: App, state: SetupState, index: Int, player: Player, name: String) = el("span", "tool handle") {
    val id = "seat-${player.id}"
    this["id"] = id
    this["role"] = "slider"
    this["tabindex"] = "0"
    this["aria-orientation"] = "vertical"
    this["aria-label"] = Texts.seat_of(name)
    this["aria-valuemin"] = "1"
    this["aria-valuemax"] = state.players.size.toString()
    this["aria-valuenow"] = (index + 1).toString()
    this["aria-valuetext"] = Texts.player_number(index + 1)
    icon(Icons.drag)
    fun move(to: Int) {
        if (to != index && to in state.players.indices) state.players = Seats.moved(state.players, index, to)
        app.draw()
    }
    on("keydown") { event ->
        val step = when ((event as KeyboardEvent).key) { "ArrowUp" -> -1; "ArrowDown" -> 1; else -> return@on }
        event.preventDefault()
        move(index + step)
        // A row that is moved on the page loses the focus.
        (document.getElementById(id) as? HTMLElement)?.focus()
    }
    on("pointerdown") { event ->
        val handle = event.currentTarget as HTMLElement
        val rows = handle.closest(".players")?.children?.asList().orEmpty().map { it.getBoundingClientRect() }
        // Without a neighbour there is no other seat; the gap is the same between all rows.
        if (rows.size < 2) return@on
        val gap = rows[1].top - rows[0].bottom
        handle.asDynamic().setPointerCapture(event.pointer)
        state.drag = Drag(player.id, rows.map { it.height + gap }, (event as MouseEvent).clientY.toDouble())
        app.draw()
    }
    on("pointermove") { event -> state.drag?.let { it.moved = (event as MouseEvent).clientY - it.startY; app.draw() } }
    on("pointerup") {
        state.drag?.let { drag ->
            state.drag = null
            move(Seats.landing(drag.heights, index, drag.moved))
        }
    }
    on("pointercancel") { state.drag = null; app.draw() }
}

/** All [cards] by kind, any number of them [chosen]. [aim]: what the finger of the guide points at. */
fun Node.cardChoice(cards: List<Card>, chosen: Set<String>, aim: Aim? = null, onChange: (Set<String>) -> Unit) {
    for (category in Category.entries) group(categoryName(category)) {
        for (card in cards.filter { it.category == category }) cardChip(card, card.key in chosen, aim == Aim.Choice(card.key)) { onChange(if (card.key in chosen) chosen - card.key else chosen + card.key) }
    }
}

fun categoryName(category: Category): String = when (category) {
    Category.PERSON -> Texts.persons()
    Category.WEAPON -> Texts.weapons()
    Category.ROOM -> Texts.rooms()
}
