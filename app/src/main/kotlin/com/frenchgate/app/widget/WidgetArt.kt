package com.frenchgate.app.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import com.frenchgate.app.App
import com.frenchgate.app.art.Art
import com.frenchgate.app.art.Box
import com.frenchgate.app.art.Extent
import com.frenchgate.app.art.Lettering
import com.frenchgate.app.art.LinearInk
import com.frenchgate.app.art.Living
import com.frenchgate.app.art.Point
import com.frenchgate.app.art.RoundCap
import com.frenchgate.app.art.RoundJoin
import com.frenchgate.app.art.StrokeStyle
import com.frenchgate.app.art.Theme
import com.frenchgate.app.art.ellipse
import com.frenchgate.app.art.opacity
import com.frenchgate.app.art.outline
import com.frenchgate.app.art.rectangle
import com.frenchgate.app.art.roundedRectangle
import com.frenchgate.app.art.t
import com.frenchgate.core.WordDeck
import kotlin.math.ceil
import kotlin.math.min

/** One widget as a picture: a word, its meaning and the mascot before the moon. Sizes are in dp. */
class WidgetArt(private val app: App, private val width: Double, private val height: Double) {
    private val scale = app.resources.displayMetrics.density.toDouble()
    private val isWide = width > height * 1.4
    /** Too low for the mascot under the words. */
    private val isFlat = height < 110

    fun draw(card: WordDeck.Card, isAwake: Boolean, showsTick: Boolean): Bitmap {
        val bitmap = createBitmap(ceil(width * scale).toInt().coerceAtLeast(1), ceil(height * scale).toInt().coerceAtLeast(1))
        val canvas = Canvas(bitmap)
        val art = Art(canvas, app::picture)
        art.scaleBy(scale, scale)
        art.clip(roundedRectangle(Box(0.0, 0.0, width, height), min(24.0, height / 2)))

        val isSmall = height < 140
        val margin = if (isSmall) 10.0 else 16.0
        val mascot = if (isWide) (height - 2 * margin).coerceAtMost(width * 0.4).let { Box(width - margin - it, (height - it) / 2, it, it) }
            else (height * if (isSmall) 0.38 else 0.47).coerceAtMost(width - 2 * margin).let { Box((width - it) / 2, height - margin * 0.75 - it, it, it) }
        sky(art, Point(mascot.midX, mascot.midY + if (isWide) 0.0 else mascot.height * 0.04), if (isWide) height * 0.36 else mascot.height * 0.62)

        val figure = art.copy()
        figure.translateBy(mascot.x, mascot.y)
        val square = Living.inSquare(figure, Extent(mascot.width, mascot.height))
        if (!isAwake) {
            for ((x, y, size) in Theme.look.mascot.snores) {
                square.text("z", size, if (Theme.look.isDark) Theme.backgroundEnd else Theme.ink, Point(x, y), Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC))
            }
        }
        Theme.look.mascot.drawSitting(square, wake = if (isAwake) 1.0 else 0.0, show = if (isAwake) 0.9 else 0.0)

