// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.random.Random

/** A game of which the whole deal is known: [owner] of each card, [SOLUTION] included. */
internal class Simulated(val game: Game, val owner: Map<String, Int>) {
    fun holds(cell: Cell, has: Boolean) = (owner[cell.card] == cell.owner) == has
}

internal object Simulation {
    /** Two persons, two weapons and three rooms: few enough to try out every deal. */
    val small: List<Card> = Editions.builtIn.first().cards.let { cards ->
        listOf(Category.PERSON to 2, Category.WEAPON to 2, Category.ROOM to 3).flatMap { (category, count) -> cards.filter { it.category == category }.take(count) }
    }

    /** Deals at random and lets the players voice [suspicions], all answered truthfully. */
    fun play(random: Random, cards: List<Card>, count: Int, suspicions: Int, sizes: Boolean, accusations: Boolean = true): Simulated {
        val players = List(count) { Player(it + 1, "${'A' + it}") }
        val hidden = Category.entries.map { category -> cards.filter { it.category == category }.random(random).key }
        val rest = cards.map { it.key }.filter { it !in hidden }.shuffled(random)
        val start = random.nextInt(count)
        val owner = hidden.associateWith { SOLUTION } + rest.withIndex().associate { (i, card) -> card to (start + i) % count + 1 }
        val me = random.nextInt(count) + 1
        var game = Game(
            "g1", 1, "classic-de", cards, players, me, owner.filterValues { it == me }.keys,
            handSizes = if (sizes) players.associate { player -> player.id to owner.count { it.value == player.id } } else emptyMap(),
        )
        repeat(suspicions) { turn ->
            val named = Category.entries.map { category -> cards.filter { it.category == category }.random(random).key }
            val asker = turn % count + 1
            val holder = named.map { owner[it] }.firstOrNull { it != SOLUTION && it != me }
            game = if (accusations && random.nextInt(8) == 0 && named != hidden) game.put(Accusation(game.nextEntryId(), asker, named))
            else if (random.nextInt(4) == 0 && holder != null) game.put(OneOf(game.nextEntryId(), holder, named))
            else {
                val shower = game.answering(asker).firstOrNull { player -> named.any { owner[it] == player } }
                val shown = if (shower != null && me in listOf(asker, shower)) named.filter { owner[it] == shower }.random(random) else null
                game.put(Suspicion(game.nextEntryId(), asker, named, shower, shown))
            }
        }
        return Simulated(game, owner)
    }

    /** Every deal that fits to what is noted, found by trying all of them: slow and simple, to check the clever way. */
    fun deals(game: Game): List<Map<String, Int>> {
        val owners = listOf(SOLUTION) + game.players.map { it.id }
        val keys = game.cards.map { it.key }
        val category = game.cards.associate { it.key to it.category }
        val certain = game.certain()
        val found = mutableListOf<Map<String, Int>>()
        val deal = HashMap<String, Int>()
        fun fits(): Boolean {
            if (Category.entries.any { c -> keys.count { category[it] == c && deal[it] == SOLUTION } != 1 }) return false
            if (keys.any { (deal[it] == game.me) != (it in game.myCards) }) return false
            if (game.players.any { player -> game.handSize(player.id)?.let { size -> keys.count { deal[it] == player.id } !in size } == true }) return false
            if (game.marks.any { (cell, mark) -> cell !in certain && mark != Marks.MAYBE && (deal[cell.card] == cell.owner) != (mark == Marks.YES) }) return false
            return game.entries.all { entry ->
                when (entry) {
                    is Accusation -> entry.cards.any { deal[it] != SOLUTION }
                    is OneOf -> entry.cards.any { deal[it] == entry.player }
                    is Suspicion -> game.passed(entry).none { player -> entry.cards.any { deal[it] == player } } &&
                        (entry.shower == null || entry.cards.any { deal[it] == entry.shower }) && (entry.shown == null || deal[entry.shown] == entry.shower)
                }
            }
        }
        fun next(i: Int) {
            if (i == keys.size) { if (fits()) found += HashMap(deal); return }
            for (owner in owners) { deal[keys[i]] = owner; next(i + 1) }
        }
        next(0)
        return found
    }

    /** What all [deals] have in common. */
    fun common(game: Game, deals: List<Map<String, Int>>): Map<Cell, Boolean> = buildMap {
        for (card in game.cards) for (owner in listOf(SOLUTION) + game.players.map { it.id }) {
            val having = deals.count { it[card.key] == owner }
            if (having == deals.size) put(Cell(card.key, owner), true) else if (having == 0) put(Cell(card.key, owner), false)
        }
    }
}
