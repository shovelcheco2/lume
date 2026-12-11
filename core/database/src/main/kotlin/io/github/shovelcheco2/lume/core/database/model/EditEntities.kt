package io.github.shovelcheco2.lume.core.database.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Non-destructive edit of one item: the file is never touched, the editor's choices are kept here and applied on
 * display. [recipe] is the core:media codec's text; [sourceStamp] is the file's dateModified when it was edited, so a
 * file changed by another app can be told apart.
 */
@Entity(tableName = "edit_recipe")
data class EditRecipeEntity(
    @PrimaryKey val mediaId: Long,
    val recipe: String,
    val sourceStamp: Long,
    val updatedAt: Long,
)
