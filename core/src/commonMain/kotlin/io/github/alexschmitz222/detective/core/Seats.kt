// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/** The order of the players is the order in which they sit; a row of the list is dragged to another seat. */
object Seats {
    /**
     * Where the row [from] lands when it was dragged by [moved], down if that is above zero: it takes the seat of a row as soon as it is
     * halfway over it. [heights] are those of all rows with the gap below them, in the same measure as [moved].
     */
    fun landing(heights: List<Double>, from: Int, moved: Double): Int {
        val step = if (moved > 0) 1 else -1
        var seat = from
        var left = if (moved > 0) moved else -moved
        while (seat + step in heights.indices && left > heights[seat + step] / 2) {
            seat += step
            left -= heights[seat]
        }
        return seat
    }

    /** How far the row [index] makes way while [from] would land on [to]. */
    fun way(heights: List<Double>, index: Int, from: Int, to: Int): Double = when (index) {
        in from + 1..to -> -heights[from]
        in to until from -> heights[from]
        else -> 0.0
    }

    fun <T> moved(rows: List<T>, from: Int, to: Int): List<T> = rows.toMutableList().apply { add(to, removeAt(from)) }
}
