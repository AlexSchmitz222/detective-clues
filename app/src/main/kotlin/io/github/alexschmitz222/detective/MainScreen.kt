// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.alexschmitz222.detective.core.Names

enum class Page { GAMES, NEW, GAME, SETUP, SETTINGS, MARKS, EDITIONS, EDITION, LICENCES, CHANGES }

private val PagesSaver = listSaver<List<Page>, String>(save = { pages -> pages.map { it.name } }, restore = { names -> names.map(Page::valueOf) })

/** The open page; below it in the list are those that "back" leads to. */
@Composable
fun MainScreen(model: GamesModel) {
    var pages by rememberSaveable(stateSaver = PagesSaver) { mutableStateOf(listOf(Page.GAMES)) }
    var id by rememberSaveable { mutableStateOf<String?>(null) }
    var edition by rememberSaveable { mutableStateOf<String?>(null) }
    /** A game that was just begun and still has a question. */
    var fresh by rememberSaveable { mutableStateOf(false) }
    fun open(page: Page) { fresh = false; pages = pages + page }
    val back = { fresh = false; pages = pages.dropLast(1) }
    BackHandler(pages.size > 1, back)
    val games = model.games ?: return // For the blink of an eye at the start.
    val game = id?.let(model::game)
    val from = edition?.let(model.library::edition)
    // What belongs to a game or an edition cannot be shown without it.
    val page = pages.last().takeUnless { (it == Page.GAME || it == Page.SETUP) && game == null || it == Page.EDITION && from == null } ?: Page.GAMES
    if ((page == Page.GAME || page == Page.SETUP) && model.settings.autoHide && !model.settings.hidden) LayDownWatch { model.settings.hidden = true }
    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.safeDrawingPadding()) {
            when (page) {
                Page.GAMES -> GamesPage(games, { open(Page.NEW) }, { id = it; open(Page.GAME) }, model::delete) { open(Page.SETTINGS) }
                Page.NEW -> SetupPage(Names.rounds(games.mapNotNull { (it as? Readable)?.game }), null, model.library, false, back) {
                    model.save(it)
                    id = it.id
                    pages = listOf(Page.GAMES, Page.GAME)
                    fresh = true
                }
                Page.SETUP -> SetupPage(emptyList(), game, model.library, model.settings.hidden, back) {
                    model.save(it)
                    back()
                }
                Page.GAME -> if (game != null) GamePage(
                    game, model.library, model.settings.hidden, fresh, { model.settings.hidden = it }, model::save, { open(Page.SETUP) }, { open(Page.MARKS) }, back,
                )
                Page.SETTINGS -> SettingsPage(model.settings, back, ::open)
                Page.MARKS -> MarksPage(model.library, model.libraryUnreadable, back, model::save)
                Page.EDITIONS -> EditionsPage(model.library, model.libraryUnreadable, back, { edition = it; open(Page.EDITION) }, model::save)
                Page.EDITION -> if (from != null) EditionPage(from, back) {
                    model.save(model.library.putEdition(it))
                    back()
                }
                Page.LICENCES -> LicencesPage(back)
                Page.CHANGES -> ChangesPage(back)
            }
        }
    }
    if (model.saveFailed) AlertDialog(
        onDismissRequest = { model.saveFailed = false },
        confirmButton = { TextButton({ model.saveFailed = false }) { Text(stringResource(R.string.ok)) } },
        title = { Text(stringResource(R.string.save_failed)) },
        text = { Text(stringResource(R.string.save_failed_text)) },
    )
}
