package io.github.shovelcheco2.lume.core.media.edit

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem as Media3Item
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import io.github.shovelcheco2.lume.core.media.motion.ChannelByteSource
import io.github.shovelcheco2.lume.core.media.motion.MotionPhotoParser
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.io.FileInputStream
import kotlin.coroutines.resume

data class MotionSource(val uri: Uri, val offsetFromEnd: Long?, val stillUs: Long)

internal object MotionClip {
    fun embeddedIn(file: File): MotionSource? = runCatching {
        FileInputStream(file).use { input ->
            MotionPhotoParser.parse(ChannelByteSource(input.channel))
                ?.let { MotionSource(Uri.fromFile(file), it.videoOffsetFromEnd, it.presentationTimestampUs) }
        }
    }.getOrNull()

    fun embeddedIn(context: Context, uri: Uri): MotionSource? = runCatching {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            FileInputStream(pfd.fileDescriptor).use { input ->
                MotionPhotoParser.parse(ChannelByteSource(input.channel))
                    ?.let { MotionSource(uri, it.videoOffsetFromEnd, it.presentationTimestampUs) }
            }
        }
    }.getOrNull()

    fun extract(context: Context, source: MotionSource, target: File) {
        val input = checkNotNull(context.contentResolver.openInputStream(source.uri)) { "cannot read ${source.uri}" }
        input.use { stream ->
            val offset = source.offsetFromEnd
            if (offset != null) {
                val size = context.contentResolver.openFileDescriptor(source.uri, "r")!!.use { it.statSize }
                var skip = size - offset
                require(skip >= 0) { "clip outside the file" }
                while (skip > 0) {
                    val n = stream.skip(skip)
                    if (n <= 0) error("short file")
                    skip -= n
                }
            }
            target.outputStream().use { stream.copyTo(it) }
        }
    }

    fun frame(clip: File, timeUs: Long): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(clip.path)
            val params = MediaMetadataRetriever.BitmapParams().apply { preferredConfig = Bitmap.Config.ARGB_8888 }
            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST, params)
        } catch (e: RuntimeException) {
            null
        } finally {
            retriever.release()
        }
    }

    fun durationUs(clip: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(clip.path)
            (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) * 1000
        } catch (e: RuntimeException) {
            0L
        } finally {
            retriever.release()
        }
    }

    /**
     * Cuts [input] to [startUs]..[endUs] (null = its end) and drops its audio when [removeAudio], writing an MP4 to
     * [output]. Transformer wants a looper of its own; it calls back on it.
     */
    @OptIn(UnstableApi::class)
    suspend fun transform(context: Context, input: File, startUs: Long, endUs: Long?, removeAudio: Boolean, output: File) {
        val thread = HandlerThread("lume-motion-clip").apply { start() }
        try {
            val handler = Handler(thread.looper)
            suspendCancellableCoroutine { cont ->
                var transformer: Transformer? = null
                handler.post {
                    val clipping = Media3Item.ClippingConfiguration.Builder()
                        .setStartPositionUs(startUs)
                        .apply { if (endUs != null) setEndPositionUs(endUs) }
                        .build()
                    val item = Media3Item.Builder().setUri(Uri.fromFile(input)).setClippingConfiguration(clipping).build()
                    val edited = EditedMediaItem.Builder(item).setRemoveAudio(removeAudio).build()
                    transformer = Transformer.Builder(context)
                        .setLooper(thread.looper)
                        .addListener(object : Transformer.Listener {
                            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                                if (cont.isActive) cont.resume(Unit)
                            }

                            override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                                if (cont.isActive) cont.resumeWith(Result.failure(exportException))
                            }
                        })
                        .build()
                        .also { it.start(edited, output.absolutePath) }
                }
                cont.invokeOnCancellation { handler.post { transformer?.cancel() } }
            }
        } finally {
            thread.quitSafely()
        }
    }
}
