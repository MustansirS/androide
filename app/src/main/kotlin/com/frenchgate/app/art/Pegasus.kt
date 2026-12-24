package com.frenchgate.app.art

import kotlin.math.max
import kotlin.math.min

/** The mascot of Greek Myths. While Pegasus is away, Athena's owl dozes in its place. */
object PegasusArt {
    fun drawSitting(context: Art, wake: Double, sparkle: Double = 0.0, breath: Double = 0.0) {
        if (wake < 1.0) {
            val owl = context.copy()
            owl.opacity = 1.0 - max(wake, 0.0)
            owl.translateBy(x = 50.0, y = 99.0)
            owl.scaleBy(x = 1.0 - 0.008 * breath, y = 1.0 + 0.015 * breath)
            owl.picture("owl", Box(x = -40.0, y = -72.0, width = 80.0, height = 72.0))
        }
        if (!(wake > 0.0)) return 
        val horse = context.copy()
        horse.opacity = min(wake, 1.0)
        for ((i, spot) in listOf(t(10.0, 62.0, 6.0), t(22.0, 80.0, 4.5), t(6.0, 34.0, 4.0), t(90.0, 72.0, 5.0), t(82.0, 90.0, 4.0), t(94.0, 12.0, 4.5)).withIndex()) {
            if (sparkle <= 0) break
            val r = spot.third * sparkle * (0.8 + 0.2 * breath * (if (i % 2 == 0) 1.0 else -1.0))
            horse.fill(star(spot.first, spot.second, r), with = rgb(0.93, 0.68, 0.22))
        }
        // It lands from the upper left as it wakes.
        horse.translateBy(x = 50.0 - 14.0 * (1.0 - wake), y = 50.0 - 14.0 * (1.0 - wake) + 1.2 * breath)
        horse.rotate(1.2 * breath - 5.0 * sparkle)
        horse.picture("pegasus", Box(x = -45.0, y = -47.0, width = 90.0, height = 94.0))
    }

    // Gallops through the air: up on its hind legs, then down.
    fun drawFlying(context: Art, beat: Double) {
        val horse = context.copy()
        horse.translateBy(x = 50.0, y = 48.0 - 4.0 * beat)
        horse.rotate(-7.0 * beat)
        horse.picture("pegasus", Box(x = -50.0, y = -52.0, width = 100.0, height = 104.0))
    }

    private fun star(x: Double, y: Double, r: Double): Outline {
        return outline { p ->
            val middle = Point(x, y = y)
            p.move(to = Point(x, y = y - r))
            for (tip in listOf(Point(x + r, y = y), Point(x, y = y + r), Point(x - r, y = y), Point(x, y = y - r))) {
                p.addQuadCurve(to = tip, control = middle)
            }
        }
    }
}
