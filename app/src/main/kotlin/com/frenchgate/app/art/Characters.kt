package com.frenchgate.app.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Color.Companion.White
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Everyone who can host a section, in any theme, each drawn in a 100 × 100 square. `Dragon.kt` and `ChatBot.kt` have the mascots. */
enum class CastMember(
    /** Its picture in res/drawable-nodpi, for those who are pictures rather than drawings. */
    val picture: String? = null,
) {
    WIZARD, KNIGHT, QUEEN, GHOST, WEREWOLF, VAMPIRE, FAIRY, WITCH, BARD,
    HACKER, ROBOT, IDOL, DRONE, BIKER, ANDROID, ENGINEER, DJ,
    /** The android with one side of its face lit up. */
    ANDROID_HUMAN, ANDROID_MACHINE,
    SOCRATES("socrates"), HERCULES("hercules"), APHRODITE("aphrodite"), POSEIDON("poseidon"), HERMES("hermes"),
    PERSEUS("perseus"), MEDUSA("medusa"), HEPHAESTUS("hephaestus"), APOLLO("apollo"), ARES("ares"),
    ARCHIVIST, SENTINEL, SOVEREIGN, DRIFTER, RUNNER, MIMIC, ARCHITECT, VOICE,
    /** The mimic with one half of its mask lit up. */
    MIMIC_TRUE, MIMIC_FALSE,
    READER("reader"), COURIER("courier"), SHOPPER("shopper"), GARDENER("gardener"), SPRINTER("sprinter"), MASKED("masked"), FRIEND("friend"), TINKERERS("tinkerers"), CALLER("caller"), LOOKOUT("lookout"),
    ASTRONOMER("astronomer"), ROOK("rook"), WANDERER("wanderer"), DEVIL("devil"), ROCKETEER("rocketeer"), CAT_KING("cat_king"), HARE("hare"), SHAMAN("shaman"), DREAMER("dreamer"), NAIL_LORD("nail_lord"),
    /** The theme's own creature. */
    MASCOT;

    /** Aliens react with their light, and stay on the ground. */
    val isAlien get() = this in ARCHIVIST..MIMIC_FALSE

    /** Those with nothing to stand on. */
    val floats get() = this == GHOST || this == DRONE || this == HERMES || this == DRIFTER || this == ARCHITECT || this == ROCKETEER
}

enum class Mood { CALM, HAPPY, SAD }

/** The colours the cast is painted with. */
class CastColors(
    val skin: Color, val blush: Color, val gold: Color, val steel: Color, val darkSteel: Color, val wood: Color, val plum: Color,
    val indigo: Color, val rose: Color, val wine: Color, val white: Color, val coal: Color, val sage: Color, val fur: Color,
)

object CharacterArt {
    private val colors get() = ThemePack.current.castColors
    private val skin get() = colors.skin
    private val blush get() = colors.blush
    private val gold get() = colors.gold
    private val steel get() = colors.steel
    private val darkSteel get() = colors.darkSteel
    private val wood get() = colors.wood
    private val plum get() = colors.plum
    private val indigo get() = colors.indigo
    private val rose get() = colors.rose
    private val wine get() = colors.wine
    private val white get() = colors.white
    private val coal get() = colors.coal
    private val sage get() = colors.sage
    private val fur get() = colors.fur

    /** `lift` 0 to 1 raises the arms, `sway` -1 to 1 rocks whatever hangs or floats, and `blink` closes the eyes. */
    fun draw(character: CastMember, context: Art, mood: Mood = Mood.CALM, lift: Double = 0.0, sway: Double = 0.0, blink: Boolean = false) {
        if (ThemePack.current.scene == Scene.NailedGate) NailedGateArt.drawGlow(context)
        if (character.picture != null) return drawPicture(character.picture, context, mood, lift, sway)
        if (character.isAlien) return AlienArt.draw(character, context, mood, lift, sway, blink)
        val pen = Pen(context, mood, lift, sway, blink)
        when (character) {
            CastMember.WIZARD -> wizard(pen)
            CastMember.KNIGHT -> knight(pen)
            CastMember.QUEEN -> queen(pen)
            CastMember.GHOST -> ghost(pen)
            CastMember.WEREWOLF -> werewolf(pen)
            CastMember.VAMPIRE -> vampire(pen)
            CastMember.FAIRY -> fairy(pen)
            CastMember.WITCH -> witch(pen)
            CastMember.BARD -> bard(pen)
            CastMember.ROBOT -> robot(pen)
            CastMember.HACKER -> hacker(pen)
            CastMember.IDOL -> idol(pen)
            CastMember.DRONE -> drone(pen)
            CastMember.BIKER -> biker(pen)
            CastMember.ANDROID -> android(pen)
            CastMember.ANDROID_HUMAN -> android(pen, Side.LEFT)
            CastMember.ANDROID_MACHINE -> android(pen, Side.RIGHT)
            CastMember.ENGINEER -> engineer(pen)
            CastMember.DJ -> dj(pen)
            else -> Theme.look.mascot.drawSitting(context, wake = if (mood == Mood.SAD) 0.0 else 1.0, show = if (mood == Mood.HAPPY) 0.6 + 0.4 * lift else 0.0, breath = sway)
        }
    }

    // A picture has one face, so its mood shows in how it stands: it leans and grows, or droops and pales.
    private fun drawPicture(name: String, context: Art, mood: Mood, lift: Double, sway: Double) {
        val figure = context.copy()
        figure.translateBy(x = 50.0, y = 99.0)
        figure.rotate(if (mood == Mood.SAD) 7.0 else if (mood == Mood.HAPPY) 5.0 * sway else 0.8 * sway)
        val tall = (if (mood == Mood.SAD) 0.94 else 1.0) + 0.008 * sway
        figure.scaleBy(x = 1.0 + 0.03 * lift, y = tall + 0.03 * lift)
        if (mood == Mood.SAD) { figure.saturate(0.45) }
        figure.picture(name, Box(x = -47.0, y = -93.0, width = 94.0, height = 93.0))
    }
    // The cast

