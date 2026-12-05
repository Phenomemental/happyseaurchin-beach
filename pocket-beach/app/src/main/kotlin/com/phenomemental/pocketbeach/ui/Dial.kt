package com.phenomemental.pocketbeach.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.phenomemental.pocketbeach.bsp.DialMath
import com.phenomemental.pocketbeach.bsp.BlockDial
import com.phenomemental.pocketbeach.bsp.Keep
import com.phenomemental.pocketbeach.bsp.Mark
import com.phenomemental.pocketbeach.bsp.Sun
import kotlinx.coroutines.withTimeoutOrNull
import java.time.ZoneId
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Sundial 0.10, the dial (spine:pocket-beach 1.1111787192): drawn natively
 * from Sundial's own paths and colours (sundial.html:2244-2253, mark.js), and
 * live on the real sun where he stands (spine:pocket-beach 1.111178719914):
 * between sunrise and sunset the heart casts its shadow away from the sun,
 * north at the top, long and faint when the sun is low; behind it the
 * sunlight, its brightest point towards the sun; between sunset and sunrise
 * no shadow, and the dial glows. Today's moments on their ring by the phone's
 * clock; the spiral of days kept, each full dot in the light of the hour it
 * was kept; the colour inside the ink by each place's share; the crimson
 * centre by how evenly his days rest. Everything is reckoned in the core
 * (Sun, DialMath, Mark, Keep); this only draws.
 */
class DialState(
    /** His days kept, up to today (Keep.days). */
    val days: List<Keep.KeptDay>,
    /** Today's moments, each its instant (kept, and waiting for Keep today). */
    val moments: List<Long>,
    /** Where he stands; null before he has said, and then the dial glows as at night. */
    val lat: Double?,
    val lon: Double?,
    val zone: ZoneId,
    /** The instant the light and shadow are drawn for (the tick, every 30 s). */
    val nowMs: Long,
    /** The day kept just now, which blooms in its colours; null when none. */
    val bloom: String? = null,
) {
    val counts: List<Int> = Keep.counts(days)
    val shares: List<Double> = Mark.shares(counts)
    val even: Double = Mark.evenness(shares)

    /** The sun as the drawing wants it: the shadow's screen angle, the height 0..1 (the true one, sin of the elevation), and which side of noon; null when it is below the horizon or he hasn't said where he is. */
    fun sun(ms: Long = nowMs): Triple<Double, Double, Boolean>? {
        val la = lat ?: return null
        val lo = lon ?: return null
        val p = Sun.position(ms, la, lo)
        if (!p.up) return null
        val s = max(0.0, sin(Math.toRadians(p.elevation)))
        return Triple(p.azimuth + 90.0, s, Sun.beforeNoon(ms, zone, la, lo))
    }

    /** The light a day was kept in, against that day's real sun where he stands: night's glow, else the sunlight's colour then; null (ink) when the instant isn't known. */
    fun lightOfKeep(ms: Long?, glow: Color): Color? {
        ms ?: return null
        val sun = sun(ms) ?: return glow
        return Color(DialMath.lightOf(sun.first, sun.second, sun.third, 27).colour.toInt())
    }
}

