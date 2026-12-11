package io.github.shovelcheco2.lume.core.media.memories.generator

import android.content.ContentResolver
import android.graphics.Bitmap
import android.util.Size
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import kotlin.math.sqrt

class MediaFeatureExtractor(private val resolver: ContentResolver) {

    fun extract(item: MediaItem): MediaFeature? {
        if (item.isVideo || item.isInVault) return null
        val thumb = runCatching { resolver.loadThumbnail(item.uri, Size(THUMB, THUMB), null) }.getOrNull() ?: return null
        try {
            val small = Bitmap.createScaledBitmap(thumb, 32, 32, true)
            val hashSource = Bitmap.createScaledBitmap(thumb, 9, 8, true)
            try {
                val pixels = IntArray(32 * 32).also { small.getPixels(it, 0, 32, 0, 0, 32, 32) }
                val hashPixels = IntArray(9 * 8).also { hashSource.getPixels(it, 0, 9, 0, 0, 9, 8) }
                return MediaFeature(dHash(hashPixels), colorSpread(pixels))
            } finally {
                if (small !== thumb) small.recycle()
                if (hashSource !== thumb) hashSource.recycle()
            }
        } finally {
            thumb.recycle()
        }
    }

    companion object {
        private const val THUMB = 96

        fun dHash(argb9x8: IntArray): Long {
            var hash = 0L
            var bit = 0
            for (y in 0 until 8) {
                for (x in 0 until 8) {
                    if (luma(argb9x8[y * 9 + x]) > luma(argb9x8[y * 9 + x + 1])) hash = hash or (1L shl bit)
                    bit++
                }
            }
            return hash
        }

        /**
         * How much an image varies, 0..1. A bright, nearly colorless image (a page, a receipt, a whiteboard) or a
         * nearly uniform one (pocket shot, lens cap) scores low; a photo of the world scores well above
         * [MemoryCurator.MIN_COLOR_SPREAD].
         */
        fun colorSpread(argb: IntArray): Float {
            if (argb.isEmpty()) return 0f
            var sum = 0.0
            var sumSq = 0.0
            var chroma = 0.0
            for (p in argb) {
                val r = (p shr 16 and 0xFF) / 255.0
                val g = (p shr 8 and 0xFF) / 255.0
                val b = (p and 0xFF) / 255.0
                val l = 0.2126 * r + 0.7152 * g + 0.0722 * b
                sum += l
                sumSq += l * l
                chroma += maxOf(r, g, b) - minOf(r, g, b)
            }
            val n = argb.size
            val mean = sum / n
            val std = sqrt((sumSq / n - mean * mean).coerceAtLeast(0.0))
            val meanChroma = chroma / n
            val documentLike = mean > 0.55 && meanChroma < 0.06
            val blank = std < 0.035
            val score = if (documentLike || blank) minOf(meanChroma, std) else maxOf(meanChroma, std * 2)
            return score.toFloat().coerceIn(0f, 1f)
        }

        private fun luma(p: Int): Int = (p shr 16 and 0xFF) * 2126 + (p shr 8 and 0xFF) * 7152 + (p and 0xFF) * 722
    }
}
