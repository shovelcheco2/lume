package io.github.shovelcheco2.lume.feature.memories.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.SingleColorLut
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.media.memories.MemoriesRepository
import io.github.shovelcheco2.lume.core.media.memories.MemoryDuration
import io.github.shovelcheco2.lume.core.media.memories.MemoryLook
import io.github.shovelcheco2.lume.feature.show.audio.rawRes
import io.github.shovelcheco2.lume.feature.show.engine.MoviePlan
import io.github.shovelcheco2.lume.feature.show.engine.MoviePlanner
import io.github.shovelcheco2.lume.feature.show.engine.MovieSpec
import io.github.shovelcheco2.lume.feature.show.engine.MusicSource
import io.github.shovelcheco2.lume.feature.show.engine.ShowTiming
import io.github.shovelcheco2.lume.feature.show.engine.toMovieSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

sealed interface ExportProgress {
    data class Running(val fraction: Float) : ExportProgress
    data class Done(val uri: Uri) : ExportProgress
    data class Failed(val message: String?) : ExportProgress
}

data class ExportOptions(
    val duration: MemoryDuration? = null,
    val fullVideos: Boolean? = null,
    val height: Int = 1080,
)

/**
 * Renders a memory movie to an H.264/AAC MP4 with its music and look. Cancelling the collecting coroutine cancels the
 * export and removes the partial file.
 */
