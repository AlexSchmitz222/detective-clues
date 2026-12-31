// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.Card
import io.github.alexschmitz222.detective.core.Editions
import io.github.alexschmitz222.detective.core.Symbols
import kotlin.js.Date
import org.w3c.dom.Element
import org.w3c.dom.HTMLDialogElement
import org.w3c.dom.HTMLInputElement

// The building blocks of all pages. How they look is in style.css.

/** Only to look at: what it means stands beside it or on the button around it. */
fun Node.icon(path: String, look: String = "icon") = el("svg", look) {
    this["viewBox"] = "0 0 24 24"
    this["aria-hidden"] = "true"
    el("path") { this["d"] = path }
}

fun Node.button(look: String, text: String?, icon: String? = null, key: String? = null, build: Node.() -> Unit = {}, onTap: () -> Unit) =
    el("button", look, key = key) {
        this["type"] = "button"
        if (icon != null) icon(icon)
        if (text != null) el("span", text = text)
        build()
        on("click") { onTap() }
    }

/** A button that is only a symbol; [says] is its name. */
fun Node.tool(icon: String, says: String, pressed: Boolean? = null, onTap: () -> Unit) = button(
    "tool", null, icon, build = { this["aria-label"] = says; this["title"] = says; this["aria-pressed"] = pressed?.toString() }, onTap = onTap,
)

fun Node.header(title: String, onBack: (() -> Unit)?, tools: Node.() -> Unit = {}) = el("header", "head") {
    if (onBack != null) tool(Icons.arrow_left, Texts.back(), onTap = onBack)
    el("h1", text = title) { this["tabindex"] = "-1" }
    tools()
}

/** A row with a title, an optional line above and lines below it. With [onTap] all of it is a button. */
fun Node.row(
    title: Node.() -> Unit, above: String? = null, below: List<String> = emptyList(), icon: String? = null, key: String? = null,
    onTap: (() -> Unit)? = null, end: Node.() -> Unit = {},
) = el("div", "row", key = key) {
    el(if (onTap == null) "div" else "button", "row-main") {
        if (onTap != null) { this["type"] = "button"; on("click") { onTap() } }
        if (icon != null) icon(icon)
        el("span", "row-text") {
            if (above != null) el("span", "small", above)
            el("span", "row-title", build = title)
            for (line in below) el("span", "small", line)
        }
    }
    end()
}

fun words(text: String): Node.() -> Unit = { el("span", text = text) }

/** A choice among others that shows with a tick, not only with its colour, that it is [selected]. */
fun Node.chip(text: String, selected: Boolean, key: String? = null, sign: (Node.() -> Unit)? = null, onTap: () -> Unit) = el("button", "chip", key = key) {
    this["type"] = "button"
    this["aria-pressed"] = selected.toString()
    if (selected) icon(Icons.check_bold, "icon small-icon") else sign?.invoke(this)
    el("span", text = text)
    on("click") { onTap() }
}

fun Node.cardChip(card: Card, selected: Boolean, onTap: () -> Unit) =
    chip(card.name, selected, card.key, if (card.symbol == null && Editions.tint(card) == null) null else ({ cardSign(card) }), onTap)

/** The colour or symbol of a card, only beside its name. */
fun Node.cardSign(card: Card) {
    val symbol = card.symbol
    val tint = Editions.tint(card)
    when {
        symbol != null && symbol.startsWith(Symbols.EMOJI) -> el("span", "emoji", symbol.removePrefix(Symbols.EMOJI)) { this["aria-hidden"] = "true" }
        symbol != null -> cardIcon(symbol)?.let { icon(it, "icon small-icon") }
        tint != null -> el("span", "dot tint-${tint.name.lowercase()}")
    }
}

