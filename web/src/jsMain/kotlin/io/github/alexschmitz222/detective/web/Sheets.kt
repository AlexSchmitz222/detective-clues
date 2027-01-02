// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.Category
import io.github.alexschmitz222.detective.core.Cell
import io.github.alexschmitz222.detective.core.Deal
import io.github.alexschmitz222.detective.core.Deduction
import io.github.alexschmitz222.detective.core.EntryDraft
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.Help
import io.github.alexschmitz222.detective.core.Marks
import io.github.alexschmitz222.detective.core.Missing
import io.github.alexschmitz222.detective.core.NOBODY
import io.github.alexschmitz222.detective.core.OneOfDraft
import io.github.alexschmitz222.detective.core.Origin
import io.github.alexschmitz222.detective.core.SOLUTION
import io.github.alexschmitz222.detective.core.answering
import io.github.alexschmitz222.detective.core.card
import io.github.alexschmitz222.detective.core.handSize
import io.github.alexschmitz222.detective.core.mark
import io.github.alexschmitz222.detective.core.nextEntryId
import io.github.alexschmitz222.detective.core.player
import io.github.alexschmitz222.detective.core.put
import io.github.alexschmitz222.detective.core.seen
import io.github.alexschmitz222.detective.core.visible
import kotlinx.browser.document

/** What lies over a game. */
fun Node.gameSheet(app: App, game: Game, sheet: Sheet) {
    when (sheet) {
        Sheet.Entry -> app.draft?.let { entrySheet(app, game, it) }
        Sheet.Menu -> menu(app, game)
        Sheet.Signs -> help(app)
        Sheet.Finish -> finish(app, game)
        is Sheet.Why -> why(app, game, sheet.cell)
        is Sheet.Marking -> marking(app, game, sheet.cell)
        is Sheet.MoreCards -> moreCardsSheet(app, game, sheet.chosen)
        is Sheet.HelpLevel -> helpLevelSheet(app, game, sheet.chosen)
        is Sheet.OneOf -> oneOfSheet(app, game, sheet.draft)
        is Sheet.Ask, is Sheet.EditMark, is Sheet.Symbol, is Sheet.Installing, Sheet.Photo, Sheet.NotSaved -> Unit
    }
}

private fun Node.menu(app: App, game: Game) = sheet(Texts.more(), app::closeSheet, "menu") {
    button("row action", Texts.names_and_cards(), Icons.account_multiple_outline) { app.open(Route.Setup(game.id)) }
    if (!game.finished) button("row action", Texts.wrong_accusation(), Icons.gavel) { app.beginEntry(game, true) }
    button("row action", Texts.help_level(), Icons.lightbulb_on_outline) { app.open(Sheet.HelpLevel(game.help)) }
    button("row action", if (game.finished) Texts.continue_game() else Texts.finish_game(), if (game.finished) Icons.play else Icons.flag_checkered) {
        if (game.finished) { app.closeSheet(); app.save(game.copy(finished = false, winner = null)) } else app.open(Sheet.Finish)
    }
    button("row action", Texts.replay(), Icons.movie_play_outline) { app.open(Route.Replay(game.id)) }
    button("row action", Texts.settings(), Icons.cog_outline) { app.open(Route.Settings) }
    button("row action", Texts.help(), Icons.help_circle_outline) { app.open(Sheet.Signs) }
}

private fun App.saveSizes(game: Game, handSizes: Map<Int, Int>) {
    closeSheet()
    save(game.copy(handSizes = handSizes))
}

private fun Node.finish(app: App, game: Game) {
    fun won(by: Int?) {
        app.closeSheet()
        // Its secrets are over, also if it is continued.
        app.settings.hide(false)
        app.save(game.copy(finished = true, winner = by))
        if (by == game.me) app.celebrate()
        // To the list of games, where the next one begins; who is watching the game goes on with that.
        if (app.route is Route.Play) app.back() else { app.playback?.playing = true; app.draw() }
    }
    sheet(Texts.who_won(), app::closeSheet, "finish") {
        for (player in game.players) button("pill", playerName(game, player.id)) { won(player.id) }
        button("pill", Texts.nobody_won()) { won(null) }
    }
}

