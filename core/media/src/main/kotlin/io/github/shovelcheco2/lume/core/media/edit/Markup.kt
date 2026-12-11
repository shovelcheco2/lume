package io.github.shovelcheco2.lume.core.media.edit

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Drawing on top of the edited photo. Positions are fractions of the final (cropped) frame, x across and y down;
 * widths and text sizes are fractions of the frame's longer side, so the same markup lands on the same spot of the
 * preview and of the saved file at any resolution. Items are drawn in list order, the last on top.
 */
class Markup(val items: List<MarkupItem>) {
    val isEmpty: Boolean get() = items.isEmpty()

    fun plus(item: MarkupItem) = Markup(items + item)
    fun replace(index: Int, item: MarkupItem) = Markup(items.toMutableList().also { it[index] = item })
    fun remove(index: Int) = Markup(items.filterIndexed { i, _ -> i != index })

    override fun equals(other: Any?) = other is Markup && items == other.items
    override fun hashCode() = items.hashCode()
    override fun toString() = "Markup(${items.size})"

    companion object {
        val Empty = Markup(emptyList())
    }
}

enum class MarkupTool(val key: String) {
    PEN("p"),
    MONOLINE("m"),
    HIGHLIGHTER("h"),
    PENCIL("c"),
    ;

    companion object {
        fun ofKey(key: String) = entries.firstOrNull { it.key == key }
    }
}

enum class ShapeKind(val key: String) {
    RECTANGLE("r"),
    ELLIPSE("e"),
    LINE("l"),
    ARROW("a"),
    ;

    companion object {
        fun ofKey(key: String) = entries.firstOrNull { it.key == key }
    }
}

sealed interface MarkupItem {
    val color: Int
    fun withColor(color: Int): MarkupItem
    fun moved(dx: Float, dy: Float): MarkupItem
}

class MarkupStroke(val tool: MarkupTool, override val color: Int, val width: Float, val points: FloatArray) : MarkupItem {
    val pointCount: Int get() = points.size / 2

    override fun withColor(color: Int) = MarkupStroke(tool, color, width, points)
    override fun moved(dx: Float, dy: Float) =
        MarkupStroke(tool, color, width, FloatArray(points.size) { i -> points[i] + if (i % 2 == 0) dx else dy })

    override fun equals(other: Any?) = other is MarkupStroke && tool == other.tool && color == other.color &&
        width == other.width && points.contentEquals(other.points)

    override fun hashCode() = ((tool.hashCode() * 31 + color) * 31 + width.hashCode()) * 31 + points.contentHashCode()
    override fun toString() = "MarkupStroke($tool, ${pointCount}pt)"
}

data class MarkupShape(
    val kind: ShapeKind,
    override val color: Int,
    val width: Float,
    val x0: Float,
    val y0: Float,
    val x1: Float,
    val y1: Float,
) : MarkupItem {
    override fun withColor(color: Int) = copy(color = color)
    override fun moved(dx: Float, dy: Float) = copy(x0 = x0 + dx, y0 = y0 + dy, x1 = x1 + dx, y1 = y1 + dy)
}

data class MarkupText(
    val text: String,
    override val color: Int,
    val x: Float,
    val y: Float,
    val size: Float,
) : MarkupItem {
    override fun withColor(color: Int) = copy(color = color)
    override fun moved(dx: Float, dy: Float) = copy(x = x + dx, y = y + dy)
}

object MarkupPath {
    const val GRID = 10_000

    fun quantize(v: Float): Float = (v * GRID).roundToInt().toFloat() / GRID

    /**
     * Ramer–Douglas–Peucker on (x, y) pairs with [tolerance] in frame fractions, then snapped to [GRID]: drops the
     * dense input of a finger while keeping every bend the quadratic smoothing needs.
     */
    fun simplify(points: FloatArray, tolerance: Float): FloatArray {
        val n = points.size / 2
        if (n <= 2) return FloatArray(points.size) { quantize(points[it]) }
        val keep = BooleanArray(n)
        keep[0] = true
        keep[n - 1] = true
        val stack = ArrayDeque<Pair<Int, Int>>()
        stack.addLast(0 to n - 1)
        while (stack.isNotEmpty()) {
            val (a, b) = stack.removeLast()
            var worst = -1f
            var at = -1
            for (i in a + 1 until b) {
                val d = segmentDistance(points[2 * i], points[2 * i + 1], points[2 * a], points[2 * a + 1], points[2 * b], points[2 * b + 1])
                if (d > worst) {
                    worst = d
                    at = i
                }
            }
            if (at >= 0 && worst > tolerance) {
                keep[at] = true
                stack.addLast(a to at)
                stack.addLast(at to b)
            }
        }
        val out = ArrayList<Float>(n)
        for (i in 0 until n) if (keep[i]) {
            out += quantize(points[2 * i])
            out += quantize(points[2 * i + 1])
        }
        return out.toFloatArray()
    }

    fun segmentDistance(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = bx - ax
        val dy = by - ay
        val len = dx * dx + dy * dy
        val t = if (len == 0f) 0f else (((px - ax) * dx + (py - ay) * dy) / len).coerceIn(0f, 1f)
        return hypot(px - (ax + t * dx), py - (ay + t * dy))
    }

    fun touches(stroke: MarkupStroke, x: Float, y: Float, reach: Float, w: Float, h: Float): Boolean {
        val p = stroke.points
        val r = reach + stroke.width * max(w, h) / 2f
        if (stroke.pointCount == 1) return hypot(p[0] * w - x, p[1] * h - y) <= r
        for (i in 0 until stroke.pointCount - 1) {
            val d = segmentDistance(x, y, p[2 * i] * w, p[2 * i + 1] * h, p[2 * i + 2] * w, p[2 * i + 3] * h)
            if (d <= r) return true
        }
        return false
    }

    fun isDot(points: FloatArray, w: Float, h: Float, slop: Float): Boolean {
        for (i in 1 until points.size / 2) {
            if (abs(points[2 * i] - points[0]) * w > slop || abs(points[2 * i + 1] - points[1]) * h > slop) return false
        }
        return true
    }
}
