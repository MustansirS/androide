package com.frenchgate.app.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Color.Companion.White
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/**
 * The cast of Eclipse: eight species, each from a world with its own light. They don't smile or wave.
 * A right answer makes their light flare, and a wrong one drains it.
 */
object AlienArt {
    /** The light a species, or a planet, is seen by. */
    class World(val light: Color, val back: Color, val body: Color, val deep: Color, val from: Double = 1.0) {
        fun lit(c: Art, power: Double = 1.0, unit: Double = 1.0) = Lit(c, light, back, body, deep, power, from, unit)
    }

    private val mind = World(hex(0xB69CFF), hex(0x4FD8FF), hex(0x2A1F52), hex(0x07060F))
    val ember = World(hex(0xFF6A3D), hex(0xFFD0A0), hex(0x3A1710), hex(0x0A0505))
    val gold = World(hex(0xFFD27A), hex(0xFFF3D6), hex(0x3A2C12), hex(0x090704))
    val sea = World(hex(0x4FF0E0), hex(0x3D7BFF), hex(0x0F4A55), hex(0x041016))
    private val plains = World(hex(0xB8FF4A), hex(0x3DFFB0), hex(0x22350F), hex(0x060A04))
    private val ice = World(hex(0xDFF0FF), hex(0x7FB4FF), hex(0x33465C), hex(0x0A0F16))
    private val blood = World(hex(0xFF3355), hex(0xFF9A5A), hex(0x470B1C), hex(0x0E0306), from = -1.0)
    val sound = World(hex(0xFF6FC4), hex(0xFFB3A0), hex(0x4A1240), hex(0x0F0410))
    private val crystal = hex(0xC3D6FF)

    private enum class Half { ICE, BLOOD }

    /** `lift` 0 to 1 is how far the light flares, and `sway` -1 to 1 moves whatever drifts. */
    private class State(val c: Art, val isSad: Boolean, val lift: Double, val sway: Double, val blink: Boolean) {
        val power get() = if (isSad) 0.38 else 1 + 0.6 * lift
        /** For what is lit even in the dark, such as eyes. */
        val glow get() = if (blink) 0.12 else if (isSad) 0.45 else 1.0
    }

    /** The figures are drawn 260 wide and 320 tall, and shown in the cast's 100 × 100 square. */
    fun draw(alien: CastMember, context: Art, mood: Mood, lift: Double, sway: Double, blink: Boolean) {
        val c = context.copy()
        c.translateBy(9.4, 0.0)
        c.scaleBy(0.3125, 0.3125)
        val state = State(c, mood == Mood.SAD, if (mood == Mood.HAPPY) lift else 0.0, sway, blink)
        when (alien) {
            CastMember.ARCHIVIST -> archivist(state)
            CastMember.SENTINEL -> sentinel(state)
            CastMember.SOVEREIGN -> sovereign(state)
            CastMember.DRIFTER -> drifter(state)
            CastMember.RUNNER -> runner(state)
            CastMember.MIMIC_TRUE -> mimic(state, Half.ICE)
            CastMember.MIMIC_FALSE -> mimic(state, Half.BLOOD)
            CastMember.ARCHITECT -> architect(state)
            CastMember.VOICE -> voice(state)
            else -> mimic(state)
        }
    }

    private fun hex(value: Int) = rgb((value shr 16) / 255.0, (value shr 8 and 255) / 255.0, (value and 255) / 255.0)
    private fun path(text: String) = CharacterArt.path(text)
    private fun mirrored(path: Outline) = path.moved(260.0, 0.0, across = -1.0)
    private fun joined(paths: List<Outline>) = outline { p -> paths.forEach(p::addPath) }
    private fun joined(vararg paths: Outline) = joined(paths.toList())
    private fun circle(x: Double, y: Double, r: Double) = ellipse(Box(x - r, y - r, 2 * r, 2 * r))
    /** Pairs of x and y. */
    private fun polygon(vararg spots: Double) = outline { p ->
        p.addLines(List(spots.size / 2) { Point(spots[2 * it], spots[2 * it + 1]) })
        p.closeSubpath()
    }
    private fun corners(spots: String) = polygon(*spots.split(" ").map { it.toDouble() }.toDoubleArray())

