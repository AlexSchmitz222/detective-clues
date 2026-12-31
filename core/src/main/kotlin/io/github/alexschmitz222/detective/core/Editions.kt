// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/** The editions the app brings along. Keys are stored in games, never change or remove one. */
object Editions {
    private fun cards(category: Category, vararg names: Pair<String, String>) =
        names.map { (key, name) -> Card("${category.id}.$key", category, name) }

    private val weapons = cards(
        Category.WEAPON,
        "pistol" to "Pistole", "dagger" to "Dolch", "rope" to "Seil",
        "candlestick" to "Leuchter", "wrench" to "Rohrzange", "pipe" to "Heizungsrohr",
    )

    private val rooms = cards(
        Category.ROOM,
        "kitchen" to "Küche", "ballroom" to "Musikzimmer", "conservatory" to "Wintergarten",
        "dining" to "Speisezimmer", "billiard" to "Billardzimmer", "library" to "Bibliothek",
        "lounge" to "Salon", "hall" to "Halle", "study" to "Arbeitszimmer",
    )

    private fun german(key: String, vararg persons: Pair<String, String>) =
        Edition(key, cards(Category.PERSON, *persons) + weapons + rooms)

    val builtIn: List<Edition> = listOf(
        german(
            "classic-de",
            "gloria" to "Fräulein Gloria", "gatow" to "Oberst von Gatow", "weiss" to "Frau Weiß",
            "gruen" to "Reverend Grün", "porz" to "Baronin von Porz", "bloom" to "Professor Bloom",
        ),
        german(
            "2015-de",
            "gloria" to "Fräulein Gloria", "gatow" to "Oberst von Gatow", "orchidee" to "Dr. Orchidee",
            "gruen" to "Reverend Grün", "porz" to "Baronin von Porz", "bloom" to "Professor Bloom",
        ),
        german(
            "2023-de",
            "gloria" to "Lady Gloria", "gatow" to "Oberst von Gatow", "weiss" to "Köchin Weiß",
            "gruen" to "Bürgermeister Grün", "porz" to "Anwältin Porz", "bloom" to "Professor Bloom",
        ),
    )

    fun of(key: String): Edition? = builtIn.firstOrNull { it.key == key }

    private val tints = mapOf(
        "person.gloria" to Tint.RED, "person.gatow" to Tint.YELLOW, "person.weiss" to Tint.WHITE, "person.orchidee" to Tint.PINK,
        "person.gruen" to Tint.GREEN, "person.porz" to Tint.BLUE, "person.bloom" to Tint.PURPLE,
    )

    /** The same in all editions, so it follows from the key and is not stored. Null for weapons and rooms. */
    fun tint(card: Card): Tint? = tints[card.key]
}
