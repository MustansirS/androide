package com.frenchgate.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.ColorFilter
import com.frenchgate.app.art.InkBrush
import com.frenchgate.app.art.Look
import com.frenchgate.app.art.Theme
import com.frenchgate.core.ArticleRule
import com.frenchgate.core.Example
import com.frenchgate.core.MarkedText
import com.frenchgate.core.VerbLinks
import kotlin.math.max
import kotlin.math.min

/** Behind every screen. */
fun Modifier.themeBackground() = background(Brush.verticalGradient(0f to Theme.background, 0.5f to Theme.background, 1f to Theme.backgroundEnd))

/** Keeps Android's own buttons readable while a page scrolls behind them. */
@Composable
private fun Modifier.fadesUnderButtons(): Modifier {
    val buttons = WindowInsets.navigationBars.getBottom(LocalDensity.current).toFloat()
    val color = Theme.backgroundEnd
    return drawWithContent {
        drawContent()
        // A little wider than the page, so that glowing edges fade too.
        val top = size.height - buttons * 1.6f
        drawRect(Brush.verticalGradient(0f to color.copy(alpha = 0f), 0.5f to color.copy(alpha = 0.92f), 1f to color, startY = top, endY = size.height),
            Offset(0f, top), Size(size.width, buttons * 1.6f))
    }
}

/**
 * A screen with a bar at the top, a scrolling middle and, if needed, something that stays at the bottom.
 * @param onBack `null` for the first screen.
 */
@Composable
fun Page(
    onBack: (() -> Unit)?, modifier: Modifier = Modifier, scrolls: Boolean = true, spacing: Dp = 16.dp,
    bar: @Composable RowScope.() -> Unit = {}, bottom: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxSize().themeBackground().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) IconButton(Icons.back, "Back", onBack)
            Row(Modifier.weight(1f), Arrangement.End, Alignment.CenterVertically, bar)
        }
        Column(
            // Wide screens keep the lines short.
            Modifier.weight(1f).widthIn(max = 640.dp).fillMaxWidth()
                .then(if (bottom == null) Modifier.fadesUnderButtons() else Modifier)
                .then(if (scrolls) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = 20.dp).then(if (bottom == null) Modifier.navigationBarsPadding() else Modifier).padding(bottom = 24.dp),
            Arrangement.spacedBy(spacing), Alignment.CenterHorizontally, content,
        )
        if (bottom != null) Box(Modifier.widthIn(max = 640.dp).fillMaxWidth().navigationBarsPadding()) { bottom() }
    }
}

@Composable
fun PageTitle(text: String) = Text(text, Modifier.semantics { heading() }, style = Theme.hero, color = Theme.text, textAlign = TextAlign.Center)

@Composable
fun SectionLabel(text: String) = Text(text, Modifier.fillMaxWidth().padding(top = 4.dp).semantics { heading() }, style = Theme.heading, color = Theme.muted)

@Composable
fun Caption(text: String, modifier: Modifier = Modifier, color: Color = Theme.muted, align: TextAlign = TextAlign.Start) =
    Text(text, modifier, style = Theme.caption, color = color, textAlign = align)

/** Text that gets smaller, down to `least` of its size, rather than breaking its longest word in two. */
@Composable
fun FittingText(text: AnnotatedString, style: TextStyle, color: Color, modifier: Modifier = Modifier, least: Float = 0.5f, align: TextAlign = TextAlign.Center) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(contentAlignment = Alignment.Center) {
        val room = constraints.maxWidth
        val scale = remember(text, style, room) {
            // Word by word, each in its own style.
            var end = -1
            val widest = text.text.split(' ').maxOf { word ->
                val start = end + 1
                end = start + word.length
                measurer.measure(text.subSequence(start, end), style, softWrap = false).size.width
            }
            if (widest > room) max(least, room * 0.98f / widest) else 1f
        }
        Text(text, modifier, style = style.copy(fontSize = style.fontSize * scale, lineHeight = style.lineHeight * scale), color = color, textAlign = align)
    }
}

