package io.github.shovelcheco2.lume.core.media.duplicates

import android.content.ContentResolver
import android.graphics.Bitmap
import android.net.Uri
import android.util.Size

internal class DuplicateHasher(private val resolver: ContentResolver) {

    fun hash(uri: Uri): LongArray? {
        val thumb = runCatching { resolver.loadThumbnail(uri, Size(THUMB, THUMB), null) }.getOrNull() ?: return null
        val grid = Bitmap.createScaledBitmap(thumb, W, H, true)
        try {
            val pixels = IntArray(W * H).also { grid.getPixels(it, 0, W, 0, 0, W, H) }
            return dHash256(pixels)
        } finally {
            if (grid !== thumb) grid.recycle()
            thumb.recycle()
        }
    }

    companion object {
        private const val THUMB = 96
        const val W = 17
        const val H = 16

        fun dHash256(argb: IntArray): LongArray {
            val out = LongArray(4)
            var bit = 0
            for (y in 0 until H) {
                for (x in 0 until W - 1) {
                    if (luma(argb[y * W + x]) > luma(argb[y * W + x + 1])) {
                        out[bit / 64] = out[bit / 64] or (1L shl (bit % 64))
                    }
                    bit++
                }
            }
            return out
        }

        private fun luma(p: Int): Int = (p shr 16 and 0xFF) * 2126 + (p shr 8 and 0xFF) * 7152 + (p and 0xFF) * 722
    }
}
