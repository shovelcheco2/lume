package io.github.shovelcheco2.lume.feature.editor

import androidx.compose.ui.geometry.Offset
import io.github.shovelcheco2.lume.core.media.edit.Markup
import io.github.shovelcheco2.lume.core.media.edit.MarkupShape
import io.github.shovelcheco2.lume.core.media.edit.MarkupStroke
import io.github.shovelcheco2.lume.core.media.edit.MarkupTool
import io.github.shovelcheco2.lume.core.media.edit.ShapeKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MarkupEditMathTest {
    private val w = 1000f
    private val h = 500f
    private val rect = MarkupShape(ShapeKind.RECTANGLE, 0, 0.005f, 0.2f, 0.2f, 0.4f, 0.6f)
    private val line = MarkupShape(ShapeKind.LINE, 0, 0.005f, 0.6f, 0.2f, 0.9f, 0.8f)
    private val stroke = MarkupStroke(MarkupTool.PEN, 0, 0.005f, floatArrayOf(0.1f, 0.1f, 0.9f, 0.9f))

    @Test
    fun topmostObjectWinsAndStrokesAreNotObjects() {
        val m = Markup(listOf(rect, line, stroke, rect.moved(0.05f, 0f)))
        assertEquals(3, MarkupEditMath.objectAt(m, Offset(260f, 200f), w, h, 10f))
        assertEquals(1, MarkupEditMath.objectAt(m, Offset(750f, 250f), w, h, 10f))
        assertNull(MarkupEditMath.objectAt(m, Offset(100f, 50f), w, h, 10f))
    }

    @Test
    fun cornerHandleMovesOnlyItsCorner() {
        assertEquals(Offset(400f, 100f), MarkupEditMath.handles(rect, w, h)[1])
        assertEquals(1, MarkupEditMath.handleAt(rect, Offset(405f, 95f), w, h, 20f))
        val moved = MarkupEditMath.dragHandle(rect, 1, Offset(500f, 50f), w, h) as MarkupShape
        assertEquals(rect.copy(x1 = 0.5f, y0 = 0.1f), moved)
    }

    @Test
    fun lineEndsFollowTheirHandle() {
        val moved = MarkupEditMath.dragHandle(line, 0, Offset(100f, 400f), w, h) as MarkupShape
        assertEquals(line.copy(x0 = 0.1f, y0 = 0.8f), moved)
    }

    @Test
    fun pinchScalesAboutTheCenter() {
        val s = MarkupEditMath.scaled(rect, 2f) as MarkupShape
        assertEquals(0.1f, s.x0, 1e-6f)
        assertEquals(0.5f, s.x1, 1e-6f)
        assertEquals(0.0f, s.y0, 1e-6f)
        assertEquals(0.8f, s.y1, 1e-6f)
    }

    @Test
    fun newShapeIsCenteredAndSquareOnScreen() {
        val s = MarkupEditMath.newShape(ShapeKind.RECTANGLE, 0, w, h)
        assertEquals((s.x1 - s.x0) * w, (s.y1 - s.y0) * h, 0.01f)
        assertEquals(0.5f, (s.x0 + s.x1) / 2f, 1e-6f)
    }
}
