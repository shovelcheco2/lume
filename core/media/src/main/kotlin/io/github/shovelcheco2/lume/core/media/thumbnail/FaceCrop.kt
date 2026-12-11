package io.github.shovelcheco2.lume.core.media.thumbnail

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.request.Options
import coil3.size.pxOrElse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class FaceCrop(
    val uri: Uri,
    val mediaId: Long,
    val dateModified: Long,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    internal fun square(width: Int, height: Int): IntArray {
        val cx = (left + right) / 2f * width
        val cy = (top + bottom) / 2f * height
        val side = (max((right - left) * width, (bottom - top) * height) * MARGIN)
            .coerceAtMost(min(width, height).toFloat())
        val x = (cx - side / 2f).coerceIn(0f, width - side)
        val y = (cy - side / 2f).coerceIn(0f, height - side)
        return intArrayOf(x.roundToInt(), y.roundToInt(), side.roundToInt().coerceAtLeast(1))
    }

    private companion object {
        const val MARGIN = 1.7f
    }
}

class FaceCropFetcher(
    private val data: FaceCrop,
    private val options: Options,
    private val resolver: ContentResolver,
) : Fetcher {
    override suspend fun fetch(): FetchResult = withContext(Dispatchers.IO) {
        val want = options.size.width.pxOrElse { 256 }.coerceIn(64, 1024)
        val decoded = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, data.uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val w = info.size.width
            val h = info.size.height
            val faceSide = max((data.right - data.left) * w, (data.bottom - data.top) * h) * 1.7f
            val scale = (want / faceSide.coerceAtLeast(1f)).coerceAtMost(1f)
            if (scale < 1f) {
                decoder.setTargetSize((w * scale).roundToInt().coerceAtLeast(1), (h * scale).roundToInt().coerceAtLeast(1))
            }
        }
        val (x, y, side) = data.square(decoded.width, decoded.height).let { Triple(it[0], it[1], it[2]) }
        val cropped = Bitmap.createBitmap(decoded, x, y, min(side, decoded.width - x), min(side, decoded.height - y))
        val out = (if (cropped.width > want) Bitmap.createScaledBitmap(cropped, want, want, true) else cropped)
        if (out !== decoded) decoded.recycle()
        val hardware = out.copy(Bitmap.Config.HARDWARE, false) ?: out
        ImageFetchResult(image = hardware.asImage(), isSampled = false, dataSource = DataSource.DISK)
    }

    class Factory(private val resolver: ContentResolver) : Fetcher.Factory<FaceCrop> {
        override fun create(data: FaceCrop, options: Options, imageLoader: ImageLoader): Fetcher =
            FaceCropFetcher(data, options, resolver)
    }
}

class FaceCropKeyer : Keyer<FaceCrop> {
    override fun key(data: FaceCrop, options: Options): String {
        val size = thumbnailBucket(options.size.width.pxOrElse { 256 })
        return "face:${data.mediaId}:${data.dateModified}:${data.left},${data.top},${data.right},${data.bottom}:$size"
    }
}
