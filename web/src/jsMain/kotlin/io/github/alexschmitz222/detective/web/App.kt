// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.Backup
import io.github.alexschmitz222.detective.core.BackupJson
import io.github.alexschmitz222.detective.core.Cell
import io.github.alexschmitz222.detective.core.Deduction
import io.github.alexschmitz222.detective.core.EntryDraft
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.JsonException
import io.github.alexschmitz222.detective.core.Library
import io.github.alexschmitz222.detective.core.NewerVersionException
import io.github.alexschmitz222.detective.core.NoteSheet
import io.github.alexschmitz222.detective.core.mergeInto
import io.github.alexschmitz222.detective.core.record
import kotlin.js.Date
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.HTMLElement
import org.w3c.dom.events.Event

/** [id] is stored, never change it. */
enum class Theme(val id: String?) { SYSTEM(null), LIGHT("light"), DARK("dark") }

/** What lies over a page. There is only one at a time. */
sealed interface Sheet {
    data object Entry : Sheet
    data object Menu : Sheet
    data object Help : Sheet
    data object Finish : Sheet
    data class PlayerMenu(val id: Int) : Sheet
    data class Why(val cell: Cell) : Sheet
    data class Marking(val cell: Cell) : Sheet
    data class MoreCards(val chosen: Set<Int> = emptySet()) : Sheet
    data class Delete(val game: String) : Sheet
    data object NotSaved : Sheet
}

/** Something that was done, with one [action] that can still be taken. */
class Note(val text: String, val label: String? = null, val action: () -> Unit = {})

/** What came of an export or import. */
class Outcome(val good: Boolean, val text: String)

private const val NOTE_MILLIS = 8000

/** All that is on the screen, and all that can be done. Every change ends with [draw]. */
class App(private val store: Store, private val root: HTMLElement) {
    var route: Route = Route.of(window.location.hash)
        private set
    var games: List<Stored> = store.games()
        private set
    private val read = store.library()
    var library: Library = read ?: Library()
        private set
    val libraryUnreadable = read == null

    var sheet: Sheet? = null
        private set
    var note: Note? = null
        private set
    private var noteTimer = 0
    var outcome: Outcome? = null

    /** The entry that is being filled in. Kept when its sheet is closed by accident. */
    var draft: EntryDraft? = null

    /** 0: the table, 1: the history. */
    var tab = 0
    var setup: SetupState? = null

    /** How far each part of a page was scrolled. */
    val scrolled = mutableMapOf<String, Pair<Double, Double>>()

    var hidden: Boolean = store.setting(HIDDEN) == "true"
        private set
    var theme: Theme = Theme.entries.firstOrNull { it.id == store.setting(THEME) } ?: Theme.SYSTEM
        private set

    /** Null: the one of the browser. */
    var chosenLanguage: Language? = Language.entries.firstOrNull { it.tag == store.setting(LANGUAGE) }
        private set

    /** The user does not want to be told how to install the app. */
    var installDismissed: Boolean = store.setting(INSTALL_DISMISSED) == "true"
        private set

    fun start() {
        window.addEventListener("popstate", { follow() })
        // Another tab has changed something.
        window.addEventListener("storage", { games = store.games(); draw() })
        val last = store.setting(LAST_GAME)
        if (window.location.hash.isEmpty() && last != null && game(last)?.finished == false) {
            // Opened again in the middle of a game: go on there, with the list of games behind it.
            window.history.replaceState(state(0), "", Route.Games.address)
            window.history.pushState(state(1), "", Route.Play(last).address)
            route = Route.Play(last)
        } else window.history.replaceState(state(depth()), "", route.address)
        applyLook()
        draw()
    }

    fun draw() {
        document.title = title()
        show(root, page())
        Screen.keepOn(route is Route.Play && current != null)
    }

    // Pages

    private fun state(depth: Int): Any = js("({depth: depth})").unsafeCast<Any>()

    /** How many pages of the app lie behind this one. */
    private fun depth(): Int = window.history.state.asDynamic()?.depth.unsafeCast<Int?>() ?: 0

    fun open(to: Route) {
        window.history.pushState(state(depth() + 1), "", to.address)
        follow()
    }

    /** In place of the page that is open: "back" does not lead there again. */
    fun replace(to: Route) {
        window.history.replaceState(state(depth()), "", to.address)
        follow()
    }

    fun back() {
        if (depth() > 0) window.history.back() else replace(route.parent ?: Route.Games)
    }

