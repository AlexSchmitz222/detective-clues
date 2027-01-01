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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import io.github.alexschmitz222.detective.core.Confetti

/** Confetti shot up from three horns at the bottom edge, with a [sound] if it is wanted. [onDone] when the last piece is gone. */
@Composable
fun Confetti(sound: Boolean, confetti: Boolean, onDone: () -> Unit) {
    val context = LocalContext.current
    val shown = confetti && rememberMotion()
    val pieces = remember { Confetti.pieces() }
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (sound) CelebrationSound.play(context)
        if (shown) time.animateTo(Confetti.SECONDS.toFloat(), tween((Confetti.SECONDS * 1000).toInt(), easing = LinearEasing))
        onDone()
    }
    if (shown) Canvas(Modifier.fillMaxSize()) {
        for (piece in pieces) {
            val place = piece.at(time.value.toDouble(), size.width.toDouble(), size.height.toDouble(), ConfettiFlutter.toPx().toDouble()) ?: continue
            val middle = Offset(place.x.toFloat(), place.y.toFloat())
            val width = piece.size.toFloat()
            rotate(place.turn.toFloat(), middle) {
                drawRect(ConfettiColours[piece.colour % ConfettiColours.size], middle - Offset(width / 2, width / 3), Size(width, width * 0.6f), place.alpha.toFloat())
            }
        }
    }
}
