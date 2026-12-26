package com.frenchgate.app.art

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** What moves in the scenes and around the hosts, drawn for a moment in seconds. */
object Living {
    private fun blinks(time: Double) = time % 3.7 > 3.55

    /** A host that breathes, blinks and reacts, standing at the bottom of its space. `lift` 0 to 1 is how far its arms are up. */
    fun drawHost(host: CastMember, context: Art, size: Extent, time: Double, mood: Mood, lift: Double) {
        val figure = inSquare(context, size)
        // Cheering hops, the ghost and a few others float, and everyone else just breathes.
        val hop = if (mood == Mood.HAPPY && host != CastMember.MASCOT && !host.isAlien) -5 * abs(sin(time * 5)) else 0.0
        figure.translateBy(0.0, hop + if (host.floats) 2.5 * sin(time * 1.8) - 2 else 0.0)
        CharacterArt.draw(host, figure, mood, lift = lift * (0.85 + 0.15 * sin(time * 10)), sway = sin(time * 1.6), blink = blinks(time))
    }

    /** The theme's mascot on the ground. */
    fun drawMascot(context: Art, size: Extent, time: Double, wake: Double, flame: Double) {
        val flicker = if (flame > 0) flame * (0.92 + 0.08 * sin(time * 17)) else 0.0
        Theme.look.mascot.drawSitting(inSquare(context, size), wake = wake, show = flicker, breath = sin(time * 1.6))
    }

    /** The largest square at the bottom of a space, 100 units wide. */
    fun inSquare(context: Art, size: Extent): Art {
        val side = min(size.width, size.height)
        return context.copy().apply {
            translateBy((size.width - side) / 2, size.height - side)
            scaleBy(side / 100, side / 100)
        }
    }

    /** On top of the home scene: twinkling stars, the mascot, or some bats, drones, gulls or small rays, passing now and then, and a guard while the gate is down. */
    fun drawScene(context: Art, size: Extent, time: Double, openness: Double) {
        if (Theme.look.isDark) twinkle(context, size, time)
        fly(context, size, time)
        if (ThemePack.current.scene == Scene.NailedGate) standByGate(context, size, time)
        if (openness < 0.5) guardGate(context, size, time)
    }

    private fun guardGate(context: Art, size: Extent, time: Double) {
        // The temple's guard stands right before the dark doors, where he shows best.
        // The Lord of Nails is as big as his gate, and sits beside it.
        val (tall, across) = when (ThemePack.current.scene) {
            Scene.Temple -> t(0.38, -0.19)
            Scene.NailedGate -> t(0.556, 0.214)
            else -> t(0.27, 0.10)
        }
        val side = size.height * tall
        val left = size.height * across
        val guard = context.copy()
        guard.translateBy(size.width / 2 + left, size.height * 0.955 - side)
        guard.scaleBy(side / 100, side / 100)
        CharacterArt.draw(ThemePack.current.guardian, guard, sway = sin(time * 1.6), blink = blinks(time))
    }

    /** The mascot of Cat King doesn't fly. It has always just been standing there. */
    private fun standByGate(context: Art, size: Extent, time: Double) {
        val side = size.height * 0.40
        val cat = context.copy()
        cat.translateBy(size.width / 2 - size.height * 0.78, size.height * 0.955 - side)
        cat.scaleBy(side / 100, side / 100)
        CharacterArt.draw(CastMember.MASCOT, cat, sway = sin(time * 1.6))
    }

    private fun twinkle(context: Art, size: Extent, time: Double) {
        for ((i, spot) in listOf(t(0.07, 0.16), t(0.16, 0.38), t(0.90, 0.12), t(0.82, 0.33), t(0.95, 0.46), t(0.23, 0.07)).withIndex()) {
            val glow = max(0.0, sin(time * 0.9 + i * 1.9)).pow(3)
            context.fill(star(Box(spot.first * size.width - 4 * glow, spot.second * size.height - 4 * glow, 8 * glow, 8 * glow)), Theme.text.opacity(glow))
        }
    }

