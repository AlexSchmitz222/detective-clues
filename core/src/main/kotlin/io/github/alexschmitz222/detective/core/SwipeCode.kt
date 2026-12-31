// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.math.abs

/** Notices when one swipes up, up, down, down, left, right, left, right, whatever came before. */
class SwipeCode {
    private enum class Way { UP, DOWN, LEFT, RIGHT }

    private var last = emptyList<Way>()

    /** One movement of the finger, down is positive; shorter than [least] it is no swipe. True: that was the last one of the code. */
    fun swipe(x: Float, y: Float, least: Float): Boolean {
        if (abs(x) < least && abs(y) < least) return false
        val way = if (abs(y) >= abs(x)) if (y < 0) Way.UP else Way.DOWN else if (x < 0) Way.LEFT else Way.RIGHT
        last = (last + way).takeLast(Code.size)
        if (last != Code) return false
        last = emptyList()
        return true
    }

    private companion object {
        val Code = listOf(Way.UP, Way.UP, Way.DOWN, Way.DOWN, Way.LEFT, Way.RIGHT, Way.LEFT, Way.RIGHT)
    }
}
