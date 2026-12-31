// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.util.AtomicFile
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.GameJson
import io.github.alexschmitz222.detective.core.JsonException
import io.github.alexschmitz222.detective.core.Library
import io.github.alexschmitz222.detective.core.LibraryJson
import io.github.alexschmitz222.detective.core.NewerVersionException
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/** A file in the folder of the games. */
sealed interface Stored {
    val id: String
}

data class Readable(val game: Game) : Stored {
    override val id get() = game.id
}

/** A damaged file, or one of a [newer] version of the app. It is shown and never overwritten. */
data class Unreadable(override val id: String, val newer: Boolean) : Stored

/** What cannot be read comes last. */
val newestFirst = compareByDescending<Stored> { (it as? Readable)?.game?.created ?: Long.MIN_VALUE }.thenBy { it.id }

/** The last complete version of a file that [writeWhole] writes. */
@Throws(IOException::class)
private fun File.readWhole(): String = AtomicFile(this).readFully().decodeToString()

/** The write is complete or did not happen. */
@Throws(IOException::class)
private fun File.writeWhole(text: String) {
    val file = AtomicFile(this)
    val out = file.startWrite()
    try {
        out.write(text.encodeToByteArray())
        file.finishWrite(out)
    } catch (e: IOException) {
        file.failWrite(out)
        throw e
    }
}

/** The one [file] with the user's own marks and editions. Not for the main thread. */
class LibraryStore(private val file: File) {
    /** Null: there is a file, but this version cannot read it. It must not be overwritten then. */
    fun read(): Library? = try {
        LibraryJson.read(file.readWhole())
    } catch (e: FileNotFoundException) {
        Library()
    } catch (e: NewerVersionException) {
        null
    } catch (e: JsonException) {
        null
    } catch (e: IOException) {
        null
    }

    @Throws(IOException::class)
    fun write(library: Library) = file.writeWhole(LibraryJson.write(library))
}

/** One JSON file per game in [dir]. Not for the main thread. */
class GameStore(private val dir: File) {
    /** All games, [newestFirst]. */
    fun all(): List<Stored> = dir.listFiles().orEmpty().filter { it.name.endsWith(ENDING) }.map(::read)
        .sortedWith(newestFirst)

    private fun read(file: File): Stored {
        val id = file.name.removeSuffix(ENDING)
        return try {
            val game = GameJson.read(file.readWhole())
            // Under another name it would be written to another file, and there would be two of it.
            if (game.id == id) Readable(game) else Unreadable(id, newer = false)
        } catch (e: NewerVersionException) {
            Unreadable(id, newer = true)
        } catch (e: JsonException) {
            Unreadable(id, newer = false)
        } catch (e: IOException) {
            Unreadable(id, newer = false)
        }
    }

    @Throws(IOException::class)
    fun write(game: Game) {
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("cannot create the folder for games")
        File(dir, game.id + ENDING).writeWhole(GameJson.write(game))
    }

    fun delete(id: String) = AtomicFile(File(dir, id + ENDING)).delete()

    private companion object {
        const val ENDING = ".json"
    }
}
