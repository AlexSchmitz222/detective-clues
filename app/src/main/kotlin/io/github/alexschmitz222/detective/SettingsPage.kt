// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.Hyphens
import io.github.alexschmitz222.detective.core.Changelog
import io.github.alexschmitz222.detective.core.ChangelogRelease
import io.github.alexschmitz222.detective.core.Help
import io.github.alexschmitz222.detective.core.Versions
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The groups in the order, with the names and symbols, of Path Quest and Plate Quest; "at the table" stands where they have the collecting. */
@Composable
fun SettingsPage(settings: AppSettings, onBack: () -> Unit, onOpen: (Page) -> Unit) = SubPage(stringResource(R.string.settings), onBack, Modifier.pageWidth()) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        LinkRow(R.drawable.ic_palette, R.string.look_and_language) { onOpen(Page.LOOK) }
        LinkRow(R.drawable.ic_cards_outline, R.string.at_the_table) { onOpen(Page.AT_THE_TABLE) }
        LinkRow(R.drawable.ic_update, R.string.updates) { onOpen(Page.UPDATES) }
        LinkRow(R.drawable.ic_bell_outline, R.string.effects) { onOpen(Page.EFFECTS) }
        LinkRow(R.drawable.ic_information_outline, R.string.about) { onOpen(Page.ABOUT) }
    }
    Group(R.string.feedback) {
        // A report starts on GitHub with the version and the device filled in; the user sends it, or not.
        LinkRow(R.drawable.ic_bug_outline, R.string.report_problem, R.string.report_problem_short) {
            val device = "Detective Clues ${BuildConfig.VERSION_NAME}, Android ${Build.VERSION.RELEASE}, ${Build.MANUFACTURER} ${Build.MODEL}"
            context.openLink("${Links.NEW_ISSUE}?body=${Uri.encode(device)}")
        }
        LinkRow(R.drawable.ic_bug_outline, R.string.crash_reports) { onOpen(Page.CRASHES) }
    }
    Group(R.string.introduction) {
        PillButton(stringResource(R.string.guide), { onOpen(Page.GUIDE) }, icon = R.drawable.ic_play)
        PillButton(stringResource(R.string.repeat_introduction), { onOpen(Page.INTRODUCTION) }, icon = R.drawable.ic_refresh)
    }
    Group(R.string.reset) { Resets(settings) }
}

/** What matters during a game: covering the notes, and what the table is made of. */
@Composable
fun AtTheTablePage(settings: AppSettings, usual: Help, onBack: () -> Unit, onOpen: (Page) -> Unit) =
    SubPage(stringResource(R.string.at_the_table), onBack, Modifier.pageWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            AutoHideToggles(settings)
            if (settings.autoHide && LocalContext.current.noticesLayingDown()) LinkRow(R.drawable.ic_angle_acute, R.string.hide_angle) { onOpen(Page.ANGLE) }
            SuspicionsToggle(settings)
            OneOfToggles(settings)
            LinkRow(R.drawable.ic_pencil_outline, R.string.own_marks) { onOpen(Page.MARKS) }
            LinkRow(R.drawable.ic_cards_outline, R.string.editions) { onOpen(Page.EDITIONS) }
        }
        Group(R.string.help_level_new) { HelpChoice(usual) { settings.help = it } }
    }

@Composable
fun AboutPage(onBack: () -> Unit, onOpen: (Page) -> Unit, onSecret: () -> Unit) = SubPage(stringResource(R.string.about), onBack, Modifier.pageWidth()) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        LinkRow(R.drawable.ic_export, R.string.backup) { onOpen(Page.BACKUP) }
        LinkRow(R.drawable.ic_scale_balance, R.string.licences) { onOpen(Page.LICENCES) }
        LinkRow(R.drawable.ic_history, R.string.changes) { onOpen(Page.CHANGES) }
        LinkRow(R.drawable.ic_open_in_new, R.string.source_code) { context.openLink(Links.REPOSITORY) }
        AppVersion(onSecret)
    }
}