    private fun wizard(p: Pen) {
        p.arm(Side.RIGHT, sleeve = indigo, hand = skin) { hand ->
            // A staff with a glowing star.
            p.line(listOf(t(hand.x, hand.y - 34.0), t(hand.x, 97.0)), wood, 3.0)
            p.glow(hand.x, hand.y - 38.0, 9.0, gold)
            p.fill(star(hand.x, hand.y - 38.0, 8.0), gold)
        }
        p.robe(indigo, trim = gold)
        p.arm(Side.LEFT, sleeve = indigo, hand = skin)
        p.head(skin)
        // The beard hides the mouth's lower edge.
        p.fill("M31 45 C28 66 40 84 50 88 C60 84 72 66 69 45 C64 52 58 53 50 50 C42 53 36 52 31 45 Z", white)
        p.face(y = 40.0, mouth = false)
        p.fill("M50 50 C44 46 37 49 35 55 C42 57 48 55 50 51 C52 55 58 57 65 55 C63 49 56 46 50 50 Z", white)
        // His beard hides his mouth, so his hat and brows do the sulking.
        val sad = p.mood == Mood.SAD
        p.hat(indigo, band = gold, tip = if (sad) t(84.0 + p.sway, 15.0) else t(64.0 + 3.0 * p.sway, 0.0))
        if (sad) { p.line(listOf(t(37.0, 34.5), t(44.0, 32.0)), white, 2.2); p.line(listOf(t(63.0, 34.5), t(56.0, 32.0)), white, 2.2) }
        p.fill(star(46.0, 17.0, 3.4), gold)
        p.fill(star(56.0, if (sad) 14.0 else 11.0, 2.2), gold)
    }

    private fun witch(p: Pen) {
        p.fill("M29 38 C22 56 24 72 28 78 L40 74 L40 40 Z M71 38 C78 56 76 72 72 78 L60 74 L60 40 Z", rgb(0.88, 0.46, 0.38))
        p.arm(Side.RIGHT, sleeve = plum, hand = skin) { hand ->
            // A bubbling potion.
            p.fill(circle(hand.x, hand.y - 9.0, 8.0), sage)
            p.fill("M${hand.x - 3.0} ${hand.y - 23.0} h6 v8 h-6 Z", white)
            p.dot(hand.x - 2.0, hand.y - 10.0, 1.6, white)
            p.dot(hand.x + 3.0, hand.y - 7.0, 1.1, white)
            p.dot(hand.x + 2.0 * p.sway, hand.y - 28.0, 1.8, sage)
            p.dot(hand.x + 4.0 - 2.0 * p.sway, hand.y - 33.0, 1.2, sage)
        }
        p.robe(plum, trim = sage)
        p.arm(Side.LEFT, sleeve = plum, hand = skin)
        p.head(skin)
        p.fill("M31 42 C32 28 44 26 50 28 C42 32 37 36 34 44 Z M69 42 C68 28 56 26 50 28 C58 32 63 36 66 44 Z", rgb(0.88, 0.46, 0.38))
        p.face(y = 44.0)
        p.hat(plum, band = sage, tip = t(34.0 - 3.0 * p.sway, 1.0))
    }

    private fun knight(p: Pen) {
        p.arm(Side.RIGHT, sleeve = steel, hand = darkSteel) { hand ->
            p.fill("M${hand.x - 2.6} ${hand.y - 6.0} V${hand.y - 38.0} L${hand.x} ${hand.y - 44.0} L${hand.x + 2.6} ${hand.y - 38.0} V${hand.y - 6.0} Z", white)
            p.line(listOf(t(hand.x - 8.0, hand.y - 5.0), t(hand.x + 8.0, hand.y - 5.0)), gold, 3.4)
            p.line(listOf(t(hand.x, hand.y - 4.0), t(hand.x, hand.y + 5.0)), wood, 3.0)
        }
        p.fill("M36 68 C30 78 30 92 31 97 L69 97 C70 92 70 78 64 68 Z", steel)
        p.fill("M41 70 L59 70 L61 97 L39 97 Z", rose)
        p.fill(star(50.0, 82.0, 6.0), gold, outlined = false)
        // The plume streams from the helmet.
        p.fill("M50 20 C46 4 66 ${2.0 + 2.0 * p.sway} ${80.0 + 2.0 * p.sway} ${12.0 + 2.0 * p.sway} C70 12 66 18 64 26 Z", rose)
        p.fill("M29 44 C28 24 38 17 50 17 C62 17 72 24 71 44 C71 58 64 66 50 67 C36 66 29 58 29 44 Z", steel)
        p.fill("M34 38 C40 34 60 34 66 38 L65 54 C58 59 42 59 35 54 Z", skin)
        p.face(y = 44.0, spread = 7.5, small = true)
        // The visor is pushed up.
        p.fill("M29 38 C32 26 68 26 71 38 C62 32 38 32 29 38 Z", darkSteel)
        p.line(listOf(t(50.0, 18.0), t(50.0, 28.0)), darkSteel, 2.4)
        p.arm(Side.LEFT, sleeve = steel, hand = darkSteel)
        p.fill(shield(24.0, 82.0, 11.0), indigo)
        p.fill(star(24.0, 81.0, 5.0), gold, outlined = false)
    }

    private fun queen(p: Pen) {
        val hair = rgb(0.45, 0.26, 0.30)
        p.fill("M30 36 C20 50 22 74 30 82 L70 82 C78 74 80 50 70 36 Z", hair)
        p.arm(Side.RIGHT, sleeve = rose, hand = skin) { hand ->
            p.line(listOf(t(hand.x, hand.y - 20.0), t(hand.x, hand.y + 14.0)), gold, 3.0)
            p.fill(circle(hand.x, hand.y - 23.0, 5.0), sage)
        }
        p.robe(rose, trim = white)
        p.arm(Side.LEFT, sleeve = rose, hand = skin)
        p.head(skin)
        p.fill("M31 44 C30 26 42 24 50 26 C58 24 70 26 69 44 C66 36 58 33 50 31 C42 33 34 36 31 44 Z", hair)
        p.face(y = 44.0, lashes = true)
        p.fill("M34 26 L31 9 L41 17 L50 5 L59 17 L69 9 L66 26 C58 22 42 22 34 26 Z", gold)
        for ((x, y, color) in listOf(t(50.0, 18.0, wine), t(40.0, 20.0, sage), t(60.0, 20.0, sage))) { p.dot(x, y, 2.0, color) }
        for ((x, y) in listOf(t(31.0, 9.0), t(50.0, 5.0), t(69.0, 9.0))) { p.fill(circle(x, y, 2.3), white) }
        for (x in listOf(41.0, 47.0, 53.0, 59.0)) { p.dot(x, 69.5 + (if (abs(x - 50.0) < 4.0) 1.5 else 0.0), 1.7, gold) }
    }

