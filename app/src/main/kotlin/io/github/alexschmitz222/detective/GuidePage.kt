// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.round
import io.github.alexschmitz222.detective.core.Aim
import io.github.alexschmitz222.detective.core.Cell
import io.github.alexschmitz222.detective.core.GUIDE_TAP_AT
import io.github.alexschmitz222.detective.core.Guide
import io.github.alexschmitz222.detective.core.GuideTimes
import io.github.alexschmitz222.detective.core.Lesson
import io.github.alexschmitz222.detective.core.Library
import io.github.alexschmitz222.detective.core.NoteSheet
import io.github.alexschmitz222.detective.core.Picture
import io.github.alexschmitz222.detective.core.Scene
import io.github.alexschmitz222.detective.core.Topic
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/** What the finger of the guide points at, and where it is on the screen. */
class Target {
    var aim: Aim? by mutableStateOf(null)
        private set

    /** Where to tap it, in the window; null until it is on the screen. */
    var place: Offset? by mutableStateOf(null)
    val seeker = BringIntoViewRequester()

    fun take(next: Aim) {
        if (next == aim) return
        aim = next
        place = null
    }
}

/** Tells the [target] where this is, if the finger points [at] it. */
fun Modifier.aimedAt(target: Target?, at: Aim): Modifier =
    if (target?.aim != at) this else bringIntoViewRequester(target.seeker).onGloballyPositioned {
        target.place = it.positionInRoot() + Offset(it.size.width / 2f, it.size.height * GUIDE_TAP_AT.toFloat())
    }

/** "How to use the app": a finger shows the handgrips, one on each page. Shown after the first introduction and whenever it is asked for. */
@Composable
fun GuidePage(model: GamesModel, onDone: () -> Unit) {
    val language = LocalConfiguration.current.locales[0].language
    val me = stringResource(R.string.guide_me)
    val lessons = remember(language, me) { Guide.lessons(language, me, model.usualHelp, model.settings.suspicions) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    val lesson = lessons[page]
    BackHandler(page > 0) { page-- }
    val words = @Composable { modifier: Modifier -> Words(lesson, page == lessons.lastIndex, modifier) }
    /** [room]: the height in which the picture can be seen. */
    val picture = @Composable { room: Int, modifier: Modifier -> key(page) { Demonstration(lesson, lessons.any { it.topic == Topic.SUSPICION }, model.library, room, modifier) } }
    // Each page begins at its top.
    val scroll = key(page) { rememberScrollState() }
    val bar: @Composable ColumnScope.() -> Unit = { StepBar(page, lessons.size, stringResource(title(lesson)), stringResource(R.string.start), { page = it }, onDone) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxHeight < LowHeight) Row {
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Skip(page < lessons.lastIndex, onDone)
                words(Modifier.weight(1f).verticalScroll(scroll))
                bar()
            }
            picture(Int.MAX_VALUE, Modifier.weight(1f).fillMaxHeight().padding(Spacing.small))
        } else Column(Modifier.pageWidth()) {
            Skip(page < lessons.lastIndex, onDone)
            Stacked(scroll, Modifier.weight(1f)) { room ->
                words(Modifier)
                picture(room, Modifier.padding(Spacing.small))
            }
            bar()
        }
    }
}

/** The words and below them the picture, which takes the room that is left. With large letters that can be too little; then both scroll. */
@Composable
private fun Stacked(scroll: ScrollState, modifier: Modifier, content: @Composable (room: Int) -> Unit) = BoxWithConstraints(modifier) {
    val room = constraints.maxHeight
    Layout({ content(room) }, Modifier.verticalScroll(scroll)) { (words, picture), limits ->
        val above = words.measure(limits.copy(minHeight = 0))
        val below = picture.measure(Constraints.fixed(limits.maxWidth, maxOf(room - above.height, GuidePicture.roundToPx())))
        layout(limits.maxWidth, above.height + below.height) {
            above.place(0, 0)
            below.place(0, above.height)
        }
    }
}