/** Back to the settings of a new app, or to a new app. */
@Composable
private fun Resets(settings: AppSettings) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var settingsAsked by rememberSaveable { mutableStateOf(false) }
    var appAsked by rememberSaveable { mutableStateOf(false) }
    PillButton(stringResource(R.string.reset_settings), { settingsAsked = true }, icon = R.drawable.ic_cog_refresh_outline)
    PillButton(stringResource(R.string.reset_app), { appAsked = true }, kind = PillKind.Danger, icon = R.drawable.ic_delete_outline)
    if (settingsAsked) DeleteDialog(
        stringResource(R.string.reset_settings_question), stringResource(R.string.reset_settings_text), { settingsAsked = false }, R.string.reset,
    ) {
        val language = settings.language
        settings.reset()
        if (language != null) activity?.recreate()
    }
    if (appAsked) DeleteDialog(stringResource(R.string.reset_app_question), stringResource(R.string.reset_app_text), { appAsked = false }, R.string.delete_all) {
        // Android deletes everything and closes the app.
        context.getSystemService(ActivityManager::class.java).clearApplicationUserData()
    }
}

private const val SECRET_TAPS = 5
private const val SECRET_PAUSE_MILLIS = 900L

/** Tapping it five times in a row is a small surprise. It is no button for TalkBack, which would promise something. */
@Composable
private fun AppVersion(onSecret: () -> Unit) = ListItem(
    headlineContent = { Text(stringResource(R.string.app_name)) },
    modifier = Modifier.pointerInput(Unit) {
        var taps = 0
        var last = 0L
        detectTapGestures {
            val now = SystemClock.uptimeMillis()
            taps = if (now - last <= SECRET_PAUSE_MILLIS) taps + 1 else 1
            last = now
            if (taps == SECRET_TAPS) onSecret()
        }
    },
    supportingContent = { Text(stringResource(R.string.version_about, BuildConfig.VERSION_NAME)) },
    leadingContent = { SymbolIcon(R.drawable.ic_information_outline, null) },
)

@Composable
fun SuspicionsToggle(settings: AppSettings) =
    SettingToggle(R.drawable.ic_plus, R.string.suspicions, settings.suspicions, { settings.suspicions = it }, R.string.suspicions_hint)

/** What the app writes into the fields of somebody who has one of three cards. */
@Composable
fun OneOfToggles(settings: AppSettings) {
    SettingToggle(R.drawable.ic_help, R.string.questions, settings.questions, { settings.questions = it }, R.string.questions_hint)
    SettingToggle(R.drawable.ic_numeric_1_box_outline, R.string.numbers, settings.numbers, { settings.numbers = it }, R.string.numbers_hint)
}

/** Covering when the phone is laid down, and showing when it is picked up, which goes only with the first. */
@Composable
fun AutoHideToggles(settings: AppSettings) {
    val context = LocalContext.current
    val possible = remember { context.noticesLayingDown() }
    if (!possible) UnavailableNote(R.string.auto_hide_impossible)
    SettingToggle(R.drawable.ic_eye_off_outline, R.string.auto_hide, settings.autoHide && possible, { settings.autoHide = it }, R.string.auto_hide_hint, possible)
    val sensible = possible && settings.autoHide
    SettingToggle(
        R.drawable.ic_eye_outline, R.string.auto_show, settings.autoShow && sensible, { settings.autoShow = it },
        if (possible && !sensible) R.string.auto_show_needs else R.string.auto_show_hint, sensible,
    )
}

@Composable
fun LookPage(settings: AppSettings, onBack: () -> Unit) = SubPage(stringResource(R.string.look_and_language), onBack, Modifier.pageWidth()) {
    Group(R.string.theme) {
        ThemeChoice(settings)
        WallpaperToggle(settings)
    }
    LanguageChoice(settings)
}

@Composable
fun ThemeChoice(settings: AppSettings) = ChoiceGroup(
    listOf(
        Choice(ThemeMode.SYSTEM, stringResource(R.string.by_system), R.drawable.ic_theme_light_dark),
        Choice(ThemeMode.LIGHT, stringResource(R.string.theme_light), R.drawable.ic_white_balance_sunny),
        Choice(ThemeMode.DARK, stringResource(R.string.theme_dark), R.drawable.ic_weather_night),
    ),
    settings.theme, { settings.theme = it },
)