    private fun ghost(p: Pen) {
        val s = 2.5 * p.sway
        val sheet = rgb(0.88, 0.90, 1.0)
        p.glow(50.0, 52.0, 34.0, Theme.accent)
        for ((side, x) in listOf(t(-1.0, 27.0), t(1.0, 73.0))) {
            val y = 62.0 - 26.0 * p.lift
            p.fill(limb(x - side * 6.0, 56.0, x + side * 8.0, y, 6.0), sheet)
        }
        p.fill("M24 48 C24 22 36 10 50 10 C64 10 76 22 76 48 L${78.0 + s} 88 C${74.0 + s} 95 ${70.0 + s} 95 ${66.0 + s} 88 C${62.0 + s} 82 ${58.0 + s} 84 ${55.0 + s} 90 C${52.0 + s} 96 ${47.0 + s} 95 ${44.0 + s} 89 C${41.0 + s} 83 ${37.0 + s} 83 ${33.0 + s} 89 C${30.0 + s} 95 ${25.0 + s} 94 ${22.0 + s} 87 Z", sheet)
        p.face(y = 40.0, spread = 9.0)
        // A little bow tie, for good manners.
        p.fill("M50 64 L40 59 V70 Z M50 64 L60 59 V70 Z", rose)
        p.fill(circle(50.0, 64.5, 2.6), rose)
    }

    private fun werewolf(p: Pen) {
        val light = rgb(0.78, 0.74, 0.84)
        p.fill("M66 88 C84 92 92 ${78.0 + 4.0 * p.sway} 88 ${66.0 + 5.0 * p.sway} C82 74 76 76 66 78 Z", fur)
        p.arm(Side.RIGHT, sleeve = fur, hand = fur, claws = true)
        p.fill("M35 66 C28 78 29 92 31 97 L69 97 C71 92 72 78 65 66 Z", fur)
        // A torn waistcoat.
        p.fill("M37 68 C31 78 31 88 32 94 L37 90 L40 95 L44 90 L46 74 Z M63 68 C69 78 69 88 68 94 L63 90 L60 95 L56 90 L54 74 Z", sage)
        p.arm(Side.LEFT, sleeve = fur, hand = fur, claws = true)
        p.fill("M31 34 L26 7 L45 22 Z M69 34 L74 7 L55 22 Z", fur)
        p.fill("M33 26 L30 14 L40 22 Z M67 26 L70 14 L60 22 Z", blush, outlined = false)
        p.fill("M50 19 C64 19 71 28 71 38 L78 46 L71 48 L75 57 L66 57 C61 66 56 69 50 69 C44 69 39 66 34 57 L25 57 L29 48 L22 46 L29 38 C29 28 36 19 50 19 Z", fur)
        p.fill("M50 43 C40 43 36 51 38 57 C41 65 46 67 50 67 C54 67 59 65 62 57 C64 51 60 43 50 43 Z", light, outlined = false)
        p.eyes(y = 38.0, spread = 9.0, color = gold)
        p.fill("M45 45 C47 43 53 43 55 45 C55 49 52 51 50 51 C48 51 45 49 45 45 Z", coal, outlined = false)
        p.mouth(y = 57.0, width = 7.0, fangs = true)
    }

    private fun vampire(p: Pen) {
        val pale = rgb(0.87, 0.87, 0.97)
        // The cape spreads as the arms go up.
        val w = 14.0 * p.lift
        p.fill("M34 62 L${16.0 - w} ${80.0 - 24.0 * p.lift} L${20.0 - w * 0.6} 97 L${80.0 + w * 0.6} 97 L${84.0 + w} ${80.0 - 24.0 * p.lift} L66 62 Z", wine)
        p.arm(Side.RIGHT, sleeve = coal, hand = pale)
        p.fill("M36 66 C31 78 31 92 32 97 L68 97 C69 92 69 78 64 66 Z", coal)
        p.fill("M43 67 L57 67 L52 92 L48 92 Z", white)
        p.fill("M50 72 L42 68 V77 Z M50 72 L58 68 V77 Z", wine)
        p.arm(Side.LEFT, sleeve = coal, hand = pale)
        // The high collar.
        p.fill("M50 72 L30 66 L21 40 L34 52 Z M50 72 L70 66 L79 40 L66 52 Z", wine)
        p.fill("M31 42 L23 34 L32 50 Z M69 42 L77 34 L68 50 Z", pale)
        p.head(pale)
        p.fill("M31 42 C28 20 42 16 50 16 C58 16 72 20 69 42 C66 36 63 32 59 30 L50 40 L41 30 C37 32 34 36 31 42 Z", coal)
        p.face(y = 45.0, iris = wine, fangs = true)
    }

