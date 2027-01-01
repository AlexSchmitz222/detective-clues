// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GuideTest {
    private val ways = Help.entries.flatMap { help -> listOf(true, false).map { help to it } }
    private fun lessons(help: Help = Help.FILL, suspicions: Boolean = true, language: String = "de") = Guide.lessons(language, "Ich", help, suspicions)
    private fun List<Lesson>.about(topic: Topic) = first { it.topic == topic }
    private fun Picture.sheet() = NoteSheet(game, emptyMap())
    private fun Lesson.end() = picture(taps.size)

    @Test fun `a page for each handgrip in the order of a game`() {
        val before = listOf(Topic.BEGIN, Topic.CARDS, Topic.CROSS, Topic.TICK, Topic.ROW, Topic.FIX)
        val after = listOf(Topic.SOLUTION, Topic.HIDE)
        for ((help, suspicions) in ways) {
            val noting = if (suspicions && help != Help.PAPER) Topic.SUSPICION else Topic.ONE_OF
            assertEquals(before + noting + after, lessons(help, suspicions).map { it.topic }, "$help, $suspicions")
        }
    }

    @Test fun `each page goes on where the one before has ended`() {
        for ((help, suspicions) in ways) lessons(help, suspicions).zipWithNext { one, next -> assertEquals(one.end().game, next.start.game, "${next.topic}") }
    }

    @Test fun `it taps only what can be tapped in the app`() {
        for ((help, suspicions) in ways) for (lesson in lessons(help, suspicions)) lesson.taps.forEachIndexed { done, tap ->
            val before = lesson.picture(done)
            when (val at = tap.at) {
                Aim.NewGame -> assertEquals(Scene.GAMES, before.scene)
                is Aim.Choice -> { assertEquals(Scene.CARDS, before.scene); assertTrue(before.game.cards.any { it.key == at.card } && at.card !in before.game.myCards) }
                is Aim.Field -> { assertEquals(Scene.TABLE, before.scene); assertEquals(Origin.MINE, before.sheet()[at.cell].origin, "${lesson.topic}"); assertTrue(at.cell.card !in before.game.myCards) }
                is Aim.Name -> { assertEquals(Scene.TABLE, before.scene); assertTrue(at.player != before.game.me && before.game.players.any { it.id == at.player }) }
                Aim.AddSuspicion, Aim.Eye -> assertEquals(Scene.TABLE, before.scene)
            }
            assertNotEquals(before, tap.then)
        }
    }

    @Test fun `it never contradicts itself and finds the culprit`() {
        for ((help, suspicions) in ways) {
            val lessons = lessons(help, suspicions)
            for (lesson in lessons) assertNull(Deduction.solve(lesson.end().game).conflict, "$help, ${lesson.topic}")
            val solving = lessons.about(Topic.SOLUTION)
            // Before the tap only one is left, and after it there is a tick.
            assertEquals(1, solving.start.sheet().candidates(Category.PERSON).size)
            assertTrue(solving.end().sheet().found(Category.PERSON))
            assertEquals(solving.start.sheet().candidates(Category.PERSON), solving.end().sheet().candidates(Category.PERSON))
        }
    }

    @Test fun `what the app does by itself stands out`() {
        val (_, bens, _) = lessons().first().start.game.cards.map { it.key }
        val crosses = setOf(Cell(bens, SOLUTION), Cell(bens, Guide.ANNA))
        val tick = lessons().about(Topic.TICK)
        assertEquals(crosses + Cell(bens, Guide.BEN), tick.changed(2))
        assertEquals(crosses, lessons().about(Topic.ROW).run { assertTrue(taps.isEmpty()); changed(0) })
        // On paper the user does it, one cross after the other.
        val row = lessons(Help.PAPER).about(Topic.ROW)
        assertEquals(crosses, row.changed(2, since = 0))
        assertEquals(setOf(Cell(bens, Guide.ANNA)), row.changed(2))
    }

    @Test fun `a slip is gone at the end`() {
        for ((help, suspicions) in ways) lessons(help, suspicions).about(Topic.FIX).run {
            assertEquals(start.game, end().game)
            assertEquals(listOf(Marks.NO, Marks.YES, Marks.MAYBE, null), taps.map { it.then.game.marks[(it.at as Aim.Field).cell] })
        }
    }

    @Test fun `noting something fills in more than one field`() {
        for (suspicions in listOf(true, false)) for (help in Help.entries) {
            val lesson = lessons(help, suspicions).first { it.topic == Topic.SUSPICION || it.topic == Topic.ONE_OF }
            assertTrue(lesson.changed(1).size > 1, "$help, $suspicions")
        }
    }

    @Test fun `the cards are named in the language of the app`() {
        assertEquals("Fräulein Gloria", lessons().first().start.game.cards.first().name)
        assertEquals("Miss Scarlett", lessons(language = "en").first().start.game.cards.first().name)
        assertEquals(9, lessons(language = "fr").first().start.game.cards.size)
    }

    @Test fun `without motion each page has a picture that tells something`() {
        for ((help, suspicions) in ways) for (lesson in lessons(help, suspicions)) {
            assertTrue(lesson.still in 0..lesson.taps.size)
            if (lesson.topic == Topic.HIDE) assertTrue(lesson.picture(lesson.still).covered)
        }
    }
}
