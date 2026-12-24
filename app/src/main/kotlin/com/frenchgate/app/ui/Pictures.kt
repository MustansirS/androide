package com.frenchgate.app.ui

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.zIndex
import com.frenchgate.app.App
import com.frenchgate.app.art.Art
import com.frenchgate.app.art.CastMember
import com.frenchgate.app.art.CornerArt
import com.frenchgate.app.art.Extent
import com.frenchgate.app.art.Living
import com.frenchgate.app.art.Look
import com.frenchgate.app.art.Mood
import com.frenchgate.app.art.Theme
import com.frenchgate.app.art.ThemePack
import com.frenchgate.app.art.host
import com.frenchgate.core.Section
import kotlinx.coroutines.delay

/** Movement in the drawings. Everything holds still while Android's "Remove animations" is on. */
object Motion {
    /** The app tests ask for still pictures, so they don't wait for animations. */
    var isStill = false
}

@Composable
fun isMoving(): Boolean {
    val context = LocalContext.current
    return remember { !Motion.isStill && Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
}

/** Draws in dp. */
fun DrawScope.drawArt(app: App, draw: (Art, Extent) -> Unit) = drawIntoCanvas { canvas ->
    val art = Art(canvas.nativeCanvas, app::picture)
    art.scaleBy(density.toDouble(), density.toDouble())
    draw(art, Extent(size.width / density.toDouble(), size.height / density.toDouble()))
}

@Composable
fun ArtCanvas(modifier: Modifier, draw: (Art, Extent) -> Unit) {
    val app = LocalContext.current.applicationContext as App
    Canvas(modifier) { drawArt(app, draw) }
}

/**
 * Redraws its drawing with the time in seconds, or once if nothing should move.
 * @param still the moment shown when nothing moves.
 */
@Composable
fun Moving(modifier: Modifier, still: Double = 0.0, draw: (Art, Extent, Double) -> Unit) {
    val moves = isMoving()
    val time = remember { mutableDoubleStateOf(if (moves) System.currentTimeMillis() / 1000.0 else still) }
    if (moves) LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { time.doubleValue = System.currentTimeMillis() / 1000.0 }
            // About thirty pictures a second.
            delay(25)
        }
    }
    val current by rememberUpdatedState(draw)
    // In a layer of its own, so that nothing around it is drawn again.
    ArtCanvas(modifier.graphicsLayer()) { art, size -> current(art, size, time.doubleValue) }
}

/** The theme's home scene. `openness` 0 is a lowered gate, 1 a raised one. */
@Composable
fun LivingScene(isOpen: Boolean, modifier: Modifier) {
    val openness = animateFloatAsState(if (isOpen) 1f else 0f, tween(if (isMoving()) 1200 else 0), label = "gate")
    Box(modifier.clipToBounds()) {
        // Kept as a picture while the gate is still, because the scene takes long to draw.
        ArtCanvas(Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) { art, size ->
            ThemePack.current.scene.draw(art, size, openness.value.toDouble())
        }
        Moving(Modifier.fillMaxSize(), still = 3.6) { art, size, time -> Living.drawScene(art, size, time, openness.value.toDouble()) }
    }
}

/** A host that breathes, blinks and reacts. */
@Composable
fun HostView(host: CastMember, modifier: Modifier, mood: Mood = Mood.CALM) {
    val lift = animateFloatAsState(if (mood == Mood.HAPPY) 1f else 0f, if (isMoving()) spring(0.6f, 160f) else tween(0), label = "lift")
    Moving(modifier) { art, size, time -> Living.drawHost(host, art, size, time, mood, lift.value.toDouble()) }
}

/**
 * Whoever runs a section, in a square: one host, or the good and the evil one side by side.
 * @param isPortrait standing still, for lists.
 */
@Composable
fun SectionHostView(section: Section, modifier: Modifier, mood: Mood = Mood.CALM, isPortrait: Boolean = false) {
    val hosts = if (section == Section.COGNATES) ThemePack.current.cognateHosts else listOf(section.host)
    BoxWithConstraints(modifier, Alignment.Center) {
        val side = min(maxWidth, maxHeight)
        val one = if (hosts.size == 1) side else side * 0.68f
        hosts.forEachIndexed { index, host ->
            val place = if (hosts.size == 1) Modifier else {
                val way = if (index == 0) 1 else -1
                // The evil one lurks a step behind.
                Modifier.offset((side - one) * (-0.6f * way), side * (0.13f * way)).zIndex(-index.toFloat())
            }
            if (isPortrait) ArtCanvas(place.size(one)) { art, size -> Living.drawHost(host, art, size, 0.0, Mood.CALM, 0.0) }
            else HostView(host, place.size(one), mood)
        }
    }
}

/** The theme's mascot on the ground. `wake` 0 is asleep; `flame` 0 to 1 is its party trick. */
@Composable
fun SittingMascot(modifier: Modifier, wake: () -> Float = { 1f }, flame: () -> Float = { 0f }) {
    Moving(modifier) { art, size, time -> Living.drawMascot(art, size, time, wake().toDouble(), flame().toDouble()) }
}

/** How far the session has come. */
@Composable
fun MascotProgress(done: Int, total: Int, modifier: Modifier) {
    val shown = animateFloatAsState(done.toFloat(), tween(if (isMoving()) 900 else 0), label = "progress")
    ArtCanvas(modifier) { art, size -> Living.drawProgress(art, size, shown.value.toDouble(), total.toDouble()) }
}

@Composable
fun StarBurst(host: CastMember, modifier: Modifier) {
    if (!isMoving()) return
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(900, easing = LinearOutSlowInEasing)) }
    ArtCanvas(modifier) { art, size -> Living.drawBurst(art, size, progress.value.toDouble(), host) }
}

/** An ornament in all four corners, in the theme's style. */
@Composable
fun Modifier.cornerFrame(corner: Dp): Modifier {
    val app = LocalContext.current.applicationContext as App
    return drawBehind { drawArt(app) { art, size -> CornerArt.draw(art, size, corner.value.toDouble()) } }
}
