// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.annotation.DrawableRes
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp

/**
 * The buttons of the app. Every button is a pill: the main action of a page is [Primary], everything else [Tonal], and
 * an action that destroys something is [Danger]. Plain text buttons exist only in dialogs.
 */
enum class PillKind { Primary, Tonal, Danger }

// The default is the full width on purpose: a caller that wants another width passes its own modifier.
@Suppress("ModifierParameter")
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    kind: PillKind = PillKind.Tonal,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
) {
    val content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        if (icon != null) SymbolIcon(icon, null, size = SmallIcon)
        Text(text, Modifier.padding(start = if (icon != null) Spacing.small else 0.dp))
    }
    val height = modifier.heightIn(min = 48.dp)
    when (kind) {
        PillKind.Primary -> Button(onClick, height, enabled = enabled, shape = CircleShape, content = content)
        PillKind.Tonal -> FilledTonalButton(onClick, height, enabled = enabled, shape = CircleShape, content = content)
        PillKind.Danger -> FilledTonalButton(
            onClick, height, enabled = enabled, shape = CircleShape,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
            content = content,
        )
    }
}

/** The one look of a sheet from the bottom: a title and its blocks, which scroll, and a [footer] that is always in sight. */
@Composable
fun AppSheet(
    title: String,
    onDismiss: () -> Unit,
    scroll: ScrollState = rememberScrollState(),
    footer: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    // Opens fully: with a stop halfway, "back" would only lower it after the device was turned.
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(scroll).padding(horizontal = Spacing.medium),
            verticalArrangement = Arrangement.spacedBy(Spacing.small),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            content()
        }
        Column(Modifier.fillMaxWidth().padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small), content = footer)
    }
}

/**
 * Round symbol button for tools in headers (back, settings, search, filter). A tonal fill makes it recognisable as a
 * button. One that switches something passes [active]: on, it has another shape and the primary fill, and TalkBack says so.
 */
@Composable
fun ToolButton(icon: Int, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, active: Boolean? = null, enabled: Boolean = true) {
    val button = if (active == null) modifier else modifier.semantics { toggleableState = ToggleableState(active) }
    if (active == true) {
        androidx.compose.material3.FilledIconButton(onClick, button, enabled, MaterialTheme.shapes.medium) { SymbolIcon(icon, description) }
    } else {
        androidx.compose.material3.FilledTonalIconButton(onClick, button, enabled) { SymbolIcon(icon, description) }
    }
}

/** A row that shows or hides what is below it: the title, at most one line of [detail] under it, and an arrow up or down. */
@Composable
fun FoldRow(title: String, shown: Boolean, onChange: (Boolean) -> Unit, detail: String? = null) {
    val state = stringResource(if (shown) R.string.expanded else R.string.collapsed)
    FilledRow(Modifier.clickable(role = Role.Button) { onChange(!shown) }.semantics { stateDescription = state }) {
        ListItem(
            headlineContent = { Text(title) },
            modifier = it,
            supportingContent = detail?.let { text -> { Text(text) } },
            trailingContent = { SymbolIcon(if (shown) R.drawable.ic_chevron_up else R.drawable.ic_chevron_down, null) },
            colors = rowColors(),
        )
    }
}