    // The Archivist. Every word it hears becomes a star inside its skull.

    private val shoulders = path("M130 238 C162 240 192 262 202 312 L58 312 C68 262 98 240 130 238 Z")
    private val neck = path("M117 196 C120 222 116 240 106 252 L154 252 C144 240 140 222 143 196 Z")
    private val skull = path("M130 6 C216 6 240 72 216 122 C202 152 180 168 164 194 C154 212 142 222 130 224 C118 222 106 212 96 194 C80 168 58 152 44 122 C20 72 44 6 130 6 Z")
    private val leftEye = path("M68 138 C88 130 114 150 119 178 C98 182 74 166 68 138 Z")
    private val rightEye = mirrored(leftEye)
    private val stars = listOf(
        t(96.0, 101.0, 1.3), t(135.0, 87.0, 1.3), t(111.0, 33.0, 1.8), t(167.0, 77.0, 1.8), t(194.0, 74.0, 1.8), t(180.0, 93.0, 1.8), t(90.0, 65.0, 2.6), t(187.0, 63.0, 1.8),
        t(123.0, 45.0, 1.8), t(130.0, 105.0, 1.3), t(107.0, 57.0, 2.6), t(71.0, 56.0, 1.8), t(60.0, 74.0, 1.3), t(190.0, 47.0, 2.6), t(157.0, 114.0, 2.6), t(126.0, 122.0, 1.3),
        t(156.0, 68.0, 1.3), t(157.0, 99.0, 1.3), t(121.0, 80.0, 1.8), t(82.0, 75.0, 1.8), t(136.0, 52.0, 1.8), t(130.0, 65.0, 2.6), t(173.0, 65.0, 1.8), t(107.0, 112.0, 1.8),
        t(134.0, 36.0, 1.3), t(89.0, 47.0, 2.6), t(170.0, 45.0, 1.3), t(110.0, 94.0, 1.3), t(75.0, 43.0, 2.6), t(77.0, 91.0, 1.3))
    private val sky = joined(stars.map { circle(it.first, it.second, it.third) })
    private val haloes = joined(stars.map { circle(it.first, it.second, it.third * 2.4) })
    /** Each star is linked to the two nearest. */
    private val links = outline { p ->
        for ((i, a) in stars.withIndex()) {
            for (b in stars.filterIndexed { j, _ -> j != i }.sortedBy { hypot(it.first - a.first, it.second - a.second) }.take(2)) {
                p.addLines(listOf(Point(a.first, a.second), Point(b.first, b.second)))
            }
        }
    }

    private fun archivist(s: State) {
        val lit = mind.lit(s.c, power = s.power)
        lit.shape(shoulders)
        lit.shape(neck)
        lit.shape(skull, RadialInk(listOf(hex(0x3A2B8C), hex(0x1A1444), hex(0x0A0818)), Point(130.0, 85.0), 124.0))
        val seen = if (s.isSad) 0.25 else 1.0
        s.c.stroke(links, mind.back.opacity((0.45 + 0.4 * s.lift) * seen), 0.9 + 0.7 * s.lift)
        val haze = s.c.copy()
        haze.blur(5.0)
        haze.fill(haloes, mind.back.opacity((0.6 + 0.12 * s.sway) * seen))
        s.c.fill(sky, hex(0xEAFCFF).opacity(if (s.isSad) 0.4 else 1.0))
        // What you just learned: new, brighter stars.
        if (s.lift > 0) for ((x, y, r) in listOf(t(148.0, 26.0, 5.0), t(98.0, 80.0, 4.0), t(176.0, 106.0, 4.4), t(64.0, 64.0, 3.6), t(143.0, 74.0, 4.0))) {
            val far = r * 2.6 * s.lift
            mind.lit(s.c).spark(Living.star(Box(x - far, y - far, 2 * far, 2 * far)), White, s.lift)
        }
        for ((eye, x) in listOf(t(leftEye, 86.0), t(rightEye, 148.0))) {
            s.c.fill(eye, hex(0x020106))
            s.c.stroke(eye, mind.light.opacity(0.55), 1.0)
            if (s.blink) { s.c.fill(eye, mind.body.opacity(0.9)); continue }
            val shine = s.c.copy()
            shine.translateBy(x, 148.0)
            shine.rotate(32.0)
            shine.fill(ellipse(Box(-7.0, -2.4, 14.0, 4.8)), White.opacity(if (s.isSad) 0.3 else 0.8))
        }
    }

