package io.github.shovelcheco2.lume.feature.search

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue

/**
 * When the completion panel over the field shows. Like iOS, it goes away once the search is run (or the keyboard
 * leaves) and stays away when the field is tapped again, until the text changes.
 */
@Stable
class CompletionPanelState(focused: Boolean = false, dismissed: Boolean = false, private var lastText: String? = null) {
    var focused by mutableStateOf(focused)
        private set
    var dismissed by mutableStateOf(dismissed)
        private set

    fun onFocusChanged(focused: Boolean) {
        if (this.focused && !focused) dismissed = true
        this.focused = focused
    }

    fun onText(text: String) {
        if (lastText != null && text != lastText) dismissed = false
        lastText = text
    }

    fun onSubmit() {
        dismissed = true
    }

    fun visible(searching: Boolean, hasSuggestions: Boolean): Boolean = focused && !dismissed && searching && hasSuggestions

    companion object {
        val Saver: Saver<CompletionPanelState, Any> = listSaver(
            save = { listOf(it.dismissed, it.lastText.orEmpty()) },
            restore = { CompletionPanelState(dismissed = it[0] as Boolean, lastText = it[1] as String) },
        )
    }
}
