// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.Backup
import io.github.alexschmitz222.detective.core.BackupJson
import io.github.alexschmitz222.detective.core.Cell
import io.github.alexschmitz222.detective.core.ChangelogRelease
import io.github.alexschmitz222.detective.core.Deduction
import io.github.alexschmitz222.detective.core.EntryDraft
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.Help
import io.github.alexschmitz222.detective.core.JsonException
import io.github.alexschmitz222.detective.core.LayDown
import io.github.alexschmitz222.detective.core.Library
import io.github.alexschmitz222.detective.core.NewerVersionException
import io.github.alexschmitz222.detective.core.NoteSheet
import io.github.alexschmitz222.detective.core.OneOfDraft
import io.github.alexschmitz222.detective.core.covered
import io.github.alexschmitz222.detective.core.mergeInto
import io.github.alexschmitz222.detective.core.record
import kotlin.js.Date
import kotlin.math.roundToInt
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.HTMLElement

/** What lies over a page. There is only one at a time. */
sealed interface Sheet {
    /** Shows notes, so it goes when they are covered. The one for an entry stays: it hides what it knows. */
    val telling: Boolean get() = false

    data object Entry : Sheet
    data object Menu : Sheet
    data object Signs : Sheet
    data object Finish : Sheet

    /** Another level of help for the game; the slider stands at the [chosen] one. */
    data class HelpLevel(val chosen: Help) : Sheet

    /** One of three cards, or none: all of it was said at the table, so it can stay open while the notes are covered. */
    data class OneOf(val draft: OneOfDraft) : Sheet
    data class Why(val cell: Cell) : Sheet { override val telling get() = true }
    data class Marking(val cell: Cell) : Sheet { override val telling get() = true }
    data class MoreCards(val chosen: Set<Int> = emptySet()) : Sheet

    /** A mark of the user's own that is being changed; without a [key] it is a new one. */
    data class EditMark(val key: String?, val sign: String = "", val meaning: String = "") : Sheet

    /** The symbol of a card in the edition that is being changed, with the emoji that was [typed]. */
    data class Symbol(val card: String, val typed: String) : Sheet

    /** Which edition is on a photo, see [PhotoSearch]. */
    data object Photo : Sheet

    /** Before something that cannot be taken back. */
    class Ask(val title: String, val text: String, val yes: String, val onYes: () -> Unit) : Sheet
    data object NotSaved : Sheet

    /** How to put the app onto the home screen by hand. */
    data class Installing(val way: InstallWay) : Sheet
}

/** Something that was done, with one [action] that can still be taken. [telling]: it names what only I know, so it goes when the notes are covered. */
class Note(val text: String, val label: String? = null, val telling: Boolean = false, val action: () -> Unit = {})

/** What came of an export or import. */
class Outcome(val good: Boolean, val text: String)

private const val NOTE_MILLIS = 8000

/** All that is on the screen, and all that can be done. Every change ends with [draw]. */
class App(private val store: Store, private val root: HTMLElement) {
    val settings = Settings(store)
    var route: Route = Route.of(window.location.hash)
        private set
    var games: List<Stored> = store.games()
        private set
    var library = Library()
        private set
    var libraryUnreadable = false
        private set

    var sheet: Sheet? = null
        private set
    var note: Note? = null
        private set
    private var noteTimer = 0
    var outcome: Outcome? = null

    /** The entry that is being filled in. Kept when its sheet is closed by accident. */
    var draft: EntryDraft? = null

    /** One player had none of these cards, so probably the next one is asked for the same. */
    var passedOn: OneOfDraft? = null

    /** The card the user was told to look at, see [hintNote]. */
    var hinted: String? = null

    /** 0: the table, 1: the history. */
    var tab = 0

    // What the open page needs until it is left.
    var setup: SetupState? = null
    var editing: EditionState? = null
    var playback: Playback? = null
    val replays = Replays(settings, ::draw)
    val photo = PhotoSearch(::draw)

    /** The introduction or the news, in place of all pages. */
    var tour: Tour? = null

    /** The guide, also in place of all pages. */
    var guide: GuideShow? = null
        private set

    /** Between the screen and the table in degrees, while the page for it is open. */
    var angle: Int? = null
        private set

    /** What is new in each version, once it was loaded for [news]. */
    private var releases: Pair<Language, List<ChangelogRelease>>? = null

