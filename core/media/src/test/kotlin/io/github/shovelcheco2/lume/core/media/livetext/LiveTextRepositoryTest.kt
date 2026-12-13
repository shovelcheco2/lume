package io.github.shovelcheco2.lume.core.media.livetext

import android.net.Uri
import io.github.shovelcheco2.lume.core.database.LumeDatabase
import io.github.shovelcheco2.lume.core.media.inMemoryDb
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.MediaType
import io.github.shovelcheco2.lume.core.media.model.VAULT_VOLUME
import io.github.shovelcheco2.lume.core.media.search.ml.ImageRecognizers
import io.github.shovelcheco2.lume.core.media.search.ml.Recognized
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LiveTextRepositoryTest {
    private lateinit var db: LumeDatabase

    private class Fake(var result: LiveText?) : ImageRecognizers {
        var calls = 0
        override suspend fun prepare() = true
        override suspend fun recognize(uri: Uri): Recognized? = null
        override suspend fun readText(uri: Uri, maxEdge: Int): LiveText? {
            calls++
            return result
        }
    }

    @Before
    fun setUp() {
        db = inMemoryDb()
    }

    @After
    fun tearDown() = db.close()

    private fun item(id: Long = 1, modified: Long = 10, video: Boolean = false, volume: String = "external_primary") = MediaItem(
        id = id, volume = volume, uri = Uri.EMPTY, displayName = "m$id", mimeType = if (video) "video/mp4" else "image/jpeg",
        type = if (video) MediaType.VIDEO else MediaType.IMAGE, dateTaken = 0, localDay = 20240101, dateModified = modified,
        width = 100, height = 100, orientation = 0, durationMs = 0, sizeBytes = 0, bucketId = 0, bucketName = null,
        relativePath = null, isFavorite = false, isTrashed = false, isHidden = false, motionPhoto = null, livePhotoVideo = null,
    )

    @Test
    fun readsOnceThenServesTheCacheUntilTheFileChanges() = runTest {
        val fake = Fake(sampleText("hello world"))
        val repo = LiveTextRepository(db.searchDao(), fake)
        assertEquals("hello world", repo.liveText(item())!!.allText())
        assertEquals("hello world", repo.liveText(item())!!.allText())
        assertEquals(1, fake.calls)
        repo.liveText(item(modified = 11))
        assertEquals("edited file is read again", 2, fake.calls)
    }

    @Test
    fun usesTheRowWrittenByIndexing() = runTest {
        val fake = Fake(null)
        db.searchDao().upsertLiveText(
            io.github.shovelcheco2.lume.core.database.model.LiveTextEntity(1, 10, LiveTextCodec.VERSION, LiveTextCodec.encode(sampleText("abc"))),
        )
        assertEquals("abc", LiveTextRepository(db.searchDao(), fake).liveText(item())!!.allText())
        assertEquals(0, fake.calls)
    }

    @Test
    fun noTextIsCachedButUnavailableIsNot() = runTest {
        val fake = Fake(LiveText(100, 100, emptyList()))
        val repo = LiveTextRepository(db.searchDao(), fake)
        assertNull(repo.liveText(item()))
        assertNull(repo.liveText(item()))
        assertEquals(1, fake.calls)
        val missing = Fake(null)
        val other = LiveTextRepository(db.searchDao(), missing)
        assertNull(other.liveText(item(id = 2)))
        assertNull(other.liveText(item(id = 2)))
        assertEquals(2, missing.calls)
        assertNull(db.searchDao().liveText(2))
    }

    @Test
    fun skipsVideosAndNeverStoresVaultItems() = runTest {
        val fake = Fake(sampleText("secret"))
        val repo = LiveTextRepository(db.searchDao(), fake)
        assertNull(repo.liveText(item(video = true)))
        assertEquals(0, fake.calls)
        assertNotNull(repo.liveText(item(id = -5, volume = VAULT_VOLUME)))
        assertNull(db.searchDao().liveText(-5))
    }
}
