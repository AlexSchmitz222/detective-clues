// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.Standings
import io.github.alexschmitz222.detective.core.player

/** Everything on the screen: the open page, what lies over it, and what was just done. */
fun App.page(): List<Node> {
    val game = current
    val tour = tour
    val guide = guide
    return listOfNotNull(
        // Each page has its own key, so that nothing of the one before is taken over.
        if (tour != null) node("main", "page", key = "tour") { introduction(this@page, tour) }
        else if (guide != null) node("main", "page", key = "guide") { guidePage(this@page, guide) }
        else node("main", "page", key = route.address) { content(this@page, game) },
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

private fun Node.content(app: App, game: Game?) {
    when (val at = app.route) {
        Route.Games, Route.Introduction, Route.Guide -> gamesPage(app)
        Route.New -> setupPage(app, null)
        Route.Wins -> winsPage(app)
        Route.Settings -> settingsPage(app)
        Route.Look -> lookPage(app)
        Route.AtTheTable -> atTheTablePage(app)
        Route.Angle -> anglePage(app)
        Route.Marks -> marksPage(app)
        Route.Editions -> editionsPage(app)
        Route.Effects -> effectsPage(app)
        Route.About -> aboutPage(app)
        Route.Backup -> backupPage(app)
        Route.Licences -> licencesPage(app)
        Route.News -> newsPage(app)
        is Route.Edit -> app.library.edition(at.key)?.let { editionPage(app, it) } ?: editionsPage(app)
        is Route.Play -> if (game != null) gamePage(app, game) else gamesPage(app)
        is Route.Setup -> if (game != null) setupPage(app, game) else gamesPage(app)
        is Route.Replay -> if (game != null) replayPage(app, game, at.step) else gamesPage(app)
    }
}

/** What the tab of the browser says. */
fun App.title(): String = when (route) {
    Route.New -> Texts.new_game()
    Route.Wins -> Texts.wins()
    Route.Settings -> Texts.settings()
    Route.Look -> Texts.look_and_language()
    Route.AtTheTable -> Texts.at_the_table()
    Route.Angle -> Texts.hide_angle()
    Route.Marks -> Texts.own_marks()
    Route.Editions -> Texts.editions()
    is Route.Edit -> Texts.own_edition()
    Route.Effects -> Texts.effects()
    Route.About -> Texts.about()
    Route.Backup -> Texts.backup()
    Route.Licences -> Texts.licences()
    Route.News -> Texts.changes()
    Route.Introduction -> Texts.introduction()
    Route.Guide -> Texts.guide()
    is Route.Replay -> Texts.replay()
    Route.Games, is Route.Play, is Route.Setup -> null
}.let { if (it == null) APP_NAME else "$it – $APP_NAME" }

const val APP_NAME = "Detective Clues"

/** What lies over the page as a whole. */
private fun App.sheetNode(sheet: Sheet, game: Game?): Node? {
    val around = node("div")
    when (sheet) {
        Sheet.NotSaved -> around.sheet(Texts.save_failed(), ::closeSheet, "not-saved", footer = { button("pill primary", Texts.ok()) { closeSheet() } }) {
            el("p", text = Texts.save_failed_text())
        }
        is Sheet.Ask -> around.sheet(sheet.title, ::closeSheet, "ask", footer = {
            button("pill", Texts.cancel()) { closeSheet() }
            button("pill danger", sheet.yes) { closeSheet(); sheet.onYes() }
        }) { el("p", text = sheet.text) }
        is Sheet.EditMark -> around.markEditor(this, sheet)
        is Sheet.Symbol -> around.symbolSheet(this, sheet)
        Sheet.Photo -> setup?.let { state -> around.photoSheet(this) { closeSheet(); state.choose(it); draw() } }
        else -> if (game != null) around.gameSheet(this, game, sheet)
    }
    return around.children.firstOrNull()
}

/** The first page: all games, and the way to a new one. */
private fun Node.gamesPage(app: App) {
    header(APP_NAME, null) {
        if (app.standings().isNotEmpty()) tool(Icons.trophy_outline, Texts.wins()) { app.open(Route.Wins) }
        tool(Icons.cog_outline, Texts.settings()) { app.open(Route.Settings) }
    }
    el("div", "scroll list") {
        installRow(app)
        if (app.games.isEmpty()) {
            empty(Icons.cards_outline, Texts.no_games())
            button("pill", Texts.guide(), Icons.play) { app.open(Route.Guide) }
        }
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
                    tool(Icons.delete_outline, Texts.delete_game_of(names)) { app.askToDelete(game.id) }
                }
            }
            is Unreadable -> row(
                words(Texts.unreadable()), below = listOf(if (stored.newer) Texts.unreadable_newer() else Texts.unreadable_damaged()),
                icon = Icons.alert_outline, key = stored.id,
            ) { tool(Icons.delete_outline, Texts.delete_unreadable()) { app.askToDelete(stored.id) } }
        }
    }
    el("footer", "foot") { button("pill primary", Texts.new_game(), Icons.plus) { app.open(Route.New) } }
}

private fun App.standings() = Standings.of(games.mapNotNull { (it as? Readable)?.game })

/** Who has won how often, the best first. */
private fun Node.winsPage(app: App) = subPage(app, Texts.wins()) {
    val standings = app.standings()
    if (standings.isEmpty()) empty(Icons.trophy_outline, Texts.wins_empty())
    el("div", "scroll-list") {
        for (one in standings) el("div", "row row-main", key = one.name) {
            el("span", "place", "${one.place}.") { this["role"] = "img"; this["aria-label"] = Texts.wins_place(one.place) }
            el("span", "row-text") {
                el("span", "row-title", one.name)
                el("span", "small", Texts.wins_count(one.won, one.played))
            }
            if (one.place == 1) icon(Icons.trophy_outline, "icon winner")
        }
    }
}

private fun App.askToDelete(id: String) = ask(Texts.delete_game(), Texts.delete_game_text(), Texts.delete()) { delete(id) }

/** How to get the app onto the home screen, as long as it is not there. */
private fun Node.installRow(app: App) {
    if (app.settings.installDismissed || Install.installed) return
    val prompt = Install.prompt
    if (prompt == null && !Install.apple) return
    row(
        words(Texts.web_install()), below = listOf(if (prompt != null) Texts.web_install_text() else Texts.web_install_ios()), icon = Icons.import, key = "install",
        onTap = prompt?.let { { it(); Install.prompt = null; app.draw() } },
    ) { tool(Icons.close_thick, Texts.web_dismiss()) { app.set { installDismissed = true } } }
}