@Composable
fun GateButton(text: String, modifier: Modifier = Modifier, isOutlined: Boolean = false, isEnabled: Boolean = true, onClick: () -> Unit) {
    val touch = remember { MutableInteractionSource() }
    val isPressed by touch.collectIsPressedAsState()
    val isFilled = !isOutlined && isEnabled
    Box(
        modifier.fillMaxWidth().alpha(if (isPressed) 0.7f else 1f)
            .clickable(touch, null, isEnabled, role = Role.Button, onClick = onClick)
            .background(if (isFilled) Theme.action else Theme.panel, PlateShape())
            .then(
                if (Theme.isBrushed) Modifier.border(2.dp, if (isFilled) Color.Transparent else Theme.line.copy(alpha = if (isEnabled) 1f else 0.35f), PlateShape()).padding(4.dp)
                else Modifier.padding(4.dp).border(1.dp, if (isFilled) Theme.onAction.copy(alpha = 0.35f) else Theme.line.copy(alpha = 0.6f), PlateShape()),
            )
            .heightIn(min = 44.dp).padding(horizontal = 12.dp, vertical = 6.dp),
        Alignment.Center,
    ) {
        Text(text, style = Theme.heading, textAlign = TextAlign.Center,
            color = if (isFilled) Theme.onAction else if (isEnabled) Theme.action else Theme.muted)
    }
}

/** A sentence with the word picked out, and its translation. */
@Composable
fun ExampleText(example: Example, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start) = Column(
    modifier.testTag("example").semantics(mergeDescendants = true) {}, Arrangement.spacedBy(2.dp), if (align == TextAlign.Center) Alignment.CenterHorizontally else Alignment.Start,
) {
    Text(buildAnnotatedString {
        append(example.before)
        withStyle(SpanStyle(Theme.highlight)) { append(example.word) }
        append(example.after)
    }, style = Theme.body, color = Theme.text, textAlign = align)
    Caption(example.english, align = align)
}

/** One of several options side by side. */
@Composable
fun ChoiceButton(text: String, isChosen: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val plate = PlateShape(7.dp)
    Box(
        modifier.heightIn(min = 48.dp).selectable(isChosen, role = Role.RadioButton, onClick = onClick)
            .background(if (isChosen) Theme.accent else Theme.panel, plate)
            .border(1.5.dp, Theme.line.copy(alpha = if (isChosen) 0f else 0.55f), plate).padding(horizontal = 4.dp),
        Alignment.Center,
    ) { Text(text, style = Theme.heading, color = if (isChosen) Theme.onAction else Theme.text, textAlign = TextAlign.Center) }
}

/** A French word, with what it takes in quiet brackets if it is a verb and the user wants that. */
fun verbWithLinks(french: String, showsLinks: Boolean, linkStyle: TextStyle) = buildAnnotatedString {
    append(french)
    if (showsLinks) VerbLinks.of(french)?.takeIf { it.infinitive == french }?.inBrackets?.let { appendLinks(it, linkStyle) }
}

fun AnnotatedString.Builder.appendLinks(brackets: String, style: TextStyle) {
    append(" ")
    // The brackets stay in one piece when the line is full.
    withStyle(style.toSpanStyle().copy(color = Theme.muted)) { append(brackets.replace(' ', '\u00A0')) }
}

/** What a verb takes and what it then means, one line for each. */
@Composable
fun VerbLinksPanel(verb: VerbLinks) =
    Column(Modifier.fillMaxWidth().testTag("verb-links").semantics(mergeDescendants = true) {}.panel(), Arrangement.spacedBy(10.dp)) {
        Text("After “${verb.infinitive}”", style = Theme.heading, color = Theme.muted)
        for (use in verb.uses) Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(buildAnnotatedString {
                for (piece in use.pieces) if (piece.isLink) withStyle(SpanStyle(Theme.highlight, fontWeight = FontWeight.Bold)) { append(piece.text) } else append(piece.text)
            }, style = Theme.body, color = Theme.text)
            Caption(use.meaning)
        }
        verb.tip?.let { Text(it, style = Theme.caption, color = Theme.text) }
    }

