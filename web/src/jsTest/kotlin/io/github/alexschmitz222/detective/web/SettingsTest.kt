// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.Help
import io.github.alexschmitz222.detective.core.LayDown
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsTest {
    private val texts = linkedMapOf<String, String>()
    private var full = false
    private val store = Store(object : Shelf {
        override val names get() = texts.keys.toList()
        override fun get(name: String) = texts[name]
        override fun put(name: String, text: String) = !full.also { if (!it) texts[name] = text }
        override fun remove(name: String) { texts.remove(name) }
    })

    /** They are stored on the devices of the users. */
    @Test
    fun theNamesAndValuesNeverChange() {
        Settings(store).run {
            hide(true, byLaying = true)
            autoHide = true; autoShow = true; hideAngle = 20; showAngle = 50; suspicions = false; numbers = false; questions = true; help = Help.HINTS; theme = Theme.DARK; language = Language.GERMAN
            haptics = false; confetti = false; sound = false; seenVersion = "0.6.0"; lastGame = "g1"; installDismissed = true; guideDue = true
        }
        val values = mapOf(
            "hidden" to "true", "hidden_by_laying" to "true", "auto_hide" to "true", "auto_show" to "true", "hide_angle" to "20", "show_angle" to "50",
            "suspicions" to "false", "numbers" to "false", "questions" to "true", "help" to "hints", "theme" to "dark", "language" to "de", "haptics" to "false", "confetti" to "false", "sound" to "false", "seen_version" to "0.6.0", "last_game" to "g1", "install_dismissed" to "true", "guide_due" to "true",
        )
        assertEquals(values.mapKeys { "clue-detective.setting.${it.key}" }, texts)
    }

    @Test
    fun whatIsStoredComesBack() {
        Settings(store).run { theme = Theme.LIGHT; language = Language.ENGLISH; hideAngle = 40; sound = false }
        val again = Settings(store)
        assertEquals(listOf<Any?>(Theme.LIGHT, Language.ENGLISH, 40, false), listOf(again.theme, again.language, again.hideAngle, again.sound))
    }

    @Test
    fun aBrowserThatStoresNothingStillFollowsTheChoice() {
        full = true
        val settings = Settings(store)
        settings.hide(true)
        assertTrue(settings.hidden)
    }

    @Test
    fun nonsenseIsNotTaken() {
        texts += mapOf("clue-detective.setting.hide_angle" to "steep", "clue-detective.setting.show_angle" to "900", "clue-detective.setting.theme" to "pink")
        val settings = Settings(store)
        assertEquals(LayDown.ANGLE, settings.hideAngle)
        assertEquals(LayDown.SHOW_ANGLES.last, settings.showAngle)
        assertEquals(Theme.SYSTEM, settings.theme)
    }

    @Test
    fun aResetForgetsTheChoicesButNotWhatIsCovered() {
        val settings = Settings(store)
        settings.run { hide(true); theme = Theme.DARK; autoHide = true; numbers = false; help = Help.COMBINE; sound = false; seenVersion = "0.6.0" }
        settings.reset()
        for (one in listOf(settings, Settings(store))) {
            assertTrue(one.hidden && one.sound && one.numbers)
            assertFalse(one.autoHide)
            assertEquals(Theme.SYSTEM, one.theme)
            assertNull(one.help)
            assertEquals("0.6.0", one.seenVersion)
        }
    }

    @Test
    fun theStoreIsClearedWithoutTouchingOthers() {
        texts["other"] = "theirs"
        Settings(store).theme = Theme.DARK
        store.clear()
        assertEquals(mapOf("other" to "theirs"), texts.toMap())
    }

    @Test
    fun theIntroductionIsForNewUsersAndTheNewsForOldOnes() {
        assertEquals(Step.entries - Step.NEWS - Step.INSTALL, assertNotNull(Tour.toBegin(null, empty = true, way = null)).steps)
        assertEquals(Step.entries - Step.NEWS - Step.INSTALL - Step.BACKUP, assertNotNull(Tour.toBegin(null, empty = false, way = null)).steps)
        assertEquals(listOf(Step.NEWS, Step.PLAY, Step.ONE_OF), assertNotNull(Tour.toBegin("0.9.0", empty = false, way = null)).steps)
        assertNull(Tour.toBegin(VERSION, empty = false, way = null))
    }

    /** An app that begins empty is better installed before anything is done here. */
    @Test
    fun theIntroductionSpeaksOfTheHomeScreenOnlyWhereItMattersBeforeTheFirstGame() {
        for (way in InstallWay.entries) assertEquals(way.apart, Step.INSTALL in Tour.again(empty = true, way).steps, way.name)
    }

    /** Once, and not again with each later update. */
    @Test
    fun aNewSettingIsShownToThoseWhoHadAnOlderVersion() {
        assertEquals(listOf(Step.PLAY, Step.ONE_OF), Step.newSince("0.9.0"))
        assertEquals(listOf(Step.ONE_OF), Step.newSince("0.10.0"))
        assertEquals(listOf(Step.ONE_OF), Step.newSince("0.11.0"))
        assertEquals(emptyList(), Step.newSince("0.12.0"))
    }

    @Test
    fun anEmojiIsOneSign() {
        assertEquals("🔥", firstSigns("🔥🔥", 1))
        assertEquals("👨‍👩‍👧", firstSigns(" 👨‍👩‍👧x", 1))
        assertEquals("ab", firstSigns("abc", 2))
        assertEquals("", firstSigns("  ", 2))
    }
}
