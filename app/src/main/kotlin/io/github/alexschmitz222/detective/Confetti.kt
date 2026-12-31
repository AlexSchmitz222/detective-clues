// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** One piece shot from a horn at the bottom: where it starts, how fast and in which direction it leaves, when it goes off. */
private class Piece(
    val originX: Float, val vx: Float, val vy: Float, val wobble: Float, val spin: Float, val size: Float, val colour: Color, val delay: Float,
)

private const val DURATION_MS = 4800
private const val SECONDS = DURATION_MS / 1000f
private const val PIECES = 180

/** Confetti shot up from three horns at the bottom edge, with a [sound] if it is wanted. [onDone] when the last piece is gone. */
@Composable
fun Confetti(sound: Boolean, confetti: Boolean, onDone: () -> Unit) {
    val context = LocalContext.current
    val shown = confetti && rememberMotion()
    val pieces = remember { List(PIECES, ::piece) }
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (sound) CelebrationSound.play(context)
        if (shown) time.animateTo(SECONDS, tween(DURATION_MS, easing = LinearEasing))
        onDone()
    }
    if (shown) Canvas(Modifier.fillMaxSize()) {
        val gravity = size.height * 1.35f
        for (p in pieces) {
            val t = time.value - p.delay
            if (t <= 0f) continue
            // Thrown up with the start speed, pulled down by gravity, slowed sideways by the air; a flutter on top.
            val flutter = sin(t * 5f + p.wobble * 3f) * ConfettiFlutter.toPx() * p.wobble
            val x = p.originX * size.width + p.vx * size.height * (1f - exp(-1.6f * t)) / 1.6f + flutter
            val y = size.height - p.vy * size.height * t + 0.5f * gravity * t * t
            val fade = (1f - ((time.value - (SECONDS - 1.2f)) / 1.2f)).coerceIn(0f, 1f)
            if (y > size.height * 1.05f || fade <= 0f) continue
            rotate(p.spin * t * 360f, Offset(x, y)) {
                drawRect(p.colour.copy(alpha = fade), Offset(x - p.size / 2, y - p.size / 3), Size(p.size, p.size * 0.6f))
            }
        }
    }
}

private fun piece(number: Int): Piece {
    val (x, lean) = listOf(0.12f to 12f, 0.5f to 0f, 0.88f to -12f)[number % 3]
    val angle = Math.toRadians((lean + (Random.nextFloat() * 2f - 1f) * 24f).toDouble())
    val speed = 0.95f + Random.nextFloat() * 0.75f
    // Two bursts: the horns fire, then once more a moment later.
    val delay = (if (number < PIECES * 0.6f) 0f else 0.9f) + Random.nextFloat() * 0.25f
    return Piece(
        x, sin(angle).toFloat() * speed * 0.55f, cos(angle).toFloat() * speed, Random.nextFloat() * 2f - 1f,
        0.5f + Random.nextFloat() * 2.5f, 9f + Random.nextFloat() * 10f, ConfettiColours.random(), delay,
    )
}
