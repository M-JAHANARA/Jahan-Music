package com.jahanmusic.app.effects

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Second set of playback effects, written from scratch for Jahan Music by
 *
 *   psychedelic_waves  -> drawPsychedelicWaves
 *   beat_melody        -> drawBeatMelody
 *   fantasy_planet     -> drawFantasyPlanet
 * The shared geometry, palettes and synthesised audio buckets live in
 * PlaybackEffects.kt, and the closed Catmull-Rom smoother that turns N points
 *
 * Everything here is a pure function of `(g, t)`: no field survives a call, so
 * the recreated-per-frame Compose draw scope can call these every frame. The
 * disc interior is already clipped away by the caller (ClipOp.Difference), so
 * none of these draw inside `g.discRadius`.
 */

// Shared constants ------------------------------------------------------------
/** One audio bucket every 8 degrees, 360 / 8 buckets. */
private const val BUCKET_COUNT = 45

/** Degrees per bucket. */
private const val BUCKET_DEGREES = 8

/** How many concentric layers the wave and melody effects draw. */
private const val LAYER_COUNT = 4

/** Points per ring (integer division, 45 / 4 = 11). */
private const val POINT_COUNT = BUCKET_COUNT / LAYER_COUNT

/** Tension handed to the Catmull-Rom smoother. */
private const val SMOOTH_TENSION = 0.8

/** Stroke width for the layered effects. */
private val BASE_STROKE_DP = 2.dp

// ═════════════════════════════════════════════════════════════════════════
//  1. psychedelic_waves
// ═════════════════════════════════════════════════════════════════════════
/**
 * Four concentric rings of 11 audio-driven points (11 × 32° apart), each ring
 * smoothed by the closed Catmull-Rom smoother and
 * filled as pie wedges from the centre out to those points.
 * The caller's clip removes the wedges' inner half, so what shows is four
 * layered annular sectors in the palette colours, fading 205/155/105/55.
 */
fun DrawScope.drawPsychedelicWaves(g: EffectGeometry, t: Float) {
    val spec = effectSpectrum(t, BUCKET_COUNT)
    val cx = center.x
    val cy = center.y
    val smoother = EffectSmoother(POINT_COUNT)

    for (layer in 0 until LAYER_COUNT) {
        // Place the ring's points on a circle: radius = ringR + audio push-out.
        for (i in 0 until POINT_COUNT) {
            val r = bucketRadius(g, spec[layer + i], slack = 0f)
            val rad = Math.toRadians((BUCKET_DEGREES * i * LAYER_COUNT).toDouble())
            smoother.pts[i].x = cx + sin(rad).toFloat() * r
            smoother.pts[i].y = cy + cos(rad).toFloat() * r
        }
        smoother.smooth(SMOOTH_TENSION)

        // Reference: setColor(d(layer)); layer++; setAlpha(255 - layer * 50)
        val colour = withAlpha(
            g.palette.getOrElse(layer) { g.colour },
            255 - (layer + 1) * 50
        )
        drawPath(smoother.wedgePath(cx, cy), colour)
    }
}

// ═════════════════════════════════════════════════════════════════════════
//  2. beat_melody
// ═════════════════════════════════════════════════════════════════════════
/**
 * The same four rings of 11 points and the same Catmull-Rom smoothing, but
 * STROKED (2dp, butt caps) instead of
 * filled, so it draws four concentric audio-wobbling outlines in the palette
 * colours with the same 205/155/105/55 alpha ramp.
 */
fun DrawScope.drawBeatMelody(g: EffectGeometry, t: Float) {
    val spec = effectSpectrum(t, BUCKET_COUNT)
    val cx = center.x
    val cy = center.y
    val strokeW = BASE_STROKE_DP.toPx()
    val smoother = EffectSmoother(POINT_COUNT)

    for (layer in 0 until LAYER_COUNT) {
        for (i in 0 until POINT_COUNT) {
            // half the stroke width is kept inside the layer's outer bound
            val r = bucketRadius(g, spec[layer + i], slack = strokeW / 2f)
            val rad = Math.toRadians((BUCKET_DEGREES * i * LAYER_COUNT).toDouble())
            smoother.pts[i].x = cx + sin(rad).toFloat() * r
            smoother.pts[i].y = cy + cos(rad).toFloat() * r
        }
        smoother.smooth(SMOOTH_TENSION)

        val colour = withAlpha(
            g.palette.getOrElse(layer) { g.colour },
            255 - (layer + 1) * 50
        )
        // one closed bézier ring path, stroked
        drawPath(
            smoother.ringPath(),
            colour,
            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
        )
    }
}

