// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/** [id] is stored, never change it. The order is the one of the note sheet. */
enum class Category(val id: String) {
    PERSON("person"), WEAPON("weapon"), ROOM("room");

    companion object {
        fun of(id: String): Category? = entries.firstOrNull { it.id == id }
    }
}

/** [key] is stored and unique within a game. [name] is what is printed on the card, so it does not follow the language of the app. */
data class Card(val key: String, val category: Category, val name: String, val symbol: String? = null)

/** The colour of a person and of the piece on the board. */
enum class Tint { RED, YELLOW, WHITE, GREEN, BLUE, PURPLE, PINK }

/** The cards of one version of the board game. [key] is stored. The app has a text for a built-in one; one of the user's own has a [name]. */
data class Edition(val key: String, val cards: List<Card>, val name: String? = null)
