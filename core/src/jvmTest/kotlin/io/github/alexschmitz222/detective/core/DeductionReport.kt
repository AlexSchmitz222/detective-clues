// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.random.Random
import kotlin.time.measureTime

/** How long the longest games take: `./gradlew -q :core:deductionReport`. */
fun main() {
    val random = Random(4)
    val games = List(60) { Simulation.play(random, Editions.builtIn.first().cards, 6, 40, sizes = it % 2 == 0).game }
    // The first ones only warm up the virtual machine.
    for (game in games.take(10)) Deduction.solve(game)
    val times = mutableListOf<Double>()
    val reasons = mutableListOf<Double>()
    for (full in games.drop(10)) for (count in listOf(5, 10, 20, 40)) {
        val game = full.copy(entries = full.entries.take(count))
        times += measureTime { Deduction.solve(game) }.inWholeMicroseconds / 1000.0
        val cell = Deduction.solve(game).cells.keys.firstOrNull { it !in game.certain() } ?: continue
        reasons += measureTime { Deduction.why(game, cell) }.inWholeMicroseconds / 1000.0
    }
    for ((name, list) in listOf("solve" to times, "why" to reasons)) list.sorted().let {
        println("$name: ${it.size} runs, median ${it[it.size / 2]} ms, 95 % below ${it[it.size * 95 / 100]} ms, slowest ${it.last()} ms")
    }
}
