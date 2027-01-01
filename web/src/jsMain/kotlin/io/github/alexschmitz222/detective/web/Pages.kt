// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.player
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.HTMLAnchorElement
import org.w3c.dom.HTMLInputElement
import org.w3c.dom.url.URL
import org.w3c.files.Blob
import org.w3c.files.BlobPropertyBag

private const val REPOSITORY = "https://github.com/AlexSchmitz222/detective-clues"
private const val BACKUP_NAME = "detective-clues-backup.json"

/** Everything on the screen: the open page, what lies over it, and what was just done. */
fun App.page(): List<Node> {
    val game = current
    val at = route
    return listOfNotNull(
        // Each page has its own key, so that nothing of the one before is taken over.
        node("main", "page", key = at.address) {
            when {
                at == Route.New -> setupPage(this@page, null)
                at == Route.Settings -> settingsPage(this@page)
                at is Route.Play && game != null -> gamePage(this@page, game)
                at is Route.Setup && game != null -> setupPage(this@page, game)
                else -> gamesPage(this@page)
            }
        },
        node("div", "notes") {
            this["role"] = "status"
            note?.let { note ->
                el("div", "note") {
                    el("span", text = note.text)
                    if (note.label != null) button("text-button", note.label) { dismissNote(); note.action(); draw() }
                }
            }
        },
        sheet?.let { sheetNode(it, game) },
    )
}

fun App.title(): String = when (route) {
    Route.New -> Texts.new_game()
    Route.Settings -> Texts.settings()
    else -> null
}.let { if (it == null) APP_NAME else "$it – $APP_NAME" }

const val APP_NAME = "Detective Clues"

/** What lies over the page as a whole. */
private fun App.sheetNode(sheet: Sheet, game: io.github.alexschmitz222.detective.core.Game?): Node? {
    val around = node("div")
    when (sheet) {
        Sheet.NotSaved -> around.sheet(Texts.save_failed(), ::closeSheet, "not-saved", footer = { button("pill primary", Texts.ok()) { closeSheet() } }) {
            el("p", text = Texts.save_failed_text())
        }
        is Sheet.Delete -> around.sheet(Texts.delete_game(), ::closeSheet, "delete", footer = {
            button("pill", Texts.cancel()) { closeSheet() }
            button("pill danger", Texts.delete(), Icons.delete_outline) { delete(sheet.game) }
        }) { el("p", text = Texts.delete_game_text()) }
        is Sheet.PlayerMenu -> around.playerMenu(this, sheet.id)
        else -> if (game != null) around.gameSheet(this, game, sheet)
    }
    return around.children.firstOrNull()
}

/** The first page: all games, and the way to a new one. */
private fun Node.gamesPage(app: App) {
    header(APP_NAME, null) { tool(Icons.cog_outline, Texts.settings()) { app.open(Route.Settings) } }
    el("div", "scroll list") {
        installRow(app)
        if (app.games.isEmpty()) empty(Icons.cards_outline, Texts.no_games())
        for (stored in app.games) when (stored) {
            is Readable -> {
                val game = stored.game
                val names = game.players.joinToString { it.name }
                val date = formatDate(game.created)
                val winner = game.winner
                val state = when {
                    !game.finished -> date
                    winner == null -> Texts.finished_on(date)
                    winner == game.me -> Texts.won_by_me(date)
                    else -> Texts.won_by(date, game.player(winner).name)
                }
                row(words(names), below = listOf(state), key = game.id, onTap = { app.open(Route.Play(game.id)) }) {
                    tool(Icons.delete_outline, Texts.delete_game_of(names)) { app.open(Sheet.Delete(game.id)) }
                }
            }
            is Unreadable -> row(
                words(Texts.unreadable()), below = listOf(if (stored.newer) Texts.unreadable_newer() else Texts.unreadable_damaged()),
                icon = Icons.alert_outline, key = stored.id,
            ) { tool(Icons.delete_outline, Texts.delete_unreadable()) { app.open(Sheet.Delete(stored.id)) } }
        }
    }
    el("footer", "foot") { button("pill primary", Texts.new_game(), Icons.plus) { app.open(Route.New) } }
}

