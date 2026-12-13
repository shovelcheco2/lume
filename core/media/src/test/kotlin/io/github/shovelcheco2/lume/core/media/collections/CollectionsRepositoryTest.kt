package io.github.shovelcheco2.lume.core.media.collections

import io.github.shovelcheco2.lume.core.database.LumeDatabase
import io.github.shovelcheco2.lume.core.database.LumeMigrations
import io.github.shovelcheco2.lume.core.database.model.MediaKind
import io.github.shovelcheco2.lume.core.database.model.MetaResult
import io.github.shovelcheco2.lume.core.database.model.PlaceResult
import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.core.media.model.SortOrder
import io.github.shovelcheco2.lume.core.media.repository.RoomMediaRepository
import io.github.shovelcheco2.lume.core.media.row
import io.github.shovelcheco2.lume.core.media.sync.DateKeys
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class CollectionsRepositoryTest {
    private lateinit var db: LumeDatabase
    private lateinit var media: RoomMediaRepository
    private lateinit var repo: RoomCollectionsRepository

    private val now = Instant.parse("2024-03-10T12:00:00Z")
    private val day = 86_400_000L

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LumeDatabase::class.java)
            .addCallback(LumeMigrations.CALLBACK)
            .allowMainThreadQueries()
            .build()
        media = RoomMediaRepository(db.mediaDao())
        repo = RoomCollectionsRepository(
            media, db.mediaDao(), db.albumDao(), db.collectionPrefsDao(), db.tripDao(), Clock.fixed(now, ZoneOffset.UTC),
        )
    }

    @After
    fun tearDown() = db.close()

    private suspend fun insert(vararg ids: Long) = db.mediaDao().upsertFromStore(ids.map { row(it) })

    @Test
    fun albumCrud() = runTest {
        insert(1, 2, 3)
        val a = repo.createAlbum("  Praia ", mediaIds = listOf(1, 2))
        val b = repo.createAlbum("Serra")
        assertEquals(listOf("Praia", "Serra"), repo.userAlbums().first().map { it.title })

        val praia = repo.userAlbum(a).first()!!
        assertEquals(2, praia.count)
        assertEquals("newest item is the default cover", 2L, praia.coverId)

        assertEquals("duplicates are ignored", 1, repo.addToAlbum(a, listOf(2, 3, 3)))
        repo.setCover(a, 1)
        assertEquals(1L, repo.userAlbum(a).first()!!.coverId)
        repo.removeFromAlbum(a, listOf(1))
        val after = repo.userAlbum(a).first()!!
        assertEquals(2, after.count)
        assertNull("removing the cover item restores the default", after.explicitCoverId)
        assertEquals(listOf(a), repo.albumsContaining(3).first())

        repo.rename(b, "Montanha")
        repo.reorderAlbums(listOf(b, a))
        assertEquals(listOf("Montanha", "Praia"), repo.userAlbums().first().map { it.title })

        assertEquals(listOf(2L, 3L), media.ids(MediaFilter.UserAlbum(a), SortOrder.OLDEST_FIRST))

        repo.setPinned(CollectionRef.Album(a), true)
        repo.delete(a)
        assertNull(repo.userAlbum(a).first())
        assertTrue(CollectionRef.Album(a) !in repo.pinned().first())
        assertEquals("media is never deleted", 3, media.count(MediaFilter.All))
    }

    @Test
    fun hiddenItemsAreNotCountedInAlbums() = runTest {
        insert(1, 2)
        val a = repo.createAlbum("A", mediaIds = listOf(1, 2))
        db.mediaDao().setHidden(listOf(2), true)
        val album = repo.userAlbum(a).first()!!
        assertEquals(1, album.count)
        assertEquals(1L, album.coverId)
    }

    @Test
    fun foldersNestAndDeleteRecursively() = runTest {
        insert(1)
        val folder = repo.createFolder("Viagens")
        val inner = repo.createAlbum("Lisboa", parentFolderId = folder, mediaIds = listOf(1))
        val top = repo.createAlbum("Top")
        assertEquals(listOf(folder, top), repo.userAlbums().first().map { it.id })
        assertEquals(1, repo.userAlbum(folder).first()!!.count)
        assertEquals(listOf(inner), repo.userAlbums(folder).first().map { it.id })
        assertEquals(listOf("Lisboa", "Top"), repo.allUserAlbums().first().map { it.title })

        repo.moveAlbum(top, folder)
        assertEquals(listOf(inner, top), repo.userAlbums(folder).first().map { it.id })
        val moveIntoItself = runCatching { repo.moveAlbum(folder, folder) }
        assertTrue(moveIntoItself.isFailure)

        repo.delete(folder)
        assertTrue(repo.allUserAlbums().first().isEmpty())
        assertEquals(1, media.count(MediaFilter.NotInAnyAlbum))
    }

    @Test
    fun notInAnyAlbumFilterAndCount() = runTest {
        insert(1, 2, 3)
        repo.createAlbum("A", mediaIds = listOf(2))
        assertEquals(listOf(3L, 1L), media.ids(MediaFilter.NotInAnyAlbum))
        assertEquals(2, repo.smartCounts().first()[SmartCollection.NOT_IN_ANY_ALBUM])
    }

    @Test
    fun smartCollections() = runTest {
        val dao = db.mediaDao()
        dao.upsertFromStore(
            listOf(
                row(1),
                row(2).copy(isScreenshot = true, width = 1080, height = 4000),
                row(3).copy(width = 8000, height = 2000),
                row(4, kind = MediaKind.VIDEO, mime = "video/mp4").copy(isScreenRecording = true),
                row(5, mime = "image/gif"),
                row(6, mime = "image/webp"),
                row(7).copy(dateAdded = (1_700_000_007_000 + 5 * day) / 1000),
            ),
        )
        dao.setMetaAll(listOf(MetaResult(6, null, null, isSelfie = false, isAnimated = true, stamp = 0)))
        dao.setMetaAll(listOf(MetaResult(1, null, null, isSelfie = true, isAnimated = false, stamp = 0)))

        val counts = repo.smartCounts().first()
        assertEquals(1, counts[SmartCollection.SCREENSHOTS])
        assertEquals(1, counts[SmartCollection.SCREEN_RECORDINGS])
        assertEquals(1, counts[SmartCollection.VIDEOS])
        assertEquals("tall screenshot is not a panorama", 1, counts[SmartCollection.PANORAMAS])
        assertEquals(2, counts[SmartCollection.ANIMATED])
        assertEquals(1, counts[SmartCollection.SELFIES])
        assertEquals(1, counts[SmartCollection.IMPORTS])
        assertEquals(0, counts[SmartCollection.EDITED])

        assertEquals(listOf(3L), media.ids(MediaFilter.Panoramas))
        assertEquals(listOf(7L), media.ids(MediaFilter.Imports))
        assertEquals(listOf(6L, 5L), media.ids(MediaFilter.Animated))
        assertEquals(6, media.count(MediaFilter.WithoutScreenshots(MediaFilter.All)))
        assertEquals(listOf(1L), media.ids(MediaFilter.Selfies))
    }

    @Test
    fun recentDaysAndFeatured() = runTest {
        val base = now.toEpochMilli()
        fun at(id: Long, daysAgo: Int, favorite: Boolean = false, screenshot: Boolean = false) =
            row(id, dateTaken = base - daysAgo * day - id, favorite = favorite).copy(
                localDay = DateKeys.localDay(base - daysAgo * day - id, ZoneOffset.UTC),
                isScreenshot = screenshot,
            )
        db.mediaDao().upsertFromStore(
            listOf(at(1, 0), at(2, 0), at(3, 1, screenshot = true), at(4, 2, favorite = true), at(5, 40), at(6, 3)),
        )
        val days = repo.recentDays(30).first()
        assertEquals(listOf(20240310, 20240309, 20240308, 20240307), days.map { it.key })
        assertEquals(2, days[0].count)

        val featured = repo.featured(4).first().map { it.id }
        assertEquals("favorites first, then one per day, no screenshots", listOf(4L, 1L, 6L, 5L), featured)
    }

    @Test
    fun tripsFromLocatedItems() = runTest {
        val dao = db.mediaDao()
        val base = Instant.parse("2024-01-01T12:00:00Z").toEpochMilli()
        val rows = (0 until 12).map { i ->
            val id = 100L + i
            row(id, dateTaken = base + i * day).copy(localDay = DateKeys.localDay(base + i * day, ZoneOffset.UTC))
        }
        dao.upsertFromStore(rows)
        val meta = rows.mapIndexed { i, r ->
            val away = i in 5..7
            MetaResult(r.id, if (away) 38.72 else -23.55, if (away) -9.14 else -46.63, false, false, 0)
        }
        dao.setMetaAll(meta)
        dao.setPlaceAll(rows.mapIndexed { i, r -> PlaceResult(r.id, if (i in 5..7) "Lisboa" else "São Paulo", null, if (i in 5..7) "PT" else "BR") })

        val trips = repo.trips().first()
        assertEquals(1, trips.size)
        assertEquals(20240106, trips[0].fromDay)
        assertEquals(20240108, trips[0].toDay)
        assertEquals(3, trips[0].count)
        assertEquals("PT", trips[0].place?.countryCode)
        assertEquals("Lisboa", media.get(105)!!.place?.city)
    }

    private suspend fun insertTripLibrary() {
        val dao = db.mediaDao()
        val base = Instant.parse("2024-01-01T12:00:00Z").toEpochMilli()
        val rows = (0 until 12).map { i ->
            val id = 100L + i
            row(id, dateTaken = base + i * day).copy(localDay = DateKeys.localDay(base + i * day, ZoneOffset.UTC))
        }
        dao.upsertFromStore(rows)
        dao.setMetaAll(
            rows.mapIndexed { i, r ->
                val away = i in 5..8
                MetaResult(r.id, if (away) 38.72 else -23.55, if (away) -9.14 else -46.63, false, false, 0)
            },
        )
    }

    @Test
    fun itemsRemovedFromTripsLeaveTheTripButNotTheDays() = runTest {
        insertTripLibrary()
        val trip = repo.trips().first().single()
        assertEquals(listOf(105L, 106L, 107L, 108L), media.ids(trip.filter, SortOrder.OLDEST_FIRST))

        repo.excludeFromTrips(listOf(106))
        val after = repo.trips().first().single()
        assertEquals(3, after.count)
        assertEquals(listOf(105L, 107L, 108L), media.ids(after.filter, SortOrder.OLDEST_FIRST))
        assertTrue(after.coverId != 106L)
        assertEquals(1, media.count(MediaFilter.DayRange(20240107, 20240107)))
        assertEquals(setOf(106L), repo.tripExcludedIds())
        assertEquals(1, repo.tripExcludedCount(trip.fromDay, trip.toDay).first())
    }

    @Test
    fun tripDisappearsWhenTooFewItemsRemain() = runTest {
        insertTripLibrary()
        repo.excludeFromTrips(listOf(105, 106))
        assertTrue(repo.trips().first().isEmpty())

        repo.restoreTripItems(20240106, 20240109)
        val trip = repo.trips().first().single()
        assertEquals(4, trip.count)
        assertTrue(repo.tripExcludedIds().isEmpty())
    }

    @Test
    fun locatedPointsAndAreaFilter() = runTest {
        val dao = db.mediaDao()
        insert(1, 2, 3, 4)
        dao.setMetaAll(
            listOf(
                MetaResult(1, -23.55, -46.63, false, false, 0),
                MetaResult(2, -22.90, -43.17, false, false, 0),
                MetaResult(3, -17.70, 179.90, false, false, 0),
            ),
        )
        dao.setPlaceAll(listOf(PlaceResult(1, "São Paulo", null, "BR")))

        val located = repo.located().first()
        assertEquals("item 4 has no location", listOf(1L, 2L, 3L), located.map { it.id }.sorted())
        assertEquals("São Paulo", located.first { it.id == 1L }.city)

        assertEquals(listOf(1L), media.ids(MediaFilter.Area(-24.0, -23.0, -47.0, -46.0)))
        assertEquals("bounds are inclusive", 2, media.count(MediaFilter.Area(-23.55, -22.90, -46.63, -43.17)))
        assertEquals("box across the antimeridian", listOf(3L), media.ids(MediaFilter.Area(-18.0, -17.0, 179.0, -179.0)))
    }

    @Test
    fun sectionsAndPins() = runTest {
        assertEquals(CollectionRef.DEFAULT_PINNED, repo.pinned().first())
        val sections = repo.sections().first()
        assertEquals(CollectionSection.entries.toList(), sections.map { it.section })

        repo.setSectionCollapsed(CollectionSection.TRIPS, true)
        repo.setSectionVisible(CollectionSection.PEOPLE, false)
        repo.reorderSections(listOf(CollectionSection.UTILITIES, CollectionSection.ALBUMS))
        val after = repo.sections().first()
        assertEquals(CollectionSection.UTILITIES, after[0].section)
        assertEquals(CollectionSection.ALBUMS, after[1].section)
        assertEquals(CollectionSection.entries.size, after.size)
        assertTrue(after.first { it.section == CollectionSection.TRIPS }.collapsed)
        assertTrue(!after.first { it.section == CollectionSection.PEOPLE }.visible)

        repo.setAllSectionsCollapsed(true)
        assertTrue(repo.sections().first().all { it.collapsed })

        val trip = CollectionRef.TripRef(20240106, 20240108)
        repo.setPinned(trip, true)
        repo.reorderPinned(listOf(trip, CollectionRef.Smart(SmartCollection.FAVORITES)))
        assertEquals(listOf(trip, CollectionRef.Smart(SmartCollection.FAVORITES)), repo.pinned().first())
        assertEquals(trip, CollectionRef.parse(trip.key))
        assertEquals(CollectionRef.Other("people:3"), CollectionRef.parse("people:3"))
    }

    @Test
    fun caption() = runTest {
        insert(1)
        repo.setCaption(1, "  Pôr do sol ")
        assertEquals("Pôr do sol", media.get(1)!!.caption)
        repo.setCaption(1, " ")
        assertNull(media.get(1)!!.caption)
    }
}
