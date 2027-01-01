// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PhotoReadingTest {
    private val classic = Editions.builtIn.first()
    private val noise = listOf(ReadLine("EEE xx", 20f), ReadLine("ur an A", 41f))

    private fun lines(vararg texts: String, sure: Float = 90f) = texts.mapIndexed { index, text -> ReadLine(text, sure, 100, 60 * index, 40) }
    private fun Edition.names(kind: Category) = cards.filter { it.category == kind }.map { it.name }

    @Test fun `a sheet that is read well is enough at once`() {
        val reading = PhotoReading(Editions.builtIn)
        assertTrue(reading.add(lines(*classic.cards.map { it.name }.toTypedArray())))
        assertEquals(listOf(classic), reading.result.editions)
        assertNull(reading.draft("own.1", "Neu"))
    }

    @Test fun `the names of a board are collected from all views`() {
        val reading = PhotoReading(Editions.builtIn)
        val rooms = classic.names(Category.ROOM)
        for (view in 0 until Scan.VIEWS) assertFalse(reading.add(noise + lines(*rooms.filterIndexed { index, _ -> index % Scan.VIEWS == view }.toTypedArray())))
        assertEquals(listOf("classic-de", "2015-de", "2023-de"), reading.result.editions.map { it.key })
        assertEquals(9, reading.result.found(classic).size)
        assertEquals(rooms, reading.result.expected(classic).map { it.name })
    }

    @Test fun `a photo of something else says nothing`() {
        val reading = PhotoReading(Editions.builtIn)
        repeat(Scan.VIEWS) { assertFalse(reading.add(noise)) }
        assertEquals(emptyList(), reading.result.editions)
        assertNull(reading.draft("own.1", "Neu"))
    }

    /** As it was read from a real sheet, where the weapons and the rooms stand side by side. */
    private val swedish = listOf(
        ReadLine("PERSONEN", 92f, 870, 35, 71), ReadLine("SACK SENAP", 87f, 800, 136, 52), ReadLine("VIKTOR PLOMMON", 72f, 750, 188, 59),
        ReadLine("GREGER GRÖN", 82f, 780, 245, 54), ReadLine("PATRICIA PÄFÄGEL", 91f, 760, 298, 60), ReadLine("KASSANDRA SCHARLAKAN", 84f, 700, 348, 67),
        ReadLine("VIVi vIT", 67f, 850, 412, 48), ReadLine("WAFFEN", 88f, 310, 442, 69), ReadLine("RÄUME", 96f, 1290, 531, 62),
        ReadLine("KNIV", 64f, 270, 548, 48), ReadLine("LIUSSTAKE", 67f, 170, 610, 60), ReadLine("HALLEN", 90f, 1200, 618, 51), ReadLine("PISTOL", 48f, 230, 661, 52),
        ReadLine("MATSALEN", 79f, 1150, 673, 49), ReadLine("KÖKET", 89f, 1210, 726, 51), ReadLine("X XXX", 91f, 600, 740, 51), ReadLine("x IX", 91f, 600, 745, 51), ReadLine("UTEPLATSEN", 89f, 1120, 781, 53),
        ReadLine("| REP", 96f, 290, 822, 44), ReadLine("oOm m", 20f, 290, 850, 44), ReadLine("YXA", 38f, 290, 931, 45), ReadLine("KNIV", 64f, 2270, 548, 48),
    )

    @Test fun `an unknown sheet becomes an edition that can be stored`() {
        val reading = PhotoReading(Editions.builtIn)
        repeat(Scan.DIRECTIONS - 1) { assertFalse(reading.add(noise)) }
        // There is no use in looking for light letters on a sheet.
        assertTrue(reading.add(swedish))
        val edition = assertNotNull(reading.draft("own.1", "Neu"))
        assertEquals(listOf("Sack Senap", "Viktor Plommon", "Greger Grön", "Patricia Päfägel", "Kassandra Scharlakan", "VIVi vIT"), edition.names(Category.PERSON))
        assertEquals(listOf("Kniv", "Liusstake", "Pistol", "Rep", "Yxa"), edition.names(Category.WEAPON))
        assertEquals(listOf("Hallen", "Matsalen", "Köket", "Uteplatsen"), edition.names(Category.ROOM))
        assertEquals(edition, LibraryJson.read(LibraryJson.write(Library(editions = listOf(edition)))).editions.single())
    }

    @Test fun `without headings the order decides`() {
        val names = List(6) { "Person " + "abcdef"[it].toString().repeat(4) } + List(7) { "Waffe " + "abcdefg"[it].toString().repeat(4) } +
            List(9) { "Saal " + "abcdefghi"[it].toString().repeat(4) }
        val edition = assertNotNull(SheetReader.edition(lines(*names.toTypedArray()), "own.1", "Neu"))
        assertEquals(listOf(6, 7, 9), Category.entries.map { edition.names(it).size })
        assertEquals(names, edition.cards.map { it.name })
        assertNull(SheetReader.edition(lines(*names.take(10).toTypedArray()), "own.1", "Neu"))
        assertNull(SheetReader.edition(emptyList(), "own.1", "Neu"))
    }
}
