package io.github.shovelcheco2.lume.core.media.edit

import io.github.shovelcheco2.lume.core.database.dao.EditDao
import io.github.shovelcheco2.lume.core.database.model.EditRecipeEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

interface EditRepository {
    suspend fun recipe(mediaId: Long): EditRecipe

    fun observe(mediaId: Long): Flow<EditRecipe>

    fun editedIds(): Flow<Set<Long>>

    suspend fun save(mediaId: Long, recipe: EditRecipe, sourceStamp: Long)

    suspend fun revert(mediaId: Long)
}

@Singleton
class RoomEditRepository @Inject constructor(
    private val dao: EditDao,
) : EditRepository {

    override suspend fun recipe(mediaId: Long): EditRecipe = dao.get(mediaId).toRecipe()

    override fun observe(mediaId: Long): Flow<EditRecipe> =
        dao.observe(mediaId).map { it.toRecipe() }.distinctUntilChanged()

    override fun editedIds(): Flow<Set<Long>> = dao.observeEditedIds().map { it.toSet() }.distinctUntilChanged()

    override suspend fun save(mediaId: Long, recipe: EditRecipe, sourceStamp: Long) {
        if (recipe.isIdentity) {
            dao.delete(mediaId)
        } else {
            dao.upsert(EditRecipeEntity(mediaId, EditRecipeCodec.encode(recipe), sourceStamp, System.currentTimeMillis()))
        }
    }

    override suspend fun revert(mediaId: Long) = dao.delete(mediaId)

    private fun EditRecipeEntity?.toRecipe(): EditRecipe =
        this?.let { EditRecipeCodec.decode(it.recipe) } ?: EditRecipe.Empty
}
