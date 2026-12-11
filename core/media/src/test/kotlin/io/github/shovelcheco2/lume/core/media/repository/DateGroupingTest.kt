package io.github.shovelcheco2.lume.core.media.repository

import io.github.shovelcheco2.lume.core.database.LumeDatabase
import io.github.shovelcheco2.lume.core.database.model.MediaKind
import io.github.shovelcheco2.lume.core.media.inMemoryDb
import io.github.shovelcheco2.lume.core.media.model.DateGranularity
import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.core.media.model.SortOrder
import io.github.shovelcheco2.lume.core.media.row
import io.github.shovelcheco2.lume.core.media.sync.DateKeys
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
class DateGroupingTest {
    private lateinit var db: LumeDatabase
    private lateinit var repo: RoomMediaRepository

    private fun utc(y: Int, m: Int, d: Int, h: Int = 12) =
        ZonedDateTime.of(y, m, d, h, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()

    @Before
    fun setUp() {
        db = inMemoryDb()
        repo = RoomMediaRepository(db.mediaDao())
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun localDayUsesTheGivenZone() {
        val t = utc(2024, 12, 31, h = 23)
        assertEquals(20241231, DateKeys.localDay(t, ZoneOffset.UTC))
        assertEquals(20250101, DateKeys.localDay(t, ZoneId.of("Asia/Tokyo")))
        assertEquals(20241231, DateKeys.localDay(t, ZoneId.of("America/Sao_Paulo")))
    }

    @Test
    fun dateTakenFallsBackToAddedThenModified() {
        assertEquals(5000L, DateKeys.resolveDateTaken(5000, 7, 9))
        assertEquals(7000L, DateKeys.resolveDateTaken(null, 7, 9))
        assertEquals(9000L, DateKeys.resolveDateTaken(0, 0, 9))
    }

    @Test
    fun groupsByDayMonthAndYearNewestFirst() = runTest {
        db.mediaDao().upsertFromStore(
            listOf(
                row(1, dateTaken = utc(2023, 5, 1)),
                row(2, dateTaken = utc(2024, 2, 10)),
                row(3, dateTaken = utc(2024, 2, 10, h = 18), favorite = true),
                row(4, dateTaken = utc(2024, 2, 20)),
                row(5, dateTaken = utc(2024, 7, 4)),
                row(6, dateTaken = utc(2024, 7, 5), trashed = true),
            ),
        )

        val months = repo.dateGroups(DateGranularity.MONTH).first()
        assertEquals(listOf(202407, 202402, 202305), months.map { it.key })
        assertEquals(listOf(1, 3, 1), months.map { it.count })
        val feb = months[1]
        assertEquals(3L, feb.coverId)
        assertEquals(2024, feb.year)
        assertEquals(2, feb.month)
        assertEquals(utc(2024, 2, 10), feb.startDate)
        assertEquals(utc(2024, 2, 20), feb.endDate)

        val years = repo.dateGroups(DateGranularity.YEAR).first()
        assertEquals(listOf(2024 to 4, 2023 to 1), years.map { it.key to it.count })
        assertEquals(3L, years[0].coverId)

        val days = repo.dateGroups(DateGranularity.DAY).first()
        assertEquals(listOf(20240704, 20240220, 20240210, 20230501), days.map { it.key })
        assertEquals(2, days[2].count)

        val inFeb = repo.ids(feb.dayRange, SortOrder.OLDEST_FIRST)
        assertEquals(listOf(2L, 3L, 4L), inFeb)
        assertEquals(listOf(3L, 4L), repo.representatives(feb, 2).map { it.id })
    }

    @Test
    fun yearCoverPrefersFavorites() = runTest {
        db.mediaDao().upsertFromStore(
            listOf(
                row(1, dateTaken = utc(2024, 1, 1), favorite = true),
                row(2, dateTaken = utc(2024, 6, 1)),
            ),
        )
        assertEquals(1L, repo.dateGroups(DateGranularity.YEAR).first().single().coverId)
    }

    @Test
    fun livePhotoCompanionsAndHiddenItemsStayOutOfListings() = runTest {
        val dao = db.mediaDao()
        dao.upsertFromStore(
            listOf(
                row(1, name = "IMG_1.HEIC", mime = "image/heic"),
                row(2, name = "IMG_1.MOV", mime = "video/quicktime", kind = MediaKind.VIDEO),
                row(3, bucketId = 7),
                row(4, kind = MediaKind.VIDEO, mime = "video/mp4"),
            ),
        )
        dao.replacePairs(mapOf(1L to 2L))
        dao.setHidden(listOf(3), true)

        assertEquals(listOf(4L, 1L), repo.ids(MediaFilter.All))
        assertEquals(listOf(4L), repo.ids(MediaFilter.Videos))
        assertEquals(listOf(1L), repo.ids(MediaFilter.LivePhotos))
        assertEquals(listOf(3L), repo.ids(MediaFilter.Hidden))
        assertEquals(emptyList<Long>(), repo.ids(MediaFilter.Album(7)))
        val live = repo.get(1)!!
        assertEquals("content://media/external_primary/video/media/2", live.livePhotoVideo.toString())

        val counts = repo.counts().first()
        assertEquals(2, counts.total)
        assertEquals(1, counts.videos)
        assertEquals(1, counts.livePhotos)
        assertEquals(1, counts.hidden)

        val albums = repo.albums().first()
        assertEquals(listOf(1L), albums.map { it.bucketId })
        assertEquals(2, albums.single().count)
    }
}
