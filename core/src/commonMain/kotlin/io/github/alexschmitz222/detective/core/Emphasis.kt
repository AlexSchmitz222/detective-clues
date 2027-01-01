// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/** A piece of a sentence; the [strong] ones stand out. */
data class Piece(val text: String, val strong: Boolean)

object Emphasis {
    /** The pieces of a [text] in which what stands out is between « and ». */
    fun pieces(text: String): List<Piece> = text.split('«', '»').mapIndexed { index, part -> Piece(part, index % 2 == 1) }.filter { it.text.isNotEmpty() }
}
