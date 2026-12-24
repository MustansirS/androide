package com.frenchgate.app.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Color.Companion.White
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

class CastleColors(
    val backStone: List<Color>, val frontStone: List<Color>, val gateStone: List<Color>, val disc: List<Color>, val hill: List<Color>,
    val discMarks: Color, val light: Color,
)

/** The castle. `openness` 0 is a lowered gate, 1 a raised one. */
object CastleArt {
    // The scene is drawn 150 units tall, centred on x = 0, with the ground at y = 132.
    private class Tower(val x: Double, val width: Double, val top: Double, val roof: Double)
    private val backTowers = listOf(
        Tower(x = -40.0, width = 10.0, top = 66.0, roof = 28.0), Tower(x = 40.0, width = 10.0, top = 66.0, roof = 28.0),
        Tower(x = -22.0, width = 12.0, top = 50.0, roof = 32.0), Tower(x = 22.0, width = 12.0, top = 50.0, roof = 32.0),
        Tower(x = 0.0, width = 15.0, top = 38.0, roof = 36.0),
    )
    private val frontTowers = listOf(
        Tower(x = -56.0, width = 15.0, top = 82.0, roof = 26.0), Tower(x = 56.0, width = 15.0, top = 82.0, roof = 26.0),
    )

    fun draw(context: Art, size: Extent, openness: Double, colors: CastleColors) {
        val scale = size.height / 150.0
        context.translateBy(x = size.width / 2.0, y = 0.0)
        context.scaleBy(x = scale, y = scale)
        val halfWidth = size.width / scale / 2.0
        drawSky(context, colors, halfWidth)
        drawStone(context, backTowers.map(::outline), top = 0.0,
                  colors = colors.backStone, seed = 3)
        drawWindows(context, colors, backTowers)
        drawStone(context, frontTowers.map(::outline) + listOf(wall(-52.0, 52.0, top = 98.0)), top = 56.0,
                  colors = colors.frontStone, seed = 7)
        drawWindows(context, colors, frontTowers)
        drawStone(context, listOf(wall(-22.0, 22.0, top = 82.0)), top = 78.0,
                  colors = colors.gateStone, seed = 11)
        drawHill(context, colors, halfWidth, openness)
        drawGate(context, openness)
    }

    private fun outline(t: Tower): Outline {
        return outline { p ->
            val half = t.width / 2.0
            p.addRect(Box(x = t.x - half, y = t.top, width = t.width, height = 134.0 - t.top))
            // A flared, slightly curved roof.
            p.move(to = Point(t.x - half - 2.5, y = t.top + 1.0))
            p.addQuadCurve(to = Point(t.x, y = t.top - t.roof), control = Point(t.x - half * 0.45, y = t.top - t.roof * 0.3))
            p.addQuadCurve(to = Point(t.x + half + 2.5, y = t.top + 1.0), control = Point(t.x + half * 0.45, y = t.top - t.roof * 0.3))
            p.closeSubpath()
        }
    }

    private fun wall(left: Double, right: Double, top: Double): Outline {
        return outline { p ->
            p.addRect(Box(x = left, y = top, width = right - left, height = 134.0 - top))
            val count = ((right - left) / 8.0).toInt()
            val step = (right - left) / ((count).toDouble() - 0.45)
            for (i in 0 until count) {
                p.addRect(Box(x = left + (i).toDouble() * step, y = top - 4.0, width = step * 0.55, height = 5.0))
            }
        }
    }

    private fun drawSky(context: Art, colors: CastleColors, halfWidth: Double) {
        val moon = ellipse(Box(x = -47.0, y = 7.0, width = 94.0, height = 94.0))
        val halo = context.copy()
        halo.blur(9.0)
        halo.fill(moon, with = colors.light.opacity(0.45))
        context.fill(moon, with = LinearInk(colors = colors.disc,
            startPoint = Point(0.0, y = 7.0), endPoint = Point(0.0, y = 101.0)))
        val strokes = context.copy()
        strokes.clip(to = moon)
        strokes.blur(1.6)
        for ((x, y, w) in listOf(t(-30.0, 30.0, 20.0), t(8.0, 20.0, 26.0), t(18.0, 58.0, 24.0), t(-38.0, 62.0, 18.0), t(-12.0, 46.0, 14.0))) {
            strokes.fill(ellipse(Box(x = x, y = y, width = w, height = w * 0.32)),
                         with = colors.discMarks.opacity(0.28))
        }
        // Streaks of cloud on either side.
        val clouds = context.copy()
        clouds.blur(2.5)
        for ((x, y, w) in listOf(t(-0.95, 84.0, 0.62), t(0.42, 74.0, 0.6), t(-0.8, 104.0, 0.5), t(0.5, 100.0, 0.55))) {
            clouds.fill(ellipse(Box(x = x * halfWidth, y = y, width = w * halfWidth, height = 7.0)),
                        with = if (Theme.look.isDark) Theme.accent.opacity(0.32) else White.opacity(0.85))
        }
        // No stars by day.
        if (!(Theme.look.isDark)) return 
        val random = Seeded(21)
        for (n in 0 until 26) {
            val x = random.next(-halfWidth, halfWidth)
            val y = random.next(4.0, 80.0)
            val r = random.next(0.3, 0.8)
            if (!(hypot(x, y - 54.0) > 54.0)) continue 
            context.fill(ellipse(Box(x = x - r, y = y - r, width = 2.0 * r, height = 2.0 * r)),
                         with = Theme.text.opacity(0.8))
        }
    }

