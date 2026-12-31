// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import java.util.Locale
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** [id] is stored, never change it. */
enum class ThemeMode(val id: String) { SYSTEM("system"), LIGHT("light"), DARK("dark") }

private const val LANGUAGE = "language"

private fun Context.settingsFile(): SharedPreferences = getSharedPreferences("settings", Context.MODE_PRIVATE)

/** What the user chose for the whole app. Every change is on the screen at once. */
class AppSettings(context: Context) {
    private val stored = context.settingsFile()

    /** Whether notes are covered, so that nobody else can read them. Stays as it is when the app is closed. */
    var hidden by setting(stored.getBoolean("hidden", false)) { putBoolean("hidden", it) }

    /** Cover the notes when the phone is laid down. */
    var autoHide by setting(stored.getBoolean("auto_hide", false)) { putBoolean("auto_hide", it) }

    var theme by setting(ThemeMode.entries.firstOrNull { it.id == stored.getString("theme", null) } ?: ThemeMode.SYSTEM) { putString("theme", it.id) }

    /** The colours of the wallpaper instead of the violet ones; only on Android 12 and newer. */
    var wallpaperColours by setting(stored.getBoolean("wallpaper_colours", false)) { putBoolean("wallpaper_colours", it) }

    var confetti by setting(stored.getBoolean("confetti", true)) { putBoolean("confetti", it) }

    var sound by setting(stored.getBoolean("sound", true)) { putBoolean("sound", it) }

    var haptics by setting(stored.getBoolean("haptics", true)) { putBoolean("haptics", it) }

    /** The version whose introduction or news the user has seen; null before the first one. Stays when the settings are reset. */
    var seenVersion by setting(stored.getString("seen_version", null)) { putString("seen_version", it) }

    /** A language tag, or null for the one of the system. Seen only by a new activity, see [inChosenLanguage]. */
    var language by setting(stored.getString(LANGUAGE, null)) { putString(LANGUAGE, it) }

    /** Everything as after the installation. What is covered stays covered. */
    fun reset() {
        autoHide = false
        theme = ThemeMode.SYSTEM
        wallpaperColours = false
        confetti = true
        sound = true
        haptics = true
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
