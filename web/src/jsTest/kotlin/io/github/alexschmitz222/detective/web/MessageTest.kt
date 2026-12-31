// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class MessageTest {
    @AfterTest
    fun reset() { language = Language.ENGLISH }

    @Test
    fun putsTheValuesInTheirPlaces() {
        val message = Message("%1\$s shows %2\$s", "%2\$s von %1\$s")
        assertEquals("Ben shows Rope", message("Ben", "Rope"))
        language = Language.GERMAN
        assertEquals("Seil von Ben", message("Ben", "Seil"))
    }

    @Test
    fun aPlaceWithoutANumberIsTheFirst() = assertEquals("7 games, 100 %", Message("%d games, 100 %%", "")(7))

    @Test
    fun whatIsPutInIsLeftAsItIs() = assertEquals("%d \$1 %% asks", Message("%1\$s asks", "")("%d \$1 %%"))

    @Test
    fun oneIsNotMany() {
        val games = Plural("%d game", "%d games", "%d Spiel", "%d Spiele")
        assertEquals(listOf("0 games", "1 game", "2 games"), listOf(0, 1, 2).map { games(it) })
        language = Language.GERMAN
        assertEquals(listOf("0 Spiele", "1 Spiel", "2 Spiele"), listOf(0, 1, 2).map { games(it) })
    }

    @Test
    fun theTextsOfTheAndroidAppArrive() {
        assertEquals("1 game added.", Texts.import_added(1))
        language = Language.GERMAN
        assertEquals("3 Spiele hinzugefügt.", Texts.import_added(3))
    }
}