// ═════════════════════════════════════════════════════════════════════════
//  3. fantasy_planet
// ═════════════════════════════════════════════════════════════════════════
/** One orbiting body is spawned every 800 ms. */
private const val SPAWN_INTERVAL = 0.8f

/** A body lives until its alpha decays to 0 (~1.4 s). */
private const val LIFETIME = 1.4f

/** How many recent spawns are considered (covers the whole 1.4 s life). */
private const val SPAWN_HISTORY = 4

/**
 * The body's *total* age is added to its radius on every frame, i.e. it
 * integrates age — at 60 fps that closed-forms to `30 · age²` dp of growth.
 */
private const val GROWTH_DP_PER_S2 = 30f

/** Same integration for the spin: `60 · age²` degrees at 60 fps. */
private const val SPIN_DEG_PER_S2 = 60f

/**
 * A ring grows out of `ringRadius` while a small dot orbits its right-hand
 * edge; a new body spawns every 800 ms so the previous one is still fading
 * when the next appears (1.4 s life > 0.8 s interval — never a pop).
 */
fun DrawScope.drawFantasyPlanet(g: EffectGeometry, t: Float) {
    val cx = center.x
    val cy = center.y
    val strokeW = BASE_STROKE_DP.toPx()
    val slot = floor(t / SPAWN_INTERVAL).toLong()

    for (k in 0 until SPAWN_HISTORY) {
        // spawn = floor(t/0.8)·0.8 − k·0.8, but the first body
        // appears one interval after the effect starts (age > 0 first).
        val idx = slot - k
        if (idx < 1) continue
        val age = t - idx * SPAWN_INTERVAL
        if (age < 0f || age >= LIFETIME) continue

        // random starting angle and a 1..6dp dot, fixed per body
        val startAngle = spawnRandom(idx, 0) * 360f
        val dotR = (1f + spawnRandom(idx, 1) * 5f).dp.toPx()

        // keep the stroke / dot fully inside g.maxRadius
        val headroom = maxOf(strokeW / 2f, dotR)
        val ceiling = (g.maxRadius - headroom).coerceAtLeast(0f)
        val growth = (age * age * GROWTH_DP_PER_S2).dp.toPx()
        val radius = (g.ringRadius + growth).coerceAtMost(ceiling)

        // alpha starts at 75 and decays with age; 0 exactly at LIFETIME
        val u = age / LIFETIME
        val alpha = (75f * (1f - u * u)).toInt()

        // rotate around the canvas centre, then draw the stroked
        // ring and the filled dot at (cx + radius, cy)
        val rot = startAngle + age * age * SPIN_DEG_PER_S2
        val colour = withAlpha(g.colour, alpha)
        withTransform({ rotate(rot, Offset(cx, cy)) }) {
            drawCircle(colour, radius, Offset(cx, cy), style = Stroke(strokeW))
            drawCircle(colour, dotR, Offset(cx + radius, cy))
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════
//  Private helpers (this file only)
// ═════════════════════════════════════════════════════════════════════════

/** Mutable 2-D point; this file's stand-in for `android.graphics.PointF`. */
private class EffectPt(var x: Float = 0f, var y: Float = 0f)

/**
 * Closed Catmull-Rom smoother: turn N points into N cubic bézier
 * segments. Kept private because another file in this package owns similarly
 * named helpers.
 */
private class EffectSmoother(n: Int) {
    /** The ring's control points, written by the caller before [smooth]. */
    val pts: Array<EffectPt> = Array(n) { EffectPt() }

    private val mids = Array(n) { EffectPt() }
    private val tans = Array(n) { EffectPt() }
    private val ctrls = Array(n * 2) { EffectPt() }
    private val offA = EffectPt()
    private val offB = EffectPt()

    /** Computes the bézier control points. */
    fun smooth(tension: Double) {
        val n = pts.size
        if (n == 0) return

        // mid[i] = midpoint(p[i], p[i+1]), cyclically
        for (i in 0 until n) {
            val a = pts[i]
            val b = pts[(i + 1) % n]
            mids[i].x = (a.x + b.x) / 2f
            mids[i].y = (a.y + b.y) / 2f
        }

        // tangent[i] = mid[i] + (mid[i+1] − mid[i]) · d(p[i],p[i+1]) / total
        for (i in 0 until n) {
            val d1 = dist(pts[i], pts[(i + 1) % n])
            val d2 = dist(pts[(i + 1) % n], pts[(i + 2) % n])
            val sum = d1 + d2
            val frac = if (sum > 0.0) d1 / sum else 0.0
            mix(tans[i], mids[(i + 1) % n], mids[i], frac)
        }

        // the two controls of segment i, pulled off mid[i] / mid[i+1] and
        // scaled by the tension — both truncated to whole pixels
        for (i in 0 until n) {
            val next = (i + 1) % n
            val tan = tans[i]
            val dx = tan.x - pts[next].x
            val dy = tan.y - pts[next].y
            offA.x = mids[i].x - dx
            offA.y = mids[i].y - dy
            offB.x = mids[next].x - dx
            offB.y = mids[next].y - dy
            mix(ctrls[2 * i], offA, pts[next], tension)
            mix(ctrls[2 * i + 1], offB, pts[next], tension)
        }
    }

    /** Closed ring path: moveTo(p[i]); cubicTo(c[2i−1], c[2i], p[i+1]). */
    fun ringPath(): Path {
        val path = Path()
        val n = pts.size
        if (n == 0) return path
        val c = n * 2
        for (i in 0 until n) {
            val cur = pts[i]
            val nxt = pts[(i + 1) % n]
            val c1 = ctrls[(c + 2 * i - 1) % c]
            val c2 = ctrls[(2 * i) % c]
            path.moveTo(cur.x, cur.y)
            path.cubicTo(c1.x, c1.y, c2.x, c2.y, nxt.x, nxt.y)
        }
        return path
    }

    /**
     * One "pie slice" per point: centre → p[i] → bézier arc →
     * p[i+1] → centre. Each slice is issued as its own path; the slices
     * tile without overlapping, so collecting them as sub-paths of a single
     * Path fills identically with one call.
     */
    fun wedgePath(cx: Float, cy: Float): Path {
        val path = Path()
        val n = pts.size
        if (n == 0) return path
        val c = n * 2
        for (i in 0 until n) {
            val cur = pts[i]
            val nxt = pts[(i + 1) % n]
            val c1 = ctrls[(c + 2 * i - 1) % c]
            val c2 = ctrls[(2 * i) % c]
            path.moveTo(cx, cy)
            path.lineTo(cur.x, cur.y)
            path.cubicTo(c1.x, c1.y, c2.x, c2.y, nxt.x, nxt.y)
            path.lineTo(cx, cy)
        }
        return path
    }

    /** out = b + (a − b)·f, truncated to int. */
    private fun mix(out: EffectPt, a: EffectPt, b: EffectPt, f: Double) {
        out.x = (((a.x - b.x).toDouble() * f) + b.x.toDouble()).toInt().toFloat()
        out.y = (((a.y - b.y).toDouble() * f) + b.y.toDouble()).toInt().toFloat()
    }

    /** Euclidean distance. */
    private fun dist(a: EffectPt, b: EffectPt): Double =
        sqrt(
            ((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y)).toDouble()
        )
}

/**
 * Audio bucket value → px radius: `ringR + (byte/128)·maxAmp`, clamped so the
 * element (plus its optional stroke, `slack`) never leaves `g.maxRadius`.
 * Buckets under the 8/128 ≈ 0.06 floor count as silence.
 */
private fun DrawScope.bucketRadius(
    g: EffectGeometry,
    bucket: Float,
    slack: Float
): Float {
    val amp = if (bucket < 0.06f) 0f else bucket * g.maxAmplitude
    val ceiling = (g.maxRadius - slack).coerceAtLeast(0f)
    return (g.ringRadius + amp).coerceAtMost(ceiling)
}

/**
 * Deterministic 0..1 value for spawn [n] with [salt] — the pure replacement
 * (golden-ratio style integer hash).
 */
private fun spawnRandom(n: Long, salt: Int): Float {
    var h = n * 0x9E3779B9L + salt * 0x85EBCA77L
    h = h xor (h ushr 27)
    // 0x9E3779B97F4A7C15 — Kotlin rejects the hex form (it exceeds the signed
    // Long range), so the identical bit pattern is written as a negative long.
    h *= -7046029254386353131L
    h = h xor (h ushr 31)
    return ((h ushr 40) and 0xFFFFFF).toFloat() / 0x1000000.toFloat()
}