    /** How far each part of a page was scrolled. */
    val scrolled = mutableMapOf<String, Pair<Double, Double>>()

    init { readLibrary() }

    private fun readLibrary() {
        val read = store.library()
        library = read ?: Library()
        libraryUnreadable = read == null
    }

    fun start() {
        window.addEventListener("popstate", { follow() })
        // Another tab has changed something. What is kept here would overwrite it with the next change.
        window.addEventListener("storage", { games = store.games(); readLibrary(); draw() })
        Motion.onAngle = { angle -> if (route == Route.Angle && this.angle != angle.roundToInt()) { this.angle = angle.roundToInt(); draw() } }
        Motion.onMove = ::moved
        Pointing.watch()
        val last = settings.lastGame
        if (window.location.hash.isEmpty() && last != null && game(last)?.finished == false) {
            // Opened again in the middle of a game: go on there, with the list of games behind it.
            window.history.replaceState(state(0), "", Route.Games.address)
            window.history.pushState(state(1), "", Route.Play(last).address)
            route = Route.Play(last)
        } else window.history.replaceState(state(depth()), "", route.address)
        // What is new can wait for the end of a game.
        if (settings.seenVersion == null || current?.finished != false) tour = Tour.toBegin(settings.seenVersion, games.isEmpty())
        // After a reload an iPhone asks for the permission again, which goes only with a tap.
        document.addEventListener("click", { if (settings.autoHide) Motion.ask(::cannotTell) }, js("({once: true, capture: true})"))
        applyLook()
        if (tour == null && settings.guideDue || route == Route.Guide) beginGuide() else draw()
        Motion.check(::draw)
    }

    private fun beginGuide() {
        val show = GuideShow(this)
        guide = show
        show.open(0)
    }

    private fun leaveGuide() {
        guide?.stop()
        guide = null
    }

    fun draw() {
        if (sheet != Sheet.Photo) photo.stop()
        document.title = title()
        show(root, page())
        val game = current?.takeIf { tour == null && guide == null }
        val running = game?.finished == false
        Screen.keepOn(running && route is Route.Play || game != null && route is Route.Replay)
        // Covered by hand, the notes stay covered, whatever happens to the phone.
        val showing = settings.hidden && settings.autoShow && settings.hiddenByLaying
        val covering = running && settings.autoHide && (!settings.hidden || showing)
        Motion.watch(if (covering || route == Route.Angle) settings.hideAngle to settings.showAngle else null)
    }

    /** The phone was laid down or picked up. */
    private fun moved(move: LayDown.Move) {
        val hide = move == LayDown.Move.DOWN
        if (route == Route.Angle) { if (hide || settings.autoShow) Vibration.tick(settings) }
        else if (hide != settings.hidden) {
            hide(hide, byLaying = true)
            Vibration.tick(settings)
        }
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
        if (before is Route.Edit && editing?.changed == true) {
            // Back to where the changes are, and ask.
            route = before
            window.history.pushState(state(depth() + 1), "", before.address)
            return ask(Texts.discard_question(), Texts.discard_text(), Texts.discard()) { editing = null; back() }
        }
        // That something is not stored must be read, whatever page it is on.
        if (sheet != Sheet.NotSaved) sheet = null
        outcome = null
        // Whoever leaves a game for the list has finished with it; from its other pages one comes back to where one was.
        if (route == Route.Games || route == Route.New) {
            draft = null
            passedOn = null
            hinted = null
            dismissNote()
            tab = 0
            scrolled.clear()
        }
        // From a new game one comes to an edition that was made from a photo, and back.
        if (route != Route.New && route !is Route.Setup && !(before == Route.New && route is Route.Edit)) setup = null
        if (route !is Route.Edit) editing = null
        playback?.pause()
        playback = null
        angle = null
        tour = if (route == Route.Introduction) Tour.again(games.isEmpty()) else null
        leaveGuide()
        (route as? Route.Play)?.let { settings.lastGame = it.id }
        if (route == Route.Games) settings.lastGame = null
        if (route == Route.Guide) beginGuide() else draw()
        // So that a screen reader begins with the new page.
        root.querySelector("h1")?.asDynamic()?.focus(js("({preventScroll: true})"))
    }

    fun open(what: Sheet) { sheet = what; draw() }

    fun closeSheet() { sheet = null; draw() }

    fun ask(title: String, text: String, yes: String, onYes: () -> Unit) = open(Sheet.Ask(title, text, yes, onYes))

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

