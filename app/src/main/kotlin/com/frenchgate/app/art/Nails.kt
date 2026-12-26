package com.frenchgate.app.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Color.Companion.White
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** A gate nailed shut, under an amber moon. At `openness` 1 the nails are out and its doors stand open. */
object NailedGateArt {
    private fun hex(value: Int) = rgb((value shr 16) / 255.0, (value shr 8 and 255) / 255.0, (value and 255) / 255.0)

    private val gold = hex(0xFFD23F)
    private val amber = hex(0xF59A23)
    private val blue = hex(0x0A5E9A)
    private val navy = hex(0x063B66)
    private val deep = hex(0x042B4C)
    private val pale = hex(0x5CD6EE)
    /** A tower's lit side and its shaded one. */
    private val outer = hex(0x7A2140) to hex(0x4F142F)
    private val inner = hex(0xA02C48) to hex(0x6B1C3A)

    // The scene is 234 units tall, centred on x = 180, with the ground at y = 206.
    fun draw(context: Art, size: Extent, openness: Double) {
        val c = context.copy()
        val scale = size.height / 234
        c.translateBy(size.width / 2, 0.0)
        c.scaleBy(scale, scale)
        c.translateBy(-180.0, 0.0)
        drawSky(c, halfWidth = size.width / scale / 2)
        for (x in listOf(66.0, 256.0)) drawTower(c, Box(x, 104.0, 38.0, 102.0), outer)
        for (x in listOf(100.0, 242.0)) c.fill(rectangle(Box(x, 132.0, 18.0, 10.0)), outer.first)
        c.fill(rectangle(Box(100.0, 140.0, 160.0, 66.0)), inner.second)
        c.fill(shape(t(180.0, 140.0), t(260.0, 140.0), t(260.0, 206.0), t(190.0, 206.0)), outer.second)
        for (x in listOf(112.0, 222.0)) drawTower(c, Box(x, 74.0, 26.0, 132.0), inner)
        drawGate(c, openness)
    }

    private fun shape(vararg spots: Pair<Double, Double>) = outline { p ->
        p.addLines(spots.map { Point(it.first, it.second) })
        p.closeSubpath()
    }

    private fun drawSky(context: Art, halfWidth: Double) {
        val left = 180 - halfWidth
        val right = 180 + halfWidth
        context.fill(rectangle(Box(left, 0.0, 2 * halfWidth, 234.0)), hex(0x1E0A19))
        val far = 2 * halfWidth + 100
        for (i in 0 until 16) {
            val angle = i * PI / 8
            context.fill(shape(t(180.0, 96.0), t(180 + far * cos(angle - 0.09), 96 + far * sin(angle - 0.09)), t(180 + far * cos(angle + 0.09), 96 + far * sin(angle + 0.09))), hex(0x2B0E22))
        }
        for (i in 0 until 34) {
            val r = 0.7 + i % 3 * 0.4
            context.fill(ellipse(Box(left + (i * 97 + 31) % 360 / 360.0 * 2 * halfWidth - r, (i * 41 + 13) % 96 - r, 2 * r, 2 * r)), White.opacity(0.6))
        }
        context.fill(ellipse(Box(100.0, 18.0, 160.0, 160.0)), hex(0xFFB52E))
        context.fill(outline { p ->
            p.path.addArc(Box(100.0, 18.0, 160.0, 160.0).rect(), -90f, 180f)
            p.addQuadCurve(Point(180.0, 18.0), Point(222.0, 98.0))
        }, hex(0xFF7A2B))
        for ((color, side, middle) in listOf(t(0x3A1228, 190.0, 180.0), t(0x260B1B, 206.0, 197.0))) {
            context.fill(outline { p ->
                p.move(Point(left, side))
                p.addQuadCurve(Point(right, side), Point(180.0, middle))
                p.addLine(Point(right, 234.0))
                p.addLine(Point(left, 234.0))
            }, hex(color))
        }
    }

    private fun drawTower(context: Art, r: Box, colors: Pair<Color, Color>) {
        val maxY = r.y + r.height
        val tooth = r.width * 0.22
        for (i in 0 until 3) context.fill(rectangle(Box(r.minX - 4 + i * (r.width + 8 - tooth) / 2, r.minY - 14, tooth, 16.0)), if (i < 1) colors.first else colors.second)
        context.fill(shape(t(r.minX - 4, r.minY), t(r.maxX + 4, r.minY), t(r.maxX + 4, r.minY + 12), t(r.maxX, r.minY + 20), t(r.maxX, maxY), t(r.minX, maxY), t(r.minX, r.minY + 20), t(r.minX - 4, r.minY + 12)), colors.first)
        context.fill(shape(t(r.midX, r.minY), t(r.maxX + 4, r.minY), t(r.maxX + 4, r.minY + 12), t(r.maxX, r.minY + 20), t(r.maxX, maxY), t(r.minX + r.width * 0.35, maxY)), colors.second)
        context.fill(outline { p ->
            p.move(Point(r.midX - 5, r.minY + 52))
            p.addLine(Point(r.midX - 5, r.minY + 36))
            p.addQuadCurve(Point(r.midX + 5, r.minY + 36), Point(r.midX, r.minY + 28))
            p.addLine(Point(r.midX + 5, r.minY + 52))
        }, gold)
    }