    private fun fairy(p: Pen) {
        // Wings that flutter a little.
        for (s in listOf(-1.0, 1.0)) {
            val wing = p.c.copy()
            wing.translateBy(x = 50.0 + s * 8.0, y = 70.0)
            wing.rotate(s * (4.0 * p.sway + 8.0 * p.lift))
            for ((box, tilt) in listOf(t(Box(x = -9.0, y = -42.0, width = 18.0, height = 42.0), 52.0), t(Box(x = -7.0, y = -28.0, width = 14.0, height = 28.0), 100.0))) {
                val part = wing.copy()
                part.rotate(s * tilt)
                part.stroke(ellipse(box), with = Theme.ink, lineWidth = 2.6)
                part.fill(ellipse(box), with = rgb(0.74, 0.90, 0.96))
                part.fill(ellipse(box.insetBy(dx = 4.0, dy = 8.0)), with = white.opacity(0.7))
            }
        }
        // Long hair behind the shoulders.
        p.fill("M31 36 C25 50 27 64 33 69 L67 69 C73 64 75 50 69 36 Z", gold)
        p.arm(Side.RIGHT, sleeve = sage, hand = skin) { hand ->
            p.line(listOf(t(hand.x, hand.y + 3.0), t(hand.x + 3.0, hand.y - 19.0)), wood, 2.0)
            p.glow(hand.x + 3.0, hand.y - 23.0, 8.0, gold)
            p.fill(star(hand.x + 3.0, hand.y - 23.0, 7.0), gold)
        }
        p.robe(sage, trim = white)
        p.arm(Side.LEFT, sleeve = sage, hand = skin)
        p.head(skin)
        p.fill("M31 44 C28 24 42 19 50 19 C58 19 72 24 69 44 C66 36 60 32 54 30 C48 35 38 36 31 44 Z", gold)
        p.face(y = 45.0, lashes = true)
        // A wreath of flowers.
        for ((x, y) in listOf(t(35.0, 28.0), t(42.0, 23.5), t(50.0, 22.0), t(58.0, 23.5), t(65.0, 28.0))) {
            p.fill(circle(x, y, 3.0), if (x == 42.0 || x == 58.0) rose else white)
            p.dot(x, y, 1.1, gold)
        }
    }

    private fun bard(p: Pen) {
        val hair = rgb(0.90, 0.66, 0.40)
        val leaf = rgb(0.36, 0.58, 0.54)
        p.fill("M31 36 C26 48 27 58 32 62 L68 62 C73 58 74 48 69 36 Z", hair)
        p.robe(leaf, trim = gold)
        p.head(skin)
        p.fill("M31 44 C31 30 40 26 50 27 C62 26 69 32 69 44 C64 38 58 35 46 35 C39 35 34 38 31 44 Z", hair)
        p.face(y = 45.0)
        // A feathered cap.
        p.fill("M66 22 C72 6 84 ${4.0 + 2.0 * p.sway} 90 ${3.0 + 3.0 * p.sway} C88 14 80 22 68 26 Z", rose)
        p.fill("M28 31 C28 14 46 8 58 12 C70 15 74 22 73 29 C60 24 42 25 28 31 Z", leaf)
        p.fill("M27 32 C40 24 62 23 74 29 C73 33 72 34 71 34 C60 29 42 30 29 36 Z", gold)
        // The lute, strummed by the right hand.
        p.line(listOf(t(59.0, 80.0), t(86.0, 62.0)), wood, 5.0)
        p.line(listOf(t(84.0, 59.0), t(90.0, 65.0)), wood, 4.0)
        p.fill("M62 78 C64 90 50 99 38 95 C28 91 28 80 38 76 C48 73 54 70 62 78 Z", rgb(0.80, 0.56, 0.38))
        p.dot(46.0, 85.0, 4.0, coal)
        p.line(listOf(t(38.0, 87.0), t(86.0, 62.0)), white, 0.9, outlined = false)
        p.fill(limb(66.0, 70.0, 78.0, 69.0, 4.0), leaf)
        p.fill(circle(79.0, 68.0, 3.8), skin)
        p.fill(limb(35.0, 71.0, 42.0 + 2.0 * p.sway, 84.0 - 6.0 * p.lift, 4.0), leaf)
        p.fill(circle(43.0 + 2.0 * p.sway, 85.0 - 6.0 * p.lift, 3.8), skin)
    }

    private fun robot(p: Pen) {
        // An antenna whose light swings.
        p.line(listOf(t(50.0, 24.0), t(50.0 + 3.0 * p.sway, 10.0)), darkSteel, 2.6)
        p.glow(50.0 + 3.0 * p.sway, 9.0, 7.0, gold)
        p.fill(circle(50.0 + 3.0 * p.sway, 9.0, 3.6), gold)
        p.arm(Side.RIGHT, sleeve = darkSteel, hand = steel)
        p.fill("M34 68 L66 68 L70 97 L30 97 Z", steel)
        p.fill("M41 74 L59 74 L59 88 L41 88 Z", indigo)
        p.line(listOf(t(44.0, 81.0), t(47.5, 81.0), t(49.5, 77.0), t(52.0, 85.0), t(54.0, 81.0), t(56.5, 81.0)), sage, 1.6, outlined = false)
        p.arm(Side.LEFT, sleeve = darkSteel, hand = steel)
        for (x in listOf(27.0, 73.0)) { p.fill(circle(x, 44.0, 5.0), darkSteel) }
        p.fill("M36 22 L64 22 L71 29 L71 60 L64 67 L36 67 L29 60 L29 29 Z", steel)
        // The face is a screen.
        p.fill("M37 31 L63 31 L66 34 L66 56 L63 59 L37 59 L34 56 L34 34 Z", coal)
        p.led(y = 41.5, spread = 8.0)
    }

