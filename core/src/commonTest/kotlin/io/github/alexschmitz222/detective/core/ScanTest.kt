// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import io.github.alexschmitz222.detective.core.Scan.removeGrain
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ScanTest {
    private fun image(width: Int, height: Int, point: (Int, Int) -> Int) =
        GrayImage(width, height, ByteArray(width * height) { point(it % width, it / width).toByte() })

    private fun GrayImage.black(x: Int, y: Int) = points[y * width + x] == 0.toByte()

    /** A cross in the middle that is 8 wide and has strokes of 2. */
    private fun cross(x: Int, y: Int) = (x in 56..63 && y in 59..60) || (x in 59..60 && y in 56..63)

    @Test fun `a picture has a byte for each point`() {
        assertFailsWith<IllegalArgumentException> { GrayImage(2, 2, ByteArray(3)) }
        assertFailsWith<IllegalArgumentException> { GrayImage(0, 2, ByteArray(0)) }
    }

    @Test fun `colours become more or less bright`() {
        assertEquals(listOf(0, 255, 76, 150, 27), listOf(0x000000, 0xffffff, 0xff0000, 0x00ff00, 0x0000ff).map { Scan.gray(0xff shl 24 or it) })
        // What is transparent is as white as the paper, whatever colour the file gives it.
        assertEquals(listOf(255, 255, 127), listOf(0, 0xffffff, 0x80 shl 24).map(Scan::gray))
    }

    @Test fun `turned clockwise and back after four times`() {
        val image = image(3, 2) { x, y -> y * 3 + x }
        val turned = image.turned()
        assertEquals(2 to 3, turned.width to turned.height)
        assertContentEquals(byteArrayOf(3, 0, 4, 1, 5, 2), turned.points)
        assertContentEquals(image.points, turned.turned().turned().turned().points)
    }

    @Test fun `the file says how large it is`() {
        val file = image(3, 2) { _, _ -> 65 }.file()
        assertEquals("P5 3 2 255\nAAAAAA", file.decodeToString())
    }

    @Test fun `dark letters are found in the light and in the shadow`() {
        // From left to right it gets darker, so that the ground on the right is darker than the letter on the left would be.
        for (bright in listOf(250, 120, 60)) {
            val scan = Scan.letters(image(120, 120) { x, y -> if (cross(x, y)) bright / 2 else bright - x / 6 }, light = false)
            for (y in 0 until 120) for (x in 0 until 120) assertEquals(cross(x, y), scan.black(x, y), "$x $y at $bright")
        }
    }

    @Test fun `light letters on a dark ground are black too`() {
        val photo = image(120, 120) { x, y -> if (cross(x, y)) 200 else 90 }
        val scan = Scan.letters(photo, light = true)
        for (y in 0 until 120) for (x in 0 until 120) assertEquals(cross(x, y), scan.black(x, y), "$x $y")
        assertTrue(Scan.letters(photo, light = false).let { dark -> (0 until 120).none { dark.black(59, it) && cross(59, it) } })
    }

    @Test fun `an empty or a tiny picture is no problem`() {
        for (size in listOf(1, 2, 7)) for (view in Scan.views(image(size, 1) { _, _ -> 128 })) assertTrue(view.points.all { it == (-1).toByte() })
    }

    @Test fun `all directions first with dark letters and then with light ones`() {
        val views = Scan.views(image(120, 90) { x, y -> if (x in 10..13 && y in 10..13) 0 else 255 }).toList()
        assertEquals(Scan.VIEWS, views.size)
        assertEquals(List(2) { listOf(120, 90, 120, 90) }.flatten(), views.map { it.width })
        // The spot walks through the corners: top left, top right, bottom right, bottom left.
        assertEquals(listOf(true, true, true, true), listOf(11 to 11, 78 to 11, 108 to 78, 11 to 108).mapIndexed { index, (x, y) -> views[index].black(x, y) })
    }

    @Test fun `grain disappears and the letters stay`() {
        fun dots(step: Int) = image(600, 600) { x, y -> if (x in 300..330 && y in 300..303 || x % step == 0 && y % step == 0) 0 else 255 }
        val carpet = dots(4).apply { removeGrain() }
        assertTrue(carpet.black(310, 301) && !carpet.black(0, 0) && !carpet.black(500, 500))
        // A few spots are part of the print.
        val paper = dots(20)
        val before = paper.points.copyOf()
        assertContentEquals(before, paper.apply { removeGrain() }.points)
    }
}
