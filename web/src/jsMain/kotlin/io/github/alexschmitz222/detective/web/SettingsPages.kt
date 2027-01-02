// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.Changelog
import io.github.alexschmitz222.detective.core.ChangelogRelease
import io.github.alexschmitz222.detective.core.LayDown
import io.github.alexschmitz222.detective.core.Versions
import kotlin.js.Date
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.HTMLAnchorElement
import org.w3c.dom.HTMLInputElement
import org.w3c.dom.url.URL
import org.w3c.files.Blob
import org.w3c.files.BlobPropertyBag

private const val REPOSITORY = "https://github.com/AlexSchmitz222/detective-clues"
private const val BACKUP_NAME = "detective-clues-backup.json"

/** In the order of the Android app. */
fun Node.settingsPage(app: App) = subPage(app, Texts.settings()) {
    el("div", "scroll-list") {
        linkRow(Icons.palette, Texts.look_and_language()) { app.open(Route.Look) }
        linkRow(Icons.cards_outline, Texts.at_the_table()) { app.open(Route.AtTheTable) }
        linkRow(Icons.bell_outline, Texts.effects()) { app.open(Route.Effects) }
        linkRow(Icons.information_outline, Texts.about()) { app.open(Route.About) }
    }
    section(Texts.feedback()) {
        // A report starts on GitHub with the version and the browser filled in; the user sends it, or not.
        val device = encode("$APP_NAME $VERSION (web), ${window.navigator.userAgent}")
        linkRow(Icons.bug_outline, Texts.report_problem(), Texts.report_problem_short(), "$REPOSITORY/issues/new?body=$device")
    }
    section(Texts.introduction()) {
        button("pill", Texts.guide(), Icons.play) { app.open(Route.Guide) }
        button("pill", Texts.repeat_introduction(), Icons.refresh) { app.open(Route.Introduction) }
        Install.way?.let { way -> button("pill", way.title(), Icons.plus_box_outline, key = "install") { app.install(way) } }
    }
    section(Texts.reset()) {
        button("pill", Texts.reset_settings(), Icons.cog_refresh_outline) {
            app.ask(Texts.reset_settings_question(), Texts.reset_settings_text(), Texts.reset()) { app.set { reset() } }
        }
        button("pill danger", Texts.reset_app(), Icons.delete_outline) { app.ask(Texts.reset_app_question(), Texts.reset_app_text(), Texts.delete_all(), app::reset) }
    }
}

private fun encode(text: String): String = js("encodeURIComponent(text)").unsafeCast<String>()

fun Node.lookPage(app: App) = subPage(app, Texts.look_and_language()) {
    themeChoice(app)
    languageChoice(app)
}

fun Node.themeChoice(app: App) = choice(
    Texts.theme(), listOf(Theme.SYSTEM to Texts.by_system(), Theme.LIGHT to Texts.theme_light(), Theme.DARK to Texts.theme_dark()), app.settings.theme,
) { app.set { theme = it } }

fun Node.languageChoice(app: App) = choice(
    Texts.language(), listOf(null to Texts.by_system(), Language.GERMAN to Texts.language_de(), Language.ENGLISH to Texts.language_en()), app.settings.language,
) { app.set { language = it } }

/** What matters during a game: covering the notes, and what the table is made of. */
fun Node.atTheTablePage(app: App) = subPage(app, Texts.at_the_table()) {
    el("div", "scroll-list") {
        autoHideSwitches(app)
        if (app.settings.autoHide && Motion.possible) linkRow(Icons.angle_acute, Texts.hide_angle()) { app.open(Route.Angle) }
        suspicionsSwitch(app)
        oneOfSwitches(app)
        linkRow(Icons.pencil_outline, Texts.own_marks()) { app.open(Route.Marks) }
        linkRow(Icons.cards_outline, Texts.editions()) { app.open(Route.Editions) }
    }
    section(Texts.help_level_new()) { usualHelpChoice(app) }
}

/** With which level of help a new game begins. */
fun Node.usualHelpChoice(app: App) = helpChoice(app.usualHelp) { app.set { help = it } }

fun Node.suspicionsSwitch(app: App) =
    switch(Icons.plus, Texts.suspicions(), Texts.suspicions_hint(), app.settings.suspicions) { app.set { suspicions = it } }

