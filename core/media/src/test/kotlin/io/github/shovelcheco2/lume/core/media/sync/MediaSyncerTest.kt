package io.github.shovelcheco2.lume.core.media.sync

import io.github.shovelcheco2.lume.core.database.LumeDatabase
import io.github.shovelcheco2.lume.core.media.FakeMediaStore
import io.github.shovelcheco2.lume.core.media.inMemoryDb
import io.github.shovelcheco2.lume.core.media.row
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MediaSyncerTest {
    private lateinit var db: LumeDatabase
    private lateinit var store: FakeMediaStore
    private lateinit var syncer: MediaSyncer

    @Before
    fun setUp() {
        db = inMemoryDb()
        store = FakeMediaStore()
        syncer = MediaSyncer(store, db.mediaDao(), db.syncStateDao())
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun firstSyncIsFullAndInsertsEverything() = runTest {
        (1L..5L).forEach { store.put(row(it)) }
        val r = syncer.sync()
        assertTrue(r.full)
        assertEquals(5, r.inserted)
        assertEquals(5, db.mediaDao().countOnVolume(store.volume))
        assertEquals(listOf<Long?>(null), store.queriedSince)
        assertEquals(5L, db.syncStateDao().get(store.volume)!!.generation)
    }

    @Test
    fun incrementalSyncFetchesOnlyNewerGenerations() = runTest {
        (1L..5L).forEach { store.put(row(it)) }
        syncer.sync()
        store.put(row(6))
        store.put(row(2, favorite = true))

        val r = syncer.sync()

        assertFalse(r.full)
        assertEquals(1, r.inserted)
        assertEquals(1, r.updated)
        assertEquals(0, r.deleted)
        assertEquals(5L, store.queriedSince.last())
        assertTrue(db.mediaDao().get(2)!!.isFavorite)
        assertEquals(0, store.idQueries)
    }

    @Test
    fun unchangedGenerationSkipsTheQuery() = runTest {
        (1L..3L).forEach { store.put(row(it)) }
        syncer.sync()
        val r = syncer.sync()
        assertFalse(r.changed)
        assertEquals(1, store.queriedSince.size)
    }

    @Test
    fun deletionsAreFoundByCountMismatch() = runTest {
        (1L..5L).forEach { store.put(row(it)) }
        syncer.sync()
        store.delete(3)
        store.put(row(7))

        val r = syncer.sync()

        assertEquals(1, r.inserted)
        assertEquals(1, r.deleted)
        assertNull(db.mediaDao().get(3))
        assertEquals(1, store.idQueries)
    }

    @Test
    fun rowsThatAppearWithOldGenerationsTriggerAFullPass() = runTest {
        (1L..3L).forEach { store.put(row(it)) }
        syncer.sync()
        // Access widened from partial to full: an old row becomes visible without a generation bump.
        store.rows[50] = row(50, generation = 1)

        val r = syncer.sync()

        assertTrue(r.full)
        assertEquals(1, r.inserted)
        assertEquals(4, db.mediaDao().countOnVolume(store.volume))
    }

    @Test
    fun trashingIsAnUpdateNotADeletion() = runTest {
        (1L..2L).forEach { store.put(row(it)) }
        syncer.sync()
        store.put(row(1, trashed = true))
        val r = syncer.sync()
        assertEquals(1, r.updated)
        assertEquals(0, r.deleted)
        assertTrue(db.mediaDao().get(1)!!.isTrashed)
    }

    @Test
    fun appColumnsSurviveUpdatesAndFullResync() = runTest {
        (1L..2L).forEach { store.put(row(it)) }
        syncer.sync()
        db.mediaDao().setHidden(listOf(1), true)

        store.put(row(1, favorite = true))
        syncer.sync()
        assertTrue(db.mediaDao().get(1)!!.isHidden)

        syncer.sync(forceFull = true)
        val item = db.mediaDao().get(1)!!
        assertTrue(item.isHidden)
        assertTrue(item.isFavorite)
    }

    @Test
    fun versionChangeForcesFullResyncAndDropsStaleRows() = runTest {
        (1L..4L).forEach { store.put(row(it)) }
        syncer.sync()
        store.version = "v2"
        store.delete(4)

        val r = syncer.sync()

        assertTrue(r.full)
        assertEquals(1, r.deleted)
        assertEquals(3, db.mediaDao().countOnVolume(store.volume))
    }

    @Test
    fun rowsOfVanishedVolumesAreRemoved() = runTest {
        store.put(row(1))
        syncer.sync()
        db.mediaDao().upsertFromStore(listOf(row(99, volume = "1234-abcd")))
        syncer.sync()
        assertNull(db.mediaDao().get(99))
        assertEquals(1, db.mediaDao().countOnVolume(store.volume))
    }
}
