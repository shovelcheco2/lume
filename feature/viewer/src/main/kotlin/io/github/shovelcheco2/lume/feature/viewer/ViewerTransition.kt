package io.github.shovelcheco2.lume.feature.viewer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.lerp
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max

enum class ViewerPhase { Opening, Open, Dragging, Closing }

/**
 * Where the current item is drawn while it flies between its grid cell and full screen, and how opaque the viewer
 * background is. [target] is the rectangle (viewer coordinates) the image fills, cropped to it the way a grid cell
 * crops; null means the natural full-screen fit. Animations write these values every frame and the page reads them
 * in its graphics layer, so the flight never recomposes.
 */
@Stable
internal class ViewerTransition(private val scope: CoroutineScope) {
    var phase by mutableStateOf(ViewerPhase.Opening)
        private set
    var target by mutableStateOf<Rect?>(null)
        private set
    var backdrop by mutableFloatStateOf(0f)
        private set
    // Hidden until the first animation frame places the item over its cell.
    var contentAlpha by mutableFloatStateOf(0f)
        private set

    var fit: Rect = Rect.Zero

    private val progress = Animatable(0f)
    private var job: Job? = null
    private var drag = Offset.Zero
    private var dragScale = 1f
    private var viewerHeight = 1f

    val isOpen: Boolean get() = phase == ViewerPhase.Open
    val interactive: Boolean get() = phase == ViewerPhase.Open || phase == ViewerPhase.Dragging

    fun open(from: Rect?, fit: Rect, spec: AnimationSpec<Float> = LumeMotion.smooth()) {
        this.fit = fit
        phase = ViewerPhase.Opening
        job?.cancel()
        job = scope.launch {
            progress.snapTo(0f)
            progress.animateTo(1f, spec) {
                val t = value
                target = if (from != null) lerp(from, fit, t) else fit.scaleAround(lerp(0.9f, 1f, t))
                contentAlpha = if (from == null) t.coerceIn(0f, 1f) else 1f
                backdrop = t.coerceIn(0f, 1f)
            }
            settleOpen()
        }
    }

    private fun settleOpen() {
        target = null
        backdrop = 1f
        contentAlpha = 1f
        phase = ViewerPhase.Open
    }

    fun startDrag(height: Float) {
        job?.cancel()
        viewerHeight = height.coerceAtLeast(1f)
        drag = Offset.Zero
        dragScale = 1f
        phase = ViewerPhase.Dragging
    }

    fun dragBy(delta: Offset) {
        if (phase != ViewerPhase.Dragging) return
        drag += delta
        val down = (drag.y / viewerHeight).coerceIn(0f, 1f)
        dragScale = lerp(1f, 0.5f, down)
        target = fit.scaleAround(dragScale).translate(drag)
        backdrop = 1f - (drag.y / (viewerHeight * 0.35f)).coerceIn(0f, 1f)
    }

    fun backProgress(fraction: Float, edgeShift: Float) {
        if (phase != ViewerPhase.Dragging) return
        dragScale = lerp(1f, 0.86f, fraction)
        target = fit.scaleAround(dragScale).translate(Offset(edgeShift * fraction, 0f))
        backdrop = 1f - 0.2f * fraction
    }

    fun shouldClose(velocityY: Float, threshold: Float): Boolean =
        drag.y > threshold || (velocityY > 1200f && drag.y > 0f)

    fun cancelDrag() {
        val from = target ?: fit
        val fromBackdrop = backdrop
        job?.cancel()
        job = scope.launch {
            progress.snapTo(0f)
            progress.animateTo(1f, LumeMotion.bouncy()) {
                target = lerp(from, fit, value)
                backdrop = lerp(fromBackdrop, 1f, value.coerceIn(0f, 1f))
            }
            settleOpen()
        }
    }

