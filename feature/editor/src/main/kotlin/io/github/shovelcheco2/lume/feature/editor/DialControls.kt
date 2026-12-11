package io.github.shovelcheco2.lume.feature.editor

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcon
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.launch

internal val DialSize = 50.dp
internal val DialSpacing = 71.dp
private val TickSpacing = 9.dp
private val TickHeight = 13.dp
private val MarkHeight = 28.dp
internal val RulerHeight = 32.dp

@Composable
internal fun SnapCarousel(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    spacing: Dp,
    itemSize: Dp,
    modifier: Modifier = Modifier,
    item: @Composable (index: Int, centered: Boolean) -> Unit,
) {
    val position = remember { Animatable(selected.toFloat()) }
    val scope = rememberCoroutineScope()
    val currentSelect by rememberUpdatedState(onSelect)
    LaunchedEffect(selected) {
        if (position.value.roundToInt() != selected && !position.isRunning) position.animateTo(selected.toFloat(), LumeMotion.smooth())
    }
    val spacingPx = with(LocalDensity.current) { spacing.toPx() }
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(itemSize)
            .pointerInput(count) {
                var flung = 0f
                detectHorizontalDragGestures(
                    onDragStart = { flung = 0f },
                    onDragEnd = {
                        val target = (position.value + flung.sign * 0.3f).roundToInt().coerceIn(0, count - 1)
                        currentSelect(target)
                        scope.launch { position.animateTo(target.toFloat(), LumeMotion.smooth()) }
                    },
                    onDragCancel = {
                        val target = position.value.roundToInt().coerceIn(0, count - 1)
                        scope.launch { position.animateTo(target.toFloat(), LumeMotion.smooth()) }
                    },
                ) { change, dx ->
                    change.consume()
                    flung = -dx
                    val next = (position.value - dx / spacingPx).coerceIn(-0.4f, count - 0.6f)
                    scope.launch { position.snapTo(next) }
                    val centered = next.roundToInt().coerceIn(0, count - 1)
                    if (centered != selected) currentSelect(centered)
                }
            },
    ) {
        val centerX = constraints.maxWidth / 2f
        val itemPx = with(LocalDensity.current) { itemSize.toPx() }
        val first = floor(position.value - centerX / spacingPx - 1).toInt().coerceAtLeast(0)
        val last = ceil(position.value + centerX / spacingPx + 1).toInt().coerceAtMost(count - 1)
        for (i in first..last) {
            Box(
                Modifier
                    .offset {
                        IntOffset((centerX + (i - position.value) * spacingPx - itemPx / 2).roundToInt(), 0)
                    }
                    .size(itemSize)
                    .semantics(mergeDescendants = true) {
                        role = Role.RadioButton
                        this.selected = i == selected
                        onClick {
                            currentSelect(i)
                            scope.launch { position.animateTo(i.toFloat(), LumeMotion.smooth()) }
                            true
                        }
                    }
                    .pointerInput(i) {
                        detectTapGestures {
                            currentSelect(i)
                            scope.launch { position.animateTo(i.toFloat(), LumeMotion.smooth()) }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) { item(i, i == selected) }
        }
    }
}

@Composable
internal fun DialCircle(dial: Dial, value: Float, showValue: Boolean) {
    val colors = LumeTheme.colors
    val ring = colors.gray2
    val idleFill = colors.gray4
    val positive = colors.yellow
    val negative = colors.label
    val fraction = if (value == 0f) 0f else abs(value) / if (value > 0) dial.max else -dial.min
    val description = stringResource(dial.label)
    Box(
        Modifier
            .size(DialSize)
            .semantics { contentDescription = description }
            .drawBehind {
                val stroke = 1.5.dp.toPx()
                val inset = stroke / 2
                if (dial.filledWhenIdle && value == 0f) {
                    drawCircle(idleFill)
                } else {
                    drawCircle(ring, radius = size.minDimension / 2 - inset, style = Stroke(stroke))
                }
                if (fraction > 0f) {
                    val arc = 2.dp.toPx()
                    drawArc(
                        color = if (value > 0) positive else negative,
                        startAngle = -90f,
                        sweepAngle = 360f * fraction * value.sign,
                        useCenter = false,
                        topLeft = Offset(arc / 2, arc / 2),
                        size = Size(size.width - arc, size.height - arc),
                        style = Stroke(arc, cap = StrokeCap.Round),
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (showValue) {
            BasicText(
                value.roundToInt().toString(),
                style = LumeTheme.typography.body.copy(
                    color = if (value > 0) positive else colors.label,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                ),
            )
        } else {
            DialGlyphView(dial.glyph, colors.label)
        }
    }
}

@Composable
private fun DialGlyphView(glyph: DialGlyph, tint: Color) {
    val colors = LumeTheme.colors
    when (glyph) {
        is DialGlyph.Vector -> LumeIcon(glyph.icon, contentDescription = null, tint = tint, size = 24.dp)
        DialGlyph.HueWheel -> Canvas(Modifier.size(20.dp)) {
            drawCircle(Brush.sweepGradient(hues(listOf(colors.red, colors.orange, colors.yellow, colors.green, colors.teal, colors.indigo, colors.purple, colors.pink))))
        }
        DialGlyph.HueStripes -> Canvas(Modifier.size(20.dp)) { stripes(hues(listOf(colors.red, colors.orange, colors.yellow, colors.green, colors.teal, colors.indigo, colors.purple, colors.pink))) }
    }
}

private fun hues(c: List<Color>): List<Color> = c + c.first()

private fun DrawScope.stripes(hues: List<Color>) {
    val n = 9
    val r = size.minDimension / 2
    val w = size.width / (n * 2 - 1)
    for (i in 0 until n) {
        val x = w * (2 * i + 0.5f)
        val dx = abs(x - r)
        if (dx >= r) continue
        val half = kotlin.math.sqrt(r * r - dx * dx)
        drawLine(hues[i % (hues.size - 1)], Offset(x, r - half), Offset(x, r + half), strokeWidth = w, cap = StrokeCap.Round)
    }
}

@Composable
internal fun DialRuler(
    value: Float,
    min: Float,
    max: Float,
    unitsPerTick: Float,
    majorEvery: Float,
    onDragStart: () -> Unit,
    onChange: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: String? = null,
) {
    val colors = LumeTheme.colors
    val haptics = LocalHapticFeedback.current
    val current by rememberUpdatedState(value)
    val currentStart by rememberUpdatedState(onDragStart)
    val currentEnd by rememberUpdatedState(onDragEnd)
    val change by rememberUpdatedState(onChange)
    val spacingPx = with(LocalDensity.current) { TickSpacing.toPx() }
    Canvas(
        modifier
            .fillMaxWidth()
            .height(RulerHeight)
            .then(
                if (enabled) {
                    Modifier.semantics {
                        if (label != null) contentDescription = label
                        progressBarRangeInfo = ProgressBarRangeInfo(value.coerceIn(min, max), min..max)
                        setProgress { target ->
                            currentStart()
                            change(target.coerceIn(min, max))
                            currentEnd()
                            true
                        }
                    }
                } else {
                    Modifier.clearAndSetSemantics {}
                },
            )
            .pointerInput(min, max, unitsPerTick, enabled) {
                if (!enabled) return@pointerInput
                var raw = 0f
                detectHorizontalDragGestures(
                    onDragStart = {
                        raw = current
                        onDragStart()
                    },
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragEnd,
                ) { c, dx ->
                    c.consume()
                    val before = raw
                    raw = (raw - dx / spacingPx * unitsPerTick).coerceIn(min, max)
                    val crossed = before != 0f && (raw == 0f || before.sign != raw.sign)
                    if (crossed) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    val shown = if (abs(raw) < unitsPerTick * 0.3f) 0f else raw
                    change(shown)
                }
            },
    ) {
        val cx = size.width / 2
        val bottom = size.height
        val tickW = 1.5.dp.toPx()
        val tickH = TickHeight.toPx()
        val fade = size.width * 0.14f
        val first = ceil(min / unitsPerTick).toInt()
        val last = floor(max / unitsPerTick).toInt()
        for (k in first..last) {
            val units = k * unitsPerTick
            val x = cx + (units - value) / unitsPerTick * spacingPx
            if (x < 0 || x > size.width) continue
            val edge = (min(x, size.width - x) / fade).coerceIn(0f, 1f)
            val major = abs(units % majorEvery) < 0.001f
            drawLine(
                color = (if (major) colors.label else colors.gray).copy(alpha = edge * if (major) 0.9f else 0.8f),
                start = Offset(x, bottom - tickH),
                end = Offset(x, bottom),
                strokeWidth = tickW,
            )
        }
        if (value != 0f) {
            val zx = cx - value / unitsPerTick * spacingPx
            if (zx in 0f..size.width) drawCircle(colors.gray, radius = 2.5.dp.toPx(), center = Offset(zx, bottom - tickH - 7.dp.toPx()))
        }
        drawLine(
            color = if (value != 0f) colors.yellow else colors.label,
            start = Offset(cx, bottom - MarkHeight.toPx()),
            end = Offset(cx, bottom),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}
