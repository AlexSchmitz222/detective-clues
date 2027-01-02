// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import io.github.alexschmitz222.detective.core.Help
import io.github.alexschmitz222.detective.core.LayDown
import io.github.alexschmitz222.detective.core.OneOfSigns
import java.util.Locale
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** [id] is stored, never change it. */
enum class ThemeMode(val id: String) { SYSTEM("system"), LIGHT("light"), DARK("dark") }

private const val LANGUAGE = "language"
private const val UPDATE_CHECK = "update_check"
private const val SHOW_ANGLE = "show_angle"
private const val HELP = "help"

private fun Context.settingsFile(): SharedPreferences = getSharedPreferences("settings", Context.MODE_PRIVATE)

/** What the user chose for the whole app. Every change is on the screen at once. */
class AppSettings(context: Context) {
    private val stored = context.settingsFile()

    /** Whether notes are covered, so that nobody else can read them. Stays as it is when the app is closed. */
    var hidden by setting(stored.getBoolean("hidden", false)) { putBoolean("hidden", it) }
        private set

    /** Whether laying the phone down has covered them, and not the user. Only then may picking it up show them. */
    var hiddenByLaying by setting(stored.getBoolean("hidden_by_laying", false)) { putBoolean("hidden_by_laying", it) }
        private set

    /** Cover the notes when the phone is laid down. */
    var autoHide by setting(stored.getBoolean("auto_hide", false)) { putBoolean("auto_hide", it) }

    /** The angle to the table in degrees below which they are covered. */
    var hideAngle by setting(stored.getInt("hide_angle", LayDown.ANGLE).coerceIn(LayDown.ANGLES)) { putInt("hide_angle", it) }

    /** What the user chose for [showAngle]; null: nothing yet. */
    private var showAngleChoice by setting(if (stored.contains(SHOW_ANGLE)) stored.getInt(SHOW_ANGLE, 0) else null) { choice ->
        if (choice == null) remove(SHOW_ANGLE) else putInt(SHOW_ANGLE, choice)
    }

    /** The angle to the table in degrees from which on they are shown again. Without a choice it follows [hideAngle]. */
    var showAngle: Int
        get() = LayDown.showFrom(hideAngle, showAngleChoice)
        set(value) {
            showAngleChoice = value
        }

    /** Show them again when it is picked up, if laying it down has covered them. */
    var autoShow by setting(stored.getBoolean("auto_show", false)) { putBoolean("auto_show", it) }

    /** Offer to enter suspicions. Without it one marks only the table; what was entered stays in the games. */
    var suspicions by setting(stored.getBoolean("suspicions", true)) { putBoolean("suspicions", it) }

    /** The small numbers of the entries in the fields of somebody who has one of three cards. */
    var numbers by setting(stored.getBoolean("numbers", true)) { putBoolean("numbers", it) }

    /** A question mark in the empty ones of these fields. */
    var questions by setting(stored.getBoolean("questions", false)) { putBoolean("questions", it) }

    /** Both together, for the table. */
    val oneOfSigns get() = OneOfSigns(numbers, questions)

    /** The level of help for new games: the last one that was chosen; null before that. */
    var help by setting(Help.of(stored.getString(HELP, null))) { if (it == null) remove(HELP) else putString(HELP, it.id) }

    var theme by setting(ThemeMode.entries.firstOrNull { it.id == stored.getString("theme", null) } ?: ThemeMode.SYSTEM) { putString("theme", it.id) }

    /** The colours of the wallpaper instead of the violet ones; only on Android 12 and newer. */
    var wallpaperColours by setting(stored.getBoolean("wallpaper_colours", false)) { putBoolean("wallpaper_colours", it) }

    var confetti by setting(stored.getBoolean("confetti", true)) { putBoolean("confetti", it) }

    var sound by setting(stored.getBoolean("sound", true)) { putBoolean("sound", it) }

    var haptics by setting(stored.getBoolean("haptics", true)) { putBoolean("haptics", it) }

    /** The version whose introduction or news the user has seen; null before the first one. Stays when the settings are reset. */
    var seenVersion by setting(stored.getString("seen_version", null)) { putString("seen_version", it) }

    /** A new user has not seen the guide yet. Kept, so that it also comes if the app was closed before. */
    var guideDue by setting(stored.getBoolean("guide_due", false)) { putBoolean("guide_due", it) }

    /** What the user chose about looking for updates; null: nothing yet. */
    private var updateChoice by setting(if (stored.contains(UPDATE_CHECK)) stored.getBoolean(UPDATE_CHECK, true) else null) { choice ->
        if (choice == null) remove(UPDATE_CHECK) else putBoolean(UPDATE_CHECK, choice)
    }

    /** The introduction has shown the switch for it. Before that the app never goes online, not even after a reset. */
    var updateOffered by setting(stored.getBoolean("update_offered", false)) { putBoolean("update_offered", it) }

    /** Ask GitHub for a newer version when the app is opened. */
    var updateCheck: Boolean
        get() = updateChoice ?: updateOffered
        set(value) {
            updateChoice = value
        }

    /** What the introduction shows, which becomes [updateCheck] with [updateOffered]. */
    val updateProposal: Boolean get() = updateChoice ?: true

    /** The newer version the user does not want to hear of again. */
    var dismissedUpdate by setting(stored.getString("dismissed_update", null)) { putString("dismissed_update", it) }

    /** A language tag, or null for the one of the system. Seen only by a new activity, see [inChosenLanguage]. */
    var language by setting(stored.getString(LANGUAGE, null)) { putString(LANGUAGE, it) }

    fun hide(hide: Boolean, byLaying: Boolean = false) {
        hidden = hide
        hiddenByLaying = hide && byLaying
    }

    /** Everything as after the installation. What is covered stays covered. */
    fun reset() {
        autoHide = false
        autoShow = false
        hideAngle = LayDown.ANGLE
        showAngleChoice = null
        suspicions = true
        numbers = true
        questions = false
        help = null
        theme = ThemeMode.SYSTEM
        wallpaperColours = false
        confetti = true
        sound = true
        haptics = true
        updateChoice = null
        dismissedUpdate = null
        language = null
    }

    private fun <T> setting(initial: T, store: SharedPreferences.Editor.(T) -> Unit) = object : ReadWriteProperty<Any?, T> {
        private var state by mutableStateOf(initial)
        override fun getValue(thisRef: Any?, property: KProperty<*>): T = state
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
            state = value
            stored.edit { store(value) }
        }
    }
}

/** This context in the language the user chose. Without a choice the system decides. */
fun Context.inChosenLanguage(): Context {
    val language = settingsFile().getString(LANGUAGE, null) ?: return this
    return createConfigurationContext(Configuration(resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) })
}
