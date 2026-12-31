// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

/** A page and its address behind the #, so that the back button of the browser works and a reload stays where it was. */
sealed class Route(val address: String, val parent: Route?) {
    data object Games : Route("#/", null)
    data object New : Route("#/new", Games)
    data object Settings : Route("#/settings", Games)
    data class Play(val id: String) : Route("#/game/$id", Games)
    data class Setup(val id: String) : Route("#/game/$id/setup", Play(id))

    companion object {
        /** An address that leads nowhere is the first page. */
        fun of(address: String): Route {
            val parts = address.removePrefix("#/").split('/').filter { it.isNotEmpty() }
            return when {
                parts == listOf("new") -> New
                parts == listOf("settings") -> Settings
                parts.size == 2 && parts[0] == "game" -> Play(parts[1])
                parts.size == 3 && parts[0] == "game" && parts[2] == "setup" -> Setup(parts[1])
                else -> Games
            }
        }
    }
}
