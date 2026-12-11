package io.github.shovelcheco2.lume.feature.editor

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassStyle
import io.github.shovelcheco2.lume.core.designsystem.glass.lumeGlass
import io.github.shovelcheco2.lume.core.media.edit.MotionSource
import io.github.shovelcheco2.lume.core.media.edit.MotionTimeline
import io.github.shovelcheco2.lume.core.player.ClipFrameReader
import kotlinx.coroutines.flow.conflate
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

interface LiveFrames {
    val durationUs: Long

    val aspect: Float

    suspend fun strip(count: Int, heightPx: Int): List<ImageBitmap>

    suspend fun frame(timeUs: Long, maxPx: Int): ImageBitmap?
}

@Stable
class LiveClip(val frames: LiveFrames, val originalStillUs: Long) {
    val durationUs: Long get() = frames.durationUs
    var playheadUs: Long? by mutableStateOf(null)
    var frame: ImageBitmap? by mutableStateOf(null)
}

private class ReaderFrames(private val reader: ClipFrameReader) : LiveFrames {
    override val durationUs: Long get() = reader.durationUs
    override val aspect: Float get() = reader.aspect
    override suspend fun strip(count: Int, heightPx: Int) = reader.strip(count, heightPx)
    override suspend fun frame(timeUs: Long, maxPx: Int) = reader.frame(timeUs, maxPx)
}

@Composable
internal fun rememberLiveClip(source: MotionSource?): LiveClip? {
    val context: Context = LocalContext.current
    val state = produceState<LiveClip?>(null, source) {
        if (source == null) return@produceState
        val reader = ClipFrameReader.open(context, source.uri, source.offsetFromEnd) ?: return@produceState
        value = LiveClip(ReaderFrames(reader), source.stillUs)
        awaitDispose { reader.close() }
    }
    return state.value
}

internal const val PreviewFramePx = 1280

