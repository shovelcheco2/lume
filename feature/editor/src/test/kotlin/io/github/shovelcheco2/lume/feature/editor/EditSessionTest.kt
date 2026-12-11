package io.github.shovelcheco2.lume.feature.editor

import io.github.shovelcheco2.lume.core.media.edit.Adjustment
import io.github.shovelcheco2.lume.core.media.edit.EditRecipe
import io.github.shovelcheco2.lume.core.media.edit.FilterId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditSessionTest {

    @Test
    fun aDragIsOneUndoStep() {
        val s = EditSession(EditRecipe.Empty)
        for (v in listOf(0.1f, 0.2f, 0.38f)) s.preview(s.recipe.with(Adjustment.EXPOSURE, v))
        s.commit()
        assertTrue(s.changed)
        s.undo()
        assertEquals(EditRecipe.Empty, s.recipe)
        assertFalse(s.canUndo)
        s.redo()
        assertEquals(0.38f, s.recipe.value(Adjustment.EXPOSURE))
    }

    @Test
    fun aNewEditDropsRedo() {
        val s = EditSession(EditRecipe.Empty)
        s.apply(s.recipe.with(Adjustment.CONTRAST, 0.2f))
        s.apply(s.recipe.copy(filter = FilterId.MONO))
        s.undo()
        assertTrue(s.canRedo)
        s.apply(s.recipe.with(Adjustment.WARMTH, -0.1f))
        assertFalse(s.canRedo)
        assertEquals(FilterId.ORIGINAL, s.recipe.filter)
    }

    @Test
    fun returningToTheSavedRecipeIsNotAChange() {
        val saved = EditRecipe.Empty.with(Adjustment.VIGNETTE, 0.3f)
        val s = EditSession(saved)
        assertFalse(s.changed)
        s.apply(saved.with(Adjustment.VIGNETTE, 0f))
        assertTrue(s.changed)
        s.apply(saved)
        assertFalse(s.changed)
    }

    @Test
    fun undoCommitsAPendingPreviewFirst() {
        val s = EditSession(EditRecipe.Empty)
        s.preview(s.recipe.with(Adjustment.SHADOWS, 0.5f))
        s.undo()
        assertEquals(EditRecipe.Empty, s.recipe)
        s.redo()
        assertEquals(0.5f, s.recipe.value(Adjustment.SHADOWS))
    }
}
