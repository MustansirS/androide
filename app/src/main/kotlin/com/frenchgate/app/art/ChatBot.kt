package com.frenchgate.app.art

import androidx.compose.ui.graphics.Color
import kotlin.math.atan2

/** The creature that flies past, leads the progress bar and sits in the widget. Used by the app and the widget. */
sealed interface Mascot {
    class Dragon(val palette: DragonArt.Palette) : Mascot
    class ChatBot(val palette: ChatBotArt.Palette) : Mascot
    data object Pegasus : Mascot
    class Ray(val palette: RayArt.Palette) : Mascot
    data object Robo : Mascot
    data object PlainCat : Mascot

    /** `wake` 0 is asleep, 1 sits up. `show` 0 to 1 is its party trick: fire, a hologram or rings of light. */
    fun drawSitting(context: Art, wake: Double, show: Double = 0.0, breath: Double = 0.0) = when (this) {
        is Dragon -> DragonArt.drawSitting(context, palette, wake = wake, flame = show, breath = breath)
        is ChatBot -> ChatBotArt.drawSitting(context, palette, wake = wake, hologram = show, breath = breath)
        Pegasus -> PegasusArt.drawSitting(context, wake = wake, sparkle = show, breath = breath)
        is Ray -> RayArt.drawSitting(context, palette, wake = wake, pulse = show, breath = breath)
        Robo -> RoboArt.drawSitting(context, wake = wake, spark = show, breath = breath)
        PlainCat -> PlainCatArt.drawSitting(context, wake = wake, wisps = show, breath = breath)
    }

    /** Facing right. `beat` runs from -1 to 1 and back as it moves. */
    fun drawFlying(context: Art, beat: Double) = when (this) {
        is Dragon -> DragonArt.drawFlying(context, palette, flap = beat)
        is ChatBot -> ChatBotArt.drawFlying(context, palette, beat = beat)
        Pegasus -> PegasusArt.drawFlying(context, beat = beat)
        is Ray -> RayArt.drawFlying(context, palette, beat = beat)
        Robo -> RoboArt.drawFlying(context, beat = beat)
        PlainCat -> PlainCatArt.drawFlying(context, beat = beat)
    }

    /** Where each "z" goes while it sleeps, and how big. */
    val snores
        get() = when (this) {
            is Dragon -> listOf(t(24.0, 60.0, 17.0), t(35.0, 45.0, 21.0), t(49.0, 28.0, 26.0))
            is ChatBot -> listOf(t(64.0, 50.0, 17.0), t(74.0, 35.0, 21.0), t(87.0, 18.0, 26.0))
            Pegasus -> listOf(t(80.0, 40.0, 15.0), t(87.0, 25.0, 19.0), t(92.0, 8.0, 23.0))
            is Ray -> listOf(t(57.0, 33.0, 13.0), t(64.0, 24.0, 15.0), t(71.0, 16.0, 17.0))
            Robo -> listOf(t(50.0, 20.0, 15.0), t(59.0, 11.0, 18.0), t(71.0, 3.0, 21.0))
            PlainCat -> listOf(t(24.0, 44.0, 13.0), t(17.0, 31.0, 15.0), t(13.0, 16.0, 18.0))
        }
}

/** A robot cat, because "chat" is French for cat. Drawn in a 100 × 100 square. */
object ChatBotArt {
    class Palette(val shell: Color, val shade: Color, val chest: Color, val screen: Color, val glow: Color, val plug: Color, val outline: Color)

    fun drawSitting(context: Art, palette: Palette, wake: Double, hologram: Double = 0.0, breath: Double = 0.0) {
        val c = Brush(c = context, palette = palette)
        fun mix(asleep: Double, awake: Double) = asleep + (awake - asleep) * wake
        // The tail lies round the body in its sleep, and curls up when awake.
        c.tail(listOf(Point(mix(84.0, 74.0), y = mix(80.0, 90.0)), Point(mix(97.0, 98.0), y = mix(90.0, 96.0)), Point(mix(70.0, 97.0), y = mix(101.0, 66.0)),
                Point(mix(56.0, 86.0 + 3.0 * breath), y = mix(94.0, 52.0))))
        val rx = mix(32.0, 21.0) + breath * 0.5
        val ry = mix(16.0, 24.0) + breath * 0.5
        val middle = Point(mix(62.0, 60.0), y = mix(80.0, 73.0))
        c.fill(ellipse(Box(x = middle.x - rx, y = middle.y - ry, width = 2.0 * rx, height = 2.0 * ry)), palette.shell)
        if (wake > 0.5) {
            // Chest plate, with a light that beats.
            c.fill(roundedRectangle(Box(x = 51.0, y = 64.0, width = 18.0, height = 19.0), cornerRadius = 6.0), palette.chest)
            c.spot(60.0, 72.0, 3.2 + 0.5 * breath, palette.plug)
        }
        for (x in listOf(mix(40.0, 50.0), mix(54.0, 70.0))) {
            c.fill(roundedRectangle(Box(x = x - 7.0, y = 88.0, width = 14.0, height = 8.5), cornerRadius = 4.2), palette.shade)
        }
        c.head(at = Point(mix(40.0, 58.0), y = mix(74.0, 37.0) + breath * 0.4), size = 1.0, isAwake = wake > 0.5, isHappy = hologram > 0.7)
        if (hologram > 0.0) { c.fish(at = Point(17.0, y = 58.0 + 2.0 * breath), size = hologram) }
    }

