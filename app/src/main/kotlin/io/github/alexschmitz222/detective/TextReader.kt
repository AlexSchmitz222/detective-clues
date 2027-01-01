// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.content.Context
import com.googlecode.tesseract.android.ResultIterator
import com.googlecode.tesseract.android.TessBaseAPI
import com.googlecode.tesseract.android.TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE
import io.github.alexschmitz222.detective.core.GrayImage
import io.github.alexschmitz222.detective.core.ReadLine
import java.io.File
import java.io.IOException

/** Reads text on the device with Tesseract. Everything but [stop] blocks and belongs to one thread in the background. */
class TextReader(context: Context) : AutoCloseable {
    private val api: TessBaseAPI
    private var closed = false

    init {
        val data = trainingData(context)
        api = TessBaseAPI()
        if (!api.init(data.path, LANGUAGE, TessBaseAPI.OEM_LSTM_ONLY)) {
            api.recycle()
            throw IOException("the recognition did not start")
        }
        // Names are scattered over a board, and on a sheet they stand in the cells of a table.
        api.pageSegMode = TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT
        api.setVariable("user_defined_dpi", "300")
    }

    /** Empty if it was told to [stop]. */
    fun read(view: GrayImage): List<ReadLine> {
        api.setImage(view.points, view.width, view.height, 1, view.width)
        // Of all that read, only this one can be stopped. What it returns is not needed.
        api.getHOCRText(0) ?: return emptyList()
        val lines = api.resultIterator ?: return emptyList()
        return try {
            lines.begin()
            buildList { do line(lines)?.let(::add) while (lines.next(RIL_TEXTLINE)) }
        } finally {
            lines.delete()
        }
    }

    private fun line(at: ResultIterator): ReadLine? {
        val text = at.getUTF8Text(RIL_TEXTLINE)?.trim().orEmpty()
        if (text.isEmpty()) return null
        val box = at.getBoundingRect(RIL_TEXTLINE)
        return ReadLine(text, at.confidence(RIL_TEXTLINE), box.centerX(), box.centerY(), box.height())
    }

    /** Ends [read] soon; from any thread. */
    @Synchronized
    fun stop() {
        if (!closed) api.stop()
    }

    @Synchronized
    override fun close() {
        closed = true
        api.recycle()
    }

    private companion object {
        const val LANGUAGE = "deu"

        /** The library wants a file, so the one in the app is copied once and again when an update brings another. */
        fun trainingData(context: Context): File {
            val name = "tessdata/$LANGUAGE.traineddata"
            val root = context.noBackupFilesDir
            val file = File(root, name)
            val bytes = context.assets.open(name).use { it.readBytes() }
            if (file.length() != bytes.size.toLong()) {
                file.parentFile?.mkdirs()
                val part = File(root, "$name.part")
                part.writeBytes(bytes)
                if (!part.renameTo(file)) throw IOException("the training data could not be put in its place")
            }
            return root
        }
    }
}
