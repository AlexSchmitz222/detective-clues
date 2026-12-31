// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

/** The languages of the app; [tag] is stored. */
enum class Language(val tag: String) { ENGLISH("en"), GERMAN("de") }

/** The language of everything on the screen. */
var language = Language.ENGLISH

private val Placeholder = Regex("""%(?:(\d)\$)?[sd]|%%""")

/** A text of the app in all its languages, with places such as %1$s for what is put in; %d alone is the first. */
class Message(private val english: String, private val german: String) {
    operator fun invoke(vararg values: Any): String = Placeholder.replace(if (language == Language.GERMAN) german else english) { place ->
        if (place.value == "%%") "%" else values[(place.groups[1]?.value?.toInt() ?: 1) - 1].toString()
    }
}

/** A text about a number of things. One and many are enough for English and German. */
class Plural(englishOne: String, englishOther: String, germanOne: String, germanOther: String) {
    private val one = Message(englishOne, germanOne)
    private val other = Message(englishOther, germanOther)

    operator fun invoke(count: Int): String = if (count == 1) one(count) else other(count)
}
