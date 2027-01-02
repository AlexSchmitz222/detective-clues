// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.Emphasis
import io.github.alexschmitz222.detective.core.Versions

/**
 * The pages of the introduction: one decision on each, with what it means. [since]: the version that brought the latest new setting of the
 * page. Whoever had an older one sees the page once more after the update.
 */
enum class Step(val icon: String, private val message: Message, private val since: String? = null) {
    /** After an update instead of [WELCOME]: what is new. */
    NEWS(Icons.party_popper, Texts.intro_news),
    WELCOME(Icons.cards_outline, Texts.intro_welcome),

    /** Before the first game, and before all that is chosen here, if the installed app begins without what was done here. */
    INSTALL(Icons.plus_box_outline, Texts.web_install),
    HIDE(Icons.eye_off_outline, Texts.intro_hide),
    /** The levels of help are from 0.9.0, but there they were only told about. */
    PLAY(Icons.cards_outline, Texts.intro_play, "0.9.1"),
    ONE_OF(Icons.help, Texts.intro_one_of, "0.12.0"),
    LOOK(Icons.palette, Texts.look),
    BACKUP(Icons.import, Texts.intro_backup),
    TIPS(Icons.lightbulb_on_outline, Texts.intro_tips),

    /** What was chosen on the pages before, to check it once more. */
    DONE(Icons.check_circle_outline, Texts.intro_done);

    val title get() = (Install.way?.title.takeIf { this == INSTALL } ?: message)()

    companion object {
        /** The pages with settings that somebody who had the version [seen] does not know yet. */
        fun newSince(seen: String): List<Step> = entries.filter { it.since != null && Versions.isNewer(it.since, seen) }
    }
}

/** The way through the [steps]. [since]: the version the user had before. */
class Tour private constructor(val steps: List<Step>, val since: String? = null) {
    var at = 0

    companion object {
        /** At the start of the app: for new users, and after an update; else null. */
        fun toBegin(seen: String?, empty: Boolean, way: InstallWay? = Install.way): Tour? = when {
            seen == null -> again(empty, way)
            Versions.isNewer(VERSION, seen) -> Tour(listOf(Step.NEWS) + Step.newSince(seen), seen)
            else -> null
        }

        /** The offer to import is for those who have no game yet. */
        fun again(empty: Boolean, way: InstallWay? = Install.way) = Tour(
            Step.entries.filter {
                when (it) {
                    Step.NEWS -> false
                    Step.INSTALL -> way?.apart == true
                    Step.BACKUP -> empty
                    else -> true
                }
            },
        )
    }
}

/** Skipping it leaves everything as it is. */
fun Node.introduction(app: App, tour: Tour) {
    val step = tour.steps[tour.at]
    fun go(to: Int) { tour.at = to; app.scrolled.remove("tour"); app.draw() }
    el("header", "head") {
        el("h1", text = APP_NAME) { this["tabindex"] = "-1" }
        if (tour.at < tour.steps.lastIndex) button("text-button plain", Texts.skip(), onTap = app::endTour)
    }
    el("div", "scroll", key = step.name) {
        el("div", "tour-icon") { icon(step.icon, "icon big-icon") }
        el("h2", "headline", step.title)
        content(app, step, tour.since) { go(tour.steps.indexOf(it)) }
    }
    stepFoot(tour.at, tour.steps.size, step.title, ::go, app::endTour)
}

/** Below the pages that are turned one by one: how far one is, and the ways back and on. */
fun Node.stepFoot(at: Int, count: Int, title: String, onGo: (Int) -> Unit, onDone: () -> Unit) = el("footer", "foot tour-foot") {
    if (count > 1) el("div", "dots") {
        // For a screen reader one sentence instead, read out on each page.
        el("span", "unseen", Texts.intro_step(at + 1, count, title)) { this["role"] = "status" }
        for (index in 0 until count) el("span", if (index == at) "step now" else "step")
    }
    el("div", "tour-buttons") {
        if (at > 0) button("pill", Texts.back(), key = "back") { onGo(at - 1) }
        if (at == count - 1) button("pill primary", Texts.start(), key = "on", onTap = onDone)
        else button("pill primary", Texts.next(), key = "on") { onGo(at + 1) }
    }
}

