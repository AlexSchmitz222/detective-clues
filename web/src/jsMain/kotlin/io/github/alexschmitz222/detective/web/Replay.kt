// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.Accusation
import io.github.alexschmitz222.detective.core.BasisChange
import io.github.alexschmitz222.detective.core.Cell
import io.github.alexschmitz222.detective.core.EntryChange
import io.github.alexschmitz222.detective.core.Field
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.MarkChange
import io.github.alexschmitz222.detective.core.Marks
import io.github.alexschmitz222.detective.core.Moment
import io.github.alexschmitz222.detective.core.OneOf
import io.github.alexschmitz222.detective.core.OneOfSigns
import io.github.alexschmitz222.detective.core.Origin
import io.github.alexschmitz222.detective.core.Replay
import io.github.alexschmitz222.detective.core.SOLUTION
import io.github.alexschmitz222.detective.core.SeenChange
import io.github.alexschmitz222.detective.core.Suspicion
import io.github.alexschmitz222.detective.core.card
import io.github.alexschmitz222.detective.core.player
import kotlin.js.Date
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.Element
import org.w3c.dom.asList

/** Long enough to read what happened and to see where. */
private const val STEP_MILLIS = 1800

/** Works out the steps of a game piece by piece: the browser has only one thread, and the page must go on reacting. */
class Replays(private val settings: Settings, private val onReady: () -> Unit) {
    private var game: Game? = null
    private var signs = OneOfSigns()
    private var ready: Replay? = null

    /** Null until it is worked out. */
    fun of(game: Game): Replay? {
        if (this.game !== game || signs != settings.oneOfSigns) {
            this.game = game
            signs = settings.oneOfSigns
            ready = null
            work(game, Replay.moments(game, signs).iterator(), mutableListOf())
        }
        return ready
    }

    private fun work(game: Game, steps: Iterator<Moment>, done: MutableList<Moment>) {
        window.setTimeout({
            val end = window.performance.now() + SLICE_MILLIS
            while (this.game === game && steps.hasNext() && window.performance.now() < end) done += steps.next()
            if (this.game === game) if (steps.hasNext()) work(game, steps, done) else { ready = Replay(done); onReady() }
        }, 0)
    }

    private companion object {
        const val SLICE_MILLIS = 12
    }
}

/** Where one is in the game that is played back. */
class Playback(var step: Int, var playing: Boolean) {
    private var timer = 0

    fun pause() {
        window.clearTimeout(timer)
        timer = 0
        playing = false
    }

    /** One step further after a while, for as long as it is playing. */
    fun goOn(last: Int, app: App) {
        if (!playing || timer != 0) return
        timer = window.setTimeout({
            timer = 0
            if (step < last) show(step + 1, app) else { playing = false; app.draw() }
        }, STEP_MILLIS)
    }

    fun show(step: Int, app: App) {
        this.step = step
        app.draw()
        scrollToChange()
    }
}

/** To the first field that changed, unless one of them is in sight. */
fun scrollToChange() = showInTable(document.querySelectorAll(".changed").asList().map { it as Element })

/** Scrolls the table to the first of these, unless one of them is in sight. */
fun showInTable(wanted: List<Element>) {
    val frame = document.querySelector(".table-frame")?.getBoundingClientRect() ?: return
    if (wanted.isEmpty()) return
    val head = document.querySelector(".table-frame thead")?.getBoundingClientRect()?.bottom ?: frame.top
    val inSight = wanted.any { one -> one.getBoundingClientRect().let { it.top >= head && it.bottom <= frame.bottom && it.left >= frame.left && it.right <= frame.right } }
    if (!inSight) wanted.first().asDynamic().scrollIntoView(js("({block: 'center', inline: 'center'})"))
}

/** The game once more, step by step in the table. */
fun Node.replayPage(app: App, game: Game, start: Int?) {
    val playback = app.playback ?: Playback(start ?: 0, playing = start == null).also { app.playback = it }
    header(Texts.replay(), app::back) { if (!game.finished) hideTool(app) }
    if (app.covered) return el("div", "scroll", key = "hidden") {
        empty(Icons.eye_off_outline, Texts.hidden_note())
        // Who watches it after the game may have forgotten to finish it.
        el("p", text = Texts.replay_hidden())
        button("pill", Texts.finish_game(), Icons.flag_checkered) { app.open(Sheet.Finish) }
    }
    val moments = app.replays.of(game)?.moments ?: return el("div", "scroll", key = "waiting")
    val last = moments.lastIndex
    if (last == 0) return el("div", "scroll", key = "empty") { empty(Icons.movie_play_outline, Texts.replay_empty()) }
    val step = playback.step.coerceIn(0, last)
    val moment = moments[step]
    playback.goOn(last, app)
    fun go(to: Int) { playback.pause(); playback.show(to, app) }
    el("div", "replay") {
        onShow = { scrollToChange() }
        table(app, moment.sheet, "replay", moment.changed, still = true)
        el("div", "replay-side") {
            el("div", "replay-text") {
                this["role"] = "status"
                stepText(moment)
            }
            slider(Texts.replay_position(), Texts.replay_step(step, last), step, 0..last, ::go)
            el("div", "replay-tools") {
                el("span", text = Texts.replay_step(step, last))
                button("tool", null, Icons.chevron_left, build = { this["aria-label"] = Texts.replay_back(); this["disabled"] = step == 0 }) { go(step - 1) }
                tool(if (playback.playing) Icons.pause else Icons.play, if (playback.playing) Texts.replay_pause() else Texts.replay_play(), playback.playing) {
                    if (playback.playing) { playback.pause(); app.draw() }
                    else {
                        playback.playing = true
                        if (step == last) playback.show(0, app) else app.draw()
                    }
                }
                button("tool", null, Icons.chevron_right, build = { this["aria-label"] = Texts.replay_next(); this["disabled"] = step == last }) { go(step + 1) }
            }
        }
    }
}

