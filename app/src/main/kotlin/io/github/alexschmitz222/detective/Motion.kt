// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.content.Context
import android.provider.Settings
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch

/** False when the user turned animations off in the system: then nothing moves. */
fun Context.wantsMotion(): Boolean = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f

@Composable
fun rememberMotion(): Boolean {
    val context = LocalContext.current
    return remember { context.wantsMotion() }
}

private object Motion {
    const val FADE_IN = 220
    const val FADE_OUT = 110
    /** So the old page has left before the new one appears. */
    const val DELAY = 70
    const val SLIDE_OUT = 200
    /** At the end of the back gesture the page is this much smaller, and moved by this share of its width. */
    const val BACK_SHRINK = 0.1f
    const val BACK_SHIFT = 0.05f
    fun <T> soft() = spring<T>(stiffness = Spring.StiffnessMediumLow)
}

/** A short slide with a fade, forwards or back. Calm on purpose: it only tells where the user went. */
fun <T> pageTransition(motion: Boolean, depth: (T) -> Int): AnimatedContentTransitionScope<T>.() -> ContentTransform = {
    if (!motion) EnterTransition.None togetherWith ExitTransition.None
    else {
        val way = if (depth(targetState) >= depth(initialState)) 1 else -1
        (fadeIn(tween(Motion.FADE_IN, Motion.DELAY)) + slideInHorizontally(Motion.soft()) { way * it / 10 }) togetherWith
            (fadeOut(tween(Motion.FADE_OUT)) + slideOutHorizontally(tween(Motion.SLIDE_OUT)) { -way * it / 10 })
    }
}

/** Back that shows where it leads: while the finger is on its way the page shrinks and follows it, and lets go of it softly. */
@Composable
fun rememberBackSwipe(enabled: Boolean, onBack: () -> Unit): Modifier {
    val motion = rememberMotion()
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    PredictiveBackHandler(enabled) { events ->
        try {
            events.collect { if (motion) progress.snapTo(it.progress) }
            onBack()
        } finally {
            // Also after a cancelled gesture, whose own coroutine has ended.
            scope.launch { progress.animateTo(0f, Motion.soft()) }
        }
    }
    return Modifier.graphicsLayer {
        scaleX = 1f - Motion.BACK_SHRINK * progress.value
        scaleY = scaleX
        translationX = size.width * Motion.BACK_SHIFT * progress.value
    }
}
