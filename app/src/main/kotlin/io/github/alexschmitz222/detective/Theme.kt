// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import io.github.alexschmitz222.detective.core.Tint

private val RoundedShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** The violet base palette of Material 3, which goes with the logo, or the colours of the [wallpaper] where Android has them. */
@Composable
fun DetectiveTheme(dark: Boolean, wallpaper: Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colours = when {
        wallpaper && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colours, shapes = RoundedShapes, typography = HyphenatedTypography, content = content)
}

/**
 * Long German words (Heizungsrohr, Billardzimmer) must break at a syllable, not after any letter, when the column is narrow
 * or the font large; the system's hyphenation does that for the app's language.
 */
private val HyphenatedTypography = Typography().run {
    fun TextStyle.hyphenated() = copy(hyphens = Hyphens.Auto, lineBreak = LineBreak.Paragraph)
    copy(
        displayLarge = displayLarge.hyphenated(), displayMedium = displayMedium.hyphenated(), displaySmall = displaySmall.hyphenated(),
        headlineLarge = headlineLarge.hyphenated(), headlineMedium = headlineMedium.hyphenated(), headlineSmall = headlineSmall.hyphenated(),
        titleLarge = titleLarge.hyphenated(), titleMedium = titleMedium.hyphenated(), titleSmall = titleSmall.hyphenated(),
        bodyLarge = bodyLarge.hyphenated(), bodyMedium = bodyMedium.hyphenated(), bodySmall = bodySmall.hyphenated(),
        labelLarge = labelLarge.hyphenated(), labelMedium = labelMedium.hyphenated(), labelSmall = labelSmall.hyphenated(),
    )
}

/** The small symbol inside a button or chip (next to its text). */
val SmallIcon = 18.dp

/** The dot before the name of a person. */
val TintDot = 12.dp

/** The colours of the pieces on the board, the same in light and dark. Always with a frame: some are close to the background. */
fun Tint.color(): Color = when (this) {
    Tint.RED -> Color(0xFFD32F2F)
    Tint.YELLOW -> Color(0xFFFFCA28)
    Tint.WHITE -> Color(0xFFFFFFFF)
    Tint.GREEN -> Color(0xFF2E9E40)
    Tint.BLUE -> Color(0xFF1E6FD9)
    Tint.PURPLE -> Color(0xFF7B1FA2)
    Tint.PINK -> Color(0xFFF48FB1)
}

/** The confetti: the colours of the pieces on the board, and how far a piece of paper sways. */
val ConfettiColours = listOf(Tint.RED, Tint.YELLOW, Tint.GREEN, Tint.BLUE, Tint.PURPLE, Tint.PINK).map { it.color() }
val ConfettiFlutter = 14.dp

/** The symbol at the top of a page of the introduction, and the dots that say how far one is. */
val IntroductionIcon = 72.dp
val IntroductionDot = 8.dp

/** The finger that shows the handgrips in the guide, the ring around what it taps, and the edge that sets both off. */
val GuideFinger = 48.dp
val GuideRing = 64.dp
val GuideEdge = 2.dp

/** The least height of the picture in the guide. */
val GuidePicture = 300.dp

/** The few distances of the app: between items in a group, between groups, and the outer margin of a page. */
object Spacing {
    val hair = 1.dp
    val tiny = 4.dp
    val small = 8.dp
    val medium = 16.dp
    val large = 24.dp
}

/** No page gets wider: longer lines are hard to read. Only the table of a game fills the window. */
val PageWidth = 720.dp

/** The table of a game. */
object TableSizes {
    /** The smallest field, also the smallest area that is easy to hit. */
    val field = 48.dp
    /**
     * The column with the names of the cards at normal font size. It grows with the font, up to [NAME_SHARE] of the width, and
     * gives way down to [nameMin] if all columns fit then without scrolling.
     */
    val name = 148.dp
    val nameMin = 124.dp
    /** Around a field that has changed, when a game is played again. */
    val changedFrame = 3.dp
    const val NAME_SHARE = 0.4f
    /** The columns grow with the font too, but not without end: they can be scrolled, yet one should see several. */
    const val MAX_COLUMN_SCALE = 1.6f
}

/** Below this height (a phone held sideways) the main button moves into the header, so that the table keeps its room. */
val LowHeight = 480.dp

/** The phone in the drawing of the angle; the other lines are thinner. */
val AngleLine = 10.dp

/** Without light, see LightsOut.kt. The same colours in light and dark: it is night. */
object Night {
    val room = Color(0xFF0E0B14)
    val light = Color(0xFFFFE7A8)
    val text = Color(0xFFE6E0E9)
    /** How far the torch reaches. */
    val reach = 130.dp
    val cat = 96.dp
    val paw = 28.dp
    val step = 44.dp
    /** The shortest movement that is a swipe. */
    val swipe = 80.dp
}

/** How strong the text of a row is that cannot be used right now. Less would not have the contrast of 4.5 : 1. */
const val GREY = 0.8f

/** The strokes that mark the stops of a slider: their size, and how far they are from the middle of it. */
object SliderMarks {
    val width = 2.dp
    val height = 10.dp
    val away = 12.dp
    /** The handle of a Material slider. Its middle is at the stop, so the first one is half of it away from the edge. */
    val handle = 4.dp
    /** The round end of its track: the stops between the first and the last share only what lies between both ends. */
    val end = 8.dp
}

/** The least height of what can be tapped. */
val TouchTarget = 48.dp

/** The most that the text of a note above the table may take from it. */
val NoteHeight = 96.dp

/** What is said about a step of a game that is played again; the same height for all, so that the table stays in its place. */
val ReplayText = 136.dp

/** From this width on, divided by the size of the font, all questions about a suspicion fit even with symbols on the cards. */
val ChipSymbolsWidth = 400.dp
