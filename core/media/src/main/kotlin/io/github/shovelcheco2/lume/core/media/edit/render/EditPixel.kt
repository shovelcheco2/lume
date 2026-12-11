package io.github.shovelcheco2.lume.core.media.edit.render

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

internal object EditPixel {
    private val W = floatArrayOf(0.2126f, 0.7152f, 0.0722f)

    fun luma(c: FloatArray) = c[0] * W[0] + c[1] * W[1] + c[2] * W[2]

    fun apply(rgb: FloatArray, u: EditUniforms, x: Float = 0.5f, y: Float = 0.5f): FloatArray {
        var c = rgb.copyOf()
        if (u.lookAmount > 0f) c = look(c, u.look, u.lookAmount)

        val wb = u.whiteBalance
        if (u.exposureGain != 1f || wb[0] != 1f || wb[4] != 1f || wb[8] != 1f) {
            val lin = FloatArray(3) { toLinear(c[it].coerceIn(0f, 1f)) }
            var out = FloatArray(3) { r -> (wb[r * 3] * lin[0] + wb[r * 3 + 1] * lin[1] + wb[r * 3 + 2] * lin[2]) * u.exposureGain }
            if (u.exposureGain > 1f) {
                val t = ((u.exposureGain - 1f) * 4f).coerceIn(0f, 1f)
                out = FloatArray(3) { out[it] + (shoulder(out[it]) - out[it]) * t }
            }
            c = FloatArray(3) { fromLinear(out[it].coerceIn(0f, 1f)) }
        }

        val l1 = luma(c)
        ToneParams.applyLuma(c, l1, u.tone.apply(l1))

        var l = luma(c)
        for (i in 0..2) c[i] = l + (c[i] - l) * u.saturation
        if (u.vibrance != 0f) {
            val hi = max(c[0], max(c[1], c[2]))
            val lo = min(c[0], min(c[1], c[2]))
            val sat = hi - lo
            var skin = 0f
            if (c[0] >= c[1] && c[1] >= c[2] && sat > 0f) skin = (1f - abs((c[1] - c[2]) / sat - 0.5f) * 2f).coerceIn(0f, 1f)
            val amt = if (u.vibrance > 0f) {
                1.2f * u.vibrance * (1f - sat) * (1f - sat) * (1f - 0.7f * skin)
            } else {
                0.8f * u.vibrance * (1f - 0.5f * sat)
            }
            l = luma(c)
            for (i in 0..2) c[i] = l + (c[i] - l) * (1f + amt)
        }

        if (u.vignette != 0f) {
            val dx = (x - 0.5f) * 2f
            val dy = (y - 0.5f) * 2f
            val f = ToneParams.smoothstep(0.25f, 1f, sqrt(dx * dx + dy * dy) * 0.7071f)
            for (i in 0..2) {
                c[i] = if (u.vignette > 0f) c[i] * (1f - 0.8f * u.vignette * f) else c[i] + (1f - c[i]) * (-u.vignette * 0.55f * f)
            }
        }
        return FloatArray(3) { c[it].coerceIn(0f, 1f) }
    }

    private fun look(c: FloatArray, look: FilterLook, amount: Float): FloatArray {
        var f = floatArrayOf(c[0] * look.gain.first, c[1] * look.gain.second, c[2] * look.gain.third)
        if (look.mono) {
            val m = f[0] * look.monoMix.first + f[1] * look.monoMix.second + f[2] * look.monoMix.third
            f = floatArrayOf(m, m, m)
        }
        val lf = luma(f)
        val lt = look.tone.apply(lf)
        ToneParams.applyLuma(f, lf, lt)
        val lit = ToneParams.smoothstep(0f, 0.4f, lt)
        val dark = (1f - lt) * (1f - lt) * (1f - lt)
        val tint = look.tint.toList()
        val shadow = look.shadowTint.toList()
        return FloatArray(3) {
            val v = (lt + (f[it] - lt) * look.saturation + tint[it] * lit + shadow[it] * dark).coerceIn(0f, 1f)
            c[it] + (v - c[it]) * amount
        }
    }

    private fun shoulder(x: Float) = if (x <= 0.8f) x else 0.8f + 0.2f * (1f - exp(-(x - 0.8f) / 0.2f))

    fun toLinear(v: Float) = if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)

    fun fromLinear(v: Float) = if (v <= 0.0031308f) v * 12.92f else 1.055f * v.pow(1f / 2.4f) - 0.055f
}