    fun close(to: Rect?, onClosed: () -> Unit) {
        if (phase == ViewerPhase.Closing) return
        val from = target ?: fit
        val fromBackdrop = backdrop
        phase = ViewerPhase.Closing
        job?.cancel()
        job = scope.launch {
            progress.snapTo(0f)
            progress.animateTo(1f, if (to != null) LumeMotion.smooth() else LumeMotion.snappy()) {
                val t = value
                target = if (to != null) lerp(from, to, t) else lerp(from, from.scaleAround(0.9f), t)
                if (to == null) contentAlpha = 1f - t.coerceIn(0f, 1f)
                backdrop = lerp(fromBackdrop, 0f, t.coerceIn(0f, 1f))
            }
            onClosed()
        }
    }
}

internal fun Rect.scaleAround(scale: Float): Rect {
    val c = center
    return Rect(c.x - width * scale / 2f, c.y - height * scale / 2f, c.x + width * scale / 2f, c.y + height * scale / 2f)
}

internal fun fitRect(size: Size, aspect: Float): Rect {
    if (size.width <= 0f || size.height <= 0f) return Rect.Zero
    if (aspect <= 0f || aspect.isNaN()) return Rect(Offset.Zero, size)
    val w: Float
    val h: Float
    if (size.width / size.height > aspect) {
        h = size.height
        w = h * aspect
    } else {
        w = size.width
        h = w / aspect
    }
    return Rect(Offset((size.width - w) / 2f, (size.height - h) / 2f), Size(w, h))
}

/**
 * Maps the page's natural fit rectangle onto [target]: scales so the image covers [target], centers it there, and
 * clips to it. Applied as a layer on the whole page, so the flight reuses whatever the page already shows.
 */
internal fun GraphicsLayerScope.applyFlight(fit: Rect, target: Rect?) {
    if (target == null || fit.width <= 0f || fit.height <= 0f) {
        scaleX = 1f
        scaleY = 1f
        translationX = 0f
        translationY = 0f
        clip = false
        return
    }
    val s = max(target.width / fit.width, target.height / fit.height)
    transformOrigin = TransformOrigin(0f, 0f)
    scaleX = s
    scaleY = s
    translationX = target.center.x - s * fit.center.x
    translationY = target.center.y - s * fit.center.y
    val local = Rect(
        fit.center.x - target.width / s / 2f,
        fit.center.y - target.height / s / 2f,
        fit.center.x + target.width / s / 2f,
        fit.center.y + target.height / s / 2f,
    )
    shape = RectShape(local)
    clip = true
}

private class RectShape(private val rect: Rect) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = Outline.Rectangle(rect)
}

/**
 * Vertical drags that start on an unzoomed page: down closes the viewer, up opens Info. Watches the initial pass so it
 * can claim the gesture before the pager or the zoomable see it, and only once the drag is clearly vertical; horizontal
 * drags and pinches are left alone.
 */
internal fun Modifier.verticalDismiss(
    enabled: () -> Boolean,
    touchSlop: Float,
    onStart: (down: Boolean) -> Boolean,
    onDrag: (Offset) -> Unit,
    onEnd: (velocityY: Float) -> Unit,
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (!enabled()) return@awaitEachGesture
        val tracker = VelocityTracker()
        tracker.addPosition(first.uptimeMillis, first.position)
        var total = Offset.Zero
        var claimed = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (!claimed && event.changes.count { it.pressed } > 1) return@awaitEachGesture
            val change = event.changes.firstOrNull { it.id == first.id } ?: break
            if (!change.pressed) {
                if (claimed) {
                    change.consume()
                    onEnd(tracker.calculateVelocity().y)
                }
                break
            }
            tracker.addPosition(change.uptimeMillis, change.position)
            val delta = change.positionChange()
            if (!claimed) {
                if (change.isConsumed) return@awaitEachGesture
                total += delta
                if (total.getDistance() < touchSlop) continue
                if (abs(total.y) < abs(total.x) * 1.4f) return@awaitEachGesture
                if (!onStart(total.y > 0f)) return@awaitEachGesture
                claimed = true
                change.consume()
            } else {
                change.consume()
                onDrag(delta)
            }
        }
    }
}