/** Asks which of the others were dealt one card more. The last choice answers; it can also stay open. */
private fun Node.moreCardsSheet(app: App, game: Game, chosen: Set<Int>) {
    val count = moreCards(game)
    sheet(Texts.who_has_more(), app::closeSheet, "more-cards", footer = { button("pill", Texts.not_known()) { app.saveSizes(game, emptyMap()) } }) {
        el("p", text = Texts.who_has_more_text(count))
        el("div", "chips") {
            for (id in game.answering(game.me)) chip(game.player(id).name, id in chosen, "p$id") {
                val now = if (id in chosen) chosen - id else chosen + id
                if (now.size < count) app.open(Sheet.MoreCards(now))
                else app.saveSizes(game, Deal.sizes(game.cards.size, game.openCards.size, game.players.map { it.id }, game.me, game.myCards.size, now))
            }
        }
    }
}

/** Why the app has filled in the field: the notes it needs for that, and no others. */
private fun Node.why(app: App, game: Game, cell: Cell) {
    // With changed notes the field can have become open.
    val reason = Deduction.why(game, cell) ?: return
    sheet("${fieldName(game, cell)}: ${fieldState(if (reason.has) Marks.YES else Marks.NO, cell.owner == SOLUTION)}", app::closeSheet, "why") {
        val alone = reason.entries.isEmpty() && reason.marks.isEmpty() && !reason.handSizes
        el("p", text = if (alone) Texts.why_cards() else Texts.why_notes())
        game.entries.forEachIndexed { index, entry -> if (entry.id in reason.entries) entryRow(game, entry, index + 1, { app.changeEntry(entry) }.takeIf { !game.finished }) }
        for (marked in reason.marks) game.marks[marked]?.let { mark ->
            row(words(Texts.your_mark()), below = listOf("${fieldName(game, marked)}: ${fieldState(mark, marked.owner == SOLUTION)}"), icon = markIcon(mark))
        }
        if (reason.handSizes) row(words(Texts.hand_sizes()), below = listOf(handSizes(game)), icon = Icons.cards_outline)
    }
}

private fun handSizes(game: Game): String = game.players.mapNotNull { player ->
    game.handSize(player.id)?.let { if (it.first == it.last) Texts.hand_size(player.name, it.first) else Texts.hand_size_range(player.name, it.first, it.last) }
}.joinToString()

fun fieldName(game: Game, cell: Cell): String = Texts.field_name(game.card(cell.card).name, ownerName(game, cell.owner))

/** All marks for one field, and what became of it. One that is filled in already takes only the user's own, as a note beside it. */
private fun Node.marking(app: App, game: Game, cell: Cell) {
    // Beside a card of mine there is nothing to mark, only who saw it, and that takes a tap.
    if (game.finished || cell.card in game.myCards && cell.owner != game.me) return sheet(fieldName(game, cell), app::closeSheet, "marking") { fieldHistory(app, game, cell) }
    val filled = app.noteSheet(game)[cell].origin != Origin.MINE
    val current = game.marks[cell]
    fun choose(mark: String?) { app.closeSheet(); app.save(game.mark(cell, mark)) }
    fun Node.option(text: String, mark: String?, sign: Node.() -> Unit) = button("row action", text, build = { this["aria-pressed"] = (mark == current).toString(); sign() }) { choose(mark) }
    sheet(fieldName(game, cell), app::closeSheet, "marking", footer = { button("pill", Texts.manage_marks()) { app.open(Route.Marks) } }) {
        if (!filled) for (mark in Marks.builtIn) option(fieldState(mark, cell.owner == SOLUTION), mark) { icon(markIcon(mark)) }
        for (mark in app.library.offered) option(mark.meaning, mark.key) { el("span", "sign", mark.sign) }
        if (!filled || app.library.offered.isNotEmpty() || current != null) option(if (filled) Texts.no_note() else Texts.field_empty(), null) {}
        fieldHistory(app, game, cell)
    }
}

