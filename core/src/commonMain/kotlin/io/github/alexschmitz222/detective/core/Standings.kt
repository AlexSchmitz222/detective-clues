// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/** How often somebody has won. [place]: who has won equally often shares it. */
data class Standing(val place: Int, val name: String, val won: Int, val played: Int)

object Standings {
    /** Everybody who took part in one of the [games] in which it was noted who has won, the best first. The name says who it is. */
    fun of(games: List<Game>): List<Standing> {
        val decided = games.filter { it.finished && it.winner != null }
        fun key(name: String) = name.trim().lowercase()
        // The latest game first, as the list has them: its spelling counts.
        val names = LinkedHashMap<String, String>()
        for (game in decided.sortedByDescending { it.created }) for (player in game.players) names.getOrPut(key(player.name)) { player.name.trim() }
        val all = names.map { (key, name) ->
            val played = decided.filter { game -> game.players.any { key(it.name) == key } }
            Standing(0, name, played.count { game -> key(game.player(game.winner!!).name) == key }, played.size)
        }
        return all.sortedWith(compareByDescending<Standing> { it.won }.thenBy { it.played }.thenBy { key(it.name) })
            .map { one -> one.copy(place = 1 + all.count { it.won > one.won }) }
    }
}
