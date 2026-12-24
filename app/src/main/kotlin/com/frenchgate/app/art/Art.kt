package com.frenchgate.app.art

import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/*
 * A small drawing kit with the same vocabulary as the one the iPhone app's pictures were drawn with,
 * so that both apps share every curve. The app and the widgets draw with it.
 */

data class Point(val x: Double, val y: Double)

/** Also used as a direction or a step. */
data class V2(val x: Double, val y: Double) {
    operator fun plus(o: V2) = V2(x + o.x, y + o.y)
    operator fun minus(o: V2) = V2(x - o.x, y - o.y)
    operator fun times(n: Double) = V2(x * n, y * n)
    operator fun div(n: Double) = V2(x / n, y / n)
}

data class V3(val x: Double, val y: Double, val z: Double) {
    operator fun plus(o: V3) = V3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: V3) = V3(x - o.x, y - o.y, z - o.z)
    operator fun times(n: Double) = V3(x * n, y * n, z * n)
}

data class Extent(val width: Double, val height: Double)

data class Box(val x: Double, val y: Double, val width: Double, val height: Double) {
    val minX get() = x
    val minY get() = y
    val maxX get() = x + width
    val maxY get() = y + height
    val midX get() = x + width / 2
    val midY get() = y + height / 2
    fun insetBy(dx: Double, dy: Double) = Box(x + dx, y + dy, width - 2 * dx, height - 2 * dy)
    internal fun rect() = RectF(minX.toFloat(), minY.toFloat(), maxX.toFloat(), maxY.toFloat())
}

class Outline {
    val path = android.graphics.Path()

    fun move(to: Point) = path.moveTo(to.x.toFloat(), to.y.toFloat())
    fun addLine(to: Point) = path.lineTo(to.x.toFloat(), to.y.toFloat())
    fun addQuadCurve(to: Point, control: Point) = path.quadTo(control.x.toFloat(), control.y.toFloat(), to.x.toFloat(), to.y.toFloat())
    fun addCurve(to: Point, control1: Point, control2: Point) =
        path.cubicTo(control1.x.toFloat(), control1.y.toFloat(), control2.x.toFloat(), control2.y.toFloat(), to.x.toFloat(), to.y.toFloat())
    fun addLines(points: List<Point>) = points.forEachIndexed { index, point -> if (index == 0) move(point) else addLine(point) }
    fun addRect(box: Box) = path.addRect(box.rect(), android.graphics.Path.Direction.CW)
    fun addEllipse(box: Box) = path.addOval(box.rect(), android.graphics.Path.Direction.CW)
    fun addPath(other: Outline) = path.addPath(other.path)
    fun closeSubpath() = path.close()

    val bounds: Box
        get() = RectF().also { path.computeBounds(it, true) }.let { Box(it.left.toDouble(), it.top.toDouble(), it.width().toDouble(), it.height().toDouble()) }

    /** A copy somewhere else, mirrored if `across` is -1. */
    fun moved(x: Double, y: Double, across: Double = 1.0) = changed { setScale(across.toFloat(), 1f); postTranslate(x.toFloat(), y.toFloat()) }
    /** A copy turned by some degrees round a point. */
    fun turned(by: Double, around: Point) = changed { setRotate(by.toFloat(), around.x.toFloat(), around.y.toFloat()) }
    private fun changed(change: Matrix.() -> Unit) = Outline().also { path.transform(Matrix().apply(change), it.path) }

    fun union(other: Outline) = Outline().also { it.path.op(path, other.path, android.graphics.Path.Op.UNION) }

    /** The outline of a line drawn along this one. Worked out at a larger size, which keeps curves smooth. */
    fun strokedPath(style: StrokeStyle): Outline {
        val paint = Paint().apply { style(style, 16f) }
        val large = android.graphics.Path(path).apply { transform(Matrix().apply { setScale(16f, 16f) }) }
        return Outline().also {
            paint.getFillPath(large, it.path)
            it.path.transform(Matrix().apply { setScale(1 / 16f, 1 / 16f) })
        }
    }
}

fun outline(build: (Outline) -> Unit) = Outline().also(build)
fun ellipse(box: Box) = outline { it.addEllipse(box) }
fun rectangle(box: Box) = outline { it.addRect(box) }
fun roundedRectangle(box: Box, cornerRadius: Double) =
    outline { it.path.addRoundRect(box.rect(), cornerRadius.toFloat(), cornerRadius.toFloat(), android.graphics.Path.Direction.CW) }

data class StrokeStyle(val lineWidth: Double, val lineCap: Paint.Cap = Paint.Cap.BUTT, val lineJoin: Paint.Join = Paint.Join.MITER)

val RoundCap = Paint.Cap.ROUND
val RoundJoin = Paint.Join.ROUND

private fun Paint.style(style: StrokeStyle, scale: Float = 1f) {
    this.style = Paint.Style.STROKE
    strokeWidth = style.lineWidth.toFloat() * scale
    strokeCap = style.lineCap
    strokeJoin = style.lineJoin
}

sealed interface Ink
class Flat(val color: Color) : Ink
/** `stops` 0 to 1 says where each colour is; without them they are spread evenly. */
class LinearInk(val colors: List<Color>, val startPoint: Point, val endPoint: Point, val stops: List<Double>? = null) : Ink
class RadialInk(val colors: List<Color>, val center: Point, val endRadius: Double, val stops: List<Double>? = null) : Ink

fun rgb(red: Double, green: Double, blue: Double) = Color(red.toFloat(), green.toFloat(), blue.toFloat())
fun Color.opacity(amount: Double) = copy(alpha = (alpha * amount.coerceIn(0.0, 1.0)).toFloat())

