package io.github.shovelcheco2.lume.core.media.thumbnail

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Process
import android.util.Size
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.request.Options
import coil3.size.Scale
import coil3.size.pxOrElse
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.vault.VaultFiles
import io.github.shovelcheco2.lume.core.media.vault.VaultThumbnails
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Image request data for a grid-sized preview. Served from MediaProvider's own thumbnail cache
 * (`ContentResolver.loadThumbnail`), which also covers video frames, instead of decoding the original; vault items
 * get previews the app makes and keeps privately ([VaultThumbnails]).
 * [width] and [height] are the displayed (rotation-applied) dimensions, 0 when unknown.
 *
 * With [sharp] the original is decoded to cover the cell instead. That is slow, so it is meant only as a later
 * upgrade of a cell whose provider thumbnail turned out too small (see [needsSharper]), never while scrolling.
 */
data class MediaThumbnail(
    val uri: Uri,
    val id: Long,
    val dateModified: Long,
    val width: Int = 0,
    val height: Int = 0,
    val isVideo: Boolean = false,
    val sharp: Boolean = false,
) {
    val sharpKey: String get() = "thumb:$id:$dateModified:hq"

    /**
     * Whether a [bw]x[bh] image drawn in a [cellW]x[cellH] cell would look soft enough, and the original be large
     * enough, for a [sharp] decode to be worth it. MediaProvider keeps one preview per item with a long side of about
     * 512 px whatever size is asked for, so tall screenshots and 16:9 photos and videos come back narrower than a
     * 3-column cell.
     */
    fun needsSharper(bw: Int, bh: Int, cellW: Int, cellH: Int, scale: Scale): Boolean =
        needsSharperDecode(width, height, bw, bh, cellW, cellH, scale)

    companion object {
        fun of(item: MediaItem) =
            MediaThumbnail(item.uri, item.id, item.dateModified, item.displayWidth, item.displayHeight, item.isVideo)
    }
}

internal fun needsSharperDecode(imageW: Int, imageH: Int, bw: Int, bh: Int, cellW: Int, cellH: Int, scale: Scale): Boolean {
    if (imageW <= 0 || imageH <= 0 || bw <= 0 || bh <= 0 || cellW <= 0 || cellH <= 0) return false
    val coverage = thumbnailCoverage(bw, bh, cellW, cellH, scale)
    val gain = min(imageW.toFloat() / bw, imageH.toFloat() / bh)
    return coverage < 0.9f && gain > 1.25f
}

internal fun thumbnailBucket(px: Int): Int = Buckets.firstOrNull { px <= it } ?: Buckets.last()

private val Buckets = intArrayOf(192, 320, 512, 768, 1024, 1536, 2048)

private const val MaxSide = 2048

/**
 * Side of the square passed to `loadThumbnail`. The provider shrinks its image to fit inside that square, so a
 * cropped (FILL) cell needs the long side scaled by the aspect ratio for the short side to still cover the cell.
 */
internal fun thumbnailRequestSide(cellW: Int, cellH: Int, scale: Scale, imageW: Int, imageH: Int): Int {
    val cell = max(cellW, cellH)
    val target = if (scale == Scale.FILL && imageW > 0 && imageH > 0) {
        ceil(cell.toDouble() * max(imageW, imageH) / min(imageW, imageH)).toInt()
    } else {
        cell
    }
    return thumbnailBucket(min(target, MaxSide))
}

internal fun thumbnailCoverage(bw: Int, bh: Int, cellW: Int, cellH: Int, scale: Scale): Float {
    val sx = bw.toFloat() / cellW
    val sy = bh.toFloat() / cellH
    return if (scale == Scale.FILL) min(sx, sy) else max(sx, sy)
}

/**
 * Original decodes run on two background-priority threads so that, however many cells ask for an upgrade, they
 * never take cores from the provider thumbnails and the render thread.
 */
private val SharpDispatcher: CoroutineDispatcher = Executors.newFixedThreadPool(2) { runnable ->
    Thread({
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
        runnable.run()
    }, "lume-sharp-thumb").apply { isDaemon = true }
}.asCoroutineDispatcher()

private fun requestSize(options: Options): Pair<Int, Int> {
    val w = options.size.width.pxOrElse { 320 }
    val h = options.size.height.pxOrElse { w }
    return w to h
}

