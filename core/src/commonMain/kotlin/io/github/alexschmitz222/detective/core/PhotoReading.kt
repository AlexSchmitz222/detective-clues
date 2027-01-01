// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/** One line of text on a photo. [sure]: 0 to 100, as the recognition itself puts it. [x] and [y] are its middle, [height] is that of its letters. */
class ReadLine(val text: String, val sure: Float, val x: Int = 0, val y: Int = 0, val height: Int = 0)

/** Collects what the recognition reads in the views of one photo (see [Scan.views]) and says what game it shows. */
class PhotoReading(private val editions: List<Edition>) {
    private val views = mutableListOf<List<ReadLine>>()

    var result: Recognition = EditionMatcher.match(emptyList(), editions)
        private set

    /** Takes what stands in the next view. True if the others would say nothing new, so that nobody has to wait for them. */
    fun add(view: List<ReadLine>): Boolean {
        views += view
        result = EditionMatcher.match(views.flatten().map { it.text }, editions)
        val only = result.editions.singleOrNull()
        // On a sheet all names stand in the same direction and are dark.
        return only != null && result.found(only).size * 5 >= only.cards.size * 4 || views.size >= Scan.DIRECTIONS && sheet() != null
    }

    private fun sheet(): List<ReadLine>? = views.maxByOrNull(::letters)?.takeIf { letters(it) >= SHEET }

    /** In a picture without text something is read too, but the recognition is not sure of it. */
    private fun letters(view: List<ReadLine>) = view.filter { it.sure >= SURE }.sumOf { line -> line.text.count { it.isLetter() } }

    /** A new edition from a sheet that no edition fits, for the user to correct; null if the photo shows no sheet. */
    fun draft(key: String, name: String): Edition? = if (result.editions.isNotEmpty()) null else sheet()?.let { SheetReader.edition(it, key, name) }

    private companion object {
        const val SURE = 60f

        /** A sheet has some 180 letters, a board not even 100, and half of them upside down. */
        const val SHEET = 120
    }
}

/** Makes an edition from the lines of a note sheet. */
internal object SheetReader {
    /** What stands above each kind of card on the sheets, German and English first. */
    private val headings = mapOf(
        Category.PERSON to listOf("wer", "personen", "verdaechtige", "verdachtige", "tatverdachtige", "tater", "who", "suspects", "people"),
        Category.WEAPON to listOf("womit", "waffen", "waffe", "tatwaffe", "tatwaffen", "tatwerkzeuge", "what", "weapons"),
        Category.ROOM to listOf("wo", "raume", "tatort", "tatorte", "zimmer", "where", "rooms"),
    )

    private const val USUAL_PERSONS = 6
    private const val USUAL_ROOMS = 9
    private const val MAX_NAME = 40

    /** Ticks and crosses are taken for letters too, but with less certainty. */
    private const val LEGIBLE = 35f

    private class Found(val name: String, val line: ReadLine, val kind: Category?) {
        private val words = EditionMatcher.words(name)
        val word = words.joinToString("")

        /** A row of crosses is read as letters too, but not as a real word. */
        val isName = words.any { it.length >= EditionMatcher.SHORTEST } && word.toSet().size > 1
    }

    /** Null if there are too few names. Without headings the first ones are taken for the persons and the last ones for the rooms. */
    fun edition(lines: List<ReadLine>, key: String, name: String): Edition? {
        val found = lines.filter { it.sure >= LEGIBLE }.map { line ->
            val text = line.text.trim { !it.isLetter() }
            val word = EditionMatcher.words(text).joinToString("")
            Found(text.take(MAX_NAME), line, headings.entries.firstOrNull { word in it.value }?.key)
        }
        val above = found.filter { it.kind != null }
        val names = mutableListOf<Found>()
        for (one in found - above.toSet()) if (one.isName) {
            // Some photos show two sheets side by side.
            if (names.none { EditionMatcher.distance(it.word, one.word, EditionMatcher.allowed(it.word)) <= EditionMatcher.allowed(it.word) }) names += one
        }
        val sorted = if (above.map { it.kind }.toSet().size == Category.entries.size) names.groupBy { heading(it.line, above)?.kind }
        else names.withIndex().groupBy({ (index) ->
            if (index < USUAL_PERSONS) Category.PERSON else if (index < names.size - USUAL_ROOMS) Category.WEAPON else Category.ROOM
        }) { it.value }
        val cards = Category.entries.flatMap { category ->
            sorted[category].orEmpty().mapIndexed { index, one -> Card("${category.id}.own${index + 1}", category, written(one.name)) }
        }
        return Edition(key, cards, name).takeIf { Editions.problems(it).isEmpty() }
    }

    /** The last heading above the [line]; if two stand side by side, the one that is in the same column. */
    private fun heading(line: ReadLine, headings: List<Found>): Found? {
        val above = headings.filter { it.line.y < line.y }
        val lowest = above.maxByOrNull { it.line.y } ?: return null
        return above.filter { lowest.line.y - it.line.y <= SAME_ROW * lowest.line.height }.minByOrNull { kotlin.math.abs(it.line.x - line.x) }
    }

    /** Headings of the same row can stand that many times their height apart, because nobody holds the phone quite straight. */
    private const val SAME_ROW = 2

    /** Many sheets are printed in capital letters. */
    private fun written(text: String): String =
        if (text != text.uppercase()) text else text.lowercase().split(' ').joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
}
