// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.Aim
import io.github.alexschmitz222.detective.core.GUIDE_TAP_AT
import io.github.alexschmitz222.detective.core.Guide
import io.github.alexschmitz222.detective.core.GuideTimes
import io.github.alexschmitz222.detective.core.Lesson
import io.github.alexschmitz222.detective.core.NoteSheet
import io.github.alexschmitz222.detective.core.Scene
import io.github.alexschmitz222.detective.core.Topic
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.Element
import org.w3c.dom.HTMLElement
import org.w3c.dom.asList

/** "How to use the app": a finger shows the handgrips, one on each page. Only what it has done so far is kept here; [page] shows it. */
class GuideShow(private val app: App) {
    val lessons = Guide.lessons(language.tag, Texts.guide_me(), app.usualHelp, app.settings.suspicions)
    private val motion = !window.matchMedia("(prefers-reduced-motion: reduce)").matches
    private var timer = 0
    var at = 0
        private set
    val lesson get() = lessons[at]

    /** How many taps have been made on this page. */
    var done = 0
        private set

    /** What the finger points at. */
    var aim: Aim? = null
        private set
    var pressed = false
        private set

    /** It has been shown often enough and stays still. */
    var over = false
        private set

    /** The fields that stand out. Without motion all that have changed on this page do. */
    val changed get() = if (motion) lesson.changed(done) else lesson.changed(done, since = 0)

    fun open(page: Int) {
        at = page
        aim = null
        play()
    }

    fun play() {
        stop()
        over = false
        if (!motion) {
            done = lesson.still
            aim = lesson.taps.getOrNull((done - 1).coerceAtLeast(0))?.at
            app.draw()
        } else if (lesson.taps.isEmpty()) { done = 0; app.draw() }
        else round(1)
    }

    fun stop() {
        window.clearTimeout(timer)
        pressed = false
    }

    private fun after(millis: Int, next: () -> Unit) { timer = window.setTimeout({ next(); app.draw() }, millis) }

    private fun round(number: Int) {
        done = 0
        app.draw()
        after(GuideTimes.READ) { point(number) }
    }

    /** To the next thing to tap, if there is one. */
    private fun point(number: Int) {
        val tap = lesson.taps.getOrNull(done)
        when {
            tap == null && number < GuideTimes.ROUNDS -> after(GuideTimes.REST) { round(number + 1) }
            tap == null -> after(GuideTimes.REST) { over = true }
            // While the words are still being read it waits: to show what it does, it scrolls too, and that would take them away.
            !pictureInSight() -> timer = window.setTimeout({ point(number) }, WAIT_MILLIS)
            else -> {
                val there = aim == tap.at
                aim = tap.at
                app.draw()
                after(if (there) 0 else GuideTimes.MOVE) { pressed = true; after(GuideTimes.PRESS) { done++; pressed = false; after(GuideTimes.LOOK) { point(number) } } }
            }
        }
    }
}

private const val WAIT_MILLIS = 200

/** How much of what could be seen of the picture is enough to begin. */
private const val IN_SIGHT = 0.9

/** With large letters the words can leave the picture no place on the screen; then the user scrolls down to it. */
private fun pictureInSight(): Boolean {
    val picture = document.querySelector(".guide-picture")?.getBoundingClientRect() ?: return false
    val page = document.querySelector(".guide")?.getBoundingClientRect() ?: return false
    return minOf(picture.bottom, page.bottom) - maxOf(picture.top, page.top) >= minOf(picture.height, page.height) * IN_SIGHT
}

/** Moves the finger to what it points at; on its way there it is as slow as style.css says. */
private fun placeFinger() {
    val picture = document.querySelector(".guide-picture") ?: return
    val finger = picture.querySelector(".finger") as? HTMLElement ?: return
    val aimed = picture.querySelector("[data-aim]") ?: return
    if (aimed.closest(".table-frame") != null) showInTable(listOf(aimed))
    val page = document.querySelector(".guide") ?: return
    val reading = page.scrollTop.takeIf { !pictureInSight() }
    aimed.asDynamic().scrollIntoView(js("({block: 'nearest', inline: 'nearest'})"))
    if (reading != null) page.scrollTop = reading
    val frame = finger.parentElement!!.getBoundingClientRect()
    val place = aimed.getBoundingClientRect()
    finger.style.left = "${place.left + place.width / 2 - frame.left}px"
    finger.style.top = "${place.top + place.height * GUIDE_TAP_AT - frame.top}px"
}

/** Tells when the picture is laid out, and again when its size changes, such as when the phone is turned. */
private val pictureSize: dynamic = createObserver(::placeFinger)

private fun createObserver(onChange: () -> Unit): dynamic = js("new ResizeObserver(function () { onChange(); })")

/** Keeps the finger at what it points at, from now on. Beginning anew also tells at once, for what has just been drawn. */
private fun followPicture() {
    pictureSize.disconnect()
    document.querySelectorAll(".guide-picture, .guide-words").asList().forEach { pictureSize.observe(it) }
}

