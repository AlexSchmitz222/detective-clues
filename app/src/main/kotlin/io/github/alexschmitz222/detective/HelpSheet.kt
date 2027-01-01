// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.annotation.DrawableRes
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.alexschmitz222.detective.core.Help
import io.github.alexschmitz222.detective.core.Marks

/** What the signs in the table mean, and the way to the guide. Tells nothing about the game, so it can be opened while the notes are hidden. */
@Composable
fun HelpSheet(onGuide: () -> Unit, onDismiss: () -> Unit) = AppSheet(stringResource(R.string.help), onDismiss) {
    PillButton(stringResource(R.string.guide), onGuide, icon = R.drawable.ic_play)
    Heading(stringResource(R.string.help_signs))
    NoteRow(markIcon(Marks.YES), stringResource(R.string.help_yes), stringResource(R.string.help_yes_text))
    NoteRow(markIcon(Marks.NO), stringResource(R.string.help_no), stringResource(R.string.help_no_text))
    NoteRow(markIcon(Marks.MAYBE), stringResource(R.string.help_maybe), stringResource(R.string.help_maybe_text))
    NoteRow(R.drawable.ic_eye_outline, stringResource(R.string.help_seen), stringResource(R.string.help_seen_text))
    NoteRow(R.drawable.ic_cards_outline, stringResource(R.string.help_number), stringResource(R.string.help_number_text))
    NoteRow(derivedIcon(true), stringResource(R.string.help_derived), stringResource(R.string.help_derived_text))
    NoteRow(R.drawable.ic_tag_outline, stringResource(R.string.help_own), stringResource(R.string.help_own_text))
    Heading(stringResource(R.string.help_fields))
    NoteRow(R.drawable.ic_pencil_outline, stringResource(R.string.help_framed), stringResource(R.string.help_framed_text))
    NoteRow(R.drawable.ic_cards_outline, stringResource(R.string.help_plain), stringResource(R.string.help_plain_text))
    Heading(stringResource(R.string.help_level))
    for (help in Help.entries) NoteRow(R.drawable.ic_lightbulb_on_outline, stringResource(helpName(help)), stringResource(helpText(help)))
}

/** A symbol, what it stands for, and a few words about it. */
@Composable
fun NoteRow(@DrawableRes icon: Int, title: String, text: String) = FilledRow(Modifier) {
    ListItem(
        headlineContent = { Text(title) }, modifier = it, supportingContent = { Text(text) },
        leadingContent = { SymbolIcon(icon, null) }, colors = rowColors(),
    )
}
