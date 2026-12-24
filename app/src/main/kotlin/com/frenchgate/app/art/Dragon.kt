package com.frenchgate.app.art

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * The dragon, drawn in a 100 × 100 square. Used by the app and the widget.
 * Bodies are ribbons: a curve from tail to neck with half its thickness, `z`, at each point.
 */
object DragonArt {
    class Palette(val body: Color, val belly: Color, val wing: Color, val bone: Color, val eye: Color, val flame: Color, val flameCore: Color, val outline: Color)

    // Sitting and sleeping

    private val asleep = listOf(
        V3(6.0, 82.0, 0.4), V3(16.0, 92.0, 1.8), V3(40.0, 95.0, 3.0), V3(68.0, 95.0, 4.5), V3(89.0, 88.0, 6.5), V3(88.0, 73.0, 9.5),
        V3(72.0, 71.0, 14.0), V3(55.0, 73.0, 13.5), V3(43.0, 75.0, 10.0), V3(36.0, 78.0, 7.5), V3(31.0, 80.0, 5.6), V3(27.0, 82.0, 4.8),
    )
    private val awake = listOf(
        V3(12.0, 82.0, 0.4), V3(20.0, 92.0, 1.8), V3(42.0, 96.0, 3.0), V3(68.0, 96.0, 4.5), V3(87.0, 90.0, 6.5), V3(84.0, 77.0, 10.0),
        V3(71.0, 69.0, 12.0), V3(59.0, 58.0, 11.0), V3(52.0, 45.0, 8.0), V3(53.0, 33.0, 6.0), V3(52.0, 23.0, 5.0), V3(45.0, 17.0, 4.6),
    )
    // Shoulder, wrist, four finger tips, and where the skin meets the back.
    private val foldedWing = listOf(V2(53.0, 66.0), V2(60.0, 49.0), V2(99.0, 62.0), V2(94.0, 72.0), V2(85.0, 78.0), V2(74.0, 80.0), V2(62.0, 76.0))
    private val raisedWing = listOf(V2(61.0, 53.0), V2(70.0, 14.0), V2(98.0, 12.0), V2(99.0, 33.0), V2(95.0, 50.0), V2(86.0, 63.0), V2(73.0, 64.0))

    // `wake` 0 is curled up asleep, 1 sits up. `flame` 0 to 1 is the length of its breath.
    fun drawSitting(context: Art, palette: Palette, wake: Double, flame: Double = 0.0, breath: Double = 0.0) {
        val joints = asleep.zip(awake) { a, b -> a + (b - a) * wake }.toMutableList()
        for (i in 5..8) joints[i] = joints[i].copy(z = joints[i].z + breath * 0.7)
        val wing = foldedWing.zip(raisedWing) { a, b -> a + (b - a) * wake }
        val spine = Ribbon(joints)

        if (wake >= 0.5) { drawWing(context, wing, palette) }
        for (path in spine.spikes(from = 0.47, to = 0.97, count = 12, side = 1.0)) { fill(context, path, palette.bone, palette) }
        fill(context, tailTip(spine), palette.bone, palette)
        fill(context, spine.path, palette.body, palette)

        // The front leg reaches down as the dragon sits up.
        val shoulder = joints[7]
        val foot = V2(44.0 + 1.0 * wake, 90.0)
        val leg = Ribbon(listOf(V3(shoulder.x - 2.0, shoulder.y + 4.0, 6.0), V3(shoulder.x - 9.0 * wake - 3.0, (shoulder.y + foot.y) / 2.0, 3.6),
                          V3(foot.x, foot.y - 3.0, 2.8), V3(foot.x - 7.0, foot.y + 0.5, 2.0)))
        if (wake > 0.3) { fill(context, leg.path, palette.body, palette) }
        // Haunch and hind foot.
        fill(context, Ribbon(listOf(V3(76.0, 74.0, 9.0), V3(70.0, 82.0, 7.5), V3(66.0, 89.0, 3.6), V3(57.0, 90.5, 2.2))).path, palette.body, palette)
        val chest = context.copy()
        chest.clip(to = spine.path)
        for (along in steps(0.60, 0.95, 0.035)) {
            val (p, n, w) = spine.at(along)
            chest.stroke(outline { it.move(to = point(p - n * w)); it.addLine(to = point(p - n * w * 0.35)) },
                         with = palette.belly, style = StrokeStyle(lineWidth = 1.6, lineCap = RoundCap))
        }
        // Folded over its back while it sleeps.
        if (wake < 0.5) { drawWing(context, wing, palette) }
        val neck = joints[11]
        drawHead(context, at = V2(neck.x, neck.y), angle = 4.0 - 8.0 * wake, isAwake = wake > 0.5, flame = flame, palette)
    }
    // Flying, facing right