/** Somewhere to draw. A copy can be moved, turned, faded, blurred or clipped without changing the original. */
class Art private constructor(
    private val canvas: Canvas, private val picture: (String) -> Bitmap?, private val paint: Paint,
    private val matrix: Matrix, private var clips: List<android.graphics.Path>, var opacity: Double, private var blur: Double, private var saturation: Double,
    /** Darkens what is below instead of covering it. */
    var multiplies: Boolean = false,
) {
    constructor(canvas: Canvas, picture: (String) -> Bitmap?) : this(canvas, picture, Paint(), Matrix(), emptyList(), 1.0, 0.0, 1.0)

    fun copy() = Art(canvas, picture, paint, Matrix(matrix), clips, opacity, blur, saturation, multiplies)

    fun translateBy(x: Double, y: Double) { matrix.preTranslate(x.toFloat(), y.toFloat()) }
    fun scaleBy(x: Double, y: Double) { matrix.preScale(x.toFloat(), y.toFloat()) }
    /** In degrees. */
    fun rotate(by: Double) { matrix.preRotate(by.toFloat()) }
    fun blur(radius: Double) { blur = radius }
    fun saturate(amount: Double) { saturation = amount }
    fun clip(to: Outline) { clips = clips + android.graphics.Path(to.path).apply { transform(matrix) } }

    fun fill(path: Outline, with: Color) = fill(path, Flat(with))
    fun fill(path: Outline, with: Ink) = draw(with) { drawPath(path.path, it) }
    fun stroke(path: Outline, with: Color, lineWidth: Double) = stroke(path, with, StrokeStyle(lineWidth))
    fun stroke(path: Outline, with: Color, style: StrokeStyle) = stroke(path, Flat(with), style)
    fun stroke(path: Outline, with: Ink, style: StrokeStyle) = draw(with) {
        it.style(style)
        drawPath(path.path, it)
    }

    /** Text with its middle at a point. */
    fun text(text: String, size: Double, color: Color, at: Point, typeface: Typeface = Typeface.DEFAULT) = draw(Flat(color)) {
        it.textSize = size.toFloat()
        it.typeface = typeface
        it.textAlign = Paint.Align.CENTER
        drawText(text, at.x.toFloat(), at.y.toFloat() - (it.ascent() + it.descent()) / 2, it)
    }

    /** Fits a picture inside a box, standing on its lower edge. */
    fun picture(name: String, box: Box) {
        val bitmap = picture(name) ?: return
        val scale = minOf(box.width / bitmap.width, box.height / bitmap.height)
        val width = bitmap.width * scale
        val height = bitmap.height * scale
        draw(Flat(Color.Black)) {
            it.isFilterBitmap = true
            if (saturation < 1) it.colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(saturation.toFloat()) })
            drawBitmap(bitmap, null, Box(box.midX - width / 2, box.maxY - height, width, height).rect(), it)
        }
    }

    private inline fun draw(ink: Ink, body: Canvas.(Paint) -> Unit) {
        paint.reset()
        paint.isAntiAlias = true
        when (ink) {
            is Flat -> paint.color = ink.color.opacity(opacity).toArgb()
            is LinearInk -> {
                paint.alpha = (255 * opacity.coerceIn(0.0, 1.0)).toInt()
                paint.shader = LinearGradient(ink.startPoint.x.toFloat(), ink.startPoint.y.toFloat(), ink.endPoint.x.toFloat(), ink.endPoint.y.toFloat(),
                    ink.colors.map { it.toArgb() }.toIntArray(), ink.stops?.map { it.toFloat() }?.toFloatArray(), Shader.TileMode.CLAMP)
            }
            is RadialInk -> {
                paint.alpha = (255 * opacity.coerceIn(0.0, 1.0)).toInt()
                paint.shader = RadialGradient(ink.center.x.toFloat(), ink.center.y.toFloat(), ink.endRadius.coerceAtLeast(0.01).toFloat(),
                    ink.colors.map { it.toArgb() }.toIntArray(), ink.stops?.map { it.toFloat() }?.toFloatArray(), Shader.TileMode.CLAMP)
            }
        }
        if (multiplies) paint.blendMode = BlendMode.MULTIPLY
        // Android counts the radius of a blur differently.
        if (blur > 0) paint.maskFilter = BlurMaskFilter(((blur - 0.5) / 0.57735).coerceAtLeast(0.1).toFloat(), BlurMaskFilter.Blur.NORMAL)
        canvas.save()
        for (clip in clips) canvas.clipPath(clip)
        canvas.concat(matrix)
        canvas.body(paint)
        canvas.restore()
    }
}

/** Numbers from `start` in equal steps, up to and including `last`. */
fun steps(start: Double, last: Double, by: Double): List<Double> = List(((last - start) / by + 1e-9).toInt() + 1) { start + it * by }.filter { it <= last + 1e-9 }
/** The same, but stopping before `end`. */
fun stepsBefore(start: Double, end: Double, by: Double): List<Double> = if (end <= start) emptyList() else steps(start, end, by).filter { it < end - 1e-9 }

/** The same "random" brush strokes every time. */
class Seeded(private var state: Long) {
    fun next(low: Double, high: Double): Double {
        state = state * 6_364_136_223_846_793_005L + 1_442_695_040_888_963_407L
        return low + (high - low) * (state ushr 33).toDouble() / (1L shl 31).toDouble()
    }
}

class T4<A, B, C, D>(private val a: A, private val b: B, private val c: C, private val d: D) {
    operator fun component1() = a
    operator fun component2() = b
    operator fun component3() = c
    operator fun component4() = d
}

fun <A, B> t(a: A, b: B) = Pair(a, b)
fun <A, B, C> t(a: A, b: B, c: C) = Triple(a, b, c)
fun <A, B, C, D> t(a: A, b: B, c: C, d: D) = T4(a, b, c, d)