/** How to get the app onto the home screen, as long as it is not there. */
private fun Node.installRow(app: App) {
    if (app.installDismissed || Install.installed) return
    val prompt = Install.prompt
    if (prompt == null && !Install.apple) return
    row(
        words(Texts.web_install()), below = listOf(if (prompt != null) Texts.web_install_text() else Texts.web_install_ios()), icon = Icons.import, key = "install",
        onTap = prompt?.let { { it(); Install.prompt = null; app.draw() } },
    ) { tool(Icons.close_thick, Texts.web_dismiss()) { app.dismissInstall() } }
}

private fun Node.settingsPage(app: App) {
    header(Texts.settings(), app::back)
    el("div", "scroll") {
        choice(Texts.theme(), listOf(Theme.SYSTEM to Texts.by_system(), Theme.LIGHT to Texts.theme_light(), Theme.DARK to Texts.theme_dark()), app.theme, app::look)
        choice(
            Texts.language(), listOf(null to Texts.by_system(), Language.GERMAN to Texts.language_de(), Language.ENGLISH to Texts.language_en()),
            app.chosenLanguage, app::speak,
        )
        el("section", "group") {
            el("h2", text = Texts.backup())
            el("p", text = Texts.web_storage())
            if (app.games.any { it is Unreadable } || app.libraryUnreadable) el("p", text = Texts.export_unreadable())
            button("pill", Texts.export_button(), Icons.export) { download(BACKUP_NAME, app.backup()) }
            el("p", text = Texts.import_text())
            if (app.libraryUnreadable) el("p", text = Texts.library_unreadable())
            else el("label", "pill") {
                icon(Icons.import)
                el("span", text = Texts.import_button())
                el("input", "file") {
                    this["type"] = "file"
                    this["accept"] = ".json,application/json"
                    on("change") { event -> chosen(event.target as HTMLInputElement, app::import) }
                }
            }
            app.outcome?.let { outcome ->
                el("p", "outcome") {
                    this["role"] = "status"
                    icon(if (outcome.good) Icons.check_circle_outline else Icons.alert_outline)
                    el("span", text = outcome.text)
                }
            }
            el("p", "small", Texts.web_own_marks())
        }
        el("section", "group") {
            el("h2", text = Texts.about())
            el("p", text = Texts.version_about(VERSION))
            link(Texts.report_problem(), "$REPOSITORY/issues/new")
            for ((title, text) in listOf(
                APP_NAME to Texts.licence_app(), Texts.licence_icons_title() to Texts.licence_icons(), Texts.licence_libraries_title() to Texts.web_licence_libraries(),
            )) {
                el("h3", text = title)
                el("p", "small", text)
            }
        }
    }
}

private fun Node.link(text: String, to: String) = el("a", "pill") {
    this["href"] = to
    this["target"] = "_blank"
    this["rel"] = "noopener noreferrer"
    icon(Icons.open_in_new)
    el("span", text = text)
}

/** Gives the user a file; where it goes is up to the browser. */
private fun download(name: String, text: String) {
    val address = URL.createObjectURL(Blob(arrayOf<dynamic>(text), BlobPropertyBag(type = "application/json")))
    val link = document.createElement("a") as HTMLAnchorElement
    link.href = address
    link.download = name
    document.body?.append(link)
    link.click()
    link.remove()
    // The browser may only begin to read it after this.
    window.setTimeout({ URL.revokeObjectURL(address) }, 60_000)
}

/** The text of the file that was chosen. The same one can be chosen again afterwards. */
private fun chosen(input: HTMLInputElement, onText: (String) -> Unit) {
    val file = input.files?.item(0) ?: return
    // Not readable is the same as no backup: the empty text says so.
    file.asDynamic().text().then({ text: String -> onText(text) }, { onText("") })
    input.value = ""
}
