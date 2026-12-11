package io.github.shovelcheco2.lume.core.player

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.shovelcheco2.lume.core.media.edit.MotionTimeline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import kotlin.coroutines.coroutineContext

private data class StripKey(val uri: Uri, val offset: Long?, val count: Int, val heightPx: Int)

private val stripCache = object : LruCache<StripKey, List<ImageBitmap>>(16 * 1024 * 1024) {
    override fun sizeOf(key: StripKey, value: List<ImageBitmap>): Int = value.sumOf { it.width * it.height * 4 }
}

class ClipFrameReader private constructor(
    private val retriever: MediaMetadataRetriever,
    private val uri: Uri,
    private val offsetFromEnd: Long?,
    val durationUs: Long,
    val aspect: Float,
) : Closeable {
    suspend fun strip(count: Int, heightPx: Int): List<ImageBitmap> {
        if (count <= 0 || heightPx <= 0) return emptyList()
        val key = StripKey(uri, offsetFromEnd, count, heightPx)
        stripCache.get(key)?.let { return it }
        val width = (heightPx * aspect).toInt().coerceAtLeast(1)
        val frames = MotionTimeline.stripTimesUs(durationUs, count).mapNotNull { t ->
            coroutineContext.ensureActive()
            decode(t, width, heightPx, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        }
        if (frames.size == count) stripCache.put(key, frames)
        return frames
    }

    suspend fun frame(timeUs: Long, maxPx: Int): ImageBitmap? {
        val (w, h) = if (aspect >= 1f) maxPx to (maxPx / aspect).toInt() else (maxPx * aspect).toInt() to maxPx
        return decode(timeUs, w.coerceAtLeast(1), h.coerceAtLeast(1), MediaMetadataRetriever.OPTION_CLOSEST)
    }

    private suspend fun decode(timeUs: Long, w: Int, h: Int, option: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        retrieverLock.withLock {
            if (closed) return@withLock null
            runCatching { retriever.getScaledFrameAtTime(timeUs, option, w, h) }.getOrNull()?.asImageBitmap()
        }
    }

    private var closed = false

    override fun close() {
        // Waits for a decode in flight: releasing under it crashes the native retriever.
        runBlocking(NonCancellable) {
            retrieverLock.withLock {
                closed = true
                retriever.release()
            }
        }
    }

    companion object {
        suspend fun open(context: Context, uri: Uri, offsetFromEnd: Long?): ClipFrameReader? = withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                val afd = context.contentResolver.openAssetFileDescriptor(uri, "r") ?: return@withContext null
                afd.use {
                    val length = if (afd.declaredLength >= 0) afd.declaredLength else afd.parcelFileDescriptor.statSize - afd.startOffset
                    if (offsetFromEnd == null) {
                        retriever.setDataSource(afd.fileDescriptor, afd.startOffset, length)
                    } else {
                        val window = ClipWindow.of(length, offsetFromEnd)
                        retriever.setDataSource(afd.fileDescriptor, afd.startOffset + window.start, window.length)
                    }
                }
                val duration = (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) * 1000
                val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                val (dw, dh) = if (rotation % 180 == 0) w to h else h to w
                if (duration <= 0 || dw <= 0 || dh <= 0) {
                    retriever.release()
                    return@withContext null
                }
                ClipFrameReader(retriever, uri, offsetFromEnd, duration, dw.toFloat() / dh)
            } catch (e: Exception) {
                retriever.release()
                null
            }
        }
    }
}
