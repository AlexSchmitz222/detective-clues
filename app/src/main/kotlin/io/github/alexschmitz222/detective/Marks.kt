// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import io.github.alexschmitz222.detective.core.Library
import io.github.alexschmitz222.detective.core.Marks
import io.github.alexschmitz222.detective.core.OwnMark

private const val MAX_SIGNS = 2
private const val MAX_MEANING = 40

/** The user's own marks: a note in the table that means what they want it to. */
@Composable
fun MarksPage(library: Library, unreadable: Boolean, onBack: () -> Unit, onChange: (Library) -> Unit) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var changing by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    ListPage(stringResource(R.string.own_marks), onBack, Modifier.pageWidth()) {
        if (unreadable) item { EmptyState(R.drawable.ic_alert_outline, stringResource(R.string.library_unreadable)) }
        else {
            item { Text(stringResource(R.string.own_marks_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(library.offered, { it.key }) { mark ->
                val change = stringResource(R.string.change)
                FilledRow(Modifier.clickable(onClickLabel = change, role = Role.Button) { changing = mark.key }) {
                    ListItem(
                        headlineContent = { Text(mark.meaning) }, modifier = it, leadingContent = { MarkSign(mark.sign) },
                        trailingContent = { DeleteButton(stringResource(R.string.delete_named, mark.meaning)) { deleting = mark.key } }, colors = rowColors(),
                    )
                }
            }
            item { PillButton(stringResource(R.string.add_mark), { adding = true }, icon = R.drawable.ic_plus) }
        }
    }
    if (adding) MarkEditor(null, { adding = false }) { sign, meaning -> adding = false; onChange(library.addMark(sign, meaning)) }
    library.mark(changing)?.let { mark ->
        MarkEditor(mark, { changing = null }) { sign, meaning -> changing = null; onChange(library.changeMark(mark.copy(sign = sign, meaning = meaning))) }
    }
    library.mark(deleting)?.let { mark ->
        DeleteDialog(stringResource(R.string.delete_question, mark.meaning), stringResource(R.string.delete_mark_text), { deleting = null }) {
            onChange(library.deleteMark(mark.key))
        }
    }
}

@Composable
private fun MarkEditor(mark: OwnMark?, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var sign by rememberSaveable { mutableStateOf(mark?.sign.orEmpty()) }
    var meaning by rememberSaveable { mutableStateOf(mark?.meaning.orEmpty()) }
    val sound = sign.isNotEmpty() && meaning.isNotBlank()
    fun save() { if (sound) onSave(sign, meaning.trim()) }
    AppSheet(
        stringResource(if (mark == null) R.string.add_mark else R.string.change_mark), onDismiss,
        footer = { PillButton(stringResource(R.string.save), ::save, kind = PillKind.Primary, enabled = sound) },
    ) {
        SignField(sign, R.string.mark_sign, MAX_SIGNS, ::save) { sign = it }
        OutlinedTextField(
            meaning, { meaning = it.take(MAX_MEANING) }, Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.mark_meaning)) }, singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
    }
}

@Composable
fun MarkSign(sign: String) = Text(sign, style = MaterialTheme.typography.titleMedium, maxLines = 1)

/** All marks for one field, whose name is the [title]. A field that is [filled] already takes only the user's own, as a note beside it. */
@Composable
fun MarkSheet(
    title: String, library: Library, current: String?, filled: Boolean, solution: Boolean, onDismiss: () -> Unit, onManage: () -> Unit, onChoose: (String?) -> Unit,
    history: @Composable () -> Unit,
) = AppSheet(title, onDismiss, footer = { PillButton(stringResource(R.string.manage_marks), onManage) }) {
    if (!filled) for (mark in Marks.builtIn) ChoiceRow(stringResource(fieldState(mark, solution)), mark == current, { onChoose(mark) }) { SymbolIcon(markIcon(mark), null) }
    for (mark in library.offered) ChoiceRow(mark.meaning, mark.key == current, { onChoose(mark.key) }) { MarkSign(mark.sign) }
    if (!filled || library.offered.isNotEmpty() || current != null)
        ChoiceRow(stringResource(if (filled) R.string.no_note else R.string.field_empty), current == null, { onChoose(null) })
    history()
}