    private fun hacker(p: Pen) {
        p.arm(Side.RIGHT, sleeve = plum, hand = skin) { hand ->
            // A small screen floats above one hand.
            p.glow(hand.x, hand.y - 18.0, 12.0, sage)
            p.fill("M${hand.x - 10.0} ${hand.y - 26.0} h20 v14 h-20 Z", coal)
            for ((row, width) in listOf(t(0.0, 11.0), t(1.0, 7.0), t(2.0, 13.0))) {
                p.line(listOf(t(hand.x - 7.0, hand.y - 22.5 + 3.4 * row), t(hand.x - 7.0 + width, hand.y - 22.5 + 3.4 * row)), sage, 1.3, outlined = false)
            }
        }
        p.fill("M36 66 C29 78 28 90 28 97 L72 97 C72 90 71 78 64 66 Z", plum)
        p.line(listOf(t(50.0, 72.0), t(50.0, 97.0)), rose, 1.8, outlined = false)
        p.arm(Side.LEFT, sleeve = plum, hand = skin)
        // The hood goes round the head, with a bright lining.
        p.fill("M50 12 C28 12 22 32 24 50 C25 62 34 70 50 72 C66 70 75 62 76 50 C78 32 72 12 50 12 Z", plum)
        p.fill("M50 20 C35 20 30 32 31 46 C32 58 40 66 50 66 C60 66 68 58 69 46 C70 32 65 20 50 20 Z", rose, outlined = false)
        p.fill("M50 23 C38 23 33 33 34 46 C35 57 42 64 50 64 C58 64 65 57 66 46 C67 33 62 23 50 23 Z", skin, outlined = false)
        p.fill("M34 38 C36 26 44 23 50 23 C58 23 64 27 66 38 C60 32 54 34 48 30 C46 35 40 36 34 38 Z", coal, outlined = false)
        p.face(y = 45.0, spread = 7.5)
        // Glasses pushed up a little, tinted by the screen.
        for (x in listOf(42.5, 57.5)) { p.c.stroke(circle(x, 45.0, 6.0), with = sage, lineWidth = 1.6) }
        p.line(listOf(t(48.5, 45.0), t(51.5, 45.0)), sage, 1.6, outlined = false)
        // Drawstrings.
        for (side in listOf(-1.0, 1.0)) { p.line(listOf(t(50.0 + side * 7.0, 70.0), t(50.0 + side * (8.0 + p.sway * side), 82.0)), white, 1.6, outlined = false) }
    }

    private fun idol(p: Pen) {
        // Twin tails of bright hair, tied with lights.
        for (s in listOf(-1.0, 1.0)) {
            val end = 50.0 + s * (39.0 + 2.0 * p.sway * s)
            p.fill("M${50.0 + s * 16.0} 28 C${50.0 + s * 44.0} 26 ${50.0 + s * 46.0} 62 ${end} 88 C${50.0 + s * 30.0} 80 ${50.0 + s * 26.0} 54 ${50.0 + s * 14.0} 42 Z", rose)
        }
        p.arm(Side.RIGHT, sleeve = white, hand = skin) { hand ->
            p.line(listOf(t(hand.x, hand.y + 4.0), t(hand.x, hand.y - 11.0)), coal, 3.6)
            p.fill(circle(hand.x, hand.y - 14.0, 4.4), steel)
        }
        p.robe(indigo, trim = sage)
        p.arm(Side.LEFT, sleeve = white, hand = skin)
        p.head(skin)
        p.fill("M30 46 C27 24 40 18 50 18 C60 18 73 24 70 46 C68 37 65 33 61 31 C57 34 53 33 50 29 C47 33 43 34 39 31 C35 33 32 37 30 46 Z", rose)
        for (x in listOf(31.0, 69.0)) { p.fill(circle(x, 28.0, 4.0), sage) }
        p.face(y = 45.0)
        p.fill(star(61.0, 25.0, 4.4), gold)
    }

    private fun drone(p: Pen) {
        // Two rotors, blurred as they spin.
        for (s in listOf(-1.0, 1.0)) {
            val x = 50.0 + s * 34.0
            val tilt = 3.0 * p.lift
            p.line(listOf(t(50.0 + s * 20.0, 46.0), t(x, 34.0 - tilt)), darkSteel, 4.0)
            p.c.fill(ellipse(Box(x = x - 17.0, y = 24.5 - tilt, width = 34.0, height = 6.0)), with = sage.opacity(0.35))
            p.line(listOf(t(x - 13.0 * p.sway, 27.5 - tilt), t(x + 13.0 * p.sway, 27.5 - tilt)), white, 1.8, outlined = false)
            p.fill("M${x - 4.0} ${29.0 - tilt} h8 v7 h-8 Z", steel)
        }
        // It carries a map pin in its claws.
        for (s in listOf(-1.0, 1.0)) { p.line(listOf(t(50.0 + s * 10.0, 66.0), t(50.0 + s * 13.0, 76.0), t(50.0 + s * 6.0, 81.0)), darkSteel, 2.6) }
        p.fill("M50 97 C44 90 42 87 42 83 C42 78 46 75 50 75 C54 75 58 78 58 83 C58 87 56 90 50 97 Z", rose)
        p.dot(50.0, 83.0, 2.8, white)
        p.fill("M24 48 C24 32 36 26 50 26 C64 26 76 32 76 48 C76 62 64 69 50 69 C36 69 24 62 24 48 Z", steel)
        p.fill("M31 47 C31 37 40 34 50 34 C60 34 69 37 69 47 C69 57 60 61 50 61 C40 61 31 57 31 47 Z", coal)
        p.led(y = 45.0, spread = 9.0)
        p.dot(50.0, 30.0, 1.8, if (p.mood == Mood.SAD) rose else gold)
    }

    private fun biker(p: Pen) {
        // A scarf streams behind.
        p.fill("M40 66 C28 60 20 ${70.0 + 4.0 * p.sway} 6 ${62.0 + 5.0 * p.sway} C10 72 8 74 4 ${78.0 + 4.0 * p.sway} C20 80 30 78 42 74 Z", gold)
        p.arm(Side.RIGHT, sleeve = coal, hand = rose)
        p.fill("M36 66 C29 78 29 90 30 97 L70 97 C71 90 71 78 64 66 Z", coal)
        p.line(listOf(t(50.0, 70.0), t(50.0, 97.0)), steel, 1.6, outlined = false)
        p.line(listOf(t(35.0, 82.0), t(43.0, 79.0)), rose, 2.2, outlined = false)
        p.line(listOf(t(65.0, 82.0), t(57.0, 79.0)), rose, 2.2, outlined = false)
        p.arm(Side.LEFT, sleeve = coal, hand = rose)
        p.fill("M38 64 C44 70 56 70 62 64 L63 70 C56 76 44 76 37 70 Z", gold)
        p.fill("M27 43 C26 22 38 13 50 13 C62 13 74 22 73 43 C73 58 65 67 50 67 C35 67 27 58 27 43 Z", indigo)
        // A lightning stripe over the top.
        p.fill("M46 13 L54 13 L52 20 L56 20 L48 31 L50 23 L45 23 Z", gold, outlined = false)
        p.fill("M32 37 C40 32 60 32 68 37 L67 54 C60 60 40 60 33 54 Z", skin)
        p.face(y = 44.0, spread = 8.0, small = true)
        // The visor, pushed up and shining.
        p.fill("M29 36 C33 25 67 25 71 36 C62 30 38 30 29 36 Z", sage)
    }

