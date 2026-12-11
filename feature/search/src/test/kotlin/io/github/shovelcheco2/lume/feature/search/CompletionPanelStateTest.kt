package io.github.shovelcheco2.lume.feature.search

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompletionPanelStateTest {
    private fun CompletionPanelState.shown() = visible(searching = true, hasSuggestions = true)

    @Test
    fun typingSubmitRefocusType() {
        val panel = CompletionPanelState()
        panel.onText("")
        panel.onFocusChanged(true)
        panel.onText("Novembro")
        assertTrue("typing shows the panel", panel.shown())

        panel.onSubmit()
        panel.onFocusChanged(false)
        assertFalse("search key hides it", panel.shown())

        panel.onFocusChanged(true)
        panel.onText("Novembro")
        assertFalse("tapping the field again keeps it hidden", panel.shown())

        panel.onText("Novembro 2")
        assertTrue("typing more brings it back", panel.shown())
    }

    @Test
    fun keyboardDismissedWithoutSubmitAlsoHidesOnRefocus() {
        val panel = CompletionPanelState(focused = true, lastText = "praia")
        assertTrue(panel.shown())
        panel.onFocusChanged(false)
        panel.onFocusChanged(true)
        assertFalse(panel.shown())
    }

    @Test
    fun clearingReturnsToSuggestions() {
        val panel = CompletionPanelState(focused = true, dismissed = true, lastText = "praia")
        panel.onText("")
        assertFalse("empty text shows the suggestions page, not the panel", panel.visible(searching = false, hasSuggestions = false))
        panel.onText("p")
        assertTrue(panel.shown())
    }

    @Test
    fun hiddenWithoutFocusOrSuggestions() {
        val panel = CompletionPanelState(focused = false, lastText = "")
        assertFalse(panel.shown())
        panel.onFocusChanged(true)
        assertFalse(panel.visible(searching = true, hasSuggestions = false))
        assertFalse(panel.visible(searching = false, hasSuggestions = true))
    }
}
