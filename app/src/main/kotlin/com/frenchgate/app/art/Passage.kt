package com.frenchgate.app.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Color.Companion.White

/** A passage with a roller shutter, under a red sun. The shutter is down at `openness` 0 and rolled up at 1. */
object PassageArt {
    private val ink = InkBrush.ink
    private val paper = InkBrush.paper
    private val door = Box(-20.0, 72.0, 40.0, 60.0)

    // Drawn like the castle: 150 units tall, centred on x = 0, with the ground at y = 132.
    fun draw(context: Art, size: Extent, openness: Double) {
        val c = context.copy()
        val scale = size.height / 150
        c.translateBy(size.width / 2, 0.0)
        c.scaleBy(scale, scale)
        val halfWidth = size.width / scale / 2
        drawSky(c, halfWidth)
        drawBuilding(c)
        drawDoor(c, openness)
        drawStreet(c, halfWidth)
    }

    private class Block(val x: Double, val width: Double, val top: Double)

    private fun drawSky(context: Art, halfWidth: Double) {
        context.fill(ellipse(Box(-52.0, 6.0, 104.0, 104.0)), InkBrush.hot)
        for ((y, from, to, width) in listOf(t(74.0, -52.0, -18.0, 1.6), t(81.0, 8.0, 47.0, 2.2), t(88.0, -43.0, -4.0, 2.6), t(66.0, 30.0, 52.0, 1.2))) {
            context.fill(InkBrush.line(from, y, to, y, width, seed = y.toInt()), paper)
        }
        val random = Seeded(9)
        val blocks = listOf(Block(-halfWidth - 2, 20.0, 78.0), Block(-halfWidth + 17, 13.0, 58.0), Block(-halfWidth + 29, 17.0, 88.0), Block(-52.0, 11.0, 70.0),
            Block(41.0, 13.0, 64.0), Block(53.0, 18.0, 86.0), Block(halfWidth - 31, 14.0, 52.0), Block(halfWidth - 18, 24.0, 76.0))
        for ((i, block) in blocks.withIndex()) {
            context.fill(rectangle(Box(block.x, block.top, block.width, 134 - block.top)), ink)
            for (y in stepsBefore(block.top + 5, 120.0, 6.0)) for (x in stepsBefore(block.x + 3, block.x + block.width - 3, 4.0)) {
                if (random.next(0.0, 1.0) > 0.55) context.fill(rectangle(Box(x, y, 1.7, 2.4)), paper)
            }
            if (i % 3 == 0) continue
            // An aerial on the roof.
            val mast = block.x + block.width * 0.3
            context.fill(InkBrush.line(mast, block.top, mast, block.top - 12, 0.9, seed = 60 + i), ink)
            context.fill(InkBrush.line(mast - 3, block.top - 8, mast + 3, block.top - 8, 0.7, seed = 60 + i), ink)
            context.fill(InkBrush.line(mast - 2, block.top - 10.5, mast + 2, block.top - 10.5, 0.6, seed = 60 + i), ink)
        }
        for ((from, to, low) in listOf(t(Point(-halfWidth, 44.0), Point(-27.0, 58.0), 66.0), t(Point(27.0, 58.0), Point(halfWidth, 38.0), 68.0), t(Point(-halfWidth, 50.0), Point(-27.0, 60.0), 74.0))) {
            context.stroke(outline {
                it.move(from)
                it.addQuadCurve(to, Point((from.x + to.x) / 2, low))
            }, ink, 0.7)
        }
    }

    private fun box(context: Art, box: Box, fill: Color?, width: Double, seed: Int) {
        if (fill != null) context.fill(rectangle(box), fill)
        for (edge in InkBrush.box(box, width, seed)) context.fill(edge, ink)
    }

    private fun drawBuilding(context: Art) {
        box(context, Box(-31.0, 62.0, 62.0, 72.0), paper, 2.0, 21)
        context.fill(rectangle(Box(-31.0, 62.0, 5.0, 72.0)), ink)
        for (i in 0 until 9) context.fill(InkBrush.line(26.0, 72.0 + i * 7, 30.0, 69.0 + i * 7, 0.6, seed = 300 + i), ink)
        box(context, Box(-35.0, 57.0, 70.0, 7.0), ink, 1.4, 31)
        box(context, Box(-20.0, 44.0, 40.0, 13.0), ink, 1.4, 41)
        context.fill(ellipse(Box(-17.0, 47.3, 6.4, 6.4)), InkBrush.hot)
        context.stroke(sign, paper, StrokeStyle(1.0, RoundCap, RoundJoin))
    }

