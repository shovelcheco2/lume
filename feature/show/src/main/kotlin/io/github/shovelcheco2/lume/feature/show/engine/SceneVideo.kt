package io.github.shovelcheco2.lume.feature.show.engine

import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.player.LumePlayerPool
import io.github.shovelcheco2.lume.core.player.setLumeAudioFocus
import io.github.shovelcheco2.lume.core.player.setLumeMedia

/** Video playback for one scene. Main thread only. */
interface SceneVideo {
    val player: ExoPlayer?
    val positionMs: Long

    val durationMs: Long
    val ended: Boolean
    val failed: Boolean

    val hasAudio: Boolean

    fun load(item: MediaItem, startMs: Long, muted: Boolean)
    fun setMuted(muted: Boolean)
    fun play()
    fun pause()
    fun release()
}

fun interface SceneVideoFactory {
    fun create(key: Any): SceneVideo
}

/**
 * Players come from [LumePlayerPool] (they can read Motion Photo trailers) under keys of their own, so the viewer's
 * player and its loop setting are never shared with the show.
 */
class PooledSceneVideoFactory(private val pool: LumePlayerPool) : SceneVideoFactory {
    override fun create(key: Any): SceneVideo = PooledSceneVideo(pool, ShowPlayerKey(key))
}

private data class ShowPlayerKey(val key: Any)

private class PooledSceneVideo(private val pool: LumePlayerPool, private val key: ShowPlayerKey) : SceneVideo {
    private val exo: ExoPlayer = pool.acquire(key)
    override var failed = false
        private set
    override var hasAudio = false
        private set
    private val listener = object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
            failed = true
        }

        override fun onTracksChanged(tracks: Tracks) {
            hasAudio = tracks.containsType(C.TRACK_TYPE_AUDIO)
        }
    }

    init {
        exo.repeatMode = Player.REPEAT_MODE_OFF
        exo.setLumeAudioFocus(false)
        exo.addListener(listener)
    }

    override val player: ExoPlayer get() = exo
    override val positionMs: Long get() = exo.currentPosition
    override val durationMs: Long get() = exo.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L
    override val ended: Boolean get() = exo.playbackState == Player.STATE_ENDED

    override fun load(item: MediaItem, startMs: Long, muted: Boolean) {
        failed = false
        exo.repeatMode = Player.REPEAT_MODE_OFF
        exo.volume = if (muted) 0f else 1f
        exo.playWhenReady = false
        exo.setLumeMedia(item)
        if (startMs > 0) exo.seekTo(startMs)
    }

    override fun setMuted(muted: Boolean) {
        exo.volume = if (muted) 0f else 1f
    }

    override fun play() {
        exo.repeatMode = Player.REPEAT_MODE_OFF
        exo.play()
    }

    override fun pause() = exo.pause()

    override fun release() {
        exo.removeListener(listener)
        pool.release(key)
    }
}
