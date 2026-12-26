package com.frenchgate.app.art

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.frenchgate.app.R

/**
 * The themes to choose from. To add one: a case here, a `Look` below and a `ThemePack` in ThemePacks.kt.
 * The compiler points out whatever is missing.
 */
enum class ThemeID {
    TRANSHUMANS, MEDIEVAL, CYBERPUNK, OLYMPUS, ECLIPSE, CAT_KING;

    companion object {
        /** In use until the user chooses one. The manifest starts with its icon. */
        val STANDARD = TRANSHUMANS
    }
}

/** The fonts for headings, all free to use and share. Their licences are in assets/licences. */
@OptIn(ExperimentalTextApi::class)
enum class Lettering(val font: Int, val weight: Int?) {
    BODONI(R.font.libre_bodoni, 700), BARLOW(R.font.barlow_condensed, null), MARCELLUS(R.font.marcellus, null), JOST(R.font.jost, 500), JOST_BOLD(R.font.jost, 700), JOST_BLACK(R.font.jost, 900);

    val family by lazy {
        FontFamily(
            if (weight == null) Font(font, FontWeight.Bold)
            else Font(font, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(weight))),
        )
    }
}

/** The part of a theme that the app and the widget share: colours, lettering and shapes. */
class Look(
    val id: ThemeID, val name: String, val summary: String, val isDark: Boolean,
    /** Screens fade from one to the other, downwards. */
    val background: Color, val backgroundEnd: Color,
    val panel: Color, val line: Color, val text: Color, val muted: Color,
    /** Things to press. */
    val action: Color,
    /** Unlocked, correct, progress. */
    val good: Color,
    /** Locked, wrong. */
    val bad: Color,
    val accent: Color,
    /** Writing on top of `action`, `accent`, `good` or `bad`. */
    val onAction: Color,
    /** Outlines in the drawings. */
    val ink: Color,
    /** The font for headings, and the style of everything else. */
    val display: Lettering, bodyIsSerif: Boolean,
    val corners: Corners, val frame: Frame,
    val mascot: Mascot,
    /** The moon or sun behind the widget's mascot, from top to bottom. */
    val disc: List<Color>,
    /** The word picked out in an example, where `action` looks too much like the text. */
    val highlight: Color = action,
) {
    enum class Corners { SCOOPED, CUT, ROUND, NOTCHED, BRUSHED }
    enum class Frame { VINES, CIRCUITS, MEANDER, ORBITS, STROKES, NAILS }

    private fun heading(size: Int) = TextStyle(fontFamily = display.family, fontWeight = FontWeight.Bold, fontSize = size.sp, lineHeight = (size * 1.2).sp)
    val hero = heading(40)
    val title = heading(28)
    val heading = heading(20)
    val readout = heading(38)
    private val bodyFamily = if (bodyIsSerif) FontFamily.Serif else FontFamily.SansSerif
    val body = TextStyle(fontFamily = bodyFamily, fontSize = 17.sp, lineHeight = 23.sp)
    val field = TextStyle(fontFamily = bodyFamily, fontSize = 20.sp, lineHeight = 27.sp)
    val caption = TextStyle(fontFamily = bodyFamily, fontSize = 13.sp, lineHeight = 18.sp)

    companion object {
        fun named(id: ThemeID) = when (id) {
            ThemeID.MEDIEVAL -> medieval
            ThemeID.CYBERPUNK -> cyberpunk
            ThemeID.OLYMPUS -> olympus
            ThemeID.ECLIPSE -> eclipse
            ThemeID.TRANSHUMANS -> transhumans
            ThemeID.CAT_KING -> catKing
        }

        /** Falls back to the standard theme if the name is missing or from a newer version. */
        fun saved(name: String?) = named(ThemeID.entries.firstOrNull { it.name == name } ?: ThemeID.STANDARD)

        private val medieval = Look(
            id = ThemeID.MEDIEVAL, name = "Medieval", summary = "A storybook castle by moonlight", isDark = true,
            background = rgb(0.030, 0.045, 0.125), backgroundEnd = rgb(0.125, 0.150, 0.330),
            panel = rgb(0.065, 0.085, 0.200), line = rgb(0.56, 0.64, 0.60), text = rgb(0.96, 0.94, 0.90), muted = rgb(0.72, 0.72, 0.85),
            action = rgb(0.98, 0.82, 0.77), good = rgb(0.62, 0.86, 0.72), bad = rgb(0.95, 0.43, 0.52), accent = rgb(0.66, 0.62, 0.93),
            onAction = rgb(0.030, 0.045, 0.125), ink = rgb(0.030, 0.045, 0.125),
            display = Lettering.BODONI, bodyIsSerif = true, corners = Corners.SCOOPED, frame = Frame.VINES,
            mascot = Mascot.Dragon(DragonArt.Palette(body = rgb(0.47, 0.42, 0.80), belly = rgb(0.73, 0.72, 0.96), wing = rgb(0.86, 0.50, 0.62), bone = rgb(0.62, 0.57, 0.92),
                          eye = rgb(1.0, 0.86, 0.55), flame = rgb(1.0, 0.56, 0.42), flameCore = rgb(1.0, 0.90, 0.68), outline = rgb(0.030, 0.045, 0.125))),
            disc = listOf(rgb(1.0, 0.90, 0.86), rgb(0.80, 0.55, 0.62)))

        private val cyberpunk = Look(
            id = ThemeID.CYBERPUNK, name = "Cyberpunk", summary = "A neon city that never sleeps", isDark = true,
            background = rgb(0.035, 0.020, 0.080), backgroundEnd = rgb(0.190, 0.040, 0.260),
            panel = rgb(0.080, 0.050, 0.150), line = rgb(0.20, 0.72, 0.80), text = rgb(0.94, 0.97, 1.0), muted = rgb(0.70, 0.70, 0.88),
            action = rgb(0.15, 0.93, 0.95), good = rgb(0.55, 0.98, 0.50), bad = rgb(1.0, 0.36, 0.50), accent = rgb(1.0, 0.45, 0.85),
            onAction = rgb(0.035, 0.020, 0.080), ink = rgb(0.035, 0.020, 0.080),
            display = Lettering.BARLOW, bodyIsSerif = false, corners = Corners.CUT, frame = Frame.CIRCUITS,
            mascot = Mascot.ChatBot(ChatBotArt.Palette(shell = rgb(0.78, 0.84, 0.98), shade = rgb(0.44, 0.48, 0.80), chest = rgb(0.95, 0.98, 1.0), screen = rgb(0.08, 0.05, 0.18),
                                   glow = rgb(0.20, 0.96, 0.92), plug = rgb(1.0, 0.26, 0.66), outline = rgb(0.035, 0.020, 0.080))),
            disc = listOf(rgb(1.0, 0.80, 0.35), rgb(0.95, 0.20, 0.60)))

        private val olympus = Look(
            id = ThemeID.OLYMPUS, name = "Greek Myths", summary = "Gods and monsters by the Aegean", isDark = false,
            background = rgb(0.800, 0.900, 0.955), backgroundEnd = rgb(0.960, 0.930, 0.860),
            panel = rgb(0.985, 0.985, 0.970), line = rgb(0.70, 0.53, 0.26), text = rgb(0.08, 0.14, 0.26), muted = rgb(0.25, 0.33, 0.45),
            action = rgb(0.04, 0.30, 0.56), good = rgb(0.20, 0.38, 0.14), bad = rgb(0.64, 0.17, 0.09), accent = rgb(0.48, 0.30, 0.03),
            onAction = rgb(0.995, 0.990, 0.970), ink = rgb(0.08, 0.14, 0.26),
            display = Lettering.MARCELLUS, bodyIsSerif = true, corners = Corners.NOTCHED, frame = Frame.MEANDER,
            mascot = Mascot.Pegasus, disc = listOf(rgb(1.0, 0.94, 0.70), rgb(0.98, 0.78, 0.46)))

        private val eclipse = Look(
            id = ThemeID.ECLIPSE, name = "Eclipse", summary = "Eight worlds under a black sun", isDark = true,
            background = rgb(0.016, 0.020, 0.027), backgroundEnd = rgb(0.050, 0.062, 0.082),
            panel = rgb(0.045, 0.053, 0.070), line = rgb(0.45, 0.53, 0.62), text = rgb(0.91, 0.93, 0.95), muted = rgb(0.60, 0.65, 0.72),
            action = rgb(0.784, 1.0, 0.30), good = rgb(0.25, 0.95, 0.70), bad = rgb(1.0, 0.36, 0.34), accent = rgb(0.71, 0.61, 1.0),
            onAction = rgb(0.020, 0.024, 0.031), ink = rgb(0.020, 0.024, 0.031),
            display = Lettering.JOST, bodyIsSerif = false, corners = Corners.ROUND, frame = Frame.ORBITS,
            mascot = Mascot.Ray(RayArt.Palette(light = rgb(0.91, 0.93, 0.95), back = rgb(0.784, 1.0, 0.30), body = rgb(0.13, 0.155, 0.195), deep = rgb(0.03, 0.036, 0.046))),
            disc = listOf(rgb(0.80, 0.85, 0.92), rgb(0.30, 0.35, 0.44)))

        private val transhumans = Look(
            id = ThemeID.TRANSHUMANS, name = "Transhumans", summary = "Ink, paper and spare parts", isDark = false,
            background = rgb(0.965, 0.949, 0.914), backgroundEnd = rgb(0.937, 0.906, 0.847),
            panel = rgb(1.0, 0.998, 0.992), line = rgb(0.078, 0.071, 0.063), text = rgb(0.078, 0.071, 0.063), muted = rgb(0.35, 0.33, 0.30),
            action = rgb(0.078, 0.071, 0.063), good = rgb(0.10, 0.42, 0.235), bad = rgb(0.725, 0.17, 0.08), accent = rgb(0.17, 0.31, 0.77),
            onAction = rgb(0.995, 0.985, 0.960), ink = rgb(0.078, 0.071, 0.063),
            display = Lettering.JOST_BLACK, bodyIsSerif = false, corners = Corners.BRUSHED, frame = Frame.STROKES,
            mascot = Mascot.Robo, disc = listOf(rgb(1.0, 0.788, 0.157), rgb(1.0, 0.788, 0.157)), highlight = rgb(0.725, 0.17, 0.08))

        private val catKing = Look(
            id = ThemeID.CAT_KING, name = "Cat King", summary = "A stolen crown and a gate nailed shut", isDark = true,
            background = rgb(0.078, 0.031, 0.071), backgroundEnd = rgb(0.170, 0.055, 0.120),
            panel = rgb(0.133, 0.055, 0.114), line = rgb(0.68, 0.27, 0.40), text = rgb(1.0, 0.925, 0.870), muted = rgb(0.83, 0.68, 0.69),
            action = rgb(1.0, 0.76, 0.235), good = rgb(0.42, 0.88, 0.62), bad = rgb(1.0, 0.45, 0.41), accent = rgb(0.36, 0.82, 0.93),
            onAction = rgb(0.133, 0.040, 0.090), ink = rgb(0.133, 0.040, 0.090),
            display = Lettering.JOST_BOLD, bodyIsSerif = false, corners = Corners.ROUND, frame = Frame.NAILS,
            mascot = Mascot.PlainCat, disc = listOf(rgb(1.0, 0.71, 0.18), rgb(1.0, 0.48, 0.17)))
    }
}

/** The current theme's colours and fonts. Screens that read it are redrawn when it changes. */
object Theme {
    var look by mutableStateOf(Look.named(ThemeID.STANDARD))

    val background get() = look.background
    val backgroundEnd get() = look.backgroundEnd
    val panel get() = look.panel
    val line get() = look.line
    /** Around panels. Ink doesn't fade. */
    val edge get() = if (isBrushed) line else line.copy(alpha = 0.55f)
    val isBrushed get() = look.corners == Look.Corners.BRUSHED
    val text get() = look.text
    val muted get() = look.muted
    val action get() = look.action
    val highlight get() = look.highlight
    val good get() = look.good
    val bad get() = look.bad
    val accent get() = look.accent
    val onAction get() = look.onAction
    val ink get() = look.ink
    val hero get() = look.hero
    val title get() = look.title
    val heading get() = look.heading
    val readout get() = look.readout
    val body get() = look.body
    val field get() = look.field
    val caption get() = look.caption
}
