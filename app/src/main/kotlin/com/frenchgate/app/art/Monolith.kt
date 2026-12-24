package com.frenchgate.app.art

import androidx.compose.ui.graphics.Color.Companion.White
import kotlin.math.hypot

/** The black sun over a black gate. Like the castle, it is closed at `openness` 0 and open at 1. */
object MonolithArt {
    private val cold = rgb(0.87, 0.92, 0.97)
    private val haze = rgb(0.56, 0.66, 0.77)
    private val beam = rgb(0.78, 1.0, 0.30)
    private val sun = Point(0.0, 57.0)
    private const val RADIUS = 45.0

    // Drawn like the castle: 150 units tall, centred on x = 0, with the ground at y = 132.
    fun draw(context: Art, size: Extent, openness: Double) {
        val c = context.copy()
        val scale = size.height / 150
        c.translateBy(size.width / 2, 0.0)
        c.scaleBy(scale, scale)
        val halfWidth = size.width / scale / 2
        drawSky(c, halfWidth)
        drawGround(c, halfWidth, openness)
        drawGate(c, openness)
    }

    private fun circle(x: Double, y: Double, r: Double) = ellipse(Box(x - r, y - r, 2 * r, 2 * r))

    private fun drawSky(context: Art, halfWidth: Double) {
        val random = Seeded(17)
        repeat(60) {
            val x = random.next(-halfWidth, halfWidth)
            val y = random.next(3.0, 122.0)
            val r = random.next(0.2, 0.6)
            val glow = random.next(0.25, 0.85)
            if (hypot(x - sun.x, y - sun.y) > RADIUS + 4) context.fill(circle(x, y, r), Theme.text.opacity(glow))
        }
        // The light around the black sun, fading outwards.
        val far = RADIUS * 1.95
        context.fill(circle(sun.x, sun.y, far), RadialInk(listOf(cold.opacity(0.55), haze.opacity(0.22), haze.opacity(0.0)), sun, far, listOf(0.50, 0.68, 1.0)))
        val disc = circle(sun.x, sun.y, RADIUS)
        context.fill(disc, rgb(0.008, 0.012, 0.016))
        context.stroke(disc, White, 0.7)
        // The last bead of sunlight.
        val bead = outline { it.path.addArc(Box(sun.x - RADIUS, sun.y - RADIUS, 2 * RADIUS, 2 * RADIUS).rect(), -150f, 55f) }
        val flare = context.copy()
        flare.blur(2.4)
        flare.stroke(bead, White, 3.4)
        context.stroke(bead, White, StrokeStyle(1.3, RoundCap))
        // Some of the worlds the hosts come from.
        for ((x, y, r, world) in listOf(t(-0.80, 30.0, 8.0, AlienArt.sea), t(0.76, 22.0, 4.6, AlienArt.gold), t(0.82, 74.0, 10.5, AlienArt.ember), t(-0.90, 88.0, 3.4, AlienArt.sound))) {
            world.lit(context, unit = 0.42).shape(circle(x * halfWidth, y, r))
        }
    }

    private fun drawGround(context: Art, halfWidth: Double, openness: Double) {
        fun ridge(p: Outline) {
            p.move(Point(-halfWidth, 136.0))
            p.addCurve(Point(halfWidth, 136.0), Point(-halfWidth * 0.45, 127.0), Point(halfWidth * 0.45, 127.0))
        }
        context.fill(outline { p ->
            ridge(p)
            p.addLine(Point(halfWidth, 150.0))
            p.addLine(Point(-halfWidth, 150.0))
            p.closeSubpath()
        }, LinearInk(listOf(rgb(0.055, 0.068, 0.088), rgb(0.012, 0.015, 0.020)), Point(0.0, 129.0), Point(0.0, 150.0)))
        context.stroke(outline { ridge(it) }, haze.opacity(0.6), 0.5)
        // The light from the gate falls on the ground.
        val wide = 3 + 13 * openness
        context.fill(outline { it.addLines(listOf(Point(-wide * 0.7, 131.0), Point(wide * 0.7, 131.0), Point(10 + wide * 1.3, 150.0), Point(-10 - wide * 1.3, 150.0))) },
            LinearInk(listOf(beam.opacity(0.22 + 0.45 * openness), beam.opacity(0.0)), Point(0.0, 131.0), Point(0.0, 150.0)))
    }

    /** Two slabs with light between them, which slide apart. */
    private fun drawGate(context: Art, openness: Double) {
        val gap = 0.35 + 11 * openness
        val light = rectangle(Box(-gap, 45.0, 2 * gap, 87.0))
        val glow = context.copy()
        glow.blur(3 + 4 * openness)
        glow.fill(light, beam.opacity(0.85))
        // White hot in the middle and at the ground, and deep green towards the top.
        val edge = rgb(0.60, 0.80, 0.22)
        val pale = rgb(0.95, 1.0, 0.82)
        context.fill(light, LinearInk(listOf(edge, pale, White, pale, edge), Point(-gap, 0.0), Point(gap, 0.0), listOf(0.0, 0.36, 0.5, 0.64, 1.0)))
        val shade = context.copy()
        shade.multiplies = true
        shade.fill(light, LinearInk(listOf(rgb(1 - 0.72 * openness, 1 - 0.52 * openness, 1 - 0.90 * openness), White), Point(0.0, 45.0), Point(0.0, 122.0)))
        for (side in listOf(-1, 1)) {
            val slab = outline { p ->
                p.addLines(listOf(Point(side * gap, 43.0), Point(side * (gap + 23), 45.5), Point(side * (gap + 26), 132.0), Point(side * gap, 132.0)))
                p.closeSubpath()
            }
            Lit(context, cold, beam, rgb(0.12, 0.14, 0.18), rgb(0.03, 0.035, 0.045), unit = 0.42).shape(slab)
        }
    }
}