@Singleton
class MemoryExporter @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val memories: MemoriesRepository,
) {
    fun export(memoryId: Long, options: ExportOptions = ExportOptions()): Flow<ExportProgress> = flow {
        val memory = memories.get(memoryId)
        if (memory == null) {
            emit(ExportProgress.Failed("memory $memoryId not found"))
            return@flow
        }
        val spec = memory.toMovieSpec(memories.getItems(memoryId), options.duration, options.fullVideos)
        emitAll(export(spec, options.height))
    }

    fun export(spec: MovieSpec, height: Int = 1080): Flow<ExportProgress> {
        val plan = MoviePlanner.plan(spec)
        return render(plan, spec, height)
    }

    @OptIn(UnstableApi::class)
    private fun render(plan: MoviePlan, spec: MovieSpec, height: Int): Flow<ExportProgress> = callbackFlow {
        if (plan.items.isEmpty()) {
            send(ExportProgress.Failed("nothing to export"))
            close()
            return@callbackFlow
        }
        val h = height - height % 2
        val w = (h * 16 / 9).let { it - it % 2 }
        val out = File(context.cacheDir, "memory-export-${System.nanoTime()}.mp4")
        val composition = withContext(Dispatchers.Default) { composition(plan, spec, w, h) }
        var finished = false
        val transformer = Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    finished = true
                    launch {
                        val uri = withContext(Dispatchers.IO) { runCatching { publish(out, spec.title) } }
                        out.delete()
                        uri.fold(
                            onSuccess = { send(ExportProgress.Done(it)) },
                            onFailure = { send(ExportProgress.Failed(it.message)) },
                        )
                        close()
                    }
                }

                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    finished = true
                    out.delete()
                    trySend(ExportProgress.Failed(exportException.message))
                    close()
                }
            })
            .build()
        transformer.start(composition, out.absolutePath)
        send(ExportProgress.Running(0f))
        val progressJob = launch {
            val holder = ProgressHolder()
            while (!finished) {
                if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                    send(ExportProgress.Running(holder.progress / 100f))
                }
                delay(250)
            }
        }
        awaitClose {
            progressJob.cancel()
            if (!finished) {
                transformer.cancel()
                out.delete()
            }
        }
    }.flowOn(Dispatchers.Main)

    @OptIn(UnstableApi::class)
    private fun composition(plan: MoviePlan, spec: MovieSpec, w: Int, h: Int): Composition {
        val settings = plan.settings
        val lut = lookLut(spec.look)
        val transitionMs = ShowTiming.transitionMs(settings)
        val video = plan.items.mapIndexed { index, item ->
            val effects = buildList {
                add(Presentation.createForWidthAndHeight(w, h, layoutFor(item.displayWidth, item.displayHeight)))
                lut?.let(::add)
                if (index == 0 && settings.movie != null && !item.isVideo) {
                    add(OverlayEffect(listOf(titleOverlay(settings.movie!!.title, settings.movie!!.subtitle, w, h))))
                }
            }
            if (item.isVideo) {
                val window = ShowTiming.videoWindow(settings, item.durationMs)
                val clipping = MediaItem.ClippingConfiguration.Builder().setStartPositionMs(window.startMs)
                window.endMs?.let { clipping.setEndPositionMs(it) }
                EditedMediaItem.Builder(
                    MediaItem.Builder().setUri(item.uri).setClippingConfiguration(clipping.build()).build(),
                ).setEffects(Effects(emptyList(), effects)).build()
            } else {
                val hold = (if (index == 0 && settings.movie != null) settings.movie!!.titleCardMs else
                    (settings.photoSeconds * 1000).roundToInt().toLong()) + transitionMs
                EditedMediaItem.Builder(MediaItem.Builder().setUri(item.uri).setImageDurationMs(hold).build())
                    .setFrameRate(FRAME_RATE)
                    .setEffects(Effects(emptyList(), effects))
                    .build()
            }
        }
        val sequences = mutableListOf(
            EditedMediaItemSequence.Builder(video).experimentalSetForceAudioTrack(true).build(),
        )
        musicUri(settings.musicSource)?.let { uri ->
            val gain = ChannelMixingAudioProcessor().apply {
                putChannelMixingMatrix(ChannelMixingMatrix(1, 1, floatArrayOf(MUSIC_GAIN)))
                putChannelMixingMatrix(ChannelMixingMatrix(2, 2, floatArrayOf(MUSIC_GAIN, 0f, 0f, MUSIC_GAIN)))
            }
            val music = EditedMediaItem.Builder(MediaItem.fromUri(uri))
                .setRemoveVideo(true)
                .setEffects(Effects(listOf(gain), emptyList()))
                .build()
            sequences += EditedMediaItemSequence.Builder(listOf(music)).setIsLooping(true).build()
        }
        return Composition.Builder(sequences).build()
    }

    private fun musicUri(source: MusicSource): Uri? = when (source) {
        MusicSource.None -> null
        is MusicSource.BuiltIn -> Uri.parse("android.resource://${context.packageName}/${source.track.rawRes}")
        is MusicSource.Device -> source.uri
    }

    @OptIn(UnstableApi::class)
    private fun layoutFor(width: Int, height: Int): Int {
        if (width <= 0 || height <= 0) return Presentation.LAYOUT_SCALE_TO_FIT
        val aspect = width.toFloat() / height
        // Landscape fills the frame; portrait would lose most of itself to a crop, so it is letterboxed.
        return if (aspect >= 1.2f) Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP else Presentation.LAYOUT_SCALE_TO_FIT
    }

    @OptIn(UnstableApi::class)
    private fun lookLut(look: MemoryLook): SingleColorLut? {
        if (look.isIdentity) return null
        val m = look.matrix
        val n = LUT_SIZE
        val cube = Array(n) { Array(n) { IntArray(n) } }
        for (r in 0 until n) for (g in 0 until n) for (b in 0 until n) {
            val ri = r * 255f / (n - 1)
            val gi = g * 255f / (n - 1)
            val bi = b * 255f / (n - 1)
            val ro = (m[0] * ri + m[1] * gi + m[2] * bi + m[4]).roundToInt().coerceIn(0, 255)
            val go = (m[5] * ri + m[6] * gi + m[7] * bi + m[9]).roundToInt().coerceIn(0, 255)
            val bo = (m[10] * ri + m[11] * gi + m[12] * bi + m[14]).roundToInt().coerceIn(0, 255)
            cube[r][g][b] = (0xFF shl 24) or (ro shl 16) or (go shl 8) or bo
        }
        return SingleColorLut.createFromCube(cube)
    }

    @OptIn(UnstableApi::class)
    private fun titleOverlay(title: String, subtitle: String?, w: Int, h: Int): BitmapOverlay {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val shade = Paint().apply {
            shader = LinearGradient(0f, h * 0.45f, 0f, h.toFloat(), 0x00000000, 0x8C000000.toInt(), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, h * 0.45f, w.toFloat(), h.toFloat(), shade)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = h * 0.075f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(h * 0.01f, 0f, 0f, 0x59000000)
        }
        val titleY = h * 0.86f
        canvas.drawText(title, w / 2f, titleY, titlePaint)
        if (subtitle != null) {
            val subPaint = Paint(titlePaint).apply {
                textSize = h * 0.03f
                typeface = Typeface.DEFAULT
                letterSpacing = 0.06f
                color = 0xE6FFFFFF.toInt()
            }
            canvas.drawText(subtitle.uppercase(), w / 2f, titleY - titlePaint.textSize * 1.1f, subPaint)
        }
        return BitmapOverlay.createStaticBitmapOverlay(bitmap, StaticOverlaySettings.Builder().build())
    }

    /** Copies the finished file into `Movies/Lume` through MediaStore; no storage permission needed for own files. */
    private fun publish(file: File, title: String): Uri {
        val resolver = context.contentResolver
        val name = "${title.replace(Regex("[\\\\/:*?\"<>|]"), " ").trim().ifEmpty { "Lume" }} ${System.currentTimeMillis()}.mp4"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, MimeTypes.VIDEO_MP4)
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Lume")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values) ?: error("MediaStore insert failed")
        try {
            resolver.openOutputStream(uri)!!.use { output -> file.inputStream().use { it.copyTo(output) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
        return uri
    }

    private companion object {
        const val FRAME_RATE = 30
        const val LUT_SIZE = 33
        const val MUSIC_GAIN = 0.6f
    }
}
