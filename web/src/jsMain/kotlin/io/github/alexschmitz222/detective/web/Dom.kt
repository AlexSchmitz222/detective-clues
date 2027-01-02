// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import kotlinx.browser.document
import org.w3c.dom.Element
import org.w3c.dom.HTMLDialogElement
import org.w3c.dom.asList
import org.w3c.dom.events.Event

/**
 * An element as it should be. Pages are written anew with every change, and [show] changes only what is different on the screen:
 * the keyboard focus, how far something was scrolled and what is being typed stay. [key] tells which one it is among its neighbours.
 */
class Node(val tag: String, val key: String?) {
    val attributes = linkedMapOf<String, String>()
    val listeners = linkedMapOf<String, (Event) -> Unit>()
    val children = mutableListOf<Node>()
    var text: String? = null

    /** How far down it is moved from its place, in pixels, while it is being dragged. */
    var shift = 0.0

    /** Called once, when the element has come onto the screen. */
    var onShow: ((Element) -> Unit)? = null

    /** Null leaves the attribute out. */
    operator fun set(name: String, value: String?) {
        if (value != null) attributes[name] = value
    }

    operator fun set(name: String, value: Boolean) = set(name, if (value) "" else null)

    fun on(event: String, action: (Event) -> Unit) {
        listeners[event] = action
    }

    fun el(tag: String, look: String? = null, text: String? = null, key: String? = null, build: Node.() -> Unit = {}) {
        children += node(tag, look, text, key, build)
    }
}

/** [look]: the classes in style.css. */
fun node(tag: String, look: String? = null, text: String? = null, key: String? = null, build: Node.() -> Unit = {}): Node =
    Node(tag, key).also { it.set("class", look); it.text = text }.apply(build)

private const val SVG = "http://www.w3.org/2000/svg"

/** Makes what is in [parent] look like the [nodes]. */
fun show(parent: Element, nodes: List<Node>) {
    val left = parent.children.asList().toMutableList()
    nodes.forEachIndexed { index, node ->
        val known = left.firstOrNull { it.asDynamic().nodeKey == node.key && it.tagName.lowercase() == node.tag }
        val element = known ?: create(node)
        left -= element
        val there = parent.children.item(index)
        if (there !== element) parent.insertBefore(element, there)
        update(element, node)
        if (known == null) node.onShow?.invoke(element)
    }
    for (element in left) {
        // Closed first, so that the browser gives the focus back to where it was.
        if (element is HTMLDialogElement && element.open) element.close()
        element.remove()
    }
}

private fun create(node: Node): Element {
    val element = if (node.tag == "svg" || node.tag == "path") document.createElementNS(SVG, node.tag) else document.createElement(node.tag)
    element.asDynamic().nodeKey = node.key
    return element
}

private fun update(element: Element, node: Node) {
    // The browser opens a dialog by itself, and the place of the finger in the guide is set by script.
    for (name in element.getAttributeNames()) if (name !in node.attributes && name != "open" && name != "style") element.removeAttribute(name)
    for ((name, value) in node.attributes) if (element.getAttribute(name) != value) element.setAttribute(name, value)
    // By script: the rules in index.html forbid styles in attributes.
    val transform = if (node.shift == 0.0) "" else "translateY(${node.shift}px)"
    if (element.asDynamic().style.transform != transform) element.asDynamic().style.transform = transform
    // What the user typed or chose is a property; the attributes are only where it began.
    if (node.tag == "input") {
        if ("value" in node.attributes && element.asDynamic().value != node.attributes["value"]) element.asDynamic().value = node.attributes["value"]
        element.asDynamic().checked = "checked" in node.attributes
    }
    val listening = element.asDynamic()
    if (listening.actions == null) listening.actions = js("({})")
    for (event in js("Object").keys(listening.actions).unsafeCast<Array<String>>()) if (event !in node.listeners) listening.actions[event] = null
    for ((event, action) in node.listeners) {
        if (listening.actions[event] === undefined) element.addEventListener(event, { (listening.actions[event].unsafeCast<((Event) -> Unit)?>())?.invoke(it) })
        listening.actions[event] = action
    }
    val text = node.text
    // A symbol that is no longer there has no text that would tell.
    if (node.children.isEmpty()) { if (element.childElementCount > 0 || element.textContent != text.orEmpty()) element.textContent = text.orEmpty() }
    else {
        check(text == null) { "${node.tag} has a text and elements" }
        // It was one with a text before.
        if (element.childElementCount == 0) element.textContent = ""
        show(element, node.children)
    }
}
