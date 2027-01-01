// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.Hyphens
import io.github.alexschmitz222.detective.core.Versions
import kotlinx.coroutines.launch

/** The pages of the introduction: one decision on each, with what it means. */
enum class Step(@param:DrawableRes val icon: Int, @param:StringRes val title: Int) {
    /** After an update instead of [WELCOME]: what is new. */
    NEWS(R.drawable.ic_party_popper, R.string.intro_news),
    WELCOME(R.drawable.ic_cards_outline, R.string.intro_welcome),
    HIDE(R.drawable.ic_eye_off_outline, R.string.intro_hide),
    LOOK(R.drawable.ic_palette, R.string.look),
    UPDATES(R.drawable.ic_update, R.string.intro_updates),
    BACKUP(R.drawable.ic_import, R.string.intro_backup),
    TIPS(R.drawable.ic_lightbulb_on_outline, R.string.intro_tips);

    companion object {
        /** Since then the notes can also be shown again by picking up the phone: new for those who had an older version. */
        private const val SHOWS_AGAIN = "0.5.0"

        /**
         * [seen]: the version the user had before, null for a new user. The offer to import is for those who have no game yet.
         * [offered]: the switch for updates was shown in an earlier version.
         */
        fun of(seen: String?, empty: Boolean, offered: Boolean): List<Step> =
            if (seen != null) listOfNotNull(NEWS, UPDATES.takeIf { !offered }, HIDE.takeIf { Versions.isNewer(SHOWS_AGAIN, seen) }) else entries.filter { it != NEWS && (it != BACKUP || empty) }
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
            ) { steps.getOrNull(index)?.let { StepContent(it, model, seen) } }
        }
        StepDots(page, steps.size, stringResource(R.string.intro_step, page + 1, steps.size, stringResource(steps[page].title)))
        Row(Modifier.fillMaxWidth().padding(Spacing.medium), verticalAlignment = Alignment.CenterVertically) {
            if (page > 0) PillButton(stringResource(R.string.back), { go(page - 1) }, Modifier)
            Spacer(Modifier.weight(1f))
            if (page == steps.lastIndex) PillButton(stringResource(R.string.start), onDone, Modifier, PillKind.Primary)
            else PillButton(stringResource(R.string.next), { go(page + 1) }, Modifier, PillKind.Primary)
        }
    }
}

@Composable
private fun ColumnScope.StepContent(step: Step, model: GamesModel, seen: String?) {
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
            Tip(R.drawable.ic_plus, R.string.tip_entry)
            Tip(R.drawable.ic_pencil_outline, R.string.tip_table)
            Tip(R.drawable.ic_lightbulb_on_outline, R.string.tip_combine)
            Tip(R.drawable.ic_play, R.string.tip_shortcut)
            Tip(R.drawable.ic_cog_outline, R.string.tip_settings)
        }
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
    Modifier.align(Alignment.CenterHorizontally).clearAndSetSemantics { contentDescription = label; liveRegion = LiveRegionMode.Polite },
    Arrangement.spacedBy(Spacing.small),
) {
    repeat(count) { index ->
        val colour = if (index == page) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        // The current one is longer too, not only of another colour.
        Box(Modifier.size(if (index == page) IntroductionDot * 3 else IntroductionDot, IntroductionDot).background(colour, CircleShape))
    }
}