/** The outline of a stored symbol. One that this version does not know is left out. */
private fun cardIcon(symbol: String): String? = when (symbol.removePrefix(Symbols.MDI)) {
    "pistol" -> Icons.pistol
    "knife-military" -> Icons.knife_military
    "lasso" -> Icons.lasso
    "candelabra" -> Icons.candelabra
    "pipe-wrench" -> Icons.pipe_wrench
    "pipe" -> Icons.pipe
    "knife" -> Icons.knife
    "baseball-bat" -> Icons.baseball_bat
    "axe" -> Icons.axe
    "dumbbell" -> Icons.dumbbell
    "trophy-outline" -> Icons.trophy_outline
    "bottle-tonic-skull-outline" -> Icons.bottle_tonic_skull_outline
    "stove" -> Icons.stove
    "piano" -> Icons.piano
    "greenhouse" -> Icons.greenhouse
    "silverware-fork-knife" -> Icons.silverware_fork_knife
    "billiards" -> Icons.billiards
    "bookshelf" -> Icons.bookshelf
    "sofa" -> Icons.sofa
    "door-open" -> Icons.door_open
    "desk" -> Icons.desk
    "grill" -> Icons.grill
    "hot-tub" -> Icons.hot_tub
    "theater" -> Icons.theater
    "bed-outline" -> Icons.bed_outline
    "telescope" -> Icons.telescope
    "home-outline" -> Icons.home_outline
    "account-outline" -> Icons.account_outline
    else -> null
}

/** A group of choices with a heading. */
fun Node.group(title: String, look: String = "chips", content: Node.() -> Unit) = el("section", "group", key = title) {
    el("h3", text = title)
    el("div", look, build = content)
}

/** One of a few, all in sight. */
fun <T> Node.choice(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) = el("fieldset", "group") {
    el("legend", text = title)
    el("div", "options") {
        for ((option, label) in options) el("label", "option") {
            el("input") {
                this["type"] = "radio"
                this["name"] = title
                this["checked"] = option == selected
                on("change") { onSelect(option) }
            }
            el("span", text = label)
        }
    }
}

fun Node.switch(title: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) = el("label", "row switch") {
    el("span", "row-text") {
        el("span", "row-title", title)
        el("span", "small", hint)
    }
    el("input") {
        this["type"] = "checkbox"
        this["role"] = "switch"
        this["checked"] = checked
        on("change") { onChange((it.target as HTMLInputElement).checked) }
    }
}

fun Node.empty(icon: String, text: String) = el("div", "empty") {
    icon(icon, "icon big-icon")
    el("p", text = text)
}

/** Read out as soon as it appears. */
fun Node.problem(text: String) = el("p", "problem", text) { this["role"] = "alert" }

/** What lies over the page: closed with Escape, "back" on Android, a tap beside it, or its button. [footer] is always in sight. */
fun Node.sheet(title: String, onClose: () -> Unit, key: String, footer: (Node.() -> Unit)? = null, content: Node.() -> Unit) = el("dialog", "sheet", key = key) {
    this["aria-label"] = title
    on("cancel") { it.preventDefault(); onClose() }
    // The dialog itself is only hit beside its content.
    on("click") { if (it.target === it.currentTarget) onClose() }
    onShow = { (it as HTMLDialogElement).showModal() }
    el("div", "sheet-in") {
        el("header", "head") {
            el("h2", text = title)
            tool(Icons.close_thick, Texts.close(), onTap = onClose)
        }
        el("div", "sheet-body", build = content)
        if (footer != null) el("footer", "sheet-foot", build = footer)
    }
}

/** Remembers how far this element is scrolled, also while it is not on the screen. */
fun Node.keepScroll(app: App, name: String) {
    on("scroll") { event -> (event.target as Element).let { app.scrolled[name] = it.scrollLeft to it.scrollTop } }
    onShow = { element -> app.scrolled[name]?.let { (left, top) -> element.scrollLeft = left; element.scrollTop = top } }
}

/** Day and time in the language of the app. */
fun formatDate(millis: Long): String =
    Date(millis.toDouble()).asDynamic().toLocaleString(language.tag, js("({day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit'})")).unsafeCast<String>()
