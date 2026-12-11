package io.github.shovelcheco2.lume.core.media.edit.render

import kotlin.math.max
import kotlin.math.pow

/**
 * Amounts for the luminance tone curve, each -1..1 like the dials. The same curve shapes the adjustments and the
 * filter looks; [EditShader] carries an AGSL copy of [apply] that must stay in step with it.
 */
data class ToneParams(
    val brilliance: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val contrast: Float = 0f,
    val brightness: Float = 0f,
    val blackPoint: Float = 0f,
) {
    val isIdentity: Boolean
        get() = brilliance == 0f && highlights == 0f && shadows == 0f && contrast == 0f && brightness == 0f && blackPoint == 0f

    fun apply(l: Float, local: Float = l): Float {
        var y = l
        if (brilliance != 0f) {
            val b = brilliance
            val dark = 1f - smoothstep(0f, 0.55f, local)
            val bright = smoothstep(0.45f, 1f, local)
            val c = y.coerceIn(0f, 1f)
            // The lift fades to nothing at pure black so dark backgrounds do not turn into grey haze.
            y += b * (dark * (if (b > 0) 0.35f * kotlin.math.sqrt(c) * (1f - c) else 0.28f * c) -
                0.18f * bright * (if (b > 0) y else 1f - y))
            y += 0.2f * b * (l - local)
        }
        if (highlights != 0f) {
            val w = smoothstep(0.4f, 1f, y)
            y += highlights * 0.32f * w * (if (highlights < 0) y else 1f - y)
        }
        if (shadows != 0f) {
            val w = 1f - smoothstep(0f, 0.6f, y)
            val c = y.coerceIn(0f, 1f)
            y += shadows * 0.45f * w * (if (shadows > 0) kotlin.math.sqrt(c) * (1f - c) else c)
        }
        y = y.coerceIn(0f, 1f)
        if (contrast > 0f) {
            y += (y * y * (3f - 2f * y) - y) * 0.75f * contrast
        } else if (contrast < 0f) {
            y += ((0.5f + (y - 0.5f) * 0.65f) - y) * -contrast
        }
        if (brightness != 0f) y = y.coerceIn(0f, 1f).pow(2f.pow(-0.7f * brightness))
        if (blackPoint > 0f) {
            val k = 0.15f * blackPoint
            y = max(y - k, 0f) / (1f - k)
        } else if (blackPoint < 0f) {
            val k = 0.1f * -blackPoint
            y = k + y * (1f - k)
        }
        return y
    }

    companion object {
        val None = ToneParams()

        internal fun smoothstep(e0: Float, e1: Float, x: Float): Float {
            val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }

        internal fun applyLuma(rgb: FloatArray, from: Float, to: Float) {
            val k = smoothstep(0f, 0.04f, from)
            val ratio = to / max(from, 1e-4f)
            for (i in 0..2) {
                val add = rgb[i] + (to - from)
                rgb[i] = add + (rgb[i] * ratio - add) * k
            }
            if (to >= 1f) {
                rgb.fill(1f)
                return
            }
            val m = max(rgb[0], max(rgb[1], rgb[2]))
            if (m > 1f) for (i in 0..2) rgb[i] = to + (rgb[i] - to) * ((1f - to) / (m - to))
        }
    }
}