@Composable
internal fun LivePanel(session: EditSession, live: LiveClip?, photo: EditorPhoto) {
    if (live == null) {
        LivePlaceholder(photo)
        return
    }
    val colors = LumeTheme.colors
    val density = LocalDensity.current
    val recipe = session.recipe
    val motion = recipe.motion
    val duration = live.durationUs
    val still = MotionTimeline.stillUs(motion, live.originalStillUs, duration)
    val start = MotionTimeline.startUs(motion)
    val end = MotionTimeline.endUs(motion, duration)
    val playhead = live.playheadUs?.let { MotionTimeline.clampToTrim(it, motion, duration) }
    val trimmed = motion.trimStartUs != null || motion.trimEndUs != null

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 15.dp).alpha(if (motion.liveOff) 0.45f else 1f),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(KeyCapsuleHeight), contentAlignment = Alignment.Center) {
            if (playhead != null && MotionTimeline.differsFromStill(playhead, still)) {
                KeyPhotoCapsule {
                    session.apply(recipe.copy(motion = MotionTimeline.withKeyFrame(motion, playhead, live.originalStillUs, duration)))
                    live.playheadUs = null
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val widthPx = constraints.maxWidth.toFloat()
            val handlePx = with(density) { HandleWidth.toPx() }
            val span = (widthPx - 2 * handlePx).coerceAtLeast(1f)
            fun xOf(t: Long) = handlePx + span * MotionTimeline.fraction(t, duration)
            fun timeAt(x: Float) = MotionTimeline.timeAt((x - handlePx) / span, duration)

            val frameHeight = StripHeight - FrameInset * 2
            val frameHeightPx = with(density) { frameHeight.roundToPx() }
            val thumbWidthPx = frameHeightPx * live.frames.aspect
            val count = ceil(span / thumbWidthPx).toInt().coerceIn(1, 24)
            val thumbs by produceState(emptyList<ImageBitmap>(), live, count, frameHeightPx) {
                value = live.frames.strip(count, frameHeightPx)
            }

            val latest by rememberUpdatedState(session)
            val timelineLabel = stringResource(R.string.editor_timeline)
            val trimStartLabel = stringResource(R.string.editor_trim_start_here)
            val trimEndLabel = stringResource(R.string.editor_trim_end_here)
            Column {
                val dotPx = with(density) { 5.dp.toPx() }
                Box(Modifier.fillMaxWidth().height(5.dp)) {
                    Box(
                        Modifier
                            .offset { IntOffset((xOf(still) - dotPx / 2).roundToInt(), 0) }
                            .size(5.dp)
                            .background(colors.label, CircleShape),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(StripHeight)
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.gray)
                        // The handles sit at the screen edges, where the system's back gesture would take the drag.
                        .systemGestureExclusion()
                        .semantics {
                            contentDescription = timelineLabel
                            progressBarRangeInfo = ProgressBarRangeInfo(MotionTimeline.fraction(playhead ?: still, duration), 0f..1f)
                            setProgress { f ->
                                live.playheadUs = MotionTimeline.clampToTrim(MotionTimeline.timeAt(f.coerceIn(0f, 1f), duration), latest.recipe.motion, duration)
                                true
                            }
                            customActions = listOf(
                                CustomAccessibilityAction(trimStartLabel) {
                                    val s = latest
                                    val m = MotionTimeline.withStart(s.recipe.motion, playhead ?: still, duration, still)
                                    s.preview(s.recipe.copy(motion = m))
                                    s.commit()
                                    true
                                },
                                CustomAccessibilityAction(trimEndLabel) {
                                    val s = latest
                                    val m = MotionTimeline.withEnd(s.recipe.motion, playhead ?: still, duration, still)
                                    s.preview(s.recipe.copy(motion = m))
                                    s.commit()
                                    true
                                },
                            )
                        }
                        .pointerInput(live, duration, widthPx) {
                            val slop = 10.dp.toPx()
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val s = latest
                                val m0 = s.recipe.motion
                                val stillUs = MotionTimeline.stillUs(m0, live.originalStillUs, duration)
                                val xs = xOf(MotionTimeline.startUs(m0))
                                val xe = xOf(MotionTimeline.endUs(m0, duration))
                                val x0 = down.position.x
                                val target = when {
                                    x0 in (xs - handlePx - slop)..(xs + slop) && abs(x0 - xs) <= abs(x0 - xe) -> Grab.START
                                    x0 in (xe - slop)..(xe + handlePx + slop) -> Grab.END
                                    else -> Grab.SCRUB
                                }
                                fun move(x: Float) {
                                    val t = timeAt(x)
                                    when (target) {
                                        Grab.SCRUB -> live.playheadUs = MotionTimeline.clampToTrim(t, s.recipe.motion, duration)
                                        Grab.START -> {
                                            val m = MotionTimeline.withStart(m0, t, duration, stillUs)
                                            s.preview(s.recipe.copy(motion = m))
                                            live.playheadUs = MotionTimeline.startUs(m)
                                        }
                                        Grab.END -> {
                                            val m = MotionTimeline.withEnd(m0, t, duration, stillUs)
                                            s.preview(s.recipe.copy(motion = m))
                                            live.playheadUs = MotionTimeline.endUs(m, duration)
                                        }
                                    }
                                }
                                val grabOffset = when (target) {
                                    Grab.START -> xs - x0
                                    Grab.END -> xe - x0
                                    Grab.SCRUB -> 0f
                                }
                                if (target == Grab.SCRUB) move(x0)
                                down.consume()
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    move(change.position.x + grabOffset)
                                    change.consume()
                                }
                                if (target != Grab.SCRUB) {
                                    s.commit()
                                    live.playheadUs = null
                                }
                            }
                        },
                ) {
                    val yellow = colors.yellow
                    val glyph = if (trimmed) Color.Black else colors.label
                    Canvas(Modifier.fillMaxSize()) {
                        val inset = FrameInset.toPx()
                        val top = inset
                        val h = size.height - 2 * inset
                        clipRect(handlePx, top, handlePx + span, top + h) {
                            val w = h * live.frames.aspect
                            thumbs.forEachIndexed { i, img ->
                                drawImage(
                                    img,
                                    dstOffset = IntOffset((handlePx + i * w).roundToInt(), top.roundToInt()),
                                    dstSize = IntSize(w.roundToInt() + 1, h.roundToInt()),
                                )
                            }
                        }
                        val xs = xOf(start)
                        val xe = xOf(end)
                        val dim = Color.Black.copy(alpha = 0.55f)
                        if (xs > handlePx) drawRect(dim, Offset(handlePx, top), Size(xs - handlePx, h))
                        if (xe < handlePx + span) drawRect(dim, Offset(xe, top), Size(handlePx + span - xe, h))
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
                    }
                    val shown = playhead ?: still
                    val boxHeight = StripHeight - 4.dp
                    val boxWidth = boxHeight * live.frames.aspect.coerceIn(0.6f, 1.8f)
                    val boxWidthPx = with(density) { boxWidth.toPx() }
                    val boxX = (xOf(shown) - boxWidthPx / 2).coerceIn(handlePx, (handlePx + span - boxWidthPx).coerceAtLeast(handlePx))
                    val image = live.frame ?: thumbs.getOrNull(
                        (MotionTimeline.fraction(shown, duration) * thumbs.size).toInt().coerceIn(0, (thumbs.size - 1).coerceAtLeast(0)),
                    )
                    Box(
                        Modifier
                            .offset { IntOffset(boxX.roundToInt(), 2.dp.roundToPx()) }
                            .width(boxWidth)
                            .height(boxHeight)
                            .clip(RoundedCornerShape(5.dp))
                            .background(colors.gray2)
                            .border(3.dp, Color.White, RoundedCornerShape(5.dp)),
                    ) {
                        if (image != null) {
                            Image(
                                image,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().padding(3.dp).clip(RoundedCornerShape(2.dp)),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(60.dp))
    }
}

private enum class Grab { START, END, SCRUB }

internal fun DrawScope.chevron(cx: Float, left: Boolean, color: Color) {
    val h = 8.dp.toPx()
    val w = 3.5.dp.toPx()
    val cy = size.height / 2
    val dir = if (left) 1f else -1f
    val path = Path().apply {
        moveTo(cx + dir * w / 2, cy - h)
        lineTo(cx - dir * w / 2, cy)
        lineTo(cx + dir * w / 2, cy + h)
    }
    drawPath(path, color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

@Composable
private fun KeyPhotoCapsule(onClick: () -> Unit) {
    Box(
        Modifier
            .height(KeyCapsuleHeight)
            .lumeGlass(shape = { Capsule() }, style = GlassStyle.Control)
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            stringResource(R.string.editor_make_key_photo),
            style = LumeTheme.typography.footnote.copy(color = LumeTheme.colors.label, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
        )
    }
}

/** Until the clip opens (or when it cannot be read) the strip repeats the still, so the layout does not jump. */
@Composable
private fun LivePlaceholder(photo: EditorPhoto) {
    val colors = LumeTheme.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(KeyCapsuleHeight + 8.dp))
        Box(Modifier.size(5.dp).background(colors.label, CircleShape))
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(StripHeight)
                .background(colors.gray, RoundedCornerShape(6.dp))
                .padding(horizontal = HandleWidth, vertical = FrameInset),
            contentAlignment = Alignment.Center,
        ) {
            Row(Modifier.fillMaxSize()) {
                repeat(7) {
                    Box(Modifier.weight(1f).fillMaxSize()) { photo(null, true, Modifier.fillMaxSize()) }
                }
            }
        }
        Spacer(Modifier.height(60.dp))
    }
}

/** Keeps the scrubbed frame on the preview while [shownUs] says so, decoding only the latest request. */
@Composable
internal fun LiveFrameFeed(live: LiveClip, shownUs: () -> Long?) {
    val current by rememberUpdatedState(shownUs)
    DisposableEffect(live) { onDispose { live.frame = null } }
    LaunchedEffect(live) {
        snapshotFlow { current() }.conflate().collect { t ->
            live.frame = if (t == null) null else live.frames.frame(t, PreviewFramePx) ?: live.frame
        }
    }
}

private val StripHeight = 50.dp
private val FrameInset = 5.dp
private val HandleWidth = 16.dp
private val KeyCapsuleHeight = 26.dp
