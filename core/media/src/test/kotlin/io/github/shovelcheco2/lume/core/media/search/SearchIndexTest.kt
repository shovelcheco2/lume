package io.github.shovelcheco2.lume.core.media.search

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import io.github.shovelcheco2.lume.core.database.LumeDatabase
import io.github.shovelcheco2.lume.core.database.model.AlbumEntity
import io.github.shovelcheco2.lume.core.database.model.FaceEntity
import io.github.shovelcheco2.lume.core.database.model.FaceScanEntity
import io.github.shovelcheco2.lume.core.database.model.MediaKind
import io.github.shovelcheco2.lume.core.database.model.PersonEntity
import io.github.shovelcheco2.lume.core.database.model.MetaResult
import io.github.shovelcheco2.lume.core.database.model.PlaceResult
import io.github.shovelcheco2.lume.core.media.inMemoryDb
import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.core.media.repository.RoomMediaRepository
import io.github.shovelcheco2.lume.core.media.row
import io.github.shovelcheco2.lume.core.media.search.ml.ImageRecognizers
import io.github.shovelcheco2.lume.core.media.search.ml.Recognized
import io.github.shovelcheco2.lume.core.media.search.ml.SearchMlIndexer
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class SearchIndexTest {
    private lateinit var db: LumeDatabase
    private lateinit var media: RoomMediaRepository
    private lateinit var index: SearchIndex
    private val today = LocalDate.of(2024, 3, 10)

    @Before
    fun setUp() {
        db = inMemoryDb()
        media = RoomMediaRepository(db.mediaDao())
        index = SearchIndex(db.searchDao())
    }

    @After
    fun tearDown() = db.close()

    private fun at(date: LocalDate) = date.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    private suspend fun count(text: String, ocrOnly: Boolean = false): Int =
        media.count(MediaFilter.Search(SearchQuery.parse(text, today).copy(ocrOnly = ocrOnly)))

    private suspend fun ids(text: String): List<Long> = media.ids(MediaFilter.Search(SearchQuery.parse(text, today)))

    private suspend fun library() {
        val dao = db.mediaDao()
        dao.upsertFromStore(
            listOf(
                row(1, name = "IMG_3533.HEIC", dateTaken = at(LocalDate.of(2024, 3, 9))),
                row(2, name = "Screenshot_20231225.png", dateTaken = at(LocalDate.of(2023, 12, 25))),
                row(3, name = "VID_20230701.mp4", kind = MediaKind.VIDEO, mime = "video/mp4", dateTaken = at(LocalDate.of(2023, 7, 1))),
                row(4, name = "DSC_0001.jpg", dateTaken = at(LocalDate.of(2022, 1, 15)), favorite = true),
                row(5, name = "IMG_9999.jpg", dateTaken = at(LocalDate.of(2022, 1, 16)), trashed = true),
            ),
        )
        dao.setMetaAll(listOf(MetaResult(1, -23.55, -46.63, false, false, 1), MetaResult(4, -22.9, -43.2, true, false, 1)))
        dao.setPlaceAll(listOf(PlaceResult(1, "São Paulo", "São Paulo", "BR"), PlaceResult(4, "Rio de Janeiro", "Rio de Janeiro", "BR")))
        db.albumDao().createAlbum(AlbumEntity(title = "Férias na Praia", createdAt = 1, sortOrder = 0), listOf(4), now = 1)
        db.searchDao().upsertMl(
            listOf(
                io.github.shovelcheco2.lume.core.database.model.SearchMlEntity(2, 1, 1, "Recibo de Pagamento\nTotal R$ 42", ""),
                io.github.shovelcheco2.lume.core.database.model.SearchMlEntity(4, 1, 1, "", LabelVocabulary.terms(listOf("Beach", "Dog"))),
            ),
        )
        index.refresh()
    }

    @Test
    fun matchesNamesPlacesAlbumsTextAndLabels() = runTest {
        library()
        assertEquals(listOf(1L), ids("img_3533"))
        assertEquals(listOf(1L), ids("3533"))
        assertEquals("accents and case do not matter", listOf(1L), ids("SAO PAULO"))
        assertEquals("prefix", listOf(4L), ids("jan"))
        assertEquals("country names in Portuguese", 2, count("brasil"))
        assertEquals("album names", listOf(4L), ids("ferias"))
        assertEquals("labels in Portuguese", listOf(4L), ids("praia"))
        assertEquals("labels in English", listOf(4L), ids("dog"))
        assertEquals("text in images", listOf(2L), ids("recibo"))
        assertEquals("every word must match", 0, count("recibo praia"))
        assertEquals(listOf(4L), ids("praia cachorro"))
        assertEquals(1, count("pagamento", ocrOnly = true))
        assertEquals("names are not image text", 0, count("screenshot", ocrOnly = true))
        assertEquals("trashed items never match", 0, count("9999"))
    }

    @Test
    fun peopleAreFoundByNameAndTheUserByEu() = runTest {
        library()
        val people = db.peopleDao()
        val ana = people.insertPerson(PersonEntity(name = "Ana Júlia", createdAt = 1))
        val bia = people.insertPerson(PersonEntity(name = "Bia", createdAt = 2))
        fun face(media: Long, person: Long) = FaceEntity(
            mediaId = media, boxLeft = 0f, boxTop = 0f, boxRight = 1f, boxBottom = 1f, quality = 1f,
            embedding = ByteArray(8), personId = person,
        )
        people.replaceFaces(
            listOf(FaceScanEntity(1, 5, 1, 1), FaceScanEntity(2, 5, 1, 1), FaceScanEntity(4, 5, 1, 1)),
            listOf(face(1, ana), face(2, ana), face(4, bia)),
        )
        index.refresh()
        assertEquals(listOf(1L, 2L), ids("julia").sorted())
        assertEquals("prefix, case and accents", listOf(1L, 2L), ids("ANA").sorted())
        assertEquals("combines with other terms", listOf(1L), ids("ana sao paulo"))
        assertEquals(listOf(4L), ids("bia"))
        assertEquals("nobody is the user yet", emptyList<Long>(), ids("eu"))

        people.setMe(bia, true)
        index.refresh()
        assertEquals(listOf(4L), ids("eu"))
        assertEquals(listOf(4L), ids("eu mesmo"))
        assertEquals(listOf(4L), ids("myself"))
        assertEquals(listOf(4L), ids("bia"))

        people.setMe(ana, true)
        index.refresh()
        assertEquals(listOf(1L, 2L), ids("mim").sorted())
        assertEquals("the mark moved", emptyList<Long>(), ids("myself").filter { it == 4L })

        people.setHidden(ana, 1)
        index.refresh()
        assertEquals(emptyList<Long>(), ids("ana"))
        assertEquals(emptyList<Long>(), ids("eu"))
    }

    @Test
    fun datesAndTypes() = runTest {
        library()
        assertEquals(listOf(1L), ids("ontem"))
        assertEquals("2024-03-09, 2023-07-01 and 2022-01-15 are Saturdays", listOf(1L, 3L, 4L), ids("sábado"))
        assertEquals(listOf(2L), ids("natal"))
        assertEquals(listOf(2L), ids("dezembro 2023"))
        assertEquals(listOf(4L), ids("janeiro"))
        assertEquals(listOf(3L), ids("vídeos"))
        assertEquals(listOf(4L), ids("favoritos"))
        assertEquals(listOf(4L), ids("favoritos rio"))
        assertEquals(0, count("vídeos rio"))
        assertEquals(listOf(4L), ids("2022"))
    }

    @Test
    fun documentsFollowRenamesAndDeletes() = runTest {
        library()
        val album = db.albumDao().createAlbum(AlbumEntity(title = "Aniversário", createdAt = 2, sortOrder = 1), listOf(1), now = 2)
        assertEquals(0, count("aniversario"))
        assertEquals(1, index.refresh())
        assertEquals(listOf(1L), ids("aniversario"))
        assertEquals("nothing changed, nothing written", 0, index.refresh())
        db.albumDao().rename(album, "Festa")
        index.refresh()
        assertEquals(0, count("aniversario"))
        assertEquals(listOf(1L), ids("festa"))
        db.mediaDao().deleteAll(listOf(1))
        index.refresh()
        assertEquals(0, count("festa"))
    }

    @Test
    fun recognizersResumeWhereTheyStopped() = runTest {
        library()
        val seen = ArrayList<Uri>()
        val fake = object : ImageRecognizers {
            override suspend fun prepare() = true
            override suspend fun recognize(uri: Uri): Recognized {
                seen += uri
                return Recognized("Placa Pare", listOf("Car"))
            }
        }
        val context = ApplicationProvider.getApplicationContext<Context>()
        val indexer = SearchMlIndexer(context, db.searchDao(), fake, index)
        var calls = 0
        assertEquals(SearchMlIndexer.Outcome.STOPPED, indexer.run(60_000) { ++calls > 1 })
        assertEquals("one image read before the stop", 1, seen.size)
        assertEquals("the newest image goes first", Uri.parse("content://media/external_primary/images/media/1"), seen.single())
        assertEquals(SearchMlIndexer.Outcome.DONE, indexer.run(60_000) { false })
        assertEquals("videos and the trash are not read", 3, seen.size)
        assertEquals(SearchMlIndexer.Outcome.DONE, indexer.run(60_000) { false })
        assertEquals("images already read are skipped", 3, seen.size)
        assertEquals(listOf(1L, 2L, 4L), ids("carro").sorted())
        assertEquals(3, count("placa"))
        val unavailable = object : ImageRecognizers {
            override suspend fun prepare() = false
            override suspend fun recognize(uri: Uri): Recognized? = null
        }
        assertEquals(SearchMlIndexer.Outcome.UNAVAILABLE, SearchMlIndexer(context, db.searchDao(), unavailable, index).run(1) { false })
    }
}
