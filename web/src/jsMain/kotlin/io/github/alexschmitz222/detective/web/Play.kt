// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.Accusation
import io.github.alexschmitz222.detective.core.Aim
import io.github.alexschmitz222.detective.core.Category
import io.github.alexschmitz222.detective.core.Cell
import io.github.alexschmitz222.detective.core.Deal
import io.github.alexschmitz222.detective.core.Deduction
import io.github.alexschmitz222.detective.core.Entry
import io.github.alexschmitz222.detective.core.EntryDraft
import io.github.alexschmitz222.detective.core.Field
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.Help
import io.github.alexschmitz222.detective.core.Marks
import io.github.alexschmitz222.detective.core.NoteSheet
import io.github.alexschmitz222.detective.core.OneOf
import io.github.alexschmitz222.detective.core.OneOfDraft
import io.github.alexschmitz222.detective.core.Origin
import io.github.alexschmitz222.detective.core.OwnMark
import io.github.alexschmitz222.detective.core.SOLUTION
import io.github.alexschmitz222.detective.core.Suspicion
import io.github.alexschmitz222.detective.core.answering
import io.github.alexschmitz222.detective.core.card
import io.github.alexschmitz222.detective.core.mark
import io.github.alexschmitz222.detective.core.nextAsker
import io.github.alexschmitz222.detective.core.numbers
import io.github.alexschmitz222.detective.core.passed
import io.github.alexschmitz222.detective.core.player
import io.github.alexschmitz222.detective.core.restore
import io.github.alexschmitz222.detective.core.seenInEntries
import io.github.alexschmitz222.detective.core.toggleSeen
import kotlin.math.hypot
import kotlinx.browser.window
import org.w3c.dom.events.Event
import org.w3c.dom.events.MouseEvent

/** For a mark of the user's own that is not in the library. */
private const val UNKNOWN_SIGN = "•"

/** How many of the others have one card more; 0 if there is nothing to ask. */
fun moreCards(game: Game): Int = Deal.othersWithMore(game.cards.size, game.openCards.size, game.players.size, game.myCards.size)

/**
 * A running game: the table and what happened so far. While hidden, nothing of either is on the page, but entries can still be made.
 * Who does not enter suspicions gets only the table, until there are entries. A finished game is only to look at, until it is continued.
 */
fun Node.gamePage(app: App, game: Game) {
    val suspicions = app.settings.suspicions
    val tabs = suspicions && !game.finished || game.entries.isNotEmpty()
    header(formatDate(game.created), app::back) {
        if (suspicions && !game.finished) el("div", "low-only") { tool(Icons.plus, Texts.add_suspicion()) { app.beginEntry(game, false) } }
        if (!game.finished) hideTool(app)
        tool(Icons.dots_vertical, Texts.more()) { app.open(Sheet.Menu) }
    }
    if (app.covered) el("div", "scroll", key = "hidden") { empty(Icons.eye_off_outline, Texts.hidden_note()) }
    else {
        el("div", "above") {
            if (tabs) el("div", "tabs") {
                this["role"] = "tablist"
                for ((index, name) in listOf(Texts.table(), Texts.history()).withIndex()) button(
                    "tab", name, build = { this["role"] = "tab"; this["aria-selected"] = (app.tab == index).toString() },
                ) { app.tab = index; app.draw() }
            }
            when {
                game.help == Help.COMBINE -> {
                    app.deduction(game)?.conflict?.let { conflictNote(app, game, it) }
                    if (!game.finished) solutionNote(app, game)
                }
                game.help == Help.HINTS && !game.finished -> hintNote(app, game)
            }
        }
        if (app.tab == 0 || !tabs) table(app, app.noteSheet(game), "table") else history(app, game)
    }
    // Where there is little room for the table, the header and the menu have them.
    el("footer", "foot beside high-only") {
        when {
            game.finished -> button("pill primary", Texts.replay(), Icons.movie_play_outline, key = "replay") { app.open(Route.Replay(game.id)) }
            suspicions -> {
                button("pill primary", Texts.add_suspicion(), Icons.plus) { app.beginEntry(game, false) }
                tool(Icons.flag_checkered, Texts.finish_game()) { app.open(Sheet.Finish) }
            }
            else -> button("pill", Texts.finish_game(), Icons.flag_checkered) { app.open(Sheet.Finish) }
        }
    }
}

