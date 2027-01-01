// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/** What a page of the guide is about: one handgrip each. */
enum class Topic { BEGIN, CARDS, CROSS, TICK, ROW, FIX, SUSPICION, ONE_OF, SOLUTION, HIDE }

/** What the finger of the guide taps. */
sealed interface Aim {
    data object NewGame : Aim
    data class Choice(val card: String) : Aim
    data class Field(val cell: Cell) : Aim
    data class Name(val player: Int) : Aim
    data object AddSuspicion : Aim
    data object Eye : Aim
}

/** The part of the app that the guide shows. */
enum class Scene { GAMES, NAMES, CARDS, TABLE }

/** What can be seen at one moment of the guide. [covered]: the notes, as with the eye. */
data class Picture(val scene: Scene, val game: Game, val covered: Boolean = false)

/** The finger taps at something, and [then] the app looks like this. */
class Tap(val at: Aim, val then: Picture)

/**
 * One page of the guide: the [taps] lead from the [start] to the end. [marked]: the fields that are spoken of before any tap. [still]: after
 * so many taps the picture tells the most, for those who do not want anything to move.
 */
class Lesson(val topic: Topic, val start: Picture, val taps: List<Tap>, private val marked: Set<Cell> = emptySet(), val still: Int = taps.size) {
    /** What can be seen after so many taps. */
    fun picture(done: Int): Picture = if (done == 0) start else taps[done - 1].then

    /** The fields that have changed [since] so many taps, by default with the last one. */
    fun changed(done: Int, since: Int = done - 1): Set<Cell> {
        if (done == 0) return marked
        val before = NoteSheet(picture(since).game, emptyMap())
        val after = NoteSheet(picture(done).game, emptyMap())
        return after.cells.filter { after[it] != before[it] }.toSet()
    }
}

/** How far down on a control the finger taps, as a share of its height: low enough not to cover the sign that it sets. */
const val GUIDE_TAP_AT = 0.75

/** When what happens in the guide, in milliseconds: slow enough to follow it for the first time. */
object GuideTimes {
    /** The text is read before the finger moves. */
    const val READ = 1800
    const val MOVE = 800
    const val PRESS = 200
    /** To see what a tap has done. */
    const val LOOK = 1100
    /** Before it is shown once more. */
    const val REST = 2400
    /** So often it is shown by itself; then it stays still. */
    const val ROUNDS = 2
}

/**
 * "How to use the app": a small game in which a finger shows the handgrips. It is played by the rules of the app itself, so it cannot
 * show anything that the app does not do.
 */
object Guide {
    const val ME = 1
    const val ANNA = 2
    const val BEN = 3
    private const val CARDS_OF_A_KIND = 3

    /** [language]: of the app, for the names of the cards. [me]: what my column is called. [help] and [suspicions]: as the user plays. */
    fun lessons(language: String, me: String, help: Help, suspicions: Boolean): List<Lesson> {
        val edition = Editions.builtIn.first { it.key == if (language == "de") "classic-de" else "classic-en" }
        val cards = edition.cards.groupBy { it.category }.flatMap { (_, all) -> all.take(CARDS_OF_A_KIND) }
        val (myPerson, bens, culprit) = cards.filter { it.category == Category.PERSON }.map { it.key }
        val (weapon, _, myWeapon) = cards.filter { it.category == Category.WEAPON }.map { it.key }
        val room = cards.first { it.category == Category.ROOM }.key
        val fills = help != Help.PAPER
        // What goes beyond filling in would do by itself what is shown here by hand.
        val game = Game(
            "guide", 0, edition.key, cards, listOf(Player(ME, me), Player(ANNA, "Anna"), Player(BEN, "Ben")), ME, emptySet(),
            help = if (fills) Help.FILL else Help.PAPER,
        )
        val lessons = mutableListOf<Lesson>()
        var now = Picture(Scene.GAMES, game)

        fun lesson(topic: Topic, vararg taps: Pair<Aim, (Picture) -> Picture>, marked: Set<Cell> = emptySet(), still: Int = taps.size) {
            val start = now
            lessons += Lesson(topic, start, taps.map { (at, change) -> now = change(now); Tap(at, now) }, marked, still)
        }
        fun playing(aim: Aim, change: (Game) -> Game): Pair<Aim, (Picture) -> Picture> = aim to { it.copy(game = change(it.game)) }
        fun field(card: String, owner: Int) = Cell(card, owner).let { cell -> playing(Aim.Field(cell)) { it.mark(cell, Marks.next(it.marks[cell])) } }
        fun choice(card: String) = playing(Aim.Choice(card)) { it.copy(myCards = it.myCards + card) }

        // The button is gone after the tap, so without motion the page before it is shown.
        lesson(Topic.BEGIN, Aim.NewGame to { it.copy(scene = Scene.NAMES) }, still = 0)
        now = now.copy(scene = Scene.CARDS)
        lesson(Topic.CARDS, choice(myPerson), choice(myWeapon))
        now = now.copy(scene = Scene.TABLE)
        lesson(Topic.CROSS, field(culprit, ANNA))
        lesson(Topic.TICK, field(bens, BEN), field(bens, BEN))
        val others = listOf(SOLUTION, ANNA)
        if (fills) lesson(Topic.ROW, marked = others.map { Cell(bens, it) }.toSet()) else lesson(Topic.ROW, *others.map { field(bens, it) }.toTypedArray())
        lesson(Topic.FIX, *Array(Marks.builtIn.size + 1) { field(culprit, BEN) })
        // On paper an entry fills in nothing, so there is nothing to show.
        if (suspicions && fills) lesson(
            Topic.SUSPICION, playing(Aim.AddSuspicion) { it.put(Suspicion(it.nextEntryId(), ME, listOf(culprit, weapon, room), BEN, room)) },
        ) else lesson(Topic.ONE_OF, playing(Aim.Name(ANNA)) { it.without(ANNA, listOf(culprit, weapon, room)) })
        lesson(Topic.SOLUTION, field(culprit, SOLUTION), field(culprit, SOLUTION))
        lesson(Topic.HIDE, Aim.Eye to { it.copy(covered = true) }, Aim.Eye to { it.copy(covered = false) }, still = 1)
        return lessons
    }
}