/** With the marked words in colour. */
val MarkedText.shown get() = buildAnnotatedString {
    for (piece in pieces) if (piece.isMarked) withStyle(SpanStyle(Theme.highlight, fontWeight = FontWeight.Bold)) { append(piece.text) } else append(piece.text)
}

/** Why "de" or "à" stands alone, or why it doesn't. */
@Composable
fun ArticleRulePanel(rule: ArticleRule) =
    Column(Modifier.fillMaxWidth().testTag("article-rule").semantics(mergeDescendants = true) {}.panel(), Arrangement.spacedBy(10.dp)) {
        @Composable fun example(example: ArticleRule.Example) = Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(example.french.shown, style = Theme.body, color = Theme.text)
            Caption(example.english)
        }
        Text(rule.title, style = Theme.heading, color = Theme.muted)
        Text(rule.text.shown, style = Theme.body, color = Theme.text)
        example(rule.example)
        Column(Modifier.padding(top = 2.dp), Arrangement.spacedBy(4.dp)) {
            Text("Compare", style = Theme.caption, color = Theme.muted, fontWeight = FontWeight.Bold)
            example(rule.contrast)
        }
    }

/** A plate with a fine double border. */
fun Modifier.panel(edge: Color = Theme.edge) = this
    .background(Theme.panel, PlateShape())
    .border(if (Theme.isBrushed) 2.5.dp else 1.5.dp, edge, PlateShape())
    .padding(4.dp)
    .border(0.75.dp, if (Theme.isBrushed) Color.Transparent else edge.copy(alpha = edge.alpha * 0.4f), PlateShape())
    .padding(12.dp)

@Composable
fun LinkRow(title: String, details: String, modifier: Modifier = Modifier, start: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    Row(modifier.fillMaxWidth().clickable(null, null, role = Role.Button, onClick = onClick).panel(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        start?.invoke()
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(title, style = Theme.heading, color = Theme.text)
            Caption(details)
        }
        Icon(Icons.forward, Theme.action)
    }
}

@Composable
fun Icon(icon: ImageVector, color: Color, size: Dp = 22.dp, label: String? = null) = Image(icon, label, Modifier.size(size), colorFilter = ColorFilter.tint(color))

@Composable
fun IconButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Theme.action, isEnabled: Boolean = true) =
    Box(modifier.size(48.dp).clickable(remember { MutableInteractionSource() }, null, isEnabled, label, Role.Button, onClick = onClick), Alignment.Center) {
        Icon(icon, if (isEnabled) color else Theme.muted.copy(alpha = 0.5f), 24.dp, label)
    }

@Composable
fun TextButton(text: String, modifier: Modifier = Modifier, label: String = text, isEnabled: Boolean = true, onClick: () -> Unit) =
    Box(modifier.heightIn(min = 48.dp).clickable(remember { MutableInteractionSource() }, null, isEnabled, label, Role.Button, onClick = onClick).padding(horizontal = 12.dp), Alignment.Center) {
        Text(text, style = Theme.body, color = if (isEnabled) Theme.action else Theme.muted)
    }

/** An icon and a word or two, such as "Correct". */
@Composable
fun Label(text: String, icon: ImageVector, color: Color, style: TextStyle = Theme.heading, modifier: Modifier = Modifier) =
    Row(modifier, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Icon(icon, color, with(androidx.compose.ui.platform.LocalDensity.current) { style.fontSize.toDp() * 1.1f })
        Text(text, style = style, color = color)
    }

/** A word in a thin ring, such as "slang". */
@Composable
fun Tag(text: String, color: Color, modifier: Modifier = Modifier) =
    Text(text, modifier.border(1.dp, color, RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 1.dp), style = Theme.caption, color = color)