/** Covers the notes, or shows them again. */
fun Node.hideTool(app: App) {
    val hidden = app.covered
    tool(if (hidden) Icons.eye_off_outline else Icons.eye_outline, if (hidden) Texts.show_notes() else Texts.hide_notes(), pressed = hidden) { app.hide(!hidden) }
}

/** Goes on with the entry that was begun, if it is of the same kind. */
fun App.beginEntry(game: Game, accusation: Boolean) {
    draft = draft?.takeIf { it.id == null && it.accusation == accusation } ?: EntryDraft(accusation = accusation, who = if (accusation) null else game.nextAsker())
    open(Sheet.Entry)
}

fun App.changeEntry(entry: Entry) {
    if (entry is OneOf) return open(Sheet.OneOf(OneOfDraft(entry.player, entry.cards, entry.id)))
    draft = EntryDraft.of(entry)
    open(Sheet.Entry)
}

/** Who a column belongs to. */
private class Owner(val id: Int, val name: String, val me: Boolean)

/**
 * A row for each card, a column for the solution, for me and for the others in the order they sit after me. [name]: remembers under it
 * how far it was scrolled. The [changed] fields stand out. [still]: a picture of an earlier time, in which nothing can be tapped.
 * [aim]: what the finger of the guide points at.
 */
fun Node.table(app: App, sheet: NoteSheet, name: String, changed: Set<Cell> = emptySet(), still: Boolean = false, aim: Aim? = null) {
    val game = sheet.game
    val owners = listOf(Owner(SOLUTION, Texts.solution(), false)) +
        (listOf(game.me) + game.answering(game.me)).map { Owner(it, game.player(it).name, it == game.me) }
    val inEntries = game.seenInEntries()
    el("div", "table-frame", key = "table") {
        keepScroll(app, name)
        el("table") {
            this["class"] = "columns-${owners.size}"
            el("thead") {
                el("tr") {
                    el("td")
                    for (owner in owners) el("th", if (owner.me) "me" else null) {
                        this["scope"] = "col"
                        if (aim == Aim.Name(owner.id)) this["data-aim"] = ""
                        ownerHead(app, owner, !still && !game.finished)
                    }
                }
            }
            for (category in Category.entries) el("tbody") {
                el("tr") { el("th", "kind") {
                    this["scope"] = "rowgroup"
                    this["colspan"] = (owners.size + 1).toString()
                    el("span") {
                        el("span", text = categoryName(category))
                        if (game.help.deduces) el("span", "small", if (sheet.found(category)) Texts.solution_found() else Texts.still_possible(sheet.candidates(category).size))
                    }
                } }
                for (card in game.cards.filter { it.category == category }) el("tr") {
                    el("th", "card") {
                        this["scope"] = "row"
                        if (!still) this["id"] = rowId(card.key)
                        el("span", "card-name") { cardSign(card); el("span", text = card.name) }
                    }
                    for (owner in owners) el("td") {
                        val cell = Cell(card.key, owner.id)
                        if (aim == Aim.Field(cell)) this["data-aim"] = ""
                        // Nobody else has a card of mine; there it counts who saw it. What stands in an entry is changed there.
                        val mine = card.key in game.myCards && !owner.me && owner.id != SOLUTION
                        field(app, sheet, cell, "${card.name}, ${owner.name}", mine, cell in inEntries, cell in changed, still)
                    }
                }
            }
        }
    }
}

/** The name above a column. In a [running] game a tap on another player notes something about that one, and it has a frame like a field. */
private fun Node.ownerHead(app: App, owner: Owner, running: Boolean) {
    if (!running || owner.me || owner.id == SOLUTION) return el("span", "name", owner.name)
    button("framed name-button", null, build = { this["title"] = Texts.one_of_note(); el("span", "name", owner.name) }) {
        app.open(Sheet.OneOf((app.passedOn ?: OneOfDraft(owner.id)).copy(player = owner.id)))
    }
}

/** Adds to the [state] of a field the entries that say it is one of three. */
fun among(state: String, field: Field): String = if (field.among.isEmpty()) state else Texts.field_among(state, field.among.joinToString())

