package io.github.shovelcheco2.lume.feature.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.shovelcheco2.lume.core.media.edit.EditRecipe
import io.github.shovelcheco2.lume.core.media.edit.EditRepository
import io.github.shovelcheco2.lume.core.media.edit.EditSaver
import io.github.shovelcheco2.lume.core.media.edit.EditSource
import io.github.shovelcheco2.lume.core.media.edit.EditWrite
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.repository.MediaRepository
import io.github.shovelcheco2.lume.core.player.LumePlayerPool
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

class EditorDocument(val item: MediaItem, val session: EditSession, val source: EditSource, val revertible: Boolean)

class EditorAccess(val sender: android.content.IntentSender, val onResult: (Boolean) -> Unit)

/**
 * Loads the item and its saved recipe into an [EditSession]. The editor is an overlay without a back stack entry of
 * its own, so the model outlives one editing pass and [open] / [close] mark where a pass starts and ends.
 */
@HiltViewModel
class EditorViewModel @Inject constructor(
    private val media: MediaRepository,
    private val edits: EditRepository,
    private val saver: EditSaver,
    val players: LumePlayerPool,
) : ViewModel() {
    val exportProgress: StateFlow<Float?> get() = saver.progress

    var document: EditorDocument? by mutableStateOf(null)
        private set

    var busy: Boolean by mutableStateOf(false)
        private set

    var access: EditorAccess? by mutableStateOf(null)
        private set

    var failed: Boolean by mutableStateOf(false)
        private set

    private var loading: Job? = null

    fun open(mediaId: Long) {
        if (document?.item?.id == mediaId || loading?.isActive == true) return
        loading = viewModelScope.launch {
            val item = media.get(mediaId) ?: return@launch
            val recipe = edits.recipe(mediaId)
            val revertible = !recipe.isIdentity || saver.hasOriginal(mediaId)
            document = EditorDocument(item, EditSession(recipe), saver.source(item), revertible)
        }
    }

    fun save(onSaved: () -> Unit) {
        val doc = document ?: return onSaved()
        if (!doc.session.changed) return onSaved()
        write({ saver.save(doc.item, doc.session.recipe) }, onSaved)
    }

    fun revert(onReverted: () -> Unit) {
        val doc = document ?: return onReverted()
        write({ saver.revert(doc.item) }, onReverted)
    }

    fun saveCopy(onSaved: (Long) -> Unit) {
        val doc = document ?: return
        if (busy) return
        busy = true
        viewModelScope.launch {
            val id = saver.saveCopy(doc.item, doc.session.recipe)
            busy = false
            if (id != null) onSaved(id) else failed = true
        }
    }

    fun dismissFailure() {
        failed = false
    }

    private fun write(operation: suspend () -> EditWrite, onDone: () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            when (val result = operation()) {
                EditWrite.Done -> {
                    busy = false
                    onDone()
                }
                is EditWrite.NeedsAccess -> access = EditorAccess(result.sender) { allowed ->
                    access = null
                    busy = false
                    if (allowed) write(operation, onDone)
                }
                EditWrite.Failed -> {
                    busy = false
                    failed = true
                }
            }
        }
    }

    fun close() {
        loading?.cancel()
        document = null
        access = null
        busy = false
        failed = false
    }

    val canPaste: Boolean get() = EditClipboard.recipe != null

    /** Like iOS, copying takes the look (adjustments and filter) but not the crop or Live choices. */
    fun copyEdits() {
        val r = document?.session?.recipe ?: return
        EditClipboard.recipe = EditRecipe.of(adjustments = r.adjustments, filter = r.filter, filterIntensity = r.filterIntensity)
    }

    fun pasteEdits() {
        val session = document?.session ?: return
        val copied = EditClipboard.recipe ?: return
        session.apply(
            session.recipe.copy(
                adjustments = copied.adjustments,
                filter = copied.filter,
                filterIntensity = copied.filterIntensity,
            ),
        )
    }
}

internal object EditClipboard {
    var recipe: EditRecipe? by mutableStateOf(null)
}
