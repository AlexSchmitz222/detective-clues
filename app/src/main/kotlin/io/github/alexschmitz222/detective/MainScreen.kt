// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.Names
import io.github.alexschmitz222.detective.core.Standings
import io.github.alexschmitz222.detective.core.Versions
import io.github.alexschmitz222.detective.core.covered

enum class Page { GAMES, NEW, GAME, SETUP, SETTINGS, MARKS, EDITIONS, EDITION, LICENCES, CHANGES, LOOK, EFFECTS, BACKUP, CRASHES, INTRODUCTION, REPLAY, ANGLE, UPDATES, AT_THE_TABLE, ABOUT, WINS, GUIDE }

/** They show notes, so they are covered when the phone is laid down. */
private val GamePages = setOf(Page.GAME, Page.SETUP, Page.REPLAY)

private val PagesSaver = listSaver<List<Page>, String>(save = { pages -> pages.map { it.name } }, restore = { names -> names.map(Page::valueOf) })

/** Before 0.4.0 the app did not note what the user had seen; the news begin after this version then. */
private const val UNKNOWN_VERSION = "0.2.0"

/** The introduction and the guide for new users, the news after an update, or else the app itself. [onDone]: what [wanted] asks for is done. */
@Composable
fun MainScreen(model: GamesModel, wanted: Shortcut?, onDone: () -> Unit) {
    val games = model.games ?: return // For the blink of an eye at the start.
    val settings = model.settings
    val seen = settings.seenVersion ?: UNKNOWN_VERSION.takeIf { games.isNotEmpty() }
    // Kept until it is closed: an import on one of its pages makes a new user look like an old one.
    val new = rememberSaveable { settings.seenVersion == null && games.isEmpty() }
    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.safeDrawingPadding()) {
            if (settings.seenVersion == null || seen != null && Versions.isNewer(BuildConfig.VERSION_NAME, seen))
                Introduction(model, seen.takeIf { !new }) {
                    // Who brings games along knows the app already.
                    if (new && games.isEmpty()) settings.guideDue = true
                    settings.seenVersion = BuildConfig.VERSION_NAME
                }
            else if (settings.guideDue) GuidePage(model) { settings.guideDue = false }
            else Pages(model, games, wanted, onDone)
        }
        if (model.dark) LightsOut({ model.celebrating = true }) { model.dark = false }
        if (model.celebrating) Confetti(settings.sound, settings.confetti) { model.celebrating = false }
    }
    if (model.saveFailed) AlertDialog(
        onDismissRequest = { model.saveFailed = false },
        confirmButton = { TextButton({ model.saveFailed = false }) { Text(stringResource(R.string.ok)) } },
        title = { Text(stringResource(R.string.save_failed)) },
        text = { Text(stringResource(R.string.save_failed_text)) },
    )
}