/** One field in the look that says where its sign comes from. [name]: the card and the owner. [still]: see [table]. */
private fun Node.field(app: App, sheet: NoteSheet, cell: Cell, name: String, mine: Boolean, inEntry: Boolean, changed: Boolean, still: Boolean) {
    val game = sheet.game
    val field = sheet[cell]
    val solution = cell.owner == SOLUTION
    val own = field.note?.let { app.library.mark(it) ?: OwnMark(it, UNKNOWN_SIGN, Texts.own_mark()) }
    val mark = field.mark
    val state = when {
        field.seen -> if (solution) Texts.solution_seen() else Texts.player_seen()
        mine -> Texts.player_no()
        own != null && mark == null -> own.meaning
        else -> fieldState(mark, solution).let { if (field.origin == Origin.DERIVED) Texts.field_derived(it) else it }
            .let { if (own != null) Texts.field_noted(it, own.meaning) else it }
    }.let { among(it, field) }
    val onTap: (() -> Unit)? = when {
        still -> null
        mine && inEntry || !mine && field.origin == Origin.CERTAIN -> null
        !mine && field.origin == Origin.DERIVED -> ({ app.open(Sheet.Why(cell)) })
        // It goes from hand to hand: a tap only tells the history.
        game.finished -> ({ app.open(Sheet.Marking(cell)) })
        mine -> ({ app.save(game.toggleSeen(cell)) })
        else -> ({ app.save(game.mark(cell, sheet.next(cell))) })
    }
    val look = when {
        field.seen -> "seen"
        mine || field.origin == Origin.CERTAIN -> "certain"
        mark == Marks.YES -> "yes"
        mark == Marks.MAYBE || own != null && mark == null -> "maybe"
        else -> "open"
    }
    el(if (onTap == null) "span" else "button", "field $look" + (if (onTap != null) " framed" else "") + if (changed) " changed" else "") {
        if (onTap == null) this["role"] = "img" else this["type"] = "button"
        this["aria-label"] = "$name: $state"
        when {
            field.seen -> icon(Icons.eye_outline)
            mine -> icon(Icons.close_thick)
            own != null && mark == null -> el("span", "sign", own.sign)
            mark != null -> icon(if (field.origin == Origin.DERIVED) derivedIcon(mark == Marks.YES) else markIcon(mark))
        }
        // The small numbers of the entries it can be meant by stand only where there is no sign of the app or a tick.
        val corner = if (own != null && mark != null) own.sign else field.numbers.firstOrNull().orEmpty()
        if (corner.isNotEmpty()) el("span", "corner", corner)
        if (!still) hold({ app.open(Sheet.Marking(cell)) }, onTap)
    }
}

/** The finger that is on a field right now. Outside of the pages, which are written anew all the time. */
object Press {
    const val MILLIS = 500
    const val SLACK = 10.0
    var timer = 0

    /** Which finger or mouse it is: the others on the page have no say. */
    var pointer = 0
    var x = 0.0
    var y = 0.0
    var held = false
    fun end() = window.clearTimeout(timer)
}

val Event.pointer get() = asDynamic().pointerId.unsafeCast<Int>()

/** [onHold]: a long press, the right mouse button or the menu key. Not every browser tells of a long press, so it is timed here. */
private fun Node.hold(onHold: () -> Unit, onTap: (() -> Unit)?) {
    fun held() { Press.end(); if (!Press.held) { Press.held = true; onHold() } }
    on("pointerdown") {
        it as MouseEvent
        Press.end()
        Press.held = false
        Press.pointer = it.pointer
        Press.x = it.clientX.toDouble()
        Press.y = it.clientY.toDouble()
        if (it.button.toInt() == 0) Press.timer = window.setTimeout(::held, Press.MILLIS)
    }
    on("pointermove") { it as MouseEvent; if (it.pointer == Press.pointer && hypot(it.clientX - Press.x, it.clientY - Press.y) > Press.SLACK) Press.end() }
    for (event in listOf("pointerup", "pointercancel", "pointerleave")) on(event) { if (it.pointer == Press.pointer) Press.end() }
    on("contextmenu") { it.preventDefault(); held(); if ((it as MouseEvent).button.toInt() != 0) Press.held = false }
    // The tap that ends a long press is none; one with the keyboard always is.
    if (onTap != null) on("click") { if (Press.held && (it as MouseEvent).detail != 0) Press.held = false else onTap() }
}

