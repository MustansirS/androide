package com.frenchgate.app.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Color.Companion.White
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** The neon city. Like the castle, its gate is lowered at `openness` 0 and open at 1. */
object CityArt {
    private val pink = rgb(1.0, 0.24, 0.66)
    private val cyan = rgb(0.15, 0.93, 0.95)
    private val yellow = rgb(1.0, 0.85, 0.35)
    private val dark = rgb(0.06, 0.03, 0.13)

    // Drawn like the castle: 150 units tall, centred on x = 0, with the ground at y = 132.
    fun draw(context: Art, size: Extent, openness: Double) {
        val scale = size.height / 150.0
        context.translateBy(x = size.width / 2.0, y = 0.0)
        context.scaleBy(x = scale, y = scale)
        val halfWidth = size.width / scale / 2.0
        drawSun(context, halfWidth = halfWidth)
        drawSkyline(context, halfWidth = halfWidth)
        for (side in listOf(-1.0, 1.0)) { drawTower(context, side = side) }
        drawGround(context, halfWidth, openness)
        drawGate(context, openness)
    }

    private fun glow(context: Art, path: Outline, color: Color, width: Double = 1.1) {
        val haze = context.copy()
        haze.blur(2.4)
        haze.stroke(path, with = color.opacity(0.8), lineWidth = width * 2.2)
        context.stroke(path, with = color, style = StrokeStyle(lineWidth = width, lineCap = RoundCap, lineJoin = RoundJoin))
    }

    private fun drawSun(context: Art, halfWidth: Double) {
        val random = Seeded(5)
        for (n in 0 until 26) {
            val x = random.next(-halfWidth, halfWidth)
            val y = random.next(4.0, 70.0)
            val r = random.next(0.3, 0.8)
            if (!(hypot(x, y - 58.0) > 50.0)) continue 
            context.fill(ellipse(Box(x = x - r, y = y - r, width = 2.0 * r, height = 2.0 * r)), with = Theme.text.opacity(0.7))
        }
        val sun = ellipse(Box(x = -46.0, y = 12.0, width = 92.0, height = 92.0))
        val halo = context.copy()
        halo.blur(10.0)
        halo.fill(sun, with = pink.opacity(0.5))
        // Bands are cut out of the lower half, wider towards the bottom.
        val bands = Outline()
        var y = 12.0
        for ((light, gap) in listOf(t(40.0, 1.4), t(8.0, 2.0), t(7.0, 2.8), t(6.0, 3.6), t(5.0, 4.4), t(4.0, 5.0))) {
            bands.addRect(Box(x = -50.0, y = y, width = 100.0, height = light))
            y += light + gap
        }
        val face = context.copy()
        face.clip(to = bands)
        face.fill(sun, with = LinearInk(colors = listOf(yellow, pink, rgb(0.55, 0.10, 0.70)),
                                             startPoint = Point(0.0, y = 12.0), endPoint = Point(0.0, y = 104.0)))
    }

    private fun drawSkyline(context: Art, halfWidth: Double) {
        for ((row, color) in listOf(rgb(0.24, 0.12, 0.42), rgb(0.13, 0.07, 0.27)).withIndex()) {
            val random = Seeded(40L + row * 7)
            var x = -halfWidth - 4.0
            while (x < halfWidth) {
                val width = random.next(9.0, 17.0)
                val edge = min(abs(x + width / 2.0) / halfWidth, 1.0)
                // Lower in the middle, so that the sun shows.
                val top = 96.0 - (1 - row) * 14.0 - edge * random.next(8.0, 40.0)
                context.fill(rectangle(Box(x = x, y = top, width = width + 0.5, height = 136.0 - top)), with = color)
                for (wx in stepsBefore(x + 2.0, x + width - 2.0, 3.0)) {
                    for (wy in stepsBefore(top + 4.0, 126.0, 4.5)) {
                        if (random.next(0.0, 1.0) >= 0.34) continue
                        val lamp = listOf(cyan, pink, yellow)[(random.next(0.0, 2.99)).toInt()]
                        context.fill(rectangle(Box(x = wx, y = wy, width = 1.4, height = 2.0)), with = lamp.opacity(0.35 + 0.4 * row))
                    }
                }
                x += width
            }
        }
    }