/** The open page; below it in the list are those that "back" leads to. */
@Composable
private fun Pages(model: GamesModel, games: List<Stored>, wanted: Shortcut?, onDone: () -> Unit) {
    var pages by rememberSaveable(stateSaver = PagesSaver) { mutableStateOf(listOf(Page.GAMES)) }
    var id by rememberSaveable { mutableStateOf<String?>(null) }
    var edition by rememberSaveable { mutableStateOf<String?>(null) }
    /** Where to begin when a game is played again; null: at the start, and by itself. */
    var step by rememberSaveable { mutableStateOf<Int?>(null) }
    /** A game that was just begun and still has a question. */
    var fresh by rememberSaveable { mutableStateOf(false) }
    // A page that only lies below another one keeps its tab, how far it was scrolled and what was being typed.
    val kept = rememberSaveableStateHolder()
    fun stateKey(stack: List<Page>) = stack.joinToString(" ") { it.name } + if (stack.last() in GamePages) " $id" else ""
    fun show(to: List<Page>) {
        val left = pages.indices.map { pages.take(it + 1) }.filter { it != to.take(it.size) }
        fresh = false
        pages = to
        for (stack in left) kept.removeState(stateKey(stack))
    }
    fun open(page: Page) = show(pages + page)
    val back = { show(pages.dropLast(1)) }
    val game = id?.let(model::game)
    val from = edition?.let(model.library::edition)
    // What belongs to a game or an edition cannot be shown without it.
    val page = pages.last().takeUnless { it in GamePages && game == null || it == Page.EDITION && from == null } ?: Page.GAMES
    LifecycleEventEffect(Lifecycle.Event.ON_START) { model.updates.lookIfDue() }
    LaunchedEffect(page) { CrashLog.mark("page " + page.name) }
    LaunchedEffect(wanted) {
        val latest = games.firstNotNullOfOrNull { stored -> (stored as? Readable)?.game?.takeIf { !it.finished } }
        when (wanted) {
            null -> return@LaunchedEffect
            Shortcut.NEW -> show(listOf(Page.GAMES, Page.NEW))
            Shortcut.CONTINUE -> if (latest != null) { show(listOf(Page.GAMES, Page.GAME)); id = latest.id }
        }
        model.dark = false
        onDone()
    }
    val tick = rememberTick(model.settings)
    val hidden = game?.covered(model.settings.hidden) == true
    if (page in GamePages && game?.finished == false) AutoHide(model.settings, tick)
    // My cards are chosen on the page for a new game.
    KeepOutOfRecents(page == Page.NEW || page in GamePages && game?.finished == false)
    val standings = remember(games) { Standings.of(games.mapNotNull { (it as? Readable)?.game }) }
    fun finish(ended: Game, winner: Int?) {
        model.save(ended.copy(finished = true, winner = winner))
        // Its secrets are over, also if it is continued.
        model.settings.hide(false)
        if (winner == ended.me) model.celebrating = true
    }
    val swipe = rememberBackSwipe(pages.size > 1, back)
    AnimatedContent(
        if (page == pages.last()) pages else listOf(page), swipe, pageTransition(rememberMotion()) { it.size }, contentKey = { it.last() }, label = "page",
    ) { shown -> kept.SaveableStateProvider(stateKey(shown)) {
        when (shown.last()) {
            Page.GAMES -> GamesPage(
                games, model.updates, { open(Page.NEW) }, { id = it; open(Page.GAME) }, model::delete, { open(Page.SETTINGS) },
                { open(Page.WINS) }.takeIf { standings.isNotEmpty() }, { open(Page.GUIDE) },
            ) { tick(); model.dark = true }
            Page.NEW -> SetupPage(
                Names.rounds(games.mapNotNull { (it as? Readable)?.game }), null, model.library, false, model.usualHelp, back, model.photo,
                if (model.libraryUnreadable) null else { new ->
                    // Kept at once, so that nothing is lost, and then corrected by the user.
                    model.save(model.library.putEdition(new))
                    edition = new.key
                    open(Page.EDITION)
                },
            ) {
                model.save(it)
                model.settings.help = it.help
                // What was covered belongs to an earlier game, and the cards of this one were just chosen in the open.
                model.settings.hide(false)
                show(listOf(Page.GAMES, Page.GAME))
                id = it.id
                fresh = true
            }
            Page.SETUP -> SetupPage(emptyList(), game, model.library, hidden, game?.help ?: model.usualHelp, back) {
                model.save(it)
                back()
            }
            Page.GAME -> if (game != null) GamePage(
                game, model.library, hidden, model.settings.suspicions, model.settings.oneOfSigns, fresh, { model.settings.hide(it) }, {
                    // The next game begins as this one is played. After it, the level is only for looking at it once more.
                    if (it.help != game.help && !it.finished) model.settings.help = it.help
                    model.save(it)
                },
                { open(Page.SETUP) }, { open(Page.MARKS) }, { step = it; open(Page.REPLAY) }, { open(Page.SETTINGS) }, { open(Page.GUIDE) }, tick, {
                    finish(game, it)
                    // To the list of games, where the next one begins.
                    back()
                }, back,
            )
            Page.REPLAY -> if (game != null) ReplayPage(game, model.library, hidden, model.settings.oneOfSigns, step, { model.settings.hide(it) }, { finish(game, it) }, back)
            Page.SETTINGS -> SettingsPage(model.settings, back, ::open)
            Page.AT_THE_TABLE -> AtTheTablePage(model.settings, model.usualHelp, back, ::open)
            Page.ABOUT -> AboutPage(back, ::open) { model.celebrating = true }
            Page.LOOK -> LookPage(model.settings, back)
            Page.WINS -> WinsPage(standings, back)
            Page.ANGLE -> AnglePage(model.settings, tick, back)
            Page.UPDATES -> UpdatesPage(model, back)
            Page.EFFECTS -> EffectsPage(model.settings, back)
            Page.BACKUP -> BackupPage(model, back)
            Page.CRASHES -> CrashReportsPage(back)
            Page.INTRODUCTION -> Introduction(model, null, back)
            Page.GUIDE -> GuidePage(model, back)
            Page.MARKS -> MarksPage(model.library, model.libraryUnreadable, back, model::save)
            Page.EDITIONS -> EditionsPage(model.library, model.libraryUnreadable, back, { edition = it; open(Page.EDITION) }, model::save)
            Page.EDITION -> if (from != null) EditionPage(from, back) {
                model.save(model.library.putEdition(it))
                back()
            }
            Page.LICENCES -> LicencesPage(back)
            Page.CHANGES -> ChangesPage(back)
        }
    } }
}

/**
 * The overview of recent apps shows a picture of the page, which would tell the notes of a running game. Before Android 13 the picture can
 * only be forbidden together with screenshots, so there it stays.
 */
@Composable
private fun KeepOutOfRecents(secret: Boolean) {
    val activity = LocalActivity.current
    LaunchedEffect(activity, secret) { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) activity?.setRecentsScreenshotEnabled(!secret) }
}
