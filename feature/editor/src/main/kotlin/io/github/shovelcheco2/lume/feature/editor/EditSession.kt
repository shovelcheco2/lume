package io.github.shovelcheco2.lume.feature.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.shovelcheco2.lume.core.media.edit.EditRecipe

class EditSession(val saved: EditRecipe) {
    var recipe: EditRecipe by mutableStateOf(saved)
        private set

    private var committed = saved
    private val undoStack = mutableStateListOf<EditRecipe>()
    private val redoStack = mutableStateListOf<EditRecipe>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    val changed: Boolean get() = recipe != saved

    fun preview(next: EditRecipe) {
        recipe = next
    }

    fun commit() {
        if (recipe == committed) return
        undoStack.add(committed)
        redoStack.clear()
        committed = recipe
    }

    fun apply(next: EditRecipe) {
        preview(next)
        commit()
    }

    fun undo() {
        commit()
        val previous = undoStack.removeLastOrNull() ?: return
        redoStack.add(committed)
        committed = previous
        recipe = previous
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.add(committed)
        committed = next
        recipe = next
    }
}
