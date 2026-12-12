package com.jahanmusic.app.effects

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * The seven playback animations of the reference music player, ported from
 * its decompiled sources:
 *
 *   com.ijoysoft.music.view.effect.EffectView   — the view that draws them
 *   j9.a … j9.j                                 — the seven renderers
 *   j9.b                                        — shared geometry / audio
 *   k9.a … k9.e                                 — smoothing, curve, palette
 *
 * The reference draws an effect OUTSIDE a circle of `0.7 * min(w,h) / 2` and
 * clips the inside away, so the album art is framed and never covered. Here
 * that circle is the vinyl disc the caller passes in (`discRadius`), which is
 * why every effect runs around the disc rather than around the image inside
 * it.
 *
 * The reference is fed real audio buckets (`EffectView.b(byte[])`); we have
 * no analyser, so [effectSpectrum] synthesises them from time alone — smooth,
 * bass-heavy and riding a steady pulse, which is what makes the effects move
 * the way they do in the reference clip.
 *
 * Everything in this package is a pure function of `(key, time, geometry)`,
 * so Compose can call it on every frame without keeping state.
 */

/** The seven keys, in the reference picker order (Fantasy Planet first). */
val playbackEffectKeys: List<String> = listOf(
    "fantasy_planet",
    "beat_melody",
    "psychedelic_waves",
    "music_ray",
    "explosive_particles",
    "dynamic_scale",
    "crystal_sonic"
)

/** English label of each effect (reference `strings.xml`: effect_1..7). */
private val effectLabels: Map<String, String> = mapOf(
    "crystal_sonic" to "Crystal Sonic",
    "dynamic_scale" to "Dynamic Scale",
    "explosive_particles" to "Explosive Particles",
    "music_ray" to "Music Ray",
    "psychedelic_waves" to "Psychedelic Waves",
    "beat_melody" to "Beat Melody",
    "fantasy_planet" to "Fantasy Planet"
)

/** Effect colours (reference `colors.xml`: effect_color_1..7). */
private val effectColours: Map<String, Color> = mapOf(
    "crystal_sonic" to Color(0xFFF06850),
    "dynamic_scale" to Color(0xFFF070A8),
    "explosive_particles" to Color(0xFFF8B0D0),
    "music_ray" to Color(0xFF58C0C8),
    "psychedelic_waves" to Color(0xFF60D0E0),
    "beat_melody" to Color(0xFF98B8E0),
    "fantasy_planet" to Color(0xFFFFFFFF)
)

/** English display label for [key]. */
fun effectLabel(key: String): String = effectLabels[key] ?: "Effect"

/** The reference colour for [key]. */
fun effectColor(key: String): Color = effectColours[key] ?: Color.White

/**
 * Where an effect has to draw. Ported from the reference's `j9.b` base class,
 * whose fixed values (`fMin = 0.7 * min / 2`, 10dp padding, `fMin * 0.26`
 * amplitude) are expressed here relative to the disc the caller passes in and
 * scaled down to the room that is actually left outside it, so nothing is ever
 * drawn past the layer's edge.
 */
class EffectGeometry(
    /** Radius of the circle the effect must surround (the vinyl disc). */
    val discRadius: Float,
    /** Hard outer bound — nothing may be drawn beyond this. */
    val maxRadius: Float,
    /** Radius the effect's elements hang off (disc + padding). */
    val ringRadius: Float,
    /** Largest audio-driven push-out of an element. */
    val maxAmplitude: Float,
    /** The effect's base colour. */
    val colour: Color,
    /** The effect's four-step palette (reference `k9.c.b(colour, 4, 30)`). */
    val palette: List<Color>
) {
    /** Room left outside the disc before the layer's edge. */
    val band: Float get() = (maxRadius - discRadius).coerceAtLeast(0f)
}

/**
 * Draws effect [key] around a circle of radius [discRadius] px (the outer
 * edge of the vinyl disc), never past `min(w,h) / 2 * 0.98`.
 *
 * [t] is elapsed time in seconds. The inside of the disc is clipped away
 * exactly like the reference's `setEnableClip(true)`, so the effect only ever
 * runs around the disc.
 */
