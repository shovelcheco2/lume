package io.github.shovelcheco2.lume.core.media.edit.render

import kotlin.math.pow

/**
 * Warmth and Tint as a von Kries adaptation in Bradford cone space: the image's white is moved to a Planckian white
 * of another temperature (warmth) and nudged off the locus toward magenta or green (tint). Returns a row-major 3x3
 * matrix on linear sRGB that keeps the luminance of grey.
 */
object WhiteBalance {
    private const val REFERENCE_K = 6500f

    val Identity = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)

    private val RgbToXyz = floatArrayOf(
        0.4124f, 0.3576f, 0.1805f,
        0.2126f, 0.7152f, 0.0722f,
        0.0193f, 0.1192f, 0.9505f,
    )
    private val Bradford = floatArrayOf(
        0.8951f, 0.2664f, -0.1614f,
        -0.7502f, 1.7135f, 0.0367f,
        0.0389f, -0.0685f, 1.0296f,
    )

    fun matrix(warmth: Float, tint: Float): FloatArray {
        if (warmth == 0f && tint == 0f) return Identity.copyOf()
        val target = REFERENCE_K * 2f.pow(-0.6f * warmth)
        val (tx, ty) = planckian(target)
        val (rx, ry) = planckian(REFERENCE_K)
        val dst = mul(Bradford, xyToXyz(tx, ty - 0.025f * tint))
        val src = mul(Bradford, xyToXyz(rx, ry))
        val gain = floatArrayOf(dst[0] / src[0], 0f, 0f, 0f, dst[1] / src[1], 0f, 0f, 0f, dst[2] / src[2])
        val toCone = mul3(Bradford, RgbToXyz)
        val m = mul3(invert(toCone), mul3(gain, toCone))
        val grey = (0..2).sumOf { r -> ((m[r * 3] + m[r * 3 + 1] + m[r * 3 + 2]) * RgbToXyz[3 + r]).toDouble() }.toFloat()
        return FloatArray(9) { m[it] / grey }
    }

    internal fun planckian(kelvin: Float): Pair<Float, Float> {
        val t = kelvin.coerceIn(1667f, 25000f).toDouble()
        val x = if (t <= 4000) {
            -0.2661239e9 / (t * t * t) - 0.2343589e6 / (t * t) + 0.8776956e3 / t + 0.179910
        } else {
            -3.0258469e9 / (t * t * t) + 2.1070379e6 / (t * t) + 0.2226347e3 / t + 0.240390
        }
        val y = when {
            t <= 2222 -> -1.1063814 * x * x * x - 1.34811020 * x * x + 2.18555832 * x - 0.20219683
            t <= 4000 -> -0.9549476 * x * x * x - 1.37418593 * x * x + 2.09137015 * x - 0.16748867
            else -> 3.0817580 * x * x * x - 5.87338670 * x * x + 3.75112997 * x - 0.37001483
        }
        return x.toFloat() to y.toFloat()
    }

    private fun xyToXyz(x: Float, y: Float) = floatArrayOf(x / y, 1f, (1f - x - y) / y)

    private fun mul(m: FloatArray, v: FloatArray) = FloatArray(3) { r -> m[r * 3] * v[0] + m[r * 3 + 1] * v[1] + m[r * 3 + 2] * v[2] }

    internal fun mul3(a: FloatArray, b: FloatArray) = FloatArray(9) { i ->
        val r = i / 3
        val c = i % 3
        a[r * 3] * b[c] + a[r * 3 + 1] * b[3 + c] + a[r * 3 + 2] * b[6 + c]
    }

    internal fun invert(m: FloatArray): FloatArray {
        val (a, b, c) = Triple(m[0], m[1], m[2])
        val (d, e, f) = Triple(m[3], m[4], m[5])
        val (g, h, i) = Triple(m[6], m[7], m[8])
        val det = a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g)
        return floatArrayOf(
            (e * i - f * h) / det, (c * h - b * i) / det, (b * f - c * e) / det,
            (f * g - d * i) / det, (a * i - c * g) / det, (c * d - a * f) / det,
            (d * h - e * g) / det, (b * g - a * h) / det, (a * e - b * d) / det,
        )
    }
}
