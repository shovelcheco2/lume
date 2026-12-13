package io.github.shovelcheco2.lume.feature.viewer

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.github.shovelcheco2.lume.core.media.livetext.LiveText
import io.github.shovelcheco2.lume.core.media.livetext.LiveTextMatcher
import io.github.shovelcheco2.lume.core.media.livetext.TextPos
import io.github.shovelcheco2.lume.core.media.livetext.TextSelection
import kotlin.math.abs

/** How far the zoom may change before the selection menu steps aside; smaller jitter from a pinch is ignored. */
internal const val MenuHideScaleChange = 0.25f

/**
 * Where the search text sits in a photo: whole words first, then, because the search matches by prefix while typing,
 * the last word as a prefix. Empty when the text is not in the photo.
 */
internal fun findHighlights(text: LiveText, query: String?): List<TextSelection> {
    if (query.isNullOrBlank()) return emptyList()
    return LiveTextMatcher.matchSelections(text, query, prefixLast = false)
        .ifEmpty { LiveTextMatcher.matchSelections(text, query, prefixLast = true) }
}

/** Live Text of the photo on screen: the recognized text, the search highlight, the Live Text mode and the selection. */
@Stable
internal class LiveTextState {
    var text by mutableStateOf<LiveText?>(null)
    var highlights by mutableStateOf<List<TextSelection>>(emptyList())
    var highlightsShown by mutableStateOf(false)
    var mode by mutableStateOf(false)

    // Two carets rather than a start and an end: dragging one past the other must keep following the same finger.
    var caretA by mutableStateOf<TextPos?>(null)
        private set
    var caretB by mutableStateOf<TextPos?>(null)
        private set

    /** Where the photo is drawn right now, in the page's coordinates; set by the page from the zoomable state. */
    var bounds: () -> Rect = { Rect.Zero }

    val selection: TextSelection?
        get() {
            val a = caretA ?: return null
            val b = caretB ?: return null
            return TextSelection.of(a, b)
        }

    val hasSelection: Boolean get() = selection?.isEmpty == false

    private var menuShown by mutableStateOf(true)
    private var handleDragging by mutableStateOf(false)
    private var menuScale = 0f

    /** The floating menu follows the selection, except while a handle moves or after a big pinch until the next tap. */
    val menuVisible: Boolean get() = hasSelection && menuShown && !handleDragging

    /** Rebases the pinch threshold on the zoom the user sees now and brings the menu back. */
    private fun showMenu() {
        menuShown = true
        menuScale = bounds().width
    }

    /** [width] is the photo's displayed width: zoom changes it in proportion, so it stands in for the scale. */
    fun onScale(width: Float) {
        if (menuScale <= 0f) {
            menuScale = width
            return
        }
        if (menuShown && width > 0f && abs(width / menuScale - 1f) > MenuHideScaleChange) menuShown = false
    }

    fun beginHandleDrag() {
        handleDragging = true
    }

    fun endHandleDrag() {
        handleDragging = false
        showMenu()
    }

    /**
     * A tap with a selection: on the selected text it toggles the menu, anywhere else it clears the selection.
     * Returns false when there is no selection to deal with.
     */
    fun tapSelection(point: Offset, slopPx: Float): Boolean {
        if (caretA == null) return false
        val lt = text
        val sel = selection
        val inside = lt != null && sel != null && !sel.isEmpty &&
            lt.selectionQuads(sel).any { q -> boundingRect(q.toScreen(bounds()))?.inflate(slopPx)?.contains(point) == true }
        when {
            !inside -> clearSelection()
            menuVisible -> menuShown = false
            else -> showMenu()
        }
        return true
    }

    /** Pager and dismiss gestures stay out of the way while the text is being worked with. */
    val busy: Boolean get() = mode || caretA != null

    fun selectedText(): String = selection?.let { text?.text(it) }.orEmpty()

    fun allText(): String = text?.allText().orEmpty()

    fun startSelectionAt(point: Offset, slopPx: Float): Boolean {
        val lt = text ?: return false
        val b = bounds()
        val n = point.toNormalized(b) ?: return false
        val word = lt.wordAt(n.x, n.y, screenSlopToImagePx(slopPx, b, lt)) ?: return false
        val s = lt.wordSelection(word)
        caretA = s.start
        caretB = s.end
        showMenu()
        return true
    }

    fun selectAll() {
        val lt = text ?: return
        val s = lt.all()
        caretA = s.start
        caretB = s.end
        showMenu()
    }

    fun clearSelection() {
        caretA = null
        caretB = null
    }

    fun reset() {
        clearSelection()
        mode = false
    }

    /** Moves caret A or B to the character nearest [point] (page coordinates). */
    fun dragCaret(first: Boolean, point: Offset) {
        val lt = text ?: return
        val n = point.toNormalized(bounds()) ?: return
        val caret = lt.nearestCaret(n.x, n.y) ?: return
        if (first) caretA = caret else caretB = caret
    }

    fun caret(first: Boolean): TextPos? = if (first) caretA else caretB

    /** Whether handle A or B currently marks the beginning of the text; equal carets keep A as the start. */
    fun isStartHandle(first: Boolean): Boolean {
        val a = caretA ?: return first
        val b = caretB ?: return first
        return if (first) a <= b else b < a
    }
}