    // The Sentinel. A walking slab of cracked rock, with lava showing through.

    private val lava = joined(corners("82 40 122 16 172 32 190 72 212 110 218 192 190 236 108 240 72 240 38 204 34 118 62 84"),
        corners("68 230 106 230 100 262 72 262"), corners("142 230 188 230 186 262 146 262"))
    private val rock = joined(
        // The brow, with the eyes in the crack below it.
        corners("80 38 122 12 174 30 194 68 160 82 141 79 127 87 98 78 60 84"),
        // The chest in uneven plates.
        corners("57 92 97 91 126 100 131 131 109 175 40 163 31 118"),
        corners("132 99 161 95 197 78 216 110 219 149 161 139 138 127"),
        corners("138 137 158 147 220 157 222 194 177 205 122 195 117 178"),
        corners("39 171 109 183 114 200 104 242 68 243 34 205"),
        corners("121 203 176 213 219 202 192 239 111 242"),
        // Legs like stumps.
        corners("64 252 84 249 107 253 113 284 108 312 52 312 56 276"),
        corners("141 251 166 254 190 248 201 280 206 312 135 312 136 280"))
    /** An arm is two boulders that hang beside the body. */
    private val leftArm = joined(corners("6 96 24 84 27 126 29 172 12 180 -6 134"), corners("2 190 31 181 38 220 23 252 -5 240 -8 212"))
    private val rightArm = joined(corners("224 92 244 98 262 142 252 184 229 176 226 134"), corners("230 186 256 194 267 234 244 258 224 234"))
    private val sentinelEyes = joined(corners("74 86.5 98 80 122 89 121 95 98 88.5"), corners("136 88 144 81 160 84 186 74 184 80 161 92 138 95"))
    private val sparks = joined(circle(84.0, 26.0, 2.4), circle(150.0, 8.0, 1.8), circle(203.0, 44.0, 2.6), circle(46.0, 62.0, 1.8), circle(222.0, 70.0, 1.6), circle(20.0, 66.0, 2.2))

    private fun sentinel(s: State) {
        val heat = if (s.isSad) 0.25 else 0.86 + 0.08 * s.sway + 0.14 * s.lift
        val haze = s.c.copy()
        haze.blur(6 + 5 * s.lift)
        haze.fill(lava, ember.light.opacity(heat * (0.45 + 0.5 * s.lift)))
        s.c.fill(lava, hex(0x260806))
        s.c.fill(lava, RadialInk(listOf(hex(0xFFE2A0).opacity(heat), hex(0xFF7A35).opacity(heat), hex(0xC42A12).opacity(heat)), Point(130.0, 140.0), 130.0, listOf(0.05, 0.52, 1.0)))
        val lit = ember.lit(s.c, power = s.power)
        lit.shape(rock)
        for ((arm, side) in listOf(t(leftArm, -1.0), t(rightArm, 1.0))) {
            // Heavy arms: they rise a little, and sag when the fire goes out.
            lit.shape(arm.moved(side * 3 * s.lift, if (s.isSad) 10.0 else -26 * s.lift + 1.5 * side * s.sway))
        }
        lit.spark(sentinelEyes, hex(0xFFC46A), s.glow)
        if (s.lift > 0) lit.spark(sparks.moved(0.0, 30 - 40 * s.lift), hex(0xFFA04A), s.lift)
    }

