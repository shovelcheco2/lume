package io.github.shovelcheco2.lume.feature.viewer

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.net.Uri
import android.view.WindowManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Sets a photo as wallpaper directly. Handing it to another app is unreliable: the stock cropper is a stub on
 * HyperOS and its theme store wraps the photo in ads.
 */
internal object WallpaperSetter {
    enum class Target(val flags: Int) {
        HOME(WallpaperManager.FLAG_SYSTEM),
        LOCK(WallpaperManager.FLAG_LOCK),
        BOTH(WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK),
    }

    suspend fun set(context: Context, uri: Uri, target: Target): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val screen = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
            val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val scale = coverScale(info.size.width, info.size.height, screen.width(), screen.height())
                if (scale < 1f) {
                    decoder.setTargetSize(
                        (info.size.width * scale).roundToInt().coerceAtLeast(1),
                        (info.size.height * scale).roundToInt().coerceAtLeast(1),
                    )
                }
            }
            val crop = centerCrop(bitmap.width, bitmap.height, screen.width(), screen.height())
            WallpaperManager.getInstance(context).setBitmap(bitmap, crop, true, target.flags)
            bitmap.recycle()
            true
        }.getOrDefault(false)
    }

    internal fun coverScale(w: Int, h: Int, screenW: Int, screenH: Int): Float =
        max(screenW.toFloat() / w, screenH.toFloat() / h)

    internal fun centerCrop(w: Int, h: Int, screenW: Int, screenH: Int): Rect {
        val aspect = screenW.toFloat() / screenH
        return if (w.toFloat() / h > aspect) {
            val cw = (h * aspect).roundToInt().coerceAtMost(w)
            val left = (w - cw) / 2
            Rect(left, 0, left + cw, h)
        } else {
            val ch = (w / aspect).roundToInt().coerceAtMost(h)
            val top = (h - ch) / 2
            Rect(0, top, w, top + ch)
        }
    }
}
