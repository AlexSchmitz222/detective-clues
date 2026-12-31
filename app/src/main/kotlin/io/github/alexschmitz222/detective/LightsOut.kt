// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import io.github.alexschmitz222.detective.core.Prowl
import io.github.alexschmitz222.detective.core.SwipeCode
import kotlin.random.Random

/** Calls [onCode] when somebody swipes the [SwipeCode]. It only watches: everything below works as ever. */
fun Modifier.swipeCode(onCode: () -> Unit): Modifier = pointerInput(Unit) {
    val code = SwipeCode()
    awaitEachGesture {
        val from = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position
        var to = from
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.firstOrNull()?.let { to = it.position }
        } while (event.changes.any { it.pressed })
        if (code.swipe(to.x - from.x, to.y - from.y, Night.swipe.toPx())) onCode()
    }
}

/** A hidden surprise over everything: somebody has turned off the light. The finger is a torch, and there are traces. */
@Composable
fun LightsOut(onFound: () -> Unit, onDone: () -> Unit) {
    var found by rememberSaveable { mutableStateOf(false) }
    BackHandler(onBack = onDone)
    if (found) Culprit(onDone) else DarkRoom(onDone) {
        found = true
        onFound()
    }
}

@Composable
private fun DarkRoom(onDone: () -> Unit, onFound: () -> Unit) {
    // Shares of the room, so that the cat stays where it is when the phone is turned.
    val across = rememberSaveable { 0.2f + Random.nextFloat() * 0.6f }
    val down = rememberSaveable { 0.3f + Random.nextFloat() * 0.3f }
    var torch by remember { mutableStateOf<Offset?>(null) }
    val paw = painterResource(R.drawable.ic_paw)
    val cat = painterResource(R.drawable.ic_cat)
    Box(
        Modifier.fillMaxSize().background(Night.room).pointerInput(Unit) {
            awaitEachGesture {
                torch = awaitFirstDown().position
                do {
                    val event = awaitPointerEvent()
                    event.changes.forEach { it.consume() }
                    event.changes.firstOrNull()?.let { torch = it.position }
                    val hiding = Offset(size.width * across, size.height * down)
                    if (torch?.let { (it - hiding).getDistance() < Night.cat.toPx() / 2 } == true) onFound()
                } while (event.changes.any { it.pressed })
            }
        },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val light = torch ?: return@Canvas
            val reach = Night.reach.toPx()
            drawCircle(Brush.radialGradient(listOf(Night.light.copy(alpha = 0.35f), Color.Transparent), light, reach), reach, light)
            val hiding = Offset(size.width * across, size.height * down)
            for (print in Prowl.paws(size.width, size.height, hiding.x, hiding.y, Night.step.toPx(), Night.cat.toPx()))
                lit(paw, Offset(print.x, print.y), Night.paw.toPx(), print.degrees, light, reach)
            lit(cat, hiding, Night.cat.toPx(), 0f, light, reach)
        }
        Row(
            Modifier.safeDrawingPadding().fillMaxWidth().padding(Spacing.medium), Arrangement.spacedBy(Spacing.medium), Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.dark_question), color = Night.text, style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.dark_hint), color = Night.text, style = MaterialTheme.typography.bodyLarge)
            }
            ToolButton(R.drawable.ic_close_thick, stringResource(R.string.close), onDone)
        }
    }
}

/** Draws [thing] around [at], the brighter the nearer it is to the [light]; beyond [reach] there is nothing to see. */
private fun DrawScope.lit(thing: Painter, at: Offset, side: Float, degrees: Float, light: Offset, reach: Float) {
    val bright = 1f - (at - light).getDistance() / reach
    if (bright <= 0f) return
    withTransform({
        rotate(degrees, at)
        translate(at.x - side / 2, at.y - side / 2)
    }) { with(thing) { draw(Size(side, side), bright, ColorFilter.tint(Night.light)) } }
}

@Composable
private fun Culprit(onDone: () -> Unit) = Box(
    // Takes every touch, so that nothing below is used by accident.
    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } },
    Alignment.Center,
) {
    Column(
        Modifier.safeDrawingPadding().pageWidth().verticalScroll(rememberScrollState()).padding(Spacing.large),
        Arrangement.spacedBy(Spacing.large), Alignment.CenterHorizontally,
    ) {
        SymbolIcon(R.drawable.ic_cat, null, size = Night.cat, tint = MaterialTheme.colorScheme.primary)
        Text(
            stringResource(R.string.dark_solved), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center,
        )
        PillButton(stringResource(R.string.close_case), onDone, Modifier, PillKind.Primary)
    }
}