private const val LARGE_FONT = 1.5f

/** How much of what could be seen of the picture is enough to begin, see [Demonstration]. */
private const val IN_SIGHT = 0.9f

/** What this is, and the way out. On the last page the button is gone, but keeps its place, so that nothing jumps. */
@Composable
private fun Skip(possible: Boolean, onSkip: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(horizontal = Spacing.medium, vertical = Spacing.small).heightIn(min = TouchTarget),
    Arrangement.spacedBy(Spacing.small), Alignment.CenterVertically,
) {
    // With large letters it would take the room from what matters.
    if (LocalDensity.current.fontScale < LARGE_FONT) Text(
        stringResource(R.string.guide), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
    ) else Spacer(Modifier.weight(1f))
    if (possible) PillButton(stringResource(R.string.skip), onSkip, Modifier)
}

/** All that is to know is said here: the picture beside it is silent for TalkBack. */
@Composable
private fun Words(lesson: Lesson, last: Boolean, modifier: Modifier) = Column(
    modifier.fillMaxWidth().padding(horizontal = Spacing.medium), Arrangement.spacedBy(Spacing.small),
) {
    Text(stringResource(title(lesson)), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall.copy(hyphens = Hyphens.None))
    Text(stringResource(text(lesson)), style = MaterialTheme.typography.bodyLarge)
    if (last) Text(stringResource(R.string.guide_where), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@StringRes
private fun title(lesson: Lesson): Int = when (lesson.topic) {
    Topic.BEGIN -> R.string.guide_begin
    Topic.CARDS -> R.string.guide_cards
    Topic.CROSS -> R.string.guide_cross
    Topic.TICK -> R.string.guide_tick
    Topic.ROW -> if (lesson.taps.isEmpty()) R.string.guide_row else R.string.guide_row_self
    Topic.FIX -> R.string.guide_fix
    Topic.SUSPICION -> R.string.guide_suspicion
    Topic.ONE_OF -> R.string.guide_one_of
    Topic.SOLUTION -> R.string.guide_solution
    Topic.HIDE -> R.string.guide_hide
}

@StringRes
private fun text(lesson: Lesson): Int = when (lesson.topic) {
    Topic.BEGIN -> R.string.guide_begin_text
    Topic.CARDS -> R.string.guide_cards_text
    Topic.CROSS -> R.string.guide_cross_text
    Topic.TICK -> R.string.guide_tick_text
    Topic.ROW -> if (lesson.taps.isEmpty()) R.string.guide_row_text else R.string.guide_row_self_text
    Topic.FIX -> R.string.guide_fix_text
    Topic.SUSPICION -> R.string.guide_suspicion_text
    Topic.ONE_OF -> R.string.guide_one_of_text
    Topic.SOLUTION -> R.string.guide_solution_text
    Topic.HIDE -> R.string.guide_hide_text
}

/**
 * The [lesson] as a moving picture of the app. It plays a few times by itself; without animations it is a still one. With [suspicions]
 * there is a button for them, where it does not take the room from the table. Where the words leave it no place on the screen, it waits until
 * the user has scrolled down to it in the [room]: to show what it does, it scrolls too, and that would take the words away.
 */
@Composable
private fun Demonstration(lesson: Lesson, suspicions: Boolean, library: Library, room: Int, modifier: Modifier) {
    val motion = rememberMotion()
    val target = remember { Target() }
    /** How many taps have been made. */
    var done by remember { mutableIntStateOf(if (motion) 0 else lesson.still) }
    var round by remember { mutableIntStateOf(0) }
    var over by remember { mutableStateOf(false) }
    val finger = remember { Finger() }
    var inSight by remember { mutableStateOf(false) }
    LaunchedEffect(round) {
        val taps = lesson.taps
        if (taps.isEmpty()) return@LaunchedEffect
        if (!motion) { target.take(taps[(lesson.still - 1).coerceAtLeast(0)].at); finger.way.snapTo(1f); return@LaunchedEffect }
        over = false
        repeat(GuideTimes.ROUNDS) {
            done = 0
            delay(GuideTimes.READ.toLong())
            taps.forEachIndexed { index, tap ->
                snapshotFlow { inSight }.first { it }
                finger.goTo(target, tap.at)
                finger.press.animateTo(1f, tween(GuideTimes.PRESS))
                done = index + 1
                finger.press.animateTo(0f, tween(GuideTimes.PRESS))
                delay(GuideTimes.LOOK.toLong())
            }
            delay(GuideTimes.REST.toLong())
        }
        over = true
    }
    val shape = MaterialTheme.shapes.medium
    Box(modifier.onGloballyPositioned { inSight = it.boundsInRoot().height >= minOf(it.size.height, room) * IN_SIGHT }) {
        Surface(Modifier.fillMaxSize().border(Spacing.hair, MaterialTheme.colorScheme.outlineVariant, shape), shape) {
            BoxWithConstraints(
                // Only to look at: no touch, no keyboard and no TalkBack gets in.
                Modifier.fillMaxSize().clearAndSetSemantics {}.focusProperties { canFocus = false }
                    .onGloballyPositioned { finger.origin = it.positionInRoot(); if (finger.from == null) finger.from = Offset(it.size.width * FingerRest.x, it.size.height * FingerRest.y) },
            ) {
                val button = lesson.topic == Topic.SUSPICION || suspicions && maxHeight >= LowHeight
                Scenery(lesson.picture(done), if (motion) lesson.changed(done) else lesson.changed(done, since = 0), button, library, target)
                Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures {} })
            }
        }
        // Over the edge too, where something stands at the bottom. In the end it gives way to the button, which stands there as well.
        if (lesson.taps.isNotEmpty() && !over) Hand(finger, target)
        if (over) PillButton(
            stringResource(R.string.guide_again), { round++ }, Modifier.align(Alignment.BottomCenter).padding(Spacing.medium), icon = R.drawable.ic_refresh,
        )
    }
}