/** A plate whose corners follow the theme: scooped like an old map, cut, round, notched like a stone tablet, or drawn with a brush. */
class PlateShape(private val corner: Dp = 10.dp, private val style: Look.Corners = Theme.look.corners) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val c = min(with(density) { corner.toPx() }, min(size.width, size.height) / 2)
        val (w, h) = size
        fun corners(points: List<Offset>) = Path().apply {
            points.forEachIndexed { index, point -> if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y) }
            close()
        }
        return Outline.Generic(when (style) {
            Look.Corners.ROUND -> return RoundedCornerShape(c * 1.2f).createOutline(size, layoutDirection, density)
            Look.Corners.BRUSHED -> corners(InkBrush.plate(w.toDouble(), h.toDouble(), density.density.toDouble()).map { Offset(it.x.toFloat(), it.y.toFloat()) })
            Look.Corners.CUT -> corners(listOf(Offset(c, 0f), Offset(w, 0f), Offset(w, h - c), Offset(w - c, h), Offset(0f, h), Offset(0f, c)))
            Look.Corners.NOTCHED -> {
                val n = c * 0.7f
                corners(listOf(Offset(n, 0f), Offset(w - n, 0f), Offset(w - n, n), Offset(w, n), Offset(w, h - n), Offset(w - n, h - n),
                    Offset(w - n, h), Offset(n, h), Offset(n, h - n), Offset(0f, h - n), Offset(0f, n), Offset(n, n)))
            }
            Look.Corners.SCOOPED -> Path().apply {
                fun scoop(x: Float, y: Float, start: Float) = arcTo(Rect(Offset(x, y), c), start, -90f, false)
                moveTo(c, 0f)
                scoop(w, 0f, 180f)
                scoop(w, h, 270f)
                scoop(0f, h, 0f)
                scoop(0f, 0f, 90f)
                close()
            }
        })
    }
}

object ShieldShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Generic(Path().apply {
        val (w, h) = size
        moveTo(0f, 0f)
        quadraticTo(w * 0.25f, h * 0.09f, w / 2, 0f)
        quadraticTo(w * 0.75f, h * 0.09f, w, 0f)
        cubicTo(w, h * 0.62f, w * 0.88f, h * 0.86f, w / 2, h)
        cubicTo(w * 0.12f, h * 0.86f, 0f, h * 0.62f, 0f, 0f)
        close()
    })
}

