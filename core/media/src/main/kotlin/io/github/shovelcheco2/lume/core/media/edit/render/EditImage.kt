package io.github.shovelcheco2.lume.core.media.edit.render

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Per-image data the renderer reads besides the pixels: the luminance histogram (and the Auto it implies) and two
 * blurred luminance maps used as local means, [detail] at about 1/256 of the image for Definition and [tone] at
 * about 1/32 for Brilliance. Both are fractions of the image, so the preview and a full-size render look alike.
 * Build it once per photo, off the main thread.
 */
class EditImage(
    val histogram: LuminanceHistogram,
    val auto: AutoTone,
    internal val detail: Bitmap,
    internal val tone: Bitmap,
) {
    fun withAutoOf(whole: EditImage) = EditImage(whole.histogram, whole.auto, detail, tone)

    companion object {
        private const val DETAIL_SIZE = 256
        private const val TONE_DIVISOR = 8

        fun from(source: Bitmap): EditImage {
            val readable = if (source.config == Bitmap.Config.HARDWARE) source.copy(Bitmap.Config.ARGB_8888, false) else source
            val small = downscale(readable, DETAIL_SIZE)
            val w = small.width
            val h = small.height
            val pixels = IntArray(w * h)
            small.getPixels(pixels, 0, w, 0, 0, w, h)
            if (small !== readable) small.recycle()
            if (readable !== source) readable.recycle()

            val histogram = LuminanceHistogram.ofArgb(pixels)
            val luma = FloatArray(pixels.size) { LuminanceHistogram.lumaByte(pixels[it]) / 255f }
            val detail = boxBlur(luma, w, h, 1)
            val tw = max(1, w / TONE_DIVISOR)
            val th = max(1, h / TONE_DIVISOR)
            val tone = boxBlur(areaDownscale(luma, w, h, tw, th), tw, th, 1)
            return EditImage(histogram, AutoTone.from(histogram), greyBitmap(detail, w, h), greyBitmap(tone, tw, th))
        }

        private fun downscale(source: Bitmap, longSide: Int): Bitmap {
            var b = source
            while (max(b.width, b.height) > longSide * 2) {
                val next = Bitmap.createScaledBitmap(b, max(1, b.width / 2), max(1, b.height / 2), true)
                if (b !== source) b.recycle()
                b = next
            }
            val scale = longSide.toFloat() / max(b.width, b.height)
            if (scale >= 1f) return b
            val next = Bitmap.createScaledBitmap(
                b,
                max(1, (b.width * scale).roundToInt()),
                max(1, (b.height * scale).roundToInt()),
                true,
            )
            if (b !== source) b.recycle()
            return next
        }

        private fun greyBitmap(values: FloatArray, w: Int, h: Int): Bitmap {
            val argb = IntArray(values.size) {
                val v = (values[it].coerceIn(0f, 1f) * 255f).roundToInt()
                (0xFF shl 24) or (v shl 16) or (v shl 8) or v
            }
            return Bitmap.createBitmap(argb, w, h, Bitmap.Config.ARGB_8888)
        }

        internal fun boxBlur(src: FloatArray, w: Int, h: Int, r: Int): FloatArray {
            val tmp = FloatArray(src.size)
            val out = FloatArray(src.size)
            val n = 2 * r + 1
            for (y in 0 until h) {
                for (x in 0 until w) {
                    var s = 0f
                    for (k in -r..r) s += src[y * w + (x + k).coerceIn(0, w - 1)]
                    tmp[y * w + x] = s / n
                }
            }
            for (y in 0 until h) {
                for (x in 0 until w) {
                    var s = 0f
                    for (k in -r..r) s += tmp[(y + k).coerceIn(0, h - 1) * w + x]
                    out[y * w + x] = s / n
                }
            }
            return out
        }

        internal fun areaDownscale(src: FloatArray, w: Int, h: Int, tw: Int, th: Int): FloatArray {
            val out = FloatArray(tw * th)
            for (ty in 0 until th) {
                val y0 = ty * h / th
                val y1 = max(y0 + 1, (ty + 1) * h / th)
                for (tx in 0 until tw) {
                    val x0 = tx * w / tw
                    val x1 = max(x0 + 1, (tx + 1) * w / tw)
                    var s = 0f
                    for (y in y0 until y1) for (x in x0 until x1) s += src[y * w + x]
                    out[ty * tw + tx] = s / ((y1 - y0) * (x1 - x0))
                }
            }
            return out
        }
    }
}
