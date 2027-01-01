// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.alexschmitz222.detective.core.Category
import io.github.alexschmitz222.detective.core.Edition
import io.github.alexschmitz222.detective.core.Recognition
import io.github.alexschmitz222.detective.core.Scan

/**
 * Takes or picks a photo and shows what was found on it. Nothing is taken over before the user agrees. [onNew] gets an edition that was
 * made from an unknown sheet; null if it cannot be stored.
 */
@Composable
fun PhotoSheet(search: PhotoSearch, editions: List<Edition>, onDismiss: () -> Unit, onChoose: (Edition) -> Unit, onNew: ((Edition) -> Unit)?) {
    val context = LocalContext.current
    val newName = stringResource(R.string.photo_edition_name)
    // Outside of the sheet, which has a window of its own: the answer comes to the page.
    val camera = rememberLauncherForActivityResult(TakePicture()) { taken -> if (taken) search.read(search.place(), editions, newName) }
    val pictures = rememberLauncherForActivityResult(PickVisualMedia()) { photo -> if (photo != null) search.read(photo, editions, newName) }
    val close = { search.stop(); onDismiss() }
    AppSheet(stringResource(R.string.photo_title), close, footer = {
        if (search.reading) PillButton(stringResource(R.string.cancel), search::stop)
        else {
            PillButton(stringResource(R.string.photo_take), { camera.launchSafely(context, search.place()) }, icon = R.drawable.ic_camera_outline)
            PillButton(
                stringResource(R.string.photo_pick), { pictures.launchSafely(context, PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
                icon = R.drawable.ic_image_outline,
            )
        }
    }) {
        when (val result = search.result) {
            null -> if (search.reading) Progress(search.step) else {
                Text(stringResource(R.string.photo_hint), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.photo_private), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            is PhotoResult.Known -> Known(result.recognition) { close(); onChoose(it) }
            is PhotoResult.NewSheet -> NewSheet(result.draft, onNew?.let { { close(); it(result.draft) } })
            PhotoResult.Nothing -> Outcome(false, stringResource(R.string.photo_nothing))
            PhotoResult.Unreadable -> Outcome(false, stringResource(R.string.photo_unreadable))
        }
    }
}

@Composable
private fun Progress(step: Int) {
    Text(stringResource(R.string.photo_reading), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium)
    LinearProgressIndicator({ step.toFloat() / Scan.VIEWS }, Modifier.fillMaxWidth())
}

/** One edition to agree to, or several to choose from. */
@Composable
private fun Known(found: Recognition, onChoose: (Edition) -> Unit) {
    val only = found.editions.singleOrNull()
    if (only == null) {
        Outcome(true, stringResource(R.string.photo_several))
        for (edition in found.editions) FilledRow(Modifier.clickable(role = Role.Button) { onChoose(edition) }) {
            ListItem(headlineContent = { Text(editionTitle(edition)) }, modifier = it, supportingContent = { Text(readCount(found, edition)) }, colors = rowColors())
        }
    } else {
        Outcome(true, stringResource(R.string.photo_known, editionTitle(only)))
        Text(readCount(found, only), style = MaterialTheme.typography.bodyMedium)
        val missing = found.expected(only) - found.found(only).toSet()
        if (missing.isNotEmpty()) Text(stringResource(R.string.photo_missing, missing.joinToString { it.name }), style = MaterialTheme.typography.bodyMedium)
        PillButton(stringResource(R.string.photo_use), { onChoose(only) }, kind = PillKind.Primary)
    }
}

@Composable
private fun readCount(found: Recognition, edition: Edition): String = stringResource(R.string.photo_count, found.found(edition).size, found.expected(edition).size)

@Composable
private fun NewSheet(draft: Edition, onUse: (() -> Unit)?) {
    Outcome(true, stringResource(R.string.photo_new))
    val (persons, weapons, rooms) = Category.entries.map { kind -> draft.cards.count { it.category == kind } }
    Text(stringResource(R.string.photo_new_text, persons, weapons, rooms), style = MaterialTheme.typography.bodyMedium)
    if (onUse == null) Problem(stringResource(R.string.library_unreadable))
    else PillButton(stringResource(R.string.photo_new_use), onUse, kind = PillKind.Primary)
}