    // The Sovereign. From a planet that orbits too close to its sun.

    private val gown = path("M130 190 C137 226 150 250 206 312 L54 312 C110 250 123 226 130 190 Z")
    private val longNeck = path("M124 126 C125 160 124 190 116 214 L144 214 C136 190 135 160 136 126 Z")
    private val collars = joined(listOf(t(168, 17.0), t(180, 23.0), t(193, 31.0)).map { (y, w) ->
        path("M${130 - w} $y C${130 - w / 2} ${y + 9} ${130 + w / 2} ${y + 9} ${130 + w} $y C${130 + w / 2} ${y + 17} ${130 - w / 2} ${y + 17} ${130 - w} $y Z")
    })
    private val mask = path("M130 22 C150 22 157 52 151 84 C146 112 138 134 130 142 C122 134 114 112 109 84 C103 52 110 22 130 22 Z")
    private val closedEyes = path("M114 92 C119 97 124 98 128 97").let { joined(it, mirrored(it)) }

    private fun sovereign(s: State) {
        val strength = if (s.isSad) 0.28 else 1.0
        fun ring(r: Double, width: Double, opacity: Double) = s.c.stroke(circle(130.0, 82.0, r), gold.light.opacity(opacity * strength), width)
        if (s.lift > 0) {
            s.c.fill(circle(130.0, 82.0, 82.0), RadialInk(listOf(gold.light.opacity(0.65 * s.lift), gold.light.opacity(0.0)), Point(130.0, 82.0), 82.0, listOf(0.24, 1.0)))
        }
        ring(74.0, 1.2, 0.9)
        ring(66.0, 5 + 2 * s.lift, 1.0)
        ring(54.0, 0.7, 0.5)
        // The rays turn slowly, and shoot out for a right answer.
        s.c.stroke(outline { p ->
            for (i in 0 until 36) {
                val angle = (i * 10 + 3 * s.sway) * PI / 180
                val far = if (s.isSad) 80.0 else (if (i % 3 == 0) 94 else 84) + s.lift * (if (i % 3 == 0) 20 else 12)
                p.addLines(listOf(Point(130 + 78 * cos(angle), 82 + 78 * sin(angle)), Point(130 + far * cos(angle), 82 + far * sin(angle))))
            }
        }, gold.light.opacity(0.75 * strength), 1.1 + 0.8 * s.lift)
        val lit = gold.lit(s.c, power = s.power)
        for (part in listOf(gown, longNeck, collars, mask)) lit.shape(part)
        s.c.stroke(closedEyes, gold.back.opacity(if (s.isSad) 0.5 else 1.0), StrokeStyle(1.8, RoundCap))
        val r = 1 + 0.5 * s.lift
        lit.spark(polygon(130.0, 60 - 12 * r, 130 + 4 * r, 60.0, 130.0, 60 + 12 * r, 130 - 4 * r, 60.0), gold.light, s.glow)
    }

    // The Drifter. Grew up in an ocean with no surface.

    private val bell = path("M130 20 C206 20 238 84 230 134 C206 116 192 142 172 130 C160 146 142 146 130 132 C118 146 100 146 88 130 C68 142 54 116 30 134 C22 84 54 20 130 20 Z")
    private val bellRings = joined(listOf(26.0, 46.0, 66.0).map { r -> path("M${130 - r} 118 C${130 - r} ${112 - r * 1.1} ${130 + r} ${112 - r * 1.1} ${130 + r} 118") })
    /** Where each hangs, how far it curls, how thick it is and where it ends. */
    private val tentacles = listOf(
        t(62.0, 12.0, 1.2, 303.0), t(76.0, -17.0, 5.0, 288.0), t(89.0, 10.0, 2.2, 303.0), t(103.0, -11.0, 1.2, 299.0), t(116.0, 18.0, 5.0, 259.0), t(130.0, -12.0, 2.2, 301.0),
        t(144.0, 17.0, 5.0, 264.0), t(157.0, -10.0, 2.2, 270.0), t(171.0, 9.0, 2.2, 315.0), t(184.0, -18.0, 1.2, 265.0), t(198.0, 19.0, 2.2, 272.0))

