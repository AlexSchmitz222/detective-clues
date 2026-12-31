// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NamesTest {
    @Test fun `knows famous colleagues by a whole word of the name`() {
        assertEquals(Sleuth.HOLMES, Names.sleuth("Sherlock"))
        assertEquals(Sleuth.HOLMES, Names.sleuth("mr. holmes "))
        assertEquals(Sleuth.MARPLE, Names.sleuth("Miss Marple"))
        assertEquals(Sleuth.HAT, Names.sleuth("Columbo"))
    }

    @Test fun `everybody else is nobody special`() {
        for (name in listOf("", " ", "Anna", "Holmesson", "Marp")) assertNull(Names.sleuth(name))
    }
}
