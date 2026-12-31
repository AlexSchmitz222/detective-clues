// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import io.github.alexschmitz222.detective.core.Card
import io.github.alexschmitz222.detective.core.Category
import io.github.alexschmitz222.detective.core.Edition
import io.github.alexschmitz222.detective.core.EditionProblem
import io.github.alexschmitz222.detective.core.Editions
import io.github.alexschmitz222.detective.core.Library
import io.github.alexschmitz222.detective.core.LibraryJson

private const val MAX_NAME = 40

@Composable
fun editionTitle(edition: Edition): String = edition.name ?: stringResource(editionName(edition.key))

/** All editions. The ones of the app can only be copied; the copy belongs to the user. [onOpen] gets the key of either. */
@Composable
fun EditionsPage(library: Library, unreadable: Boolean, onBack: () -> Unit, onOpen: (String) -> Unit, onChange: (Library) -> Unit) {
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    ListPage(stringResource(R.string.editions), onBack, Modifier.pageWidth()) {
        if (unreadable) item { EmptyState(R.drawable.ic_alert_outline, stringResource(R.string.library_unreadable)) }
        else {
            if (library.editions.isNotEmpty()) item { Heading(stringResource(R.string.own_editions)) }
            items(library.editions, { it.key }) { edition ->
                EditionRow(edition, stringResource(R.string.change), { onOpen(edition.key) }) {
                    DeleteButton(stringResource(R.string.delete_named, editionTitle(edition))) { deleting = edition.key }
                }
            }
            item { Heading(stringResource(R.string.copy_edition)) }
            items(Editions.builtIn, { it.key }) { edition ->
                EditionRow(edition, stringResource(R.string.copy), { onOpen(edition.key) }) { SymbolIcon(R.drawable.ic_content_copy, null) }
            }
        }
    }
    library.editions.firstOrNull { it.key == deleting }?.let { edition ->
        DeleteDialog(stringResource(R.string.delete_question, editionTitle(edition)), stringResource(R.string.delete_edition_text), { deleting = null }) {
            onChange(library.deleteEdition(edition.key))
        }
    }
}

@Composable
private fun EditionRow(edition: Edition, action: String, onClick: () -> Unit, trailing: @Composable () -> Unit) =
    FilledRow(Modifier.clickable(onClickLabel = action, role = Role.Button, onClick = onClick)) {
        ListItem(
            headlineContent = { Text(editionTitle(edition)) }, modifier = it,
            supportingContent = { Text(stringResource(R.string.card_count, edition.cards.size)) }, trailingContent = trailing, colors = rowColors(),
        )
    }

private val EditionSaver = Saver<Edition, String>(
    save = { LibraryJson.write(Library(editions = listOf(it))) }, restore = { LibraryJson.read(it).editions.single() },
)

/** Changes an edition of the user's own, or begins one as a copy of [from]. Games that are running keep their cards. */
@Composable
fun EditionPage(from: Edition, onBack: () -> Unit, onSave: (Edition) -> Unit) {
    val copyName = stringResource(R.string.copy_of, editionTitle(from))
    var draft by rememberSaveable(stateSaver = EditionSaver) {
        mutableStateOf(if (from.key.startsWith(Library.OWN)) from else from.copy(key = Library.OWN + System.currentTimeMillis(), name = copyName))
    }
    val original by rememberSaveable(stateSaver = EditionSaver) { mutableStateOf(draft) }
    var tried by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    val leave = { if (draft == original) onBack() else leaving = true }
    BackHandler(draft != original, leave)
    /** The card whose symbol is being chosen. */
    var choosing by rememberSaveable { mutableStateOf<String?>(null) }
    val problems = Editions.problems(draft)
    fun change(card: Card) { draft = draft.copy(cards = draft.cards.map { if (it.key == card.key) card else it }) }

    SubPage(stringResource(R.string.own_edition), leave, Modifier.pageWidth()) {
        OutlinedTextField(
            draft.name.orEmpty(), { draft = draft.copy(name = it.take(MAX_NAME)) }, Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.edition_name)) }, singleLine = true, isError = tried && EditionProblem.NO_NAME in problems,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        for (category in Category.entries) {
            Heading(stringResource(categoryName(category)))
            val cards = draft.cards.filter { it.category == category }
            for (card in cards) CardFields(card, tried && card.name.isBlank(), cards.size > Editions.MIN_CARDS, { change(it) }, { choosing = card.key }) {
                draft = draft.copy(cards = draft.cards - card)
            }
            // Behind the others of its kind, where it is shown too.
            PillButton(stringResource(R.string.add_card), {
                val at = draft.cards.indexOfLast { it.category == category } + 1
                draft = draft.copy(cards = draft.cards.toMutableList().apply { add(at, Editions.newCard(draft, category)) })
            }, icon = R.drawable.ic_plus)
        }
        if (tried) for (problem in problems) Problem(stringResource(problemText(problem)))
        PillButton(stringResource(R.string.save), {
            tried = true
            if (problems.isEmpty()) onSave(draft.copy(name = draft.name?.trim(), cards = draft.cards.map { it.copy(name = it.name.trim()) }))
        }, kind = PillKind.Primary)
    }
    if (leaving) DeleteDialog(stringResource(R.string.discard_question), stringResource(R.string.discard_text), { leaving = false }, R.string.discard, onBack)
    draft.cards.firstOrNull { it.key == choosing }?.let { card ->
        SymbolSheet(card, { choosing = null }) { choosing = null; change(card.copy(symbol = it)) }
    }
}

private fun problemText(problem: EditionProblem): Int = when (problem) {
    EditionProblem.NO_NAME -> R.string.edition_no_name
    EditionProblem.CARD_WITHOUT_NAME -> R.string.card_without_name
    EditionProblem.CARD_TWICE -> R.string.card_twice
    EditionProblem.TOO_FEW_CARDS -> R.string.too_few_cards
}

@Composable
private fun CardFields(card: Card, wrong: Boolean, removable: Boolean, onChange: (Card) -> Unit, onSymbol: () -> Unit, onRemove: () -> Unit) =
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Spacing.tiny), Alignment.CenterVertically) {
        val name = card.name.ifBlank { stringResource(R.string.card_name) }
        val description = stringResource(R.string.symbol_for, name)
        IconButton(onSymbol, Modifier.semantics { contentDescription = description }) {
            val tint = Editions.tint(card)
            val symbol = card.symbol
            if (symbol != null) CardSymbol(symbol) else if (tint != null) PersonDot(tint) else SymbolIcon(R.drawable.ic_tag_outline, null)
        }
        OutlinedTextField(
            card.name, { onChange(card.copy(name = it.take(MAX_NAME))) }, Modifier.weight(1f), label = { Text(stringResource(R.string.card_name)) },
            singleLine = true, isError = wrong,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        )
        if (removable) DeleteButton(stringResource(R.string.delete_named, name), onRemove)
    }
