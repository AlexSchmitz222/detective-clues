// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.withStyle
import io.github.alexschmitz222.detective.core.Emphasis
import io.github.alexschmitz222.detective.core.Versions
import kotlinx.coroutines.launch

/**
 * The pages of the introduction: one decision on each, with what it means. [since]: the version that brought the latest new setting of the
 * page. Whoever had an older one sees the page once more after the update.
 */
enum class Step(@param:DrawableRes val icon: Int, @param:StringRes val title: Int, private val since: String? = null) {
    /** After an update instead of [WELCOME]: what is new. */
    NEWS(R.drawable.ic_party_popper, R.string.intro_news),
    WELCOME(R.drawable.ic_cards_outline, R.string.intro_welcome),
    /** Since 0.5.0 picking up the phone can show the notes again. */
    HIDE(R.drawable.ic_eye_off_outline, R.string.intro_hide, "0.5.0"),
    /** The levels of help are from 0.9.0, but there they were only told about. */
    PLAY(R.drawable.ic_cards_outline, R.string.intro_play, "0.9.1"),
    ONE_OF(R.drawable.ic_help, R.string.intro_one_of, "0.12.0"),
    LOOK(R.drawable.ic_palette, R.string.look),
    UPDATES(R.drawable.ic_update, R.string.intro_updates),
    BACKUP(R.drawable.ic_import, R.string.intro_backup),
    TIPS(R.drawable.ic_lightbulb_on_outline, R.string.intro_tips),

    /** What was chosen on the pages before, to check it once more. */
    DONE(R.drawable.ic_check_circle_outline, R.string.intro_done);

    companion object {
        /**
         * [seen]: the version the user had before, null for a new user. The offer to import is for those who have no game yet.
         * [offered]: the switch for updates was shown in an earlier version.
         */
        fun of(seen: String?, empty: Boolean, offered: Boolean): List<Step> =
            if (seen == null) entries.filter { it != NEWS && (it != BACKUP || empty) }
            else entries.filter { it == NEWS || it == UPDATES && !offered || it.since != null && Versions.isNewer(it.since, seen) }
    }
}

/** Shown at the first start, after an update, and again from the settings. Skipping it leaves everything as it is. */
@Composable
fun Introduction(model: GamesModel, seen: String?, onDone: () -> Unit) {
    // As it was at the beginning: after an import the page with its outcome must not go away.
    val empty = rememberSaveable { model.games.isNullOrEmpty() }
    val offered = rememberSaveable { model.settings.updateOffered }
    val steps = Step.of(seen, empty, offered)
    val pager = rememberPagerState { steps.size }
    val scope = rememberCoroutineScope()
    val page = pager.currentPage.coerceAtMost(steps.lastIndex)
    // Only who has seen the switch has agreed to it; whoever skips the page stays offline.
    LaunchedEffect(pager.settledPage) { if (steps.indexOf(Step.UPDATES) in 0..pager.settledPage) model.settings.updateOffered = true }
    fun go(to: Int) { scope.launch { pager.animateScrollToPage(to) } }
    BackHandler(page > 0) { go(page - 1) }
    Column(Modifier.fillMaxSize().pageWidth()) {
        // On the last page the button is gone, but keeps its place, so that nothing jumps.
        Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.medium, vertical = Spacing.small).heightIn(min = TouchTarget)) {
            Spacer(Modifier.weight(1f))
            if (page < steps.lastIndex) PillButton(stringResource(R.string.skip), onDone, Modifier)
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.Top) { index ->
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.medium, vertical = Spacing.small),
                Arrangement.spacedBy(Spacing.medium),
            ) { steps.getOrNull(index)?.let { step -> StepContent(step, model, seen) { go(steps.indexOf(it)) } } }
        }
        StepBar(page, steps.size, stringResource(steps[page].title), stringResource(R.string.start), ::go, onDone)
    }
}

/** Below the pages that are turned one by one: how far one is, and the ways back and on. On the last one it says [done]. */
@Composable
fun ColumnScope.StepBar(page: Int, count: Int, title: String, done: String, onGo: (Int) -> Unit, onDone: () -> Unit) {
    StepDots(page, count, stringResource(R.string.intro_step, page + 1, count, title))
    Row(Modifier.fillMaxWidth().padding(Spacing.medium), verticalAlignment = Alignment.CenterVertically) {
        if (page > 0) PillButton(stringResource(R.string.back), { onGo(page - 1) }, Modifier)
        Spacer(Modifier.weight(1f))
        if (page == count - 1) PillButton(done, onDone, Modifier, PillKind.Primary)
        else PillButton(stringResource(R.string.next), { onGo(page + 1) }, Modifier, PillKind.Primary)
    }
}