    /** Crosses the sky in nine seconds, rests for nine, then comes back the other way. */
    private fun fly(context: Art, size: Extent, time: Double) {
        val lap = floor(time / 18).toLong()
        val part = (time / 18 - lap) * 2
        if (part >= 1) return
        if (lap % 3 == 2L || ThemePack.current.scene == Scene.NailedGate) return flock(context, size, time, part)
        val returning = lap % 2 != 0L
        val flyer = context.copy()
        flyer.translateBy(-45 + (size.width + 90) * (if (returning) 1 - part else part), size.height * (0.30 - 0.10 * sin(part * PI)) + 5 * sin(time * 1.7))
        flyer.scaleBy(if (returning) -0.62 else 0.62, 0.62)
        flyer.translateBy(-50.0, -50.0)
        Theme.look.mascot.drawFlying(flyer, beat = sin(time * 6))
    }

    private fun flock(context: Art, size: Extent, time: Double, part: Double) {
        for ((i, spot) in listOf(t(0.0, 0.20), t(0.09, 0.32), t(-0.08, 0.36), t(0.17, 0.16)).withIndex()) {
            val r = 6.0 + i % 2 * 2
            val x = (part * 1.4 - 0.2 + spot.first) * size.width
            val y = (spot.second + 0.05 * sin(time * 2 + i)) * size.height
            when (ThemePack.current.scene) {
                Scene.Temple, Scene.Passage -> {
                    // Gulls, gliding more than they flap.
                    val dip = 0.35 + 0.35 * sin(time * 5 + i)
                    val gull = outline { p ->
                        p.move(Point(x - r, y - r * dip))
                        p.addQuadCurve(Point(x, y), Point(x - r * 0.45, y - r * (0.3 + dip)))
                        p.addQuadCurve(Point(x + r, y - r * dip), Point(x + r * 0.45, y - r * (0.3 + dip)))
                    }
                    context.stroke(gull, Theme.ink.opacity(0.75), StrokeStyle(1.6, RoundCap, RoundJoin))
                }
                Scene.City -> {
                    val drone = context.copy()
                    drone.translateBy(x - 1.6 * r, y - 1.6 * r)
                    drone.scaleBy(0.032 * r, 0.032 * r)
                    CharacterArt.draw(CastMember.DRONE, drone, sway = sin(time * 9 + i))
                }
                Scene.Monolith -> {
                    val ray = context.copy()
                    ray.translateBy(x - 1.8 * r, y - 1.8 * r)
                    ray.scaleBy(0.036 * r, 0.036 * r)
                    Theme.look.mascot.drawFlying(ray, beat = sin(time * 3 + i))
                }
                is Scene.Castle, Scene.NailedGate -> context.fill(bat(Box(x - r, y - r, 2 * r, 2 * r), flap = sin(time * 13 + i)), if (ThemePack.current.scene == Scene.NailedGate) Theme.line else Theme.ink)
            }
        }
    }

    /** How far a session has come, with the mascot flying at the front. It beats only while it moves. */
    fun drawProgress(context: Art, size: Extent, done: Double, total: Double) {
        val track = Box(14.0, size.height / 2 + 8, size.width - 28, 4.0)
        val reach = track.width * (done / max(total, 1.0)).coerceIn(0.0, 1.0)
        context.fill(roundedRectangle(track, 2.0), Theme.line.opacity(0.3))
        context.fill(roundedRectangle(track.copy(width = reach), 2.0), Theme.good)
        val flyer = context.copy()
        flyer.translateBy(track.minX + reach, track.midY - 13)
        flyer.scaleBy(0.34, 0.34)
        flyer.translateBy(-52.0, -50.0)
        Theme.look.mascot.drawFlying(flyer, beat = cos(done * 4 * PI))
    }

