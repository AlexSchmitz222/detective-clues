// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import io.github.alexschmitz222.detective.core.Edition
import io.github.alexschmitz222.detective.core.GrayImage
import io.github.alexschmitz222.detective.core.Library
import io.github.alexschmitz222.detective.core.PhotoReading
import io.github.alexschmitz222.detective.core.Recognition
import io.github.alexschmitz222.detective.core.Scan
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What came of the last photo. */
sealed interface PhotoResult {
    /** One edition or several that fit. */
    class Known(val recognition: Recognition) : PhotoResult
    class NewSheet(val draft: Edition) : PhotoResult
    data object Nothing : PhotoResult
    data object Unreadable : PhotoResult
}

/** Finds out from a photo which edition is played. The photo stays on the device, and one that was taken for this is deleted afterwards. */
class PhotoSearch(private val context: Context, private val scope: CoroutineScope) {
    private var job by mutableStateOf<Job?>(null)
    val reading: Boolean get() = job != null

    /** How many of the [Scan.VIEWS] are done. */
    var step by mutableIntStateOf(0)
        private set
    var result by mutableStateOf<PhotoResult?>(null)
        private set

    private val taken = File(context.cacheDir, "photo/photo.jpg")

    /** Where the camera app has to put its photo; [read] gets it from there. */
    fun place(): Uri {
        taken.parentFile?.mkdirs()
        return FileProvider.getUriForFile(context, "${context.packageName}.photo", taken)
    }

    /** A sheet that fits none of the [editions] becomes one of the user's own with the name [newName]. */
    fun read(photo: Uri, editions: List<Edition>, newName: String) {
        job?.cancel()
        result = null
        step = 0
        job = scope.launch {
            result = try {
                search(photo, editions, newName)
            } catch (e: IOException) {
                unreadable(e)
            } catch (e: SecurityException) {
                unreadable(e)
            }
            job = null
        }
    }

    private fun unreadable(error: Exception): PhotoResult {
        CrashLog.note("photo", error)
        return PhotoResult.Unreadable
    }

    /** Ends the search and forgets what came of it. */
    fun stop() {
        job?.cancel()
        job = null
        result = null
        taken.delete()
    }

    private suspend fun search(photo: Uri, editions: List<Edition>, newName: String): PhotoResult = withContext(Dispatchers.Default) {
        val image = try {
            gray(photo)
        } finally {
            taken.delete()
        }
        val found = PhotoReading(editions)
        TextReader(context).use { reader ->
            for (view in Scan.views(image)) {
                val enough = found.add(readInTime(reader, view))
                ensureActive()
                step++
                if (enough) break
            }
        }
        val draft = found.draft(Library.OWN + System.currentTimeMillis(), newName)
        if (found.result.editions.isNotEmpty()) PhotoResult.Known(found.result) else if (draft != null) PhotoResult.NewSheet(draft) else PhotoResult.Nothing
    }

    /** A view full of structures could take minutes, and has no names in it anyway. Nor does anybody wait who has given up. */
    private suspend fun readInTime(reader: TextReader, view: GrayImage) = coroutineScope {
        val limit = launch { try { delay(VIEW_MILLIS) } finally { reader.stop() } }
        try {
            reader.read(view)
        } finally {
            limit.cancel()
        }
    }

    /** The photo upright, without colours and as large as the recognition wants it. */
    private fun gray(photo: Uri): GrayImage {
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, photo)) { decoder, info, _ ->
            val scale = Scan.SIDE.toFloat() / maxOf(info.size.width, info.size.height)
            decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1), (info.size.height * scale).toInt().coerceAtLeast(1))
            // The points of a picture in the memory of the graphics chip cannot be read.
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        return bitmap.gray().also { bitmap.recycle() }
    }

    private fun Bitmap.gray(): GrayImage {
        val points = ByteArray(width * height)
        val row = IntArray(width)
        for (y in 0 until height) {
            getPixels(row, 0, width, 0, y, width, 1)
            for (x in 0 until width) points[y * width + x] = Scan.gray(row[x]).toByte()
        }
        return GrayImage(width, height, points)
    }

    private companion object {
        const val VIEW_MILLIS = 15_000L
    }
}