@Composable
fun Dial(
    state: DialState,
    answering: Boolean,
    onTap: () -> Unit,
    onHold: () -> Unit,
    modifier: Modifier = Modifier,
    held: BlockDial.View? = null,
    picked: Int? = null,
    onPick: (Int) -> Unit = {},
    /** Sundial 0.13.19: the circles (1 to 9) where Sundial's health check found something: a small gold mark on each. */
    marks: Set<Int> = emptySet(),
) {
    val pooled = held != null
    val ink = LocalInk.current
    val ring = remember { PathParser().parsePathString(Heart.RING_INK).toPath() }
    val line = remember { PathParser().parsePathString(Heart.LINE_INK).toPath() }
    val flow = remember { PathParser().parsePathString(Heart.FLOW).toPath() }
    val flowMeasure = remember(flow) { PathMeasure().apply { setPath(flow, false) } }

    // The light and the shadow, eased from where they were to where the sun now puts them.
    val sun = state.sun()
    val cast = sun?.let { DialMath.castOf(it.first, it.second) }
    val light = sun?.let { DialMath.lightOf(it.first, it.second, it.third, state.days.size) }
    val dx by animateFloatAsState(cast?.dx?.toFloat() ?: 0f, tween(3400), label = "dx")
    val dy by animateFloatAsState(cast?.dy?.toFloat() ?: 0f, tween(3400), label = "dy")
    val castAlpha by animateFloatAsState(cast?.opacity?.toFloat() ?: 0f, tween(1500), label = "cast")
    val lx by animateFloatAsState(light?.x?.toFloat() ?: DialMath.CX.toFloat(), tween(3400), label = "lx")
    val ly by animateFloatAsState(light?.y?.toFloat() ?: DialMath.CY.toFloat(), tween(3400), label = "ly")
    val washAlpha by animateFloatAsState(light?.strength?.toFloat() ?: 0f, tween(1500), label = "wash")
    val glowAlpha by animateFloatAsState(if (sun == null) 1f else 0f, tween(1500), label = "glow")
    val lightColour = light?.let { Color(it.colour.toInt()) } ?: ink.glow

    // The heart breathes (sundial.html:466-474); while she writes, the slow pulse along the line (476-499).
    val t = rememberInfiniteTransition(label = "dial")
    val breathe by t.animateFloat(1f, 1.03f, infiniteRepeatable(tween(6000), RepeatMode.Reverse), label = "breathe")
    val travel by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "travel")
    val pulse by t.animateFloat(0.25f, 0.8f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "pulse")

    // A day kept just now blooms in its colours, then settles to its dot (mark.js:514-529).
    val bloomed = remember { Animatable(0f) }
    LaunchedEffect(state.bloom) {
        if (state.bloom != null) {
            bloomed.snapTo(0f)
            bloomed.animateTo(1f, tween(2400))
        }
    }

    val n = state.days.size
    // Sundial 0.13.8, the rings: the view eases back about the heart's centre as each ring opens, so the heart stays at the
    // centre and the outer ring on the screen (DialMath.viewOf). mark.js never eased back: its turns lay on one another.
    val zoom by animateFloatAsState(DialMath.viewOf(n).toFloat(), tween(1200), label = "zoom")
    val described = if (n == 0) "A sundial: a heart drawn in ink, casting its shadow at this hour, no days kept yet"
        else "A sundial: a heart drawn in ink, casting its shadow at this hour, $n ${if (n == 1) "day" else "days"} kept along a spiral"

    Canvas(
        modifier
            .semantics { contentDescription = described }
            .testTag("dial")
            .pointerInput(held) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val up = withTimeoutOrNull(700) { waitForUpOrCancellation() }
                    if (up == null) {
                        onHold()
                        waitForUpOrCancellation()
                    } else if (pooled) {
                        // Sundial 0.13.13: a tap on one of the nine places picks it; a tap elsewhere lets the block go. Tested in
                        // the dial's own units with the view eased back as it is drawn (0.13.8), so a place is hit where it is seen.
                        val at = DialMath.dialPoint(up.position.x.toDouble(), up.position.y.toDouble(), size.width.toDouble(), size.height.toDouble(), zoom.toDouble())
                        val hit = DialMath.nineAt(topOf(held)).withIndex().firstOrNull { (_, p) ->
                            (at.x - p.x) * (at.x - p.x) + (at.y - p.y) * (at.y - p.y) <= 24.0 * 24.0
                        }
                        if (hit != null) onPick(hit.index + 1) else onTap()
                    } else onTap()
                    down.consume()
                }
            },
    ) {
        val view = DialMath.VIEW.toFloat()
        val sc = size.minDimension / view
        translate((size.width - view * sc) / 2f, (size.height - view * sc) / 2f) {
            scale(sc, sc, pivot = Offset.Zero) {
                translate(DialMath.OFFSET_X.toFloat(), DialMath.OFFSET_Y.toFloat()) {
                    val c = Offset(DialMath.CX.toFloat(), DialMath.CY.toFloat())
                    scale(zoom, zoom, pivot = c) {
                    scale(breathe, breathe, pivot = c) {
                        // The night glow (mark.js:305-317).
                        if (glowAlpha > 0f) drawCircle(
                            Brush.radialGradient(listOf(ink.glow.copy(alpha = 0.3f), ink.glow.copy(alpha = 0f)), center = c, radius = 120f),
                            radius = 120f, center = c, alpha = glowAlpha,
                        )
                        // The sunlight, its brightest point towards the sun (mark.js:198-219, 318-324).
                        if (washAlpha > 0f) drawOval(
                            Brush.radialGradient(
                                0f to lightColour, 0.5f to lightColour.copy(alpha = 0.7f), 1f to lightColour.copy(alpha = 0f),
                                center = Offset(lx, ly), radius = DialMath.LIGHT_R.toFloat(),
                            ),
                            topLeft = Offset(c.x - 124f, c.y - 124f), size = Size(248f, 248f), alpha = washAlpha,
                        )
                        // The shadow: the heart's own ink, softened, thrown away from the sun (mark.js:189-197, 327-334).
                        if (castAlpha > 0.001f) translate(dx, dy) {
                            drawIntoCanvasBlurred(4f * sc) { canvas, paint ->
                                paint.color = android.graphics.Color.argb((castAlpha * 255).toInt(), (ink.ink.red * 255).toInt(), (ink.ink.green * 255).toInt(), (ink.ink.blue * 255).toInt())
                                canvas.drawPath(ring.asAndroid(), paint)
                                canvas.drawPath(line.asAndroid(), paint)
                            }
                        }
                        // The heart in ink.
                        drawPath(ring, ink.ink)
                        drawPath(line, ink.ink)
                        // The colour inside the ink: six stretches along the line, in P6's order from Facts (mark.js:345-352).
                        val len = flowMeasure.length
                        Mark.P6.forEachIndexed { k, pool ->
                            val a = DialMath.tint(state.shares[pool - 1]).toFloat()
                            if (a <= 0f) return@forEachIndexed
                            val seg = Path()
                            flowMeasure.getSegment(len * k * 0.16f, len * (k + 1) * 0.16f, seg, true)
                            drawPath(seg, Color(Mark.POOLS[pool - 1].hue.toInt()), alpha = a, style = Stroke(7f, cap = StrokeCap.Butt))
                        }
                        // While she writes, the slow pulse of colour along the line.
                        if (answering) {
                            val seg = Path()
                            val from = len * (travel * 1.15f - 0.15f)
                            flowMeasure.getSegment(from.coerceAtLeast(0f), (from + len * 0.15f).coerceAtMost(len), seg, true)
                            drawPath(seg, ink.crimson, alpha = pulse, style = Stroke(7f, cap = StrokeCap.Round))
                        }
                        // The crimson centre, sized by how evenly his days rest; its halo while they don't (mark.js:221-226, 336-340, 410-416).
                        val cen = DialMath.centre(n, state.even, true)
                        rotate(Heart.CENTRE_TURN, pivot = Offset(Heart.CENTRE_X, Heart.CENTRE_Y)) {
                            if (n > 0) drawOval(ink.crimson, topLeft = Offset(Heart.CENTRE_X - 64f, Heart.CENTRE_Y - 40f), size = Size(128f, 80f), alpha = (0.18 * (1 - state.even)).toFloat())
                            val rx = Heart.CENTRE_RX * cen.scale.toFloat()
                            val ry = Heart.CENTRE_RY * cen.scale.toFloat()
                            drawOval(ink.crimson, topLeft = Offset(Heart.CENTRE_X - rx, Heart.CENTRE_Y - ry), size = Size(2 * rx, 2 * ry), alpha = cen.opacity.toFloat())
                        }
                    }
                    if (held != null) drawNine(state, held, picked, ink, marks) else {
                        drawMoments(state, ink)
                        drawSpiral(state, bloomed.value, ink)
                    }
                    }
                }
            }
        }
    }
}