/** Where the finger is: on its [way] from where it was to what it points at, which may move meanwhile. */
private class Finger {
    /** The corner of the picture in the window; all other places are within the picture. */
    var origin by mutableStateOf(Offset.Zero)
    var from: Offset? by mutableStateOf(null)
    val way = Animatable(0f)

    /** 0: in the air, 1: on the screen. */
    val press = Animatable(0f)

    fun place(target: Target): Offset {
        val start = from ?: Offset.Zero
        return target.place?.let { lerp(start, it - origin, way.value) } ?: start
    }

    suspend fun goTo(target: Target, aim: Aim) {
        if (target.aim == aim && way.value == 1f) return
        from = place(target)
        way.snapTo(0f)
        target.take(aim)
        snapshotFlow { target.place }.filterNotNull().first()
        target.seeker.bringIntoView()
        way.animateTo(1f, tween(GuideTimes.MOVE))
    }
}

/** What points at something: a finger, or the pointer of a mouse where there is nothing to touch. [tip]: as a share of the symbol's size. */
private enum class Pointer(@param:DrawableRes val symbol: Int, val tip: Offset) {
    FINGER(R.drawable.ic_cursor_pointer, Offset(11f / 24f, 3f / 24f)),
    MOUSE(R.drawable.ic_cursor_default, Offset(6.5f / 24f, 2.5f / 24f)),
}

@Composable
private fun pointer() = if (LocalConfiguration.current.touchscreen == Configuration.TOUCHSCREEN_NOTOUCH) Pointer.MOUSE else Pointer.FINGER
private const val PRESSED_SCALE = 0.85f

/** Where it waits at the beginning, as a share of the picture. */
private val FingerRest = Offset(0.8f, 0.7f)

