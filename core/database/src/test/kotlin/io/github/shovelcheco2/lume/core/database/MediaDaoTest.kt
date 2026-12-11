package io.github.shovelcheco2.lume.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.shovelcheco2.lume.core.database.model.MediaKind
import io.github.shovelcheco2.lume.core.database.model.MediaStoreFields
import io.github.shovelcheco2.lume.core.database.model.MotionResult
import io.github.shovelcheco2.lume.core.database.model.MotionState
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MediaDaoTest {
    private lateinit var db: LumeDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LumeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() = db.close()

    private fun fields(id: Long, modified: Long = 100, favorite: Boolean = false) = MediaStoreFields(
        id = id, volume = "external_primary", uri = "content://media/external_primary/images/media/$id",
        displayName = "IMG_$id.jpg", mimeType = "image/jpeg", mediaType = MediaKind.IMAGE,
        dateTaken = id * 1000, dateAdded = id, dateModified = modified, localDay = 20240101,
        width = 1, height = 1, orientation = 0, durationMs = 0, sizeBytes = 10, bucketId = 1,
        bucketName = "Camera", relativePath = "DCIM/Camera/", isFavorite = favorite, isTrashed = false, generation = 1,
    )

    @Test
    fun upsertKeepsAppColumns() = runTest {
        val dao = db.mediaDao()
        assertEquals(2, dao.upsertFromStore(listOf(fields(1), fields(2))).inserted)
        dao.setHidden(listOf(1), true)
        dao.setMotionAll(listOf(MotionResult(1, MotionState.MOTION_PHOTO, 500, 0, 100)))

        val r = dao.upsertFromStore(listOf(fields(1, favorite = true), fields(3)))

        assertEquals(1, r.inserted)
        assertEquals(1, r.updated)
        val item = dao.get(1)!!
        assertTrue(item.isFavorite)
        assertTrue(item.isHidden)
        assertEquals(MotionState.MOTION_PHOTO, item.motionState)
    }

    @Test
    fun motionCandidatesReappearWhenTheFileChanges() = runTest {
        val dao = db.mediaDao()
        dao.upsertFromStore(listOf(fields(1)))
        val mimes = listOf("image/jpeg")
        assertEquals(listOf(1L), dao.motionCandidates(mimes, 10).map { it.id })
        dao.setMotionAll(listOf(MotionResult(1, MotionState.NONE, -1, -1, 100)))
        assertTrue(dao.motionCandidates(mimes, 10).isEmpty())
        dao.upsertFromStore(listOf(fields(1, modified = 200)))
        assertEquals(listOf(1L), dao.motionCandidates(mimes, 10).map { it.id })
    }

    @Test
    fun deleteAllHandlesMoreIdsThanTheBindLimit() = runTest {
        val dao = db.mediaDao()
        dao.upsertFromStore((1L..2500L).map { fields(it) })
        assertEquals(2500, dao.deleteAll((1L..2500L).toList()))
        assertEquals(0, dao.countOnVolume("external_primary"))
    }
}