    private fun drifter(s: State) {
        val strength = if (s.isSad) 0.4 else 1.0
        val shade = LinearInk(listOf(sea.light.opacity(0.85 * strength), (if (s.lift > 0.3) sea.light else sea.back).opacity(0.45 * strength), sea.back.opacity(0.0)),
            Point(0.0, 130.0), Point(0.0, 318.0), listOf(0.0, 0.6, 1.0))
        for ((x, curl, width, last) in tentacles) {
            // They wave when happy and hang straight down when sad.
            val a = curl * (if (s.isSad) 0.25 else 1 + 0.5 * s.lift) * (0.75 + 0.25 * s.sway)
            val swing = 5 * s.sway
            val end = max(last, 262.0)
            s.c.stroke(outline { p ->
                p.move(Point(x, 124.0))
                val knee = Point(x + a * 0.6 + swing, 240 - 8 * s.lift)
                val bend = Point(x - a * 1.4, 205.0)
                p.addCurve(knee, Point(x + a, 170.0), bend)
                p.addCurve(Point(x + a * 0.8 + (x - 130) * 0.12 - swing, end), Point(2 * knee.x - bend.x, 2 * knee.y - bend.y - 12), Point(x - a, end - 14))
            }, shade, StrokeStyle(width, RoundCap))
        }
        sea.lit(s.c, power = s.power).shape(bell, RadialInk(listOf(hex(0x38ABA4).opacity(0.75 * strength), hex(0x14606E).opacity(0.65), hex(0x062028).opacity(0.9)),
            Point(130.0, 108.0), 130.0, listOf(0.0, 0.45, 1.0)))
        s.c.stroke(bellRings, hex(0xB9FFF6).opacity(0.22 + 0.5 * s.lift), 1.2 + s.lift)
        val haze = s.c.copy()
        haze.blur(14.0)
        haze.fill(circle(130.0, 96.0, 26 + 22 * s.lift), sea.light.opacity(0.55 * strength))
        sea.lit(s.c).spark(circle(130.0, 96.0, if (s.isSad) 8.0 else 14 + 1.2 * s.sway + 7 * s.lift), sea.light, if (s.isSad) 0.45 else 1.0)
    }

    // The Runner. Bred on endless plains, and never seen standing still.

    private val blades = listOf(
        path("M78 118 C118 118 176 132 252 116 C196 150 140 160 98 146 C86 140 80 130 78 118 Z"), path("M92 150 C134 170 186 176 256 160 C204 196 150 204 114 188 C102 178 94 164 92 150 Z"),
        path("M108 192 C146 208 188 212 246 202 C202 230 156 234 126 222 C116 214 110 204 108 192 Z"))
    private val legs = listOf(path("M114 226 C100 250 80 272 40 306 C84 294 122 268 144 234 Z"), path("M140 232 C158 254 196 276 250 288 C200 294 148 276 122 240 Z"))
    private val runnerHead = path("M14 96 C20 60 92 26 250 34 C184 48 134 72 112 104 C96 128 54 130 32 118 C20 110 12 106 14 96 Z")
    private val runnerEye = path("M28 92 C48 78 74 76 96 80 C78 91 52 98 30 97 Z")

