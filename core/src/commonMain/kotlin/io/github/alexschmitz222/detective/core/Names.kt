// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

enum class NameProblem { EMPTY, TWICE }

/** Famous colleagues, by the words of a name that give them away. */
enum class Sleuth(vararg val words: String) {
    HOLMES("sherlock", "holmes"), POIROT("poirot"), MARPLE("marple"), HAT("columbo", "maigret", "marlowe")
}

/** The names of the players, as they are typed. */
object Names {
    const val MAX_LENGTH = 30

    /** So a round begins that nobody has entered yet. */
    fun nobody(): List<Player> = List(3) { Player(it + 1, "") }

    /** What is wrong with each of the [names], in their order; null: nothing. Of two equal names the later one is wrong. */
    fun problems(names: List<String>): List<NameProblem?> {
        val seen = HashSet<String>()
        return names.map { name ->
            val plain = name.trim().lowercase()
            if (plain.isEmpty()) NameProblem.EMPTY else if (!seen.add(plain)) NameProblem.TWICE else null
        }
    }

    fun sleuth(name: String): Sleuth? {
        val words = name.lowercase().split(' ', '-', '.')
        return Sleuth.entries.firstOrNull { sleuth -> sleuth.words.any { it in words } }
    }

    /** Of [games], the latest first, the latest of each round: the same people in the same seats with the same one as me. */
    fun rounds(games: List<Game>): List<Game> = games.distinctBy { game -> game.players.map { it.name } to game.players.indexOfFirst { it.id == game.me } }
}
