// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/** What the search for a newer version goes by. */
object Releases {
    const val PAUSE_MILLIS = 60 * 60_000L

    private val Tag = Regex("v?([0-9]+(\\.[0-9]+)*)")

    /**
     * Whether to ask when the app is opened. [now] and [answered] are milliseconds on the clock that runs since the device
     * started; [answered] is when GitHub last answered, null: not yet. A question without an answer does not count.
     */
    fun due(now: Long, answered: Long?): Boolean = answered == null || now - answered >= PAUSE_MILLIS

    /** The version in what GitHub answers about the latest release, such as "0.5.0"; null if it is anything else. */
    fun version(answer: String): String? = try {
        ((Json.parse(answer) as? Map<*, *>)?.get("tag_name") as? String)?.let { Tag.matchEntire(it)?.groupValues?.get(1) }
    } catch (e: JsonException) {
        null
    }
}