    // Fills shapes with a gradient, then loose vertical brush strokes.
    private fun drawStone(context: Art, shapes: List<Outline>, top: Double, colors: List<Color>, seed: Long) {
        for (shape in shapes) {
            context.fill(shape, with = LinearInk(colors = colors, startPoint = Point(0.0, y = top), endPoint = Point(0.0, y = 134.0)))
        }
        val all = Outline()
        shapes.forEach(all::addPath)
        val paint = context.copy()
        paint.clip(to = all)
        val hues = listOf(Theme.accent, Theme.line, Theme.ink, rgb(0.62, 0.80, 0.90))
        val random = Seeded(seed)
        for (n in 0 until 230) {
            val x = random.next(-66.0, 66.0)
            val y = random.next(top, 126.0)
            val length = random.next(5.0, 20.0)
            val stroke = Outline()
            stroke.move(to = Point(x, y = y))
            stroke.addLine(to = Point(x + random.next(-0.8, 0.8), y = y + length))
            paint.stroke(stroke, with = hues[(random.next(0.0, 3.99)).toInt()].opacity(random.next(0.15, 0.42)),
                         style = StrokeStyle(lineWidth = random.next(0.7, 2.0), lineCap = RoundCap))
        }
    }

    private fun drawWindows(context: Art, colors: CastleColors, towers: List<Tower>) {
        for (t in towers) {
            for (y in listOf(t.top + 6.0, t.top + 17.0)) {
                context.fill(arch(x = t.x, width = 2.8, top = y, bottom = y + 5.5), with = colors.light)
            }
        }
    }

    private fun drawHill(context: Art, colors: CastleColors, halfWidth: Double, openness: Double) {
        val hill = outline { p ->
            p.move(to = Point(-halfWidth, y = 150.0))
            p.addLine(to = Point(-halfWidth, y = 143.0))
            p.addCurve(to = Point(halfWidth, y = 143.0),
                       control1 = Point(-halfWidth * 0.45, y = 124.0), control2 = Point(halfWidth * 0.45, y = 124.0))
            p.addLine(to = Point(halfWidth, y = 150.0))
            p.closeSubpath()
        }
        context.fill(hill, with = LinearInk(colors = colors.hill,
            startPoint = Point(0.0, y = 128.0), endPoint = Point(0.0, y = 150.0)))
        // Light spills down the path once the gate is up.
        val road = outline { p ->
            p.move(to = Point(-9.0, y = 129.0))
            p.addQuadCurve(to = Point(-20.0, y = 150.0), control = Point(-4.0, y = 141.0))
            p.addLine(to = Point(8.0, y = 150.0))
            p.addQuadCurve(to = Point(9.0, y = 129.0), control = Point(14.0, y = 140.0))
            p.closeSubpath()
        }
        context.fill(road, with = Theme.accent.opacity(0.35))
        context.fill(road, with = colors.light.opacity(0.75 * openness))
    }

    private fun drawGate(context: Art, openness: Double) {
        val doorway = arch(x = 0.0, width = 22.0, top = 98.0, bottom = 131.0)
        context.fill(doorway, with = Theme.ink)
        val light = context.copy()
        light.opacity = min(max(openness, 0.0), 1.0)
        light.fill(doorway, with = LinearInk(colors = listOf(rgb(1.0, 0.78, 0.55), rgb(1.0, 0.93, 0.80)),
            startPoint = Point(0.0, y = 98.0), endPoint = Point(0.0, y = 131.0)))
        val inside = context.copy()
        inside.clip(to = doorway)
        inside.translateBy(x = 0.0, y = -27.0 * openness)
        val bars = Outline()
        for (x in steps(-8.8, 8.8, 4.4)) {
            bars.move(to = Point(x, y = 96.0))
            bars.addLine(to = Point(x, y = 130.0))
        }
        for (y in steps(103.0, 126.0, 5.6)) {
            bars.move(to = Point(-12.0, y = y))
            bars.addLine(to = Point(12.0, y = y))
        }
        inside.stroke(bars, with = Theme.line, lineWidth = 1.3)
        context.stroke(doorway, with = Theme.text.opacity(0.85), lineWidth = 1.4)
    }

    private fun arch(x: Double, width: Double, top: Double, bottom: Double): Outline {
        return outline { p ->
            val half = width / 2.0
            val spring = top + width * 0.55
            p.move(to = Point(x - half, y = bottom))
            p.addLine(to = Point(x - half, y = spring))
            p.addQuadCurve(to = Point(x, y = top), control = Point(x - half, y = top + width * 0.15))
            p.addQuadCurve(to = Point(x + half, y = spring), control = Point(x + half, y = top + width * 0.15))
            p.addLine(to = Point(x + half, y = bottom))
            p.closeSubpath()
        }
    }
}