    fun endTour() {
        // Who brings games along knows the app already.
        if (settings.seenVersion == null && games.isEmpty()) settings.guideDue = true
        settings.seenVersion = VERSION
        tour = null
        if (route == Route.Introduction) back() else if (settings.guideDue) beginGuide() else draw()
    }

    fun endGuide() {
        settings.guideDue = false
        leaveGuide()
        if (route == Route.Guide) back() else draw()
    }

    /** The released versions, or only those newer than [since]; empty until they are loaded. */
    fun news(since: String? = null): List<ChangelogRelease> {
        val now = language
        releases?.let { (of, all) -> if (of == now) return released(all, since) }
        releases = now to emptyList()
        loadChangelog(now) { releases = now to it; draw() }
        return emptyList()
    }

    // Games

    fun game(id: String): Game? = games.firstNotNullOfOrNull { stored -> (stored as? Readable)?.game?.takeIf { it.id == id } }

    /** The game of this page. */
    val current: Game? get() = when (val at = route) {
        is Route.Play -> game(at.id)
        is Route.Setup -> game(at.id)
        is Route.Replay -> game(at.id)
        else -> null
    }

    /** Whether the notes of this game are covered. */
    val covered: Boolean get() = current?.covered(settings.hidden) == true

    fun save(game: Game) {
        val stored = Readable(game(game.id)?.record(game, now()) ?: game)
        games = if (games.any { it.id == game.id }) games.map { if (it.id == game.id) stored else it } else listOf(stored) + games
        if (!store.save(stored.game)) sheet = Sheet.NotSaved
        draw()
    }

    fun delete(id: String) {
        store.delete(id)
        games = games.filter { it.id != id }
        draw()
    }

    /** False if it could not be stored, which the user is told. */
    fun save(changed: Library): Boolean {
        library = changed
        val saved = store.save(changed)
        if (!saved) sheet = Sheet.NotSaved
        draw()
        return saved
    }

    private var solved: Pair<Game, Deduction.Result>? = null

    /** The level of help a new game begins with: the last one that was chosen, before that the one of the last round. */
    val usualHelp: Help get() = settings.help ?: games.firstNotNullOfOrNull { (it as? Readable)?.game?.help } ?: Help.FILL

    /** What follows from the notes, if the app may work it out. */
    fun deduction(game: Game): Deduction.Result? {
        if (!game.help.deduces) return null
        solved?.let { (of, result) -> if (of === game) return result }
        return Deduction.solve(game).also { solved = game to it }
    }

    /** With what the app has worked out, if it is to fill that in and not only to give hints. */
    fun noteSheet(game: Game) = NoteSheet(game, if (game.help == Help.COMBINE) deduction(game)?.cells.orEmpty() else emptyMap(), settings.oneOfSigns)

    fun celebrate() = Party.begin(settings.confetti, settings.sound)

    // Settings

    /** Changes something that was chosen, and shows it at once. */
    fun set(change: Settings.() -> Unit) {
        settings.change()
        applyLook()
        draw()
    }

    fun hide(hide: Boolean, byLaying: Boolean = false) {
        // All others stay: laying the phone down must not answer a question or take away a message.
        if (hide && sheet?.telling == true) sheet = null
        if (hide && note?.telling == true) dismissNote()
        if (hide) {
            playback?.pause()
            // A finger that still rests on a field would open its sheet in a moment.
            Press.end()
        }
        set { hide(hide, byLaying) }
    }

    /** Covers the notes when the phone is laid down, if the browser may tell so. */
    fun autoHide(wanted: Boolean) {
        set { autoHide = wanted }
        if (wanted) Motion.ask(::cannotTell)
    }

    /** Without the sensors nothing would ever be covered, so the switch must not say so. */
    private fun cannotTell() {
        set { autoHide = false }
        tell(Note(Texts.web_motion_denied()))
    }

    /** Everything is gone, and the app begins anew. */
    fun reset() {
        store.clear()
        window.location.replace(window.location.pathname)
    }

    private fun applyLook() {
        language = settings.language ?: if (window.navigator.language.startsWith("de")) Language.GERMAN else Language.ENGLISH
        val html = document.documentElement ?: return
        html.setAttribute("lang", language.tag)
        val id = settings.theme.id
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
}

fun now(): Long = Date.now().toLong()
