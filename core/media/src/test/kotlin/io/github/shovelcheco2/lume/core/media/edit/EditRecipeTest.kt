package io.github.shovelcheco2.lume.core.media.edit

import io.github.shovelcheco2.lume.core.database.dao.EditDao
import io.github.shovelcheco2.lume.core.database.model.EditRecipeEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditRecipeTest {

    private val full = EditRecipe.of(
        adjustments = Adjustment.entries.associateWith { a -> if (a.positiveOnly) 0.25f else -0.375f },
        filter = FilterId.DRAMATIC_COOL,
        filterIntensity = 0.76f,
        crop = CropState(
            left = 0.1f, top = 0.05f, right = 0.9f, bottom = 0.8f, straighten = 14f, vertical = 0.06f,
            horizontal = -0.11f, quarterTurns = 3, flipHorizontal = true, aspect = AspectRatio.R16_9, aspectLandscape = true,
        ),
        motion = MotionEdit(keyFrameUs = 1_234_567, trimStartUs = 100, trimEndUs = 2_900_000, muted = true, liveOff = true),
    )

    @Test
    fun emptyRecipeEncodesToVersionOnly() {
        assertEquals("v=1", EditRecipeCodec.encode(EditRecipe.Empty))
        assertEquals(EditRecipe.Empty, EditRecipeCodec.decode("v=1"))
        assertTrue(EditRecipe.Empty.isIdentity)
    }

    @Test
    fun everyFieldRoundTrips() {
        val decoded = EditRecipeCodec.decode(EditRecipeCodec.encode(full))
        assertEquals(full, decoded)
        assertEquals(16, decoded.adjustments.size)
        assertEquals(-0.375f, decoded.value(Adjustment.EXPOSURE))
        assertEquals(AspectRatio.R16_9, decoded.crop.aspect)
        assertEquals(1_234_567L, decoded.motion.keyFrameUs)
        assertFalse(decoded.isIdentity)
    }

    @Test
    fun oddFloatsRoundTripExactly() {
        val r = EditRecipe.Empty.with(Adjustment.WARMTH, 1f / 3f).with(Adjustment.TINT, -1e-7f)
        assertEquals(r, EditRecipeCodec.decode(EditRecipeCodec.encode(r)))
    }

    @Test
    fun unknownAndBrokenFieldsAreSkipped() {
        val r = EditRecipeCodec.decode("v=7;a.exposure=0.5;a.futureThing=0.3;f=neon;fi=abc;c=1,2;garbage;=x;cq=5;mk=")
        assertEquals(mapOf(Adjustment.EXPOSURE to 0.5f), r.adjustments)
        assertEquals(FilterId.ORIGINAL, r.filter)
        assertEquals(1f, r.filterIntensity)
        assertEquals(0f, r.crop.left)
        assertEquals("quarter turns wrap", 1, r.crop.quarterTurns)
        assertNull(r.motion.keyFrameUs)
    }

    @Test
    fun valuesAreClampedAndZeroesDropped() {
        val r = EditRecipe.Empty
            .with(Adjustment.SHARPNESS, -0.5f)
            .with(Adjustment.CONTRAST, 3f)
            .with(Adjustment.SHADOWS, 0f)
        assertEquals(mapOf(Adjustment.CONTRAST to 1f), r.adjustments)
        assertEquals(EditRecipe.Empty, EditRecipe.Empty.with(Adjustment.EXPOSURE, 0.4f).with(Adjustment.EXPOSURE, 0f))
        assertEquals(-45f, EditRecipe.of(crop = CropState(straighten = -90f)).crop.straighten)
    }

    @Test
    fun repositoryStoresAndRevertsWithoutTouchingOtherItems() = runTest {
        val dao = FakeEditDao()
        val repo = RoomEditRepository(dao)
        repo.save(7, full, sourceStamp = 42)
        repo.save(8, EditRecipe.Empty.with(Adjustment.VIGNETTE, 0.2f), sourceStamp = 1)
        assertEquals(full, repo.recipe(7))
        assertEquals(42L, dao.rows.value.getValue(7).sourceStamp)
        assertEquals(setOf(7L, 8L), repo.editedIds().first())

        repo.save(7, EditRecipe.Empty, sourceStamp = 42)
        assertEquals("saving no changes removes the edit", EditRecipe.Empty, repo.recipe(7))
        repo.revert(8)
        assertTrue(repo.editedIds().first().isEmpty())
        assertEquals(EditRecipe.Empty, repo.observe(8).first())
    }

    private class FakeEditDao : EditDao {
        val rows = MutableStateFlow<Map<Long, EditRecipeEntity>>(emptyMap())
        override suspend fun get(mediaId: Long) = rows.value[mediaId]
        override fun observe(mediaId: Long): Flow<EditRecipeEntity?> = rows.map { it[mediaId] }
        override fun observeEditedIds(): Flow<List<Long>> = rows.map { it.keys.toList() }
        override suspend fun upsert(row: EditRecipeEntity) { rows.value += row.mediaId to row }
        override suspend fun delete(mediaId: Long) { rows.value -= mediaId }
    }
}
