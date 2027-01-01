// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

/** A grey picture, one byte for each point, row by row from the top left. */
class GrayImage(val width: Int, val height: Int, val points: ByteArray) {
    init {
        require(width > 0 && height > 0 && points.size == width * height) { "$width x $height points, but ${points.size} bytes" }
    }

    /** Turned by 90 degrees, clockwise. */
    internal fun turned(): GrayImage {
        val result = ByteArray(points.size)
        for (y in 0 until height) for (x in 0 until width) result[x * height + height - 1 - y] = points[y * width + x]
        return GrayImage(height, width, result)
    }

    /** As a file that every reader of pictures understands without further libraries (PGM). */
    fun file(): ByteArray = "P5 $width $height 255\n".encodeToByteArray() + points
}

/** Prepares a photo for the text recognition. */
object Scan {
    /** How many points the longer side of the photo should have. With more it takes longer and nothing more is found. */
    const val SIDE = 2400

    /** The surroundings that a point is compared with reach this far to each side, as a part of the longer side. */
    private const val REACH = 60
    private const val CONTRAST = 0.18f
    private const val NOISE = 4

    /**
     * The same photo several times, for the recognition to read one after the other: first the dark letters, then the light ones, as on
     * the coloured rooms of a board. Each in all four directions, since the names on a board look to all sides and nobody turns a photo.
     */
    fun views(photo: GrayImage): Sequence<GrayImage> = sequence {
        for (light in listOf(false, true)) {
            var view = letters(photo, light).apply { removeGrain() }
            repeat(DIRECTIONS) { direction ->
                if (direction > 0) view = view.turned()
                yield(view)
            }
        }
    }

    /** How bright the eye finds a point of this colour (0xAARRGGBB) on white paper, from 0 to 255. What is transparent shows the paper. */
    fun gray(color: Int): Int {
        val opacity = color ushr 24
        val bright = ((color shr 16 and 0xff) * 77 + (color shr 8 and 0xff) * 151 + (color and 0xff) * 28) shr 8
        return (bright * opacity + 255 * (255 - opacity)) / 255
    }

    const val DIRECTIONS = 4
    const val VIEWS = 2 * DIRECTIONS

    /**
     * Black letters on white, whatever the light: each point counts by how much it is darker ([light]: lighter) than its surroundings. So
     * neither a shadow nor a coloured ground matters.
     */
    internal fun letters(photo: GrayImage, light: Boolean): GrayImage {
        val width = photo.width
        val height = photo.height
        val reach = (maxOf(width, height) / REACH).coerceAtLeast(1)
        val result = ByteArray(photo.points.size)
        // The sum of what stands above and below a point, kept for each column and moved along with the rows.
        val columns = IntArray(width)
        fun add(row: Int, sign: Int) {
            if (row in 0 until height) for (x in 0 until width) columns[x] += sign * photo.at(row * width + x)
        }
        for (row in 0 until reach) add(row, 1)
        for (y in 0 until height) {
            add(y + reach, 1)
            add(y - reach - 1, -1)
            val rows = minOf(y + reach, height - 1) - maxOf(y - reach, 0) + 1
            var sum = 0
            for (x in 0 until minOf(reach, width)) sum += columns[x]
            for (x in 0 until width) {
                if (x + reach < width) sum += columns[x + reach]
                if (x - reach - 1 >= 0) sum -= columns[x - reach - 1]
                val mean = sum.toFloat() / (rows * (minOf(x + reach, width - 1) - maxOf(x - reach, 0) + 1))
                val point = photo.at(y * width + x)
                val letter = if (light) point > mean * (1 + CONTRAST) + NOISE else point < mean * (1 - CONTRAST)
                result[y * width + x] = if (letter) BLACK else WHITE
            }
        }
        return GrayImage(width, height, result)
    }

    /** Letters of a size that can be read well are higher or wider than this. */
    private const val SPECK = 18

    /** So many spots are no longer print but grain. A photo of a board has a few thousand, one on a carpet has more than twenty thousand. */
    private const val GRAIN = 12_000

    /**
     * Whitens what is too small for a letter if the picture is full of it, as on a carpet: the recognition would try for minutes to read
     * that. Any other picture stays as it is, because in a small one the letters are small too.
     */
    internal fun GrayImage.removeGrain() {
        // The points of all small spots one after the other, and behind them those of the spot that is being measured.
        val points = points
        val found = IntArray(points.size)
        var small = 0
        var spots = 0
        for (start in points.indices) {
            if (points[start] != BLACK) continue
            var end = small
            var left = width
            var right = 0
            var bottom = 0
            fun visit(x: Int, y: Int) {
                if (x !in 0 until width || y !in 0 until height || points[y * width + x] != BLACK) return
                points[y * width + x] = SEEN
                found[end++] = y * width + x
                left = minOf(left, x)
                right = maxOf(right, x)
                bottom = maxOf(bottom, y)
            }
            visit(start % width, start / width)
            var next = small
            while (next < end) {
                val x = found[next] % width
                val y = found[next++] / width
                for (below in -1..1) for (beside in -1..1) visit(x + beside, y + below)
            }
            spots++
            // The first point that is met of a spot is in its highest row.
            if (right - left < SPECK && bottom - start / width < SPECK) small = end
        }
        if (spots > GRAIN) for (index in 0 until small) points[found[index]] = WHITE
        for (index in points.indices) if (points[index] == SEEN) points[index] = BLACK
    }

    private const val BLACK: Byte = 0
    private const val SEEN: Byte = 1
    private const val WHITE: Byte = -1

    private fun GrayImage.at(index: Int): Int = points[index].toInt() and 0xff
}
