// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.Category
import io.github.alexschmitz222.detective.core.Edition
import io.github.alexschmitz222.detective.core.GrayImage
import io.github.alexschmitz222.detective.core.Library
import io.github.alexschmitz222.detective.core.PhotoReading
import io.github.alexschmitz222.detective.core.ReadLine
import io.github.alexschmitz222.detective.core.Recognition
import io.github.alexschmitz222.detective.core.Scan
import kotlin.js.Promise
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.CanvasRenderingContext2D
import org.w3c.dom.HTMLCanvasElement
import org.w3c.dom.HTMLInputElement
import org.w3c.dom.HTMLScriptElement
import org.w3c.dom.Worker
import org.w3c.files.Blob
import org.w3c.files.File

/** What came of the last photo. */
sealed interface PhotoResult {
    /** One edition or several that fit. */
    class Known(val recognition: Recognition) : PhotoResult
    class NewSheet(val draft: Edition) : PhotoResult
    data object Nothing : PhotoResult
    data object Unreadable : PhotoResult

    /** The text recognition could not be loaded. */
    data object NoReader : PhotoResult
}

/** Finds out from a photo which edition is played. The photo does not leave the browser. */
class PhotoSearch(private val onChange: () -> Unit) {
    /** How many of the [Scan.VIEWS] are done; null if nothing is being read. */
    var step: Int? = null
        private set
    var result: PhotoResult? = null
        private set
    private var reader: TextReader? = null

    /** Counts the searches, so that one that was given up changes nothing any more. */
    private var latest = 0

    fun read(photo: File, editions: List<Edition>) {
        stop()
        val search = latest
        step = 0
        onChange()
        fun end(with: PhotoResult) {
            if (search != latest) return
            stop()
            result = with
            onChange()
        }
        gray(photo).then({ image ->
            val found = PhotoReading(editions)
            val views = Scan.views(image).iterator()
            fun next() {
                if (search != latest) return
                if (!views.hasNext()) return end(outcome(found))
                val reader = reader ?: TextReader().also { reader = it }
                reader.read(views.next()).then({ lines ->
                    if (search == latest) {
                        // One that took too long has been given up; the next view gets a new one.
                        if (lines == null) this.reader = null
                        step = (step ?: 0) + 1
                        onChange()
                        if (found.add(lines.orEmpty())) end(outcome(found)) else next()
                    }
                }, { error -> console.warn("no text recognition", error); end(PhotoResult.NoReader) })
            }
            next()
        }, { error -> console.warn("no picture", error); end(PhotoResult.Unreadable) })
    }

    /** Ends the search and forgets what came of it. */
    fun stop() {
        latest++
        reader?.close()
        reader = null
        step = null
        result = null
    }

    private fun outcome(found: PhotoReading): PhotoResult {
        val draft = found.draft(Library.OWN + now(), Texts.photo_edition_name())
        return if (found.result.editions.isNotEmpty()) PhotoResult.Known(found.result) else if (draft != null) PhotoResult.NewSheet(draft) else PhotoResult.Nothing
    }

    /** The photo upright, without colours and as large as the recognition wants it. */
    private fun gray(photo: File): Promise<GrayImage> = window.createImageBitmap(photo).then { picture ->
        val scale = Scan.SIDE.toDouble() / maxOf(picture.width, picture.height)
        val canvas = document.createElement("canvas") as HTMLCanvasElement
        canvas.width = (picture.width * scale).toInt().coerceAtLeast(1)
        canvas.height = (picture.height * scale).toInt().coerceAtLeast(1)
        val paper = canvas.getContext("2d", js("({willReadFrequently: true})")) as CanvasRenderingContext2D
        paper.drawImage(picture, 0.0, 0.0, canvas.width.toDouble(), canvas.height.toDouble())
        picture.close()
        val colors = paper.getImageData(0.0, 0.0, canvas.width.toDouble(), canvas.height.toDouble()).data.asDynamic()
        GrayImage(canvas.width, canvas.height, ByteArray(canvas.width * canvas.height) { index ->
            fun part(at: Int) = colors[index * 4 + at].unsafeCast<Int>()
            Scan.gray((part(3) shl 24) or (part(0) shl 16) or (part(1) shl 8) or part(2)).toByte()
        })
    }
}

