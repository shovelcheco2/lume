package io.github.shovelcheco2.lume.feature.viewer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.shovelcheco2.lume.core.designsystem.LumeLiveText
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.media.livetext.WordRange
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val HighlightDelayMs = 280L
private val HandleKnobRadius = 7.dp
private val HandleTouch = 44.dp
private val HandleStem = 2.dp

/**
 * Everything Live Text draws over the photo, in the page so it moves with the image: the search highlight, the
 * dimmed photo with lit lines, the selection and its two handles. Draws nothing until the text is known.
 */
@Composable
internal fun LiveTextOverlay(state: LiveTextState, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val tint = LumeTheme.colors.tint
    val selectionColor = remember(tint) { LumeLiveText.selection(tint) }
    val text = state.text ?: return

    // Recomposition and brief page or query changes re-run this; once shown, the dim must not blink off and on again.
    LaunchedEffect(state.highlights) {
        if (state.highlights.isEmpty()) {
            delay(HighlightDelayMs)
            state.highlightsShown = false
        } else if (!state.highlightsShown) {
            delay(HighlightDelayMs)
            state.highlightsShown = true
        }
    }
    val highlightAlpha by animateFloatAsState(
        if (state.highlightsShown && !state.mode && state.caretA == null) 1f else 0f,
        LumeMotion.smooth(),
        label = "liveTextHighlight",
    )
    val modeAlpha by animateFloatAsState(if (state.mode) 1f else 0f, LumeMotion.smooth(), label = "liveTextMode")
    val lineQuads = remember(text) { if (text.isEmpty) emptyList() else text.lineQuads(WordRange(0, text.words.lastIndex)) }
    val highlightQuads = remember(text, state.highlights) { state.highlights.flatMap { text.selectionQuads(it) } }
    val knobRadius = with(density) { HandleKnobRadius.toPx() }
    val stem = with(density) { HandleStem.toPx() }
    val grow = with(density) { 1.5.dp.toPx() }
    val corner = with(density) { 3.dp.toPx() }

    Box(modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().drawBehind {
                val bounds = state.bounds()
                if (bounds.width <= 0f || bounds.height <= 0f) return@drawBehind
                if (modeAlpha > 0.01f) {
                    drawRect(LumeLiveText.Dim.copy(alpha = LumeLiveText.Dim.alpha * modeAlpha), bounds.topLeft, bounds.size)
                    val line = LumeLiveText.Line.copy(alpha = LumeLiveText.Line.alpha * modeAlpha)
                    drawRoundedQuads(lineQuads.map { it.toScreen(bounds) }, line, grow, corner)
                }
                if (highlightAlpha > 0.01f) {
                    // The matched words keep their full brightness: dim in a layer and cut the words out of it.
                    val screen = highlightQuads.map { it.toScreen(bounds) }
                    drawContext.canvas.saveLayer(bounds, Paint())
                    drawRect(LumeLiveText.SearchDim.copy(alpha = LumeLiveText.SearchDim.alpha * highlightAlpha), bounds.topLeft, bounds.size)
                    drawRoundedQuads(screen, Color.Black, grow, corner, BlendMode.DstOut)
                    drawContext.canvas.restore()
                    val color = LumeLiveText.SearchHighlight.copy(alpha = LumeLiveText.SearchHighlight.alpha * highlightAlpha)
                    drawRoundedQuads(screen, color, grow, corner)
                }
                val selection = state.selection ?: return@drawBehind
                if (!selection.isEmpty) {
                    text.selectionQuads(selection).forEach { drawPath(pathOf(it.toScreen(bounds)), selectionColor) }
                }
                for (first in listOf(true, false)) {
                    val pos = state.caret(first) ?: continue
                    val isStart = state.isStartHandle(first)
                    val g = handleGeometry(text, pos, bounds, isStart = isStart, knobRadius = knobRadius)
                    drawLine(tint, if (isStart) g.top else g.bottom, g.knob, strokeWidth = stem, cap = StrokeCap.Round)
                    drawCircle(tint, knobRadius, g.knob)
                }
            },
        )
        if (state.caretA != null) {
            Handle(state, first = true)
            Handle(state, first = false)
        }
    }
}

@Composable
private fun Handle(state: LiveTextState, first: Boolean) {
    val density = LocalDensity.current
    val text = state.text ?: return
    val pos = state.caret(first) ?: return
    val isStart = state.isStartHandle(first)
    val knobRadius = with(density) { HandleKnobRadius.toPx() }
    val half = with(density) { HandleTouch.toPx() / 2f }
    val label = stringResource(if (isStart) R.string.viewer_live_text_handle_start else R.string.viewer_live_text_handle_end)
    val current by rememberUpdatedState(state)
    Box(
        Modifier
            // Read while placing, so the touch target follows the zoom frame by frame.
            .offset {
                val g = handleGeometry(text, pos, state.bounds(), isStart, knobRadius)
                IntOffset((g.knob.x - half).roundToInt(), (g.knob.y - half).roundToInt())
            }
            .size(HandleTouch)
            .semantics { contentDescription = label }
            .pointerInput(first) {
                var base = Offset.Zero
                var total = Offset.Zero
                detectDragGestures(
                    onDragStart = {
                        current.beginHandleDrag()
                        val s = current
                        val t = s.text
                        val p = s.caret(first)
                        // The finger holds the knob, but the character under the caret's middle is what the user aims at.
                        base = if (t != null && p != null) handleGeometry(t, p, s.bounds(), true, 0f).middle else Offset.Zero
                        total = Offset.Zero
                    },
                    onDragEnd = { current.endHandleDrag() },
                    onDragCancel = { current.endHandleDrag() },
                    onDrag = { change, amount ->
                        change.consume()
                        total += amount
                        current.dragCaret(first, base + total)
                    },
                )
            },
    )
}