/** From Google's Material Icons, under the Apache 2.0 licence. */
object Icons {
    val back = icon("M20,11H7.83l5.59,-5.59L12,4l-8,8 8,8 1.41,-1.41L7.83,13H20v-2z")
    val forward = icon("M10,6L8.59,7.41 13.17,12l-4.58,4.59L10,18l6,-6z")
    val right = icon("M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM10,17l-5,-5 1.41,-1.41L10,14.17l7.59,-7.59L19,8l-9,9z")
    val wrong = icon("M12,2C6.47,2 2,6.47 2,12s4.47,10 10,10 10,-4.47 10,-10S17.53,2 12,2zM17,15.59L15.59,17 12,13.41 8.41,17 7,15.59 10.59,12 7,8.41 8.41,7 12,10.59 15.59,7 17,8.41 13.41,12 17,15.59z")
    val circle = icon("M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8z")
    val locked = icon("M18,8h-1L17,6c0,-2.76 -2.24,-5 -5,-5S7,3.24 7,6v2L6,8c-1.1,0 -2,0.9 -2,2v10c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2L20,10c0,-1.1 -0.9,-2 -2,-2zM12,17c-1.1,0 -2,-0.9 -2,-2s0.9,-2 2,-2 2,0.9 2,2 -0.9,2 -2,2zM15.1,8L8.9,8L8.9,6c0,-1.71 1.39,-3.1 3.1,-3.1 1.71,0 3.1,1.39 3.1,3.1v2z")
    val unlocked = icon("M12,17c1.1,0 2,-0.9 2,-2s-0.9,-2 -2,-2 -2,0.9 -2,2 0.9,2 2,2zM18,8h-1L17,6c0,-2.76 -2.24,-5 -5,-5S7,3.24 7,6h1.9c0,-1.71 1.39,-3.1 3.1,-3.1 1.71,0 3.1,1.39 3.1,3.1v2L6,8c-1.1,0 -2,0.9 -2,2v10c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2L20,10c0,-1.1 -0.9,-2 -2,-2zM18,20L6,20L6,10h12v10z")
    val speaker = icon("M3,9v6h4l5,5L12,4L7,9L3,9zM16.5,12c0,-1.77 -1.02,-3.29 -2.5,-4.03v8.05c1.48,-0.73 2.5,-2.25 2.5,-4.02zM14,3.23v2.06c2.89,0.86 5,3.54 5,6.71s-2.11,5.85 -5,6.71v2.06c4.01,-0.91 7,-4.49 7,-8.77s-2.99,-7.86 -7,-8.77z")
    val microphone = icon("M12,14c1.66,0 2.99,-1.34 2.99,-3L15,5c0,-1.66 -1.34,-3 -3,-3S9,3.34 9,5v6c0,1.66 1.34,3 3,3zM17.3,11c0,3 -2.54,5.1 -5.3,5.1S6.7,14 6.7,11L5,11c0,3.41 2.72,6.23 6,6.72L11,21h2v-3.28c3.28,-0.48 6,-3.3 6,-6.72h-1.7z")
    val stop = icon("M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM16,16H8V8h8v8z")
    val options = icon("M3,17v2h6v-2L3,17zM3,5v2h10L13,5L3,5zM13,21v-2h8v-2h-8v-2h-2v6h2zM7,9v2L3,11v2h4v2h2L9,9L7,9zM21,13v-2L11,11v2h10zM15,9h2L17,7h4L21,5h-4L17,3h-2v6z")
    val undo = icon("M12.5,8c-2.65,0 -5.05,0.99 -6.9,2.6L2,7v9h9l-3.62,-3.62c1.39,-1.16 3.16,-1.88 5.12,-1.88 3.54,0 6.55,2.31 7.6,5.5l2.37,-0.78C21.08,11.03 17.15,8 12.5,8z")
    val less = icon("M19,13H5v-2h14v2z")
    val more = icon("M19,13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z")
    val settings = icon("M19.14,12.94c0.04,-0.3 0.06,-0.61 0.06,-0.94c0,-0.32 -0.02,-0.64 -0.07,-0.94l2.03,-1.58c0.18,-0.14 0.23,-0.41 0.12,-0.61l-1.92,-3.32c-0.12,-0.22 -0.37,-0.29 -0.59,-0.22l-2.39,0.96c-0.5,-0.38 -1.03,-0.7 -1.62,-0.94L14.4,2.81c-0.04,-0.24 -0.24,-0.41 -0.48,-0.41h-3.84c-0.24,0 -0.43,0.17 -0.47,0.41L9.25,5.35C8.66,5.59 8.12,5.92 7.63,6.29L5.24,5.33c-0.22,-0.08 -0.47,0 -0.59,0.22L2.74,8.87C2.62,9.08 2.66,9.34 2.86,9.48l2.03,1.58C4.84,11.36 4.8,11.69 4.8,12s0.02,0.64 0.07,0.94l-2.03,1.58c-0.18,0.14 -0.23,0.41 -0.12,0.61l1.92,3.32c0.12,0.22 0.37,0.29 0.59,0.22l2.39,-0.96c0.5,0.38 1.03,0.7 1.62,0.94l0.36,2.54c0.05,0.24 0.24,0.41 0.48,0.41h3.84c0.24,0 0.44,-0.17 0.47,-0.41l0.36,-2.54c0.59,-0.24 1.13,-0.56 1.62,-0.94l2.39,0.96c0.22,0.08 0.47,0 0.59,-0.22l1.92,-3.32c0.12,-0.22 0.07,-0.47 -0.12,-0.61L19.14,12.94zM12,15.6c-1.98,0 -3.6,-1.62 -3.6,-3.6s1.62,-3.6 3.6,-3.6s3.6,1.62 3.6,3.6S13.98,15.6 12,15.6z")

    private fun icon(path: String) = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(PathParser().parsePathString(path).toNodes(), fill = SolidColor(Color.Black)).build()
}
