// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import io.github.alexschmitz222.detective.core.Backup
import io.github.alexschmitz222.detective.core.BackupJson
import io.github.alexschmitz222.detective.core.JsonException
import io.github.alexschmitz222.detective.core.NewerVersionException
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** The backup as a document the user picked. Not for the main thread. */
object BackupFile {
    /** Thousands of games have less; far larger files would only fill the memory. */
    private const val MAX_BYTES = 20 * 1024 * 1024

    sealed interface Read {
        class Sound(val backup: Backup) : Read
        data object Newer : Read
        /** It cannot be read, or it is something else. */
        data object Foreign : Read
    }

    fun read(context: Context, uri: Uri): Read = try {
        val stream = context.contentResolver.openInputStream(uri) ?: throw IOException("no stream")
        val bytes = stream.use { it.readAtMost(MAX_BYTES) }
        if (bytes == null) Read.Foreign else Read.Sound(BackupJson.read(bytes.decodeToString()))
    } catch (e: NewerVersionException) {
        Read.Newer
    } catch (e: JsonException) {
        foreign(e)
    } catch (e: IOException) {
        foreign(e)
    } catch (e: SecurityException) {
        foreign(e)
    }

    private fun foreign(error: Exception): Read {
        CrashLog.note("import", error)
        return Read.Foreign
    }

    /** Everything that is left in the stream, or null if that is more than [limit] bytes. */
    private fun InputStream.readAtMost(limit: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = read(buffer)
            if (count < 0) return out.toByteArray()
            if (out.size() + count > limit) return null
            out.write(buffer, 0, count)
        }
    }

    /**
     * True only after everything is written, on the disk and closed. A document that could not be filled is removed again, but
     * not an older backup that the user wanted to replace, as long as nothing was written into it.
     */
    fun write(context: Context, uri: Uri, backup: Backup): Boolean {
        val resolver = context.contentResolver
        var begun = false
        try {
            val bytes = BackupJson.write(backup).encodeToByteArray()
            val stream = resolver.openOutputStream(uri, "wt") ?: throw IOException("no stream")
            stream.use {
                begun = true
                it.write(bytes)
                it.sync()
            }
            return true
        } catch (e: IOException) {
            CrashLog.note("export", e)
        } catch (e: SecurityException) {
            CrashLog.note("export", e)
        }
        // Not every provider can read it again or delete it.
        runCatching { if (begun || resolver.openInputStream(uri)?.use { it.read() } == -1) DocumentsContract.deleteDocument(resolver, uri) }
        return false
    }

    /** A full card or stick can take everything at first and fail only here; closing would hide that. */
    private fun OutputStream.sync() {
        val descriptor = (this as? FileOutputStream)?.fd ?: return
        try {
            Os.fsync(descriptor)
        } catch (e: ErrnoException) {
            // Not a file but a pipe to the app that stores it: there is nothing to wait for.
            if (e.errno != OsConstants.EINVAL && e.errno != OsConstants.EROFS) throw IOException(e)
        }
    }
}
