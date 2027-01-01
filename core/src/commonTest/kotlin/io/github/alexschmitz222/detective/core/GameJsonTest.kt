// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.test.assertFalse

class GameJsonTest {
    private val full = sample(4, me = 2, open = setOf("room.hall")).run {
        copy(
            cards = cards.map { if (it.key == "weapon.rope") it.copy(name = "Strick \"alt\"", symbol = "emoji:🪢") else it } + Card("own.1", Category.WEAPON, "Schürhaken"),
            handSizes = mapOf(1 to 5, 2 to 4),
            entries = listOf(Suspicion(1, 1, THREE, 3, "person.bloom"), Suspicion(2, 2, THREE, null, null), Accusation(4, 3, THREE)),
            marks = mapOf(Cell("person.bloom", SOLUTION) to Marks.MAYBE, Cell("person.bloom", 4) to "own.7"),
            shownCards = setOf(Cell("weapon.rope", 3)), help = Help.COMBINE, finished = true,
        )
    }

    @Test fun `round trip`() {
        assertEquals(full, GameJson.read(GameJson.write(full)))
        assertEquals(sample(), GameJson.read(GameJson.write(sample())))
    }

    @Test fun `names of the edition are not stored`() {
        val text = GameJson.write(sample())
        assertFalse("Bloom" in text)
        assertFalse("category" in text)
    }

    /** A file of version 0.1.0, exactly as it was written then. It must stay readable for ever; never change this text. */
    @Test fun `reads a file of the first version`() {
        val cards = Editions.of("classic-de")!!.cards.joinToString(",") { """{"key":"${it.key}"}""" }
        val text = """{"version":1,"id":"g5","created":1798000000000,"edition":"classic-de","cards":[$cards],
            "players":[{"id":1,"name":"Anna"},{"id":2,"name":"Ben"},{"id":3,"name":"Clara"}],"me":1,
            "my_cards":["weapon.rope"],"open_cards":[],"hand_sizes":[],
            "entries":[{"type":"suspicion","id":1,"asker":1,"cards":["person.bloom","weapon.pistol","room.hall"],"shower":3,"shown":"room.hall"},
            {"type":"accusation","id":2,"player":2,"cards":["person.bloom","weapon.pistol","room.hall"]}],
            "marks":[{"card":"room.hall","owner":3,"mark":"yes"},{"card":"room.hall","owner":0,"mark":"no"}],
            "shown_cards":[{"card":"weapon.rope","owner":2}],"combine":false,"finished":false}"""
        val game = GameJson.read(text)
        assertEquals("Clara", game.player(3).name)
        assertEquals("Halle", game.card("room.hall").name)
        assertEquals(listOf(2), game.passed(game.entries[0] as Suspicion))
        assertEquals(Marks.YES, game.marks[Cell("room.hall", 3)])
        assertEquals(setOf(Cell("weapon.rope", 2)), game.seen())
        assertEquals(Help.FILL, game.help)
        assertEquals(Help.COMBINE, GameJson.read(text.replace("\"combine\":false", "\"combine\":true")).help)
    }

    @Test fun `only a game with the new kind of entry needs the new app`() {
        fun version(game: Game) = Regex("\"version\": (\\d)").find(GameJson.write(game))!!.groupValues[1]
        val holding = OneOf(1, 3, THREE)
        val noted = sample().record(sample().put(holding), 1000)
        assertEquals("1", version(full))
        assertEquals("2", version(noted))
        assertEquals("2", version(noted.record(noted.copy(entries = emptyList()), 60_000)))
        assertEquals(noted, GameJson.read(GameJson.write(noted)))
        for (help in Help.entries) {
            val text = GameJson.write(sample().copy(help = help))
            assertEquals(help, GameJson.read(text).help)
            // What an older app does with it.
            assertEquals(help == Help.COMBINE, "\"combine\": true" in text)
        }
    }

    @Test fun `a newer format is refused`() {
        val text = GameJson.write(sample()).replace("\"version\": 1", "\"version\": 3")
        assertEquals(3, assertFailsWith<NewerVersionException> { GameJson.read(text) }.version)
    }

    @Test fun `damaged files are refused with a reason`() {
        val text = GameJson.write(full)
        fun refused(reason: String, change: (String) -> String) {
            val changed = change(text)
            assertTrue(changed != text, "nothing changed for: $reason")
            val message = assertFailsWith<JsonException>(reason) { GameJson.read(changed) }.message!!
            assertTrue(reason in message, "$message does not say: $reason")
        }
        refused("unterminated") { it.dropLast(1) }
        refused("unexpected end") { "" }
        refused("not an object") { "[]" }
        refused("unknown player 9") { it.replace("\"me\": 2", "\"me\": 9") }
        refused("me of game is not a number") { it.replace("\"me\": 2", "\"me\": \"2\"") }
        refused("me of game is not a whole number") { it.replace("\"me\": 2", "\"me\": 2.5") }
        refused("card person.bloom exists twice") { it.replace("person.gatow", "person.bloom") }
        refused("player 1 exists twice") { it.replace("\"id\": 2,\n   \"name\": \"B\"", "\"id\": 1,\n   \"name\": \"B\"") }
        refused("has no name") { it.replace("\"key\": \"person.gatow\"", "\"key\": \"person.nobody\", \"category\": \"person\"") }
        refused("the asker cannot show") { it.replace("\"shower\": 3", "\"shower\": 1") }
        refused("cannot have been shown") { it.replace("\"shown\": \"person.bloom\"", "\"shown\": \"room.study\"") }
        refused("unknown type of entry") { it.replace("\"accusation\"", "\"guess\"") }
        refused("does not name a person") { it.replaceFirst("\"weapon.rope\",\n    \"room.kitchen\"", "\"room.kitchen\",\n    \"weapon.rope\"") }
    }
}