/** Today's moments, each a small ink dot on its own ring at the hour and minute it was spoken, noon up (mark.js:473-492). */
private fun DrawScope.drawMoments(state: DialState, inks: Ink) {
    if (state.moments.isEmpty()) return
    val ink = inks.ink
    val angles = state.moments.map { ms ->
        val t = java.time.Instant.ofEpochMilli(ms).atZone(state.zone).toLocalTime()
        DialMath.momentAngle(t.hour + t.minute / 60.0)
    }
    val a0 = angles.min() - 8
    val a1 = angles.max() + 8
    val arc = Path()
    var a = a0
    val p0 = DialMath.at(a0, DialMath.MOMENTS)
    arc.moveTo(p0.x.toFloat(), p0.y.toFloat())
    while (a < a1) {
        a += 2
        val p = DialMath.at(a.coerceAtMost(a1), DialMath.MOMENTS)
        arc.lineTo(p.x.toFloat(), p.y.toFloat())
    }
    drawPath(arc, ink, alpha = 0.12f, style = Stroke(1f))
    for (ang in angles) {
        val p = DialMath.at(ang, DialMath.MOMENTS)
        drawCircle(ink, radius = 4.5f, center = Offset(p.x.toFloat(), p.y.toFloat()), alpha = 0.6f)
    }
}

/**
 * The days kept: day n the nth day kept, nine to a ring; each full dot in the light of its hour (mark.js:255-283, 386-409).
 * Sundial 0.13.8: each completed nine opens a clear ring outside the last, the current ring in full ink, earlier rings softer
 * the further back, every ninth's open circle the fold between them (DialMath.dayAt, dotOf).
 */