    // `flap` runs from -1, wings down, to 1, wings up.
    fun drawFlying(context: Art, palette: Palette, flap: Double, flame: Double = 0.0) {
        val bob = -flap * 2.0
        val joints = listOf(
            V3(2.0, 62.0, 0.4), V3(12.0, 66.0 - bob, 1.4), V3(25.0, 62.0, 2.4), V3(38.0, 56.0 + bob, 4.4), V3(51.0, 53.0 + bob, 6.2),
            V3(62.0, 50.0 + bob, 5.4), V3(70.0, 43.0 + bob, 3.6), V3(75.0, 36.0 + bob, 3.0), V3(81.0, 32.0 + bob, 3.0),
        )
        val spine = Ribbon(joints)
        val lift = flap * 0.8 + 0.2
        fun wing(x: Double, size: Double): List<V2> {
            val shape = listOf(V2(5.0, 0.0), V2(4.0, -27.0), V2(-24.0, -44.0), V2(-35.0, -27.0), V2(-34.0, -11.0), V2(-23.0, -1.0), V2(-9.0, 2.0))
            return shape.map { V2(x + it.x * size, 48.0 + bob + it.y * size * lift + (if (it.x < 0.0) -abs(it.x) * 0.12 else 0.0)) }
        }
        val far = context.copy()
        far.opacity = 0.65
        drawWing(far, wing(61.0, 0.85), palette)
        for (path in spine.spikes(from = 0.12, to = 0.95, count = 12, side = -1.0)) { fill(context, path, palette.bone, palette) }
        fill(context, tailTip(spine), palette.bone, palette)
        fill(context, Ribbon(listOf(V3(46.0, 57.0 + bob, 4.0), V3(38.0, 64.0 + bob, 2.4), V3(31.0, 66.0 + bob, 1.0))).path, palette.body, palette)
        fill(context, spine.path, palette.body, palette)
        drawWing(context, wing(55.0, 1.0), palette)
        val head = context.copy()
        head.translateBy(x = 81.0, y = 32.0 + bob)
        head.scaleBy(x = -0.78, y = 0.78)
        drawHead(head, at = V2(0.0, 0.0), angle = -4.0, isAwake = true, flame = flame, palette)
    }

    // Parts

    private fun drawWing(context: Art, w: List<V2>, palette: Palette) {
        val skin = outline { p ->
            p.move(to = point(w[0]))
            p.addQuadCurve(to = point(w[1]), control = point((w[0] + w[1]) / 2.0 + V2(-4.0, 0.0)))
            p.addQuadCurve(to = point(w[2]), control = point((w[1] + w[2]) / 2.0 + (w[1] - w[0]) * 0.12))
            // The edge between two fingers is pulled in towards the wrist.
            for (i in 3 until w.size) { p.addQuadCurve(to = point(w[i]), control = point((w[i - 1] + w[i]) / 2.0 * 0.72 + w[1] * 0.28)) }
            p.closeSubpath()
        }
        fill(context, skin, palette.wing, palette)
        val bones = Outline()
        bones.move(to = point(w[0]))
        bones.addQuadCurve(to = point(w[1]), control = point((w[0] + w[1]) / 2.0 + V2(-4.0, 0.0)))
        for (i in 2 until w.size - 1) {
            bones.move(to = point(w[1]))
            bones.addQuadCurve(to = point(w[i]), control = point((w[1] + w[i]) / 2.0 + (w[1] - w[0]) * 0.12))
        }
        context.stroke(bones, with = palette.bone, style = StrokeStyle(lineWidth = 1.7, lineCap = RoundCap, lineJoin = RoundJoin))
    }