// What the app uses of Tesseract.js.
private external interface Box { val x0: Int; val y0: Int; val x1: Int; val y1: Int }
private external interface Line { val text: String; val confidence: Double; val bbox: Box }
private external interface Paragraph { val lines: Array<Line> }
private external interface Block { val paragraphs: Array<Paragraph> }
private external interface PageData { val blocks: Array<Block>? }
private external interface Page { val data: PageData }
private external interface TesseractWorker {
    fun setParameters(parameters: dynamic): Promise<Any?>
    fun recognize(image: Blob, options: dynamic, output: dynamic): Promise<Page>
    val worker: Worker
}

/** In JavaScript the promise of a promise is the same as the promise. */
private fun <T, S> Promise<T>.thenWait(next: (T) -> Promise<S>): Promise<S> = then(next).unsafeCast<Promise<S>>()

/** Reads text with Tesseract, which is loaded only now: it is fifteen times as large as the app itself. */
private class TextReader {
    private val worker: Promise<TesseractWorker> by lazy(::load)
    private var used = false

    /** Null if it took too long. A view full of structures could take minutes, and has no names in it anyway. */
    fun read(view: GrayImage): Promise<List<ReadLine>?> {
        used = true
        return worker.thenWait { worker ->
            val limit = Promise<Page?> { resolve, _ -> window.setTimeout({ resolve(null) }, VIEW_MILLIS) }
            Promise.race(arrayOf(worker.recognize(Blob(arrayOf(view.file())), js("({})"), js("({text: false, blocks: true})")), limit))
        }.then { page -> if (page == null) close(); page?.let { lines(it.data) } }
    }

    fun close() {
        // Ended by itself and not through the library, which fails if a picture is just on its way to it.
        if (used) worker.then({ it.worker.terminate() }, {})
    }

    private fun lines(page: PageData): List<ReadLine> = page.blocks.orEmpty().flatMap { it.paragraphs.toList() }.flatMap { it.lines.toList() }.map { line ->
        val box = line.bbox
        ReadLine(line.text.trim(), line.confidence.toFloat(), (box.x0 + box.x1) / 2, (box.y0 + box.y1) / 2, box.y1 - box.y0)
    }

    private fun load(): Promise<TesseractWorker> = script().thenWait {
        val options = js("({})")
        options.workerPath = "$FOLDER/worker.min.js"
        options.corePath = "$FOLDER/tesseract-core-simd-lstm.js"
        options.langPath = FOLDER
        options.gzip = false
        // The service worker keeps the files already, and a worker that is no file is not allowed here.
        options.cacheMethod = "none"
        options.workerBlobURL = false
        // Without this an error would be thrown where nobody can catch it, and come here as well.
        options.errorHandler = { _: dynamic -> }
        window.asDynamic().Tesseract.createWorker("deu", LSTM_ONLY, options).unsafeCast<Promise<TesseractWorker>>()
    }.thenWait { worker ->
        // Names are scattered over a board, and on a sheet they stand in the cells of a table.
        worker.setParameters(js("({tessedit_pageseg_mode: '11', user_defined_dpi: '300'})")).then { worker }
    }

    private fun script(): Promise<Unit> = Promise { resolve, reject ->
        if (window.asDynamic().Tesseract != null) resolve(Unit)
        else {
            val script = document.createElement("script") as HTMLScriptElement
            script.src = "$FOLDER/tesseract.min.js"
            script.addEventListener("load", { resolve(Unit) })
            script.addEventListener("error", { script.remove(); reject(Error("not loaded")) })
            document.head?.append(script)
        }
    }