private fun Node.stepText(moment: Moment) {
    val change = moment.done.firstOrNull() as? EntryChange
    val entry = change?.let { it.after ?: it.before }
    el("p", "row-title", listOfNotNull(clock(moment), momentText(moment, entry == null)).joinToString("  ·  "))
    if (change != null && entry != null) entryRow(moment.sheet.game, entry, change.index + 1, null)
}

/** What became of one field, the oldest first. A tap shows the whole table at that time. */
fun Node.fieldHistory(app: App, game: Game, cell: Cell) {
    el("h3", text = Texts.field_history())
    val moments = app.replays.of(game)?.of(cell) ?: return
    val shown = moments.filter { it.step > 0 || it.field.mark != null }
    if (shown.isEmpty()) el("p", text = Texts.field_history_empty())
    for (one in shown) row(
        { fieldSign(app, one.field); el("span", text = fieldText(app, one.field, cell)) }, above = clock(one.moment), below = listOf(momentText(one.moment, true, cell)),
        key = "step-${one.step}", onTap = { app.open(Route.Replay(game.id, one.step)) },
    )
}

private fun Node.fieldSign(app: App, field: Field) {
    val mark = field.mark
    val note = field.note
    when {
        field.seen -> icon(Icons.eye_outline)
        field.origin == Origin.DERIVED -> icon(derivedIcon(mark == Marks.YES))
        mark != null -> icon(markIcon(mark))
        note != null -> el("span", "sign", app.library.mark(note)?.sign.orEmpty())
    }
}

private fun fieldText(app: App, field: Field, cell: Cell): String {
    val solution = cell.owner == SOLUTION
    val note = field.note
    val state = when {
        field.seen -> if (solution) Texts.solution_seen() else Texts.player_seen()
        field.mark == null && note != null -> return app.library.mark(note)?.meaning ?: Texts.own_mark()
        else -> among(fieldState(field.mark, solution), field)
    }
    return if (field.origin == Origin.DERIVED) Texts.field_derived(state) else state
}

/** The time of day; null if nobody knows it. */
private fun clock(moment: Moment): String? =
    moment.at?.let { Date(it.toDouble()).asDynamic().toLocaleTimeString(language.tag, js("({hour: '2-digit', minute: '2-digit'})")).unsafeCast<String>() }

/**
 * What the user did at this [moment]. If an entry was made and it is not [full], the entry itself stands beside it. A mark in the
 * field [of] whose history this is needs no name.
 */
private fun momentText(moment: Moment, full: Boolean, of: Cell? = null): String {
    val game = moment.sheet.game
    val change = moment.done.firstOrNull() ?: return Texts.step_start()
    if (moment.done.any { it is MarkChange && it.cell == of }) return Texts.step_here()
    if (moment.done.size > 1 && moment.done.all { it is MarkChange || it is SeenChange }) return Texts.step_marks()
    return when (change) {
        is MarkChange -> markText(game, change)
        is SeenChange -> (if (change.seen) Texts.step_seen else Texts.step_not_seen)(game.player(change.cell.owner).name, game.card(change.cell.card).name)
        is BasisChange -> basisText(change)
        is EntryChange -> entryText(game, change, full)
    }
}

private fun markText(game: Game, change: MarkChange): String {
    val after = change.after ?: return Texts.step_mark_removed(fieldName(game, change.cell))
    if (after !in Marks.builtIn) return Texts.step_own_mark(fieldName(game, change.cell))
    return Texts.step_mark("${fieldName(game, change.cell)}: ${fieldState(after, change.cell.owner == SOLUTION)}")
}

private fun basisText(change: BasisChange): String = when {
    change.before.copy(help = change.after.help, handSizes = change.after.handSizes) != change.after -> Texts.step_cards()
    change.before.help == change.after.help -> Texts.step_hand_sizes()
    else -> Texts.step_help(helpName(change.after.help))
}

private fun entryText(game: Game, change: EntryChange, full: Boolean): String {
    val entry = change.after ?: change.before ?: return ""
    val number = change.index + 1
    return when {
        change.after == null -> Texts.step_entry_deleted(number)
        change.before != null -> Texts.step_entry_changed(number)
        !full -> Texts.step_entry(number)
        else -> Texts.step_entry_full(
            when (entry) {
                is Suspicion -> Texts.entry_asks(number, game.player(entry.asker).name)
                is Accusation -> Texts.entry_accuses(number, game.player(entry.player).name)
                is OneOf -> Texts.entry_one_of(number, game.player(entry.player).name)
            },
            entry.cards.joinToString { game.card(it).name },
        )
    }
}