    // Drawn facing left with the neck at the origin.
    private fun drawHead(
        context: Art, at: V2, angle: Double, isAwake: Boolean, flame: Double, palette: Palette,
    ) {
        val c = context.copy()
        c.translateBy(x = at.x, y = at.y)
        c.rotate(angle)
        for (horn in listOf(Ribbon(listOf(V3(-3.0, -4.0, 2.0), V3(5.0, -9.0, 1.5), V3(15.0, -10.0, 0.2))), Ribbon(listOf(V3(1.0, -1.0, 1.8), V3(8.0, -3.0, 1.2), V3(15.0, -1.0, 0.2))))) {
            fill(c, horn.path, palette.bone, palette)
        }
        val open = if (flame > 0.0) 1.0 else 0.0
        if (flame > 0.0) {
            for ((size, color) in listOf(t(1.0, palette.flame), t(0.58, palette.flameCore))) {
                val l = 27.0 * flame * size
                val h = 7.5 * flame * size
                c.fill(outline { p ->
                    p.move(to = Point(-17.0, y = 3.0))
                    p.addCurve(to = Point(-18.0 - l, y = 1.0), control1 = Point(-20.0 - l * 0.3, y = 3.0 - h), control2 = Point(-18.0 - l * 0.7, y = 4.0 - h * 0.6))
                    p.addQuadCurve(to = Point(-18.0 - l * 0.62, y = 5.0), control = Point(-18.0 - l * 0.75, y = 2.5))
                    p.addQuadCurve(to = Point(-18.0 - l * 0.72, y = 4.0 + h), control = Point(-18.0 - l * 0.55, y = 6.0 + h * 0.4))
                    p.addCurve(to = Point(-17.0, y = 3.0), control1 = Point(-18.0 - l * 0.4, y = 4.0 + h * 1.1), control2 = Point(-19.0, y = 7.0))
                }, with = color)
            }
        }
        val jaw = outline { p ->
            p.move(to = Point(1.0, y = 1.0))
            p.addLine(to = Point(-14.0, y = 2.5 + 3.5 * open))
            p.addQuadCurve(to = Point(-12.0, y = 5.0 + 3.0 * open), control = Point(-15.5, y = 4.5 + 3.5 * open))
            p.addQuadCurve(to = Point(2.0, y = 5.0), control = Point(-4.0, y = 7.0 + open))
            p.closeSubpath()
        }
        fill(c, jaw, palette.body, palette)
        val skull = outline { p ->
            p.move(to = Point(3.0, y = 3.0))
            p.addQuadCurve(to = Point(-4.0, y = -6.5), control = Point(4.0, y = -5.0))
            p.addQuadCurve(to = Point(-10.0, y = -3.0), control = Point(-8.0, y = -6.5))
            p.addQuadCurve(to = Point(-16.0, y = -3.0), control = Point(-13.0, y = -1.5))
            p.addQuadCurve(to = Point(-18.5, y = 1.5), control = Point(-19.5, y = -3.0))
            p.addQuadCurve(to = Point(-6.0, y = 2.5), control = Point(-12.0, y = 3.5))
            p.closeSubpath()
        }
        fill(c, skull, palette.body, palette)
        val eye = if (isAwake) outline { p ->
                p.move(to = Point(-8.6, y = -1.2))
                p.addQuadCurve(to = Point(-3.6, y = -3.2), control = Point(-6.4, y = -4.0))
                p.addQuadCurve(to = Point(-8.6, y = -1.2), control = Point(-4.8, y = -0.4))
            } else outline { p ->
                p.move(to = Point(-8.4, y = -1.8))
                p.addQuadCurve(to = Point(-3.4, y = -1.8), control = Point(-6.0, y = 0.6))
            }.strokedPath(StrokeStyle(lineWidth = 1.1, lineCap = RoundCap))
        c.fill(eye, with = if (isAwake) palette.eye else Theme.ink)
    }

