// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.util.AtomicFile
import io.github.alexschmitz222.detective.core.Game
import io.github.alexschmitz222.detective.core.GameJson
import io.github.alexschmitz222.detective.core.JsonException
import io.github.alexschmitz222.detective.core.NewerVersionException
import java.io.File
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

/** One JSON file per game in [dir]. A write is complete or did not happen. Not for the main thread. */
class GameStore(private val dir: File) {
    /** The newest first, what cannot be read last. */
    fun all(): List<Stored> = dir.listFiles().orEmpty().filter { it.name.endsWith(ENDING) }.map(::read)
        .sortedWith(compareByDescending<Stored> { (it as? Readable)?.game?.created ?: Long.MIN_VALUE }.thenBy { it.id })

    private fun read(file: File): Stored {
        val id = file.name.removeSuffix(ENDING)
        return try {
            val game = GameJson.read(AtomicFile(file).readFully().decodeToString())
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
        val file = AtomicFile(File(dir, game.id + ENDING))
        val out = file.startWrite()
        try {
            out.write(GameJson.write(game).encodeToByteArray())
            file.finishWrite(out)
        } catch (e: IOException) {
            file.failWrite(out)
            throw e
        }
    }

    fun delete(id: String) = AtomicFile(File(dir, id + ENDING)).delete()

    private companion object {
        const val ENDING = ".json"
    }
}
