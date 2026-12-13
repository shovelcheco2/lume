package io.github.shovelcheco2.lume.feature.viewer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.github.shovelcheco2.lume.core.media.livetext.LiveChar
import io.github.shovelcheco2.lume.core.media.livetext.LiveText
import io.github.shovelcheco2.lume.core.media.livetext.LiveWord
import io.github.shovelcheco2.lume.core.media.livetext.NormPoint
import io.github.shovelcheco2.lume.core.media.livetext.Quad
import io.github.shovelcheco2.lume.core.media.livetext.TextPos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private fun box(l: Float, t: Float, r: Float, b: Float) = Quad(NormPoint(l, t), NormPoint(r, t), NormPoint(r, b), NormPoint(l, b))

/** One line of words 0.1 apart, each character an even slice of its word. */
internal fun textOf(line: String): LiveText {
    val words = line.split(' ').mapIndexed { i, w ->
        val left = 0.05f + i * 0.2f
        val right = left + 0.04f * w.length
        val chars = w.mapIndexed { c, ch -> LiveChar(ch.toString(), box(left + 0.04f * c, 0.4f, left + 0.04f * (c + 1), 0.5f)) }
        LiveWord(w, 0, 0, box(left, 0.4f, right, 0.5f), chars)
    }
    return LiveText(1000, 1000, words)
}

class LiveTextGeometryTest {
    private val bounds = Rect(100f, 200f, 500f, 600f)

    @Test
    fun normalizedPointsLandInTheDisplayedImage() {
        assertEquals(Offset(100f, 200f), NormPoint(0f, 0f).toScreen(bounds))
        assertEquals(Offset(500f, 600f), NormPoint(1f, 1f).toScreen(bounds))
        assertEquals(Offset(300f, 300f), NormPoint(0.5f, 0.25f).toScreen(bounds))
    }

    @Test
    fun zoomAndPanMoveTheTextWithTheImage() {
        val quad = box(0.25f, 0.25f, 0.5f, 0.5f)
        val before = quad.toScreen(bounds)
        // Zoom 2x around the image's top left corner, then pan 30 px left.
        val zoomed = Rect(bounds.left - 30f, bounds.top, bounds.left - 30f + bounds.width * 2, bounds.top + bounds.height * 2)
        val after = quad.toScreen(zoomed)
        assertEquals(Offset(before[0].x * 2 - 100f - 30f, before[0].y * 2 - 200f), after[0])
        assertEquals(zoomed.width * 0.25f, after[2].x - after[0].x, 0.001f)
    }

    @Test
    fun touchesMapBackToTheSameNormalizedPoint() {
        val zoomed = Rect(-250f, -100f, 750f, 900f)
        val n = Offset(130f, 300f).toNormalized(zoomed)!!
        assertEquals(Offset(130f, 300f), n.toScreen(zoomed))
        assertNull(Offset(1f, 1f).toNormalized(Rect.Zero))
    }

    @Test
    fun hitSlopFollowsZoom() {
        val text = textOf("banana")
        assertEquals(10f * 1000f / 400f, screenSlopToImagePx(10f, bounds, text), 0.001f)
        // Twice the zoom, half the image pixels for the same finger slop.
        assertEquals(10f * 1000f / 800f, screenSlopToImagePx(10f, Rect(0f, 0f, 800f, 800f), text), 0.001f)
    }

    @Test
    fun longPressHitsTheWordUnderTheFingerAtAnyZoom() {
        val text = textOf("one two")
        val state = LiveTextState().also { it.text = text }
        // "two" spans x 0.25..0.37, y 0.4..0.5 of the image.
        state.bounds = { bounds }
        assertTrue(state.startSelectionAt(Offset(100f + 0.3f * 400f, 200f + 0.45f * 400f), 0f))
        assertEquals("two", state.selectedText())
        state.clearSelection()
        assertFalse(state.startSelectionAt(Offset(110f, 590f), 4f))
        val zoomed = Rect(-700f, -900f, 900f, 700f)
        state.bounds = { zoomed }
        assertTrue(state.startSelectionAt(Offset(-700f + 0.1f * 1600f, -900f + 0.45f * 1600f), 0f))
        assertEquals("one", state.selectedText())
    }

    @Test
    fun draggingACaretPastTheOtherKeepsASelection() {
        val text = textOf("one two three")
        val state = LiveTextState().also { it.text = text; it.bounds = { Rect(0f, 0f, 1000f, 1000f) } }
        state.startSelectionAt(Offset(300f, 450f), 0f)
        assertEquals("two", state.selectedText())
        state.dragCaret(first = true, point = Offset(480f, 450f))
        assertNotNull(state.selection)
        assertTrue(state.isStartHandle(first = false) != state.isStartHandle(first = true))
        assertEquals(TextPos(1, 3), state.caret(false))
    }

    @Test
    fun highlightsCoverOnlyTheTypedPartOfAPrefixMatch() {
        val text = textOf("banana chips")
        val exact = findHighlights(text, "banana")
        assertEquals("banana", text.text(exact.single()))
        val prefix = findHighlights(text, "bana")
        assertEquals("bana", text.text(prefix.single()))
        assertTrue(findHighlights(text, "zzz").isEmpty())
        assertTrue(findHighlights(text, null).isEmpty())
    }

