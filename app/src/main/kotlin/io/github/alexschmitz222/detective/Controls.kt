// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.LayoutDirection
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

/** A row that leads to another page. */
@Composable
fun LinkRow(@DrawableRes icon: Int, @StringRes title: Int, @StringRes hint: Int? = null, onClick: () -> Unit) = FilledRow(Modifier.clickable(role = Role.Button, onClick = onClick)) {
    ListItem(
        headlineContent = { Text(stringResource(title)) }, modifier = it, leadingContent = { SymbolIcon(icon, null) },
        supportingContent = hint?.let { { Text(stringResource(it)) } },
        trailingContent = { SymbolIcon(R.drawable.ic_chevron_right, null) }, colors = rowColors(),
    )
}

/** One of several rows of which one is [selected]. */
@Composable
fun ChoiceRow(title: String, selected: Boolean, onSelect: () -> Unit, trailing: @Composable (() -> Unit)? = null) =
    FilledRow(Modifier.selectable(selected, role = Role.RadioButton, onClick = onSelect)) {
        ListItem(
            headlineContent = { Text(title) }, modifier = it, leadingContent = { RadioButton(selected, null) }, trailingContent = trailing, colors = rowColors(),
        )
    }

/** A switch with its title and one line about it. */
@Composable
fun SettingToggle(
    @DrawableRes icon: Int, @StringRes title: Int, checked: Boolean, onChange: (Boolean) -> Unit, @StringRes hint: Int, enabled: Boolean = true,
) = FilledRow(Modifier.toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)) {
    // With a large font the text would be squeezed between symbol and switch.
    val large = LocalDensity.current.fontScale > LARGE_FONT
    ListItem(
        headlineContent = { Text(stringResource(title)) }, modifier = it, supportingContent = { Text(stringResource(hint)) },
        leadingContent = if (large) null else { { SymbolIcon(icon, null) } }, trailingContent = { Switch(checked, null, enabled = enabled) },
        colors = if (enabled) rowColors() else greyRowColors(),
    )
}

/** Stands above the switches that this device cannot offer, and tells [why]. */
@Composable
fun UnavailableNote(@StringRes why: Int) = Row(
    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.secondaryContainer).padding(Spacing.medium)
        .semantics(mergeDescendants = true) {},
    horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
) {
    val color = MaterialTheme.colorScheme.onSecondaryContainer
    SymbolIcon(R.drawable.ic_information_outline, null, tint = color)
    Column {
        Text(stringResource(R.string.unavailable), color = color, style = MaterialTheme.typography.titleMedium)
        Text(stringResource(why), color = color, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Asks before something is gone for good. */
@Composable
fun DeleteDialog(title: String, text: String, onDismiss: () -> Unit, @StringRes action: Int = R.string.delete, onDelete: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    confirmButton = { TextButton({ onDismiss(); onDelete() }) { Text(stringResource(action)) } },
    dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    title = { Text(title) },
    text = { Text(text) },
)

@Composable
fun DeleteButton(description: String, onDelete: () -> Unit) = SymbolButton(R.drawable.ic_delete_outline, description, onDelete)

/** A symbol at the end of a row that can be tapped by itself. */
@Composable
fun SymbolButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) = IconButton(onClick) { SymbolIcon(icon, description) }

/** From this size on symbols give way to the text beside them. */
private const val LARGE_FONT = 1.3f

/** One option of a [ChoiceGroup]: [key] is what the caller stores, [icon] is optional. */
data class Choice<T>(val key: T, val label: String, @DrawableRes val icon: Int? = null)

/**
 * A row of two or three connected buttons of which exactly one is selected (list or map, theme, language): the
 * Material 3 Expressive connected button group. The options share the width and wrap their text instead of cutting it.
 */
@Suppress("ModifierParameter")
@Composable
fun <T> ChoiceGroup(options: List<Choice<T>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier.fillMaxWidth()) {
    // With a large font the labels need the width more than the symbols do.
    val showIcons = LocalDensity.current.fontScale <= LARGE_FONT
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    BoxWithConstraints(modifier) {
        // A label that does not fit its share of the row on one line would be split mid-word ("Deuts-ch"):
        // then the options stand one under the other, each over the whole width.
        val gap = ButtonGroupDefaults.ConnectedSpaceBetween
        val share = (maxWidth - gap * (options.size - 1)) / options.size
        val padding = ButtonDefaults.ContentPadding.calculateLeftPadding(LayoutDirection.Ltr) + ButtonDefaults.ContentPadding.calculateRightPadding(LayoutDirection.Ltr)
        val density = LocalDensity.current
        val fits = options.all { o ->
            val text = with(density) { measurer.measure(o.label, style).size.width.toDp() }
            val needed = text + padding
            (if (showIcons && o.icon != null) needed + SmallIcon + Spacing.small else needed) <= share
        }
        val button: @Composable (Int, Choice<T>, Modifier) -> Unit = { index, option, mod ->
            ToggleButton(
                checked = option.key == selected,
                onCheckedChange = { if (it) onSelect(option.key) },
                modifier = mod.heightIn(min = 48.dp).semantics { role = Role.RadioButton },
                shapes = when {
                    !fits -> androidx.compose.material3.ToggleButtonShapes(ToggleButtonDefaults.shape, ToggleButtonDefaults.pressedShape, ToggleButtonDefaults.checkedShape)
                    index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    index == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
            ) {
                val icon = option.icon.takeIf { showIcons }
                if (icon != null) SymbolIcon(icon, null, size = SmallIcon)
                Text(option.label, Modifier.padding(start = if (icon != null) Spacing.small else 0.dp))
            }
        }
        if (fits) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            options.forEachIndexed { i, o -> button(i, o, Modifier.weight(1f)) }
        } else Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
            options.forEachIndexed { i, o -> button(i, o, Modifier.fillMaxWidth()) }
        }
    }
}
