// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.alexschmitz222.detective.core.LayDown
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Chooses the angle to the table below which the notes are covered, and shows how the phone is held right now. */
@Composable
fun AnglePage(settings: AppSettings, onTick: () -> Unit, onBack: () -> Unit) = SubPage(stringResource(R.string.hide_angle), onBack, Modifier.pageWidth()) {
    val limit = settings.hideAngle
    var now by remember { mutableStateOf<Int?>(null) }
    LayDownWatch(limit, { now = it.roundToInt() }) { if (it == LayDown.Move.DOWN) onTick() }
    Text(stringResource(R.string.hide_angle_hint), style = MaterialTheme.typography.bodyMedium)
    // Side by side on a phone held sideways, so that the drawing and the slider are in sight together.
    if (with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } < LowHeight) Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium), verticalAlignment = Alignment.CenterVertically,
    ) {
        AngleDrawing(limit, now, Modifier.weight(1f))
        Column(Modifier.weight(1f), Arrangement.spacedBy(Spacing.medium)) { AngleControls(settings, now) }
    } else {
        AngleDrawing(limit, now)
        AngleControls(settings, now)
    }
}

/** What the drawing shows in words, and the ways to change it. */
@Composable
private fun AngleControls(settings: AppSettings, now: Int?) {
    val limit = settings.hideAngle
    Text(
        now?.let { stringResource(if (it < limit) R.string.angle_covered else R.string.angle_visible, it) }.orEmpty(), style = MaterialTheme.typography.titleMedium,
    )
    val below = stringResource(R.string.hide_below, limit)
    val label = stringResource(R.string.hide_angle)
    Text(below, style = MaterialTheme.typography.bodyLarge)
    Slider(
        limit.toFloat(), { settings.hideAngle = it.roundToInt() }, Modifier.semantics { contentDescription = label; stateDescription = below },
        valueRange = LayDown.ANGLES.first.toFloat()..LayDown.ANGLES.last.toFloat(),
    )
    PillButton(
        stringResource(R.string.take_angle), { now?.let { settings.hideAngle = it.coerceIn(LayDown.ANGLES) } }, icon = R.drawable.ic_eye_off_outline, enabled = now != null,
    )
}

/** The table and the phone from the side, with the part in which the notes are covered. The text below says the same. */
@Composable
private fun AngleDrawing(limit: Int, now: Int?, modifier: Modifier = Modifier) {
    val covered = MaterialTheme.colorScheme.primaryContainer
    val edge = MaterialTheme.colorScheme.primary
    val table = MaterialTheme.colorScheme.outline
    val phone = MaterialTheme.colorScheme.onSurface
    Canvas(modifier.fillMaxWidth().padding(horizontal = Spacing.large).aspectRatio(DRAWING_SHAPE)) {
        val line = AngleLine.toPx()
        val length = size.height - 2 * line
        val corner = Offset((size.width - length) / 2, size.height - line)
        fun tip(degrees: Int, share: Float = 1f) =
            corner + Offset(cos(degrees * PI / 180).toFloat(), -sin(degrees * PI / 180).toFloat()) * (length * share)
        drawArc(covered, -limit.toFloat(), limit.toFloat(), true, corner - Offset(length, length), Size(2 * length, 2 * length))
        drawLine(edge, corner, tip(limit), line / 3)
        drawLine(table, Offset(0f, corner.y + line / 2), Offset(size.width, corner.y + line / 2), line / 3)
        if (now != null) drawLine(phone, corner, tip(now, PHONE_SHARE), line, StrokeCap.Round)
    }
}

private const val DRAWING_SHAPE = 1.8f
private const val PHONE_SHARE = 0.85f
