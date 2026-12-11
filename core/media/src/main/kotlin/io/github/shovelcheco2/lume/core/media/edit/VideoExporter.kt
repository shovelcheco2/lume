package io.github.shovelcheco2.lume.core.media.edit

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import androidx.annotation.OptIn
import androidx.media3.common.Metadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.container.Mp4LocationData
import androidx.media3.container.Mp4TimestampData
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.InAppMp4Muxer
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import io.github.shovelcheco2.lume.core.media.edit.render.AutoTone
import io.github.shovelcheco2.lume.core.media.edit.render.EditGlEffect
import io.github.shovelcheco2.lume.core.media.edit.render.EditImage
import io.github.shovelcheco2.lume.core.media.edit.render.EditUniforms
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import androidx.media3.common.MediaItem as Media3Item

object VideoExporter {
    private const val AUTO_PX = 512

    suspend fun autoOf(context: Context, uri: Uri): AutoTone = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val info = Info.of(retriever) ?: return@withContext AutoTone.Default
            val (w, h) = if (info.width >= info.height) {
                AUTO_PX to (AUTO_PX * info.height / info.width)
            } else {
                (AUTO_PX * info.width / info.height) to AUTO_PX
            }
            val params = MediaMetadataRetriever.BitmapParams().apply { preferredConfig = Bitmap.Config.ARGB_8888 }
            val frame = retriever.getScaledFrameAtTime(
                VideoTimeline.autoFrameUs(info.durationUs),
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                w.coerceAtLeast(1),
                h.coerceAtLeast(1),
                params,
            ) ?: return@withContext AutoTone.Default
            EditImage.from(frame).auto.also { frame.recycle() }
        } catch (e: RuntimeException) {
            AutoTone.Default
        } finally {
            retriever.release()
        }
    }

    fun uprightSize(file: File): Pair<Int, Int>? = read(file) { Info.of(it)?.let { i -> i.width to i.height } }

    @OptIn(UnstableApi::class)
    internal suspend fun export(
        context: Context,
        source: File,
        recipe: EditRecipe,
        dateTaken: Long,
        target: File,
        onProgress: (Float) -> Unit,
    ) {
        val location = read(source) { it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION) }
            ?.let(VideoMetadata::parseLocation)
        val colored = !EditUniforms.from(recipe, AutoTone.Default, 1f, 1f).isIdentity
        val auto = if (colored) autoOf(context, Uri.fromFile(source)) else AutoTone.Default
        val m = recipe.motion
        val clipping = Media3Item.ClippingConfiguration.Builder()
            .setStartPositionUs(m.trimStartUs ?: 0L)
            .apply { m.trimEndUs?.let { setEndPositionUs(it) } }
            .build()
        val item = Media3Item.Builder().setUri(Uri.fromFile(source)).setClippingConfiguration(clipping).build()
        val effects = if (colored || !recipe.crop.isIdentity) listOf(EditGlEffect(recipe, auto)) else emptyList()
        val edited = EditedMediaItem.Builder(item)
            .setRemoveAudio(m.muted)
            .setEffects(Effects(emptyList(), effects))
            .build()
        val composition = Composition.Builder(EditedMediaItemSequence.Builder(edited).build())
            .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
            .build()
        val muxer = InAppMp4Muxer.Factory { entries -> VideoMetadata.complete(entries, location, dateTaken) }

        val thread = HandlerThread("lume-video-export").apply { start() }
        try {
            val handler = Handler(thread.looper)
            suspendCancellableCoroutine { cont ->
                var transformer: Transformer? = null
                val holder = ProgressHolder()
                val poll = object : Runnable {
                    override fun run() {
                        val t = transformer ?: return
                        if (t.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) onProgress(holder.progress / 100f)
                        handler.postDelayed(this, 100)
                    }
                }
                handler.post {
                    transformer = Transformer.Builder(context)
                        .setLooper(thread.looper)
                        .setMuxerFactory(muxer)
                        .addListener(object : Transformer.Listener {
                            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                                handler.removeCallbacks(poll)
                                onProgress(1f)
                                if (cont.isActive) cont.resume(Unit)
                            }

                            override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                                handler.removeCallbacks(poll)
                                if (cont.isActive) cont.resumeWith(Result.failure(exportException))
                            }
                        })
                        .build()
                        .also { it.start(composition, target.absolutePath) }
                    handler.post(poll)
                }
                cont.invokeOnCancellation { handler.post { transformer?.cancel() } }
            }
        } finally {
            thread.quitSafely()
        }
    }

    private inline fun <T> read(file: File, block: (MediaMetadataRetriever) -> T?): T? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.path)
            block(retriever)
        } catch (e: RuntimeException) {
            null
        } finally {
            retriever.release()
        }
    }

    private class Info(val width: Int, val height: Int, val durationUs: Long) {
        companion object {
            fun of(r: MediaMetadataRetriever): Info? {
                val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return null
                val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return null
                val rotation = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                val duration = (r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) * 1000
                if (w <= 0 || h <= 0) return null
                return if (rotation % 180 == 0) Info(w, h, duration) else Info(h, w, duration)
            }
        }
    }
}

@OptIn(UnstableApi::class)
internal object VideoMetadata {
    private val iso6709 = Regex("""^([+-]\d+(?:\.\d+)?)([+-]\d+(?:\.\d+)?)""")

    fun parseLocation(value: String): Pair<Float, Float>? {
        val m = iso6709.find(value.trim()) ?: return null
        val lat = m.groupValues[1].toFloatOrNull() ?: return null
        val lon = m.groupValues[2].toFloatOrNull() ?: return null
        if (lat !in -90f..90f || lon !in -180f..180f) return null
        return lat to lon
    }

    fun complete(entries: MutableSet<Metadata.Entry>, location: Pair<Float, Float>?, dateTakenMs: Long) {
        if (location != null && entries.none { it is Mp4LocationData }) {
            entries += Mp4LocationData(location.first, location.second)
        }
        entries.removeAll { it is Mp4TimestampData && it.creationTimestampSeconds == 0L }
        if (dateTakenMs > 0 && entries.none { it is Mp4TimestampData }) {
            val t = Mp4TimestampData.unixTimeToMp4TimeSeconds(dateTakenMs)
            entries += Mp4TimestampData(t, t)
        }
    }
}
