// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** The app's only screen. After a change of the language call `recreate()`. */
class AppActivity : ComponentActivity() {
    private val model: GamesModel by viewModels()

    /** What a shortcut at the app icon asked for, until it is done. */
    private var wanted by mutableStateOf<Shortcut?>(null)

    override fun attachBaseContext(base: Context) {
        val localized = base.inChosenLanguage()
        // Dates follow the default, not the context.
        Locale.setDefault(localized.resources.configuration.locales[0])
        super.attachBaseContext(localized)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // The intent stays when the screen is built again, but what it asked for was done.
        if (savedInstanceState == null) wanted = Shortcut.of(intent)
        var crash by mutableStateOf(CrashLog.files.unseen())
        setContent {
            val report = crash
            // The model reads the games: if that is what crashes, the report must still be shown.
            if (report != null) Themed(isSystemInDarkTheme(), false) { CrashScreen(report) { CrashLog.files.markSeen(); crash = null } }
            else {
                val dark = when (model.settings.theme) {
                    ThemeMode.SYSTEM -> isSystemInDarkTheme()
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                }
                Themed(dark, model.settings.wallpaperColours) { MainScreen(model, wanted) { wanted = null } }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        wanted = Shortcut.of(intent) ?: wanted
    }

    @Composable
    private fun Themed(dark: Boolean, wallpaper: Boolean, content: @Composable () -> Unit) {
        // The clock and the other symbols of the system follow the theme of the app, not the one of the system.
        LaunchedEffect(dark) {
            val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
            enableEdgeToEdge(style, style)
        }
        DetectiveTheme(dark, wallpaper, content)
    }
}

/** The shortcuts at the app icon (res/xml/shortcuts.xml). */
enum class Shortcut(private val action: String) {
    CONTINUE("io.github.alexschmitz222.detective.action.CONTINUE"), NEW("io.github.alexschmitz222.detective.action.NEW");

    companion object {
        fun of(intent: Intent?): Shortcut? = entries.firstOrNull { it.action == intent?.action }
    }
}
