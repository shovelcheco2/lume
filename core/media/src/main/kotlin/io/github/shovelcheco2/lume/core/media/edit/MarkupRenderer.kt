package io.github.shovelcheco2.lume.core.media.edit

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

object MarkupRenderer {
    private const val PENCIL_ALPHA = 0.85f

    fun unit(width: Float, height: Float): Float = max(width, height)

    fun draw(canvas: Canvas, markup: Markup, width: Float, height: Float, skip: Int = -1) {
        if (markup.isEmpty) return
        val saved = canvas.save()
        canvas.clipRect(0f, 0f, width, height)
        markup.items.forEachIndexed { i, item ->
            if (i == skip) return@forEachIndexed
            when (item) {
                is MarkupStroke -> stroke(canvas, item, width, height)
                is MarkupShape -> shape(canvas, item, width, height)
                is MarkupText -> text(canvas, item, width, height)
            }
        }
        canvas.restoreToCount(saved)
    }

    fun strokePaint(tool: MarkupTool, color: Int, widthPx: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = widthPx
        strokeJoin = Paint.Join.ROUND
        strokeCap = if (tool == MarkupTool.HIGHLIGHTER) Paint.Cap.SQUARE else Paint.Cap.ROUND
        this.color = color
        when (tool) {
            // Multiplied into the photo, as ink on paper: whatever lies under the highlighter stays readable.
            MarkupTool.HIGHLIGHTER -> blendMode = BlendMode.MULTIPLY
            MarkupTool.PENCIL -> alpha = (Color.alpha(color) * PENCIL_ALPHA).toInt()
            else -> Unit
        }
    }

    /**
     * Quadratic curves through the midpoints of consecutive points, with the points as control points: the curve
     * stays smooth through the corners simplification leaves.
     */
    fun smoothPath(points: FloatArray, width: Float, height: Float): Path {
        val path = Path()
        val n = points.size / 2
        if (n == 0) return path
        path.moveTo(points[0] * width, points[1] * height)
        if (n == 1) {
            path.lineTo(points[0] * width + 0.01f, points[1] * height)
            return path
        }
        if (n == 2) {
            path.lineTo(points[2] * width, points[3] * height)
            return path
        }
        for (i in 1 until n - 1) {
            val cx = points[2 * i] * width
            val cy = points[2 * i + 1] * height
            val mx = (cx + points[2 * i + 2] * width) / 2f
            val my = (cy + points[2 * i + 3] * height) / 2f
            path.quadTo(cx, cy, mx, my)
        }
        path.lineTo(points[2 * n - 2] * width, points[2 * n - 1] * height)
        return path
    }

    fun stroke(canvas: Canvas, s: MarkupStroke, width: Float, height: Float) {
        canvas.drawPath(smoothPath(s.points, width, height), strokePaint(s.tool, s.color, s.width * unit(width, height)))
    }

    fun shape(canvas: Canvas, s: MarkupShape, width: Float, height: Float) {
        val w = s.width * unit(width, height)
        val paint = strokePaint(MarkupTool.PEN, s.color, w)
        val x0 = s.x0 * width
        val y0 = s.y0 * height
        val x1 = s.x1 * width
        val y1 = s.y1 * height
        when (s.kind) {
            ShapeKind.RECTANGLE -> canvas.drawRect(RectF(minOf(x0, x1), minOf(y0, y1), maxOf(x0, x1), maxOf(y0, y1)), paint)
            ShapeKind.ELLIPSE -> canvas.drawOval(RectF(minOf(x0, x1), minOf(y0, y1), maxOf(x0, x1), maxOf(y0, y1)), paint)
            ShapeKind.LINE -> canvas.drawLine(x0, y0, x1, y1, paint)
            ShapeKind.ARROW -> {
                val head = arrowHead(w)
                val angle = atan2(y1 - y0, x1 - x0)
                val len = hypot(x1 - x0, y1 - y0)
                // The shaft stops inside the head so its round cap does not poke through the tip.
                val shaft = (len - head * 0.6f).coerceAtLeast(0f)
                canvas.drawLine(x0, y0, x0 + cos(angle) * shaft, y0 + sin(angle) * shaft, paint)
                val path = Path().apply {
                    moveTo(x1, y1)
                    lineTo(x1 - cos(angle - 0.45f) * head, y1 - sin(angle - 0.45f) * head)
                    lineTo(x1 - cos(angle + 0.45f) * head, y1 - sin(angle + 0.45f) * head)
                    close()
                }
                canvas.drawPath(path, Paint(paint).apply { style = Paint.Style.FILL_AND_STROKE; strokeWidth = w * 0.5f })
            }
        }
    }

    fun arrowHead(strokePx: Float): Float = strokePx * 3.2f + 6f

    fun textPaint(color: Int, sizePx: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        this.color = color
        textSize = sizePx
        typeface = Typeface.SANS_SERIF
        textAlign = Paint.Align.CENTER
    }

    fun textBounds(t: MarkupText, width: Float, height: Float): RectF {
        val paint = textPaint(t.color, t.size * unit(width, height))
        val lines = t.text.split('\n')
        val lineHeight = paint.fontSpacing
        val widest = lines.maxOf { paint.measureText(it) }.coerceAtLeast(paint.textSize * 0.5f)
        val total = lineHeight * lines.size
        val cx = t.x * width
        val cy = t.y * height
        return RectF(cx - widest / 2f, cy - total / 2f, cx + widest / 2f, cy + total / 2f)
    }

    fun text(canvas: Canvas, t: MarkupText, width: Float, height: Float) {
        val paint = textPaint(t.color, t.size * unit(width, height))
        val box = textBounds(t, width, height)
        val lines = t.text.split('\n')
        val m = paint.fontMetrics
        var baseline = box.top - m.ascent + (paint.fontSpacing - (m.descent - m.ascent)) / 2f
        for (line in lines) {
            canvas.drawText(line, t.x * width, baseline, paint)
            baseline += paint.fontSpacing
        }
    }
}