    private fun runner(s: State) {
        // Its own wind: longer when it races, gone when it stops.
        if (!s.isSad) for ((i, streak) in listOf(t(150.0, 62.0, 100.0), t(170.0, 88.0, 88.0), t(186.0, 124.0, 80.0), t(160.0, 178.0, 100.0), t(190.0, 216.0, 76.0), t(130.0, 262.0, 110.0)).withIndex()) {
            val (x, y, length) = streak
            val from = x - 24 * s.lift
            val long = length * (1 + 0.12 * s.sway * (if (i % 2 == 0) 1 else -1)) + 24 * s.lift
            s.c.fill(rectangle(Box(from, y, long, 1.6 + 1.6 * s.lift)), LinearInk(listOf(plains.light.opacity(0.8), plains.light.opacity(0.0)), Point(from, 0.0), Point(from + long, 0.0)))
        }
        val lit = plains.lit(s.c, power = s.power)
        for ((i, blade) in blades.withIndex()) {
            // The blades ripple, spread when it races and hang when it stops.
            val turn = if (s.isSad) 9.0 else (1.6 * s.sway - 3 * s.lift) * (i + 1) * 0.6
            lit.shape(blade.turned(turn, Point(100.0, 130 + i * 35.0)))
        }
        legs.forEach(lit::shape)
        val x = -5 * s.lift
        val y = if (s.isSad) 5.0 else 0.0
        lit.shape(runnerHead.moved(x, y))
        lit.spark(runnerEye.moved(x, y), plains.light, s.glow)
    }

    // The Mimic. Half ice moon, half impostor.

    private val iceHalf = joined(path("M124 206 C92 212 50 230 40 312 L124 312 Z"), path("M124 18 C60 22 48 80 62 126 C74 164 102 190 124 200 Z"))
    private val redHalf = joined(path("M137 218 L190 228 L222 268 L230 312 L137 312 Z"), path("M137 34 L176 46 L200 92 L190 128 L200 142 L164 190 L137 210 Z"))
    private val shards = listOf(corners("208 58 234 70 216 92"), corners("212 112 246 122 222 140"), corners("204 160 228 176 200 190"), corners("226 30 238 34 230 46"))
    private val iceEye = path("M76 118 C88 108 104 112 114 122 C100 130 86 128 76 118 Z")
    private val redEye = path("M146 128 L160 116 L164 124 L182 108 L170 134 L164 128 L152 138 Z")

    /** `shown` lights one half and leaves the other in the dark. */
    private fun mimic(s: State, shown: Half? = null) {
        fun power(half: Half) = if (shown == null) s.power else if (shown == half) 1.35 + 0.5 * s.lift else 0.16
        for (half in Half.entries) {
            val isIce = half == Half.ICE
            val world = if (isIce) ice else blood
            // The mask closes for a right answer, and comes apart for a wrong one.
            val apart = if (isIce) 0.0 else if (s.isSad) 9.0 else -4 * s.lift
            val face = (if (isIce) iceHalf else redHalf).moved(apart, apart * 0.5)
            val lit = world.lit(s.c, power = power(half))
            if (shown == half) {
                val haze = s.c.copy()
                haze.blur(12.0)
                haze.fill(face, world.light.opacity(0.4))
            }
            lit.shape(face)
            val glow = if (shown == null) s.glow else if (shown != half) 0.0 else if (s.blink) 0.12 else 1.0
            if (glow > 0) lit.spark((if (isIce) iceEye else redEye).moved(apart, apart * 0.5), world.light, glow)
        }
        val far = if (s.isSad) 1.0 else if (shown == Half.BLOOD) 0.4 else -0.5 * s.lift
        blood.lit(s.c, power = power(Half.BLOOD)).shape(joined(shards.mapIndexed { i, shard ->
            shard.moved(14 * far + 1.5 * s.sway * (if (i % 2 == 0) 1 else -1), (i % 3 - 0.6) * 16 * far + 2 * s.sway)
        }))
    }

    // The Architect. A mineral that learned to think.

    private val faces = listOf(0x86A9FF, 0x1F3D94, 0x2F55C4, 0x0A1433).map(::hex)
    private val dullFaces = listOf(0x3A4A72, 0x18244A, 0x22325E, 0x0A1024).map(::hex)
    private val flareFaces = listOf(0xD6E4FF, 0x3A66E0, 0x5C8DFF, 0x16296A).map(::hex)

