package com.frenchgate.app.art

import android.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Color.Companion.White

/**
 * A dark body that shows only where light falls on it. All the shading in the Eclipse theme comes from here.
 * The app and the widget draw with it.
 */
class Lit(
    private val c: Art,
    /** The main light, and a weaker one from the other side. */
    private val light: Color, private val back: Color,
    /** The body itself, from the lit end to the dark one. */
    private val body: Color, private val deep: Color,
    /** 0 is out, 1 is normal, and more is a flare. */
    private val power: Double = 1.0,
    /** 1 if the light comes from the upper left, -1 from the upper right. */
    private val from: Double = 1.0,
    /** How large one unit of the drawing is, in the units these sizes were chosen for. */
    private val unit: Double = 1.0,
) {
    fun shape(path: Outline) {
        val r = path.bounds
        shape(path, LinearInk(listOf(body, deep, rgb(0.012, 0.012, 0.012)), Point(if (from > 0) r.minX else r.maxX, r.minY), Point(if (from > 0) r.maxX else r.minX, r.maxY),
            listOf(0.0, 0.6, 1.0)))
    }

    /** Glows along the inside of the edge: wide and soft on the lit side, faint on the other, with a sharp line on top. */
    fun shape(path: Outline, fill: Ink) {
        c.fill(path, fill)
        val inside = c.copy()
        inside.clip(path)
        rim(inside, path, 12.0 * from, 9.0, 8.0, light.opacity(0.6 * power))
        rim(inside, path, -5.0 * from, -2.0, 3.5, back.opacity(0.45 * power))
        rim(inside, path, 1.8 * from, 1.7, 0.0, light.opacity(0.95 * power))
        rim(inside, path, 0.9 * from, 0.9, 0.0, White.opacity(0.7 * power))
    }

    /** Everything outside a copy of the shape that has moved away from the light. */
    private fun rim(inside: Art, path: Outline, x: Double, y: Double, blur: Double, color: Color) {
        val outside = rectangle(path.bounds.insetBy(-40 * unit, -40 * unit))
        outside.path.addPath(path.path, (x * unit).toFloat(), (y * unit).toFloat())
        outside.path.fillType = Path.FillType.EVEN_ODD
        val soft = inside.copy()
        soft.blur(blur * unit)
        soft.fill(outside, color)
    }

    /** Something that gives light itself, such as an eye. */
    fun spark(path: Outline, color: Color = light, strength: Double = 1.0) {
        val haze = c.copy()
        haze.blur(5 * unit)
        haze.fill(path, color.opacity(0.9 * strength))
        c.fill(path, color.opacity(strength))
        c.fill(path, White.opacity(0.45 * strength))
    }
}

/** The mascot of Eclipse: a silent creature that glides on light. Drawn in a 100 × 100 square. */
object RayArt {
    class Palette(val light: Color, val back: Color, val body: Color, val deep: Color)

    /** From above, nose up, about 100 wide and with its middle at 0, 0. `spread` folds the wings, `curl` swings the tail. */
    private fun shape(spread: Double, curl: Double) = outline { p ->
        fun at(x: Double, y: Double) = Point(x * spread, y)
        val lift = (1 - spread) * 14
        p.move(at(-49.0, 6 + lift))
        p.addCurve(at(0.0, -22.0), at(-26.0, -15 + lift), at(-8.0, -6.0))
        p.addCurve(at(49.0, 6 + lift), at(8.0, -6.0), at(26.0, -15 + lift))
        p.addCurve(at(2.6, 22.0), at(25.0, 2 + lift * 0.6), at(11.0, 10.0))
        p.addCurve(Point(5 + curl * 7, 66.0), Point(1.0, 38.0), Point(1.0, 52.0))
        p.addCurve(at(-2.6, 22.0), Point(-3.0, 50.0), Point(-3.0, 36.0))
        p.addCurve(at(-49.0, 6 + lift), at(-11.0, 10.0), at(-25.0, 2 + lift * 0.6))
        p.closeSubpath()
    }

    private fun draw(c: Art, palette: Palette, spread: Double, curl: Double, power: Double) {
        val lit = Lit(c, palette.light, palette.back, palette.body, palette.deep, power = power, unit = 0.5)
        lit.shape(shape(spread, curl))
        // Two narrow eyes and a line of light down the spine.
        for (side in listOf(-1, 1)) {
            lit.spark(outline { p ->
                p.addLines(listOf(Point(side * 3 * spread, -7.0), Point(side * 10 * spread, -4.5), Point(side * 4 * spread, -4.6)))
                p.closeSubpath()
            }, palette.back, power)
        }
        for (i in 0 until 5) {
            val y = 1 + i * 5.4
            val r = 1.25 - i * 0.16
            lit.spark(ellipse(Box(-r, y - r, 2 * r, 2 * r)), palette.back, power * 0.9)
        }
    }

    /** `wake` 0 rests with folded wings and hardly any light. `pulse` 0 to 1 sends out rings of light. */
    fun drawSitting(context: Art, palette: Palette, wake: Double, pulse: Double = 0.0, breath: Double = 0.0) {
        val c = context.copy()
        c.translateBy(50.0, 46 + 9 * (1 - wake) + 1.6 * breath)
        if (pulse > 0) for (i in 0 until 3) {
            val r = 24 + i * 11 + 3 * breath
            c.stroke(ellipse(Box(-r, -r * 0.9, 2 * r, 1.8 * r)), palette.back.opacity(pulse * (0.55 - 0.15 * i)), 1.1)
        }
        c.scaleBy(0.96, 0.80)
        draw(c, palette, spread = 0.56 + 0.44 * wake + 0.02 * breath, curl = breath, power = 0.4 + 0.6 * wake + 0.3 * pulse)
    }

    /** Glides to the right, on a slow beat of its wings. */
    fun drawFlying(context: Art, palette: Palette, beat: Double) {
        val c = context.copy()
        c.translateBy(58.0, 50 + 2 * beat)
        c.rotate(64.0)
        c.scaleBy(0.94, 0.94)
        draw(c, palette, spread = 0.84 + 0.14 * beat, curl = -beat, power = 1.0)
    }
}
