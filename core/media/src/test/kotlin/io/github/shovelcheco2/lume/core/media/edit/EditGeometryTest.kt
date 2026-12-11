package io.github.shovelcheco2.lume.core.media.edit

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.roundToInt

class EditGeometryTest {

    private fun assertPoint(expected: Pair<Float, Float>, actual: Pair<Float, Float>, tolerance: Float = 0.01f) {
        assertEquals(expected.first, actual.first, tolerance)
        assertEquals(expected.second, actual.second, tolerance)
    }

    @Test
    fun identityKeepsTheSourceAsIs() {
        val plan = EditGeometry.plan(400, 300, CropState.None)
        assertEquals(400, plan.width)
        assertEquals(300, plan.height)
        assertPoint(0f to 0f, plan.transform.map(0f, 0f))
        assertPoint(400f to 300f, plan.transform.map(400f, 300f))
    }

    @Test
    fun counterclockwiseTurnSwapsSidesAndMovesTopLeftToBottomLeft() {
        val plan = EditGeometry.plan(400, 300, CropState(quarterTurns = 1))
        assertEquals(300, plan.width)
        assertEquals(400, plan.height)
        assertPoint(0f to 400f, plan.transform.map(0f, 0f))
        assertPoint(300f to 0f, plan.transform.map(400f, 300f))
    }

    @Test
    fun halfTurnAndFlip() {
        val half = EditGeometry.plan(400, 300, CropState(quarterTurns = 2))
        assertPoint(400f to 300f, half.transform.map(0f, 0f))
        val flip = EditGeometry.plan(400, 300, CropState(flipHorizontal = true))
        assertPoint(400f to 0f, flip.transform.map(0f, 0f))
        assertPoint(0f to 300f, flip.transform.map(400f, 300f))
    }

    @Test
    fun cropRectIsInTurnedPixelsAndShiftsTheOrigin() {
        val crop = CropState(left = 0.25f, top = 0.5f, right = 0.75f, bottom = 1f, quarterTurns = 1)
        assertArrayEquals(intArrayOf(75, 200, 225, 400), EditGeometry.cropRect(300, 400, crop))
        val plan = EditGeometry.plan(400, 300, crop)
        assertEquals(150, plan.width)
        assertEquals(200, plan.height)
        // Source top-left lands on the turned bottom-left (0, 400), which is (-75, 200) in the crop.
        assertPoint(-75f to 200f, plan.transform.map(0f, 0f))
    }

    @Test
    fun cropRectNeverCollapses() {
        assertArrayEquals(intArrayOf(99, 0, 100, 1), EditGeometry.cropRect(100, 50, CropState(left = 1f, right = 1f, bottom = 0f)))
    }

    private fun covered(width: Int, height: Int, crop: CropState): Boolean {
        val (tw, th) = EditGeometry.turnedSize(width, height, crop.quarterTurns)
        val t = EditGeometry.canvas(width.toFloat(), height.toFloat(), crop)
        val quad = listOf(0f to 0f, width.toFloat() to 0f, width.toFloat() to height.toFloat(), 0f to height.toFloat())
            .map { (x, y) -> t.map(x, y) }
        val sign = run {
            val (ax, ay) = quad[0]; val (bx, by) = quad[1]; val (cx, cy) = quad[2]
            Math.signum((bx - ax) * (cy - ay) - (by - ay) * (cx - ax))
        }
        return listOf(0f to 0f, tw.toFloat() to 0f, tw.toFloat() to th.toFloat(), 0f to th.toFloat()).all { (px, py) ->
            quad.indices.all { i ->
                val (ax, ay) = quad[i]
                val (bx, by) = quad[(i + 1) % 4]
                sign * ((bx - ax) * (py - ay) - (by - ay) * (px - ax)) >= -0.05f
            }
        }
    }

