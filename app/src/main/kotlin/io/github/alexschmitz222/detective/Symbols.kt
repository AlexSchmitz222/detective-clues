// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.icu.text.BreakIterator
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.ImeAction
import io.github.alexschmitz222.detective.core.Card
import io.github.alexschmitz222.detective.core.Symbols

/** A symbol that comes with the app: its [name] as it is stored, and what it shows, for TalkBack. */
private class CardIcon(val name: String, @DrawableRes val drawable: Int, @StringRes val label: Int)

private val cardIcons = listOf(
    CardIcon("pistol", R.drawable.ic_pistol, R.string.symbol_pistol),
    CardIcon("knife-military", R.drawable.ic_knife_military, R.string.symbol_dagger),
    CardIcon("lasso", R.drawable.ic_lasso, R.string.symbol_rope),
    CardIcon("candelabra", R.drawable.ic_candelabra, R.string.symbol_candlestick),
    CardIcon("pipe-wrench", R.drawable.ic_pipe_wrench, R.string.symbol_wrench),
    CardIcon("pipe", R.drawable.ic_pipe, R.string.symbol_pipe),
    CardIcon("knife", R.drawable.ic_knife, R.string.symbol_knife),
    CardIcon("baseball-bat", R.drawable.ic_baseball_bat, R.string.symbol_club),
    CardIcon("axe", R.drawable.ic_axe, R.string.symbol_axe),
    CardIcon("dumbbell", R.drawable.ic_dumbbell, R.string.symbol_dumbbell),
    CardIcon("trophy-outline", R.drawable.ic_trophy_outline, R.string.symbol_trophy),
    CardIcon("bottle-tonic-skull-outline", R.drawable.ic_bottle_tonic_skull_outline, R.string.symbol_poison),
    CardIcon("stove", R.drawable.ic_stove, R.string.symbol_kitchen),
    CardIcon("piano", R.drawable.ic_piano, R.string.symbol_piano),
    CardIcon("greenhouse", R.drawable.ic_greenhouse, R.string.symbol_greenhouse),
    CardIcon("silverware-fork-knife", R.drawable.ic_silverware_fork_knife, R.string.symbol_cutlery),
    CardIcon("billiards", R.drawable.ic_billiards, R.string.symbol_billiards),
    CardIcon("bookshelf", R.drawable.ic_bookshelf, R.string.symbol_books),
    CardIcon("sofa", R.drawable.ic_sofa, R.string.symbol_sofa),
    CardIcon("door-open", R.drawable.ic_door_open, R.string.symbol_door),
    CardIcon("desk", R.drawable.ic_desk, R.string.symbol_desk),
    CardIcon("grill", R.drawable.ic_grill, R.string.symbol_grill),
    CardIcon("hot-tub", R.drawable.ic_hot_tub, R.string.symbol_tub),
    CardIcon("theater", R.drawable.ic_theater, R.string.symbol_stage),
    CardIcon("bed-outline", R.drawable.ic_bed_outline, R.string.symbol_bed),
    CardIcon("telescope", R.drawable.ic_telescope, R.string.symbol_telescope),
    CardIcon("home-outline", R.drawable.ic_home_outline, R.string.symbol_house),
    CardIcon("account-outline", R.drawable.ic_account_outline, R.string.symbol_person),
)

/** The stored [symbol] of a card. One that this version does not know is left out. */
@Composable
fun CardSymbol(symbol: String) {
    if (symbol.startsWith(Symbols.EMOJI)) Text(symbol.removePrefix(Symbols.EMOJI), style = MaterialTheme.typography.labelLarge, maxLines = 1)
    else cardIcons.firstOrNull { Symbols.MDI + it.name == symbol }?.let { SymbolIcon(it.drawable, null, size = SmallIcon) }
}

/** The first [count] signs of what was typed. An emoji can be many characters long and still is one sign. */
fun firstSigns(text: String, count: Int): String {
    val plain = text.trim()
    val signs = BreakIterator.getCharacterInstance().apply { setText(plain) }
    repeat(count) { if (signs.next() == BreakIterator.DONE) return plain }
    return plain.substring(0, signs.current())
}

/** Asks for the symbol of a [card]: one of the app, any emoji, or none. A tap on one is the answer. */
@Composable
fun SymbolSheet(card: Card, onDismiss: () -> Unit, onChoose: (String?) -> Unit) {
    var typed by rememberSaveable { mutableStateOf(card.symbol?.takeIf { it.startsWith(Symbols.EMOJI) }?.removePrefix(Symbols.EMOJI).orEmpty()) }
    fun done() = onChoose(typed.takeIf { it.isNotEmpty() }?.let { Symbols.EMOJI + it })
    AppSheet(
        stringResource(R.string.symbol_for, card.name), onDismiss,
        footer = {
            PillButton(stringResource(R.string.no_symbol), { onChoose(null) })
            PillButton(stringResource(R.string.save), ::done, kind = PillKind.Primary, enabled = typed.isNotEmpty())
        },
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            for (icon in cardIcons) ToolButton(
                icon.drawable, stringResource(icon.label), { onChoose(Symbols.MDI + icon.name) }, active = card.symbol == Symbols.MDI + icon.name,
            )
        }
        SignField(typed, R.string.own_emoji, 1, { done() }) { typed = it }
    }
}

/** A field for at most [count] signs. */
@Composable
fun SignField(value: String, @StringRes label: Int, count: Int, onDone: () -> Unit, onChange: (String) -> Unit) = OutlinedTextField(
    value, { onChange(firstSigns(it, count)) }, Modifier.fillMaxWidth(),
    label = { Text(stringResource(label)) }, singleLine = true,
    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { if (value.isNotEmpty()) onDone() }),
)