    private fun drawTower(context: Art, side: Double) {
        val c = context.copy()
        c.scaleBy(x = side, y = 1.0)
        val tower = outline { it.addLines(listOf(Point(27.0, y = 134.0), Point(27.0, y = 58.0), Point(34.0, y = 48.0), Point(47.0, y = 48.0), Point(47.0, y = 134.0))) }
        c.fill(tower, with = LinearInk(colors = listOf(rgb(0.22, 0.14, 0.46), dark),
                                            startPoint = Point(0.0, y = 48.0), endPoint = Point(0.0, y = 134.0)))
        for (y in stepsBefore(64.0, 122.0, 7.0)) {
            c.fill(rectangle(Box(x = 40.0, y = y, width = 4.0, height = 2.4)), with = (if (y.toInt() % 3 == 0) yellow else cyan).opacity(0.75))
        }
        glow(c, tower, if (side < 0.0) cyan else pink)
        // A sign up the side, and a mast with a warning light.
        val sign = rectangle(Box(x = 30.5, y = 66.0, width = 6.0, height = 34.0))
        glow(c, sign, if (side < 0.0) pink else cyan, 0.9)
        for (y in stepsBefore(70.0, 98.0, 6.0)) {
            glow(c, outline { it.addLines(listOf(Point(32.0, y = y), Point(35.0, y = y + (if ((y).toInt() % 4 == 0) 3.0 else 0.0)))) }, if (side < 0.0) pink else cyan, 0.8)
        }
        c.stroke(outline { it.addLines(listOf(Point(40.5, y = 48.0), Point(40.5, y = 30.0))) }, with = Theme.muted, lineWidth = 0.9)
        c.fill(ellipse(Box(x = 39.0, y = 27.5, width = 3.0, height = 3.0)), with = Theme.bad)
    }

    private fun drawGround(context: Art, halfWidth: Double, openness: Double) {
        val ground = Box(x = -halfWidth, y = 131.0, width = 2.0 * halfWidth, height = 19.0)
        context.fill(rectangle(ground), with = dark)
        val grid = Outline()
        for (x in steps(-halfWidth * 3.0, halfWidth * 3.0, 16.0)) {
            grid.move(to = Point(x * 0.4, y = 131.0))
            grid.addLine(to = Point(x, y = 150.0))
        }
        for (y in listOf(134.5, 139.0, 145.0)) {
            grid.move(to = Point(-halfWidth, y = y))
            grid.addLine(to = Point(halfWidth, y = y))
        }
        val floor = context.copy()
        floor.clip(to = rectangle(ground))
        floor.stroke(grid, with = pink.opacity(0.55), lineWidth = 0.6)
        glow(context, outline { it.addLines(listOf(Point(-halfWidth, y = 131.0), Point(halfWidth, y = 131.0))) }, pink, 0.9)
        val road = outline { it.addLines(listOf(Point(-11.0, y = 131.0), Point(11.0, y = 131.0), Point(20.0, y = 150.0), Point(-20.0, y = 150.0))) }
        context.fill(road, with = cyan.opacity(0.10 + 0.55 * openness))
    }

    private fun drawGate(context: Art, openness: Double) {
        val wall = outline { p ->
            p.addLines(listOf(Point(-27.0, y = 132.0), Point(-27.0, y = 92.0), Point(-19.0, y = 82.0), Point(19.0, y = 82.0), Point(27.0, y = 92.0), Point(27.0, y = 132.0)))
            p.closeSubpath()
        }
        context.fill(wall, with = LinearInk(colors = listOf(rgb(0.30, 0.20, 0.56), rgb(0.12, 0.07, 0.26)),
                                                 startPoint = Point(0.0, y = 82.0), endPoint = Point(0.0, y = 132.0)))
        glow(context, wall, cyan)
        val doorway = Box(x = -12.0, y = 98.0, width = 24.0, height = 33.5)
        context.fill(rectangle(doorway), with = dark)
        val light = context.copy()
        light.opacity = min(max(openness, 0.0), 1.0)
        light.fill(rectangle(doorway), with = LinearInk(colors = listOf(cyan, White), startPoint = Point(0.0, y = 98.0), endPoint = Point(0.0, y = 132.0)))
        // Two doors slide apart.
        val inside = context.copy()
        inside.clip(to = rectangle(doorway))
        for (side in listOf(-1.0, 1.0)) {
            val door = inside.copy()
            door.translateBy(x = side * 10.5 * openness, y = 0.0)
            door.scaleBy(x = side, y = 1.0)
            door.fill(rectangle(Box(x = 0.0, y = 98.0, width = 12.0, height = 34.0)), with = rgb(0.22, 0.24, 0.46))
            for (y in stepsBefore(101.0, 132.0, 6.0)) {
                door.stroke(outline { it.addLines(listOf(Point(0.0, y = y + 5.0), Point(11.0, y = y))) }, with = yellow.opacity(0.8), lineWidth = 1.4)
            }
            door.stroke(outline { it.addLines(listOf(Point(0.4, y = 98.0), Point(0.4, y = 132.0))) }, with = dark, lineWidth = 0.9)
        }
        // The lamp over the gate says whether it is open.
        val lamp = roundedRectangle(Box(x = -8.0, y = 88.0, width = 16.0, height = 4.0), cornerRadius = 1.5)
        glow(context, lamp, if (openness > 0.5) Theme.good else Theme.bad)
        context.fill(lamp, with = if (openness > 0.5) Theme.good else Theme.bad)
        glow(context, rectangle(doorway), pink, 1.2)
    }
}