fun DrawScope.drawPlaybackEffect(key: String, t: Float, discRadius: Float) {
    if (discRadius <= 0f || size.minDimension <= 0f) return

    val maxRadius = size.minDimension / 2f * 0.98f
    val band = (maxRadius - discRadius).coerceAtLeast(0f)
    if (band < 4.dp.toPx()) return // no room outside the disc to draw into

    // j9.b: padding 10dp, amplitude 0.26 * radius — both squeezed to fit
    val padding = min(10.dp.toPx(), band * 0.25f)
    val amplitude = min(discRadius * 0.26f, band * 0.75f)
    val colour = effectColor(key)

    val geometry = EffectGeometry(
        discRadius = discRadius,
        maxRadius = maxRadius,
        ringRadius = discRadius + padding,
        maxAmplitude = amplitude,
        colour = colour,
        palette = effectPalette(colour)
    )

    // The reference clips everything inside the album circle out
    // (EffectView.setEnableClip(true)) so the effect frames the artwork.
    val inner = Path().apply {
        addOval(
            Rect(
                center.x - discRadius,
                center.y - discRadius,
                center.x + discRadius,
                center.y + discRadius
            )
        )
    }
    clipPath(inner, ClipOp.Difference) {
        when (key) {
            "crystal_sonic" -> drawCrystalSonic(geometry, t)
            "dynamic_scale" -> drawDynamicScale(geometry, t)
            "explosive_particles" -> drawExplosiveParticles(geometry, t)
            "music_ray" -> drawMusicRay(geometry, t)
            "psychedelic_waves" -> drawPsychedelicWaves(geometry, t)
            "beat_melody" -> drawBeatMelody(geometry, t)
            "fantasy_planet" -> drawFantasyPlanet(geometry, t)
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════
//  Shared helpers (ported from k9.* and EffectView)
// ═════════════════════════════════════════════════════════════════════════

/** The reference's `k9.c.c(colour, alpha)` — same RGB, new alpha (0..255). */
fun withAlpha(colour: Color, alpha: Int): Color =
    colour.copy(alpha = alpha.coerceIn(0, 255) / 255f)

/** Builds an ARGB colour from 0..255 components. */
fun argb(a: Int, r: Int, g: Int, b: Int): Color =
    Color(
        ((a.coerceIn(0, 255) shl 24) or
            (r.coerceIn(0, 255) shl 16) or
            (g.coerceIn(0, 255) shl 8) or
            b.coerceIn(0, 255)).toLong() and 0xFFFFFFFFL
    )

/**
 * The reference's `k9.c.b(colour, 4, 30)` — four tints of the effect colour
 * used by the layered effects (psychedelic waves, beat melody).
 */
fun effectPalette(colour: Color): List<Color> {
    val a = (colour.alpha * 255f).toInt()
    val r = (colour.red * 255f).toInt()
    val g = (colour.green * 255f).toInt()
    val b = (colour.blue * 255f).toInt()
    val iMax = if (g > b) maxOf(r, g) else maxOf(r, b)
    return (0..3).map { j ->
        val v = ((j - 2) * 30 + iMax).coerceIn(0, 255)
        when (j) {
            0 -> argb(a, v, g, b)
            1 -> argb(a, r, v, b)
            2 -> argb(a, r, g, v)
            else -> argb(a, v, g, b)
        }
    }
}

/**
 * Fixed pseudo-random frequency/phase table for [effectSpectrum] — pairs of
 * (angular frequency, phase), deterministic so every frame is reproducible.
 */
private val spectrumTable: FloatArray = FloatArray(512).also { table ->
    val rnd = Random(20_260_711)
    var i = 0
    while (i < table.size) {
        table[i] = 0.5f + rnd.nextFloat() * 6f // rad/s
        table[i + 1] = rnd.nextFloat() * 2f * PI.toFloat()
        i += 2
    }
}

/**
 * [n] buckets of 0..1 "audio", synthesised from time alone: low buckets move
 * slower and stronger (bass), high ones faster, all riding a steady ~114 BPM
 * pulse. This is what feeds `maxAmplitude` in every effect, standing in for
 * the reference's real spectrum.
 */
fun effectSpectrum(t: Float, n: Int): FloatArray {
    if (n <= 0) return FloatArray(0)
    val beat = 0.5f + 0.5f * sin(t * 2f * PI.toFloat() * 1.9f)
    val out = FloatArray(n)
    for (i in 0 until n) {
        val scale = 1f - 0.55f * (i.toFloat() / n)
        val f = spectrumTable[(i * 2) % spectrumTable.size] * scale
        val p = spectrumTable[(i * 2 + 1) % spectrumTable.size]
        val slow = 0.5f + 0.5f * sin(t * f + p)
        val fast = 0.5f + 0.5f * sin(t * f * 1.7f + p * 2f)
        out[i] = ((slow * 0.7f + fast * 0.3f) * (0.35f + 0.65f * beat))
            .coerceIn(0f, 1f)
    }
    return out
}
