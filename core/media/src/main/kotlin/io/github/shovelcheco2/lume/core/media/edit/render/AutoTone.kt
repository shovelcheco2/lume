package io.github.shovelcheco2.lume.core.media.edit.render

import kotlin.math.ln

class LuminanceHistogram(val bins: IntArray) {
    init {
        require(bins.size == 256)
    }

    val total: Long = bins.fold(0L) { acc, n -> acc + n }

    fun percentile(q: Float): Float {
        if (total == 0L) return 0.5f
        val target = q * total
        var seen = 0L
        for (i in bins.indices) {
            seen += bins[i]
            if (seen >= target) return (i + 0.5f) / 256f
        }
        return 1f
    }

    fun fractionAbove(l: Float): Float {
        if (total == 0L) return 0f
        val from = (l * 256f).toInt().coerceIn(0, 255)
        var n = 0L
        for (i in from..255) n += bins[i]
        return n.toFloat() / total
    }

    companion object {
        fun ofArgb(pixels: IntArray): LuminanceHistogram {
            val bins = IntArray(256)
            for (p in pixels) bins[lumaByte(p)]++
            return LuminanceHistogram(bins)
        }

        internal fun lumaByte(argb: Int): Int {
            val r = (argb shr 16) and 0xFF
            val g = (argb shr 8) and 0xFF
            val b = argb and 0xFF
            return ((r * 2126 + g * 7152 + b * 722 + 5000) / 10000).coerceIn(0, 255)
        }
    }
}

/**
 * What the Auto dial does at +1, in dial units added to the other adjustments (scaled by the Auto value). Derived
 * once per image from its luminance histogram: stretch to the white point, set the black point, open a dark median
 * with shadows and brightness, hold clipped highlights and add contrast to flat images.
 */
data class AutoTone(
    val exposure: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val contrast: Float = 0f,
    val brightness: Float = 0f,
    val blackPoint: Float = 0f,
    val vibrance: Float = 0f,
) {
    companion object {
        val Default = AutoTone(shadows = 0.1f, contrast = 0.1f, vibrance = 0.15f)

        fun from(h: LuminanceHistogram): AutoTone {
            if (h.total == 0L) return Default
            val low = h.percentile(0.005f)
            val high = h.percentile(0.995f)
            val p05 = h.percentile(0.05f)
            val p95 = h.percentile(0.95f)
            val median = h.percentile(0.5f)
            val clipped = h.fractionAbove(0.97f)

            val exposure = if (high < 0.9f) (ln(0.95f / high) / ln(2f) / 1.5f).coerceIn(0f, 0.6f) else 0f
            val blackPoint = if (low > 0.03f) ((low - 0.01f) / 0.15f).coerceIn(0f, 0.6f) else 0f
            val shadows = if (median < 0.4f) ((0.4f - median) * 2f).coerceIn(0f, 0.6f) else 0f
            val brightness = ((0.45f - median) * 1f).coerceIn(-0.3f, 0.3f)
            val highlights = if (clipped > 0.02f) -(clipped * 10f).coerceIn(0f, 0.6f) else 0f
            val spread = p95 - p05
            val contrast = if (spread < 0.6f) (0.6f - spread).coerceIn(0f, 0.4f) else 0f
            return AutoTone(
                exposure = exposure,
                highlights = highlights,
                shadows = shadows,
                contrast = contrast,
                brightness = brightness,
                blackPoint = blackPoint,
                vibrance = 0.15f,
            )
        }
    }
}