fun fieldState(mark: String?, solution: Boolean): String = when (mark) {
    null -> Texts.field_empty()
    Marks.YES -> if (solution) Texts.solution_yes() else Texts.player_yes()
    Marks.NO -> if (solution) Texts.solution_no() else Texts.player_no()
    else -> if (solution) Texts.solution_maybe() else Texts.player_maybe()
}

fun markIcon(mark: String): String = when (mark) {
    Marks.YES -> Icons.check_bold
    Marks.NO -> Icons.close_thick
    else -> Icons.help
}

fun derivedIcon(has: Boolean): String = if (has) Icons.check_circle_outline else Icons.close_circle_outline

/** Says from where on the notes contradict each other. A tap opens the entry. */
fun Node.conflictNote(app: App, game: Game, conflict: Deduction.Conflict) {
    val index = game.entries.indexOfFirst { it.id == conflict.entry }
    val mark = conflict.mark
    val text = when {
        index >= 0 -> Texts.conflict_entry(index + 1)
        mark != null -> Texts.conflict_mark(game.card(mark.card).name, ownerName(game, mark.owner))
        else -> Texts.conflict_sizes()
    }
    el("div", "conflict") {
        this["role"] = "status"
        icon(Icons.alert_outline)
        el("span", text = text)
        if (index >= 0 && !game.finished) tool(Icons.pencil_outline, Texts.change()) { app.changeEntry(game.entries[index]) }
    }
}

fun ownerName(game: Game, id: Int): String = if (id == SOLUTION) Texts.solution() else game.player(id).name

/** Everything that happened, the latest first. A tap opens an entry to change it, unless the game is finished. */
private fun Node.history(app: App, game: Game) = el("div", "scroll list", key = "history") {
    keepScroll(app, "history")
    if (game.entries.isEmpty()) empty(Icons.pencil_outline, Texts.no_entries())
    game.entries.withIndex().reversed().forEach { (index, entry) ->
        entryRow(game, entry, index + 1, { app.changeEntry(entry) }.takeIf { !game.finished }) { if (!game.finished) tool(Icons.delete_outline, Texts.delete_entry(index + 1)) { app.deleteEntry(game, entry, index) } }
    }
}

private fun App.deleteEntry(game: Game, entry: Entry, index: Int) {
    save(game.copy(entries = game.entries - entry))
    // Until then the game can have changed, or another one can be open.
    tell(Note(Texts.entry_deleted(), Texts.undo()) { game(game.id)?.let { save(it.restore(entry, index)) } })
}

fun Node.entryRow(game: Game, entry: Entry, number: Int, onOpen: (() -> Unit)?, end: Node.() -> Unit = {}) = row(
    { cardSign(game.card(entry.cards.first())); el("span", text = entry.cards.joinToString { game.card(it).name }) },
    above = when (entry) {
        is Suspicion -> Texts.entry_asks(number, game.player(entry.asker).name)
        is Accusation -> Texts.entry_accuses(number, game.player(entry.player).name)
        is OneOf -> Texts.entry_one_of(number, game.player(entry.player).name)
    },
    below = if (entry is Suspicion) answers(game, entry) else emptyList(), key = "entry-${entry.id}", onTap = onOpen, end = end,
)

private fun answers(game: Game, suspicion: Suspicion): List<String> {
    val passed = game.passed(suspicion)
    val shower = suspicion.shower
    val shown = suspicion.shown
    return listOfNotNull(
        if (shower != null && passed.isNotEmpty()) Texts.entry_passed(passed.joinToString { game.player(it).name }) else null,
        when {
            shower == null -> Texts.entry_nobody()
            shown == null -> Texts.entry_shows(game.player(shower).name)
            shower == game.me -> Texts.entry_i_showed(game.player(suspicion.asker).name, game.card(shown).name)
            suspicion.asker == game.me -> Texts.entry_showed_me(game.player(shower).name, game.card(shown).name)
            else -> Texts.entry_shows_card(game.player(shower).name, game.card(shown).name)
        },
    )
}
