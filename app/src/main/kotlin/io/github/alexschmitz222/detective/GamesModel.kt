// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.alexschmitz222.detective.core.Game
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** All games and what the user chose for the whole app. Every change is on the screen at once and written in the background. */
class GamesModel(app: Application) : AndroidViewModel(app) {
    private val store = GameStore(File(app.filesDir, "games"))
    private val settings = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** Null until they are read. */
    var games by mutableStateOf<List<Stored>?>(null)
        private set

    /** The last change could not be written; the user is told. */
    var saveFailed by mutableStateOf(false)

    private var covered by mutableStateOf(settings.getBoolean(HIDDEN, false))

    /** Whether notes are covered, so that nobody else can read them. Stays as it is when the app is closed. */
    var hidden: Boolean
        get() = covered
        set(value) {
            covered = value
            settings.edit { putBoolean(HIDDEN, value) }
        }

    init {
        viewModelScope.launch { games = withContext(files) { store.all() } }
    }

    fun game(id: String): Game? = games?.firstNotNullOfOrNull { stored -> (stored as? Readable)?.game?.takeIf { it.id == id } }

    fun save(game: Game) {
        val known = games.orEmpty()
        val stored = Readable(game)
        games = if (known.any { it.id == game.id }) known.map { if (it.id == game.id) stored else it } else listOf(stored) + known
        writing.launch {
            try {
                store.write(game)
            } catch (e: IOException) {
                withContext(Dispatchers.Main) { saveFailed = true }
            }
        }
    }

    fun delete(id: String) {
        games = games.orEmpty().filter { it.id != id }
        writing.launch { store.delete(id) }
    }

    private companion object {
        const val HIDDEN = "hidden"

        /** One after the other, so that an older state never overwrites a newer one. */
        val files = Dispatchers.IO.limitedParallelism(1)

        /** Outlives the screen: the last change before the app is closed must be written too. */
        val writing = CoroutineScope(SupervisorJob() + files)
    }
}