    /** Half of an arch around x = 180, on the left (-1) or the right (1). */
    private fun halfArch(side: Double, width: Double, top: Double) = outline { p ->
        p.move(Point(180.0, top))
        p.addQuadCurve(Point(180 + side * width, top + width), Point(180 + side * width, top))
        p.addLine(Point(180 + side * width, 206.0))
        p.addLine(Point(180.0, 206.0))
        p.closeSubpath()
    }

    private fun drawGate(context: Art, openness: Double) {
        context.fill(halfArch(-1.0, 44.0, 76.0), gold)
        context.fill(halfArch(1.0, 44.0, 76.0), amber)
        for (side in listOf(-1.0, 1.0)) {
            val leaf = halfArch(side, 33.0, 88.0)
            context.fill(leaf, LinearInk(listOf(amber, hex(0xFFEDB0)), Point(180.0, 88.0), Point(180.0, 206.0)))
            // Each door turns on its outer edge.
            val door = context.copy()
            door.translateBy(180 + side * 33, 0.0)
            door.scaleBy(1 - 0.8 * openness, 1.0)
            door.translateBy(-180 - side * 33, 0.0)
            door.fill(leaf, if (side < 0) blue else navy)
            door.clip(leaf)
            for (y in listOf(130.0, 176.0)) door.fill(rectangle(Box(147.0, y, 66.0, 4.0)), pale)
            door.fill(rectangle(Box(179.0, 88.0, 2.0, 118.0)), deep)
            door.fill(ellipse(Box(176 + side * 8, 152.0, 8.0, 8.0)), gold)
        }
        if (openness >= 1) return
        for ((x, angle) in listOf(t(140.0, -42.0), t(220.0, 42.0))) {
            val nail = context.copy()
            nail.opacity = 1 - openness
            nail.translateBy(x, 113.0)
            nail.rotate(angle)
            nail.translateBy(0.0, -70 * openness)
            nail.fill(shape(t(-3.0, 0.0), t(3.0, 0.0), t(1.6, 83.0), t(0.0, 91.0), t(-1.6, 83.0)), hex(0x0B5C94))
            nail.fill(shape(t(0.0, 0.0), t(3.0, 0.0), t(1.6, 83.0), t(0.0, 91.0)), deep)
            nail.fill(roundedRectangle(Box(-9.0, -6.0, 18.0, 7.0), 2.0), pale)
            nail.fill(roundedRectangle(Box(0.0, -6.0, 9.0, 7.0), 2.0), hex(0x1F8FC4))
        }
    }

    /** Light behind the characters, whose legs and outlines are nearly as dark as the night. Fills a 100 × 100 square. */
    fun drawGlow(context: Art) {
        val light = hex(0x7A2C4A)
        context.fill(ellipse(Box(0.0, 0.0, 100.0, 100.0)), RadialInk(listOf(light, light.opacity(0.75), light.opacity(0.0)), Point(50.0, 50.0), 50.0, listOf(0.0, 0.5, 1.0)))
    }
}

/** The mascot of Cat King: a cat with nothing special about it. While it is away, the cat mummy stands in. */
object PlainCatArt {
    fun drawSitting(context: Art, wake: Double, wisps: Double = 0.0, breath: Double = 0.0) {
        if (wake < 1) {
            val mummy = context.copy()
            mummy.opacity = 1 - max(wake, 0.0)
            mummy.translateBy(50.0, 99.0)
            mummy.rotate(1.2 * breath)
            mummy.picture("mummy", Box(-40.0, -80.0, 80.0, 80.0))
        }
        if (wake <= 0) return
        val cat = context.copy()
        cat.opacity = min(wake, 1.0)
        // One wisp rises from its head, and more when it is pleased.
        for ((i, spot) in listOf(t(76.0, 34.0, 26.0), t(90.0, 40.0, 20.0), t(62.0, 28.0, 18.0)).withIndex()) {
            if (i > 0 && wisps <= 0) break
            val wisp = cat.copy()
            wisp.opacity = min(wake, 1.0) * (if (i == 0) 1.0 else wisps)
            wisp.translateBy(spot.first, spot.second + 1.5 * breath * (if (i % 2 == 0) 1 else -1))
            wisp.scaleBy(if (i == 2) -1.0 else 1.0, 1 + 0.12 * wisps)
            wisp.picture("wisp", Box(-10.0, -spot.third, 20.0, spot.third))
        }
        cat.translateBy(46.0, 99.0)
        cat.scaleBy(1 - 0.006 * breath, 1 + 0.012 * breath)
        cat.picture("cat", Box(-42.0, -80.0, 84.0, 80.0))
    }

    /** Trots, a little up and a little down. */
    fun drawFlying(context: Art, beat: Double) {
        val cat = context.copy()
        cat.translateBy(50.0, 48 - 4 * beat)
        cat.rotate(-6 * beat)
        cat.picture("cat", Box(-48.0, -48.0, 96.0, 96.0))
    }
}