    private companion object {
        const val FOLDER = "ocr"
        const val LSTM_ONLY = 1
        const val VIEW_MILLIS = 30_000
    }
}

/** Takes or picks a photo and shows what was found on it. Nothing is taken over before the user agrees. */
fun Node.photoSheet(app: App, onChoose: (Edition) -> Unit) {
    val search = app.photo
    fun Node.photoButton(text: String, icon: String, camera: Boolean) = el("label", "pill") {
        icon(icon)
        el("span", text = text)
        el("input", "file") {
            this["type"] = "file"
            this["accept"] = "image/*"
            this["capture"] = "environment".takeIf { camera }
            on("change") { event ->
                val input = event.target as HTMLInputElement
                input.files?.item(0)?.let { search.read(it, app.library.allEditions) }
                // The same one can be chosen again afterwards.
                input.value = ""
            }
        }
    }
    sheet(Texts.photo_title(), app::closeSheet, "photo", footer = {
        if (search.step != null) button("pill", Texts.cancel(), key = "stop") { search.stop(); app.draw() }
        else {
            // A computer has no camera that could look at the table.
            if (window.navigator.maxTouchPoints > 0) photoButton(Texts.photo_take(), Icons.camera_outline, true)
            photoButton(Texts.photo_pick(), Icons.image_outline, false)
        }
    }) {
        el("div", "photo") {
            this["role"] = "status"
            when (val result = search.result) {
                null -> search.step.let { step ->
                    if (step == null) {
                        el("p", text = Texts.photo_hint())
                        el("p", "small", Texts.web_photo_private())
                    } else el("p", text = Texts.photo_reading())
                }
                is PhotoResult.Known -> known(result.recognition, onChoose)
                is PhotoResult.NewSheet -> newSheet(app, result.draft, onChoose)
                PhotoResult.Nothing -> outcome(Outcome(false, Texts.photo_nothing()))
                PhotoResult.Unreadable -> outcome(Outcome(false, Texts.photo_unreadable()))
                PhotoResult.NoReader -> outcome(Outcome(false, Texts.web_photo_offline()))
            }
        }
        // Not in the part that is read out with every change.
        search.step?.let { step ->
            el("progress") {
                this["aria-label"] = Texts.photo_reading()
                this["max"] = Scan.VIEWS.toString()
                this["value"] = step.toString()
            }
        }
    }
}

/** One edition to agree to, or several to choose from. */
private fun Node.known(found: Recognition, onChoose: (Edition) -> Unit) {
    fun count(edition: Edition) = Texts.photo_count(found.found(edition).size, found.expected(edition).size)
    val only = found.editions.singleOrNull()
    if (only == null) {
        outcome(Outcome(true, Texts.photo_several()))
        for (edition in found.editions) row(words(editionTitle(edition)), below = listOf(count(edition)), key = edition.key, onTap = { onChoose(edition) })
    } else {
        outcome(Outcome(true, Texts.photo_known(editionTitle(only))))
        el("p", text = count(only))
        val missing = found.expected(only) - found.found(only).toSet()
        if (missing.isNotEmpty()) el("p", text = Texts.photo_missing(missing.joinToString { it.name }))
        button("pill primary", Texts.photo_use()) { onChoose(only) }
    }
}

private fun Node.newSheet(app: App, draft: Edition, onChoose: (Edition) -> Unit) {
    outcome(Outcome(true, Texts.photo_new()))
    val (persons, weapons, rooms) = Category.entries.map { kind -> draft.cards.count { it.category == kind } }
    el("p", text = Texts.photo_new_text(persons, weapons, rooms))
    if (app.libraryUnreadable) return problem(Texts.library_unreadable())
    button("pill primary", Texts.photo_new_use()) {
        // Kept at once, so that nothing is lost, and then corrected by the user.
        val saved = app.save(app.library.putEdition(draft))
        onChoose(draft)
        app.open(Route.Edit(draft.key))
        // The choice has closed the sheet that told it.
        if (!saved) app.open(Sheet.NotSaved)
    }
}