private fun DrawScope.drawSpiral(state: DialState, bloom: Float, inks: Ink) {
    val ink = inks.ink
    val n = state.days.size
    if (n == 0) {
        val o = DialMath.dayAt(1)
        drawCircle(ink, radius = 1.8f, center = Offset(o.x.toFloat(), o.y.toFloat()), alpha = 0.3f)
        return
    }
    val pts = DialMath.spiralPoints(n)
    if (pts.size > 1) {
        val p = Path()
        p.moveTo(pts[0].x.toFloat(), pts[0].y.toFloat())
        for (q in pts.drop(1)) p.lineTo(q.x.toFloat(), q.y.toFloat())
        drawPath(p, ink, alpha = 0.15f, style = Stroke(1.5f, cap = StrokeCap.Round))
    }
    state.days.forEachIndexed { i, day ->
        val k = i + 1
        val at = DialMath.dayAt(k)
        val c = Offset(at.x.toFloat(), at.y.toFloat())
        val dot = DialMath.dotOf(k, n)
        when (dot.kind) {
            "ninth" -> drawCircle(ink, radius = dot.r.toFloat(), center = c, style = Stroke(1.5f), alpha = dot.opacity.toFloat())
            "full" -> {
                val lit = state.lightOfKeep(day.keptMs, inks.glow)
                drawCircle(lit ?: ink, radius = dot.r.toFloat(), center = c)
                // The ink's edge keeps the dot a mark on paper, whatever its light.
                drawCircle(ink, radius = dot.r.toFloat(), center = c, style = Stroke(0.9f), alpha = if (lit == null) 0f else 0.55f)
            }
            else -> drawCircle(ink, radius = dot.r.toFloat(), center = c, alpha = dot.opacity.toFloat())
        }
        // The day just kept blooms in its colours, like wet ink, then settles.
        if (state.bloom == day.address && bloom in 0.001f..0.999f) {
            val hues = day.places.map { Color(Mark.POOLS[it - 1].hue.toInt()) }.ifEmpty { listOf(ink) }
            hues.forEachIndexed { j, hue ->
                val ang = j.toDouble() / hues.size * 2 * Math.PI - Math.PI / 2
                val off = if (hues.size > 1) 6f else 0f
                val r = 20f * (0.1f + 1.15f * bloom)
                val alpha = if (bloom < 0.3f) bloom / 0.3f * 0.85f else 0.85f * (1f - (bloom - 0.3f) / 0.7f)
                drawCircle(hue, radius = r, center = Offset(c.x + off * cos(ang).toFloat(), c.y + off * sin(ang).toFloat()), alpha = alpha)
            }
        }
    }
}

/** Sundial 0.13.13: today's fifth part at the top, so noon is up; a block's first. */
internal fun topOf(view: BlockDial.View?): Int = if (view?.kind == BlockDial.Kind.TODAY) 5 else 1

/**
 * Sundial 0.13.13, held: the block being written, its nine places round the
 * centre, each the same size, and no words. Written places filled: today's in
 * the light of the hour they cover, a block's in ink; a place with lines
 * beneath it marked with a small dark dot; the place that is now, or where
 * his next line would land, haloed; the one picked ringed in crimson.
 */
private fun DrawScope.drawNine(state: DialState, view: BlockDial.View, picked: Int?, inks: Ink, marks: Set<Int> = emptySet()) {
    val r = DialMath.NINE_R.toFloat()
    DialMath.nineAt(topOf(view)).forEachIndexed { i, p ->
        val place = view.places[i]
        val c = Offset(p.x.toFloat(), p.y.toFloat())
        val hue = if (view.kind == BlockDial.Kind.BLOCK) inks.ink
            else state.lightOfKeep(place.fromMs?.let { f -> place.toMs?.let { t -> (f + t) / 2 } }, inks.glow) ?: inks.ink
        if (view.glow == place.position) drawCircle(hue, radius = r + 7f, center = c, style = Stroke(2f), alpha = 0.55f)
        if (picked == place.position) drawCircle(inks.crimson, radius = r + 8f, center = c, style = Stroke(2.5f))
        if (place.written) {
            drawCircle(hue, radius = r, center = c)
            if (place.beneath > 0) drawCircle(inks.paper, radius = 5.5f, center = c, alpha = 0.6f)
        } else {
            drawCircle(inks.paper, radius = r, center = c)
            drawCircle(inks.soft, radius = r, center = c, style = Stroke(1.5f), alpha = 0.6f)
        }
        // Sundial 0.13.19: a health mark, gold, at the circle's upper right; its reason is in the card beneath the dial.
        if (place.position in marks) {
            val m = Offset(c.x + r * 0.74f, c.y - r * 0.74f)
            drawCircle(inks.paper, radius = 6.5f, center = m)
            drawCircle(inks.gold, radius = 5f, center = m)
        }
    }
}

/** A blurred draw on the native canvas, for the heart's shadow. */
private fun DrawScope.drawIntoCanvasBlurred(radius: Float, draw: (android.graphics.Canvas, android.graphics.Paint) -> Unit) {
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        maskFilter = android.graphics.BlurMaskFilter(radius.coerceAtLeast(0.5f), android.graphics.BlurMaskFilter.Blur.NORMAL)
    }
    draw(drawContext.canvas.nativeCanvas, paint)
}

private fun Path.asAndroid(): android.graphics.Path = (this as androidx.compose.ui.graphics.AndroidPath).internalPath
