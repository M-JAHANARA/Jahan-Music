package com.jahanmusic.app.effects

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * First set of playback effects, ported from the decompiled reference:
 *
 *   j9.a + j9.i -> drawCrystalSonic      (crystal_sonic, plus its sparks)
 *   j9.g        -> drawDynamicScale      (dynamic_scale)
 *   j9.c        -> drawExplosiveParticles(explosive_particles)
 *   j9.e        -> drawMusicRay          (music_ray)
 *   j9.b        -> shared geometry / palette / audio buckets
 *   k9.a        -> cubic bézier point
 *   k9.b        -> closed Catmull-Rom smoother producing cubic béziers
 *   k9.d        -> open 1-D curve: control points -> 120 resampled values
 *
 * Everything here is a pure function of `(g, t)`: no field survives a call, so
 * the recreated-per-frame Compose draw scope can call these every frame. The
 * disc interior is already clipped away by the caller (ClipOp.Difference), so
 * none of these draw inside `g.discRadius`, and every radius is clamped to
 * `g.maxRadius` so nothing ever leaves the layer.
 */

// Shared j9.b / k9.d constants ---------------------------------------------

/** `k9.d f12331a` — every curve is resampled into this many values. */
private const val SAMPLE_COUNT = 120

/** `f11991h / 4` — control points per curve (45 / 4 = 11). */
private const val CURVE_POINTS = 11

/** `j9.b` smoothing tension, handed to `k9.b.a(points, 0.8d)`. */
private const val TENSION = 0.8

/** `j9.e f12020p` / `j9.g f12034p` — bar thickness, 4dp. */
private val BAR_THICKNESS = 4.dp

/** `j9.e f12021q` / `j9.g f12035q` / `j9.c f12001r` — curve step, 10dp. */
private val CURVE_STEP = 10.dp

/** `j9.e f12024t` — the fading flag past a ray's tip, 30dp. */
private val FLAG_LENGTH = 30.dp

/** `j9.c f11999p` — particle dot radius, 2dp. */
private val DOT_RADIUS = 2.dp

/** `j9.c f12000q` — particle spike thickness, 2dp. */
private val SPIKE_THICKNESS = 2.dp

/** `j9.c` — the burst ring sits 10dp outside the effect ring. */
private val PARTICLE_GAP = 10.dp

/** `j9.c` — the burst ring's stroke, 1dp. */
private val RING_STROKE = 1.dp

/** `j9.a f11990g` / `f11991h` — one bucket every 4°, 360 / 4 = 90. */
private const val CRYSTAL_BUCKETS = 90
private const val CRYSTAL_STEP_DEGREES = 4

/** `j9.e` / `j9.g` / `j9.c` draw this many rays around the circle. */
private const val RAY_COUNT = SAMPLE_COUNT

/** `j9.i` — three sparks every 500 ms. */
private const val SPARK_INTERVAL = 0.5f
private const val SPARK_BATCH = 3

/** Batches still on screen (a spark lives ~2.3 s). */
private const val SPARK_HISTORY = 6

/** `j9.i` — alpha has decayed to zero by then (see [sparkAlpha]). */
private const val SPARK_LIFE = 2.3f

// ═════════════════════════════════════════════════════════════════════════
//  1. music_ray — j9.e
// ═════════════════════════════════════════════════════════════════════════
/**
 * `j9.e` — 120 rounded bars springing off the effect ring, each one followed
 * by a tapered flag painted with the reference's 160 → 70 → 0 alpha ramp
 * (`LinearGradient(0,0, 34dp,0, [c(160), c(70), c(0)], [0, 0.3, 1], MIRROR)`
 * shifted to the flag's own left edge by `setLocalMatrix(postTranslate)`).
 *
 * The bar length comes from `k9.d`: eleven audio control points 10dp apart,
 * Catmull-Rom smoothed and resampled into 120 values around the circle.
 */