    /** A handful of stars, or something fitting the host, thrown outwards once for a right answer. */
    fun drawBurst(context: Art, size: Extent, progress: Double, host: CastMember) {
        if (progress <= 0 || progress >= 1) return
        // The variation selector keeps these signs from turning into emoji.
        val sign = when (host) {
            CastMember.BARD, CastMember.DJ, CastMember.APOLLO -> "\u266A"
            CastMember.QUEEN, CastMember.IDOL, CastMember.APHRODITE -> "\u2665\uFE0E"
            CastMember.WEREWOLF -> "\u263E\uFE0E"
            else -> null
        }
        repeat(11) { i ->
            val angle = i / 11.0 * 2 * PI + 0.3
            val far = (if (i % 2 == 0) 1.0 else 0.65) * progress
            val r = (if (i % 3 == 0) 8.0 else 5.0) * (1 - progress)
            val spot = Point(size.width / 2 * (1 + cos(angle) * far), size.height / 2 * (1 + sin(angle) * far))
            val color = listOf(Theme.good, Theme.action, Theme.accent)[i % 3]
            val box = Box(spot.x - r, spot.y - r, 2 * r, 2 * r)
            when {
                sign != null -> context.text(sign, 2.6 * r, color, spot)
                host == CastMember.VAMPIRE -> context.fill(bat(box.insetBy(-r * 0.6, -r * 0.6), flap = cos(progress * 20)), color)
                else -> context.fill(star(box), color)
            }
        }
    }

    /** Four points, like the stars in an old map's margin. */
    internal fun star(r: Box) = outline { p ->
        p.move(Point(r.midX, r.minY))
        for (tip in listOf(Point(r.maxX, r.midY), Point(r.midX, r.maxY), Point(r.minX, r.midY), Point(r.midX, r.minY))) {
            p.addQuadCurve(tip, Point(r.midX, r.midY))
        }
    }

    /** `flap` runs from -1, wings down, to 1, wings up. */
    private fun bat(r: Box, flap: Double): Outline {
        fun at(x: Double, y: Double) = Point(r.midX + x * r.width / 2, r.midY + (y - flap * abs(x) * 0.55) * r.height / 2)
        return outline { p ->
            p.move(at(0.0, -0.12))
            p.addLine(at(0.12, -0.38))
            p.addLine(at(0.18, -0.1))
            p.addQuadCurve(at(1.0, -0.3), at(0.55, -0.55))
            p.addQuadCurve(at(0.62, 0.2), at(0.78, -0.12))
            p.addQuadCurve(at(0.28, 0.22), at(0.45, 0.0))
            p.addLine(at(0.0, 0.5))
            p.addLine(at(-0.28, 0.22))
            p.addQuadCurve(at(-0.62, 0.2), at(-0.45, 0.0))
            p.addQuadCurve(at(-1.0, -0.3), at(-0.78, -0.12))
            p.addQuadCurve(at(-0.18, -0.1), at(-0.55, -0.55))
            p.addLine(at(-0.12, -0.38))
            p.closeSubpath()
        }
    }
}

/** An ornament in all four corners, in the theme's style. */
object CornerArt {
    fun draw(context: Art, size: Extent, corner: Double, look: Look = Theme.look) {
        val ornament = when (look.frame) {
            Look.Frame.VINES -> vines
            Look.Frame.CIRCUITS -> circuits
            Look.Frame.MEANDER -> meander
            Look.Frame.ORBITS -> orbits
            Look.Frame.STROKES -> strokes
            Look.Frame.NAILS -> nails
        }
        for (right in listOf(false, true)) for (bottom in listOf(false, true)) {
            val c = context.copy()
            c.translateBy(if (right) size.width else 0.0, if (bottom) size.height else 0.0)
            c.scaleBy((if (right) -1 else 1) * corner / 100, (if (bottom) -1 else 1) * corner / 100)
            c.stroke(ornament, look.line, StrokeStyle(100 / when (look.frame) { Look.Frame.STROKES -> 26.0; Look.Frame.NAILS -> 34.0; else -> 48.0 }, RoundCap, RoundJoin))
        }
    }

    // Each is drawn in a 100 × 100 square for the top left. Its two arms mirror each other across the diagonal.

    private fun bothArms(p: Outline, arm: ((Double, Double) -> Point) -> Unit) {
        arm { x, y -> Point(x, y) }
        arm { x, y -> Point(y, x) }
    }

    /** Curling vines. */
    private val vines by lazy {
        outline { p ->
            bothArms(p) { at ->
                p.move(at(6.0, 6.0))
                p.addCurve(at(98.0, 5.0), at(34.0, -4.0), at(66.0, 14.0))
                curl(p, 36.0, 19.0, 12.0, -PI * 0.62, 1.4, at)
                curl(p, 68.0, 17.0, 7.5, -PI * 0.55, 1.25, at)
                // A leaf on the long arm.
                p.move(at(82.0, 8.0))
                p.addQuadCurve(at(93.0, 17.0), at(92.0, 8.0))
                p.addQuadCurve(at(82.0, 8.0), at(82.0, 16.0))
            }
            for ((x, y) in listOf(t(14.0, 9.5), t(14.0, 18.5), t(9.5, 14.0), t(18.5, 14.0))) p.addEllipse(Box(x - 3.4, y - 3.4, 6.8, 6.8))
        }
    }

