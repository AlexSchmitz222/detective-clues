// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.math.min

/**
 * What was found on a photo of a note sheet or a board. [editions]: one, and it is that; several, the likeliest first, and only the user
 * can tell which one, because the photo shows too little that differs; none, and it is an unknown one, or too little could be read.
 */
class Recognition internal constructor(val editions: List<Edition>, private val read: Set<String>) {
    /** The cards of the [edition] whose names were on the photo. */
    fun found(edition: Edition): List<Card> = edition.cards.filter { mark(it) in read }

    /** All cards of the kinds that are on the photo: of a board only the rooms. */
    fun expected(edition: Edition): List<Card> = found(edition).map { it.category }.toSet().let { kinds -> edition.cards.filter { it.category in kinds } }

    internal companion object {
        fun mark(card: Card) = card.key + card.name
    }
}

/** Finds out which edition it is from the words on a photo. They are read by a machine, so letters can be wrong, missing or too many. */
object EditionMatcher {
    /** Fewer names say nothing: other games and languages have a word or two in common. */
    private const val ENOUGH = 5

    /** A single word can be read into a stain. Only a lead of two is sure, and that is what one name of a sheet makes. */
    private const val MARGIN = 2

    private class Name(val text: String, val edition: Edition, val card: Card, val whole: Boolean)

    fun match(lines: List<String>, editions: List<Edition>): Recognition {
        val names = editions.flatMap { edition ->
            edition.cards.flatMap { card ->
                val words = words(card.name)
                // Many sheets say only "Gatow" or "Prof. Bloom".
                listOfNotNull(
                    Name(words.joinToString(""), edition, card, true),
                    // A name of an own edition can also have no letters at all that are read here: an emoji, a number, another script.
                    words.lastOrNull()?.takeIf { card.category == Category.PERSON && words.size > 1 }?.let { Name(it, edition, card, false) },
                )
            }
        }.filter { it.text.length >= SHORTEST }
        val found = lines.flatMap { line -> namesIn(words(line), names) }
        val whole = found.filter { it.whole }.map { it.text }.toSet()
        val points = editions.associateWith { edition -> points(edition, found.filter { it.edition.key == edition.key }.map { it.card }.toSet(), whole) }
        val best = points.values.filterNotNull().maxOrNull() ?: 0
        val close = points.filter { (_, points) -> points != null && points > best - MARGIN }.entries.sortedByDescending { it.value }
        return Recognition(close.map { it.key }, found.map { Recognition.mark(it.card) }.toSet())
    }

    /** Null if it cannot be this [edition], of which these [cards] were found. [read]: all whole names. */
    private fun points(edition: Edition, cards: Set<Card>, read: Set<String>): Int? {
        // The same edition in another language has some words in common too, but never most of one kind.
        val most = Category.entries.any { kind -> cards.count { it.category == kind } * 2 >= edition.cards.count { it.category == kind } }
        if (cards.size < ENOUGH || !most) return null
        // What was read and is not in this edition speaks against it.
        val known = edition.cards.map { words(it.name).joinToString("") }.toSet()
        return (cards.size - read.count { it !in known }).takeIf { it > 0 }
    }

    /** Names that the words in [place] could mean; the higher [weight], the surer. */
    private class Hit(val place: IntRange, val names: List<Name>, val weight: Int)

    /** The names that stand in one line. Every word belongs to one name only, the longest and the one that is closest to it. */
    private fun namesIn(words: List<String>, names: List<Name>): List<Name> {
        // Words can be torn apart or run together, so what counts is the text without gaps.
        val hits = (1..min(MOST_WORDS, words.size)).flatMap { count ->
            (0..words.size - count).mapNotNull { start ->
                val place = start until start + count
                val text = place.joinToString("") { words[it] }
                val weights = names.associateWith { name ->
                    val distance = distance(text, name.text, allowed(name.text))
                    if (distance <= allowed(name.text)) name.text.length - WRONG_LETTER * distance else 0
                }
                val best = weights.values.maxOrNull() ?: 0
                if (best > 0) Hit(place, weights.filter { it.value == best }.keys.toList(), best) else null
            }
        }
        val free = words.indices.toMutableSet()
        return hits.sortedByDescending { it.weight }.filter { hit -> free.containsAll(hit.place.toList()).also { if (it) free -= hit.place.toSet() } }.flatMap { it.names }
    }

    /** So many right letters make up for a wrong one. With less than four, a name that is just close enough still counts for something. */
    private const val WRONG_LETTER = 3
    /** Fewer letters are no name. */
    internal const val SHORTEST = 3
    private const val MOST_WORDS = 5

    /** How many letters may be wrong. In a short word one more would make another word of it. */
    internal fun allowed(name: String) = if (name.length < 5) 0 else name.length / 4

    /** Small letters without dots and accents, and digits as the letters they are mistaken for. */
    internal fun words(text: String): List<String> = buildString {
        for (letter in text.lowercase()) append(letters[letter] ?: if (letter in 'a'..'z') letter else ' ')
    }.split(' ').filter { it.isNotEmpty() }

    private val letters: Map<Char, String> = buildMap {
        for ((plain, signs) in listOf("a" to "äàáâå", "o" to "öòóô0", "u" to "üùúû", "e" to "éèêë", "i" to "íìîï1|", "s" to "5", "c" to "ç", "n" to "ñ"))
            for (sign in signs) put(sign, plain)
        put('ß', "ss")
    }

    /** How many letters have to be changed, added or left out; more than [limit] is not counted any further. */
    internal fun distance(a: String, b: String, limit: Int): Int {
        if (a.length - b.length !in -limit..limit) return limit + 1
        var above = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val row = IntArray(b.length + 1)
            row[0] = i
            for (j in 1..b.length) row[j] = minOf(above[j] + 1, row[j - 1] + 1, above[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            above = row
        }
        return min(above[b.length], limit + 1)
    }
}
