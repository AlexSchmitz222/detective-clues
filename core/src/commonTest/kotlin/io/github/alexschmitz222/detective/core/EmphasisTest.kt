// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.test.Test
import kotlin.test.assertEquals

class EmphasisTest {
    @Test
    fun `what stands between the signs stands out`() {
        assertEquals(
            listOf(Piece("The app is ", false), Piece("dark", true), Piece(".", false)),
            Emphasis.pieces("The app is «dark»."),
        )
        assertEquals(listOf(Piece("Always", true), Piece(" and ", false), Piece("never", true)), Emphasis.pieces("«Always» and «never»"))
    }

    @Test
    fun `a text without the signs is one piece`() {
        assertEquals(listOf(Piece("Nothing special.", false)), Emphasis.pieces("Nothing special."))
        assertEquals(emptyList(), Emphasis.pieces(""))
    }
}
