// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

/** One handgrip on the way to the home screen. [icon]: the symbol that the browser shows there. */
class Handgrip(val text: Message, val icon: String? = null)

/**
 * How a browser puts the app where the user starts their other apps. Without [steps] it asks by itself, and the app has a button for it.
 * [apart]: the app then keeps games of its own and does not know those of the website.
 */
enum class InstallWay(val title: Message, val steps: List<Handgrip> = emptyList(), val apart: Boolean = false) {
    ASKS_ON_PHONE(Texts.web_install_home),
    ASKS_ON_COMPUTER(Texts.web_install),
    FIREFOX_ON_ANDROID(
        Texts.web_install_home,
        listOf(Handgrip(Texts.web_firefox_menu, Icons.dots_vertical), Handgrip(Texts.web_firefox_add), Handgrip(Texts.web_add)),
    ),
    SAFARI_ON_IPHONE(
        Texts.web_install_ios,
        listOf(Handgrip(Texts.web_safari_share, Icons.export_variant), Handgrip(Texts.web_safari_add, Icons.plus_box_outline), Handgrip(Texts.web_add)), apart = true,
    ),
    OTHER_ON_IPHONE(
        Texts.web_install_ios,
        listOf(Handgrip(Texts.web_ios_share, Icons.export_variant), Handgrip(Texts.web_ios_add, Icons.plus_box_outline), Handgrip(Texts.web_add)), apart = true,
    ),
    SAFARI_ON_MAC(Texts.web_install_dock, listOf(Handgrip(Texts.web_mac_file), Handgrip(Texts.web_mac_add), Handgrip(Texts.web_mac_done)), apart = true);

    companion object {
        /** The first Safari on a Mac that can do it. */
        private const val MAC_SAFARI = 17

        /** They name Safari and its version too. */
        private val notSafari = Regex("CriOS|FxiOS|EdgiOS|OPT/|DuckDuckGo|Ddg/")

        /** An iPad calls itself a Mac, but has a touch screen. */
        fun isApple(agent: String, touch: Boolean) = "iPhone" in agent || "iPad" in agent || "Macintosh" in agent && touch

        /**
         * The way of the browser with this user [agent], or null if there is none that the user could be told. [asks]: it has offered to ask.
         * Browsers that could offer it and do not are left alone: there the app is installed already, or cannot be.
         */
        fun of(agent: String, touch: Boolean, asks: Boolean): InstallWay? {
            val safari = if (notSafari in agent) null else Regex("""Version/(\d+)\S* .*Safari/""").find(agent)?.groupValues?.get(1)?.toInt()
            return when {
                asks -> if ("Android" in agent) ASKS_ON_PHONE else ASKS_ON_COMPUTER
                "Android" in agent -> if ("Firefox/" in agent) FIREFOX_ON_ANDROID else null
                // Other apps that only show a website in between do not name Safari and cannot do it.
                isApple(agent, touch) -> if (safari != null) SAFARI_ON_IPHONE else if ("Safari/" in agent) OTHER_ON_IPHONE else null
                "Macintosh" in agent && safari != null && safari >= MAC_SAFARI -> SAFARI_ON_MAC
                else -> null
            }
        }
    }
}

private operator fun Regex.contains(text: String) = containsMatchIn(text)

/** Lets the browser ask, or shows how to do it by hand. */
fun App.install(way: InstallWay) = if (way.steps.isEmpty()) { Install.ask(); draw() } else open(Sheet.Installing(way))

/** On the first page, until the app is installed or the user does not want to be told any more. */
fun Node.installRow(app: App) {
    val way = Install.way
    if (way == null || app.settings.installDismissed) return
    row(words(way.title()), below = listOf(Texts.web_install_text()), icon = Icons.plus_box_outline, key = "install", onTap = { app.install(way) }) {
        tool(Icons.close_thick, Texts.web_dismiss()) { app.set { installDismissed = true } }
    }
}

/** What to do by hand, one after the other. */
fun Node.installSteps(app: App, way: InstallWay) {
    el("p", text = Texts.web_install_text())
    el("ol", "handgrips") {
        for (step in way.steps) el("li") {
            el("div") {
                el("span", text = step.text())
                step.icon?.let { icon(it) }
            }
        }
    }
    if (way.apart) {
        el("p", text = Texts.web_install_apart())
        if (app.games.isNotEmpty()) el("p", text = Texts.web_install_bring())
    }
}
