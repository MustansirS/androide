package com.frenchgate.app.art

import androidx.compose.ui.graphics.Color.Companion.White
import kotlin.math.max
import kotlin.math.min

/** The Parthenon below Mount Olympus. Its bronze doors are shut at `openness` 0 and slid aside at 1. */
object TempleArt {
    // Drawn like the castle: 150 units tall, centred on x = 0.
    fun draw(context: Art, size: Extent, openness: Double) {
        val scale = size.height / 150.0
        context.translateBy(x = size.width / 2.0, y = 0.0)
        context.scaleBy(x = scale, y = scale)
        val halfWidth = size.width / scale / 2.0
        drawSun(context)
        drawSea(context, halfWidth = halfWidth)
        context.picture("olympus", Box(x = -100.0, y = 1.0, width = 200.0, height = 142.0))
        drawGround(context, halfWidth = halfWidth)
        drawDoors(context, openness)
        context.picture("parthenon", Box(x = -62.0, y = 40.0, width = 124.0, height = 100.0))
        for (side in listOf(-1.0, 1.0)) {
            val tree = context.copy()
            tree.scaleBy(x = side, y = 1.0)
            tree.picture("olive_tree", Box(x = 66.0, y = 84.0, width = 66.0, height = 62.0))
        }
    }

    private fun drawSun(context: Art) {
        val sun = ellipse(Box(x = 52.0, y = 8.0, width = 34.0, height = 34.0))
        val halo = context.copy()
        halo.blur(9.0)
        halo.fill(sun, with = Theme.look.disc[1].opacity(0.7))
        context.fill(sun, with = LinearInk(colors = Theme.look.disc, startPoint = Point(0.0, y = 8.0), endPoint = Point(0.0, y = 42.0)))
    }

    private fun drawSea(context: Art, halfWidth: Double) {
        context.fill(rectangle(Box(x = -halfWidth, y = 112.0, width = 2.0 * halfWidth, height = 30.0)), with = LinearInk(colors = listOf(rgb(0.55, 0.78, 0.86), rgb(0.24, 0.56, 0.72)),
            startPoint = Point(0.0, y = 112.0), endPoint = Point(0.0, y = 140.0)))
        val random = Seeded(9)
        for (n in 0 until 34) {
            val x = random.next(-halfWidth, halfWidth)
            val y = random.next(114.0, 134.0)
            val w = random.next(4.0, 12.0)
            val wave = Outline()
            wave.move(to = Point(x, y = y))
            wave.addQuadCurve(to = Point(x + w, y = y), control = Point(x + w / 2.0, y = y - 1.6))
            context.stroke(wave, with = White.opacity(0.55), style = StrokeStyle(lineWidth = 0.8, lineCap = RoundCap))
        }
    }

    private fun drawGround(context: Art, halfWidth: Double) {
        val ground = outline { p ->
            p.move(to = Point(-halfWidth, y = 150.0))
            p.addLine(to = Point(-halfWidth, y = 141.0))
            p.addCurve(to = Point(halfWidth, y = 141.0), control1 = Point(-halfWidth * 0.5, y = 123.0), control2 = Point(halfWidth * 0.5, y = 123.0))
            p.addLine(to = Point(halfWidth, y = 150.0))
            p.closeSubpath()
        }
        context.fill(ground, with = LinearInk(colors = listOf(rgb(0.76, 0.77, 0.52), rgb(0.60, 0.64, 0.40)),
            startPoint = Point(0.0, y = 126.0), endPoint = Point(0.0, y = 150.0)))
    }

    // Seen between the middle columns, so they are painted before the temple.
    private fun drawDoors(context: Art, openness: Double) {
        val hall = Box(x = -26.0, y = 72.0, width = 52.0, height = 58.0)
        val open = min(max(openness, 0.0), 1.0)
        context.fill(rectangle(hall), with = Theme.ink)
        val light = context.copy()
        light.opacity = open
        light.fill(rectangle(hall), with = LinearInk(colors = listOf(rgb(1.0, 0.76, 0.36), rgb(1.0, 0.94, 0.74)),
            startPoint = Point(0.0, y = hall.minY), endPoint = Point(0.0, y = hall.maxY)))
        val inside = context.copy()
        inside.clip(to = rectangle(hall))
        for (side in listOf(-1.0, 1.0)) {
            val door = inside.copy()
            door.scaleBy(x = side, y = 1.0)
            door.translateBy(x = 26.0 * open, y = 0.0)
            door.fill(rectangle(Box(x = 0.0, y = hall.minY, width = 26.0, height = hall.height)), with = LinearInk(colors = listOf(rgb(0.52, 0.33, 0.16), rgb(0.36, 0.21, 0.11)),
                startPoint = Point(0.0, y = hall.minY), endPoint = Point(0.0, y = hall.maxY)))
            val studs = Outline()
            for (y in stepsBefore(hall.minY + 6.0, hall.maxY, 8.0)) {
                for (x in listOf(3.0, 7.0, 15.0, 21.0)) { studs.addEllipse(Box(x = x - 0.9, y = y - 0.9, width = 1.8, height = 1.8)) }
            }
            door.fill(studs, with = rgb(0.92, 0.72, 0.36))
            door.stroke(outline { it.move(to = Point(0.0, y = hall.minY)); it.addLine(to = Point(0.0, y = hall.maxY)) }, with = Theme.ink, lineWidth = 0.9)
        }
    }
}
