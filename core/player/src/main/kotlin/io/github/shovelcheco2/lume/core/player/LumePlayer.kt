package io.github.shovelcheco2.lume.core.player

import android.app.PictureInPictureParams
import android.util.Rational
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import androidx.media3.ui.compose.modifiers.resizeWithContentScale
import androidx.media3.ui.compose.state.rememberPresentationState
import androidx.media3.ui.compose.PlayerSurface as Media3Surface

@Immutable
data class PlaybackState(
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedMs: Long = 0L,
    val isMuted: Boolean = false,
    val speed: Float = 1f,
    val ended: Boolean = false,
    /** False until the current item drew its first frame; keep the still image up until then. */
    val firstFrameRendered: Boolean = false,
    val isBuffering: Boolean = false,
)

/**
 * Video surface sized by [contentScale]. Until the first frame of the current item is drawn the
 * surface stays transparent and [placeholder] is shown over it, so a reused pager player never
 * flashes black or the previous item's last frame.
 */
@Composable
fun PlayerSurface(
    player: ExoPlayer,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    placeholder: (@Composable () -> Unit)? = null,
    aspectRatio: Float = 0f,
) {
    val presentation = rememberPresentationState(player, keepContentOnReset = false)
    val videoSize = presentation.videoSizeDp
    // Without a size the surface fills the box, and the first frame can land a frame before the size does: it would
    // show stretched over the whole screen. Lay it out at the known shape and keep it hidden until the size arrives.
    val layoutSize = videoSize ?: aspectRatio.takeIf { it > 0f }?.let { Size(it * 1000f, 1000f) }
    val sized = videoSize != null
    Box(modifier, contentAlignment = Alignment.Center) {
        Media3Surface(
            player = player,
            modifier = Modifier
                .resizeWithContentScale(contentScale, layoutSize)
                .graphicsLayer { alpha = if (sized) 1f else 0f },
            // Glass, sheets and menus redraw the screen from a recorded layer. A SurfaceView only punches a hole in
            // that recording, which the overlays then smear (black strips) or scale (a ghost of the video flying into
            // the menu); a TextureView's frames are real pixels in the layer.
            surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
        )
        if ((presentation.coverSurface || !sized) && placeholder != null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { placeholder() }
        }
    }
}

/**
 * Playback snapshot. Only the composable that calls this recomposes on each tick; to keep the
 * caller itself still, read [playbackStateOf] lazily (e.g. inside a lambda or draw phase).
 */
@Composable
fun rememberPlaybackState(player: ExoPlayer): PlaybackState = playbackStateOf(player).value

@Composable
fun playbackStateOf(player: ExoPlayer): State<PlaybackState> {
    val state = remember(player) { mutableStateOf(player.snapshot(firstFrame = false)) }
    var firstFrame by remember(player) { mutableStateOf(false) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION) ||
                    events.contains(Player.EVENT_TIMELINE_CHANGED) && player.mediaItemCount == 0
                ) {
                    firstFrame = false
                }
                state.value = (player as ExoPlayer).snapshot(firstFrame)
            }

            override fun onRenderedFirstFrame() {
                firstFrame = true
                state.value = player.snapshot(true)
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    val playing = state.value.isPlaying
    LaunchedEffect(player, playing) {
        while (playing) {
            withFrameNanos { }
            state.value = player.snapshot(firstFrame)
        }
    }
    return state
}

private fun ExoPlayer.snapshot(firstFrame: Boolean): PlaybackState {
    val duration = duration.takeIf { it != C.TIME_UNSET } ?: 0L
    return PlaybackState(
        isPlaying = isPlaying,
        positionMs = currentPosition,
        durationMs = duration,
        bufferedMs = bufferedPosition,
        isMuted = volume == 0f,
        speed = playbackParameters.speed,
        ended = playbackState == Player.STATE_ENDED,
        firstFrameRendered = firstFrame,
        isBuffering = playbackState == Player.STATE_BUFFERING,
    )
}

@Composable
fun rememberLumePlayer(pool: LumePlayerPool, key: Any): ExoPlayer {
    val player = remember(pool, key) { pool.acquire(key) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(pool, key, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    player.pause()
                    player.stop()
                }
                Lifecycle.Event.ON_START -> if (player.mediaItemCount > 0) player.prepare()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            pool.release(key)
        }
    }
    return player
}

@OptIn(UnstableApi::class)
fun pipParams(player: ExoPlayer): PictureInPictureParams? {
    val ratio = pipAspectRatio(player.videoSize.width, player.videoSize.height, player.videoSize.pixelWidthHeightRatio)
        ?: return null
    return PictureInPictureParams.Builder()
        .setAspectRatio(ratio)
        .setAutoEnterEnabled(player.isPlaying)
        .setSeamlessResizeEnabled(true)
        .build()
}

internal fun pipAspectRatio(width: Int, height: Int, pixelRatio: Float = 1f): Rational? {
    if (width <= 0 || height <= 0) return null
    val w = (width * (if (pixelRatio > 0f) pixelRatio else 1f)).toInt()
    // PictureInPictureParams rejects ratios outside 1:2.39..2.39:1.
    val max = 2.39f
    val r = w.toFloat() / height
    return when {
        r > max -> Rational(239, 100)
        r < 1 / max -> Rational(100, 239)
        else -> Rational(w, height)
    }
}
