// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/** The text is JSON, but not what it should be. */
internal fun unsound(message: String): Nothing = throw JsonException(message)

/** Typed access to a JSON object; [what] names it in messages. */
internal class Fields(value: Any?, private val what: String) {
    private val map = value as? Map<*, *> ?: unsound("$what is not an object")

    fun valueOrNull(key: String): Any? = map[key]
    fun value(key: String): Any = valueOrNull(key) ?: unsound("$what has no $key")
    fun stringOrNull(key: String): String? = map[key]?.let { it as? String ?: unsound("$key of $what is not a text") }
    fun string(key: String): String = stringOrNull(key) ?: unsound("$what has no $key")
    fun long(key: String): Long = longOrNull(key) ?: unsound("$what has no $key")
    fun int(key: String): Int = intOrNull(key) ?: unsound("$what has no $key")
    fun intOrNull(key: String): Int? = longOrNull(key)?.let { if (it in Int.MIN_VALUE..Int.MAX_VALUE) it.toInt() else unsound("$key of $what is too large") }
    fun boolean(key: String): Boolean = map[key]?.let { it as? Boolean ?: unsound("$key of $what is not true or false") } ?: false
    fun <T> list(key: String, read: (Any?) -> T): List<T> =
        (map[key] ?: emptyList<Any?>()).let { it as? List<*> ?: unsound("$key of $what is not a list") }.map(read)

    private fun longOrNull(key: String): Long? = map[key]?.let {
        val number = it as? Double ?: unsound("$key of $what is not a number")
        number.toLong().takeIf { whole -> whole.toDouble() == number } ?: unsound("$key of $what is not a whole number")
    }
}
