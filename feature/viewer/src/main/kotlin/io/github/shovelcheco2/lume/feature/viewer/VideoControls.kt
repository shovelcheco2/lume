package io.github.shovelcheco2.lume.feature.viewer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.ExoPlayer
import com.kyant.shapes.Capsule
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassIcon
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassStyle
import io.github.shovelcheco2.lume.core.designsystem.glass.lumeGlass
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.player.PlaybackState
import io.github.shovelcheco2.lume.core.player.playbackStateOf

internal val LocalViewerPlaybackPreview = staticCompositionLocalOf<PlaybackState?> { null }

private val TrackHeight = 8.dp
private val ScrubTrackHeight = 12.dp

@Composable
internal fun PlayerControls(
    player: ExoPlayer,
    muted: Boolean,
    onMutedChange: (Boolean) -> Unit,
    formats: ViewerFormats,
    modifier: Modifier = Modifier,
) {
    val state by playbackStateOf(player)
    var resumeAfterScrub by remember { mutableStateOf(false) }
    VideoControlsBar(
        state = state,
        muted = muted,
        formats = formats,
        onPlayPause = {
            when {
                state.ended -> {
                    player.seekTo(0)
                    player.play()
                }
                state.isPlaying -> player.pause()
                else -> player.play()
            }
        },
        onScrubStart = {
            resumeAfterScrub = player.isPlaying
            player.pause()
        },
        onSeek = { ms -> player.seekTo(ms) },
        onScrubEnd = { if (resumeAfterScrub) player.play() },
        onToggleMute = { onMutedChange(!muted) },
        modifier = modifier,
    )
}

@Composable
internal fun VideoControlsBar(
    state: PlaybackState,
    muted: Boolean,
    formats: ViewerFormats,
    onPlayPause: () -> Unit,
    onScrubStart: () -> Unit,
    onSeek: (Long) -> Unit,
    onScrubEnd: () -> Unit,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier,
    initialScrubFraction: Float = -1f,
) {
    val playLabel = stringResource(if (state.isPlaying) R.string.viewer_pause else R.string.viewer_play)
    val muteLabel = stringResource(if (muted) R.string.viewer_unmute else R.string.viewer_mute)
    val seekLabel = stringResource(R.string.viewer_seek)
    val duration = state.durationMs.coerceAtLeast(0)
    var scrubFraction by remember { mutableFloatStateOf(initialScrubFraction) }
    val scrubbing = scrubFraction >= 0f
    val fraction = if (scrubbing) scrubFraction else if (duration > 0) (state.positionMs.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val position = (fraction * duration).toLong()
    // The seek gesture outlives recompositions; read the duration through state so it never seeks a stale length.
    val liveDuration by rememberUpdatedState(duration)
    val liveSeek by rememberUpdatedState(onSeek)
    val colors = LumeTheme.colors
    val content = colors.label
    val trackHeight by animateDpAsState(if (scrubbing) ScrubTrackHeight else TrackHeight, LumeMotion.snappy(), label = "track")

    Column(modifier) {
        AnimatedVisibility(scrubbing, enter = fadeIn(LumeMotion.snappy()), exit = fadeOut(LumeMotion.snappy())) {
            val caption = LumeTheme.typography.caption1.copy(color = colors.secondaryLabel)
            Row(Modifier.fillMaxWidth().padding(start = 47.dp, end = 47.dp, bottom = 6.dp)) {
                BasicText(formats.clock(position), style = caption)
                Spacer(Modifier.weight(1f))
                BasicText("-" + formats.clock(duration - position), style = caption)
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(47.dp)
                .lumeGlass(shape = { Capsule() }, style = GlassStyle.Control)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ControlButton(playLabel, onPlayPause) {
                GlassIcon(if (state.isPlaying) LumeIcons.PauseFill else LumeIcons.PlayFill, size = 20.dp, tint = content)
            }
            Box(
                Modifier
                    .weight(1f)
                    .height(40.dp)
                    .padding(horizontal = 3.dp)
                    .semantics {
                        contentDescription = seekLabel
                        stateDescription = formats.clock(position)
                        progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                        setProgress { f ->
                            liveSeek((f.coerceIn(0f, 1f) * liveDuration).toLong())
                            true
                        }
                    }
                    .pointerSeek(
                        onStart = { f ->
                            onScrubStart()
                            scrubFraction = f
                            liveSeek((f * liveDuration).toLong())
                        },
                        onMove = { f ->
                            scrubFraction = f
                            liveSeek((f * liveDuration).toLong())
                        },
                        onEnd = {
                            scrubFraction = -1f
                            onScrubEnd()
                        },
                    )
                    .drawBehind {
                        val h = trackHeight.toPx()
                        val top = (size.height - h) / 2f
                        val r = CornerRadius(h / 2f)
                        drawRoundRect(colors.tertiaryLabel, Offset(0f, top), Size(size.width, h), r)
                        val w = (size.width * fraction).coerceAtLeast(if (fraction > 0f) h else 0f)
                        if (w > 0f) drawRoundRect(content, Offset(0f, top), Size(w, h), r)
                    },
            )
            ControlButton(muteLabel, onToggleMute) {
                GlassIcon(if (muted) LumeIcons.SpeakerSlash else LumeIcons.Speaker, size = 20.dp, tint = content)
            }
        }
    }
}

@Composable
private fun ControlButton(label: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { icon() }
}

private fun Modifier.pointerSeek(onStart: (Float) -> Unit, onMove: (Float) -> Unit, onEnd: () -> Unit): Modifier =
    this
        .pointerInput(Unit) {
            fun f(x: Float) = (x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
            detectHorizontalDragGestures(
                onDragStart = { onStart(f(it.x)) },
                onDragEnd = onEnd,
                onDragCancel = onEnd,
                onHorizontalDrag = { change, _ ->
                    change.consume()
                    onMove(f(change.position.x))
                },
            )
        }
        .pointerInput(Unit) {
            detectTapGestures { offset ->
                onStart((offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                onEnd()
            }
        }