        // Beside the mascot, or above it.
        val tick = if (isSmall) 24.0 else 30.0
        val words = if (isWide) Box(margin, margin, mascot.x - 1.5 * margin, height - 2 * margin - if (showsTick && !isFlat) tick else 0.0)
            else Box(margin, margin, width - 2 * margin, mascot.y - margin - 2)
        words(canvas, card, words)
        if (showsTick) tick(art, Box(TICK_INSET, height - TICK_INSET - tick, tick, tick))
        return bitmap
    }

    private fun words(canvas: Canvas, card: WordDeck.Card, box: Box) {
        val body = Typeface.create(if (Theme.look.body.fontFamily == androidx.compose.ui.text.font.FontFamily.Serif) Typeface.SERIF else Typeface.SANS_SERIF, Typeface.NORMAL)
        val french = fitting(card.french, listOf(34, 28, 24, 21, 18, 15, 13, 11), typeface(Theme.look.display), Theme.text, box.width, box.height * 0.62)
        val gap = if (isWide) 6.0 else 2.0
        // The translation stays the smaller of the two.
        val sizes = listOf(19, 17, 15, 13, 11, 10).filter { it * scale < french.paint.textSize }
        val english = fitting(card.english, sizes, body, Theme.action, box.width, box.height - french.height / scale - gap)
        canvas.save()
        val total = (french.height + english.height) / scale + gap
        canvas.translate((box.x * scale).toFloat(), ((box.y + if (isWide) ((box.height - total) / 2).coerceAtLeast(0.0) else 0.0) * scale).toFloat())
        french.draw(canvas)
        canvas.translate(0f, french.height + (gap * scale).toFloat())
        english.draw(canvas)
        canvas.restore()
    }

    /** One line at the largest size that fits, or else two lines at the largest that fits, so a word never loses its end. */
    private fun fitting(text: String, sizes: List<Int>, typeface: Typeface, color: Color, width: Double, height: Double): StaticLayout {
        fun layout(size: Int, lines: Int): StaticLayout {
            val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).also {
                it.typeface = typeface
                it.textSize = (size * scale).toFloat()
                it.color = color.toArgb()
            }
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, (width * scale).toInt().coerceAtLeast(1))
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).build()
        }
        fun StaticLayout.fits(): Boolean {
            val breaksWord = (0 until lineCount - 1).any { text[getLineEnd(it) - 1].isLetter() }
            return this.height <= height * scale && getEllipsisCount(lineCount - 1) == 0 && !breaksWord
        }
        for (lines in 1..2) for (size in sizes) layout(size, lines).let { if (it.fits()) return it }
        return layout(sizes.last(), 2)
    }

    private fun tick(art: Art, box: Box) {
        art.fill(ellipse(box), Theme.action)
        art.stroke(outline { it.addLines(listOf(Point(box.midX - 5.5, box.midY + 0.5), Point(box.midX - 1.5, box.midY + 4.5), Point(box.midX + 6, box.midY - 4))) },
            Theme.onAction, StrokeStyle(2.4, RoundCap, RoundJoin))
    }

    private fun sky(art: Art, moon: Point, r: Double) {
        art.fill(rectangle(Box(0.0, 0.0, width, height)), LinearInk(listOf(Theme.background, Theme.backgroundEnd), Point(0.0, 0.0), Point(0.0, height)))
        val disc = ellipse(Box(moon.x - r, moon.y - r, 2 * r, 2 * r))
        // Ink on paper doesn't glow.
        if (!Theme.isBrushed) {
            val halo = art.copy()
            halo.blur(12.0)
            halo.fill(disc, Theme.action.opacity(0.35))
        }
        art.fill(disc, LinearInk(Theme.look.disc, Point(0.0, moon.y - r), Point(0.0, moon.y + r)))
        if (!Theme.look.isDark) return
        for ((x, y, s) in listOf(t(0.06, 0.12, 1.2), t(0.20, 0.80, 0.9), t(0.93, 0.10, 1.3), t(0.36, 0.06, 0.8), t(0.07, 0.55, 0.9), t(0.94, 0.62, 0.9), t(0.5, 0.92, 0.8))) {
            art.fill(ellipse(Box(x * width, y * height, 2 * s, 2 * s)), Theme.text.opacity(0.75))
        }
    }

    private fun typeface(lettering: Lettering): Typeface = typefaces.getOrPut(lettering) {
        val font = Font.Builder(app.resources, lettering.font).apply { lettering.weight?.let { setFontVariationSettings("'wght' $it") } }.build()
        Typeface.CustomFallbackBuilder(FontFamily.Builder(font).build()).build()
    }

    private companion object {
        /** Matches the button in res/layout/word_widget.xml. */
        const val TICK_INSET = 12.0
        val typefaces = mutableMapOf<Lettering, Typeface>()
    }
}