/** What the app writes into the fields of somebody who has one of three cards. */
fun Node.oneOfSwitches(app: App) {
    switch(Icons.help, Texts.questions(), Texts.questions_hint(), app.settings.questions) { app.set { questions = it } }
    switch(Icons.numeric_1_box_outline, Texts.numbers(), Texts.numbers_hint(), app.settings.numbers) { app.set { numbers = it } }
}

/** Covering when the phone is laid down, and showing when it is picked up, which goes only with the first. */
fun Node.autoHideSwitches(app: App) {
    val possible = Motion.possible
    val hides = possible && app.settings.autoHide
    if (!possible) unavailable(Texts.auto_hide_impossible())
    switch(Icons.eye_off_outline, Texts.auto_hide(), Texts.auto_hide_hint(), hides, possible, app::autoHide)
    switch(Icons.eye_outline, Texts.auto_show(), if (possible && !hides) Texts.auto_show_needs() else Texts.auto_show_hint(), hides && app.settings.autoShow, hides) { app.set { autoShow = it } }
}

/** Chooses the angles at which the notes are covered and shown again, and shows how the phone is held right now. */
fun Node.anglePage(app: App) = subPage(app, Texts.hide_angle()) {
    val settings = app.settings
    val now = app.angle
    val show = settings.showAngle.takeIf { settings.autoShow }
    el("p", text = Texts.hide_angle_hint())
    el("div", "angles") {
        angleDrawing(settings.hideAngle, show, now)
        el("div", "group") {
            el(
                "p", "row-title",
                when {
                    now == null -> ""
                    now < settings.hideAngle -> Texts.angle_covered(now)
                    show != null && now < show -> Texts.angle_between(now)
                    else -> Texts.angle_visible(now)
                },
            )
            angleChoice(Texts.hide_below(settings.hideAngle), settings.hideAngle, LayDown.ANGLES, now, Texts.hide_here(), Icons.eye_off_outline, "hide") { app.set { hideAngle = it } }
            if (show != null) angleChoice(Texts.show_from(show), show, LayDown.SHOW_ANGLES, now, Texts.show_here(), Icons.eye_outline, "show") { app.set { showAngle = it } }
        }
    }
}

/** One angle, which a slider chooses, or the way the phone is held [now]. */
private fun Node.angleChoice(says: String, angle: Int, possible: IntRange, now: Int?, take: String, icon: String, key: String, onChange: (Int) -> Unit) = el("div", "group", key = key) {
    el("p", text = says)
    slider(says, null, angle, possible, onChange)
    button("pill", take, icon, build = { this["disabled"] = now == null }) { now?.let { onChange(it.coerceIn(possible)) } }
}

/**
 * The table and the phone from the side, with the part in which the notes are covered, and the line from which on they are [show]n
 * again. The text below says the same.
 */
private fun Node.angleDrawing(hide: Int, show: Int?, now: Int?) = el("svg", "angle") {
    this["viewBox"] = "0 0 180 100"
    this["aria-hidden"] = "true"
    fun tip(degrees: Int, length: Int) = "${50 + length * cos(degrees * PI / 180)} ${94 - length * sin(degrees * PI / 180)}"
    fun line(look: String, degrees: Int, length: Int) = el("path", look, key = look) { this["d"] = "M50 94 L${tip(degrees, length)}" }
    el("path", "angle-covered", key = "covered") { this["d"] = "M50 94 L${tip(0, 88)} A88 88 0 0 0 ${tip(hide, 88)} Z" }
    line("angle-edge", hide, 88)
    if (show != null) line("angle-edge angle-dashed", show, 88)
    el("path", "angle-table", key = "table") { this["d"] = "M10 97 H170" }
    if (now != null) line("angle-phone", now, 76)
}

fun Node.effectsPage(app: App) = subPage(app, Texts.effects()) {
    val settings = app.settings
    val vibrates = Vibration.possible
    el("div", "scroll-list") {
        if (!vibrates) unavailable(Texts.web_haptics_impossible())
        switch(Icons.vibrate, Texts.haptics(), Texts.haptics_hint(), vibrates && settings.haptics, vibrates) { app.set { haptics = it } }
        switch(Icons.party_popper, Texts.confetti(), Texts.confetti_hint(), settings.confetti) { app.set { confetti = it } }
        switch(Icons.music_note_outline, Texts.sound(), Texts.sound_hint(), settings.sound) { app.set { sound = it } }
    }
}

