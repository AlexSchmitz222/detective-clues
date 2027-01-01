// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/** How much the app does by itself, from little to much; each level does what those before it do too. [id] is stored, never change it. */
enum class Help(val id: String) {
    /** Fills in only my cards and those on the table. */
    PAPER("paper"),

    /** Also what the notes say directly: see [noted] and the crosses beside a tick. */
    FILL("fill"),

    /** Also counts what is left, and tells that something can be worked out, but only where when asked. */
    HINTS("hints"),

    /** Also fills in what can be worked out. */
    COMBINE("combine");

    /** Whether what follows from all notes together is worked out. */
    val deduces get() = this >= HINTS

    companion object {
        fun of(id: String?): Help? = entries.firstOrNull { it.id == id }
    }
}

object Hints {
    /** The card about which [found] (see [Deduction.Result.cells]) knows something that is not in the table yet; who has one comes first. Null: nothing new. */
    fun card(sheet: NoteSheet, found: Map<Cell, Boolean>): String? {
        val new = sheet.cells.filter { cell -> found[cell]?.let { sheet[cell].mark != if (it) Marks.YES else Marks.NO } == true }
        return (new.firstOrNull { found[it] == true } ?: new.firstOrNull())?.card
    }
}
