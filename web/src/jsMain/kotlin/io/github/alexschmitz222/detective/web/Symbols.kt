// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

/** A symbol for cards that comes with the app: its [name] as it is stored, its outline, and what it shows, for a screen reader. */
class CardIcon(val name: String, val path: String, private val message: Message) {
    val label get() = message()
}

/** As in the Android app. One that this version does not know is left out. */
val cardIcons by lazy {
    listOf(
        CardIcon("pistol", Icons.pistol, Texts.symbol_pistol),
        CardIcon("knife-military", Icons.knife_military, Texts.symbol_dagger),
        CardIcon("lasso", Icons.lasso, Texts.symbol_rope),
        CardIcon("candelabra", Icons.candelabra, Texts.symbol_candlestick),
        CardIcon("pipe-wrench", Icons.pipe_wrench, Texts.symbol_wrench),
        CardIcon("pipe", Icons.pipe, Texts.symbol_pipe),
        CardIcon("knife", Icons.knife, Texts.symbol_knife),
        CardIcon("baseball-bat", Icons.baseball_bat, Texts.symbol_club),
        CardIcon("axe", Icons.axe, Texts.symbol_axe),
        CardIcon("dumbbell", Icons.dumbbell, Texts.symbol_dumbbell),
        CardIcon("trophy-outline", Icons.trophy_outline, Texts.symbol_trophy),
        CardIcon("bottle-tonic-skull-outline", Icons.bottle_tonic_skull_outline, Texts.symbol_poison),
        CardIcon("stove", Icons.stove, Texts.symbol_kitchen),
        CardIcon("piano", Icons.piano, Texts.symbol_piano),
        CardIcon("greenhouse", Icons.greenhouse, Texts.symbol_greenhouse),
        CardIcon("silverware-fork-knife", Icons.silverware_fork_knife, Texts.symbol_cutlery),
        CardIcon("billiards", Icons.billiards, Texts.symbol_billiards),
        CardIcon("bookshelf", Icons.bookshelf, Texts.symbol_books),
        CardIcon("sofa", Icons.sofa, Texts.symbol_sofa),
        CardIcon("door-open", Icons.door_open, Texts.symbol_door),
        CardIcon("desk", Icons.desk, Texts.symbol_desk),
        CardIcon("grill", Icons.grill, Texts.symbol_grill),
        CardIcon("hot-tub", Icons.hot_tub, Texts.symbol_tub),
        CardIcon("theater", Icons.theater, Texts.symbol_stage),
        CardIcon("bed-outline", Icons.bed_outline, Texts.symbol_bed),
        CardIcon("telescope", Icons.telescope, Texts.symbol_telescope),
        CardIcon("home-outline", Icons.home_outline, Texts.symbol_house),
        CardIcon("account-outline", Icons.account_outline, Texts.symbol_person),
    )
}

/** The first [count] signs of what was typed. An emoji can be many characters long and still is one sign. */
fun firstSigns(text: String, count: Int): String = signs(text.trim()).take(count).joinToString("")

@Suppress("UNUSED_PARAMETER", "UNUSED_VARIABLE") // The scripts use them.
private fun signs(text: String): Array<String> {
    // Firefox learned to segment only in 2024; without it an emoji of several parts can be cut.
    if (js("typeof Intl.Segmenter") == "undefined") return js("Array.from(text)")
    val segmenter = js("new Intl.Segmenter()")
    return js("Array.from(segmenter.segment(text), function (part) { return part.segment; })")
}