    fun drawFlying(context: Art, palette: Palette, beat: Double) {
        val c = Brush(c = context, palette = palette)
        val bob = beat * 1.6
        // Light trails, then the board and its glow.
        for ((y, length) in listOf(t(76.0, 24.0), t(82.0, 34.0), t(88.0, 18.0))) {
            c.c.stroke(outline { it.move(to = Point(16.0, y = y)); it.addLine(to = Point(16.0 - length * (0.8 + 0.2 * beat), y = y)) },
                       with = LinearInk(colors = listOf(palette.plug, palette.plug.opacity(0.0)), startPoint = Point(16.0, y = y), endPoint = Point(16.0 - length, y = y)),
                       style = StrokeStyle(lineWidth = 2.4, lineCap = RoundCap))
        }
        c.c.fill(ellipse(Box(x = 20.0, y = 85.0, width = 62.0, height = 10.0 + beat)), with = palette.glow.opacity(0.4))
        c.tail(listOf(Point(34.0, y = 66.0 + bob), Point(16.0, y = 72.0 + bob), Point(20.0, y = 44.0), Point(6.0, y = 42.0 + 5.0 * beat)))
        c.fill(ellipse(Box(x = 28.0, y = 48.0 + bob, width = 42.0, height = 26.0)), palette.shell)
        for (x in listOf(38.0, 62.0)) { c.fill(roundedRectangle(Box(x = x - 6.0, y = 66.0 + bob, width = 12.0, height = 13.0 - bob), cornerRadius = 4.0), palette.shade) }
        val board = outline { p ->
            p.move(to = Point(10.0, y = 74.0))
            p.addQuadCurve(to = Point(20.0, y = 85.0), control = Point(11.0, y = 85.0))
            p.addLine(to = Point(82.0, y = 85.0))
            p.addQuadCurve(to = Point(96.0, y = 71.0), control = Point(94.0, y = 84.0))
            p.addQuadCurve(to = Point(80.0, y = 78.0), control = Point(89.0, y = 78.0))
            p.addLine(to = Point(22.0, y = 78.0))
            p.addQuadCurve(to = Point(10.0, y = 74.0), control = Point(14.0, y = 78.0))
        }
        c.fill(board, palette.plug)
        c.head(at = Point(66.0, y = 38.0 + bob), size = 0.9, isAwake = true, isHappy = true)
    }

    private class Brush(val c: Art, val palette: Palette) {
        fun fill(path: Outline, color: Color) {
            c.stroke(path, with = palette.outline, style = StrokeStyle(lineWidth = 2.4, lineJoin = RoundJoin))
            c.fill(path, with = color)
        }

        fun spot(x: Double, y: Double, r: Double, color: Color) = c.fill(ellipse(Box(x - r, y - r, 2 * r, 2 * r)), with = color)

        // A cable that ends in a plug.
        fun tail(p: List<Point>) {
            val cable = outline { it.move(to = p[0]); it.addCurve(to = p[3], control1 = p[1], control2 = p[2]) }
            fill(cable.strokedPath(StrokeStyle(lineWidth = 4.4, lineCap = RoundCap)), palette.shade)
            val end = c.copy()
            end.translateBy(x = p[3].x, y = p[3].y)
            end.rotate(Math.toDegrees(atan2(p[3].y - p[2].y, p[3].x - p[2].x)))
            val tip = Brush(c = end, palette = palette)
            for (y in listOf(-2.4, 2.4)) { tip.fill(rectangle(Box(x = 5.0, y = y - 0.8, width = 5.0, height = 1.6)), palette.chest) }
            tip.fill(roundedRectangle(Box(x = -2.0, y = -4.6, width = 8.0, height = 9.2), cornerRadius = 2.4), palette.plug)
        }