fun DrawScope.drawMusicRay(g: EffectGeometry, t: Float) {
    val cx = center.x
    val cy = center.y
    val colour = g.colour
    val thickness = BAR_THICKNESS.toPx()
    val step = CURVE_STEP.toPx()
    val spec = effectSpectrum(t, 45)

    val curve = FxCurve(CURVE_POINTS)
    val ctrl = Array(CURVE_POINTS) { FxPt() }
    for (i in 0 until CURVE_POINTS) {
        ctrl[i].x = i * step
        ctrl[i].y = bucketAmp(spec[i], g)
    }
    curve.build(ctrl, step)
    val samples = curve.out

    // The bar and its flag share the room left outside the disc, in the same
    // 4dp : 30 proportion the reference uses in its own, slightly wider band.
    val room = (g.maxRadius - g.ringRadius).coerceAtLeast(0f)
    val flagLen = min(FLAG_LENGTH.toPx(), room * 0.6f)
    val barRoom = (room - flagLen).coerceAtLeast(thickness)

    for (i in 0 until RAY_COUNT) {
        val len = min(thickness + samples[i], barRoom)
        if (len <= thickness * 0.25f) continue
        val angle = i * 360f / RAY_COUNT
        withTransform({ rotate(angle, Offset(cx, cy)) }) {
            val left = cx + g.ringRadius
            drawRoundRect(
                colour,
                topLeft = Offset(left, cy),
                size = Size(len, thickness),
                cornerRadius = CornerRadius(thickness, thickness)
            )

            // The flag hangs off the bar's tip and fades towards its point
            val flagLeft = left + len - thickness / 2f
            val flagRight = flagLeft + flagLen
            val path = Path().apply {
                moveTo(flagLeft, cy)
                lineTo(flagRight, cy + thickness / 3f)
                lineTo(flagRight, cy + thickness * 2f / 3f)
                lineTo(flagLeft, cy + thickness)
                close()
            }
            drawPath(path, flagBrush(colour, flagLeft, flagLen + thickness))
        }
    }
}

/** `j9.e.i()` — the reference's flag gradient, anchored on the flag's edge. */
private fun flagBrush(colour: Color, left: Float, width: Float): Brush =
    Brush.linearGradient(
        0f to withAlpha(colour, 160),
        0.3f to withAlpha(colour, 70),
        1f to withAlpha(colour, 0),
        start = Offset(left, 0f),
        end = Offset(left + width, 0f),
        tileMode = TileMode.Mirror
    )

// ═════════════════════════════════════════════════════════════════════════
//  2. dynamic_scale — j9.g
// ═════════════════════════════════════════════════════════════════════════
/**
 * `j9.g` — the same eleven-point `k9.d` curve, but drawn as 120 rounded bars
 * around the ring with no flag: the circle of bars breathes with the music.
 */
