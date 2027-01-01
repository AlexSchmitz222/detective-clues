// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/**
 * Works out where the cards must be. Only what is certain counts: a field is filled in if every other possibility is
 * excluded, and stays open if that takes too long to find out. Nothing here is a guess.
 */
object Deduction {
    /** [cells]: true, the owner has the card; false, the owner does not. Fields that are missing are open. Empty with a [conflict]. */
    data class Result(val cells: Map<Cell, Boolean>, val conflict: Conflict?)

    /** The notes cannot all be true. It shows from this [entry] on, or because of this [mark]; without both the numbers of cards are wrong. */
    data class Conflict(val entry: Int?, val mark: Cell?)

    /** What a field follows from, together with my own cards; [has] as in [Result.cells]. Nothing of it can be left out. */
    data class Reason(val has: Boolean, val entries: List<Int>, val marks: List<Cell>, val handSizes: Boolean)

    /** How many steps one question may take, and all questions together. A step is a few microseconds. */
    internal const val STEPS = 20_000
    internal const val ALL_STEPS = 100_000

    fun solve(game: Game): Result {
        val facts = Facts.of(game)
        val problem = Problem(game, facts)
        val possible = problem.start()
        val first = Search(problem, STEPS)
        val deal = possible?.let(first::find)
        if (possible == null || deal == null && !first.gaveUp) return Result(emptyMap(), conflict(game, facts))
        if (deal != null) exclude(problem, possible, deal)
        return Result(problem.cells(possible), null)
    }

    /** Takes out of [possible] whatever occurs in no deal at all. Every [deal] that is found shows for many fields at once that they are open. */
    private fun exclude(problem: Problem, possible: IntArray, deal: IntArray) {
        val seen = deal.copyOf()
        var left = ALL_STEPS
        for (card in possible.indices) for (owner in 0 until problem.owners) {
            val bit = 1 shl owner
            if (possible[card] and bit == 0 || seen[card] and bit != 0 || left <= 0) continue
            val search = Search(problem, minOf(STEPS, left))
            val found = possible.copyOf().also { it[card] = bit }.takeIf(problem::spread)?.let(search::find)
            left -= search.used
            if (found != null) for (i in seen.indices) seen[i] = seen[i] or found[i]
            else if (!search.gaveUp) {
                possible[card] = possible[card] and bit.inv()
                problem.spread(possible)
            }
        }
    }

    private fun conflict(game: Game, all: Facts): Conflict {
        if (impossible(game, Facts(emptyList(), emptyMap(), all.sizes))) return Conflict(null, null)
        val entries = all.entries.indices.firstOrNull { impossible(game, Facts(all.entries.take(it + 1), emptyMap(), all.sizes)) }
        if (entries != null) return Conflict(all.entries[entries].id, null)
        val marks = all.marks.entries.toList()
        val mark = marks.indices.firstOrNull { count -> impossible(game, all.copy(marks = marks.take(count + 1).associate { it.toPair() })) }
        return Conflict(null, mark?.let { marks[it].key })
    }

    private fun impossible(game: Game, facts: Facts): Boolean {
        val problem = Problem(game, facts)
        val possible = problem.start() ?: return true
        val search = Search(problem, STEPS)
        return search.find(possible) == null && !search.gaveUp
    }

    /** Why [solve] filled in [cell]. Null if it did not. */
    fun why(game: Game, cell: Cell): Reason? {
        val value = solve(game).cells[cell] ?: return null
        var facts = Facts.of(game)
        fun leaveOut(fewer: Facts) { if (follows(game, fewer, cell, value)) facts = fewer }
        leaveOut(facts.copy(sizes = false))
        for (mark in facts.marks.keys) leaveOut(facts.copy(marks = facts.marks - mark))
        // The latest first: what was clear early on is explained by what was known then.
        for (entry in facts.entries.asReversed()) leaveOut(facts.copy(entries = facts.entries - entry))
        return Reason(value, facts.entries.map { it.id }, facts.marks.keys.toList(), facts.sizes)
    }

    private fun follows(game: Game, facts: Facts, cell: Cell, value: Boolean): Boolean {
        val problem = Problem(game, facts)
        val opposite = problem.start() ?: return true
        if (!problem.assume(opposite, cell, !value)) return true
        val search = Search(problem, STEPS)
        return search.find(opposite) == null && !search.gaveUp
    }
}

/** What counts as true besides my own cards. [marks] are only [Marks.YES] and [Marks.NO]; [sizes]: how many cards everybody has. */
private data class Facts(val entries: List<Entry>, val marks: Map<Cell, String>, val sizes: Boolean) {
    companion object {
        /** A mark under a field that is certain anyway is not on the screen, so it must not count. */
        fun of(game: Game): Facts {
            val certain = game.certain()
            return Facts(game.entries, game.marks.filter { (cell, mark) -> cell !in certain && (mark == Marks.YES || mark == Marks.NO) }, true)
        }
    }
}

/** At least one of [cards] is with [owner] (a bit). */
private class Shows(val owner: Int, val cards: IntArray)

/**
 * The cards that are not open on the table, each with a set of possible owners: bit 0 is the solution, bit n the n-th player.
 * All functions change the array they are given.
 */
private class Problem(private val game: Game, facts: Facts) {
    private val cards = game.cards.filter { it.key !in game.openCards }
    private val index = cards.withIndex().associate { (i, card) -> card.key to i }
    private val ids = listOf(SOLUTION) + game.players.map { it.id }
    private val categories = Category.entries.map { category -> cards.indices.filter { cards[it].category == category }.toIntArray() }
    private val shows = mutableListOf<Shows>()
    private val accusations = mutableListOf<IntArray>()
    private val least = IntArray(ids.size)
    private val most = IntArray(ids.size) { cards.size }
    private val first = IntArray(cards.size) { (1 shl ids.size) - 1 }
    private var sound = true

