package com.frenchgate.app.art

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Lines pulled with a brush, for the Transhumans theme: they swell, thin and waver, the same way every time. */
object InkBrush {
    val ink = rgb(0.078, 0.071, 0.063)
    val paper = rgb(0.965, 0.949, 0.914)
    val hot = rgb(0.957, 0.349, 0.227)
    val sunny = rgb(1.0, 0.788, 0.157)

    /** "Random" numbers that depend only on the seed. */
    private fun wobble(seed: Int) = Seeded(seed * 7919L + 13).also { it.next(0.0, 1.0) }

    fun line(x1: Double, y1: Double, x2: Double, y2: Double, width: Double, seed: Int): Outline {
        val wobble = wobble(seed)
        val dx = x2 - x1
        val dy = y2 - y1
        val length = max(hypot(dx, dy), 0.01)
        val count = max(3, (length / 7).toInt())
        val up = mutableListOf<Point>()
        val down = mutableListOf<Point>()
        for (i in 0..count) {
            val along = i / count.toDouble()
            val end = if (i == 0 || i == count) 0.55 else 1.0
            val drift = wobble.next(-0.22, 0.22) * min(width, 1.6)
            val half = width / 2 * end * wobble.next(0.75, 1.2)
            val x = x1 + dx * along - dy / length * drift
            val y = y1 + dy * along + dx / length * drift
            up += Point(x - dy / length * half, y + dx / length * half)
            down += Point(x + dy / length * half, y - dx / length * half)
        }
        return outline {
            it.addLines(up + down.reversed())
            it.closeSubpath()
        }
    }

    private fun corners(box: Box) = listOf(t(box.minX, box.minY), t(box.maxX, box.minY), t(box.maxX, box.maxY), t(box.minX, box.maxY))

    /** The four edges of a box, each a stroke that runs a little past the corners. */
    fun box(box: Box, width: Double, seed: Int): List<Outline> = List(4) { i ->
        val (a, b) = corners(box).let { it[i] to it[(i + 1) % 4] }
        val length = max(hypot(b.first - a.first, b.second - a.second), 0.01)
        val x = (b.first - a.first) / length * width * 0.35
        val y = (b.second - a.second) / length * width * 0.35
        line(a.first - x, a.second - y, b.first + x, b.second + y, width, seed + i)
    }

    /** The outline of a box with edges that waver, as if drawn freehand. `unit` is the size of one point on the screen. */
    fun plate(width: Double, height: Double, unit: Double): List<Point> {
        val wobble = wobble((width / unit).toInt())
        val corners = corners(Box(0.0, 0.0, width, height))
        return (0..3).flatMap { i ->
            val (a, b) = corners[i] to corners[(i + 1) % 4]
            val count = max(2, (max(abs(b.first - a.first), abs(b.second - a.second)) / (24 * unit)).toInt())
            List(count) { step ->
                val along = step / count.toDouble()
                // Always inwards, so that nothing is cut off.
                val drift = wobble.next(0.0, 1.8) * unit
                Point(a.first + (b.first - a.first) * along + (if (i == 3) drift else if (i == 1) -drift else 0.0),
                    a.second + (b.second - a.second) * along + (if (i == 0) drift else if (i == 2) -drift else 0.0))
            }
        }
    }
}

/** The mascot of Transhumans: a robot that never stops leaping. While it is away, someone reads in an armchair. */
object RoboArt {
    fun drawSitting(context: Art, wake: Double, spark: Double = 0.0, breath: Double = 0.0) {
        if (wake < 1) {
            val reader = context.copy()
            reader.opacity = 1 - max(wake, 0.0)
            reader.translateBy(48.0, 99.0)
            reader.scaleBy(1 - 0.006 * breath, 1 + 0.010 * breath)
            reader.picture("armchair", Box(-44.0, -78.0, 88.0, 78.0))
        }
        if (wake <= 0) return
        val robot = context.copy()
        robot.opacity = min(wake, 1.0)
        if (spark > 0) {
            for (i in 0 until 9) {
                val angle = i / 9.0 * 2 * PI + 0.35
                val near = 42.0
                val far = near + 9 * spark * (0.85 + 0.15 * breath * (if (i % 2 == 0) 1 else -1))
                robot.fill(InkBrush.line(50 + cos(angle) * near, 50 + sin(angle) * near, 50 + cos(angle) * far, 50 + sin(angle) * far, width = 2.2, seed = 40 + i), InkBrush.ink)
            }
        }
        // It drops in from above as it wakes.
        robot.translateBy(50.0, 50 - 18 * (1 - wake) + 1.6 * breath)
        robot.rotate(1.5 * breath - 4 * spark)
        robot.picture("robo", Box(-45.0, -46.0, 90.0, 92.0))
    }

    fun drawFlying(context: Art, beat: Double) {
        val robot = context.copy()
        robot.translateBy(50.0, 48 - 4 * beat)
        robot.rotate(-6 * beat)
        robot.picture("robo", Box(-50.0, -50.0, 100.0, 100.0))
    }
}
