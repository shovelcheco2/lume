package io.github.shovelcheco2.lume.core.media.edit

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 3×3 projective transform in Android `Matrix` value order (row major), mapping (x, y, 1):
 * x' = (m0·x + m1·y + m2) / w, y' = (m3·x + m4·y + m5) / w, w = m6·x + m7·y + m8.
 */
class Projective private constructor(private val m: DoubleArray) {
    fun then(next: Projective): Projective {
        val a = next.m
        val b = m
        val r = DoubleArray(9)
        for (row in 0..2) for (col in 0..2) {
            r[row * 3 + col] = a[row * 3] * b[col] + a[row * 3 + 1] * b[3 + col] + a[row * 3 + 2] * b[6 + col]
        }
        return Projective(r)
    }

    fun map(x: Float, y: Float): Pair<Float, Float> {
        val w = m[6] * x + m[7] * y + m[8]
        return ((m[0] * x + m[1] * y + m[2]) / w).toFloat() to ((m[3] * x + m[4] * y + m[5]) / w).toFloat()
    }

    fun values(): FloatArray = FloatArray(9) { m[it].toFloat() }

    val isAffine: Boolean get() = m[6] == 0.0 && m[7] == 0.0 && m[8] == 1.0

    companion object {
        val Identity = Projective(doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0))

        fun translate(dx: Float, dy: Float) = Projective(doubleArrayOf(1.0, 0.0, dx.toDouble(), 0.0, 1.0, dy.toDouble(), 0.0, 0.0, 1.0))
        fun scale(sx: Float, sy: Float) = Projective(doubleArrayOf(sx.toDouble(), 0.0, 0.0, 0.0, sy.toDouble(), 0.0, 0.0, 0.0, 1.0))

        fun rotate(degrees: Float): Projective {
            val r = Math.toRadians(degrees.toDouble())
            val c = cos(r).snap()
            val s = sin(r).snap()
            return Projective(doubleArrayOf(c, -s, 0.0, s, c, 0.0, 0.0, 0.0, 1.0))
        }

        fun perspective(px: Double, py: Double) = Projective(doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, px, py, 1.0))

        // Exact zeros and ones keep quarter turns from smearing pixels at the edges.
        private fun Double.snap(): Double = when {
            abs(this) < 1e-9 -> 0.0
            abs(this - 1) < 1e-9 -> 1.0
            abs(this + 1) < 1e-9 -> -1.0
            else -> this
        }
    }
}

data class RenderPlan(val width: Int, val height: Int, val transform: Projective)

/**
 * The crop geometry of a recipe, shared by the editor preview and the saved file so both show the same pixels.
 *
 * The upright source is flipped and turned, giving the *canvas*: a rectangle of the turned size. The turned photo is
 * then warped about the canvas center by the keystone ([CropState.vertical]/[CropState.horizontal]), rotated by the
 * straighten angle and zoomed just enough that it still covers the whole canvas, so any crop rectangle inside the canvas
 * (fractions [CropState.left]…) only ever holds photo pixels.
 */
object EditGeometry {
    const val MAX_PIXELS = 50_000_000L

    const val KEYSTONE = 0.3

    fun turnedSize(width: Int, height: Int, quarterTurns: Int): Pair<Int, Int> =
        if (Math.floorMod(quarterTurns, 2) == 1) height to width else width to height

    private fun keystone(tw: Float, th: Float, crop: CropState): Projective {
        val half = max(tw, th) / 2.0
        return Projective.perspective(crop.horizontal * KEYSTONE / half, -crop.vertical * KEYSTONE / half)
    }

