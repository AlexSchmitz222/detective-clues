// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.Library
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** All games, the user's own marks and editions, and the settings. Every change is on the screen at once and written in the background. */
class GamesModel(app: Application) : AndroidViewModel(app) {
    private val store = GameStore(File(app.filesDir, "games"))
    private val libraryStore = LibraryStore(File(app.filesDir, "library.json"))
    val settings = AppSettings(app)

    /** Null until they are read. */
    var games by mutableStateOf<List<Stored>?>(null)
        private set

    /** The last change could not be written; the user is told. */
    var saveFailed by mutableStateOf(false)

    /** The user's own marks and editions; empty until they are read, and if they cannot be. */
    var library by mutableStateOf(Library())
        private set

    /** The file with them is damaged or of a newer version. It is left as it is, so nothing can be changed. */
    var libraryUnreadable by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            val read = withContext(files) { libraryStore.read() }
            library = read ?: Library()
            libraryUnreadable = read == null
            games = withContext(files) { store.all() }
        }
    }

    fun game(id: String): Game? = games?.firstNotNullOfOrNull { stored -> (stored as? Readable)?.game?.takeIf { it.id == id } }

    fun save(game: Game) {
        val known = games.orEmpty()
        val stored = Readable(game)
        games = if (known.any { it.id == game.id }) known.map { if (it.id == game.id) stored else it } else listOf(stored) + known
        write { store.write(game) }
    }

    fun save(changed: Library) {
        if (libraryUnreadable) return
        library = changed
        write { libraryStore.write(changed) }
    }

    private fun write(action: () -> Unit) {
        writing.launch {
            try {
                action()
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
        /** One after the other, so that an older state never overwrites a newer one. */
        val files = Dispatchers.IO.limitedParallelism(1)

        /** Outlives the screen: the last change before the app is closed must be written too. */
        val writing = CoroutineScope(SupervisorJob() + files)
    }
}