        fun head(at: Point, size: Double, isAwake: Boolean, isHappy: Boolean) {
            val place = c.copy()
            place.translateBy(x = at.x, y = at.y)
            place.scaleBy(x = size, y = size)
            val b = Brush(c = place, palette = palette)
            for (s in listOf(-1.0, 1.0)) {
                b.fill(outline { p ->
                    p.move(to = Point(s * 23.0, y = -6.0)); p.addLine(to = Point(s * 21.0, y = -31.0)); p.addLine(to = Point(s * 4.0, y = -16.0)); p.closeSubpath()
                }, palette.shell)
                place.fill(outline { p ->
                    p.move(to = Point(s * 19.5, y = -12.0)); p.addLine(to = Point(s * 18.4, y = -24.0)); p.addLine(to = Point(s * 10.0, y = -16.0)); p.closeSubpath()
                }, with = palette.plug)
            }
            b.fill(roundedRectangle(Box(x = -26.0, y = -18.0, width = 52.0, height = 37.0), cornerRadius = 14.0), palette.shell)
            val screen = roundedRectangle(Box(x = -20.5, y = -12.0, width = 41.0, height = 25.5), cornerRadius = 9.0)
            place.fill(screen, with = palette.screen)
            fun line(points: List<Pair<Double, Double>>, width: Double) {
                place.stroke(outline { it.addLines(points.map { Point(it.first, y = it.second) }) }, with = palette.glow,
                             style = StrokeStyle(lineWidth = width, lineCap = RoundCap, lineJoin = RoundJoin))
            }
            for (x in listOf(-10.0, 10.0)) {
                if (!isAwake) { line(listOf(t(x - 4.0, -0.5), t(x, 1.6), t(x + 4.0, -0.5)), 2.2) }
                else if (isHappy) { line(listOf(t(x - 4.0, 0.0), t(x, -4.4), t(x + 4.0, 0.0)), 2.6) }
                else { line(listOf(t(x, -4.0), t(x, 1.0)), 5.0) }
            }
            // A cat's mouth, like a small w.
            line(listOf(t(-4.6, 5.4), t(-2.3, 7.8), t(0.0, 5.4), t(2.3, 7.8), t(4.6, 5.4)), 1.8)
            for (s in listOf(-1.0, 1.0)) {
                for (y in listOf(0.0, 5.0)) {
                    place.stroke(outline { it.move(to = Point(s * 24.0, y = 4.0 + y)); it.addLine(to = Point(s * 32.0, y = 2.5 + y * 1.5)) },
                                 with = palette.glow, style = StrokeStyle(lineWidth = 1.4, lineCap = RoundCap))
                }
            }
        }

        // The hologram: a fish in a cone of light.
        fun fish(at: Point, size: Double) {
            val beam = outline { p ->
                p.addLines(listOf(Point(53.0, y = 72.0), Point(at.x - 11.0 * size, y = at.y - 8.0 * size), Point(at.x + 6.0, y = at.y + 11.0 * size)))
                p.closeSubpath()
            }
            c.fill(beam, with = LinearInk(colors = listOf(palette.glow.opacity(0.45), palette.glow.opacity(0.06)),
                                               startPoint = Point(53.0, y = 72.0), endPoint = at))
            val place = c.copy()
            place.translateBy(x = at.x, y = at.y)
            place.scaleBy(x = size, y = size)
            val shape = outline { p ->
                p.move(to = Point(-13.0, y = 0.0))
                p.addQuadCurve(to = Point(6.0, y = 0.0), control = Point(-4.0, y = -11.0))
                p.addLine(to = Point(13.0, y = -6.0))
                p.addLine(to = Point(13.0, y = 6.0))
                p.addLine(to = Point(6.0, y = 0.0))
                p.addQuadCurve(to = Point(-13.0, y = 0.0), control = Point(-4.0, y = 11.0))
            }
            place.fill(shape, with = palette.glow.opacity(0.3))
            place.stroke(shape, with = palette.glow, style = StrokeStyle(lineWidth = 1.7, lineJoin = RoundJoin))
            place.fill(ellipse(Box(x = -8.4, y = -2.6, width = 2.8, height = 2.8)), with = palette.glow)
        }
    }
}