/** What the signs in the table mean. Tells nothing about the game, so it can be opened while the notes are hidden. */
private fun Node.help(app: App) = sheet(Texts.help(), app::closeSheet, "help") {
    fun Node.explained(icon: String, title: String, text: String) = row(words(title), below = listOf(text), icon = icon)
    button("pill", Texts.guide(), Icons.play) { app.open(Route.Guide) }
    el("h3", text = Texts.help_signs())
    explained(Icons.check_bold, Texts.help_yes(), Texts.help_yes_text())
    explained(Icons.close_thick, Texts.help_no(), Texts.help_no_text())
    explained(Icons.help, Texts.help_maybe(), Texts.help_maybe_text())
    explained(Icons.cards_outline, Texts.help_number(), Texts.help_number_text())
    explained(Icons.eye_outline, Texts.help_seen(), Texts.help_seen_text())
    explained(Icons.check_circle_outline, Texts.help_derived(), Texts.help_derived_text())
    explained(Icons.tag_outline, Texts.help_own(), Texts.help_own_text())
    el("h3", text = Texts.help_fields())
    explained(Icons.pencil_outline, Texts.help_framed(), Texts.help_framed_text())
    explained(Icons.cards_outline, Texts.help_plain(), Texts.help_plain_text())
    el("h3", text = Texts.help_level())
    for (help in Help.entries) explained(Icons.lightbulb_on_outline, helpName(help), helpText(help))
}

/**
 * For those who do not enter whole suspicions: three cards were asked for, and this player has one of them, or none. All of it was
 * said at the table, so it can stay open while the notes are covered.
 */
private fun Node.oneOfSheet(app: App, game: Game, draft: OneOfDraft) {
    fun answer(has: Boolean) {
        val id = game.nextEntryId()
        app.passedOn = draft.copy(id = null).takeIf { !has }
        app.closeSheet()
        app.save(draft.noted(game, has))
        // A new entry closes its sheet by itself, so a slip must be easy to correct.
        if (!has) offerUndo(app, draft, game)
        else if (draft.id == null) app.tell(Note(Texts.entry_saved(), Texts.change()) { app.game(game.id)?.entries?.firstOrNull { it.id == id }?.let(app::changeEntry) })
    }
    fun Node.answer(text: String, look: String, has: Boolean) = button(look, text, build = { this["disabled"] = !draft.complete }) { answer(has) }
    sheet(Texts.one_of_title(game.player(draft.player).name), app::closeSheet, "one-of", footer = {
        answer(Texts.one_of_yes(), "pill primary", true)
        answer(Texts.one_of_no(), "pill", false)
    }) {
        el("p", text = Texts.one_of_text())
        for (category in Category.entries) cardGroup(game, category, draft.cards[category.ordinal]) { app.open(Sheet.OneOf(draft.naming(category, it))) }
    }
}

/** "None" can replace marks and an entry, so it can be taken back. It is also told if the player has shown one of the cards already. */
private fun offerUndo(app: App, asked: OneOfDraft, before: Game) {
    val shown = asked.shown(before)
    val name = before.player(asked.player).name
    val text = when {
        shown.isEmpty() -> Texts.none_noted(name)
        // Which card was shown is one of the notes.
        app.covered -> Texts.hint_conflict()
        else -> Texts.none_shown(name, shown.joinToString { before.card(it).name })
    }
    app.tell(Note(text, Texts.undo(), telling = shown.isNotEmpty() && !app.covered) {
        app.passedOn = null
        app.game(before.id)?.let { app.save(asked.undone(it, before)) }
    })
}

/** The cards of one kind, of which one is [chosen]. */
private fun Node.cardGroup(game: Game, category: Category, chosen: String?, onChoose: (String) -> Unit) = group(categoryName(category)) {
    for (card in game.cards.filter { it.category == category }) cardChip(card, card.key == chosen) { onChoose(card.key) }
}

/** Marks my own name, so that it is clear which one to tap when I show a card. */
private fun playerName(game: Game, id: Int): String = game.player(id).name.let { if (id == game.me) Texts.name_me(it) else it }

