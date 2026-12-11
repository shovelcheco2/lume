package io.github.shovelcheco2.lume.core.player

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

private data class FramesKey(val id: Long, val volume: String, val modified: Long, val clip: ClipKind, val count: Int, val heightPx: Int)

private val framesCache = object : LruCache<FramesKey, List<ImageBitmap>>(32 * 1024 * 1024) {
    override fun sizeOf(key: FramesKey, value: List<ImageBitmap>): Int = value.sumOf { it.width * it.height * 4 }
}

// MediaMetadataRetriever decodes with hardware codecs; running several at once starves playback.
internal val retrieverLock = Mutex()

suspend fun loadVideoFrames(
    context: Context,
    item: MediaItem,
    count: Int,
    heightPx: Int,
    clip: ClipKind = item.defaultClipKind() ?: ClipKind.Full,
): List<ImageBitmap> {
    if (count <= 0 || heightPx <= 0) return emptyList()
    val source = item.clipSource(clip) ?: return emptyList()
    val key = FramesKey(item.id, item.volume, item.dateModified, source.kind, count, heightPx)
    framesCache.get(key)?.let { return it }
    val frames = withContext(Dispatchers.IO) {
        retrieverLock.withLock { decodeFrames(context, source, count, heightPx) }
    }
    if (frames.isNotEmpty()) framesCache.put(key, frames)
    return frames
}

private suspend fun decodeFrames(context: Context, source: ClipSource, count: Int, heightPx: Int): List<ImageBitmap> {
    val afd = context.contentResolver.openAssetFileDescriptor(source.uri, "r") ?: return emptyList()
    return afd.use {
        val retriever = MediaMetadataRetriever()
        try {
            when (source) {
                is ClipSource.WholeFile -> retriever.setDataSource(afd.fileDescriptor, afd.startOffset, afd.knownLength())
                is ClipSource.Trailer -> {
                    val fileLength = afd.knownLength()
                    val window = ClipWindow.of(fileLength, source.offsetFromEnd)
                    retriever.setDataSource(afd.fileDescriptor, afd.startOffset + window.start, window.length)
                }
            }
            val durationUs = (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) * 1000
            val (w, h) = frameSize(retriever, heightPx)
            frameTimesUs(durationUs, count).mapNotNull { t ->
                coroutineContext.ensureActive()
                retriever.getScaledFrameAtTime(t, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, w, h)
                    ?.let { scaleToHeight(it, heightPx).asImageBitmap() }
            }
        } catch (e: RuntimeException) {
            emptyList()
        } finally {
            retriever.release()
        }
    }
}

/** Centre of each of [count] equal slices, so the first and last frames are not black fades. */
internal fun frameTimesUs(durationUs: Long, count: Int): List<Long> {
    if (count <= 0) return emptyList()
    if (durationUs <= 0) return List(count) { 0L }
    return List(count) { i -> durationUs * (2 * i + 1) / (2L * count) }
}

private fun frameSize(retriever: MediaMetadataRetriever, heightPx: Int): Pair<Int, Int> {
    val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
    val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
    val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
    val (dw, dh) = if (rotation % 180 == 0) w to h else h to w
    if (dw <= 0 || dh <= 0) return heightPx to heightPx
    // getScaledFrameAtTime bounds the frame inside dstWidth x dstHeight in display orientation.
    return (heightPx.toLong() * dw / dh).toInt().coerceAtLeast(1) to heightPx
}

private fun scaleToHeight(bitmap: Bitmap, heightPx: Int): Bitmap {
    if (bitmap.height == heightPx) return bitmap
    val width = (bitmap.width.toLong() * heightPx / bitmap.height).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, width, heightPx, true).also { if (it !== bitmap) bitmap.recycle() }
}

// MediaProvider hands out descriptors with UNKNOWN_LENGTH (-1), which MediaMetadataRetriever rejects.
private fun android.content.res.AssetFileDescriptor.knownLength(): Long =
    if (declaredLength >= 0) declaredLength else parcelFileDescriptor.statSize - startOffset