    val owners get() = ids.size

    init {
        val me = bit(game.me)
        for ((i, card) in cards.withIndex()) keep(i, if (card.key in game.myCards) me else me.inv())
        for ((cell, mark) in facts.marks) index[cell.card]?.let { keep(it, bit(cell.owner).let { bit -> if (mark == Marks.YES) bit else bit.inv() }) }
        for (entry in facts.entries) when (entry) {
            is Suspicion -> add(entry)
            is OneOf -> shows += Shows(bit(entry.player), entry.cards.mapNotNull(index::get).toIntArray())
            // With an open card among the three it was wrong in any case.
            is Accusation -> entry.cards.mapNotNull(index::get).takeIf { it.size == entry.cards.size }?.let { accusations += it.toIntArray() }
        }
        if (facts.sizes) for ((owner, id) in ids.withIndex()) if (id != SOLUTION) {
            val size = game.handSize(id) ?: continue
            least[owner] = size.first
            most[owner] = size.last
        }
    }

    private fun bit(id: Int) = 1 shl ids.indexOf(id)

    private fun keep(card: Int, owners: Int) { first[card] = first[card] and owners }

    private fun add(suspicion: Suspicion) {
        val named = suspicion.cards.mapNotNull(index::get)
        for (player in game.passed(suspicion)) for (card in named) keep(card, bit(player).inv())
        val shower = suspicion.shower ?: return
        val shown = suspicion.shown
        if (shown == null) shows += Shows(bit(shower), named.toIntArray())
        else index[shown]?.let { keep(it, bit(shower)) } ?: run { sound = false }
    }

    /** Null if the facts contradict each other already without trying anything. */
    fun start(): IntArray? = first.copyOf().takeIf { sound && spread(it) }

    fun assume(possible: IntArray, cell: Cell, has: Boolean): Boolean {
        val card = index[cell.card] ?: return !has
        val bit = bit(cell.owner)
        possible[card] = possible[card] and if (has) bit else bit.inv()
        return spread(possible)
    }

    fun cells(possible: IntArray): Map<Cell, Boolean> = buildMap {
        for ((i, card) in cards.withIndex()) for ((owner, id) in ids.withIndex()) {
            val bit = 1 shl owner
            if (possible[i] == bit) put(Cell(card.key, id), true) else if (possible[i] and bit == 0) put(Cell(card.key, id), false)
        }
        for (card in game.openCards) for (id in ids) put(Cell(card, id), false)
    }

    /** Applies the rules until nothing changes any more. False: there is no such deal. */
    fun spread(possible: IntArray): Boolean {
        do {
            val before = possible.copyOf()
            if (!oneSolutionEach(possible) || !hands(possible) || !shown(possible) || !accused(possible) || possible.any { it == 0 }) return false
        } while (!before.contentEquals(possible))
        return true
    }

    /** Exactly one person, one weapon and one room are the solution. */
    private fun oneSolutionEach(possible: IntArray): Boolean = categories.all { exactly(possible, it, 1, 1, 1) }

    private fun hands(possible: IntArray): Boolean {
        for (owner in 1 until ids.size) if (!exactly(possible, null, 1 shl owner, least[owner], most[owner])) return false
        return true
    }

    /** Of the [among] (null: all cards) [least] to [most] are with the owner [bit]. */
    private fun exactly(possible: IntArray, among: IntArray?, bit: Int, least: Int, most: Int): Boolean {
        val count = among?.size ?: possible.size
        var sure = 0
        var maybe = 0
        for (n in 0 until count) {
            val owners = possible[if (among == null) n else among[n]]
            if (owners == bit) sure++ else if (owners and bit != 0) maybe++
        }
        if (sure > most || sure + maybe < least) return false
        if (maybe == 0) return true
        val full = sure == most
        if (!full && sure + maybe > least) return true
        for (n in 0 until count) {
            val card = if (among == null) n else among[n]
            val owners = possible[card]
            if (owners != bit && owners and bit != 0) possible[card] = if (full) owners and bit.inv() else bit
        }
        return true
    }

    private fun shown(possible: IntArray): Boolean {
        for (show in shows) {
            var candidate = -1
            var count = 0
            for (card in show.cards) if (possible[card] and show.owner != 0) { candidate = card; count++ }
            if (count == 0) return false
            if (count == 1) possible[candidate] = show.owner
        }
        return true
    }

    private fun accused(possible: IntArray): Boolean {
        for (cards in accusations) {
            val open = cards.filter { possible[it] != 1 }
            if (open.isEmpty()) return false
            if (open.size == 1) possible[open[0]] = possible[open[0]] and 1.inv()
        }
        return true
    }
}

/** Looks for one deal that fits, in at most [steps] steps. */
private class Search(private val problem: Problem, private val steps: Int) {
    var used = 0
        private set

    /** It stopped before it knew the answer. */
    val gaveUp get() = used > steps

    /** An owner for each card, or null: there is none, or the search [gaveUp]. [possible] has been through [Problem.spread]. */
    fun find(possible: IntArray): IntArray? {
        if (++used > steps) return null
        var card = -1
        for (i in possible.indices) if (possible[i].countOneBits() > 1 && (card < 0 || possible[i].countOneBits() < possible[card].countOneBits())) card = i
        if (card < 0) return possible
        var owners = possible[card]
        while (owners != 0) {
            // Players before the solution: they have more room, so a deal is found sooner.
            val bit = owners.takeHighestOneBit()
            owners = owners and bit.inv()
            val next = possible.copyOf().also { it[card] = bit }
            if (problem.spread(next)) find(next)?.let { return it }
            if (gaveUp) return null
        }
        return null
    }
}