    // Its left half, as you look at it, seems human. The right half is the machine. `lit` picks one out and dims the other.
    private fun android(p: Pen, lit: Side? = null) {
        val light = if (lit == Side.LEFT) sage else rose
        if (lit != null) { p.glow(50.0 + lit.sign * 17.0, 44.0, 21.0, light) }
        p.arm(Side.RIGHT, sleeve = coal, hand = steel)
        p.fill("M36 66 C31 78 31 92 32 97 L68 97 C69 92 69 78 64 66 Z", coal)
        p.fill("M43 67 L57 67 L52 90 L48 90 Z", white)
        p.fill("M48.4 70 L51.6 70 L53 86 L50 90 L47 86 Z", rose)
        p.arm(Side.LEFT, sleeve = coal, hand = skin)
        p.head(skin)
        // Half of the face is only a mask, and it is off.
        p.fill("M50 24 C61 24 69 28 69 42 C69 56 61 65 50 65 L53 58 L49 51 L53 44 L49 36 Z", darkSteel)
        p.fill("M31 42 C28 22 40 16 50 16 L51 30 C42 30 36 34 31 42 Z", plum)
        p.line(listOf(t(56.0, 30.0), t(63.0, 34.0)), steel, 1.4, outlined = false)
        p.line(listOf(t(58.0, 57.0), t(64.0, 53.0)), steel, 1.4, outlined = false)
        for ((x, y) in listOf(t(56.0, 30.0), t(64.0, 53.0))) { p.dot(x, y, 1.5, steel) }
        p.face(y = 44.0, mouth = false)
        p.fill(circle(58.0, 44.0, 5.0), coal, outlined = false)
        if (p.mood == Mood.HAPPY || p.blink) { p.line(listOf(t(55.0, 45.0), t(58.0, if (p.mood == Mood.HAPPY) 42.0 else 45.0), t(61.0, 45.0)), rose, 1.8, outlined = false) }
        else { p.glow(58.0, 44.0, 4.5, rose); p.dot(58.0, 44.0, 2.7, rose) }
        p.mouth(y = 55.0, width = 5.0)
        if (lit == null) return
        val human = "M50 16 C40 16 28 22 31 42 C31 56 39 65 50 65 L53 58 L49 51 L53 44 L49 36 Z"
        val machine = "M50 24 C61 24 69 28 69 42 C69 56 61 65 50 65 L53 58 L49 51 L53 44 L49 36 Z"
        p.fill(if (lit == Side.LEFT) machine else human, coal.opacity(0.62), outlined = false)
        val edge = if (lit == Side.LEFT) "M50 16 C40 16 28 22 31 42 C31 56 39 65 50 65" else "M50 24 C61 24 69 28 69 42 C69 56 61 65 50 65"
        p.c.stroke(path(edge), with = light, style = StrokeStyle(lineWidth = 2.6, lineCap = RoundCap))
    }

    private fun engineer(p: Pen) {
        p.fill(circle(50.0, 15.0, 9.0), sage)
        p.arm(Side.RIGHT, sleeve = white, hand = skin) { hand ->
            // Code that hangs in the air.
            p.glow(hand.x, hand.y - 18.0, 11.0, sage)
            for (s in listOf(-1.0, 1.0)) {
                p.line(listOf(t(hand.x + s * 4.0, hand.y - 25.0), t(hand.x + s * 9.0, hand.y - 18.0), t(hand.x + s * 4.0, hand.y - 11.0)), sage, 2.4, outlined = false)
            }
            p.dot(hand.x, hand.y - 18.0 + p.sway, 1.7, gold)
        }
        p.robe(white, trim = steel)
        p.fill("M43 65 L57 65 L50 78 Z", indigo)
        p.arm(Side.LEFT, sleeve = white, hand = skin)
        p.head(skin)
        p.fill("M31 45 C28 24 42 19 50 19 C58 19 72 24 69 45 C66 37 62 34 50 34 C38 34 34 37 31 45 Z", sage)
        // Goggles, pushed up.
        p.line(listOf(t(31.0, 29.0), t(69.0, 29.0)), coal, 3.0)
        for (x in listOf(42.0, 58.0)) { p.fill(circle(x, 28.0, 6.4), steel); p.dot(x, 28.0, 4.0, gold); p.dot(x + 1.4, 26.6, 1.1, white) }
        p.face(y = 46.0)
    }

    private fun dj(p: Pen) {
        p.arm(Side.RIGHT, sleeve = rose, hand = skin)
        p.fill("M36 66 C29 78 29 90 30 97 L70 97 C71 90 71 78 64 66 Z", rose)
        p.head(skin)
        // Spiked hair, and headphones that glow.
        p.fill("M32 40 L28 24 L37 27 L38 13 L47 21 L53 8 L58 20 L68 13 L66 26 L74 25 L68 40 C64 33 58 31 50 31 C42 31 36 33 32 40 Z", gold)
        p.c.stroke(path("M28 44 C26 14 74 14 72 44"), with = Theme.ink, style = StrokeStyle(lineWidth = 6.4, lineCap = RoundCap))
        p.c.stroke(path("M28 44 C26 14 74 14 72 44"), with = indigo, style = StrokeStyle(lineWidth = 3.8, lineCap = RoundCap))
        for (x in listOf(27.0, 73.0)) { p.fill("M${x - 5.0} 39 h10 v15 h-10 Z", indigo); p.dot(x, 46.5, 2.8, sage) }
        p.face(y = 45.0)
        // The decks, with one hand on a record.
        p.fill("M16 80 L84 80 L88 97 L12 97 Z", coal)
        for ((x, turn) in listOf(t(31.0, 1.0), t(69.0, -1.0))) {
            p.fill(ellipse(Box(x = x - 12.0, y = 80.0, width = 24.0, height = 13.0)), darkSteel)
            p.dot(x, 86.5, 2.4, if (turn > 0.0) sage else gold)
            p.line(listOf(t(x + 4.0 * turn * p.sway, 84.5), t(x + 9.0 * turn * p.sway, 83.0)), white, 1.0, outlined = false)
        }
        for ((i, x) in listOf(44.0, 48.0, 52.0, 56.0).withIndex()) {
            p.line(listOf(t(x, 93.0), t(x, 90.0 - 4.0 * abs(p.sway + (i % 2).toDouble() * 0.6 - 0.3))), sage, 2.0, outlined = false)
        }
        p.fill(limb(37.0, 71.0, 27.0 + 2.0 * p.sway, 82.0 - 14.0 * p.lift, 4.6), rose)
        p.fill(circle(26.0 + 2.0 * p.sway, 83.0 - 15.0 * p.lift, 4.2), skin)
    }

