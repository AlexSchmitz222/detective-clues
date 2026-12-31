// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/** A game of [count] players named A, B, C and so on, with the classic cards. */
internal fun sample(count: Int = 4, me: Int = 1, mine: Set<String> = setOf("weapon.rope", "room.kitchen"), open: Set<String> = emptySet()) = Game(
    id = "g1", created = 1_798_000_000_000, edition = "classic-de", cards = Editions.of("classic-de")!!.cards,
    players = List(count) { Player(it + 1, "${'A' + it}") }, me = me, myCards = mine, openCards = open,
)

internal val THREE = listOf("person.bloom", "weapon.rope", "room.kitchen")