    @Test
    fun straightenZoomsJustEnoughToCover() {
        for (deg in listOf(-45f, -10f, 3f, 30f)) {
            assert(covered(400, 300, CropState(straighten = deg))) { "straighten $deg leaves a gap" }
            val a = Math.toRadians(kotlin.math.abs(deg).toDouble())
            assertEquals((kotlin.math.cos(a) + kotlin.math.sin(a) * 4.0 / 3.0).toFloat(), EditGeometry.straightenFill(deg, 4f / 3f), 1e-4f)
        }
        assertEquals(1f, EditGeometry.straightenFill(0f, 1.5f), 0f)
    }

    @Test
    fun keystoneAndStraightenStillCover() {
        for (v in listOf(-1f, -0.3f, 0.6f, 1f)) for (h in listOf(-1f, 0f, 0.5f)) for (q in 0..1) {
            val crop = CropState(vertical = v, horizontal = h, straighten = 12f * v, quarterTurns = q)
            assert(covered(400, 300, crop)) { "$crop leaves a gap" }
        }
    }

    @Test
    fun keystoneIsProjectiveAndNarrowsTheTopForPositiveVertical() {
        val t = EditGeometry.canvas(400f, 300f, CropState(vertical = 1f))
        val topWidth = t.map(400f, 0f).first - t.map(0f, 0f).first
        val bottomWidth = t.map(400f, 300f).first - t.map(0f, 300f).first
        assert(topWidth < bottomWidth) { "top $topWidth, bottom $bottomWidth" }
        assert(!EditGeometry.plan(400, 300, CropState(vertical = 1f)).transform.isAffine)
    }

    private fun out(crop: CropState, x: Float, y: Float): Pair<Float, Float> {
        val plan = EditGeometry.plan(4000, 3000, crop)
        val (px, py) = plan.transform.map(x, y)
        return px / plan.width to py / plan.height
    }

    private fun assertSame(expected: CropState, actual: CropState) {
        fun CropState.rounded() = copy(
            left = (left * 1e4f).roundToInt() / 1e4f, top = (top * 1e4f).roundToInt() / 1e4f,
            right = (right * 1e4f).roundToInt() / 1e4f, bottom = (bottom * 1e4f).roundToInt() / 1e4f,
        )
        assertEquals(expected.rounded(), actual.rounded())
    }

    private val sample = listOf(0f to 0f, 4000f to 0f, 1000f to 2500f, 2000f to 1500f, 3700f to 2900f)

    @Test
    fun rotateButtonTurnsTheWholeResult() {
        val crop = CropState(left = 0.1f, top = 0.2f, right = 0.7f, bottom = 0.9f, straighten = 8f, vertical = 0.4f, horizontal = -0.25f, flipHorizontal = true)
        val turned = crop.rotatedCounterclockwise()
        for ((x, y) in sample) {
            val (u, v) = out(crop, x, y)
            // Counterclockwise: what was at (u, v) is now at (v, 1 - u).
            assertPoint(v to 1f - u, out(turned, x, y), 0.002f)
        }
        assertSame(crop, turned.rotatedCounterclockwise().rotatedCounterclockwise().rotatedCounterclockwise())
    }

    @Test
    fun flipButtonMirrorsTheWholeResult() {
        val crop = CropState(left = 0.1f, top = 0.2f, right = 0.7f, bottom = 0.9f, straighten = -14f, vertical = -0.5f, horizontal = 0.3f, quarterTurns = 1)
        val flipped = crop.mirrored()
        for ((x, y) in sample) {
            val (u, v) = out(crop, x, y)
            assertPoint(1f - u to v, out(flipped, x, y), 0.002f)
        }
        assertSame(crop, flipped.mirrored())
    }

    @Test
    fun decodeSizeCapsPixelsAndKeepsProportions() {
        assertEquals(4000 to 3000, EditGeometry.decodeSize(4000, 3000))
        val (w, h) = EditGeometry.decodeSize(16320, 12240)
        assert(w.toLong() * h <= EditGeometry.MAX_PIXELS)
        assertEquals(16320f / 12240f, w.toFloat() / h, 0.01f)
    }
}
