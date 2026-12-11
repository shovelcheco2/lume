package io.github.shovelcheco2.lume.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.shapes.Capsule
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.components.internal.liquidThumb
import io.github.shovelcheco2.lume.core.designsystem.glass.LocalLumeBackdrop
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val SliderHeight = 28.dp
private val TrackThickness = 6.dp
private val ThumbWidth = 38.dp
private val ThumbHeight = 24.dp

@Composable
fun LumeSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    stateDescription: String? = null,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val colors = LumeTheme.colors
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val press = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentFinished by rememberUpdatedState(onValueChangeFinished)
    val shown = remember { Animatable(fraction) }
    LaunchedEffect(fraction) { if (dragFraction == null) shown.animateTo(fraction, LumeMotion.snappy()) }
    val trackBackdrop = rememberLayerBackdrop()
    val fill = colors.tint
    val track = colors.fill

    fun snap(f: Float): Float {
        if (steps <= 0) return f
        val n = steps + 1
        return (f * n).roundToInt().toFloat() / n
    }
    fun toValue(f: Float) = valueRange.start + snap(f) * span

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(SliderHeight)
            .semantics {
                if (stateDescription != null) this.stateDescription = stateDescription
                progressBarRangeInfo = ProgressBarRangeInfo(value, valueRange, steps)
                setProgress { target ->
                    currentOnChange(target.coerceIn(valueRange.start, valueRange.endInclusive))
                    currentFinished?.invoke()
                    true
                }
            }
            .pointerInput(valueRange, steps) {
                val thumbW = ThumbWidth.toPx()
                val travel = (size.width - thumbW).coerceAtLeast(1f)
                fun at(x: Float): Float {
                    val f = ((x - thumbW / 2) / travel).coerceIn(0f, 1f)
                    return if (isRtl) 1f - f else f
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    scope.launch { press.animateTo(1f, LumeMotion.snappy()) }
                    var f = at(down.position.x)
                    dragFraction = f
                    scope.launch { shown.snapTo(f) }
                    currentOnChange(toValue(f))
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()
                        f = at(change.position.x)
                        dragFraction = f
                        scope.launch { shown.snapTo(f) }
                        currentOnChange(toValue(f))
                    }
                    dragFraction = null
                    scope.launch { shown.animateTo(snap(f), LumeMotion.snappy()) }
                    scope.launch { press.animateTo(0f, LumeMotion.smooth()) }
                    currentFinished?.invoke()
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(SliderHeight)
                .layerBackdrop(trackBackdrop)
                .drawBehind {
                    val h = TrackThickness.toPx()
                    val top = (size.height - h) / 2
                    val r = CornerRadius(h / 2)
                    drawRoundRect(track, Offset(0f, top), Size(size.width, h), r)
                    val thumbW = ThumbWidth.toPx()
                    val end = thumbW / 2 + (size.width - thumbW) * shown.value
                    if (isRtl) {
                        drawRoundRect(fill, Offset(size.width - end, top), Size(end, h), r)
                    } else {
                        drawRoundRect(fill, Offset(0f, top), Size(end, h), r)
                    }
                },
        )
        Box(
            Modifier
                .graphicsLayer {
                    val travel = (constraints.maxWidth - ThumbWidth.toPx()).coerceAtLeast(0f)
                    val x = travel * shown.value
                    translationX = if (isRtl) -x else x
                }
                .liquidThumb(
                    screenBackdrop = LocalLumeBackdrop.current,
                    trackBackdrop = trackBackdrop,
                    pressProgress = { press.value.coerceIn(0f, 1f) },
                    scale = { 1f + 0.35f * press.value },
                )
                .clip(Capsule())
                .size(ThumbWidth, ThumbHeight),
        )
    }
}