    /**
     * Zoom that makes the keystoned, straightened photo cover the canvas: for every edge n·p = d of the warped photo
     * (convex, around the center) each canvas corner c needs n·c ≤ s·d.
     */
    fun fill(tw: Float, th: Float, crop: CropState): Float {
        if (crop.straighten == 0f && crop.vertical == 0f && crop.horizontal == 0f) return 1f
        val warp = keystone(tw, th, crop).then(Projective.rotate(-crop.straighten))
        val hw = tw / 2f
        val hh = th / 2f
        val quad = listOf(-hw to -hh, hw to -hh, hw to hh, -hw to hh).map { (x, y) -> warp.map(x, y) }
        var s = 0.0
        for (i in quad.indices) {
            val (ax, ay) = quad[i]
            val (bx, by) = quad[(i + 1) % quad.size]
            var nx = (by - ay).toDouble()
            var ny = -(bx - ax).toDouble()
            var d = nx * ax + ny * ay
            if (d < 0) {
                nx = -nx; ny = -ny; d = -d
            }
            for ((cx, cy) in listOf(-hw to -hh, hw to -hh, hw to hh, -hw to hh)) s = max(s, (nx * cx + ny * cy) / d)
        }
        return if (abs(s - 1) < 1e-6) 1f else s.toFloat()
    }

    fun straightenFill(degrees: Float, aspect: Float): Float = fill(aspect, 1f, CropState(straighten = degrees))

    fun canvas(width: Float, height: Float, crop: CropState): Projective {
        val turned = Math.floorMod(crop.quarterTurns, 2) == 1
        val tw = if (turned) height else width
        val th = if (turned) width else height
        val fill = fill(tw, th, crop)
        return Projective.translate(-width / 2f, -height / 2f)
            .then(Projective.scale(if (crop.flipHorizontal) -1f else 1f, 1f))
            .then(Projective.rotate(-90f * crop.quarterTurns))
            .then(keystone(tw, th, crop))
            .then(Projective.rotate(-crop.straighten))
            .then(Projective.scale(fill, fill))
            .then(Projective.translate(tw / 2f, th / 2f))
    }

    fun cropRect(turnedW: Int, turnedH: Int, crop: CropState): IntArray {
        val l = (crop.left.coerceIn(0f, 1f) * turnedW).roundToInt()
        val t = (crop.top.coerceIn(0f, 1f) * turnedH).roundToInt()
        val r = (crop.right.coerceIn(0f, 1f) * turnedW).roundToInt().coerceAtLeast(l + 1).coerceAtMost(turnedW)
        val b = (crop.bottom.coerceIn(0f, 1f) * turnedH).roundToInt().coerceAtLeast(t + 1).coerceAtMost(turnedH)
        return intArrayOf(l.coerceAtMost(r - 1), t.coerceAtMost(b - 1), r, b)
    }

    fun plan(width: Int, height: Int, crop: CropState): RenderPlan {
        val (tw, th) = turnedSize(width, height, crop.quarterTurns)
        val rect = cropRect(tw, th, crop)
        val transform = canvas(width.toFloat(), height.toFloat(), crop)
            .then(Projective.translate(-rect[0].toFloat(), -rect[1].toFloat()))
        return RenderPlan(rect[2] - rect[0], rect[3] - rect[1], transform)
    }

    fun decodeSize(width: Int, height: Int, maxPixels: Long = MAX_PIXELS): Pair<Int, Int> {
        val pixels = width.toLong() * height
        if (pixels <= maxPixels || pixels <= 0) return width to height
        val s = sqrt(maxPixels.toDouble() / pixels)
        return (width * s).toInt().coerceAtLeast(1) to (height * s).toInt().coerceAtLeast(1)
    }
}

fun CropState.rotatedCounterclockwise(): CropState = copy(
    left = top,
    top = 1f - right,
    right = bottom,
    bottom = 1f - left,
    quarterTurns = Math.floorMod(quarterTurns + 1, 4),
    vertical = horizontal,
    horizontal = -vertical,
    aspectLandscape = !aspectLandscape,
)

fun CropState.mirrored(): CropState = copy(
    left = 1f - right,
    right = 1f - left,
    quarterTurns = Math.floorMod(-quarterTurns, 4),
    straighten = -straighten,
    horizontal = -horizontal,
    flipHorizontal = !flipHorizontal,
)
