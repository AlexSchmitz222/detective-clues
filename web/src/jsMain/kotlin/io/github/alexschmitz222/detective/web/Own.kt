// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.Card
import io.github.alexschmitz222.detective.core.Category
import io.github.alexschmitz222.detective.core.Edition
import io.github.alexschmitz222.detective.core.EditionProblem
import io.github.alexschmitz222.detective.core.Editions
import io.github.alexschmitz222.detective.core.Library
import io.github.alexschmitz222.detective.core.Symbols
import org.w3c.dom.events.KeyboardEvent

// What the user makes: marks for the table, and editions with their cards.

private const val MAX_SIGNS = 2
private const val MAX_MEANING = 40
private const val MAX_NAME = 40

fun Node.marksPage(app: App) = subPage(app, Texts.own_marks()) {
    if (app.libraryUnreadable) return@subPage empty(Icons.alert_outline, Texts.library_unreadable())
    el("p", "small", Texts.own_marks_hint())
    el("div", "scroll-list") {
        for (mark in app.library.offered) row(
            { el("span", "sign", mark.sign); el("span", text = mark.meaning) }, key = mark.key, onTap = { app.open(Sheet.EditMark(mark.key, mark.sign, mark.meaning)) },
        ) {
            tool(Icons.delete_outline, Texts.delete_named(mark.meaning)) {
                app.ask(Texts.delete_question(mark.meaning), Texts.delete_mark_text(), Texts.delete()) { app.save(app.library.deleteMark(mark.key)) }
            }
        }
    }
    button("pill", Texts.add_mark(), Icons.plus) { app.open(Sheet.EditMark(null)) }
}

fun Node.markEditor(app: App, mark: Sheet.EditMark) {
    val sound = mark.sign.isNotEmpty() && mark.meaning.isNotBlank()
    fun save() {
        if (!sound) return
        app.closeSheet()
        val old = app.library.mark(mark.key)
        app.save(if (old == null) app.library.addMark(mark.sign, mark.meaning.trim()) else app.library.changeMark(old.copy(sign = mark.sign, meaning = mark.meaning.trim())))
    }
    sheet(if (mark.key == null) Texts.add_mark() else Texts.change_mark(), app::closeSheet, "edit-mark", footer = {
        button("pill primary", Texts.save(), build = { this["disabled"] = !sound }, onTap = ::save)
    }) {
        textField(Texts.mark_sign(), mark.sign, build = { onEnter(::save) }) { app.open(mark.copy(sign = firstSigns(it, MAX_SIGNS))) }
        textField(Texts.mark_meaning(), mark.meaning, MAX_MEANING, build = { onEnter(::save) }) { app.open(mark.copy(meaning = it)) }
    }
}

private fun Node.onEnter(action: () -> Unit) = on("keydown") { event -> if ((event as KeyboardEvent).key == "Enter" && !event.isComposing) action() }

/** All editions. The ones of the app can only be copied; the copy belongs to the user. */
fun Node.editionsPage(app: App) = subPage(app, Texts.editions()) {
    if (app.libraryUnreadable) return@subPage empty(Icons.alert_outline, Texts.library_unreadable())
    fun Node.edition(edition: Edition, end: Node.() -> Unit) = row(
        words(editionTitle(edition)), below = listOf(Texts.card_count(edition.cards.size)), key = edition.key, onTap = { app.open(Route.Edit(edition.key)) }, end = end,
    )
    val own = app.library.editions
    if (own.isNotEmpty()) section(Texts.own_editions()) {
        for (edition in own) edition(edition) {
            tool(Icons.delete_outline, Texts.delete_named(editionTitle(edition))) {
                app.ask(Texts.delete_question(editionTitle(edition)), Texts.delete_edition_text(), Texts.delete()) { app.save(app.library.deleteEdition(edition.key)) }
            }
        }
    }
    section(Texts.copy_edition()) { for (edition in Editions.builtIn) edition(edition) { icon(Icons.content_copy, "icon row-end") } }
}

fun editionTitle(edition: Edition): String = edition.name ?: when (edition.key) {
    "classic-de" -> Texts.edition_classic()
    "2015-de" -> Texts.edition_2015()
    "2023-de" -> Texts.edition_2023()
    "2008-de" -> Texts.edition_2008()
    "classic-en" -> Texts.edition_classic_en()
    else -> Texts.edition_unknown()
}

