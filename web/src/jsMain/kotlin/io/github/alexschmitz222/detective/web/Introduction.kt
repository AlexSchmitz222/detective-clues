// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.Versions

/** The pages of the introduction: one decision on each, with what it means. */
enum class Step(val icon: String, private val message: Message) {
    /** After an update instead of all others: what is new. */
    NEWS(Icons.party_popper, Texts.intro_news),
    WELCOME(Icons.cards_outline, Texts.intro_welcome),
    HIDE(Icons.eye_off_outline, Texts.intro_hide),
    LOOK(Icons.palette, Texts.look),
    BACKUP(Icons.import, Texts.intro_backup),
    TIPS(Icons.lightbulb_on_outline, Texts.intro_tips);

    val title get() = message()
}

/** The way through the [steps]. [since]: the version the user had before. */
class Tour private constructor(val steps: List<Step>, val since: String? = null) {
    var at = 0

    companion object {
        /** At the start of the app: for new users, and after an update; else null. */
        fun toBegin(seen: String?, empty: Boolean): Tour? = when {
            seen == null -> again(empty)
            Versions.isNewer(VERSION, seen) -> Tour(listOf(Step.NEWS), seen)
            else -> null
        }

        /** The offer to import is for those who have no game yet. */
        fun again(empty: Boolean) = Tour(Step.entries.filter { it != Step.NEWS && (it != Step.BACKUP || empty) })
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
        content(app, step, tour.since)
    }
    el("footer", "foot tour-foot") {
        if (tour.steps.size > 1) el("div", "dots") {
            // For a screen reader one sentence instead, read out on each page.
            el("span", "unseen", Texts.intro_step(tour.at + 1, tour.steps.size, step.title)) { this["role"] = "status" }
            for (index in tour.steps.indices) el("span", if (index == tour.at) "step now" else "step")
        }
        el("div", "tour-buttons") {
            if (tour.at > 0) button("pill", Texts.back(), key = "back") { go(tour.at - 1) }
            if (tour.at == tour.steps.lastIndex) button("pill primary", Texts.start(), key = "on", onTap = app::endTour)
            else button("pill primary", Texts.next(), key = "on") { go(tour.at + 1) }
        }
    }
}

private fun Node.content(app: App, step: Step, since: String?) {
    when (step) {
        Step.NEWS -> for (release in app.news(since)) release(release)
        Step.WELCOME -> {
            el("p", text = Texts.intro_welcome_text())
            el("p", text = Texts.intro_privacy())
            languageChoice(app)
        }
        Step.HIDE -> {
            el("p", text = Texts.intro_hide_text())
            autoHideSwitches(app)
        }
        Step.LOOK -> themeChoice(app)
        Step.BACKUP -> {
            el("p", text = Texts.intro_backup_text())
            importButton(app)
            outcome(app)
        }
        Step.TIPS -> for ((icon, text) in listOf(
            Icons.plus to Texts.tip_entry(), Icons.pencil_outline to Texts.tip_table(), Icons.lightbulb_on_outline to Texts.tip_combine(),
            Icons.play to Texts.web_tip_reopen(), Icons.cog_outline to Texts.tip_settings(),
        )) el("div", "tip") { icon(icon); el("p", text = text) }
    }
}
