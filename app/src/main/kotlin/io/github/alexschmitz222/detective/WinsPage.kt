// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import io.github.alexschmitz222.detective.core.Standing

/** Who has won how often, the best first. */
@Composable
fun WinsPage(standings: List<Standing>, onBack: () -> Unit) = SubPage(stringResource(R.string.wins), onBack, Modifier.pageWidth()) {
    if (standings.isEmpty()) EmptyState(R.drawable.ic_trophy_outline, stringResource(R.string.wins_empty))
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        for (one in standings) FilledRow(Modifier) { row ->
            val place = stringResource(R.string.wins_place, one.place)
            ListItem(
                headlineContent = { Text(one.name) }, modifier = row, colors = rowColors(),
                supportingContent = { Text(stringResource(R.string.wins_count, one.won, one.played)) },
                leadingContent = { Text("${one.place}.", Modifier.clearAndSetSemantics { contentDescription = place }, style = MaterialTheme.typography.titleLarge) },
                trailingContent = if (one.place == 1) { { SymbolIcon(R.drawable.ic_trophy_outline, null, tint = MaterialTheme.colorScheme.primary) } } else null,
            )
        }
    }
}
