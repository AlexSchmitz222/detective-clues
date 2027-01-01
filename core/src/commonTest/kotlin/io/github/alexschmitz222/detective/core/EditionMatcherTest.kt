// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EditionMatcherTest {
    private fun keys(vararg lines: String, editions: List<Edition> = Editions.builtIn) = EditionMatcher.match(lines.toList(), editions).editions.map { it.key }
    private fun names(key: String, vararg kinds: Category) = Editions.of(key)!!.cards.filter { it.category in kinds }.map { it.name }
    private val sheet = Category.entries.toTypedArray()

    @Test fun `every sheet is known by its names`() {
        for (edition in Editions.builtIn) {
            val result = EditionMatcher.match(names(edition.key, *sheet), Editions.builtIn)
            assertEquals(listOf(edition.key), result.editions.map { it.key })
            assertEquals(edition.cards, result.found(edition))
        }
    }

    @Test fun `names without letters are no problem, they are only never found`() {
        val classic = Editions.builtIn.first()
        val own = classic.copy(key = "own.1", name = "Own", cards = classic.cards.mapIndexed { index, card -> if (index % 7 == 0) card.copy(name = listOf("42", "🧁", "Ключ")[index / 7]) else card })
        val result = EditionMatcher.match(own.cards.map { it.name }, listOf(own))
        assertEquals(listOf("own.1"), result.editions.map { it.key })
        assertEquals(own.cards.filterIndexed { index, _ -> index % 7 != 0 }, result.found(own))
    }

    @Test fun `in capital letters and in one long line`() {
        for (edition in Editions.builtIn) assertEquals(listOf(edition.key), keys(names(edition.key, *sheet).joinToString(" ").uppercase()))
    }

    @Test fun `boards with the same rooms are asked about`() {
        for (key in listOf("classic-de", "2015-de", "2023-de"))
            assertEquals(listOf("classic-de", "2015-de", "2023-de"), keys(*names(key, Category.ROOM).toTypedArray()))
        assertEquals(listOf("2008-de"), keys(*names("2008-de", Category.ROOM).toTypedArray()))
        assertEquals(listOf("classic-en"), keys(*names("classic-en", Category.ROOM).toTypedArray()))
    }

    @Test fun `short names as on many sheets`() {
        val rooms = names("classic-de", Category.ROOM, Category.WEAPON).toTypedArray()
        // One short word is not enough to be sure, but it says which one is likeliest.
        assertEquals(listOf("classic-de", "2023-de", "2015-de"), keys("Gatow", "Prof. Bloom", "Grün", "Porz", "Gloria", "Weiß", *rooms))
        assertEquals("2015-de", keys("Gatow", "Prof. Bloom", "Grün", "Porz", "Gloria", "Orchidee", *rooms).first())
        assertEquals(listOf("classic-de"), keys("Oberst v. Gatow", "Prof. Bloom", "Rev. Grün", "Bar. v. Porz", "Frl. Gloria", "Frau Weiß", *rooms))
    }

    @Test fun `without the one who differs it is asked`() {
        val rest = names("classic-de", *sheet).filter { it != "Frau Weiß" }.toTypedArray()
        assertEquals(listOf("classic-de", "2015-de"), keys(*rest))
    }

    @Test fun `read from a photo of a real board`() {
        // The old English one, turned into all four directions.
        val lines = listOf(
            "FALL", "RAIN", "sonn WABBINSTON ı", "SONSERVATORY", "KITCHEN", "BALL RooM", "CÜdıedo", "START", "STUDY", "Sacası Passact", "LOUNGE", "HALL",
            "noox ı1ıv8", "giLLIARD", "LIBRARY", "roOM", "ININIG", "DININg",
        )
        assertEquals(listOf("classic-en"), keys(*lines.toTypedArray()))
    }

    @Test fun `what is no known edition stays unknown`() {
        val swedish = arrayOf(
            "GASTER", "SACK SENAP", "VIKTOR PLOMMON", "GREGER GRÖN", "PATRICIA PÄFÄGEL", "KASSANDRA SCHARLAKAN", "VIVI VIT", "VAPEN", "RUM", "LSUSSTAKE", "HALLEN",
            "PISTOL", "MATSALEN", "KÖKET", "GIFT", "TROFE", "UTEPLATSEN", "REP", "OBSERVATORIET", "SLAGTRÄ", "BIOSALONGEN", "YXA", "VARDAGSRUMMET", "HANTEL",
            "SPAAVDELNINGEN", "GÄSTHUSET|",
        )
        assertEquals(emptyList(), keys(*swedish))
        assertEquals(emptyList(), keys("KEUKEN", "EETKAMER", "HAL", "SALON", "BIBLIOTHEEK", "STUDEERKAMER", "BILJARTKAMER", "SERRE", "BALZAAL"))
        assertEquals(emptyList(), keys("Monopoly", "Schlossallee", "Bibliothek", "Küche"))
        assertEquals(emptyList(), keys())
    }

    /** What was typed by a machine that misreads every tenth letter, leaves out lines, and adds nonsense. */
    @Test fun `never the wrong one without asking`() {
        val random = Random(5)
        val letters = "abcdefghijklmnopqrstuvwxyzäöü.|1"
        var asked = 0
        var sure = 0
        repeat(600) { round ->
            val edition = Editions.builtIn[round % Editions.builtIn.size]
            val lines = edition.cards.shuffled(random).take(random.nextInt(8, edition.cards.size + 1)).map { card ->
                card.name.map { if (random.nextInt(10) == 0) letters.random(random) else it }.joinToString("")
            } + List(random.nextInt(8)) { List(random.nextInt(3, 12)) { letters.random(random) }.joinToString("") }
            val fitting = EditionMatcher.match(lines.shuffled(random), Editions.builtIn).editions.map { it.key }
            if (fitting.isEmpty()) return@repeat
            assertTrue(edition.key in fitting, "${edition.key} taken for $fitting from $lines")
            if (fitting.size == 1) sure++ else asked++
        }
        assertTrue(sure + asked > 540, "only $sure sure and $asked asked")
        assertTrue(sure > 350, "only $sure sure")
    }

    @Test fun `an edition of one's own is found too`() {
        val own = Edition("own.1", names("classic-de", Category.WEAPON, Category.ROOM).mapIndexed { index, name ->
            Card("weapon.own$index", if (index < 6) Category.WEAPON else Category.ROOM, name)
        } + listOf("Tante Emma", "Onkel Otto").mapIndexed { index, name -> Card("person.own$index", Category.PERSON, name) }, "Familie")
        val rest = names("classic-de", Category.WEAPON, Category.ROOM).toTypedArray()
        assertEquals(listOf("own.1"), keys("Tante Emma", "Onkel Otto", *rest, editions = listOf(own) + Editions.builtIn))
    }
}