/** A suspicion or a wrong accusation, all on one sheet and only to tap. */
private fun Node.entrySheet(app: App, game: Game, draft: EntryDraft) {
    fun save(done: EntryDraft): Boolean {
        val entry = done.entry(game) ?: return false
        app.draft = null
        app.closeSheet()
        app.save(game.put(entry))
        // A new entry closes the sheet by itself, so a slip must be easy to correct.
        if (done.id == null) app.tell(Note(Texts.entry_saved(), Texts.change()) { app.game(game.id)?.entries?.firstOrNull { it.id == entry.id }?.let(app::changeEntry) })
        return true
    }
    fun keep(next: EntryDraft) {
        val further = step(game, next, app.covered) > step(game, draft, app.covered)
        app.draft = next
        app.draw()
        // The next question can be below the edge.
        if (further) document.querySelector(".sheet-body")?.let { it.scrollTop = it.scrollHeight.toDouble() }
    }
    /** Takes a choice over. The last one that is needed saves a new entry at once: at the table every tap counts. */
    fun choose(next: EntryDraft) { if (!next.finishes(draft, seenCards(game, next, app.covered).isNotEmpty()) || !save(next)) keep(next) }
    /** While hidden the sheet does not show which card it is, so there is nothing to look at before it is saved. */
    fun chooseCard(key: String?) { draft.copy(shown = key).let { if (draft.id != null && !app.covered || !save(it)) keep(it) } }
    val close = {
        if (draft.id != null) app.draft = null
        app.closeSheet()
    }

    val missing = draft.missing()
    val title = if (draft.accusation) Texts.wrong_accusation() else if (draft.id == null) Texts.add_suspicion() else Texts.change_suspicion()
    sheet(title, close, "entry", footer = {
        if (missing.isNotEmpty()) el("p", "small", Texts.still_missing(missing.joinToString { missingName(it) }))
        button("pill primary", Texts.save(), build = { this["disabled"] = missing.isNotEmpty() }) { save(draft) }
    }) {
        group(if (draft.accusation) Texts.who_accuses() else Texts.who_asks()) {
            for (player in game.players) chip(playerName(game, player.id), player.id == draft.who, "p${player.id}") { choose(draft.by(player.id)) }
        }
        for (category in Category.entries) cardGroup(game, category, draft.cards[category.ordinal]) { choose(draft.naming(category, it)) }
        val who = draft.who
        if (draft.accusation || who == null) return@sheet
        group(Texts.who_shows()) {
            for (id in game.answering(who)) chip(playerName(game, id), id == draft.answer, "p$id") { choose(draft.answered(id)) }
            chip(Texts.nobody(), draft.answer == NOBODY, "nobody") { choose(draft.answered(NOBODY)) }
        }
        val seen = seenCards(game, draft, app.covered)
        val mine = draft.answer == game.me
        if (seen.isNotEmpty()) group(if (mine) Texts.which_card_shown() else Texts.which_card_seen()) {
            for (key in seen) cardChip(game.card(key), key == draft.shown && !app.covered) { chooseCard(key) }
            chip(Texts.not_known(), draft.shown == null && !app.covered, "unknown") { chooseCard(null) }
        }
        // Helps to show the same card again. Not while hidden: it would tell which cards I have.
        val known = if (mine && !app.covered) seen.filter { Cell(it, who) in game.seen() } else emptyList()
        if (known.isNotEmpty()) el("p", "small", Texts.already_seen(game.player(who).name, known.joinToString { game.card(it).name }))
    }
}

/** How far one is with the questions: the cards, who shows one, and which one it was. */
private fun step(game: Game, draft: EntryDraft, hidden: Boolean): Int = when {
    draft.accusation || draft.cards.any { it == null } -> 0
    seenCards(game, draft, hidden).isEmpty() -> 1
    else -> 2
}

/** The cards of which I may have seen one. While [hidden], all three are offered: a shorter list would tell which of them I have. */
private fun seenCards(game: Game, draft: EntryDraft, hidden: Boolean): List<String> {
    val named = draft.cards.filterNotNull()
    val who = draft.who
    val shower = draft.answer.takeIf { it != NOBODY }
    if (who == null || shower == null || named.size < draft.cards.size) return emptyList()
    return if (hidden && (who == game.me || shower == game.me)) named else game.visible(named, who, shower)
}

private fun missingName(missing: Missing): String = when (missing) {
    Missing.WHO -> Texts.missing_who()
    Missing.PERSON -> Texts.missing_person()
    Missing.WEAPON -> Texts.missing_weapon()
    Missing.ROOM -> Texts.missing_room()
    Missing.ANSWER -> Texts.missing_answer()
}
