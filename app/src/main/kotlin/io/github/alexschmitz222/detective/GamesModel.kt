// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.alexschmitz222.detective.core.Backup
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.Help
import io.github.alexschmitz222.detective.core.Library
import io.github.alexschmitz222.detective.core.mergeInto
import io.github.alexschmitz222.detective.core.record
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
    val updates = Updates(settings, viewModelScope)
    val photo = PhotoSearch(app, viewModelScope)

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

    /** What came of the last export or import. */
    var backupNote by mutableStateOf<BackupNote?>(null)
    var backupBusy by mutableStateOf(false)
        private set

    /** Whether something is being celebrated on the screen. */
    var celebrating by mutableStateOf(false)

    /** Whether somebody has turned off the light, see [LightsOut]. */
    var dark by mutableStateOf(false)

    init {
        viewModelScope.launch {
            val read = withContext(files) { libraryStore.read() }
            library = read ?: Library()
            libraryUnreadable = read == null
            games = withContext(files) { store.all() }
        }
    }

    /** The level of help a new game begins with: the last one that was chosen, before that the one of the last round. */
    val usualHelp: Help get() = settings.help ?: games?.firstNotNullOfOrNull { (it as? Readable)?.game?.help } ?: Help.FILL

    fun game(id: String): Game? = games?.firstNotNullOfOrNull { stored -> (stored as? Readable)?.game?.takeIf { it.id == id } }

    fun save(game: Game) {
        val known = games.orEmpty()
        // Everything the user does goes through here, so nothing is missing when the game is played again.
        val stored = Readable(game(game.id)?.record(game, System.currentTimeMillis()) ?: game)
        games = if (known.any { it.id == game.id }) known.map { if (it.id == game.id) stored else it } else listOf(stored) + known
        write { store.write(stored.game) }
    }

    fun save(changed: Library) {
        if (libraryUnreadable) return
        library = changed
        write { libraryStore.write(changed) }
    }

    fun exportTo(uri: Uri) = backup {
        val backup = Backup(games.orEmpty().mapNotNull { (it as? Readable)?.game }, library)
        if (withContext(files) { BackupFile.write(getApplication(), uri, backup) }) BackupNote.Saved else BackupNote.NotSaved
    }

    fun importFrom(uri: Uri) = backup {
        when (val read = withContext(files) { BackupFile.read(getApplication(), uri) }) {
            BackupFile.Read.Newer -> BackupNote.Newer
            BackupFile.Read.Foreign -> BackupNote.Foreign
            is BackupFile.Read.Sound -> {
                val merged = read.backup.mergeInto(games.orEmpty().mapNotNull { (it as? Readable)?.game }, library)
                if (merged.library != library) save(merged.library)
                merged.added.forEach(::save)
                games = games.orEmpty().sortedWith(newestFirst)
                BackupNote.Added(merged.added.size, merged.known)
            }
        }
    }

    private fun backup(action: suspend () -> BackupNote) {
        if (backupBusy) return
        backupBusy = true
        backupNote = null
        viewModelScope.launch {
            backupNote = action()
            backupBusy = false
        }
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