    @Test
    fun inflateGrowsAroundTheQuad() {
        val grown = inflate(box(0.25f, 0.25f, 0.5f, 0.5f).toScreen(bounds), 2f)
        val plain = box(0.25f, 0.25f, 0.5f, 0.5f).toScreen(bounds)
        assertEquals(plain[0].x - 2f, grown[0].x, 0.001f)
        assertEquals(plain[2].y + 2f, grown[2].y, 0.001f)
    }

    private val container = androidx.compose.ui.geometry.Size(400f, 800f)

    private fun origin(anchor: Rect, width: Float = 300f) =
        floatingOrigin(anchor, androidx.compose.ui.geometry.Size(width, 40f), container, gapAbove = 20f, gapBelow = 20f, margin = 8f, minTop = 100f)

    @Test
    fun menuSitsAboveTheSelectionCenteredOnIt() {
        val o = origin(Rect(150f, 400f, 250f, 420f))
        assertEquals(200f - 150f, o.x, 0.001f)
        assertEquals(400f - 20f - 40f, o.y, 0.001f)
    }

    @Test
    fun menuIsClampedInsideTheScreenHorizontally() {
        assertEquals(8f, origin(Rect(0f, 400f, 30f, 420f)).x, 0.001f)
        assertEquals(400f - 300f - 8f, origin(Rect(370f, 400f, 400f, 420f)).x, 0.001f)
        // Wider than the screen allows: it starts at the margin rather than leaving the screen on the left.
        assertEquals(8f, origin(Rect(190f, 400f, 210f, 420f), width = 420f).x, 0.001f)
    }

    @Test
    fun menuGoesBelowWhenThereIsNoRoomAbove() {
        val o = origin(Rect(150f, 120f, 250f, 140f))
        assertEquals(140f + 20f, o.y, 0.001f)
    }

    @Test
    fun menuStaysOnScreenWhenBelowDoesNotFitEither() {
        val o = origin(Rect(150f, 770f, 250f, 790f), width = 300f)
        assertTrue(o.y + 40f <= 800f - 8f)
        val top = origin(Rect(150f, 60f, 250f, 790f))
        assertTrue(top.y >= 8f)
    }

    @Test
    fun controlsAnchorToTheViewportBottomNotThePhoto() {
        val navigationBar = 24f
        // A landscape photo fitted in a portrait viewport ends well above the bottom: that must not matter.
        val photoBottom = 800f - 300f
        val withChrome = controlsBottomOffset(true, chromeHeight = 150f, navigationBar = navigationBar, gapAboveChrome = 8f, cornerMargin = 12f)
        assertEquals(158f, withChrome, 0.001f)
        assertTrue(800f - withChrome > photoBottom)
        val hidden = controlsBottomOffset(false, chromeHeight = 150f, navigationBar = navigationBar, gapAboveChrome = 8f, cornerMargin = 12f)
        assertEquals(36f, hidden, 0.001f)
    }

    @Test
    fun menuHidesAfterABigPinchAndComesBackOnATapOnTheSelection() {
        val text = textOf("one two")
        var current = bounds
        val state = LiveTextState().also { it.text = text; it.bounds = { current } }
        state.startSelectionAt(Offset(100f + 0.3f * 400f, 200f + 0.45f * 400f), 0f)
        assertTrue(state.menuVisible)
        // Small jitter keeps it, a real zoom hides it while the selection stays.
        state.onScale(bounds.width * 1.1f)
        assertTrue(state.menuVisible)
        current = Rect(-200f, -100f, 1000f, 1100f)
        state.onScale(current.width)
        assertFalse(state.menuVisible)
        assertTrue(state.hasSelection)
        // A tap on the selected text reshows it; another tap hides it again.
        val on = Offset(current.left + 0.3f * current.width, current.top + 0.45f * current.height)
        assertTrue(state.tapSelection(on, 0f))
        assertTrue(state.menuVisible)
        state.onScale(current.width * 1.1f)
        assertTrue(state.menuVisible)
        assertTrue(state.tapSelection(on, 0f))
        assertFalse(state.menuVisible)
        assertTrue(state.tapSelection(on, 0f))
        assertTrue(state.menuVisible)
        // A tap elsewhere clears the selection.
        assertTrue(state.tapSelection(Offset(current.left + 1f, current.top + 1f), 0f))
        assertFalse(state.hasSelection)
        assertFalse(state.tapSelection(on, 0f))
    }

    @Test
    fun menuHidesWhileAHandleMovesAndReturnsWhenItIsReleased() {
        val state = LiveTextState().also { it.text = textOf("one two"); it.bounds = { bounds } }
        state.startSelectionAt(Offset(100f + 0.3f * 400f, 200f + 0.45f * 400f), 0f)
        state.beginHandleDrag()
        assertFalse(state.menuVisible)
        state.endHandleDrag()
        assertTrue(state.menuVisible)
    }
}
