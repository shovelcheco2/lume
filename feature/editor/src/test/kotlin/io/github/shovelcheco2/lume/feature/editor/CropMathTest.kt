package io.github.shovelcheco2.lume.feature.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.github.shovelcheco2.lume.core.media.edit.AspectRatio
import io.github.shovelcheco2.lume.core.media.edit.CropState
import io.github.shovelcheco2.lume.core.media.edit.EditGeometry
import io.github.shovelcheco2.lume.feature.editor.CropMath.withRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CropMathTest {

    private fun assertRect(expected: Rect, actual: Rect, tolerance: Float = 1e-4f) {
        assertEquals("left", expected.left, actual.left, tolerance)
        assertEquals("top", expected.top, actual.top, tolerance)
        assertEquals("right", expected.right, actual.right, tolerance)
        assertEquals("bottom", expected.bottom, actual.bottom, tolerance)
    }

    /**
     * The preview and the saved file must show the same pixels: every source point lands at the same place inside the
     * frame on screen as inside the exported image.
     */
    @Test
    fun previewAndExportMapTheSourceTheSameWay() {
        val recipes = listOf(
            CropState.None,
            CropState(left = 0.1f, top = 0.05f, right = 0.8f, bottom = 0.9f),
            CropState(straighten = 17f, quarterTurns = 1),
            CropState(vertical = 0.6f, horizontal = -0.4f, left = 0.2f, right = 0.9f, top = 0.1f, bottom = 0.7f),
            CropState(straighten = -31f, vertical = -1f, horizontal = 1f, quarterTurns = 3, flipHorizontal = true, left = 0.3f, bottom = 0.6f),
        )
        val width = 4032
        val height = 3024
        val points = listOf(0f to 0f, 4032f to 0f, 4032f to 3024f, 0f to 3024f, 2016f to 1512f, 900f to 2600f, 3500f to 400f)
        for (crop in recipes) {
            val plan = EditGeometry.plan(width, height, crop)
            val a = CropMath.canvasAspect(width.toFloat() / height, crop)
            val view = CropMath.fit(crop, a, 1080f, 2400f, 27f, 330f, 760f)
            // The editor lays the photo out at screen scale, far from the file's size.
            val shownW = 1034f
            val shownH = shownW * height / width
            val preview = CropMath.previewTransform(shownW, shownH, crop, view)
            val frame = view.frame(crop)
            for ((x, y) in points) {
                val (ex, ey) = plan.transform.map(x, y)
                val (px, py) = preview.map(x * shownW / width, y * shownH / height)
                // Export rounds the crop to whole pixels: allow one pixel of the output.
                assertEquals("$crop x at ($x, $y)", ex / plan.width, (px - frame.left) / frame.width, 1.5f / plan.width)
                assertEquals("$crop y at ($x, $y)", ey / plan.height, (py - frame.top) / frame.height, 1.5f / plan.height)
            }
            assertEquals("$crop proportions", plan.width.toFloat() / plan.height, frame.width / frame.height, 0.002f)
        }
    }

    @Test
    fun fitCentersOnScreenAndStaysClearOfTheControls() {
        val view = CropMath.fit(CropState.None, 1.5f, 1000f, 2000f, 0f, 300f, 400f)
        val frame = view.frame(CropState.None)
        assertEquals(1000f, frame.width, 1e-3f)
        assertEquals(1000f / 1.5f, frame.height, 1e-3f)
        assertEquals(1000f, frame.center.y, 1e-3f)
        val tall = CropMath.fit(CropState.None, 0.5f, 1000f, 2000f, 0f, 300f, 700f).frame(CropState.None)
        assertEquals(1000f, tall.height, 1e-3f)
        assertEquals(300f, tall.top, 1e-3f)
    }

    @Test
    fun freeResizeMovesOnlyTheDraggedSides() {
        val start = Rect(0.2f, 0.2f, 1.2f, 0.8f)
        assertRect(Rect(0.3f, 0.1f, 1.2f, 0.8f), CropMath.resize(start, CropHandle.TOP_LEFT, 0.1f, -0.1f, 1.5f, null, 0.05f))
        assertRect(Rect(0.2f, 0.2f, 1.5f, 0.8f), CropMath.resize(start, CropHandle.RIGHT, 1f, 0.3f, 1.5f, null, 0.05f))
        assertRect(Rect(0.2f, 0.2f, 1.2f, 0.25f), CropMath.resize(start, CropHandle.BOTTOM, 0f, -1f, 1.5f, null, 0.05f))
    }

    @Test
    fun lockedResizeKeepsTheRatioAndTheCanvas() {
        val start = Rect(0.25f, 0.25f, 0.75f, 0.75f)
        val corner = CropMath.resize(start, CropHandle.BOTTOM_RIGHT, 0.1f, 0.4f, 1f, 1f, 0.05f)
        assertEquals(corner.width, corner.height, 1e-5f)
        assertEquals(0.75f, corner.width, 1e-5f)
        assertEquals(0.25f, corner.left, 1e-5f)
        val edge = CropMath.resize(start, CropHandle.LEFT, -0.4f, 0f, 1f, 1f, 0.05f)
        assertEquals(edge.width, edge.height, 1e-5f)
        assert(edge.left >= 0f && edge.top >= 0f && edge.bottom <= 1f) { "$edge leaves the canvas" }
        assertEquals(0.75f, edge.right, 1e-5f)
        val wide = CropMath.resize(Rect(0f, 0f, 1.6f, 0.9f), CropHandle.TOP, 0f, 0.3f, 16f / 9f, 16f / 9f, 0.05f)
        assertEquals(16f / 9f, wide.width / wide.height, 1e-4f)
    }

    @Test
    fun panStopsAtTheCanvasEdge() {
        assertRect(Rect(0.5f, 0f, 1.5f, 0.5f), CropMath.pan(Rect(0.2f, 0.2f, 1.2f, 0.7f), 0.9f, -0.5f, 1.5f))
    }

    @Test
    fun pinchZoomsAboutTheFingersAndNeverPastTheCanvas() {
        val zoomed = CropMath.zoom(Rect(0f, 0f, 1f, 1f), Offset(0.5f, 0.5f), 2f, 1f, 0.05f)
        assertRect(Rect(0.25f, 0.25f, 0.75f, 0.75f), zoomed)
        assertRect(Rect(0f, 0f, 1f, 1f), CropMath.zoom(zoomed, Offset(0.5f, 0.5f), 0.1f, 1f, 0.05f))
        assertEquals(0.05f, CropMath.zoom(zoomed, Offset(0.5f, 0.5f), 100f, 1f, 0.05f).width, 1e-5f)
    }

    @Test
    fun ratiosFollowTheChoiceAndOrientation() {
        assertNull(CropMath.ratio(CropState(aspect = AspectRatio.FREEFORM), 1.5f, 0.5f))
        assertEquals(1f, CropMath.ratio(CropState(aspect = AspectRatio.SQUARE), 1.5f, 0.5f)!!, 0f)
        assertEquals(9f / 16f, CropMath.ratio(CropState(aspect = AspectRatio.R16_9), 1.5f, 0.5f)!!, 1e-6f)
        assertEquals(16f / 9f, CropMath.ratio(CropState(aspect = AspectRatio.R16_9, aspectLandscape = true), 1.5f, 0.5f)!!, 1e-6f)
        assertEquals(1.5f, CropMath.ratio(CropState(aspect = AspectRatio.ORIGINAL, aspectLandscape = true), 1.5f, 0.5f)!!, 1e-6f)
        assertEquals(0.5f, CropMath.ratio(CropState(aspect = AspectRatio.WALLPAPER), 1.5f, 0.5f)!!, 1e-6f)
        assert(CropMath.startsLandscape(AspectRatio.ORIGINAL, CropState.None, 1.5f))
        assert(!CropMath.startsLandscape(AspectRatio.WALLPAPER, CropState.None, 1.5f))
    }

    @Test
    fun pickingARatioTakesTheLargestFrameThatFits() {
        val square = CropMath.withRatio(Rect(0f, 0f, 1.5f, 1f), 1f, 1.5f)
        assertRect(Rect(0.25f, 0f, 1.25f, 1f), square)
        val crop = CropState().withRect(square, 1.5f)
        assertEquals(0.25f / 1.5f, crop.left, 1e-6f)
        assertEquals(1.25f / 1.5f, crop.right, 1e-6f)
    }

    @Test
    fun handlesAreFoundNearTheOutline() {
        val frame = Rect(100f, 100f, 500f, 400f)
        assertEquals(CropHandle.TOP_LEFT, CropMath.handleAt(frame, Offset(90f, 110f), 30f))
        assertEquals(CropHandle.RIGHT, CropMath.handleAt(frame, Offset(520f, 250f), 30f))
        assertEquals(CropHandle.BOTTOM, CropMath.handleAt(frame, Offset(300f, 395f), 30f))
        assertNull(CropMath.handleAt(frame, Offset(300f, 250f), 30f))
        assertNull(CropMath.handleAt(frame, Offset(600f, 250f), 30f))
    }
}
