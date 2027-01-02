// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.Help
import io.github.alexschmitz222.detective.core.Hints
import io.github.alexschmitz222.detective.core.NoteSheet
import io.github.alexschmitz222.detective.core.card
import kotlinx.browser.document

fun helpName(help: Help): String = when (help) {
    Help.PAPER -> Texts.level_paper()
    Help.FILL -> Texts.level_fill()
    Help.HINTS -> Texts.level_hints()
    Help.COMBINE -> Texts.combine()
}

fun helpText(help: Help): String = when (help) {
    Help.PAPER -> Texts.level_paper_text()
    Help.FILL -> Texts.level_fill_text()
    Help.HINTS -> Texts.level_hints_text()
    Help.COMBINE -> Texts.level_combine_text()
}

/** How much the app does by itself: a slider with a stop for each level, and what the level means. */
fun Node.helpChoice(help: Help, onChange: (Help) -> Unit) = el("div", "help-choice", key = "help-level") {
    val level = Texts.level_of(help.ordinal + 1, Help.entries.size, helpName(help))
    el("p", text = level)
    el("div", "stops") {
        slider(Texts.help_level(), level, help.ordinal, Help.entries.indices) { onChange(Help.entries[it]) }
        el("div", "marks") {
            this["aria-hidden"] = "true"
            for (stop in Help.entries) el("span", key = stop.name)
        }
    }
    el("p", "small", helpText(help))
}

/** Another level for a game that was begun already. */
fun Node.helpLevelSheet(app: App, game: Game, chosen: Help) =
    sheet(Texts.help_level(), app::closeSheet, "help-level", footer = { button("pill primary", Texts.save()) { app.help(game, chosen) } }) {
        helpChoice(chosen) { app.open(Sheet.HelpLevel(it)) }
    }

private fun App.help(game: Game, help: Help) {
    closeSheet()
    if (help == game.help) return
    // The next game begins as this one is played. After it, the level is only for looking at it once more.
    if (!game.finished) settings.help = help
    save(game.copy(help = help))
    if (help == Help.COMBINE) tell(Note(Texts.combine_on()))
    if (help.deduces && !game.help.deduces && moreCards(game) > 0) open(Sheet.MoreCards())
}

/**
 * Tells only that something can be worked out; where, when the user asks for it. There is always a line, so that the table does not
 * jump under the finger with every mark.
 */
fun Node.hintNote(app: App, game: Game) {
    val result = app.deduction(game) ?: return
    val conflict = result.conflict
    val card = if (conflict == null) Hints.card(NoteSheet(game, emptyMap()), result.cells) else CONFLICT
    // Once there is something else to tell: else the next hint for it would come without being asked for.
    if (app.hinted != card) app.hinted = null
    if (conflict != null) {
        if (app.hinted == CONFLICT) conflictNote(app, game, conflict) else levelNote(Icons.alert_outline, Texts.hint_conflict()) { app.hinted = CONFLICT; app.draw() }
        return
    }
    when (card) {
        null -> levelNote(Icons.lightbulb_on_outline, Texts.hint_none())
        app.hinted -> levelNote(Icons.lightbulb_on_outline, Texts.hint_card(game.card(card).name))
        else -> levelNote(Icons.lightbulb_on_outline, Texts.hint_some()) {
            app.hinted = card
            app.tab = 0
            app.draw()
            document.getElementById(rowId(card))?.asDynamic()?.scrollIntoView(js("({block: 'center'})"))
        }
    }
}

/** In place of a card: the user has asked where the contradiction is. */
private const val CONFLICT = ""

/** The row of a card in the table. */
fun rowId(card: String) = "card-$card"

/** Once the app knows all three cards. */
fun Node.solutionNote(app: App, game: Game) {
    if (app.deduction(game)?.conflict != null) return
    app.noteSheet(game).solution?.let { cards -> levelNote(Icons.trophy_outline, Texts.solution_known(cards.joinToString { it.name }), "level-note solved") }
}

/** A line above the table that is read out when it changes. [onWhere]: there is more to tell. */
private fun Node.levelNote(icon: String, text: String, look: String = "level-note", onWhere: (() -> Unit)? = null) = el("div", look, key = "level-note") {
    icon(icon)
    el("span", text = text) { this["role"] = "status" }
    if (onWhere != null) button("text-button plain", Texts.hint_where(), onTap = onWhere)
}