fun Node.aboutPage(app: App) = subPage(app, Texts.about()) {
    el("div", "scroll-list") {
        linkRow(Icons.export, Texts.backup()) { app.open(Route.Backup) }
        linkRow(Icons.scale_balance, Texts.licences()) { app.open(Route.Licences) }
        linkRow(Icons.history, Texts.changes()) { app.open(Route.News) }
        linkRow(Icons.open_in_new, Texts.source_code(), to = REPOSITORY)
        // Tapping it five times in a row is a small surprise. It is no button for a screen reader, which would promise something.
        el("div", "row row-main") {
            icon(Icons.information_outline)
            el("span", "row-text") {
                el("span", "row-title", APP_NAME)
                el("span", "small", Texts.version_about(VERSION))
            }
            on("click") { Secret.tap(app::celebrate) }
        }
    }
}

private object Secret {
    private const val TAPS = 5
    private const val PAUSE_MILLIS = 900
    private var taps = 0
    private var last = 0L

    fun tap(onFound: () -> Unit) {
        val now = now()
        taps = if (now - last <= PAUSE_MILLIS) taps + 1 else 1
        last = now
        if (taps == TAPS) onFound()
    }
}

fun Node.licencesPage(app: App) = subPage(app, Texts.licences()) {
    for ((title, text) in listOf(
        APP_NAME to Texts.licence_app(), Texts.licence_icons_title() to Texts.licence_icons(), Texts.licence_libraries_title() to Texts.web_licence_libraries(),
    )) section(title) { el("p", "small", text) }
    section(Texts.licence_recognition_title()) {
        el("p", "small", Texts.licence_recognition())
        for (paragraph in LEPTONICA_LICENCE.trim().lines().filter { it.isNotEmpty() }) el("p", "small", paragraph)
    }
}

fun Node.newsPage(app: App) = subPage(app, Texts.changes()) { for (release in app.news()) release(release) }

fun Node.release(release: ChangelogRelease) = section(Texts.version(release.version)) {
    release.date?.let { el("p", "small", longDate(it)) }
    for (part in release.sections) {
        el("h3", text = part.title)
        el("ul") { for (item in part.items) el("li", text = item) }
    }
}

/** A date of the changelog such as "2027-01-31", written out. */
private fun longDate(date: String): String =
    Date("${date}T12:00:00").asDynamic().toLocaleDateString(language.tag, js("({day: 'numeric', month: 'long', year: 'numeric'})")).unsafeCast<String>()

/** The changelog is a file of the website, so it is there without a connection too. */
fun loadChangelog(language: Language, onRead: (List<ChangelogRelease>) -> Unit) {
    val file = if (language == Language.GERMAN) "CHANGELOG.de.md" else "CHANGELOG.md"
    window.fetch(file).then { it.text() }.then({ onRead(Changelog.parse(it)) }, { console.warn("no changelog", it) })
}

fun released(all: List<ChangelogRelease>, since: String?): List<ChangelogRelease> = all.filter { it.date != null && (since == null || Versions.isNewer(it.version, since)) }

fun Node.backupPage(app: App) = subPage(app, Texts.backup()) {
    section(Texts.export_title()) {
        el("p", text = Texts.web_storage())
        if (app.games.any { it is Unreadable } || app.libraryUnreadable) el("p", text = Texts.export_unreadable())
        button("pill", Texts.export_button(), Icons.export) { download(BACKUP_NAME, app.backup()) }
    }
    section(Texts.import_title()) {
        el("p", text = Texts.import_text())
        importButton(app)
        outcome(app)
    }
}

fun Node.importButton(app: App) {
    if (app.libraryUnreadable) return el("p", text = Texts.library_unreadable())
    el("label", "pill") {
        icon(Icons.import)
        el("span", text = Texts.import_button())
        el("input", "file") {
            this["type"] = "file"
            this["accept"] = ".json,application/json"
            on("change") { event -> chosen(event.target as HTMLInputElement, app::import) }
        }
    }
}

fun Node.outcome(app: App) = app.outcome?.let { outcome(it) }

fun Node.outcome(outcome: Outcome) {
    el("p", "outcome") {
        this["role"] = "status"
        icon(if (outcome.good) Icons.check_circle_outline else Icons.alert_outline)
        el("span", text = outcome.text)
    }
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