fun Node.guidePage(app: App, show: GuideShow) {
    val lesson = show.lesson
    val last = show.at == show.lessons.lastIndex
    el("header", "head guide-head") {
        el("h1", "guide-name", Texts.guide()) { this["tabindex"] = "-1" }
        if (!last) button("text-button plain", Texts.skip(), onTap = app::endGuide)
    }
    el("div", "guide", key = lesson.topic.name) {
        el("div", "guide-words") {
            el("h2", "headline", title(lesson))
            el("p", text = text(lesson))
            if (last) el("p", "small", Texts.guide_where())
        }
        el("div", "guide-picture") {
            // Only to look at: all that is to know is said above.
            el("div", "guide-scene") {
                this["inert"] = ""
                this["aria-hidden"] = "true"
                scenery(app, show)
            }
            if (lesson.taps.isNotEmpty()) el("div", "guide-hand", key = "hand") {
                this["aria-hidden"] = "true"
                // In the end it gives way to the button, which stands there as well.
                this["hidden"] = show.over
                el("div", listOfNotNull("finger", "mouse".takeIf { Pointing.withMouse }, "pressed".takeIf { show.pressed }).joinToString(" ")) {
                    el("span", "ring")
                    icon(if (Pointing.withMouse) Icons.cursor_default else Icons.cursor_pointer)
                }
            }
            if (show.over) button("pill guide-again", Texts.guide_again(), Icons.refresh, onTap = show::play)
        }
    }
    stepFoot(show.at, show.lessons.size, title(lesson), show::open, app::endGuide)
    // Once it is in the page.
    window.requestAnimationFrame { followPicture() }
}

/** The part of the app that the finger shows something in, built from the same pieces as the app. */
private fun Node.scenery(app: App, show: GuideShow) {
    val picture = show.lesson.picture(show.done)
    val game = picture.game
    fun Node.top(title: String, tools: Node.() -> Unit = {}) = el("div", "head") { el("span", "guide-title", title); tools() }
    fun Node.aimed(aim: Aim) { if (show.aim == aim) this["data-aim"] = "" }
    when (picture.scene) {
        Scene.GAMES -> {
            top(APP_NAME)
            el("div", "guide-gap")
            el("div", "foot") { button("pill primary", Texts.new_game(), Icons.plus, build = { aimed(Aim.NewGame) }) {} }
        }
        Scene.NAMES -> {
            top(Texts.new_game())
            el("div", "scroll") {
                game.players.forEachIndexed { index, player ->
                    textField(if (player.id == game.me) Texts.player_me(index + 1) else Texts.player_number(index + 1), player.name) {}
                }
            }
        }
        Scene.CARDS -> {
            top(Texts.my_cards())
            el("div", "scroll") { cardChoice(game.cards, game.myCards, show.aim) {} }
        }
        Scene.TABLE -> {
            top(Texts.table()) {
                val covered = picture.covered
                button("tool", null, if (covered) Icons.eye_off_outline else Icons.eye_outline, build = { this["aria-pressed"] = covered.toString(); aimed(Aim.Eye) }) {}
            }
            if (picture.covered) el("div", "scroll") { empty(Icons.eye_off_outline, Texts.hidden_note()) }
            else table(app, NoteSheet(game, emptyMap()), "guide", show.changed, aim = show.aim)
            // Where it is not needed, it gives way to the table.
            if (show.lessons.any { it.topic == Topic.SUSPICION }) el("div", if (show.lesson.topic == Topic.SUSPICION) "foot" else "foot guide-extra") {
                button("pill primary", Texts.add_suspicion(), Icons.plus, build = { aimed(Aim.AddSuspicion) }) {}
            }
        }
    }
}

private fun title(lesson: Lesson): String = when (lesson.topic) {
    Topic.BEGIN -> Texts.guide_begin()
    Topic.CARDS -> Texts.guide_cards()
    Topic.CROSS -> Texts.guide_cross()
    Topic.TICK -> Texts.guide_tick()
    Topic.ROW -> if (lesson.taps.isEmpty()) Texts.guide_row() else Texts.guide_row_self()
    Topic.FIX -> Texts.guide_fix()
    Topic.SUSPICION -> Texts.guide_suspicion()
    Topic.ONE_OF -> Texts.guide_one_of()
    Topic.SOLUTION -> Texts.guide_solution()
    Topic.HIDE -> Texts.guide_hide()
}

private fun text(lesson: Lesson): String = when (lesson.topic) {
    Topic.BEGIN -> Texts.guide_begin_text()
    Topic.CARDS -> Texts.guide_cards_text()
    Topic.CROSS -> Texts.guide_cross_text()
    Topic.TICK -> Texts.guide_tick_text()
    Topic.ROW -> if (lesson.taps.isEmpty()) Texts.guide_row_text() else Texts.guide_row_self_text()
    Topic.FIX -> Texts.guide_fix_text()
    Topic.SUSPICION -> Texts.guide_suspicion_text()
    Topic.ONE_OF -> Texts.guide_one_of_text()
    Topic.SOLUTION -> Texts.guide_solution_text()
    Topic.HIDE -> Texts.guide_hide_text()
}
