// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.HTMLElement

fun main() {
    val root = document.getElementById("app") as HTMLElement
    val broken = document.getElementById("broken") as HTMLElement
    watchErrors {
        if (broken.hidden) {
            broken.hidden = false
            show(broken, listOf(node("div", "note") {
                el("span", text = Texts.web_error())
                button("text-button", Texts.web_reload()) { window.location.reload() }
            }))
        }
    }
    val app = App(Store(BrowserShelf), root)
    Install.watch(app::draw)
    Screen.watch()
    app.start()
    settleIn()
}
