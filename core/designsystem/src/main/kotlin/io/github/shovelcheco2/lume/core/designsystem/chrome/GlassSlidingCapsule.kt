/*
 * Selection pill behavior adapted from LiquidBottomTabs in AndroidLiquidGlass by Kyant
 * (https://github.com/Kyant0/AndroidLiquidGlass), licensed under the Apache License, Version 2.0.
 * See NOTICE at the repository root.
 */
package io.github.shovelcheco2.lume.core.designsystem.chrome

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastFirstOrNull
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassStyle
import io.github.shovelcheco2.lume.core.designsystem.glass.internal.DampedDragAnimation
import io.github.shovelcheco2.lume.core.designsystem.glass.internal.InteractiveHighlight
import io.github.shovelcheco2.lume.core.designsystem.glass.lumeGlass
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Glass capsule of equal-width slots with a selection pill that slides between them.
 * Tap a slot to select it; press and drag to pull the pill, which lifts into a glass drop while held.
 * [item] is drawn twice when [tintedOverlay] is set: plain, and with `highlighted = true` clipped to the pill.
 */
@Composable
internal fun GlassSlidingCapsule(
    count: Int,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    itemWidth: Dp,
    height: Dp,
    inset: Dp,
    pillFill: Color,
    surfaceTint: Color,
    backdrop: Backdrop,
    style: GlassStyle,
    tintedOverlay: Boolean,
    modifier: Modifier = Modifier,
    itemTags: List<String?>? = null,
    item: @Composable (index: Int, highlighted: Boolean) -> Unit,
) {
    val density = LocalDensity.current
    val itemWidthPx = with(density) { itemWidth.toPx() }
    val insetPx = with(density) { inset.toPx() }
    val pillHeight = height - inset * 2
    val scope = rememberCoroutineScope()
    val currentSelected by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)

    val drag = remember(scope, count) {
        DampedDragAnimation(
            animationScope = scope,
            initialValue = selectedIndex.toFloat(),
            valueRange = 0f..(count - 1).coerceAtLeast(0).toFloat(),
            initialScale = 1f,
            pressedScale = (height.value + 14f) / pillHeight.value,
        )
    }
    val highlight = remember(scope, drag) {
        InteractiveHighlight(scope) { size, _ ->
            Offset(insetPx + (drag.value + 0.5f) * itemWidthPx, size.height / 2f)
        }
    }

    LaunchedEffect(selectedIndex) {
        if (abs(drag.targetValue - selectedIndex) > 0.001f) drag.animateToValue(selectedIndex.toFloat())
    }

    val gesture = Modifier.pointerInput(count, itemWidthPx, insetPx) {
        fun indexAt(x: Float) = ((x - insetPx) / itemWidthPx).toInt().coerceIn(0, count - 1)
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val slop = viewConfiguration.touchSlop
            highlight.press(down.position)
            drag.press()
            var dragging = false
            var cancelled = false
            var upX = down.position.x
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.fastFirstOrNull { it.id == down.id }
                if (change == null) {
                    cancelled = true
                    break
                }
                if (change.changedToUpIgnoreConsumed()) {
                    upX = change.position.x
                    break
                }
                val delta = change.position - down.position
                if (!dragging) {
                    if (abs(delta.x) > slop && abs(delta.x) >= abs(delta.y)) {
                        dragging = true
                    } else if (abs(delta.y) > slop) {
                        cancelled = true
                        break
                    }
                }
                if (dragging) {
                    drag.updateValue((change.position.x - insetPx) / itemWidthPx - 0.5f)
                    highlight.move(change.position)
                    change.consume()
                }
            }
            highlight.release()
            when {
                cancelled -> drag.release()
                dragging -> {
                    val target = drag.targetValue.roundToInt().coerceIn(0, count - 1)
                    drag.animateToValue(target.toFloat(), withPress = false)
                    drag.release()
                    if (target != currentSelected) currentOnSelect(target)
                }
                else -> {
                    val target = indexAt(upX)
                    drag.release()
                    if (target != currentSelected) {
                        drag.animateToValue(target.toFloat())
                        currentOnSelect(target)
                    }
                }
            }
        }
    }

    val pillLeft = { insetPx + drag.value * itemWidthPx }
    val pillSpan = {
        val half = itemWidthPx * drag.scaleX / 2f
        val center = drag.value * itemWidthPx + itemWidthPx / 2f
        (center - half) to (center + half)
    }

    Box(
        modifier
            .lumeGlass(
                shape = { Capsule() },
                style = style,
                backdrop = backdrop,
                surfaceTint = surfaceTint,
                layerBlock = {
                    val scale = lerp(1f, 1f + 10.dp.toPx() / size.width, drag.pressProgress)
                    scaleX = scale
                    scaleY = scale
                },
            )
            .then(highlight.modifier)
            .then(gesture)
            .size(itemWidth * count + inset * 2, height)
            .selectableGroup(),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .drawBehind {
                    val alpha = 1f - drag.pressProgress
                    if (alpha > 0f) {
                        val h = size.height - insetPx * 2
                        drawRoundRect(
                            color = pillFill,
                            topLeft = Offset(pillLeft(), insetPx),
                            size = Size(itemWidthPx, h),
                            cornerRadius = CornerRadius(h / 2f),
                            alpha = alpha,
                        )
                    }
                },
        )
        Row(
            Modifier
                .padding(horizontal = inset)
                .fillMaxHeight()
                .drawWithContent {
                    if (tintedOverlay) {
                        val (left, right) = pillSpan()
                        clipRect(left = left, right = right, clipOp = ClipOp.Difference) {
                            this@drawWithContent.drawContent()
                        }
                    } else {
                        drawContent()
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(count) { i ->
                Box(
                    Modifier
                        .width(itemWidth)
                        .fillMaxHeight()
                        .then(itemTags?.getOrNull(i)?.let { Modifier.testTag(it) } ?: Modifier)
                        .semantics(mergeDescendants = true) {
                            role = Role.Tab
                            selected = i == selectedIndex
                            onClick { if (i != currentSelected) currentOnSelect(i); true }
                        },
                    contentAlignment = Alignment.Center,
                ) { item(i, false) }
            }
        }
        Box(
            Modifier
                .padding(vertical = inset)
                .graphicsLayer {
                    translationX = pillLeft()
                    alpha = drag.pressProgress
                    val velocity = drag.velocity / 10f
                    scaleX = drag.scaleX / (1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f))
                    scaleY = drag.scaleY * (1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f))
                }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { Capsule() },
                    effects = {
                        val p = drag.pressProgress
                        vibrancy()
                        blur(2.dp.toPx())
                        lens(10.dp.toPx() * p, 14.dp.toPx() * p, chromaticAberration = true)
                    },
                    highlight = { Highlight.Default.copy(alpha = drag.pressProgress) },
                    shadow = { Shadow(alpha = drag.pressProgress * 0.5f) },
                    innerShadow = { InnerShadow(radius = 8.dp * drag.pressProgress, alpha = drag.pressProgress) },
                    onDrawSurface = { drawRect(surfaceTint.copy(alpha = surfaceTint.alpha * 0.5f)) },
                )
                .size(itemWidth, pillHeight),
        )
        if (tintedOverlay) {
            Row(
                Modifier
                    .clearAndSetSemantics {}
                    .padding(horizontal = inset)
                    .fillMaxHeight()
                    .drawWithContent {
                        val (left, right) = pillSpan()
                        clipRect(left = left, right = right) {
                            this@drawWithContent.drawContent()
                        }
                    }
                    .height(height),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(count) { i ->
                    Box(
                        Modifier
                            .width(itemWidth)
                            .fillMaxHeight()
                            .graphicsLayer {
                                val s = lerp(1f, 1.12f, drag.pressProgress)
                                scaleX = s
                                scaleY = s
                            },
                        contentAlignment = Alignment.Center,
                    ) { item(i, true) }
                }
            }
        }
    }
}