private fun Node.content(app: App, step: Step, since: String?, onStep: (Step) -> Unit) {
    when (step) {
        Step.NEWS -> for (release in app.news(since)) release(release)
        Step.WELCOME -> {
            el("p", text = Texts.intro_welcome_text())
            el("p", text = Texts.intro_privacy())
            languageChoice(app)
        }
        Step.INSTALL -> Install.way?.let { installSteps(app, it) }
        Step.HIDE -> {
            el("p", text = Texts.intro_hide_text())
            autoHideSwitches(app)
        }
        Step.PLAY -> {
            el("p", text = Texts.intro_play_text())
            usualHelpChoice(app)
            suspicionsSwitch(app)
        }
        Step.ONE_OF -> {
            el("p", text = Texts.intro_one_of_text())
            oneOfSwitches(app)
        }
        Step.LOOK -> themeChoice(app)
        Step.BACKUP -> {
            el("p", text = Texts.intro_backup_text())
            importButton(app)
            outcome(app)
        }
        Step.TIPS -> for ((icon, text) in listOf(
            Icons.camera_outline to Texts.tip_photo(), Icons.pencil_outline to Texts.tip_table(), Icons.help_circle_outline to Texts.tip_signs(),
            Icons.flag_checkered to Texts.tip_finish(), Icons.account_multiple_outline to Texts.tip_again(),
            Icons.play to Texts.web_tip_reopen(), Icons.cog_outline to Texts.tip_settings(),
        )) el("div", "tip") { icon(icon); el("p", text = text) }
        Step.DONE -> {
            el("p", text = Texts.intro_done_text())
            section(Texts.intro_summary()) { el("div", "scroll-list") { summary(app, onStep) } }
        }
    }
}

/** What was chosen, in plain sentences. Each leads back to its page, to change it. */
private fun Node.summary(app: App, onStep: (Step) -> Unit) {
    val settings = app.settings
    chosen(
        Icons.translate, Step.WELCOME, onStep,
        when (settings.language) {
            null -> Texts.sum_language_system()
            Language.GERMAN -> Texts.sum_language_de()
            Language.ENGLISH -> Texts.sum_language_en()
        },
    )
    chosen(
        Step.HIDE.icon, Step.HIDE, onStep,
        when {
            !settings.autoHide || !Motion.possible -> Texts.sum_hide_self()
            settings.autoShow -> Texts.sum_hide_show()
            else -> Texts.sum_hide()
        },
    )
    chosen(Icons.lightbulb_on_outline, Step.PLAY, onStep, Texts.sum_help(helpName(app.usualHelp)), "help")
    chosen(Step.PLAY.icon, Step.PLAY, onStep, if (settings.suspicions) Texts.sum_suspicions_on() else Texts.sum_suspicions_off())
    chosen(
        Step.ONE_OF.icon, Step.ONE_OF, onStep,
        when {
            settings.numbers && settings.questions -> Texts.sum_one_of_both()
            settings.numbers -> Texts.sum_one_of_numbers()
            settings.questions -> Texts.sum_one_of_questions()
            else -> Texts.sum_one_of_none()
        },
    )
    chosen(
        Step.LOOK.icon, Step.LOOK, onStep,
        when (settings.theme) {
            Theme.SYSTEM -> Texts.sum_look_system()
            Theme.LIGHT -> Texts.sum_look_light()
            Theme.DARK -> Texts.sum_look_dark()
        },
    )
}

private fun Node.chosen(icon: String, step: Step, onStep: (Step) -> Unit, sentence: String, key: String = step.name) = el("button", "row row-main chosen", key = key) {
    this["type"] = "button"
    on("click") { onStep(step) }
    icon(icon)
    el("span", "row-text") {
        // One element around the pieces, so that they flow as one sentence.
        el("span") { for ((words, strong) in Emphasis.pieces(sentence)) el(if (strong) "strong" else "span", text = words) }
    }
    icon(Icons.chevron_right)
}
