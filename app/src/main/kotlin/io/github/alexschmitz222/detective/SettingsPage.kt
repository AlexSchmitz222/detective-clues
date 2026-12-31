// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.content.Context
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.Hyphens
import io.github.alexschmitz222.detective.core.Changelog
import io.github.alexschmitz222.detective.core.ChangelogRelease
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SettingsPage(settings: AppSettings, onBack: () -> Unit, onOpen: (Page) -> Unit) = SubPage(stringResource(R.string.settings), onBack, Modifier.pageWidth()) {
    val context = LocalContext.current
    Group(R.string.at_the_table) {
        val possible = remember { context.noticesLayingDown() }
        SettingToggle(
            R.drawable.ic_eye_off_outline, R.string.auto_hide, settings.autoHide && possible, { settings.autoHide = it },
            if (possible) R.string.auto_hide_hint else R.string.auto_hide_impossible, possible,
        )
        LinkRow(R.drawable.ic_pencil_outline, R.string.own_marks) { onOpen(Page.MARKS) }
        LinkRow(R.drawable.ic_cards_outline, R.string.editions) { onOpen(Page.EDITIONS) }
    }
    Group(R.string.theme) {
        ChoiceGroup(
            listOf(
                Choice(ThemeMode.SYSTEM, stringResource(R.string.by_system)), Choice(ThemeMode.LIGHT, stringResource(R.string.theme_light)),
                Choice(ThemeMode.DARK, stringResource(R.string.theme_dark)),
            ),
            settings.theme, { settings.theme = it },
        )
    }
    Group(R.string.language) {
        val activity = LocalActivity.current
        ChoiceGroup(
            listOf(
                Choice(null, stringResource(R.string.by_system)), Choice("de", stringResource(R.string.language_de)),
                Choice("en", stringResource(R.string.language_en)),
            ),
            settings.language, { settings.language = it; activity?.recreate() },
        )
    }
    Group(R.string.about) {
        LinkRow(R.drawable.ic_history, R.string.changes) { onOpen(Page.CHANGES) }
        LinkRow(R.drawable.ic_scale_balance, R.string.licences) { onOpen(Page.LICENCES) }
        val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
        Text(stringResource(R.string.version_about, version), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Group(title: Int, content: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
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
        // Not hyphenated: a hyphen inside an address would look like a part of it.
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium.copy(hyphens = Hyphens.None))
    }
}

/** The released versions from the changelog that is built into the app. */
@Composable
fun ChangesPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val releases by produceState(emptyList<ChangelogRelease>(), locale) {
        value = withContext(Dispatchers.IO) { context.releases(locale).filter { it.date != null } }
    }
    ListPage(stringResource(R.string.changes), onBack, Modifier.pageWidth()) { items(releases, { it.version }) { Release(it, locale) } }
}

private fun Context.releases(locale: Locale): List<ChangelogRelease> =
    Changelog.parse(assets.open(if (locale.language == "de") "CHANGELOG.de.md" else "CHANGELOG.md").bufferedReader().use { it.readText() })

@Composable
private fun Release(release: ChangelogRelease, locale: Locale) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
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
