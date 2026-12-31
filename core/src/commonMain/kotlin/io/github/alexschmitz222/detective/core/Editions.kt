// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/** What can be wrong with an edition of the user's own. */
enum class EditionProblem { NO_NAME, CARD_WITHOUT_NAME, CARD_TWICE, TOO_FEW_CARDS }

/** The editions the app brings along. Keys are stored in games, never change or remove one. */
object Editions {
    /** Of each kind one card is the solution; with a single one there would be nothing to find out. */
    const val MIN_CARDS = 2

    /** The same thing has the same key and symbol in every edition; only the name differs. */
    private val symbols = mapOf(
        "weapon.pistol" to "pistol", "weapon.dagger" to "knife-military", "weapon.rope" to "lasso", "weapon.candlestick" to "candelabra",
        "weapon.wrench" to "pipe-wrench", "weapon.pipe" to "pipe", "weapon.knife" to "knife", "weapon.club" to "baseball-bat",
        "weapon.axe" to "axe", "weapon.dumbbell" to "dumbbell", "weapon.trophy" to "trophy-outline", "weapon.poison" to "bottle-tonic-skull-outline",
        "room.kitchen" to "stove", "room.ballroom" to "piano", "room.conservatory" to "greenhouse", "room.dining" to "silverware-fork-knife",
        "room.billiard" to "billiards", "room.library" to "bookshelf", "room.lounge" to "sofa", "room.hall" to "door-open", "room.study" to "desk",
        "room.terrace" to "grill", "room.spa" to "hot-tub", "room.cinema" to "theater", "room.living" to "sofa",
        "room.guesthouse" to "bed-outline", "room.observatory" to "telescope",
    )

    private fun cards(category: Category, vararg names: Pair<String, String>) = names.map { (short, name) ->
        val key = "${category.id}.$short"
        Card(key, category, name, symbols[key]?.let { Symbols.MDI + it })
    }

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
        // Names as listed in the German Wikipedia, article "Cluedo".
        Edition(
            "2008-de",
            cards(
                Category.PERSON,
                "gloria" to "Gloria Roth", "gatow" to "Dennis Gatow", "weiss" to "Diana Weiss",
                "gruen" to "Tom Grün", "porz" to "Klara Porz", "bloom" to "Felix Bloom",
            ) + cards(
                Category.WEAPON,
                "pistol" to "Pistole", "candlestick" to "Kerzenleuchter", "rope" to "Seil", "knife" to "Messer", "club" to "Keule",
                "axe" to "Axt", "dumbbell" to "Hantel", "trophy" to "Trophäe", "poison" to "Gift",
            ) + cards(
                Category.ROOM,
                "kitchen" to "Küche", "terrace" to "Terrasse", "spa" to "Wellnessraum", "dining" to "Speisezimmer", "cinema" to "Heimkino",
                "living" to "Wohnzimmer", "guesthouse" to "Gästehaus", "hall" to "Halle", "observatory" to "Observatorium",
            ),
        ),
        Edition(
            "classic-en",
            cards(
                Category.PERSON,
                "gloria" to "Miss Scarlett", "gatow" to "Colonel Mustard", "weiss" to "Mrs White",
                "gruen" to "Reverend Green", "porz" to "Mrs Peacock", "bloom" to "Professor Plum",
            ) + cards(
                Category.WEAPON,
                "pistol" to "Revolver", "dagger" to "Dagger", "rope" to "Rope",
                "candlestick" to "Candlestick", "wrench" to "Spanner", "pipe" to "Lead Piping",
            ) + cards(
                Category.ROOM,
                "kitchen" to "Kitchen", "ballroom" to "Ballroom", "conservatory" to "Conservatory",
                "dining" to "Dining Room", "billiard" to "Billiard Room", "library" to "Library",
                "lounge" to "Lounge", "hall" to "Hall", "study" to "Study",
            ),
        ),
    )

    fun of(key: String): Edition? = builtIn.firstOrNull { it.key == key }

    private val tints = mapOf(
        "person.gloria" to Tint.RED, "person.gatow" to Tint.YELLOW, "person.weiss" to Tint.WHITE, "person.orchidee" to Tint.PINK,
        "person.gruen" to Tint.GREEN, "person.porz" to Tint.BLUE, "person.bloom" to Tint.PURPLE,
    )

    /** The same in all editions, so it follows from the key and is not stored. Null for weapons and rooms. */
    fun tint(card: Card): Tint? = tints[card.key]

    /** An empty card for an [edition] of the user's own; its key is not used there yet. */
    fun newCard(edition: Edition, category: Category): Card {
        val start = "${category.id}.own"
        val last = edition.cards.mapNotNull { it.key.removePrefix(start).toIntOrNull() }.maxOrNull() ?: 0
        return Card(start + (last + 1), category, "")
    }

    fun problems(edition: Edition): Set<EditionProblem> = buildSet {
        val names = edition.cards.map { it.name.trim().lowercase() }
        if (edition.name.isNullOrBlank()) add(EditionProblem.NO_NAME)
        if (names.any { it.isEmpty() }) add(EditionProblem.CARD_WITHOUT_NAME)
        if (names.filter { it.isNotEmpty() }.let { it.size != it.toSet().size }) add(EditionProblem.CARD_TWICE)
        if (Category.entries.any { category -> edition.cards.count { it.category == category } < MIN_CARDS }) add(EditionProblem.TOO_FEW_CARDS)
    }
}