/** An edition of the user's own that is being changed, or that begins as a copy of [from]. */
class EditionState(from: Edition) {
    private val original = if (from.key.startsWith(Library.OWN)) from else from.copy(key = Library.OWN + now(), name = Texts.copy_of(editionTitle(from)))
    var draft = original

    /** Only after a try to save it is told what is missing. */
    var tried = false
    val changed get() = draft != original
}

/** Games that are running keep their cards. */
fun Node.editionPage(app: App, from: Edition) {
    if (app.libraryUnreadable) return editionsPage(app)
    val state = app.editing ?: EditionState(from).also { app.editing = it }
    val draft = state.draft
    val problems = Editions.problems(draft)
    fun change(next: Edition) { state.draft = next; app.draw() }
    fun change(card: Card) = change(draft.copy(cards = draft.cards.map { if (it.key == card.key) card else it }))
    fun save() {
        if (problems.isNotEmpty()) { state.tried = true; return app.draw() }
        app.editing = null
        app.save(app.library.putEdition(draft.copy(name = draft.name?.trim(), cards = draft.cards.map { it.copy(name = it.name.trim()) })))
        app.back()
    }
    subPage(app, Texts.own_edition(), foot = { button("pill primary", Texts.save(), onTap = ::save) }) {
        textField(Texts.edition_name(), draft.name.orEmpty(), MAX_NAME, wrong = state.tried && EditionProblem.NO_NAME in problems) { change(draft.copy(name = it)) }
        for (category in Category.entries) section(categoryName(category)) {
            val cards = draft.cards.filter { it.category == category }
            for (card in cards) el("div", "card-fields", key = card.key) {
                val name = card.name.ifBlank { Texts.card_name() }
                button("tool", null, build = {
                    this["aria-label"] = Texts.symbol_for(name)
                    if (card.symbol == null && Editions.tint(card) == null) icon(Icons.tag_outline) else cardSign(card)
                }) { app.open(Sheet.Symbol(card.key, card.symbol?.takeIf { it.startsWith(Symbols.EMOJI) }?.removePrefix(Symbols.EMOJI).orEmpty())) }
                textField(Texts.card_name(), card.name, MAX_NAME, wrong = state.tried && card.name.isBlank()) { change(card.copy(name = it)) }
                if (cards.size > Editions.MIN_CARDS) tool(Icons.delete_outline, Texts.delete_named(name)) { change(draft.copy(cards = draft.cards - card)) }
            }
            // Behind the others of its kind, where it is shown too.
            button("pill", Texts.add_card(), Icons.plus, key = "add") {
                val at = draft.cards.indexOfLast { it.category == category } + 1
                change(draft.copy(cards = draft.cards.toMutableList().apply { add(at, Editions.newCard(draft, category)) }))
            }
        }
        if (state.tried) for (problem in problems) problem(
            when (problem) {
                EditionProblem.NO_NAME -> Texts.edition_no_name()
                EditionProblem.CARD_WITHOUT_NAME -> Texts.card_without_name()
                EditionProblem.CARD_TWICE -> Texts.card_twice()
                EditionProblem.TOO_FEW_CARDS -> Texts.too_few_cards()
            },
        )
    }
}

/** Asks for the symbol of a card: one of the app, any emoji, or none. A tap on one is the answer. */
fun Node.symbolSheet(app: App, asked: Sheet.Symbol) {
    val state = app.editing ?: return
    val card = state.draft.cards.firstOrNull { it.key == asked.card } ?: return
    fun choose(symbol: String?) {
        state.draft = state.draft.copy(cards = state.draft.cards.map { if (it.key == card.key) card.copy(symbol = symbol) else it })
        app.closeSheet()
    }
    fun done() { if (asked.typed.isNotEmpty()) choose(Symbols.EMOJI + asked.typed) }
    sheet(Texts.symbol_for(card.name.ifBlank { Texts.card_name() }), app::closeSheet, "symbol", footer = {
        button("pill", Texts.no_symbol()) { choose(null) }
        button("pill primary", Texts.save(), build = { this["disabled"] = asked.typed.isEmpty() }, onTap = ::done)
    }) {
        el("div", "chips") { for (icon in cardIcons) tool(icon.path, icon.label, card.symbol == Symbols.MDI + icon.name) { choose(Symbols.MDI + icon.name) } }
        textField(Texts.own_emoji(), asked.typed, build = { onEnter(::done) }) { app.open(asked.copy(typed = firstSigns(it, 1))) }
    }
}
