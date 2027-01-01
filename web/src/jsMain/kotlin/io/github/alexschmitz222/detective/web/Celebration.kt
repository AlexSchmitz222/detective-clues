// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.Confetti
import io.github.alexschmitz222.detective.core.Fanfare
import kotlin.math.PI
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.CanvasRenderingContext2D
import org.w3c.dom.HTMLCanvasElement

/** The end of a won game: confetti over everything, and a fanfare. */
object Party {
    private const val FLUTTER = 14.0
    private var running = false

    fun begin(confetti: Boolean, sound: Boolean) {
        if (running) return
        if (sound) play()
        if (confetti && !window.matchMedia("(prefers-reduced-motion: reduce)").matches) fly()
    }

    private fun fly() {
        val canvas = document.createElement("canvas") as HTMLCanvasElement
        canvas.className = "confetti"
        canvas.setAttribute("aria-hidden", "true")
        document.body?.append(canvas)
        running = true
        val colours = window.getComputedStyle(canvas).getPropertyValue("--colours").split(',').map { it.trim() }
        val pieces = Confetti.pieces()
        val context = canvas.getContext("2d") as CanvasRenderingContext2D
        val scale = window.devicePixelRatio
        canvas.width = (canvas.clientWidth * scale).toInt()
        canvas.height = (canvas.clientHeight * scale).toInt()
        var start: Double? = null
        fun frame(now: Double) {
            val seconds = (now - (start ?: now.also { start = it })) / 1000
            if (seconds >= Confetti.SECONDS) { canvas.remove(); running = false; return }
            context.setTransform(1.0, 0.0, 0.0, 1.0, 0.0, 0.0)
            context.clearRect(0.0, 0.0, canvas.width.toDouble(), canvas.height.toDouble())
            for (piece in pieces) {
                val place = piece.at(seconds, canvas.width.toDouble(), canvas.height.toDouble(), FLUTTER * scale) ?: continue
                context.setTransform(1.0, 0.0, 0.0, 1.0, place.x, place.y)
                context.rotate(place.turn * PI / 180)
                context.globalAlpha = place.alpha
                context.fillStyle = colours[piece.colour % colours.size]
                context.fillRect(-piece.size / 2, -piece.size / 3, piece.size, piece.size * 0.6)
            }
            window.requestAnimationFrame(::frame)
        }
        window.requestAnimationFrame(::frame)
    }

    /** Without a sound the end of the game is still a good one. */
    private fun play() = try {
        val kind = window.asDynamic().AudioContext
        val audio = js("new kind()")
        val sound = Fanfare.samples()
        val buffer = audio.createBuffer(1, sound.size, Fanfare.RATE)
        buffer.copyToChannel(sound, 0)
        val source = audio.createBufferSource()
        source.buffer = buffer
        source.connect(audio.destination)
        source.onended = { audio.close() }
        source.start()
    } catch (e: Throwable) {
        console.info("no sound", e)
    }
}
