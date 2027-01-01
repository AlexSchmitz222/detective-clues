// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

/** A page and its address behind the #, so that the back button of the browser works and a reload stays where it was. */
sealed class Route(val address: String, val parent: Route?) {
    data object Games : Route("#/", null)
    data object New : Route("#/new", Games)
    data object Wins : Route("#/wins", Games)
    data object Settings : Route("#/settings", Games)
    data object Look : Route("#/settings/look", Settings)
    data object AtTheTable : Route("#/settings/table", Settings)
    data object Angle : Route("#/settings/angle", AtTheTable)
    data object Marks : Route("#/settings/marks", AtTheTable)
    data object Editions : Route("#/settings/editions", AtTheTable)
    data object Effects : Route("#/settings/effects", Settings)
    data object About : Route("#/settings/about", Settings)
    data object Backup : Route("#/settings/backup", About)
    data object Licences : Route("#/settings/licences", About)
    data object News : Route("#/settings/news", About)
    data object Introduction : Route("#/settings/introduction", Settings)
    data object Guide : Route("#/settings/guide", Settings)

    /** Changes the edition with this [key], or a copy of it if it is not the user's own. */
    data class Edit(val key: String) : Route("#/settings/edition/$key", Editions)
    data class Play(val id: String) : Route("#/game/$id", Games)
    data class Setup(val id: String) : Route("#/game/$id/setup", Play(id))

    /** The game once more, from a [step] on, or from the beginning and by itself. */
    data class Replay(val id: String, val step: Int? = null) : Route("#/game/$id/replay" + if (step == null) "" else "/$step", Play(id))

    companion object {
        private val fixed by lazy {
            listOf(Games, New, Wins, Settings, Look, AtTheTable, Angle, Marks, Editions, Effects, About, Backup, Licences, News, Introduction, Guide).associateBy { it.address }
        }

        /** An address that leads nowhere is the first page. */
        fun of(address: String): Route {
            fixed[address]?.let { return it }
            val parts = address.removePrefix("#/").split('/').filter { it.isNotEmpty() }
            val game = parts.getOrNull(1)?.takeIf { parts[0] == "game" }
            return when {
                parts.size == 3 && parts[0] == "settings" && parts[1] == "edition" -> Edit(parts[2])
                game == null -> Games
                parts.size == 2 -> Play(game)
                parts.size == 3 && parts[2] == "setup" -> Setup(game)
                parts.size == 3 && parts[2] == "replay" -> Replay(game)
                parts.size == 4 && parts[2] == "replay" -> Replay(game, parts[3].toIntOrNull())
                else -> Games
            }
        }
    }
}