    private fun tailTip(spine: Ribbon): Outline {
        val (p) = spine.at(0.0)
        val d = spine.direction(0)
        val n = V2(-d.y, d.x)
        return outline { path ->
            path.move(to = point(p - d * 6.0))
            path.addQuadCurve(to = point(p + d * 2.0 + n * 4.0), control = point(p - d * 0.5 + n * 1.5))
            path.addLine(to = point(p + d * 1.2))
            path.addLine(to = point(p + d * 2.0 - n * 4.0))
            path.addQuadCurve(to = point(p - d * 6.0), control = point(p - d * 0.5 - n * 1.5))
        }
    }

    private fun fill(context: Art, path: Outline, color: Color, palette: Palette) {
        context.stroke(path, with = palette.outline, style = StrokeStyle(lineWidth = 1.6, lineJoin = RoundJoin))
        context.fill(path, with = color)
    }

    internal fun point(p: V2) = Point(p.x, p.y)
}

/** A smooth band through the given joints. */
private class Ribbon(joints: List<V3>) {
    private val samples = (0 until joints.size - 1).flatMap { i ->
        val a = joints[max(i - 1, 0)]
        val b = joints[i]
        val c = joints[i + 1]
        val d = joints[min(i + 2, joints.size - 1)]
        List(12) { step ->
            val t = step / 12.0
            (b * 2.0 + (c - a) * t + (a * 2.0 - b * 5.0 + c * 4.0 - d) * (t * t) + (b * 3.0 - a - c * 3.0 + d) * (t * t * t)) * 0.5
        }
    } + joints.last()

    /** Centre, sideways direction and half thickness. */
    data class Slice(val middle: V2, val sideways: V2, val half: Double)

    fun direction(i: Int): V2 {
        val a = samples[max(i - 1, 0)]
        val b = samples[min(i + 1, samples.size - 1)]
        val length = hypot(b.x - a.x, b.y - a.y)
        return if (length > 0) V2(b.x - a.x, b.y - a.y) / length else V2(1.0, 0.0)
    }

    /** `t` of the way along. */
    fun at(t: Double) = slice((t * (samples.size - 1)).toInt())

    private fun slice(i: Int): Slice {
        val d = direction(i)
        val s = samples[i]
        return Slice(V2(s.x, s.y), V2(-d.y, d.x), max(s.z, 0.0))
    }

    val path: Outline by lazy {
        val sides = samples.indices.map(::slice)
        val band = outline { p ->
            p.addLines(sides.map { DragonArt.point(it.middle + it.sideways * it.half) } + sides.reversed().map { DragonArt.point(it.middle - it.sideways * it.half) })
            p.closeSubpath()
        }
        // Rounded at both ends.
        listOf(sides.first(), sides.last()).fold(band) { path, (middle, _, half) ->
            path.union(ellipse(Box(middle.x - half, middle.y - half, 2 * half, 2 * half)))
        }
    }

    fun spikes(from: Double, to: Double, count: Int, side: Double): List<Outline> = List(count) { i ->
        val (p, n, w) = at(from + (to - from) * i / (count - 1))
        val d = V2(n.y, -n.x)
        val base = p + n * side * (w - 0.8)
        val size = 1.6 + w * 0.32
        outline { path ->
            path.move(DragonArt.point(base - d * size * 0.7))
            path.addLine(DragonArt.point(base + n * side * size * 1.25 - d * size * 0.6))
            path.addLine(DragonArt.point(base + d * size * 0.7))
            path.closeSubpath()
        }
    }
}
