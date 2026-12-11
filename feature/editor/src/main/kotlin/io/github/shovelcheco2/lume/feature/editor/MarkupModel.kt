package io.github.shovelcheco2.lume.feature.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.github.shovelcheco2.lume.core.media.edit.Markup
import io.github.shovelcheco2.lume.core.media.edit.MarkupItem
import io.github.shovelcheco2.lume.core.media.edit.MarkupPath
import io.github.shovelcheco2.lume.core.media.edit.MarkupRenderer
import io.github.shovelcheco2.lume.core.media.edit.MarkupShape
import io.github.shovelcheco2.lume.core.media.edit.MarkupStroke
import io.github.shovelcheco2.lume.core.media.edit.MarkupText
import io.github.shovelcheco2.lume.core.media.edit.MarkupTool
import io.github.shovelcheco2.lume.core.media.edit.ShapeKind
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal enum class MarkupBrush(
    val tool: MarkupTool?,
    val widths: FloatArray,
    val defaultWidth: Int,
    val defaultColor: Int,
    val defaultOpacity: Float,
) {
    PEN(MarkupTool.PEN, floatArrayOf(0.002f, 0.0035f, 0.0055f, 0.008f, 0.012f), 2, BLACK, 1f),
    MONOLINE(MarkupTool.MONOLINE, floatArrayOf(0.001f, 0.0018f, 0.0028f, 0.004f, 0.006f), 1, BLACK, 1f),
    HIGHLIGHTER(MarkupTool.HIGHLIGHTER, floatArrayOf(0.012f, 0.018f, 0.026f, 0.036f, 0.05f), 2, YELLOW, 0.8f),
    ERASER(null, floatArrayOf(), 0, 0, 1f),
    PENCIL(MarkupTool.PENCIL, floatArrayOf(0.0015f, 0.0025f, 0.004f, 0.006f, 0.009f), 1, BLACK, 1f),
}

private const val BLACK = 0xFF000000.toInt()
private const val YELLOW = 0xFFFFD60A.toInt()

internal class MarkupInk(brush: MarkupBrush) {
    var rgb by mutableStateOf(brush.defaultColor or BLACK)
    var opacity by mutableStateOf(brush.defaultOpacity)
    var widthIndex by mutableStateOf(brush.defaultWidth)

    val color: Int get() = (rgb and 0xFFFFFF) or ((opacity.coerceIn(0f, 1f) * 255f + 0.5f).toInt() shl 24)
}

internal class MarkupUiState {
    var brush by mutableStateOf(MarkupBrush.PEN)
    val inks = MarkupBrush.entries.associateWith { MarkupInk(it) }

    var selected by mutableStateOf<Int?>(null)

    var editing by mutableStateOf<Int?>(null)

    var frame by mutableStateOf(Rect.Zero)

    val ink: MarkupInk get() = inks.getValue(if (brush == MarkupBrush.ERASER) MarkupBrush.PEN else brush)
}

internal object MarkupEditMath {
    fun bounds(item: MarkupItem, w: Float, h: Float): Rect = when (item) {
        is MarkupText -> MarkupRenderer.textBounds(item, w, h).let { Rect(it.left, it.top, it.right, it.bottom) }
        is MarkupShape -> Rect(min(item.x0, item.x1) * w, min(item.y0, item.y1) * h, max(item.x0, item.x1) * w, max(item.y0, item.y1) * h)
        is MarkupStroke -> {
            var l = Float.MAX_VALUE
            var t = Float.MAX_VALUE
            var r = -Float.MAX_VALUE
            var b = -Float.MAX_VALUE
            for (i in 0 until item.pointCount) {
                l = min(l, item.points[2 * i] * w); r = max(r, item.points[2 * i] * w)
                t = min(t, item.points[2 * i + 1] * h); b = max(b, item.points[2 * i + 1] * h)
            }
            Rect(l, t, r, b)
        }
    }