class MediaThumbnailFetcher(
    private val data: MediaThumbnail,
    private val options: Options,
    private val resolver: ContentResolver,
    private val vault: VaultThumbnails?,
) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val (w, h) = requestSize(options)
        val vaultName = VaultFiles.nameOf(data.uri)
        if (vaultName != null && vault != null && !data.sharp) {
            val bitmap = withContext(Dispatchers.IO) { vault.load(vaultName, data.isVideo) }
            return ImageFetchResult(image = bitmap.asImage(), isSampled = false, dataSource = DataSource.DISK)
        }
        if (data.sharp && data.width > 0 && data.height > 0) {
            val bitmap = withContext(SharpDispatcher) { if (data.isVideo) decodeFrame(w, h) else decodeOriginal(w, h) }
            val full = bitmap.width >= data.width && bitmap.height >= data.height
            return ImageFetchResult(image = bitmap.asImage(), isSampled = !full, dataSource = DataSource.DISK)
        }
        return withContext(Dispatchers.IO) {
            val side = thumbnailRequestSide(w, h, options.scale, data.width, data.height)
            val bitmap = resolver.loadThumbnail(data.uri, Size(side, side), null).toHardware()
            // Never marked sampled: the provider will not return anything larger, so a smaller cached copy must not
            // send each rebind of the cell back to it. The key carries the size bucket instead.
            ImageFetchResult(image = bitmap.asImage(), isSampled = false, dataSource = DataSource.DISK)
        }
    }

    private fun coverSize(w: Int, h: Int): Pair<Int, Int> {
        val cover = thumbnailCoverage(data.width, data.height, w, h, options.scale)
        val factor = min(1f / cover, MaxSide.toFloat() / max(data.width, data.height)).coerceAtMost(1f)
        return (data.width * factor).roundToInt().coerceAtLeast(1) to (data.height * factor).roundToInt().coerceAtLeast(1)
    }

    /**
     * Same frame the provider picks for its preview (time -1: the representative frame), decoded at cell size.
     * The bound is square because the retriever already applies the track rotation, so the long side lands right
     * whichever way the video was shot.
     */
    private fun decodeFrame(w: Int, h: Int): Bitmap {
        val (tw, th) = coverSize(w, h)
        val side = max(tw, th)
        val retriever = MediaMetadataRetriever()
        try {
            resolver.openFileDescriptor(data.uri, "r").use { fd ->
                retriever.setDataSource(requireNotNull(fd).fileDescriptor)
                val frame = retriever.getScaledFrameAtTime(-1, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, side, side)
                    ?: error("no frame")
                return frame.toHardware()
            }
        } finally {
            retriever.release()
        }
    }

    private fun decodeOriginal(w: Int, h: Int): Bitmap {
        val (tw, th) = coverSize(w, h)
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, data.uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_HARDWARE
            // Some platform versions report the header size before EXIF rotation; keep the target in that frame.
            val rotated = info.size.width != data.width && info.size.width == data.height
            if (rotated) decoder.setTargetSize(th, tw) else decoder.setTargetSize(tw, th)
        }
    }

    class Factory(
        private val resolver: ContentResolver,
        private val vault: VaultThumbnails? = null,
    ) : Fetcher.Factory<MediaThumbnail> {
        override fun create(data: MediaThumbnail, options: Options, imageLoader: ImageLoader): Fetcher =
            MediaThumbnailFetcher(data, options, resolver, vault)
    }
}

/**
 * Uploads the pixels to the GPU here, on a loader thread, instead of on the render thread the first time the cell
 * is drawn, which is mid-fling.
 */
private fun Bitmap.toHardware(): Bitmap =
    if (config == Bitmap.Config.HARDWARE) this else copy(Bitmap.Config.HARDWARE, false) ?: this

class MediaThumbnailKeyer : Keyer<MediaThumbnail> {
    override fun key(data: MediaThumbnail, options: Options): String {
        if (data.sharp) return data.sharpKey
        val (w, h) = requestSize(options)
        val side = thumbnailRequestSide(w, h, options.scale, data.width, data.height)
        return "thumb:${data.id}:${data.dateModified}:$side"
    }
}