    private fun curl(p: Outline, x: Double, y: Double, radius: Double, start: Double, turns: Double, at: (Double, Double) -> Point) {
        p.addLines(List(49) { i ->
            val along = i / 48.0
            val angle = start + along * turns * 2 * PI
            val r = radius * (1 - 0.82 * along)
            at(x + cos(angle) * r, y + sin(angle) * r)
        })
    }

    /** Printed circuit tracks. */
    private val circuits by lazy {
        outline { p ->
            bothArms(p) { at ->
                p.addLines(listOf(at(16.0, 4.0), at(98.0, 4.0)))
                p.addLines(listOf(at(20.0, 20.0), at(32.0, 13.0), at(70.0, 13.0), at(78.0, 21.0)))
                p.addLines(listOf(at(30.0, 30.0), at(48.0, 24.0), at(56.0, 24.0)))
                // Every track but the edge ends in a solder point.
                for (end in listOf(at(78.0, 21.0), at(56.0, 24.0))) p.addEllipse(Box(end.x - 3.4, end.y - 3.4, 6.8, 6.8))
            }
            p.addLines(listOf(Point(4.0, 16.0), Point(16.0, 4.0)))
        }
    }

    /** Quick strokes of a brush that cross. */
    private val strokes by lazy {
        outline { p ->
            bothArms(p) { at ->
                p.move(at(0.0, 8.0))
                p.addQuadCurve(at(94.0, 9.0), at(46.0, 6.0))
                p.move(at(18.0, 19.0))
                p.addQuadCurve(at(58.0, 19.0), at(38.0, 17.5))
            }
        }
    }

    /** Two nails that cross. */
    private val nails by lazy {
        outline { p ->
            bothArms(p) { at ->
                p.addLines(listOf(at(8.0, 6.0), at(96.0, 6.0)))
                p.addLines(listOf(at(8.0, 0.0), at(8.0, 12.0)))
                p.addLines(listOf(at(24.0, 20.0), at(62.0, 20.0)))
                p.addLines(listOf(at(24.0, 15.0), at(24.0, 25.0)))
            }
        }
    }

    /** The orbits of three planets, each open where its planet is. */
    private val orbits by lazy {
        outline { p ->
            for ((r, planet, size) in listOf(t(30.0, 62.0, 2.6), t(52.0, 24.0, 4.0), t(80.0, 48.0, 3.0))) {
                val gap = (size + 3) / r * 180 / PI
                for ((from, to) in listOf(t(4.0, planet - gap), t(planet + gap, 86.0))) {
                    p.path.addArc(Box(4 - r, 4 - r, 2 * r, 2 * r).rect(), from.toFloat(), (to - from).toFloat())
                }
                p.addEllipse(Box(4 + r * cos(planet * PI / 180) - size, 4 + r * sin(planet * PI / 180) - size, 2 * size, 2 * size))
            }
        }
    }

    /** A Greek key. */
    private val meander by lazy {
        outline { p ->
            bothArms(p) { at ->
                fun line(vararg spots: Pair<Double, Double>) = p.addLines(spots.map { at(it.first, it.second) })
                line(t(4.0, 4.0), t(98.0, 4.0))
                // Two turns of the key along each arm, starting from a square in the corner.
                for (x in listOf(36.0, 64.0)) line(t(x, 13.0), t(x + 20, 13.0), t(x + 20, 31.0), t(x + 7, 31.0), t(x + 7, 22.0), t(x + 13, 22.0))
                line(t(36.0, 13.0), t(36.0, 31.0))
                line(t(64.0, 13.0), t(64.0, 31.0), t(56.0, 31.0))
                line(t(84.0, 13.0), t(98.0, 13.0))
            }
            p.addRect(Box(13.0, 13.0, 15.0, 15.0))
        }
    }
}