fun DrawScope.drawDynamicScale(g: EffectGeometry, t: Float) {
    val cx = center.x
    val cy = center.y
    val colour = g.colour
    val thickness = BAR_THICKNESS.toPx()
    val step = CURVE_STEP.toPx()
    val spec = effectSpectrum(t, 45)

    val curve = FxCurve(CURVE_POINTS)
    val ctrl = Array(CURVE_POINTS) { FxPt() }
    for (i in 0 until CURVE_POINTS) {
        ctrl[i].x = i * step
        ctrl[i].y = bucketAmp(spec[i], g)
    }
    curve.build(ctrl, step)
    val samples = curve.out

    val room = (g.maxRadius - g.ringRadius).coerceAtLeast(0f)
    for (i in 0 until RAY_COUNT) {
        val len = min(thickness + samples[i], room)
        if (len <= thickness * 0.25f) continue
        withTransform({ rotate(i * 360f / RAY_COUNT, Offset(cx, cy)) }) {
            drawRoundRect(
                colour,
                topLeft = Offset(cx + g.ringRadius, cy),
                size = Size(len, thickness),
                cornerRadius = CornerRadius(thickness, thickness)
            )
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════
//  3. explosive_particles — j9.c
// ═════════════════════════════════════════════════════════════════════════
/**
 * `j9.c` — two independent rings:
 *
 *  1. 120 dots on a ring 10dp outside the effect ring, each with a tapered
 *     spike pointing back inwards. `j9.c` paints the spike with a 10dp
 *     gradient anchored 10dp from the canvas edge, which every spike sits far
 *     beyond — so it clamps to the gradient's far stop and renders at a flat
 *     alpha 51, exactly as the reference does.
 *  2. an eleven-point Catmull-Rom ring driven by buckets 33…43 (not 0…10)
 *     at 32° spacing, stroked 1dp.
 */
fun DrawScope.drawExplosiveParticles(g: EffectGeometry, t: Float) {
    val cx = center.x
    val cy = center.y
    val colour = g.colour
    val dotR = DOT_RADIUS.toPx()
    val spike = SPIKE_THICKNESS.toPx()
    val step = CURVE_STEP.toPx()
    val gap = PARTICLE_GAP.toPx()
    val spec = effectSpectrum(t, 45)

    // `j9.c f12002s = f11994k + 10dp`, clamped so the dot still fits
    val headroom = max(dotR, spike / 2f)
    val base = min(g.ringRadius + gap, g.maxRadius - headroom).coerceAtLeast(0f)
    val pushRoom = (g.maxRadius - headroom - base).coerceAtLeast(0f)

    val curve = FxCurve(CURVE_POINTS)
    val ctrl = Array(CURVE_POINTS) { FxPt() }
    for (i in 0 until CURVE_POINTS) {
        ctrl[i].x = i * step
        ctrl[i].y = min(bucketAmp(spec[i], g), pushRoom)
    }
    curve.build(ctrl, step)
    val samples = curve.out

    // ── Dots + spikes (j9.c.i) ────────────────────────────────────────────
    val spikeColour = withAlpha(colour, 51)
    for (i in 0 until RAY_COUNT) {
        val r = base + min(samples[i], pushRoom)
        withTransform({ rotate(i * 360f / RAY_COUNT, Offset(cx, cy)) }) {
            drawCircle(colour, dotR, Offset(cx + r, cy))
            if (r > base + 0.5f) {
                val outer = cx + r
                val inner = cx + base
                val path = Path().apply {
                    moveTo(outer, cy - spike / 2f)
                    lineTo(inner, cy - spike / 4f)
                    lineTo(inner, cy + spike / 4f)
                    lineTo(outer, cy + spike / 2f)
                    close()
                }
                drawPath(path, spikeColour)
            }
        }
    }

    // ── The audio ring (j9.c.h) — buckets 33…43, 32° apart ────────────────
    val strokeW = RING_STROKE.toPx()
    val ceiling = (g.maxRadius - strokeW / 2f).coerceAtLeast(0f)
    val ring = FxSmoother(CURVE_POINTS)
    for (i in 0 until CURVE_POINTS) {
        val amp = bucketAmp(spec[33 + i], g)
        // j9.c: f11990g(8) * i * 4 degrees
        val deg = 32f * i
        val rad = deg * PI.toFloat() / 180f
        val r = min(g.ringRadius + amp, ceiling)
        ring.pts[i].x = cx + sin(rad) * r
        ring.pts[i].y = cy + cos(rad) * r
    }
    ring.smooth(TENSION)
    drawPath(ring.ringPath(), colour, style = Stroke(width = strokeW, cap = StrokeCap.Butt))
}

// ═════════════════════════════════════════════════════════════════════════
//  4. crystal_sonic — j9.a + j9.i
// ═════════════════════════════════════════════════════════════════════════
/**
 * `j9.a` — 90 buckets 4° apart (the one class that overrides `f11990g`),
 * each contributing an outer point at `ringR + amp` and an inner point at
 * `ringR − amp/2`. Both rings are smoothed with `k9.b` and stroked 2dp, and
 * every outer point is joined to its inner one — the crystal lattice.
 *
 * On top of that, `j9.i` throws three sparks out from behind the disc every
 * 500 ms: little triangles that spin, fly outward and fade.
 */
fun DrawScope.drawCrystalSonic(g: EffectGeometry, t: Float) {
    val cx = center.x
    val cy = center.y
    val colour = g.colour
    val strokeW = 2.dp.toPx()
    val ceiling = (g.maxRadius - strokeW / 2f).coerceAtLeast(0f)
    val spec = effectSpectrum(t, CRYSTAL_BUCKETS)

    val outer = Array(CRYSTAL_BUCKETS) { FxPt() }
    val inner = Array(CRYSTAL_BUCKETS) { FxPt() }
    for (i in 0 until CRYSTAL_BUCKETS) {
        val amp = bucketAmp(spec[i], g)
        val rad = (CRYSTAL_STEP_DEGREES * i) * PI.toFloat() / 180f
        val ux = sin(rad)
        val uy = cos(rad)
        val rOut = min(g.ringRadius + amp, ceiling)
        val rIn = (g.ringRadius - amp * 0.5f).coerceAtLeast(0f)
        outer[i].x = cx + ux * rOut
        outer[i].y = cy + uy * rOut
        inner[i].x = cx + ux * rIn
        inner[i].y = cy + uy * rIn
    }

    val smoother = FxSmoother(CRYSTAL_BUCKETS)

    // Outer lattice ring
    for (i in 0 until CRYSTAL_BUCKETS) {
        smoother.pts[i].x = outer[i].x
        smoother.pts[i].y = outer[i].y
    }
    smoother.smooth(TENSION)
    drawPath(smoother.ringPath(), colour, style = Stroke(width = strokeW, cap = StrokeCap.Butt))

    // Inner lattice ring
    for (i in 0 until CRYSTAL_BUCKETS) {
        smoother.pts[i].x = inner[i].x
        smoother.pts[i].y = inner[i].y
    }
    smoother.smooth(TENSION)
    drawPath(smoother.ringPath(), colour, style = Stroke(width = strokeW, cap = StrokeCap.Butt))

    // Spokes — `k9.b.f`, which skips coincident points
    for (i in 0 until CRYSTAL_BUCKETS) {
        val a = outer[i]
        val b = inner[i]
        if (a.x != b.x || a.y != b.y) {
            drawLine(colour, Offset(a.x, a.y), Offset(b.x, b.y), strokeWidth = strokeW)
        }
    }

    drawCrystalSparks(g, t, colour)
}

/**
 * `j9.i` — three sparks every 500 ms.
 *
 * The reference integrates the spark's own age on every frame (60 fps), which
 * closed-forms to `30 · age²` dp of travel, `60 · age²` degrees of spin and an
 * alpha of `250 − 60 · ∫(int)(2·age)`. Batch, index and every random are
 * hashed from the spawn slot so the whole thing stays a pure function of `t`.
 */
private fun DrawScope.drawCrystalSparks(g: EffectGeometry, t: Float, colour: Color) {
    val cx = center.x
    val cy = center.y
    // `j9.i.c`: start at (w/2) + (ringR * 2) / 3 — inside the disc, so the
    // sparks emerge from behind the record as they accelerate outwards.
    val startR = g.ringRadius * 2f / 3f
    val slot = floor(t / SPARK_INTERVAL).toLong()

    for (k in 0 until SPARK_HISTORY) {
        val batch = slot - k
        if (batch < 0) continue
        val age = t - batch * SPARK_INTERVAL
        if (age < 0f || age >= SPARK_LIFE) continue
        val alpha = sparkAlpha(age)
        if (alpha <= 0) continue

        val outward = (30f * age * age).dp.toPx()
        val spin = 60f * age * age

        for (j in 0 until SPARK_BATCH) {
            val dir = sparkRandom(batch, j, 0) * 360f
            val sx = 2f + sparkRandom(batch, j, 1) // 2..3 dp wide
            val sy = 1f + sparkRandom(batch, j, 2) // 1..2 dp tall
            val spin0 = sparkRandom(batch, j, 3) * 360f

            // The canvas turns by `dir` around its centre, so the spark flies
            // out along that bearing from the point `startR` out.
            val rad = dir * PI.toFloat() / 180f
            val dist = startR + outward
            val ox = cx + cos(rad) * dist
            val oy = cy + sin(rad) * dist

            // `j9.i`'s triangle (0,0) (10,0) (4,8.6) about its own centre
            val spinRad = (spin0 + spin) * PI.toFloat() / 180f
            val cs = cos(spinRad)
            val sn = sin(spinRad)
            val local = arrayOf(
                floatArrayOf(-5f * sx, -4.3f * sy),
                floatArrayOf(5f * sx, -4.3f * sy),
                floatArrayOf(-1f * sx, 4.3f * sy)
            )
            val path = Path()
            for (i in local.indices) {
                val lx = local[i][0]
                val ly = local[i][1]
                val fx = ox + lx * cs - ly * sn
                val fy = oy + lx * sn + ly * cs
                if (i == 0) path.moveTo(fx, fy) else path.lineTo(fx, fy)
            }
            path.close()
            drawPath(path, withAlpha(colour, alpha))
        }
    }
}

/** `j9.i` alpha, integrated from the reference's per-frame decay. */
private fun sparkAlpha(age: Float): Int {
    if (age <= 0f) return 250
    val n = (2f * age).toInt()
    // ∫₀^age (int)(2·τ) dτ = n·age − n²/4 − n/4
    val integral = n * age - n * n / 4f - n / 4f
    return (250f - 60f * integral).coerceIn(0f, 250f).toInt()
}

/** Deterministic 0..1 for spawn [batch], spark [index] and [salt]. */
private fun sparkRandom(batch: Long, index: Int, salt: Int): Float {
    var h = batch * 0x9E3779B9L + index * 0x85EBCA77L + salt * 0xC2B2AE35L
    h = h xor (h ushr 27)
    // 0x9E3779B97F4A7C15 — Kotlin rejects the hex form (it exceeds the signed
    // Long range), so the identical bit pattern is written as a negative long.
    h *= -7046029254386353131L
    h = h xor (h ushr 31)
    return ((h ushr 40) and 0xFFFFFF).toFloat() / 0x1000000.toFloat()
}

// ═════════════════════════════════════════════════════════════════════════
//  Private helpers (this file only — k9.* ported here)
// ═════════════════════════════════════════════════════════════════════════

/** Mutable 2-D point; this file's stand-in for `android.graphics.PointF`. */
private class FxPt(var x: Float = 0f, var y: Float = 0f)

/** `j9.b` audio bucket → px push-out. Buckets under 8/128 count as silence. */
private fun bucketAmp(bucket: Float, g: EffectGeometry): Float =
    if (bucket < 0.06f) 0f else bucket * g.maxAmplitude

/** `k9.b.g` / `k9.d.f` — out = b + (a − b)·f, truncated to whole pixels. */
private fun lerp(out: FxPt, a: FxPt, b: FxPt, f: Double) {
    out.x = (((a.x - b.x).toDouble() * f) + b.x.toDouble()).toInt().toFloat()
    out.y = (((a.y - b.y).toDouble() * f) + b.y.toDouble()).toInt().toFloat()
}

/** `k9.b.c` / `k9.d.c` — Euclidean distance. */
private fun dist(a: FxPt, b: FxPt): Double =
    sqrt(((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y)).toDouble())

/** `k9.a.a` — cubic bézier at [u], written into [out]. */
private fun bezier(u: Float, p0: FxPt, p1: FxPt, p2: FxPt, p3: FxPt, out: FxPt) {
    val v = 1f - u
    val v2 = v * v
    val u2 = u * u
    out.x = p0.x * v2 * v + p1.x * 3f * u * v2 + p2.x * 3f * v * u2 + p3.x * u2 * u
    out.y = p0.y * v2 * v + p1.y * 3f * u * v2 + p2.y * 3f * v * u2 + p3.y * u2 * u
}

/**
 * `k9.b` — closed Catmull-Rom smoother: N points in, N cubic béziers out.
 * Kept private because another file in this package owns similarly named
 * helpers.
 */
private class FxSmoother(n: Int) {
    /** The ring's control points, written by the caller before [smooth]. */
    val pts: Array<FxPt> = Array(n) { FxPt() }

    private val mids = Array(n) { FxPt() }
    private val tans = Array(n) { FxPt() }
    private val ctrls = Array(n * 2) { FxPt() }
    private val offA = FxPt()
    private val offB = FxPt()

    /** `k9.b.a(points, tension)` — computes the bézier control points. */
    fun smooth(tension: Double) {
        val n = pts.size
        if (n == 0) return

        for (i in 0 until n) {
            val a = pts[i]
            val b = pts[(i + 1) % n]
            mids[i].x = (a.x + b.x) / 2f
            mids[i].y = (a.y + b.y) / 2f
        }
        for (i in 0 until n) {
            val d1 = dist(pts[i], pts[(i + 1) % n])
            val d2 = dist(pts[(i + 1) % n], pts[(i + 2) % n])
            val sum = d1 + d2
            val frac = if (sum > 0.0) d1 / sum else 0.0
            lerp(tans[i], mids[(i + 1) % n], mids[i], frac)
        }
        for (i in 0 until n) {
            val next = (i + 1) % n
            val tan = tans[i]
            val p = pts[next]
            val dx = tan.x - p.x
            val dy = tan.y - p.y
            offA.x = mids[i].x - dx
            offA.y = mids[i].y - dy
            offB.x = mids[next].x - dx
            offB.y = mids[next].y - dy
            lerp(ctrls[2 * i], offA, p, tension)
            lerp(ctrls[2 * i + 1], offB, p, tension)
        }
    }

    /** `k9.b.b` — moveTo(p[i]); cubicTo(c[2i−1], c[2i], p[i+1]), cyclically. */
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
}

/**
 * `k9.d` — an open 1-D curve: a handful of control points padded at both ends,
 * smoothed with the same Catmull-Rom maths as `k9.b` and then walked once to
 * record a value every `step` of x, giving [SAMPLE_COUNT] samples.
 *
 * Every computed control point is truncated to whole pixels exactly as the
 * reference does (`k9.b.g`, `k9.d.f`).
 */
private class FxCurve(count: Int) {
    /** `f12333c` — the resampled values, in the same units as the inputs. */
    val out = FloatArray(SAMPLE_COUNT)

    private val n = count
    /** `f12334d` — the control points plus one pad at each end. */
    private val d = Array(count + 3) { FxPt() }
    private val mids = Array(count + 2) { FxPt() }
    private val tans = Array(count + 2) { FxPt() }
    private val ctrls = Array(count * 2 + 4) { FxPt() }
    private val offA = FxPt()
    private val offB = FxPt()
    private val sample = FxPt()

    /** `k9.d.h` — pad the ends, then adopt the caller's control points. */
    private fun setPoints(points: Array<FxPt>, step: Float) {
        val last = points.size - 1
        d[0].x = (-step).toInt().toFloat()
        d[0].y = points[last].y
        d[n + 1].x = (points[last].x + step).toInt().toFloat()
        d[n + 1].y = points[0].y
        d[n + 2].x = (points[last].x + step + step).toInt().toFloat()
        d[n + 2].y = points[1].y
        for (i in points.indices) d[i + 1] = points[i]
    }

    /** `k9.d.a(tension)` — control points from the padded list. */
    private fun smooth(tension: Double) {
        for (i in 0 until n + 2) {
            val a = d[i]
            val b = d[i + 1]
            mids[i].x = (a.x + b.x) / 2f
            mids[i].y = (a.y + b.y) / 2f
        }
        for (i in 0 until n + 1) {
            val d1 = dist(d[i], d[i + 1])
            val d2 = dist(d[i + 1], d[i + 2])
            val sum = d1 + d2
            val frac = if (sum > 0.0) d1 / sum else 0.0
            lerp(tans[i], mids[i + 1], mids[i], frac)
        }
        var k = 0
        for (i in 0 until n + 1) {
            val next = i + 1
            val tan = tans[i]
            val p = d[next]
            val dx = tan.x - p.x
            val dy = tan.y - p.y
            offA.x = mids[i].x - dx
            offA.y = mids[i].y - dy
            offB.x = mids[next].x - dx
            offB.y = mids[next].y - dy
            lerp(ctrls[k], offA, p, tension)
            lerp(ctrls[k + 1], offB, p, tension)
            k += 2
        }
    }

    /** `k9.d.b` — walk the curve, recording a value every `step` of x. */
    private fun resample() {
        val stepX = d[n + 1].x / SAMPLE_COUNT
        var threshold = 0f
        var oi = 0
        var pi = 1
        while (pi < n + 1) {
            val a = d[pi]
            val b = d[pi + 1]
            val c1 = ctrls[pi * 2 - 1]
            val c2 = ctrls[pi * 2]
            val iMax = max(abs(a.x - b.x), abs(a.y - b.y)).toInt()
            var j = 0
            while (j < iMax) {
                bezier(j / iMax.toFloat(), a, c1, c2, b, sample)
                if (sample.x >= threshold && oi < SAMPLE_COUNT) {
                    out[oi] = sample.y
                    oi++
                    threshold += stepX
                }
                j++
            }
            pi++
        }
        // Slots the walk never reaches keep their previous value, which is 0
        // on the first frame — the reference behaves the same way.
    }

    /** `k9.d.h` + `k9.d.a(0.8)` + `k9.d.b()` in one pass. */
    fun build(points: Array<FxPt>, step: Float) {
        setPoints(points, step)
        smooth(TENSION)
        resample()
    }
}