@Composable
private fun ColumnScope.StepContent(step: Step, model: GamesModel, seen: String?, onStep: (Step) -> Unit) {
    Box(Modifier.size(IntroductionIcon).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), Alignment.Center) {
        SymbolIcon(step.icon, null, size = IntroductionIcon / 2, tint = MaterialTheme.colorScheme.onPrimaryContainer)
    }
    // A headline wraps between words.
    Text(stringResource(step.title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall.copy(hyphens = Hyphens.None))
    when (step) {
        Step.NEWS -> {
            val locale = LocalConfiguration.current.locales[0]
            for (release in rememberReleases(since = seen)) Release(release, locale)
        }
        Step.WELCOME -> {
            Body(R.string.intro_welcome_text)
            Body(R.string.intro_privacy)
            LanguageChoice(model.settings)
        }
        Step.HIDE -> {
            Body(R.string.intro_hide_text)
            AutoHideToggles(model.settings)
        }
        Step.PLAY -> {
            Body(R.string.intro_play_text)
            HelpChoice(model.usualHelp) { model.settings.help = it }
            SuspicionsToggle(model.settings)
        }
        Step.ONE_OF -> {
            Body(R.string.intro_one_of_text)
            OneOfToggles(model.settings)
        }
        Step.LOOK -> {
            ThemeChoice(model.settings)
            WallpaperToggle(model.settings)
        }
        Step.UPDATES -> {
            Body(R.string.intro_updates_text)
            UpdateToggle(model, model.settings.updateProposal)
        }
        Step.BACKUP -> {
            Body(R.string.intro_backup_text)
            ImportButton(model)
            BackupOutcome(model)
        }
        Step.TIPS -> {
            Tip(R.drawable.ic_camera_outline, R.string.tip_photo)
            Tip(R.drawable.ic_pencil_outline, R.string.tip_table)
            Tip(R.drawable.ic_help_circle_outline, R.string.tip_signs)
            Tip(R.drawable.ic_flag_checkered, R.string.tip_finish)
            Tip(R.drawable.ic_account_multiple_outline, R.string.tip_again)
            Tip(R.drawable.ic_play, R.string.tip_shortcut)
            Tip(R.drawable.ic_cog_outline, R.string.tip_settings)
        }
        Step.DONE -> {
            Body(R.string.intro_done_text)
            Summary(model, onStep)
        }
    }
}

/** What was chosen, in plain sentences. Each leads back to its page, to change it. */
@Composable
private fun Summary(model: GamesModel, onStep: (Step) -> Unit) = Group(R.string.intro_summary) {
    val settings = model.settings
    Chosen(
        R.drawable.ic_translate, Step.WELCOME, onStep,
        when (settings.language) {
            "de" -> R.string.sum_language_de
            "en" -> R.string.sum_language_en
            else -> R.string.sum_language_system
        },
    )
    Chosen(
        Step.HIDE.icon, Step.HIDE, onStep,
        when {
            !settings.autoHide || !LocalContext.current.noticesLayingDown() -> R.string.sum_hide_self
            settings.autoShow -> R.string.sum_hide_show
            else -> R.string.sum_hide
        },
    )
    Chosen(R.drawable.ic_lightbulb_on_outline, Step.PLAY, onStep, stringResource(R.string.sum_help, stringResource(helpName(model.usualHelp))))
    Chosen(Step.PLAY.icon, Step.PLAY, onStep, if (settings.suspicions) R.string.sum_suspicions_on else R.string.sum_suspicions_off)
    Chosen(
        Step.ONE_OF.icon, Step.ONE_OF, onStep,
        when {
            settings.numbers && settings.questions -> R.string.sum_one_of_both
            settings.numbers -> R.string.sum_one_of_numbers
            settings.questions -> R.string.sum_one_of_questions
            else -> R.string.sum_one_of_none
        },
    )
    Chosen(
        Step.LOOK.icon, Step.LOOK, onStep,
        when (settings.theme) {
            ThemeMode.SYSTEM -> R.string.sum_look_system
            ThemeMode.LIGHT -> R.string.sum_look_light
            ThemeMode.DARK -> R.string.sum_look_dark
        },
        R.string.sum_wallpaper.takeIf { settings.wallpaperColours && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S },
    )
    Chosen(Step.UPDATES.icon, Step.UPDATES, onStep, if (settings.updateCheck) R.string.sum_updates_on else R.string.sum_updates_off)
}

@Composable
private fun Chosen(@DrawableRes icon: Int, step: Step, onStep: (Step) -> Unit, @StringRes text: Int, @StringRes more: Int? = null) =
    Chosen(icon, step, onStep, listOfNotNull(text, more).map { stringResource(it) }.joinToString("\n"))

@Composable
private fun Chosen(@DrawableRes icon: Int, step: Step, onStep: (Step) -> Unit, text: String) {
    val primary = MaterialTheme.colorScheme.primary
    // The chosen words are bold too, not only of another colour.
    val sentence = buildAnnotatedString {
        for ((words, strong) in Emphasis.pieces(text)) {
            if (strong) withStyle(SpanStyle(primary, fontWeight = FontWeight.Bold)) { append(words) } else append(words)
        }
    }
    FilledRow(Modifier.clickable(onClickLabel = stringResource(R.string.change), role = Role.Button) { onStep(step) }) {
        ListItem(
            headlineContent = { Text(sentence) }, modifier = it, leadingContent = { SymbolIcon(icon, null, tint = primary) },
            trailingContent = { SymbolIcon(R.drawable.ic_chevron_right, null) }, colors = rowColors(),
        )
    }
}

@Composable
private fun Body(@StringRes text: Int) = Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)

@Composable
private fun Tip(@DrawableRes icon: Int, @StringRes text: Int) = Row(horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
    SymbolIcon(icon, null, tint = MaterialTheme.colorScheme.primary)
    Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
}

/** How far one is: dots for the eye, [label] for TalkBack, read out on each change. */
@Composable
private fun ColumnScope.StepDots(page: Int, count: Int, label: String) = Row(
    Modifier.align(Alignment.CenterHorizontally).padding(top = Spacing.small).clearAndSetSemantics { contentDescription = label; liveRegion = LiveRegionMode.Polite },
    Arrangement.spacedBy(Spacing.small),
) {
    repeat(count) { index ->
        val colour = if (index == page) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        // The current one is longer too, not only of another colour.
        Box(Modifier.size(if (index == page) IntroductionDot * 3 else IntroductionDot, IntroductionDot).background(colour, CircleShape))
    }
}
