package io.github.shovelcheco2.lume.feature.editor

import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import android.content.Context
import android.net.Uri
import android.view.TextureView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassIcon
import io.github.shovelcheco2.lume.core.designsystem.glass.lumeGlass
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.edit.EditRecipe
import io.github.shovelcheco2.lume.core.media.edit.MotionEdit
import io.github.shovelcheco2.lume.core.media.edit.MotionSource
import io.github.shovelcheco2.lume.core.media.edit.MotionTimeline
import io.github.shovelcheco2.lume.core.media.edit.VideoExporter
import io.github.shovelcheco2.lume.core.media.edit.VideoTimeline
import io.github.shovelcheco2.lume.core.media.edit.render.AutoTone
import io.github.shovelcheco2.lume.core.media.edit.render.EditShader
import io.github.shovelcheco2.lume.core.player.LumePlayerPool
import io.github.shovelcheco2.lume.core.player.rememberLumePlayer
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import androidx.media3.common.MediaItem as Media3Item

@Stable
class EditorVideo internal constructor(val player: ExoPlayer?, val frames: LiveFrames) {
    val durationUs: Long get() = frames.durationUs
    var auto: AutoTone? by mutableStateOf(null)
    var positionUs: Long by mutableLongStateOf(0L)
    var playing: Boolean by mutableStateOf(false)
    var poster: ImageBitmap? by mutableStateOf(null)

    internal fun toggle(edit: MotionEdit) {
        val p = player ?: return
        if (p.isPlaying) {
            p.pause()
            return
        }
        val from = VideoTimeline.playFrom(positionUs, edit, durationUs)
        if (from != positionUs || p.playbackState == Player.STATE_ENDED) seek(from)
        p.play()
    }

    internal fun pause() {
        player?.pause()
    }

    internal fun seek(us: Long) {
        positionUs = us
        player?.seekTo(us / 1000)
    }

    internal fun scrubbing(on: Boolean) {
        player?.isScrubbingModeEnabled = on
        if (on) player?.pause()
    }
}

