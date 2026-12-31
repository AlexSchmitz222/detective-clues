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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel

private enum class Page { GAMES, NEW, GAME, SETUP }

/** The open page. There are so few that a list of pages to go back through would be too much. */
@Composable
fun MainScreen(model: GamesModel = viewModel()) {
    var page by rememberSaveable { mutableStateOf(Page.GAMES) }
    var id by rememberSaveable { mutableStateOf<String?>(null) }
    val back = { page = if (page == Page.SETUP) Page.GAME else Page.GAMES }
    BackHandler(page != Page.GAMES, back)
    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.safeDrawingPadding()) {
            val games = model.games
            val game = id?.let(model::game)
            when {
                // For the blink of an eye at the start.
                games == null -> {}
                page == Page.NEW -> SetupPage(games.firstNotNullOfOrNull { (it as? Readable)?.game }, null, false, back) {
                    model.save(it)
                    id = it.id
                    page = Page.GAME
                }
                page == Page.SETUP && game != null -> SetupPage(null, game, model.hidden, back) {
                    model.save(it)
                    page = Page.GAME
                }
                page == Page.GAME && game != null -> GamePage(game, model.hidden, { model.hidden = it }, model::save, { page = Page.SETUP }, back)
                else -> GamesPage(games, { page = Page.NEW }, { id = it; page = Page.GAME }, model::delete)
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
