package io.github.shovelcheco2.lume.core.player

import android.content.Context
import androidx.annotation.MainThread
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.media.edit.MotionPlayback
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import javax.inject.Inject
import javax.inject.Singleton
import androidx.media3.common.MediaItem as Media3Item

/**
 * Small set of players shared by the viewer pager. A pager keeps the current page and its
 * neighbours composed, so [CAPACITY] players cover normal swiping; extra players created under
 * pressure are released instead of being kept idle.
 */
@Singleton
class LumePlayerPool @Inject constructor(@ApplicationContext private val context: Context) {
    private val inUse = LinkedHashMap<Any, ExoPlayer>()
    private val idle = ArrayDeque<ExoPlayer>()

    @MainThread
    fun acquire(key: Any): ExoPlayer =
        inUse.getOrPut(key) { idle.removeFirstOrNull() ?: buildPlayer(context) }

    @MainThread
    fun release(key: Any) {
        val player = inUse.remove(key) ?: return
        if (idle.size + inUse.size >= CAPACITY) {
            player.release()
        } else {
            player.resetForReuse()
            idle.addLast(player)
        }
    }

    @MainThread
    fun stopAll() {
        inUse.values.forEach { it.stop() }
    }

    @MainThread
    fun pauseAllBut(keep: Any) {
        inUse.forEach { (key, player) -> if (key != keep) player.pause() }
    }

    @MainThread
    fun releaseAll() {
        inUse.values.forEach { it.release() }
        idle.forEach { it.release() }
        inUse.clear()
        idle.clear()
    }

    internal val size: Int get() = inUse.size + idle.size

    companion object {
        const val CAPACITY = 3
    }
}

@OptIn(UnstableApi::class)
internal fun buildPlayer(context: Context): ExoPlayer {
    val renderers = DefaultRenderersFactory(context)
        .setEnableDecoderFallback(true)
    return ExoPlayer.Builder(context, renderers)
        .setAudioAttributes(movieAudio, true)
        .setHandleAudioBecomingNoisy(true)
        .setVideoScalingMode(C.VIDEO_SCALING_MODE_SCALE_TO_FIT)
        .setSeekBackIncrementMs(10_000)
        .setSeekForwardIncrementMs(10_000)
        .setMediaSourceFactory(DefaultMediaSourceFactory(TrailerAwareDataSource.Factory(DefaultDataSource.Factory(context))))
        .build()
        .apply { resetForReuse() }
}

private val movieAudio = AudioAttributes.Builder()
    .setUsage(C.USAGE_MEDIA)
    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
    .build()

private fun ExoPlayer.resetForReuse() {
    stop()
    clearMediaItems()
    playWhenReady = false
    repeatMode = Player.REPEAT_MODE_OFF
    volume = 1f
    setPlaybackSpeed(1f)
    setAudioAttributes(movieAudio, true)
}

/**
 * Prepares [item] for playback without starting it. Only players from [LumePlayerPool] can play
 * Motion Photo trailers, since they carry the data source that understands [TrailerUri].
 * Loop is off: a video ends on its last frame, which the slideshow relies on to advance only
 * after the whole clip played.
 */
@OptIn(UnstableApi::class)
fun ExoPlayer.setLumeMedia(item: MediaItem, clip: ClipKind = ClipKind.Full, playback: MotionPlayback = MotionPlayback.Original) {
    val source = item.clipSource(clip)
    if (source == null) {
        clearMediaItems()
        return
    }
    val uri = when (source) {
        is ClipSource.WholeFile -> source.uri
        is ClipSource.Trailer -> TrailerUri.encode(source.uri, source.offsetFromEnd)
    }
    val media = Media3Item.Builder()
        .setUri(uri)
        .setMediaId("${item.volume}:${item.id}:${source.kind}")
        .apply {
            // A Live Photo trimmed in the editor whose clip could not be rewritten (iPhone MOV, vault) plays the cut here.
            if (source.kind != ClipKind.Full && (playback.startUs > 0 || playback.endUs != null)) {
                setClippingConfiguration(
                    Media3Item.ClippingConfiguration.Builder()
                        .setStartPositionUs(playback.startUs)
                        .apply { playback.endUs?.let { setEndPositionUs(it) } }
                        .build(),
                )
            }
        }
        .build()
    setMediaItem(media)
    prepare()
}

/**
 * Whether this player takes audio focus. The slideshow turns it off so its own music player
 * can duck under video audio instead of being paused by the focus request.
 */
fun ExoPlayer.setLumeAudioFocus(enabled: Boolean) = setAudioAttributes(movieAudio, enabled)

fun ExoPlayer.toggleMute() {
    volume = if (volume == 0f) 1f else 0f
}