@Composable
internal fun rememberEditorVideo(pool: LumePlayerPool, uri: Uri, muted: Boolean): EditorVideo? {
    val context: Context = LocalContext.current
    val player = rememberLumePlayer(pool, EditorPlayerKey)
    val source = remember(uri) { MotionSource(uri, null, -1L) }
    val clip = rememberLiveClip(source) ?: return null
    val video = remember(player, clip) { EditorVideo(player, clip.frames) }
    LaunchedEffect(video, uri) { video.auto = VideoExporter.autoOf(context, uri) }
    LaunchedEffect(player, uri) {
        // The viewer's page player sits under the editor; its sound would play over this one.
        pool.pauseAllBut(EditorPlayerKey)
        player.setMediaItem(Media3Item.fromUri(uri))
        player.prepare()
    }
    LaunchedEffect(player, muted) { player.volume = if (muted) 0f else 1f }
    LaunchedEffect(clip) { video.poster = clip.frames.frame(0L, PreviewFramePx) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                video.playing = isPlaying
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    LaunchedEffect(player, video.playing) {
        while (video.playing) {
            withFrameNanos { }
            video.positionUs = player.currentPosition * 1000
        }
    }
    return video
}

private const val EditorPlayerKey = "editor-video"

@Composable
internal fun VideoSurface(video: EditorVideo, recipe: EditRecipe?, thumbnail: Boolean, modifier: Modifier) {
    val state = video
    val shader = remember { lazy(LazyThreadSafetyMode.NONE) { EditShader() } }
    val auto = video.auto ?: AutoTone.Default
    val layer = modifier.graphicsLayer {
        renderEffect = recipe?.let { shader.value.renderEffect(it, null, size.width, size.height, auto) }?.asComposeRenderEffect()
    }
    if (thumbnail) {
        val frame by produceState<ImageBitmap?>(null, video.frames) {
            value = video.frames.frame(VideoTimeline.autoFrameUs(video.durationUs), ThumbPx)
        }
        Box(layer.background(LumeTheme.colors.gray2)) {
            frame?.let { Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        }
        return
    }
    Box(layer) {
        state.poster?.let { Image(it, null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize()) }
        val player = state.player
        if (player != null) {
            // A TextureView draws into the layer like any view, so the shader and the crop transform reach its
            // frames; a SurfaceView would bypass both.
            AndroidView(
                factory = { context -> TextureView(context).also { player.setVideoTextureView(it) } },
                onRelease = { player.clearVideoTextureView(it) },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
internal fun VideoPanel(session: EditSession, video: EditorVideo?) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        Row(
            Modifier
                .fillMaxWidth()
                .height(StripHeight)
                .clip(RoundedCornerShape(6.dp))
                .background(LumeTheme.colors.gray),
        ) {
            val state = video
            val play = stringResource(if (state?.playing == true) R.string.editor_video_pause else R.string.editor_video_play)
            val playing = state?.playing == true
            Box(
                Modifier
                    .width(PlayWidth)
                    .fillMaxHeight()
                    .clickable(enabled = video != null, interactionSource = null, indication = null, role = Role.Button) {
                        state?.toggle(session.recipe.motion)
                    }
                    .semantics { contentDescription = play },
                contentAlignment = Alignment.Center,
            ) {
                GlassIcon(if (playing) LumeIcons.PauseFill else LumeIcons.PlayFill, size = 24.dp, tint = LumeTheme.colors.label)
            }
            Box(Modifier.width(1.5.dp).fillMaxHeight().background(LumeTheme.colors.background.copy(alpha = 0.6f)))
            if (state != null) VideoStrip(session, state, Modifier.weight(1f).fillMaxHeight())
        }
        Spacer(Modifier.height(60.dp))
    }
}

private enum class VideoGrab { START, END, SCRUB }

@Composable
private fun VideoStrip(session: EditSession, video: EditorVideo, modifier: Modifier) {
    val colors = LumeTheme.colors
    val density = LocalDensity.current
    val motion = session.recipe.motion
    val duration = video.durationUs
    val trimmed = motion.trimStartUs != null || motion.trimEndUs != null
    BoxWithConstraints(modifier) {
        val widthPx = constraints.maxWidth.toFloat()
        val handlePx = with(density) { HandleWidth.toPx() }
        val span = (widthPx - 2 * handlePx).coerceAtLeast(1f)
        fun xOf(t: Long) = handlePx + span * MotionTimeline.fraction(t, duration)
        fun timeAt(x: Float) = MotionTimeline.timeAt((x - handlePx) / span, duration)

        val frameHeightPx = with(density) { (StripHeight - FrameInset * 2).roundToPx() }
        val thumbWidthPx = frameHeightPx * video.frames.aspect
        val count = ceil(span / thumbWidthPx).toInt().coerceIn(1, 24)
        val thumbs by produceState(emptyList<ImageBitmap>(), video.frames, count, frameHeightPx) {
            value = video.frames.strip(count, frameHeightPx)
        }
        val latest by rememberUpdatedState(session)
        val timelineLabel = stringResource(R.string.editor_timeline)
        val trimStartLabel = stringResource(R.string.editor_trim_start_here)
        val trimEndLabel = stringResource(R.string.editor_trim_end_here)
        Box(
            Modifier
                .fillMaxSize()
                .systemGestureExclusion()
                .semantics {
                    contentDescription = timelineLabel
                    val here = MotionTimeline.clampToTrim(video.positionUs, motion, duration)
                    progressBarRangeInfo = ProgressBarRangeInfo(MotionTimeline.fraction(here, duration), 0f..1f)
                    setProgress { f ->
                        video.seek(MotionTimeline.clampToTrim(MotionTimeline.timeAt(f.coerceIn(0f, 1f), duration), latest.recipe.motion, duration))
                        true
                    }
                    customActions = listOf(
                        CustomAccessibilityAction(trimStartLabel) {
                            val s = latest
                            s.preview(s.recipe.copy(motion = VideoTimeline.withStart(s.recipe.motion, video.positionUs, duration)))
                            s.commit()
                            true
                        },
                        CustomAccessibilityAction(trimEndLabel) {
                            val s = latest
                            s.preview(s.recipe.copy(motion = VideoTimeline.withEnd(s.recipe.motion, video.positionUs, duration)))
                            s.commit()
                            true
                        },
                    )
                }
                .pointerInput(video, duration, widthPx) {
                    val slop = 10.dp.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val s = latest
                        val m0 = s.recipe.motion
                        val xs = xOf(MotionTimeline.startUs(m0))
                        val xe = xOf(MotionTimeline.endUs(m0, duration))
                        val x0 = down.position.x
                        val target = when {
                            x0 in (xs - handlePx - slop)..(xs + slop) && abs(x0 - xs) <= abs(x0 - xe) -> VideoGrab.START
                            x0 in (xe - slop)..(xe + handlePx + slop) -> VideoGrab.END
                            else -> VideoGrab.SCRUB
                        }
                        val grabOffset = when (target) {
                            VideoGrab.START -> xs - x0
                            VideoGrab.END -> xe - x0
                            VideoGrab.SCRUB -> 0f
                        }
                        video.scrubbing(true)
                        fun move(x: Float) {
                            val t = timeAt(x)
                            when (target) {
                                VideoGrab.SCRUB -> video.seek(MotionTimeline.clampToTrim(t, s.recipe.motion, duration))
                                VideoGrab.START -> {
                                    val m = VideoTimeline.withStart(m0, t, duration)
                                    s.preview(s.recipe.copy(motion = m))
                                    video.seek(MotionTimeline.startUs(m))
                                }
                                VideoGrab.END -> {
                                    val m = VideoTimeline.withEnd(m0, t, duration)
                                    s.preview(s.recipe.copy(motion = m))
                                    video.seek(MotionTimeline.endUs(m, duration))
                                }
                            }
                        }
                        if (target == VideoGrab.SCRUB) move(x0)
                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            move(change.position.x + grabOffset)
                            change.consume()
                        }
                        video.scrubbing(false)
                        if (target != VideoGrab.SCRUB) {
                            s.commit()
                            if (target == VideoGrab.END) video.seek(MotionTimeline.startUs(s.recipe.motion))
                        }
                    }
                },
        ) {
            val yellow = colors.yellow
            val glyph = if (trimmed) Color.Black else colors.label
            val playhead = colors.label
            val position = MotionTimeline.clampToTrim(video.positionUs, motion, duration)
            Canvas(Modifier.fillMaxSize()) {
                val inset = FrameInset.toPx()
                val h = size.height - 2 * inset
                clipRect(handlePx, inset, handlePx + span, inset + h) {
                    val w = h * video.frames.aspect
                    thumbs.forEachIndexed { i, img ->
                        drawImage(
                            img,
                            dstOffset = IntOffset((handlePx + i * w).roundToInt(), inset.roundToInt()),
                            dstSize = IntSize(w.roundToInt() + 1, h.roundToInt()),
                        )
                    }
                }
                val xs = xOf(MotionTimeline.startUs(motion))
                val xe = xOf(MotionTimeline.endUs(motion, duration))
                val dim = Color.Black.copy(alpha = 0.55f)
                if (xs > handlePx) drawRect(dim, Offset(handlePx, inset), Size(xs - handlePx, h))
                if (xe < handlePx + span) drawRect(dim, Offset(xe, inset), Size(handlePx + span - xe, h))
                if (trimmed) {
                    val bar = 3.dp.toPx()
                    val r = CornerRadius(5.dp.toPx())
                    drawRoundRect(yellow, Offset(xs - handlePx, 0f), Size(handlePx, size.height), r)
                    drawRoundRect(yellow, Offset(xe, 0f), Size(handlePx, size.height), r)
                    drawRect(yellow, Offset(xs, 0f), Size(xe - xs, bar))
                    drawRect(yellow, Offset(xs, size.height - bar), Size(xe - xs, bar))
                }
                chevron(xs - handlePx / 2, left = true, glyph)
                chevron(xe + handlePx / 2, left = false, glyph)
                val bw = 3.dp.toPx()
                val px = xOf(position).coerceIn(xs, xe)
                drawRoundRect(playhead, Offset(px - bw / 2, 1.dp.toPx()), Size(bw, size.height - 2.dp.toPx()), CornerRadius(bw / 2))
            }
        }
    }
}

@Composable
internal fun VideoPlaybackBar(video: EditorVideo, motion: MotionEdit, frame: Rect) {
    val state = video
    val duration = state.durationUs
    val start = MotionTimeline.startUs(motion)
    val end = MotionTimeline.endUs(motion, duration)
    val position = MotionTimeline.clampToTrim(state.positionUs, motion, duration)
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    val play = stringResource(if (state.playing) R.string.editor_video_pause else R.string.editor_video_play)
    Box(
        Modifier.layout { measurable, constraints ->
            val w = frame.width.roundToInt().coerceAtLeast(0)
            val p = measurable.measure(Constraints.fixedWidth(w).copy(maxHeight = constraints.maxHeight))
            layout(constraints.maxWidth, constraints.maxHeight) {
                p.place(frame.left.roundToInt(), (frame.bottom - BarLift.toPx() - p.height).roundToInt())
            }
        },
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Box(
                Modifier
                    .size(width = BarPlayWidth, height = 26.dp)
                    .clickable(interactionSource = null, indication = null, role = Role.Button) { state.toggle(motion) }
                    .semantics { contentDescription = play },
                contentAlignment = Alignment.Center,
            ) {
                GlassIcon(if (state.playing) LumeIcons.PauseFill else LumeIcons.PlayFill, size = 22.dp, tint = Color.White)
            }
            Column(Modifier.weight(1f).padding(end = BarEndInset)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .pointerInput(state, start, end) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                state.scrubbing(true)
                                fun seekTo(x: Float) {
                                    val f = (x / size.width).coerceIn(0f, 1f)
                                    state.seek(start + ((end - start) * f).toLong())
                                }
                                seekTo(down.position.x)
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    seekTo(change.position.x)
                                    change.consume()
                                }
                                state.scrubbing(false)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val track = colors.label.copy(alpha = 0.3f)
                    Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                        val r = CornerRadius(size.height / 2)
                        drawRoundRect(track, cornerRadius = r)
                        val f = if (end > start) (position - start).toFloat() / (end - start) else 0f
                        drawRoundRect(Color.White, size = Size(size.width * f.coerceIn(0f, 1f), size.height), cornerRadius = r)
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    val style = type.subheadline.copy(color = Color.White)
                    BasicText(VideoTimeline.label(position - start), style = style)
                    Spacer(Modifier.weight(1f))
                    BasicText(VideoTimeline.label(end - start), style = style)
                }
            }
        }
    }
}

@Composable
internal fun VideoExportProgress(progress: Float) {
    val colors = LumeTheme.colors
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .width(220.dp)
                .lumeGlass(shape = { RoundedCornerShape(18.dp) })
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BasicText(stringResource(R.string.editor_video_saving), style = LumeTheme.typography.headline.copy(color = colors.label))
            Spacer(Modifier.height(12.dp))
            Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                val r = CornerRadius(size.height / 2)
                drawRoundRect(colors.label.copy(alpha = 0.2f), cornerRadius = r)
                drawRoundRect(colors.label, size = Size(size.width * progress.coerceIn(0f, 1f), size.height), cornerRadius = r)
            }
        }
    }
}

private val StripHeight = 50.dp
private val FrameInset = 5.dp
private val HandleWidth = 16.dp
private val PlayWidth = 47.dp
private val BarLift = 44.dp
private val BarPlayWidth = 47.dp
private val BarEndInset = 48.dp
private const val ThumbPx = 256