    // Shared parts

    private enum class Side(val sign: Double) { LEFT(-1.0), RIGHT(1.0) }

    private class Pen(val c: Art, val mood: Mood, val lift: Double, val sway: Double, val blink: Boolean) {
        fun fill(path: Outline, color: Color, outlined: Boolean = true) {
            if (outlined) { c.stroke(path, with = Theme.ink, style = StrokeStyle(lineWidth = 2.6, lineJoin = RoundJoin)) }
            c.fill(path, with = color)
        }

        fun fill(drawing: String, color: Color, outlined: Boolean = true) { fill(CharacterArt.path(drawing), color, outlined = outlined) }

        fun dot(x: Double, y: Double, r: Double, color: Color) { fill(circle(x, y, r), color, outlined = false) }

        fun line(points: List<Pair<Double, Double>>, color: Color, width: Double, outlined: Boolean = true) {
            val path = outline { it.addLines(points.map { Point(it.first, y = it.second) }) }
            fun style(wide: Double) = StrokeStyle(lineWidth = wide, lineCap = RoundCap, lineJoin = RoundJoin)
            if (outlined) { c.stroke(path, with = Theme.ink, style = style(width + 2.6)) }
            c.stroke(path, with = color, style = style(width))
        }

        fun glow(x: Double, y: Double, r: Double, color: Color) {
            c.fill(circle(x, y, r * 1.6), with = RadialInk(colors = listOf(color.opacity(0.55), color.opacity(0.0)), center = Point(x, y = y), endRadius = r * 1.6))
        }

        fun head(color: Color) {
            fill(circle(30.5, 47.0, 3.4), color)
            fill(circle(69.5, 47.0, 3.4), color)
            fill("M31 42 C31 28 39 24 50 24 C61 24 69 28 69 42 C69 56 61 65 50 65 C39 65 31 56 31 42 Z", color)
        }

        fun robe(color: Color, trim: Color) {
            fill("M38 64 C30 74 26 88 25 97 L75 97 C74 88 70 74 62 64 Z", color)
            fill("M25.4 93 L25 97 L75 97 L74.6 93 Z", trim, outlined = false)
            line(listOf(t(50.0, 68.0), t(50.0, 92.0)), trim, 1.8, outlined = false)
        }

        fun arm(side: Side, sleeve: Color, hand: Color, claws: Boolean = false, holding: (Point) -> Unit = {}) {
            val s = side.sign
            val x = 50.0 + s * (30.0 + 2.0 * lift)
            val y = 82.0 - 24.0 * lift
            holding(Point(x, y))
            fill(limb(50.0 + s * 14.0, 71.0, x - s * 2.0, y - 1.0, 5.0), sleeve)
            fill(circle(x, y, 4.6), hand)
            if (claws) { for (d in listOf(-2.6, 0.0, 2.6)) { line(listOf(t(x + d, y - 3.0), t(x + d * 1.3, y - 7.0)), white, 1.2, outlined = false) } }
        }

        fun hat(color: Color, band: Color, tip: Pair<Double, Double>) {
            fill("M34 27 C40 18 ${tip.first - 14.0} 6 ${tip.first} ${tip.second} C${tip.first - 2.0} 10 62 16 66 27 Z", color)
            fill("M33.6 28 C36 22 38 21 39 20 C46 23 56 23 63 20 C64 21 65 23 66.4 28 Z", band)
            fill("M18 30 C28 21 72 21 82 30 C76 36 64 33 50 33 C36 33 24 36 18 30 Z", color)
        }

        fun face(y: Double, spread: Double = 8.0, small: Boolean = false, mouth: Boolean = true, lashes: Boolean = false,
                  iris: Color? = null, fangs: Boolean = false) {
            for (s in listOf(-1.0, 1.0)) {
                c.fill(circle(50.0 + s * (spread + 5.0), y + 6.5, if (small) 2.2 else 3.0), with = blush.opacity(0.45))
                if (lashes && !closed) { line(listOf(t(50.0 + s * (spread + 2.0), y - 3.0), t(50.0 + s * (spread + 5.0), y - 5.0)), coal, 1.3, outlined = false) }
            }
            eyes(y = y, spread = spread, color = iris ?: coal)
            if (mouth) { mouth(y = y + (if (small) 8.0 else 10.0), width = if (small) 4.5 else 6.0, fangs = fangs) }
        }

        // A face made of lights, on a screen.
        fun led(y: Double, spread: Double) {
            val glow = if (mood == Mood.SAD) rose else sage
            for (x in listOf(50.0 - spread, 50.0 + spread)) {
                if (mood == Mood.HAPPY) {
                    line(listOf(t(x - 4.0, y + 2.5), t(x, y - 1.5), t(x + 4.0, y + 2.5)), glow, 2.6, outlined = false)
                } else {
                    line(if (blink) listOf(t(x - 3.0, y + 0.5), t(x + 3.0, y + 0.5)) else listOf(t(x, y - 2.5), t(x, y + 2.5)), glow, if (blink) 2.0 else 4.6, outlined = false)
                }
            }
            val bend = if (mood == Mood.SAD) -3.0 else if (mood == Mood.HAPPY) 4.0 else 1.5
            line(listOf(t(44.0, y + 10.0), t(47.0, y + 10.0 + bend), t(53.0, y + 10.0 + bend), t(56.0, y + 10.0)), glow, 1.8, outlined = false)
        }