    /** The word PASSAGE, each letter in a box of 3 × 5. */
    private val sign by lazy {
        val letters = mapOf(
            'P' to listOf(listOf(t(0.0, 5.0), t(0.0, 0.0), t(2.5, 0.0), t(3.0, 0.6), t(3.0, 2.0), t(2.5, 2.6), t(0.0, 2.6))),
            'A' to listOf(listOf(t(0.0, 5.0), t(1.5, 0.0), t(3.0, 5.0)), listOf(t(0.7, 3.4), t(2.3, 3.4))),
            'S' to listOf(listOf(t(3.0, 0.5), t(2.4, 0.0), t(0.6, 0.0), t(0.0, 0.6), t(0.0, 1.8), t(0.6, 2.4), t(2.4, 2.6), t(3.0, 3.2), t(3.0, 4.4), t(2.4, 5.0), t(0.6, 5.0), t(0.0, 4.5))),
            'G' to listOf(listOf(t(3.0, 0.6), t(2.4, 0.0), t(0.6, 0.0), t(0.0, 0.7), t(0.0, 4.3), t(0.6, 5.0), t(2.4, 5.0), t(3.0, 4.3), t(3.0, 2.8), t(1.8, 2.8))),
            'E' to listOf(listOf(t(3.0, 0.0), t(0.0, 0.0), t(0.0, 5.0), t(3.0, 5.0)), listOf(t(0.0, 2.5), t(2.3, 2.5))),
        )
        outline { p ->
            for ((i, letter) in "PASSAGE".withIndex()) for (stroke in letters.getValue(letter)) {
                p.addLines(stroke.map { Point(-8 + i * 3.75 + it.first * 0.86, 48.2 + it.second * 0.92) })
            }
        }
    }

    private fun drawDoor(context: Art, openness: Double) {
        context.fill(rectangle(door), InkBrush.sunny)
        // Steps down a lit corridor.
        for (i in 0 until 6) {
            val y = 131 - i * (4.6 - i * 0.35)
            val x = 19 - i * 2.2
            context.fill(InkBrush.line(-x, y, x, y, 1.5 - i * 0.15, seed = 900 + i), ink)
        }
        for (side in listOf(-1, 1)) {
            context.fill(InkBrush.line(side * 20.0, 131.0, side * 7.5, 112.0, 1.1, seed = 950), ink)
            context.fill(InkBrush.line(side * 7.5, 112.0, side * 7.5, 92.0, 1.1, seed = 960), ink)
        }
        context.fill(InkBrush.line(-7.5, 92.0, 7.5, 92.0, 1.1, seed = 970), ink)

        val shutter = context.copy()
        shutter.clip(rectangle(door))
        val edge = 132 - 50 * openness
        shutter.fill(rectangle(Box(-20.0, 72.0, 40.0, edge - 72)), White)
        var y = edge - 5
        var slat = 0
        while (y > 72) {
            shutter.fill(InkBrush.line(-20.0, y, 20.0, y, 0.75, seed = 500 + slat), ink)
            y -= 4.6
            slat += 1
        }
        shutter.fill(InkBrush.line(-20.0, edge - 1, 20.0, edge - 1, 2.4, seed = 77), ink)
        // A painted cross, which rolls up with the shutter.
        val up = 50 * openness
        for ((y1, y2) in listOf(t(88.0, 101.0), t(101.0, 88.0))) shutter.fill(InkBrush.line(-6.5, y1 - up, 6.5, y2 - up, 2.6, seed = 88), InkBrush.hot)

        box(context, door, null, 1.8, 61)
        box(context, Box(-22.0, 69.0, 44.0, 5.0), paper, 1.4, 71)
    }

    private fun drawStreet(context: Art, halfWidth: Double) {
        context.fill(InkBrush.line(-halfWidth - 2, 133.0, halfWidth + 2, 133.0, 2.2, seed = 91), ink)
        val random = Seeded(23)
        for (i in 0 until 16) {
            val x = random.next(-halfWidth, halfWidth)
            val y = random.next(137.0, 147.0)
            val length = random.next(4.0, 16.0)
            context.fill(InkBrush.line(x, y, x + length, y, random.next(0.4, 1.0), seed = 700 + i), ink)
        }
    }
}