    private fun follow() {
        val before = route
        route = Route.of(window.location.hash)
        if (route == before) return
        sheet = null
        outcome = null
        // Whoever leaves a game for the list has finished with it; from its other pages one comes back to where one was.
        if (route == Route.Games || route == Route.New) {
            draft = null
            dismissNote()
            tab = 0
            scrolled.clear()
        }
        if (route != Route.New && route !is Route.Setup) setup = null
        (route as? Route.Play)?.let { store.set(LAST_GAME, it.id) }
        if (route == Route.Games) store.set(LAST_GAME, null)
        draw()
        // So that a screen reader begins with the new page.
        root.querySelector("h1")?.asDynamic()?.focus(js("({preventScroll: true})"))
    }

    fun open(what: Sheet) { sheet = what; draw() }

    fun closeSheet() { sheet = null; draw() }

    fun tell(what: Note) {
        window.clearTimeout(noteTimer)
        note = what
        noteTimer = window.setTimeout({ note = null; draw() }, NOTE_MILLIS)
        draw()
    }

    fun dismissNote() {
        window.clearTimeout(noteTimer)
        note = null
    }

    // Games

    fun game(id: String): Game? = games.firstNotNullOfOrNull { stored -> (stored as? Readable)?.game?.takeIf { it.id == id } }

    /** The game of this page. */
    val current: Game? get() = when (val at = route) {
        is Route.Play -> game(at.id)
        is Route.Setup -> game(at.id)
        else -> null
    }

    fun save(game: Game) {
        val stored = Readable(game(game.id)?.record(game, now()) ?: game)
        games = if (games.any { it.id == game.id }) games.map { if (it.id == game.id) stored else it } else listOf(stored) + games
        if (!store.save(stored.game)) sheet = Sheet.NotSaved
        draw()
    }

    fun delete(id: String) {
        store.delete(id)
        games = games.filter { it.id != id }
        closeSheet()
    }

    private var solved: Pair<Game, Deduction.Result>? = null

    /** What follows from the notes, if the [game] is to be combined. */
    fun deduction(game: Game): Deduction.Result? {
        if (!game.combine) return null
        solved?.let { (of, result) -> if (of === game) return result }
        return Deduction.solve(game).also { solved = game to it }
    }

    fun noteSheet(game: Game) = NoteSheet(game, deduction(game)?.cells.orEmpty())

    // Settings

    fun hide(hide: Boolean) {
        hidden = hide
        store.set(HIDDEN, hide.toString())
        // An open sheet can show notes too. The one for an entry stays: it hides what it knows.
        if (hide && sheet != Sheet.Entry) sheet = null
        draw()
    }

    fun look(chosen: Theme) {
        theme = chosen
        store.set(THEME, chosen.id)
        applyLook()
        draw()
    }

    fun speak(chosen: Language?) {
        chosenLanguage = chosen
        store.set(LANGUAGE, chosen?.tag)
        applyLook()
        draw()
    }

    fun dismissInstall() {
        installDismissed = true
        store.set(INSTALL_DISMISSED, "true")
        draw()
    }

    private fun applyLook() {
        language = chosenLanguage ?: if (window.navigator.language.startsWith("de")) Language.GERMAN else Language.ENGLISH
        val html = document.documentElement ?: return
        html.setAttribute("lang", language.tag)
        val id = theme.id
        if (id == null) html.removeAttribute("data-theme") else html.setAttribute("data-theme", id)
    }

    // Backup

    fun backup(): String = BackupJson.write(Backup(games.mapNotNull { (it as? Readable)?.game }, library))

    fun import(text: String) {
        outcome = try {
            val merged = BackupJson.read(text).mergeInto(games.mapNotNull { (it as? Readable)?.game }, library)
            // Only what is really stored is counted as imported.
            val whole = merged.library == library || store.save(merged.library).also { if (it) library = merged.library }
            val saved = if (whole) merged.added.filter(store::save) else emptyList()
            games = store.games()
            if (whole && saved.size == merged.added.size) Outcome(
                true, listOfNotNull(Texts.import_added(saved.size), if (merged.known > 0) Texts.import_known(merged.known) else null).joinToString(" "),
            ) else Outcome(false, Texts.save_failed())
        } catch (e: NewerVersionException) {
            Outcome(false, Texts.import_newer())
        } catch (e: JsonException) {
            Outcome(false, Texts.import_foreign())
        }
        draw()
    }

    /** The names of the settings are stored, never change them. */
    private companion object {
        const val HIDDEN = "hidden"
        const val THEME = "theme"
        const val LANGUAGE = "language"
        const val LAST_GAME = "last_game"
        const val INSTALL_DISMISSED = "install_dismissed"
    }
}

fun now(): Long = Date.now().toLong()

fun Event.stop() { preventDefault(); stopPropagation() }