        private val closed get() = blink || mood == Mood.HAPPY

        fun eyes(y: Double, spread: Double, color: Color) {
            for (s in listOf(-1.0, 1.0)) {
                val x = 50.0 + s * spread
                if (closed) {
                    // Happy eyes curve up, a blink curves down.
                    val bend = if (mood == Mood.HAPPY) -4.0 else 2.0
                    stroke("M${x - 3.4} ${y + 1.0} Q${x} ${y + 1.0 + bend * 1.4} ${x + 3.4} ${y + 1.0}", 1.9)
                } else {
                    val ink = if (color == coal) coal else color
                    c.fill(ellipse(Box(x = x - 2.9, y = y - 3.8, width = 5.8, height = 7.6)), with = ink)
                    if (color != coal) { c.fill(ellipse(Box(x = x - 1.4, y = y - 2.2, width = 2.8, height = 4.8)), with = coal) }
                    c.fill(circle(x + 1.0, y - 1.7, 1.1), with = White)
                }
                if (mood == Mood.SAD) { stroke("M${x - s * 3.6} ${y - 8.4} L${x + s * 3.4} ${y - 6.0}", 1.6) }
            }
        }

        fun mouth(y: Double, width: Double, fangs: Boolean = false) {
            when (mood) {
                Mood.CALM -> stroke("M${50.0 - width * 0.7} ${y} Q50 ${y + 3.2} ${50.0 + width * 0.7} ${y}", 1.7)
                Mood.SAD -> stroke("M${50.0 - width * 0.6} ${y + 2.4} Q50 ${y - 1.6} ${50.0 + width * 0.6} ${y + 2.4}", 1.7)
                Mood.HAPPY -> c.fill(path("M${50.0 - width} ${y - 1.0} Q50 ${y + 1.0} ${50.0 + width} ${y - 1.0} Q${50.0 + width * 0.7} ${y + 7.0} 50 ${y + 7.0} Q${50.0 - width * 0.7} ${y + 7.0} ${50.0 - width} ${y - 1.0} Z"), with = wine)
            }
            if (fangs) {
                for (s in listOf(-1.0, 1.0)) {
                    val x = 50.0 + s * width * 0.5
                    val top = if (mood == Mood.SAD) y + 0.6 else y + (if (mood == Mood.CALM) 1.6 else 0.0)
                    c.fill(path("M${x - 1.4} ${top} L${x + 1.4} ${top} L${x} ${top + 3.6} Z"), with = White)
                }
            }
        }

        private fun stroke(drawing: String, width: Double) {
            c.stroke(path(drawing), with = coal, style = StrokeStyle(lineWidth = width, lineCap = RoundCap, lineJoin = RoundJoin))
        }
    }

    internal fun circle(x: Double, y: Double, r: Double): Outline {
        return ellipse(Box(x = x - r, y = y - r, width = 2.0 * r, height = 2.0 * r))
    }

    internal fun limb(x0: Double, y0: Double, x1: Double, y1: Double, r: Double): Outline {
        return outline { it.move(to = Point(x0, y = y0)); it.addLine(to = Point(x1, y = y1)) }
            .strokedPath(StrokeStyle(lineWidth = 2.0 * r, lineCap = RoundCap))
    }

    private fun shield(x: Double, y: Double, r: Double): Outline {
        return path("M${x - r} ${y - r} Q${x} ${y - r * 1.35} ${x + r} ${y - r} C${x + r} ${y + r * 0.4} ${x + r * 0.6} ${y + r} ${x} ${y + r * 1.3} C${x - r * 0.6} ${y + r} ${x - r} ${y + r * 0.4} ${x - r} ${y - r} Z")
    }

    private fun star(x: Double, y: Double, r: Double): Outline {
        return outline { p ->
            for (i in 0 until 10) {
                val angle = (i).toDouble() * PI / 5.0 - PI / 2.0
                val length = if (i % 2 == 0) r else r * 0.45
                val spot = Point(x + cos(angle) * length, y = y + sin(angle) * length)
                if (i == 0) { p.move(to = spot) } else { p.addLine(to = spot) }
            }
            p.closeSubpath()
        }
    }

    private val drawings = HashMap<String, Outline>()

    /** Reads the drawing commands M, L, H, V, C, Q and Z, plus lowercase h and v. Those without moving parts are kept. */
    internal fun path(text: String): Outline = synchronized(drawings) { drawings[text] } ?: read(text).also {
        synchronized(drawings) { if (drawings.size < 600) drawings[text] = it }
    }

    private fun read(text: String): Outline {
        val numbers = DoubleArray(6)
        var i = 0
        fun skip() { while (i < text.length && (text[i] == ' ' || text[i] == ',')) i++ }
        fun next(): Double {
            skip()
            val start = i
            while (i < text.length && (text[i].isDigit() || text[i] in ".-E")) i++
            return text.substring(start, i).toDouble()
        }
        fun take(count: Int) { for (index in 0 until count) numbers[index] = next() }
        val p = Outline()
        var command = 'M'
        var x = 0.0
        var y = 0.0
        while (true) {
            skip()
            if (i >= text.length) return p
            if (text[i].isLetter()) command = text[i++]
            when (command) {
                'M', 'L' -> { x = next(); y = next(); if (command == 'M') p.move(Point(x, y)) else p.addLine(Point(x, y)); command = 'L' }
                'H' -> { x = next(); p.addLine(Point(x, y)) }
                'V' -> { y = next(); p.addLine(Point(x, y)) }
                'h' -> { x += next(); p.addLine(Point(x, y)) }
                'v' -> { y += next(); p.addLine(Point(x, y)) }
                'C' -> { take(6); x = numbers[4]; y = numbers[5]; p.addCurve(Point(x, y), Point(numbers[0], numbers[1]), Point(numbers[2], numbers[3])) }
                'Q' -> { take(4); x = numbers[2]; y = numbers[3]; p.addQuadCurve(Point(x, y), Point(numbers[0], numbers[1])) }
                else -> p.closeSubpath()
            }
        }
    }
}
