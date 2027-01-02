// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.Help
import io.github.alexschmitz222.detective.core.LayDown
import io.github.alexschmitz222.detective.core.OneOfSigns
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** [id] is stored, never change it. */
enum class Theme(val id: String?) { SYSTEM(null), LIGHT("light"), DARK("dark") }

/** What the user chose for the whole app. The names it is stored under never change. */
class Settings(private val store: Store) {
    /** Also here, for a browser that stores nothing. */
    private val known = mutableMapOf<String, String?>()

    /** Whether notes are covered, so that nobody else can read them. Stays as it is when the app is closed. */
    var hidden by flag("hidden", false)
        private set

    /** Whether laying the phone down has covered them, and not the user. Only then may picking it up show them. */
    var hiddenByLaying by flag("hidden_by_laying", false)
        private set
    var autoHide by flag("auto_hide", false)
    var autoShow by flag("auto_show", false)
    private var hideChoice by text("hide_angle")
    private var showChoice by text("show_angle")

    /** The angles to the table in degrees below which the notes are covered, and from which on they are shown again. */
    var hideAngle: Int
        get() = (hideChoice?.toIntOrNull() ?: LayDown.ANGLE).coerceIn(LayDown.ANGLES)
        set(value) { hideChoice = value.toString() }
    var showAngle: Int
        get() = LayDown.showFrom(hideAngle, showChoice?.toIntOrNull())
        set(value) { showChoice = value.toString() }

    /** Offer to enter suspicions. Without it one marks only the table; what was entered stays in the games. */
    var suspicions by flag("suspicions", true)

    /** The small numbers of the entries in the fields of somebody who has one of three cards. */
    var numbers by flag("numbers", true)

    /** A question mark in the empty ones of these fields. */
    var questions by flag("questions", false)

    /** Both together, for the table. */
    val oneOfSigns get() = OneOfSigns(numbers, questions)

    private var helpId by text("help")

    /** The level of help for new games: the last one that was chosen; null before that. */
    var help: Help?
        get() = Help.of(helpId)
        set(value) { helpId = value?.id }

    private var themeId by text("theme")
    var theme: Theme
        get() = Theme.entries.firstOrNull { it.id == themeId } ?: Theme.SYSTEM
        set(value) { themeId = value.id }
    private var languageTag by text("language")

    /** Null: the one of the browser. */
    var language: Language?
        get() = Language.entries.firstOrNull { it.tag == languageTag }
        set(value) { languageTag = value?.tag }

    var haptics by flag("haptics", true)
    var confetti by flag("confetti", true)
    var sound by flag("sound", true)

    /** The version whose introduction or news the user has seen; null before the first one. Stays when the settings are reset. */
    var seenVersion by text("seen_version")

    /** A new user has not seen the guide yet. Kept, so that it also comes if the page was left before. */
    var guideDue by flag("guide_due", false)

    /** The game that was open when the app was left. */
    var lastGame by text("last_game")

    /** The user does not want to be told how to install the app. */
    var installDismissed by flag("install_dismissed", false)

    fun hide(hide: Boolean, byLaying: Boolean = false) {
        hidden = hide
        hiddenByLaying = hide && byLaying
    }

    /** Everything as in a new app. What is covered stays covered. */
    fun reset() {
        for (name in listOf("auto_hide", "auto_show", "hide_angle", "show_angle", "suspicions", "numbers", "questions", "help", "theme", "language", "haptics", "confetti", "sound", "install_dismissed")) {
            known[name] = null
            store.set(name, null)
        }
    }

    private fun text(name: String) = object : ReadWriteProperty<Any?, String?> {
        override fun getValue(thisRef: Any?, property: KProperty<*>): String? = known.getOrPut(name) { store.setting(name) }
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: String?) {
            known[name] = value
            store.set(name, value)
        }
    }

    private fun flag(name: String, initial: Boolean) = object : ReadWriteProperty<Any?, Boolean> {
        private var stored by text(name)
        override fun getValue(thisRef: Any?, property: KProperty<*>): Boolean = stored?.let { it == "true" } ?: initial
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Boolean) { stored = value.toString() }
    }
}
