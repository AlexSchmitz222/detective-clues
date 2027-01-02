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

/** Leads to another page, or with [to] out of the app. */
fun Node.linkRow(icon: String, title: String, hint: String? = null, to: String? = null, onTap: () -> Unit = {}) = el(if (to == null) "button" else "a", "row row-main", key = title) {
    if (to == null) { this["type"] = "button"; on("click") { onTap() } }
    else { this["href"] = to; this["target"] = "_blank"; this["rel"] = "noopener noreferrer" }
    icon(icon)
    el("span", "row-text") {
        el("span", "row-title", title)
        if (hint != null) el("span", "small", hint)
    }
    icon(Icons.chevron_right)
}

/** A page with a title whose [content] scrolls. [foot] is always in sight. */
fun Node.subPage(app: App, title: String, foot: (Node.() -> Unit)? = null, content: Node.() -> Unit) {
    header(title, app::back)
    el("div", "scroll") {
        keepScroll(app, app.route.address)
        content()
    }
    if (foot != null) el("footer", "foot", build = foot)
}

fun Node.section(title: String, content: Node.() -> Unit) = el("section", "group", key = title) {
    el("h2", text = title)
    content()
}

fun words(text: String): Node.() -> Unit = { el("span", text = text) }

/** A choice among others that shows with a tick, not only with its colour, that it is [selected]. [aimed]: the finger of the guide points at it. */
fun Node.chip(text: String, selected: Boolean, key: String? = null, aimed: Boolean = false, sign: (Node.() -> Unit)? = null, onTap: () -> Unit) = el("button", "chip", key = key) {
    if (aimed) this["data-aim"] = ""
    this["type"] = "button"
    this["aria-pressed"] = selected.toString()
    if (selected) icon(Icons.check_bold, "icon small-icon") else sign?.invoke(this)
    el("span", text = text)
    on("click") { onTap() }
}

fun Node.cardChip(card: Card, selected: Boolean, aimed: Boolean = false, onTap: () -> Unit) =
    chip(card.name, selected, card.key, aimed, if (card.symbol == null && Editions.tint(card) == null) null else ({ cardSign(card) }), onTap)

/** The colour or symbol of a card, only beside its name. */
fun Node.cardSign(card: Card) {
    val symbol = card.symbol
    val tint = Editions.tint(card)
    when {
        symbol != null && symbol.startsWith(Symbols.EMOJI) -> el("span", "emoji", symbol.removePrefix(Symbols.EMOJI)) { this["aria-hidden"] = "true" }
        symbol != null -> cardIcons.firstOrNull { Symbols.MDI + it.name == symbol }?.let { icon(it.path, "icon small-icon") }
        tint != null -> el("span", "dot tint-${tint.name.lowercase()}")
    }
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

fun Node.switch(icon: String, title: String, hint: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) = el("label", "row switch", key = title) {
    icon(icon)
    el("span", "row-text") {
        el("span", "row-title", title)
        el("span", "small", hint)
    }
    el("input") {
        this["type"] = "checkbox"
        this["role"] = "switch"
        this["checked"] = checked
        this["disabled"] = !enabled
        on("change") { onChange((it.target as HTMLInputElement).checked) }
    }
}

/** Stands above the switches that this device or browser cannot offer, and tells [why]. */
fun Node.unavailable(why: String) = el("div", "unavailable", key = "unavailable") {
    icon(Icons.information_outline)
    el("p") {
        el("strong", text = Texts.unavailable())
        el("span", text = why)
    }
}

/** A number out of [possible]. [says]: what it means, if the title does not tell. */
fun Node.slider(title: String, says: String?, value: Int, possible: IntRange, onChange: (Int) -> Unit) = el("input", "slider") {
    this["type"] = "range"
    this["aria-label"] = title
    this["aria-valuetext"] = says
    // The value comes last, or the browser would fit it to the limits it had before.
    this["min"] = possible.first.toString()
    this["max"] = possible.last.toString()
    this["value"] = value.toString()
    on("input") { event -> onChange((event.target as HTMLInputElement).value.toInt()) }
}

/** A field to type in, with its name above it. */
fun Node.textField(
    label: String, value: String, limit: Int? = null, id: String? = null, wrong: Boolean = false, build: Node.() -> Unit = {}, below: Node.() -> Unit = {}, onInput: (String) -> Unit,
) = el("label", "text-field") {
    el("span", "small", label)
    el("input") {
        this["id"] = id
        this["type"] = "text"
        this["value"] = value
        this["maxlength"] = limit?.toString()
        this["autocapitalize"] = "sentences"
        this["autocomplete"] = "off"
        this["aria-invalid"] = wrong.toString()
        on("input") { event -> onInput((event.target as HTMLInputElement).value) }
        build()
    }
    below()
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
