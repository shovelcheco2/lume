package io.github.shovelcheco2.lume.core.media.edit

import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class MarkupRenderTest {
    private val red = 0xFFFF0000.toInt()

    private fun white(w: Int, h: Int) = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }

    private fun reddish(c: Int) = Color.red(c) > 200 && Color.green(c) < 60 && Color.blue(c) < 60

    private fun redCentroid(b: Bitmap): Pair<Float, Float> {
        var sx = 0.0
        var sy = 0.0
        var n = 0
        for (y in 0 until b.height) for (x in 0 until b.width) if (reddish(b.getPixel(x, y))) {
            sx += x + 0.5; sy += y + 0.5; n++
        }
        assertTrue("no red drawn", n > 0)
        return (sx / n / b.width).toFloat() to (sy / n / b.height).toFloat()
    }

    @Test
    fun strokeLandsOnItsNormalizedSpot() {
        val stroke = MarkupStroke(MarkupTool.PEN, red, 0.02f, floatArrayOf(0.1f, 0.5f, 0.9f, 0.5f))
        val out = EditExporter.withMarkup(white(400, 200), Markup(listOf(stroke)))
        assertTrue(reddish(out.getPixel(200, 100)))
        // Width is 2% of the long side: 8 px, so 4 px either side of the line.
        assertTrue(reddish(out.getPixel(200, 97)))
        assertEquals(Color.WHITE, out.getPixel(200, 90))
        assertEquals(Color.WHITE, out.getPixel(20, 100))
    }

    @Test
    fun previewAndExportSizesMapTheSameMarkupToTheSameFractions() {
        val markup = Markup(
            listOf(
                MarkupStroke(MarkupTool.PEN, red, 0.01f, MarkupPath.simplify(floatArrayOf(0.2f, 0.3f, 0.4f, 0.7f, 0.55f, 0.35f, 0.7f, 0.6f), 0f)),
                MarkupShape(ShapeKind.RECTANGLE, red, 0.01f, 0.6f, 0.1f, 0.9f, 0.4f),
            ),
        )
        val small = EditExporter.withMarkup(white(240, 160), markup)
        val large = EditExporter.withMarkup(white(1500, 1000), markup)
        val (sx, sy) = redCentroid(small)
        val (lx, ly) = redCentroid(large)
        assertTrue("x $sx vs $lx", abs(sx - lx) < 0.01f)
        assertTrue("y $sy vs $ly", abs(sy - ly) < 0.01f)
    }

    @Test
    fun highlighterMultipliesIntoThePhoto() {
        val bitmap = white(100, 100)
        for (y in 50 until 100) for (x in 0 until 100) bitmap.setPixel(x, y, Color.BLACK)
        val stroke = MarkupStroke(MarkupTool.HIGHLIGHTER, 0xFFFFD60A.toInt(), 0.2f, floatArrayOf(0.5f, 0.1f, 0.5f, 0.9f))
        val out = EditExporter.withMarkup(bitmap, Markup(listOf(stroke)))
        val onWhite = out.getPixel(50, 25)
        assertTrue(Color.red(onWhite) > 240 && Color.blue(onWhite) < 40)
        assertEquals(Color.BLACK, out.getPixel(50, 75))
    }

    @Test
    fun textIsDrawnInsideItsBounds() {
        val t = MarkupText("Lume", Color.BLACK, 0.5f, 0.5f, 0.1f)
        val out = EditExporter.withMarkup(white(400, 300), Markup(listOf(t)))
        val box = MarkupRenderer.textBounds(t, 400f, 300f)
        var inside = 0
        var outside = 0
        for (y in 0 until 300) for (x in 0 until 400) if (Color.red(out.getPixel(x, y)) < 128) {
            if (box.contains(x + 0.5f, y + 0.5f)) inside++ else outside++
        }
        assertTrue(inside > 100)
        assertEquals(0, outside)
    }

    @Test
    fun emptyMarkupLeavesTheBitmapAlone() {
        val b = white(10, 10)
        assertTrue(EditExporter.withMarkup(b, Markup.Empty) === b)
    }
}