@Composable
private fun BoxScope.Hand(finger: Finger, target: Target) {
    val colors = MaterialTheme.colorScheme
    val pointer = pointer()
    val modifier = Modifier.align(Alignment.TopStart)
    Box(
        modifier.clearAndSetSemantics {}.offset { finger.place(target).round() - IntOffset(GuideRing.roundToPx() / 2, GuideRing.roundToPx() / 2) }.size(GuideRing)
            .graphicsLayer { alpha = finger.press.value; scaleX = finger.press.value; scaleY = finger.press.value }
            .border(TableSizes.changedFrame + GuideEdge, colors.surface, CircleShape).padding(GuideEdge).border(TableSizes.changedFrame, colors.primary, CircleShape),
    )
    Box(
        modifier.offset { (finger.place(target) - pointer.tip * GuideFinger.toPx()).round() }
            .graphicsLayer {
                transformOrigin = TransformOrigin(pointer.tip.x, pointer.tip.y)
                scaleX = 1f - (1f - PRESSED_SCALE) * finger.press.value
                scaleY = scaleX
            },
    ) {
        // An edge in the colour of the page, so that it can be seen on everything.
        for (x in listOf(-GuideEdge, GuideEdge)) for (y in listOf(-GuideEdge, GuideEdge)) SymbolIcon(
            pointer.symbol, null, Modifier.offset(x, y), GuideFinger, colors.surface,
        )
        SymbolIcon(pointer.symbol, null, size = GuideFinger, tint = colors.onSurface)
    }
}

/** The part of the app that the finger shows something in, built from the same pieces as the app. Below the table there can be the [button] for suspicions. */
@Composable
private fun Scenery(picture: Picture, changed: Set<Cell>, button: Boolean, library: Library, target: Target) = Column(Modifier.fillMaxSize()) {
    val game = picture.game
    @Composable fun Title(@StringRes text: Int, tools: @Composable () -> Unit = {}) =
        Box(Modifier.padding(horizontal = Spacing.medium)) { PageHeader(stringResource(text), null, tools) }
    when (picture.scene) {
        Scene.GAMES -> {
            Title(R.string.app_name)
            Spacer(Modifier.weight(1f))
            PillButton(
                stringResource(R.string.new_game), {}, Modifier.fillMaxWidth().padding(Spacing.medium).aimedAt(target, Aim.NewGame), PillKind.Primary, R.drawable.ic_plus,
            )
        }
        Scene.NAMES -> {
            Title(R.string.new_game)
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.medium), Arrangement.spacedBy(Spacing.small)) {
                game.players.forEachIndexed { index, player ->
                    val label = stringResource(if (player.id == game.me) R.string.player_me else R.string.player_number, index + 1)
                    OutlinedTextField(player.name, {}, Modifier.fillMaxWidth(), readOnly = true, label = { Text(label) }, singleLine = true)
                }
            }
        }
        Scene.CARDS -> {
            Title(R.string.my_cards)
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.medium), Arrangement.spacedBy(Spacing.small)) {
                CardChoice(game.cards, game.myCards.toList(), target) {}
            }
        }
        Scene.TABLE -> {
            val list = rememberLazyListState()
            val sheet = remember(game) { NoteSheet(game, emptyMap()) }
            val aimed = (target.aim as? Aim.Field)?.cell?.card
            LaunchedEffect(aimed) { if (aimed != null) list.show(game, setOf(aimed)) }
            LaunchedEffect(changed) { list.show(game, changed.map { it.card }.toSet()) }
            Title(R.string.table) { Box(Modifier.aimedAt(target, Aim.Eye)) { HideButton(picture.covered) {} } }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (picture.covered) EmptyState(R.drawable.ic_eye_off_outline, stringResource(R.string.hidden_note), Modifier.align(Alignment.Center))
                else TablePage(sheet, library, list, Idle, changed, target)
            }
            if (button) PillButton(
                stringResource(R.string.add_suspicion), {}, Modifier.fillMaxWidth().padding(Spacing.medium).aimedAt(target, Aim.AddSuspicion), PillKind.Primary, R.drawable.ic_plus,
            )
        }
    }
}

/** With these the fields look as in a game, but nothing happens: the finger is only a picture. */
private val Idle = TableActions({}, {}, {}, {}, { _, _ -> })