    fun objectAt(markup: Markup, p: Offset, w: Float, h: Float, slop: Float): Int? {
        for (i in markup.items.indices.reversed()) {
            val item = markup.items[i]
            val hit = when (item) {
                is MarkupText -> bounds(item, w, h).inflate(slop).contains(p)
                is MarkupShape -> when (item.kind) {
                    ShapeKind.LINE, ShapeKind.ARROW ->
                        MarkupPath.segmentDistance(p.x, p.y, item.x0 * w, item.y0 * h, item.x1 * w, item.y1 * h) <= slop + item.width * max(w, h)
                    else -> bounds(item, w, h).inflate(slop).contains(p)
                }
                is MarkupStroke -> false
            }
            if (hit) return i
        }
        return null
    }

    fun handles(item: MarkupItem, w: Float, h: Float): List<Offset> = when (item) {
        is MarkupShape -> when (item.kind) {
            ShapeKind.LINE, ShapeKind.ARROW -> listOf(Offset(item.x0 * w, item.y0 * h), Offset(item.x1 * w, item.y1 * h))
            else -> listOf(
                Offset(item.x0 * w, item.y0 * h), Offset(item.x1 * w, item.y0 * h),
                Offset(item.x1 * w, item.y1 * h), Offset(item.x0 * w, item.y1 * h),
            )
        }
        is MarkupText -> bounds(item, w, h).let { listOf(Offset(it.left, it.center.y), Offset(it.right, it.center.y)) }
        is MarkupStroke -> emptyList()
    }

    fun handleAt(item: MarkupItem, p: Offset, w: Float, h: Float, reach: Float): Int? =
        handles(item, w, h).withIndex().minByOrNull { (it.value - p).getDistance() }
            ?.takeIf { (it.value - p).getDistance() <= reach }?.index

    fun dragHandle(start: MarkupItem, index: Int, p: Offset, w: Float, h: Float): MarkupItem {
        val x = p.x / w
        val y = p.y / h
        return when (start) {
            is MarkupShape -> when (start.kind) {
                ShapeKind.LINE, ShapeKind.ARROW ->
                    if (index == 0) start.copy(x0 = x, y0 = y) else start.copy(x1 = x, y1 = y)
                else -> when (index) {
                    0 -> start.copy(x0 = x, y0 = y)
                    1 -> start.copy(x1 = x, y0 = y)
                    2 -> start.copy(x1 = x, y1 = y)
                    else -> start.copy(x0 = x, y1 = y)
                }
            }
            is MarkupText -> {
                val box = bounds(start, w, h)
                val half = box.width / 2f
                if (half <= 0f) return start
                val reach = abs(p.x - box.center.x).coerceAtLeast(half * 0.15f)
                scaled(start, reach / half)
            }
            is MarkupStroke -> start
        }
    }

    fun scaled(item: MarkupItem, factor: Float): MarkupItem = when (item) {
        is MarkupText -> item.copy(size = (item.size * factor).coerceIn(MIN_TEXT, MAX_TEXT))
        is MarkupShape -> {
            val cx = (item.x0 + item.x1) / 2f
            val cy = (item.y0 + item.y1) / 2f
            item.copy(
                x0 = cx + (item.x0 - cx) * factor, y0 = cy + (item.y0 - cy) * factor,
                x1 = cx + (item.x1 - cx) * factor, y1 = cy + (item.y1 - cy) * factor,
            )
        }
        is MarkupStroke -> item
    }

    fun newShape(kind: ShapeKind, color: Int, w: Float, h: Float): MarkupShape {
        val side = min(w, h) / 3f
        val hx = side / 2f / w
        val hy = side / 2f / h
        val width = MarkupBrush.PEN.widths[MarkupBrush.PEN.defaultWidth]
        return when (kind) {
            ShapeKind.LINE, ShapeKind.ARROW -> MarkupShape(kind, color, width, 0.5f - hx, 0.5f + hy, 0.5f + hx, 0.5f - hy)
            else -> MarkupShape(kind, color, width, 0.5f - hx, 0.5f - hy, 0.5f + hx, 0.5f + hy)
        }
    }

    const val NEW_TEXT_SIZE = 0.045f
    private const val MIN_TEXT = 0.01f
    private const val MAX_TEXT = 0.4f
}
