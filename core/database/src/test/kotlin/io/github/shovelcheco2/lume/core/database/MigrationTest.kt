package io.github.shovelcheco2.lume.core.database

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import io.github.shovelcheco2.lume.core.database.model.AlbumEntity
import io.github.shovelcheco2.lume.core.database.model.EditRecipeEntity
import io.github.shovelcheco2.lume.core.database.model.FaceEntity
import io.github.shovelcheco2.lume.core.database.model.FaceScanEntity
import io.github.shovelcheco2.lume.core.database.model.MediaHashEntity
import io.github.shovelcheco2.lume.core.database.model.PersonEntity
import io.github.shovelcheco2.lume.core.database.model.MemoryEntity
import io.github.shovelcheco2.lume.core.database.model.SearchFtsEntity
import io.github.shovelcheco2.lume.core.database.model.SearchMlEntity
import io.github.shovelcheco2.lume.core.database.model.LiveTextEntity
import io.github.shovelcheco2.lume.core.database.model.TripExclusionEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Every version bump adds a case here: open the old schema with real data, migrate, validate, read it back. */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private val dbName = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), LumeDatabase::class.java)

    @Test
    fun migrate1To2KeepsUserData() = runTest {
        helper.createDatabase(dbName, 1).use { db ->
            db.execSQL(
                "INSERT INTO media (id, volume, uri, displayName, mimeType, mediaType, dateTaken, dateAdded, " +
                    "dateModified, localDay, width, height, orientation, durationMs, sizeBytes, bucketId, bucketName, " +
                    "relativePath, isFavorite, isTrashed, generation, isHidden, motionState) VALUES " +
                    "(7, 'external_primary', 'content://media/external_primary/images/media/7', 'IMG_7.jpg', " +
                    "'image/jpeg', 0, 1000, 1, 1, 20240101, 4000, 3000, 0, 0, 10, 5, 'Camera', 'DCIM/Camera/', " +
                    "1, 0, 3, 1, 2)",
            )
            db.execSQL("INSERT INTO sync_state VALUES ('external_primary', 'v1', 3, 10, 10)")
        }

        helper.runMigrationsAndValidate(dbName, 2, true, LumeMigrations.MIGRATION_1_2).use { db ->
            db.query("SELECT isHidden, motionState, isFavorite, caption, isScreenshot, placeCountry, metaScannedStamp FROM media WHERE id = 7").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(1, c.getInt(0))
                assertEquals(2, c.getInt(1))
                assertEquals(1, c.getInt(2))
                assertTrue(c.isNull(3))
                assertEquals(0, c.getInt(4))
                assertTrue(c.isNull(5))
                assertEquals(-1L, c.getLong(6))
            }
            db.query("SELECT COUNT(*) FROM sync_state").use { c ->
                c.moveToFirst()
                assertEquals("forces a full sync to fill the new flags", 0, c.getInt(0))
            }
        }

        val room = Room.databaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LumeDatabase::class.java, dbName)
            .addMigrations(*LumeMigrations.ALL)
            .addCallback(LumeMigrations.CALLBACK)
            .allowMainThreadQueries()
            .build()
        try {
            val item = room.mediaDao().get(7)!!
            assertTrue(item.isHidden)
            assertNull(item.caption)
            assertFalse(item.isScreenshot)
            assertEquals(
                LumeDatabase.DEFAULT_PINNED_KEYS,
                room.collectionPrefsDao().observePinned().first().map { it.key },
            )
            val album = room.albumDao().createAlbum(
                AlbumEntity(title = "Viagem", createdAt = 1, sortOrder = 0),
                listOf(7),
                now = 2,
            )
            assertEquals("hidden items are not counted", 0, room.albumDao().observeRow(album).first()!!.count)
        } finally {
            room.close()
        }
    }

    @Test
    fun migrate2To3KeepsHiddenFlagsAndAlbums() = runTest {
        val name = "migration-2-3.db"
        helper.createDatabase(name, 2).use { db ->
            db.execSQL(
                "INSERT INTO media (id, volume, uri, displayName, mimeType, mediaType, dateTaken, dateAdded, " +
                    "dateModified, localDay, width, height, orientation, durationMs, sizeBytes, bucketId, bucketName, " +
                    "relativePath, isFavorite, isTrashed, generation, isHidden, caption) VALUES " +
                    "(7, 'external_primary', 'content://media/external_primary/images/media/7', 'IMG_7.jpg', " +
                    "'image/jpeg', 0, 1000, 1, 1, 20240101, 4000, 3000, 0, 0, 10, 5, 'Camera', 'DCIM/Camera/', " +
                    "0, 0, 3, 1, 'nota')",
            )
            db.execSQL("INSERT INTO album (id, title, createdAt, sortOrder, isFolder) VALUES (1, 'A', 1, 0, 0)")
            db.execSQL("INSERT INTO album_item (albumId, mediaId, addedAt, position) VALUES (1, 7, 1, 0)")
        }

        helper.runMigrationsAndValidate(name, 3, true, *LumeMigrations.ALL).use { db ->
            db.query("SELECT COUNT(*) FROM vault_item").use { c ->
                c.moveToFirst()
                assertEquals(0, c.getInt(0))
            }
        }

        val room = Room.databaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LumeDatabase::class.java, name)
            .addMigrations(*LumeMigrations.ALL)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals("nota", room.mediaDao().get(7)!!.caption)
            assertEquals("flagged items wait to be protected", listOf(7L), room.vaultDao().legacyHiddenIds())
            assertEquals(listOf(7L), room.albumDao().existing(1, listOf(7)))
        } finally {
            room.close()
        }
    }

    @Test
    fun migrate3To4AddsMemoriesAndKeepsData() = runTest {
        val name = "migration-3-4.db"
        helper.createDatabase(name, 3).use { db ->
            db.execSQL(
                "INSERT INTO media (id, volume, uri, displayName, mimeType, mediaType, dateTaken, dateAdded, " +
                    "dateModified, localDay, width, height, orientation, durationMs, sizeBytes, bucketId, bucketName, " +
                    "relativePath, isFavorite, isTrashed, generation, isHidden, caption) VALUES " +
                    "(7, 'external_primary', 'content://media/external_primary/images/media/7', 'IMG_7.jpg', " +
                    "'image/jpeg', 0, 1000, 1, 1, 20240101, 4000, 3000, 0, 0, 10, 5, 'Camera', 'DCIM/Camera/', " +
                    "1, 0, 3, 0, 'nota')",
            )
            db.execSQL("INSERT INTO album (id, title, createdAt, sortOrder, isFolder) VALUES (1, 'A', 1, 0, 0)")
            db.execSQL("INSERT INTO album_item (albumId, mediaId, addedAt, position) VALUES (1, 7, 1, 0)")
        }

        helper.runMigrationsAndValidate(name, 4, true, LumeMigrations.MIGRATION_3_4).use { db ->
            for (table in listOf("memory", "memory_item", "media_feature")) {
                db.query("SELECT COUNT(*) FROM $table").use { c ->
                    c.moveToFirst()
                    assertEquals(table, 0, c.getInt(0))
                }
            }
        }

        val room = Room.databaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LumeDatabase::class.java, name)
            .addMigrations(*LumeMigrations.ALL)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals("nota", room.mediaDao().get(7)!!.caption)
            assertEquals(listOf(7L), room.albumDao().existing(1, listOf(7)))
            val dao = room.memoryDao()
            val id = dao.insertWithItems(
                MemoryEntity(
                    key = "day:20240101", kind = "OnThisDay", subject = null, title = "Neste Dia", subtitle = null,
                    fromDay = 20240101, toDay = 20240101, startDate = 1000, endDate = 1000, coverId = 7,
                    keyIds = "7", music = null, look = "Natural", duration = "Medium", fullVideos = null,
                    feedback = 2, score = 1.0, createdAt = 1, generatedAt = 1,
                ),
                listOf(7, 7),
            )
            assertEquals(listOf(7L), dao.itemIds(id))
            assertTrue("blocked memories are not listed", dao.observeVisible().first().isEmpty())
            dao.clearFeedback()
            assertEquals(1, dao.observeVisible().first().single().itemCount)
            dao.delete(listOf(id))
            assertTrue("items go with their memory", dao.rawItemIds(id).isEmpty())
        } finally {
            room.close()
        }
    }

    @Test
    fun migrate4To5AddsSearchAndKeepsData() = runTest {
        val name = "migration-4-5.db"
        helper.createDatabase(name, 4).use { db ->
            db.execSQL(
                "INSERT INTO media (id, volume, uri, displayName, mimeType, mediaType, dateTaken, dateAdded, " +
                    "dateModified, localDay, width, height, orientation, durationMs, sizeBytes, bucketId, bucketName, " +
                    "relativePath, isFavorite, isTrashed, generation, isHidden, caption, placeCity, placeCountry) VALUES " +
                    "(7, 'external_primary', 'content://media/external_primary/images/media/7', 'IMG_7.jpg', " +
                    "'image/jpeg', 0, 1000, 1, 5, 20240101, 4000, 3000, 0, 0, 10, 5, 'Camera', 'DCIM/Camera/', " +
                    "1, 0, 3, 0, 'nota', 'São Paulo', 'BR')",
            )
            db.execSQL("INSERT INTO album (id, title, createdAt, sortOrder, isFolder) VALUES (1, 'Férias', 1, 0, 0)")
            db.execSQL("INSERT INTO album_item (albumId, mediaId, addedAt, position) VALUES (1, 7, 1, 0)")
        }

        helper.runMigrationsAndValidate(name, 5, true, LumeMigrations.MIGRATION_4_5).use { db ->
            for (table in listOf("search_fts", "search_ml", "geo_cache", "search_recent")) {
                db.query("SELECT COUNT(*) FROM $table").use { c ->
                    c.moveToFirst()
                    assertEquals(table, 0, c.getInt(0))
                }
            }
        }

        val room = Room.databaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LumeDatabase::class.java, name)
            .addMigrations(*LumeMigrations.ALL)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals("nota", room.mediaDao().get(7)!!.caption)
            val search = room.searchDao()
            assertEquals("the whole library waits for the recognizers", 1, search.mlCandidates(1, 10).size)
            val source = search.docSources(Long.MIN_VALUE, 10).single()
            assertEquals("Férias", source.albums)
            assertNull("no document yet", source.docName)
            search.replaceDocs(listOf(SearchFtsEntity(7, "img 7", "sao paulo", "ferias", "", "", "nota")))
            search.replaceDocs(listOf(SearchFtsEntity(7, "img 7", "sao paulo", "ferias", "recibo", "", "nota")))
            room.openHelper.readableDatabase.query("SELECT rowid FROM search_fts WHERE search_fts MATCH 'ferias* recib*'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(7L, c.getLong(0))
                assertFalse("replacing keeps one document", c.moveToNext())
            }
            search.upsertMl(listOf(SearchMlEntity(7, stamp = 5, version = 1, ocr = "Recibo", labels = "")))
            assertTrue(search.mlCandidates(1, 10).isEmpty())
            assertEquals("a newer vocabulary reads it again", 1, search.mlCandidates(2, 10).size)
            assertEquals("São Paulo", search.observePlaces().first().single().city)
            room.mediaDao().deleteAll(listOf(7))
            search.prune()
            room.openHelper.readableDatabase.query("SELECT COUNT(*) FROM search_fts").use { c ->
                c.moveToFirst()
                assertEquals(0, c.getInt(0))
            }
        } finally {
            room.close()
        }
    }

    @Test
    fun freshInstallSeedsPinned() = runTest {
        val room = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LumeDatabase::class.java)
            .addCallback(LumeMigrations.CALLBACK)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(LumeDatabase.DEFAULT_PINNED_KEYS, room.collectionPrefsDao().observePinned().first().map { it.key })
        } finally {
            room.close()
        }
    }

    @Test
    fun migrate5To6AddsPeopleAndKeepsData() = runTest {
        val name = "migration-5-6.db"
        helper.createDatabase(name, 5).use { db ->
            db.execSQL(
                "INSERT INTO media (id, volume, uri, displayName, mimeType, mediaType, dateTaken, dateAdded, " +
                    "dateModified, localDay, width, height, orientation, durationMs, sizeBytes, bucketId, bucketName, " +
                    "relativePath, isFavorite, isTrashed, generation, isHidden, caption) VALUES " +
                    "(7, 'external_primary', 'content://media/external_primary/images/media/7', 'IMG_7.jpg', " +
                    "'image/jpeg', 0, 1000, 1, 5, 20240101, 4000, 3000, 0, 0, 10, 5, 'Camera', 'DCIM/Camera/', " +
                    "1, 0, 3, 0, 'nota')",
            )
            db.execSQL("INSERT INTO search_ml (mediaId, stamp, version, ocr, labels) VALUES (7, 5, 1, 'Recibo', '')")
        }

        helper.runMigrationsAndValidate(name, 6, true, LumeMigrations.MIGRATION_5_6).use { db ->
            for (table in listOf("person", "face", "face_scan")) {
                db.query("SELECT COUNT(*) FROM $table").use { c ->
                    c.moveToFirst()
                    assertEquals(table, 0, c.getInt(0))
                }
            }
        }

        val room = Room.databaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LumeDatabase::class.java, name)
            .addMigrations(*LumeMigrations.ALL)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals("nota", room.mediaDao().get(7)!!.caption)
            assertTrue("text already read is kept", room.searchDao().mlCandidates(1, 10).isEmpty())
            val people = room.peopleDao()
            assertEquals("every image waits for the face detector", 1, people.scanCandidates(1, 10).size)

            val id = people.insertPerson(PersonEntity(createdAt = 1))
            val face = FaceEntity(
                mediaId = 7, boxLeft = 0.1f, boxTop = 0.2f, boxRight = 0.3f, boxBottom = 0.4f, quality = 0.9f,
                embedding = ByteArray(8), personId = id,
            )
            people.replaceFaces(listOf(FaceScanEntity(7, stamp = 5, version = 1, faces = 1)), listOf(face))
            assertTrue(people.scanCandidates(1, 10).isEmpty())
            people.refreshKeyFaces()
            val row = people.observePeople(minPhotos = 1).first().single()
            assertEquals(1, row.photoCount)
            assertEquals(7L, row.keyMediaId)
            assertEquals(0.1f, row.keyLeft!!, 0f)

            people.rename(id, "Ana")
            people.removeFromPerson(id, listOf(7))
            assertTrue("a named person with no photo is not listed", people.observePeople(1).first().isEmpty())
            assertEquals(id, people.vectors().single().rejectedPersonId)
            people.deleteEmptyAutomatic()
            assertEquals("the user named it, so it stays", "Ana", people.person(id)!!.name)
        } finally {
            room.close()
        }
    }

    @Test
    fun migrate6To7AddsHashesAndKeepsData() = runTest {
        val name = "migration-6-7.db"
        helper.createDatabase(name, 6).use { db ->
            db.execSQL(
                "INSERT INTO media (id, volume, uri, displayName, mimeType, mediaType, dateTaken, dateAdded, " +
                    "dateModified, localDay, width, height, orientation, durationMs, sizeBytes, bucketId, bucketName, " +
                    "relativePath, isFavorite, isTrashed, generation, isHidden, caption) VALUES " +
                    "(7, 'external_primary', 'content://media/external_primary/images/media/7', 'IMG_7.jpg', " +
                    "'image/jpeg', 0, 1000, 1, 5, 20240101, 4000, 3000, 0, 0, 10, 5, 'Camera', 'DCIM/Camera/', " +
                    "1, 0, 3, 0, 'nota')",
            )
            db.execSQL("INSERT INTO person (id, name, createdAt) VALUES (1, 'Ana', 1)")
        }

        helper.runMigrationsAndValidate(name, 7, true, LumeMigrations.MIGRATION_6_7).use { db ->
            db.query("SELECT COUNT(*) FROM media_hash").use { c ->
                c.moveToFirst()
                assertEquals(0, c.getInt(0))
            }
        }

        val room = Room.databaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LumeDatabase::class.java, name)
            .addMigrations(*LumeMigrations.ALL)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals("nota", room.mediaDao().get(7)!!.caption)
            assertEquals("Ana", room.peopleDao().person(1)!!.name)
            val dao = room.duplicatesDao()
            assertEquals(1, dao.candidates(10).size)
            dao.upsert(listOf(MediaHashEntity(7, stamp = 5, h0 = 1, h1 = 2, h2 = 3, h3 = -1)))
            assertTrue(dao.candidates(10).isEmpty())
            assertEquals(-1L, dao.observeHashed().first().single().h3)
        } finally {
            room.close()
        }
    }

    @Test
    fun migrate7To8AddsIsMeAndKeepsPeople() = runTest {
        val name = "migration-7-8.db"
        helper.createDatabase(name, 7).use { db ->
            db.execSQL("INSERT INTO person (id, name, createdAt) VALUES (1, 'Ana', 1)")
            db.execSQL("INSERT INTO person (id, name, createdAt) VALUES (2, 'Bia', 2)")
        }

        helper.runMigrationsAndValidate(name, 8, true, LumeMigrations.MIGRATION_7_8).use { db ->
            db.query("SELECT COUNT(*) FROM person WHERE isMe = 0").use { c ->
                c.moveToFirst()
                assertEquals(2, c.getInt(0))
            }
        }

        val room = Room.databaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LumeDatabase::class.java, name)
            .addMigrations(*LumeMigrations.ALL)
            .allowMainThreadQueries()
            .build()
        try {
            val people = room.peopleDao()
            assertEquals("Ana", people.person(1)!!.name)
            people.setMe(1, true)
            people.setMe(2, true)
            assertEquals(false, people.person(1)!!.isMe)
            assertEquals(true, people.person(2)!!.isMe)
            people.setMe(2, false)
            assertEquals(false, people.person(2)!!.isMe)
        } finally {
            room.close()
        }
    }

    @Test
    fun migrate8To9AddsEditRecipesAndKeepsData() = runTest {
        val name = "migration-8-9.db"
        helper.createDatabase(name, 8).use { db ->
            db.execSQL(
                "INSERT INTO media (id, volume, uri, displayName, mimeType, mediaType, dateTaken, dateAdded, " +
                    "dateModified, localDay, width, height, orientation, durationMs, sizeBytes, bucketId, bucketName, " +
                    "relativePath, isFavorite, isTrashed, generation, isHidden, caption) VALUES " +
                    "(7, 'external_primary', 'content://media/external_primary/images/media/7', 'IMG_7.jpg', " +
                    "'image/jpeg', 0, 1000, 1, 5, 20240101, 4000, 3000, 0, 0, 10, 5, 'Camera', 'DCIM/Camera/', " +
                    "1, 0, 3, 0, 'nota')",
            )
            db.execSQL("INSERT INTO person (id, name, createdAt, isMe) VALUES (1, 'Ana', 1, 1)")
        }

        helper.runMigrationsAndValidate(name, 9, true, LumeMigrations.MIGRATION_8_9).use { db ->
            db.query("SELECT COUNT(*) FROM edit_recipe").use { c ->
                c.moveToFirst()
                assertEquals(0, c.getInt(0))
            }
        }

        val room = Room.databaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LumeDatabase::class.java, name)
            .addMigrations(*LumeMigrations.ALL)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals("nota", room.mediaDao().get(7)!!.caption)
            assertEquals(true, room.peopleDao().person(1)!!.isMe)
            val dao = room.editDao()
            assertNull(dao.get(7))
            dao.upsert(EditRecipeEntity(7, "v=1;a.exposure=0.5", sourceStamp = 5, updatedAt = 10))
            dao.upsert(EditRecipeEntity(7, "v=1;a.exposure=0.25", sourceStamp = 5, updatedAt = 11))
            assertEquals("v=1;a.exposure=0.25", dao.observe(7).first()!!.recipe)
            assertEquals(listOf(7L), dao.observeEditedIds().first())
            dao.delete(7)
            assertTrue(dao.observeEditedIds().first().isEmpty())
        } finally {
            room.close()
        }
    }

    @Test
    fun migrate9To10AddsTripExclusions() = runTest {
        val name = "migration-9-10.db"
        helper.createDatabase(name, 9).use { db ->
            db.execSQL(
                "INSERT INTO media (id, volume, uri, displayName, mimeType, mediaType, dateTaken, dateAdded, " +
                    "dateModified, localDay, width, height, orientation, durationMs, sizeBytes, bucketId, bucketName, " +
                    "relativePath, isFavorite, isTrashed, generation, isHidden) VALUES " +
                    "(7, 'external_primary', 'content://media/external_primary/images/media/7', 'IMG_7.jpg', " +
                    "'image/jpeg', 0, 1000, 1, 5, 20240101, 4000, 3000, 0, 0, 10, 5, 'Camera', 'DCIM/Camera/', " +
                    "1, 0, 3, 0)",
            )
        }

        helper.runMigrationsAndValidate(name, 10, true, LumeMigrations.MIGRATION_9_10).use { db ->
            db.query("SELECT COUNT(*) FROM trip_exclusion").use { c ->
                c.moveToFirst()
                assertEquals(0, c.getInt(0))
            }
        }

        val room = Room.databaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LumeDatabase::class.java, name)
            .addMigrations(*LumeMigrations.ALL)
            .allowMainThreadQueries()
            .build()
        try {
            assertTrue(room.mediaDao().get(7)!!.isFavorite)
            val dao = room.tripDao()
            dao.exclude(listOf(TripExclusionEntity(7)))
            dao.exclude(listOf(TripExclusionEntity(7)))
            assertEquals(listOf(7L), dao.excludedIds())
            dao.restoreRange(20240101, 20240101)
            assertTrue(dao.excludedIds().isEmpty())
        } finally {
            room.close()
        }
    }

    @Test
    fun migrate10To11AddsLiveText() = runTest {
        val name = "migration-10-11.db"
        helper.createDatabase(name, 10).use { db ->
            db.execSQL("INSERT INTO search_ml (mediaId, stamp, version, ocr, labels) VALUES (7, 5, 1, 'recibo', '')")
        }

        helper.runMigrationsAndValidate(name, 11, true, LumeMigrations.MIGRATION_10_11).use { db ->
            db.query("SELECT COUNT(*) FROM live_text").use { c ->
                c.moveToFirst()
                assertEquals(0, c.getInt(0))
            }
        }

        val room = Room.databaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LumeDatabase::class.java, name)
            .addMigrations(*LumeMigrations.ALL)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = room.searchDao()
            dao.upsertLiveText(LiveTextEntity(7, 5, 1, byteArrayOf(1, 2, 3)))
            dao.upsertLiveText(LiveTextEntity(7, 6, 1, byteArrayOf(4)))
            val row = dao.liveText(7)!!
            assertEquals(6L, row.stamp)
            assertEquals(listOf<Byte>(4), row.data.toList())
        } finally {
            room.close()
        }
    }
}
