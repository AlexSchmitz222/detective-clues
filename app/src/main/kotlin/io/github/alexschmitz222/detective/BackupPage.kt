// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics

private const val BACKUP_NAME = "clue-detective-backup.json"

/** What came of the last export or import. */
sealed interface BackupNote {
    data object Saved : BackupNote
    data object NotSaved : BackupNote
    data class Added(val added: Int, val known: Int) : BackupNote
    data object Newer : BackupNote
    data object Foreign : BackupNote
}

/** All games, own marks and editions as one file, and back. */
@Composable
fun BackupPage(model: GamesModel, onBack: () -> Unit) = SubPage(stringResource(R.string.backup), onBack, Modifier.pageWidth()) {
    val context = LocalContext.current
    val games = model.games.orEmpty()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let(model::exportTo) }
    DisposableEffect(Unit) { onDispose { model.backupNote = null } }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        Heading(stringResource(R.string.export_title))
        Text(stringResource(R.string.export_text), style = MaterialTheme.typography.bodyMedium)
        if (games.any { it is Unreadable } || model.libraryUnreadable) Text(stringResource(R.string.export_unreadable), style = MaterialTheme.typography.bodyMedium)
        PillButton(
            stringResource(R.string.export_button), { picker.launchSafely(context, BACKUP_NAME) }, icon = R.drawable.ic_export, enabled = !model.backupBusy,
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        Heading(stringResource(R.string.import_title))
        Text(stringResource(R.string.import_text), style = MaterialTheme.typography.bodyMedium)
        ImportButton(model)
    }
    BackupOutcome(model)
}

@Composable
fun ImportButton(model: GamesModel) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(model::importFrom) }
    PillButton(
        stringResource(R.string.import_button),
        // Not every file manager knows that the file is JSON.
        { picker.launchSafely(context, arrayOf("application/json", "text/plain", "application/octet-stream")) },
        icon = R.drawable.ic_import, enabled = !model.backupBusy && !model.libraryUnreadable,
    )
    if (model.libraryUnreadable) Text(stringResource(R.string.library_unreadable), style = MaterialTheme.typography.bodyMedium)
}

@Composable
fun BackupOutcome(model: GamesModel) {
    val note = model.backupNote ?: return
    val good = note is BackupNote.Saved || note is BackupNote.Added
    Row(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(Spacing.small), Alignment.CenterVertically) {
        SymbolIcon(if (good) R.drawable.ic_check_circle_outline else R.drawable.ic_alert_outline, null)
        Text(
            when (note) {
                BackupNote.Saved -> stringResource(R.string.export_done)
                BackupNote.NotSaved -> stringResource(R.string.export_failed)
                BackupNote.Newer -> stringResource(R.string.import_newer)
                BackupNote.Foreign -> stringResource(R.string.import_foreign)
                is BackupNote.Added -> listOfNotNull(
                    pluralStringResource(R.plurals.import_added, note.added, note.added),
                    if (note.known > 0) pluralStringResource(R.plurals.import_known, note.known, note.known) else null,
                ).joinToString(" ")
            },
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