@Composable
fun WallpaperToggle(settings: AppSettings) {
    val possible = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    SettingToggle(
        R.drawable.ic_palette_swatch, R.string.wallpaper_colours, settings.wallpaperColours && possible, { settings.wallpaperColours = it },
        if (possible) R.string.wallpaper_colours_hint else R.string.wallpaper_colours_impossible, possible,
    )
}

@Composable
fun LanguageChoice(settings: AppSettings) = Group(R.string.language) {
    val activity = LocalActivity.current
    ChoiceGroup(
        listOf(
            Choice(null, stringResource(R.string.by_system)), Choice("de", stringResource(R.string.language_de)),
            Choice("en", stringResource(R.string.language_en)),
        ),
        settings.language, { settings.language = it; activity?.recreate() },
    )
}

@Composable
fun EffectsPage(settings: AppSettings, onBack: () -> Unit) = SubPage(stringResource(R.string.effects), onBack, Modifier.pageWidth()) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        SettingToggle(R.drawable.ic_vibrate, R.string.haptics, settings.haptics, { settings.haptics = it }, R.string.haptics_hint)
        SettingToggle(R.drawable.ic_party_popper, R.string.confetti, settings.confetti, { settings.confetti = it }, R.string.confetti_hint)
        SettingToggle(R.drawable.ic_music_note_outline, R.string.sound, settings.sound, { settings.sound = it }, R.string.sound_hint)
    }
}

@Composable
fun Group(title: Int, content: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
    Heading(stringResource(title))
    content()
}

@Composable
fun LicencesPage(onBack: () -> Unit) = SubPage(stringResource(R.string.licences), onBack, Modifier.pageWidth()) {
    for ((title, text) in listOf(
        R.string.app_name to R.string.licence_app, R.string.licence_icons_title to R.string.licence_icons,
        R.string.licence_libraries_title to R.string.licence_libraries,
    )) Column(verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
        Heading(stringResource(title))
        LicenceText(stringResource(text))
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
        Heading(stringResource(R.string.licence_recognition_title))
        LicenceText(stringResource(R.string.licence_recognition))
        val assets = LocalContext.current.assets
        LicenceText(remember { assets.open("licences/leptonica.txt").bufferedReader().use { it.readText() } })
    }
}

/** Not hyphenated: a hyphen inside an address would look like a part of it. */
@Composable
private fun LicenceText(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium.copy(hyphens = Hyphens.None))

/** The released versions from the changelog that is built into the app. */
@Composable
fun ChangesPage(onBack: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val releases = rememberReleases()
    ListPage(stringResource(R.string.changes), onBack, Modifier.pageWidth()) { items(releases, { it.version }) { Release(it, locale) } }
}

/** The released versions, or only those newer than [since]. */
@Composable
fun rememberReleases(since: String? = null): List<ChangelogRelease> {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val releases by produceState(emptyList<ChangelogRelease>(), locale, since) {
        value = withContext(Dispatchers.IO) { context.releases(locale).filter { it.date != null && (since == null || Versions.isNewer(it.version, since)) } }
    }
    return releases
}

private fun Context.releases(locale: Locale): List<ChangelogRelease> =
    Changelog.parse(assets.open(if (locale.language == "de") "CHANGELOG.de.md" else "CHANGELOG.md").bufferedReader().use { it.readText() })

@Composable
fun Release(release: ChangelogRelease, locale: Locale) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
    Heading(stringResource(R.string.version, release.version))
    release.date?.let { Text(longDate(it, locale), style = MaterialTheme.typography.bodySmall) }
    for (section in release.sections) {
        Text(section.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
        for (item in section.items) Text("• $item", style = MaterialTheme.typography.bodyMedium)
    }
}

/** A date of the changelog such as "2027-01-31", written out; anything else as it stands. */
private fun longDate(date: String, locale: Locale): String = try {
    LocalDate.parse(date).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale))
} catch (e: DateTimeParseException) {
    date
}