    private fun architect(s: State) {
        val colors = if (s.isSad) dullFaces else if (s.lift > 0.5) flareFaces else faces
        fun face(color: Color, vararg spots: Point) {
            val shape = outline { it.addLines(spots.toList()); it.closeSubpath() }
            s.c.fill(shape, color)
            s.c.stroke(shape, crystal.opacity(if (s.isSad) 0.25 else 0.5 + 0.5 * s.lift), StrokeStyle(0.8 + 0.8 * s.lift, lineJoin = RoundJoin))
        }
        /** Four faces round one ridge. */
        fun gem(top: Point, left: Point, right: Point, middle: Point, bottom: Point, colors: List<Color>) {
            face(colors[0], top, left, middle); face(colors[1], top, middle, right); face(colors[2], left, middle, bottom); face(colors[3], middle, right, bottom)
        }
        face(hex(0x0D1838).opacity(0.8), Point(130.0, 300.0), Point(96.0, 308.0), Point(130.0, 316.0), Point(164.0, 308.0))
        // The parts snap together for a right answer, and drift apart for a wrong one.
        val low = if (s.isSad) 7.0 else -5 * s.lift + 2 * s.sway
        val high = if (s.isSad) -2.0 else 4 * s.lift - 2 * s.sway
        gem(Point(130.0, 176 + low), Point(54.0, 222 + low), Point(210.0, 216 + low), Point(150.0, 236 + low), Point(126.0, 298 + low),
            listOf(colors[2], colors[1], colors[2].opacity(0.75), colors[3]))
        gem(Point(130.0, 8 + high), Point(78.0, 88 + high), Point(182.0, 84 + high), Point(144.0, 100 + high), Point(130.0, 164 + high), colors)
        for ((i, shard) in listOf(t(24.0, 170.0, 13.0), t(238.0, 160.0, 15.0), t(34.0, 262.0, 7.0), t(226.0, 268.0, 9.0), t(206.0, 34.0, 6.0), t(48.0, 48.0, 8.0)).withIndex()) {
            val (startX, startY, size) = shard
            val pull = if (s.isSad) -0.10 else 0.26 * s.lift
            val x = startX + (130 - startX) * pull
            val y = startY + (150 - startY) * pull + 4 * s.sway * (if (i % 2 == 0) 1 else -1)
            gem(Point(x, y - size * 1.5), Point(x - size, y), Point(x + size, y), Point(x + size * 0.25, y + size * 0.2), Point(x, y + size * 1.5), colors)
        }
        sea.lit(s.c).spark(polygon(92.0, 92 + high, 138.0, 103 + high, 138.0, 107 + high, 93.0, 96 + high), crystal, s.glow)
    }

    // The Voice. No body at all, only sound you can see.

    /** Half the width of each line, from the top of its head down. */
    private val profile = listOf(18, 36, 47, 53, 56, 56, 54, 50, 44, 35, 24, 15, 12, 13, 26, 54, 72, 82, 88, 92, 94, 95, 96, 97, 97)

    private fun voice(s: State) {
        val colors = listOf(hex(0xFFE3F3), sound.light, hex(0x5A1650), hex(0x14051A)).map { it.opacity(if (s.isSad) 0.45 else 1.0) }
        for ((i, half) in profile.withIndex()) {
            val y = 12.0 + i * 12
            val wave = sin(i * 2.3 + 3 * s.sway)
            // Loud for a right answer; nearly silent for a wrong one.
            val w = half * (if (s.isSad) 0.62 else 1 + 0.05 * wave) + 16 * s.lift * abs(wave)
            val x = 130 - w + if (s.isSad) 0.0 else 9 * sin(y / 19 + 0.5 * s.sway) + 4 * sin(y / 7)
            if (i == 6) {
                // The bright line is where it speaks and sees.
                sound.lit(s.c).spark(roundedRectangle(Box(x - 22, y, 2 * w + 44, 6.0), 3.0), hex(0xFF9AD6), s.glow)
                continue
            }
            s.c.fill(roundedRectangle(Box(x, y, 2 * w, 6.5), 3.2), LinearInk(colors, Point(x, 0.0), Point(x + 2 * w, 0.0), listOf(0.0, 0.12 + 0.25 * s.lift, 0.5 + 0.3 * s.lift, 1.0)))
        }
    }
}
