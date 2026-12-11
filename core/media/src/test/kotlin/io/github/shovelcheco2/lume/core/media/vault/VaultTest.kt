package io.github.shovelcheco2.lume.core.media.vault

import io.github.shovelcheco2.lume.core.database.LumeDatabase
import io.github.shovelcheco2.lume.core.database.model.AlbumEntity
import io.github.shovelcheco2.lume.core.database.model.MediaKind
import io.github.shovelcheco2.lume.core.database.model.VaultState
import io.github.shovelcheco2.lume.core.media.FakeMediaStore
import io.github.shovelcheco2.lume.core.media.inMemoryDb
import io.github.shovelcheco2.lume.core.media.row
import io.github.shovelcheco2.lume.core.media.sync.MediaSyncer
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class VaultTest {
    private lateinit var db: LumeDatabase
    private lateinit var store: FakeVaultStore
    private lateinit var public: FakePublicMedia
    private lateinit var vault: Vault
    private var now = 1_000_000_000L

    @Before
    fun setUp() {
        db = inMemoryDb()
        store = FakeVaultStore()
        public = FakePublicMedia()
        vault = Vault(db.vaultDao(), db.mediaDao(), store, public).also {
            it.clock = { now }
            it.zone = { ZoneOffset.UTC }
        }
    }

    @After
    fun tearDown() = db.close()

    private suspend fun photo(id: Long, name: String = "IMG_$id.jpg", favorite: Boolean = false) {
        public.put(id, name, "bytes-of-$id".toByteArray())
        db.mediaDao().upsertFromStore(listOf(row(id, name = name, favorite = favorite)))
    }

    private suspend fun hideAndConsent(vararg ids: Long): HideOutcome {
        val plan = vault.prepareHide(ids.toList())
        public.requested = plan.originalUris
        public.consent()
        return vault.completeHide(plan.batchId)
    }

    @Test
    fun consentSealsTheCopyAndAlbumsFollowTheItem() = runTest {
        photo(1, favorite = true)
        db.mediaDao().setCaption(1, "praia")
        val album = db.albumDao().createAlbum(AlbumEntity(title = "Viagem", createdAt = 1, sortOrder = 0, coverMediaId = 1), listOf(1), now = 2)

        val plan = vault.prepareHide(listOf(1L))
        assertEquals(listOf("content://media/external_primary/images/media/1"), plan.originalUris)
        assertTrue("nothing public changes before consent", "content://media/external_primary/images/media/1" in public.entries)
        public.requested = plan.originalUris
        public.consent()
        val outcome = vault.completeHide(plan.batchId)

        assertEquals(HideOutcome(1, 0), outcome)
        val item = db.vaultDao().inState(VaultState.SEALED).single()
        assertNull(db.mediaDao().get(1))
        val row = db.mediaDao().get(-item.id)!!
        assertEquals(VaultState.VOLUME, row.volume)
        assertTrue(row.isHidden)
        assertTrue(row.isFavorite)
        assertEquals("praia", row.caption)
        assertEquals(store.uri(item.fileName), row.uri)
        assertEquals("bytes-of-1", String(store.files.getValue(item.fileName)))
        assertEquals(listOf(-item.id), db.albumDao().existing(album, listOf(-item.id)))
        assertEquals(-item.id, db.albumDao().get(album)!!.coverMediaId)
    }

    @Test
    fun deniedConsentRollsBack() = runTest {
        photo(1)
        db.albumDao().createAlbum(AlbumEntity(title = "A", createdAt = 1, sortOrder = 0), listOf(1), now = 2)
        val plan = vault.prepareHide(listOf(1L))

        val outcome = vault.completeHide(plan.batchId)

        assertEquals(HideOutcome(0, 1), outcome)
        assertTrue(store.files.isEmpty())
        assertTrue(db.vaultDao().inState(VaultState.AWAITING_DELETE).isEmpty())
        assertFalse(db.mediaDao().get(1)!!.isHidden)
        assertTrue("content://media/external_primary/images/media/1" in public.entries)
    }

    @Test
    fun aCopyThatDoesNotVerifyIsNeverOfferedForDeletion() = runTest {
        photo(1)
        store.truncateWrites = true

        val plan = vault.prepareHide(listOf(1L))

        assertTrue(plan.isEmpty)
        assertEquals(1, plan.failed)
        assertTrue(store.files.isEmpty())
        assertTrue(db.vaultDao().fileNames().isEmpty())
    }

    @Test
    fun livePhotoHalvesMoveAndComeBackTogether() = runTest {
        photo(1, name = "IMG_0001.HEIC")
        public.put(2, "IMG_0001.MOV", "mov".toByteArray())
        db.mediaDao().upsertFromStore(listOf(row(2, name = "IMG_0001.MOV", mime = "video/quicktime", kind = MediaKind.VIDEO)))
        db.mediaDao().replacePairs(mapOf(1L to 2L))

        val plan = vault.prepareHide(listOf(1L))
        assertEquals(2, plan.originalUris.size)
        public.requested = plan.originalUris
        public.consent()
        vault.completeHide(plan.batchId)

        val sealed = db.vaultDao().inState(VaultState.SEALED)
        val still = sealed.single { it.mediaType == MediaKind.IMAGE }
        val mov = sealed.single { it.mediaType == MediaKind.VIDEO }
        assertEquals(-mov.id, db.mediaDao().get(-still.id)!!.pairedVideoId)
        assertEquals(-still.id, db.mediaDao().get(-mov.id)!!.pairedImageId)
        assertEquals("${mov.id}.mov", mov.fileName)

        public.put(50, "IMG_0001.HEIC", ByteArray(1))
        val result = vault.restore(listOf(-still.id))
        assertEquals(RestoreOutcome(2, 0), result)
        val names = public.entries.values.filter { it.id >= 1000 }.map { it.name }.sorted()
        assertEquals(listOf("IMG_0001 (1).HEIC", "IMG_0001 (1).MOV"), names)
        assertTrue(store.files.isEmpty())
        assertTrue(db.vaultDao().fileNames().isEmpty())
    }

    @Test
    fun restoreAvoidsNameCollisionsAndKeepsDateAndAlbums() = runTest {
        photo(1, favorite = true)
        val album = db.albumDao().createAlbum(AlbumEntity(title = "A", createdAt = 1, sortOrder = 0), listOf(1), now = 2)
        hideAndConsent(1)
        val vaultId = db.vaultDao().inState(VaultState.SEALED).single().id
        public.put(60, "IMG_1.jpg", ByteArray(3))

        val result = vault.restore(listOf(-vaultId))

        assertEquals(RestoreOutcome(1, 0), result)
        val restored = public.entries.values.single { it.id >= 1000 }
        assertEquals("IMG_1 (1).jpg", restored.name)
        assertEquals("DCIM/Camera/", restored.folder)
        assertEquals(row(1).dateTaken, restored.dateTaken)
        assertTrue(restored.favorite)
        assertFalse(restored.pending)
        assertEquals("bytes-of-1", String(restored.bytes))
        val media = db.mediaDao().get(restored.id)!!
        assertFalse(media.isHidden)
        assertEquals("IMG_1 (1).jpg", media.displayName)
        assertNull(db.mediaDao().get(-vaultId))
        assertEquals(listOf(restored.id), db.albumDao().existing(album, listOf(restored.id)))
        assertTrue(store.files.isEmpty())
    }

    @Test
    fun aFailedRestoreLeavesTheVaultCopy() = runTest {
        photo(1)
        hideAndConsent(1)
        val item = db.vaultDao().inState(VaultState.SEALED).single()
        public.failWritesAfter = 0

        val result = vault.restore(listOf(-item.id))

        assertEquals(RestoreOutcome(0, 1), result)
        assertTrue(public.entries.isEmpty())
        assertEquals(VaultState.SEALED, db.vaultDao().get(item.id)!!.state)
        assertNotNull(store.files[item.fileName])
        assertNotNull(db.mediaDao().get(-item.id))
    }

    @Test
    fun repairDiscardsACopyCutShort() = runTest {
        photo(1)
        vault.prepareHide(listOf(1L))
        val item = db.vaultDao().inState(VaultState.AWAITING_DELETE).single()
        db.vaultDao().setState(item.id, VaultState.COPYING, null)
        store.files["${item.fileName}.part"] = ByteArray(2)

        vault.repair()

        assertTrue(store.files.isEmpty())
        assertNull(db.vaultDao().get(item.id))
        assertFalse(db.mediaDao().get(1)!!.isHidden)
    }

    @Test
    fun repairSealsWhenTheOriginalIsGoneAndWaitsForAnOpenDialog() = runTest {
        photo(1)
        photo(2)
        val plan = vault.prepareHide(listOf(1L, 2L))
        public.entries.remove(plan.originalUris[0])

        now += 60_000
        vault.repair()

        assertEquals(1, db.vaultDao().inState(VaultState.SEALED).size)
        assertEquals("a dialog may still be open", 1, db.vaultDao().inState(VaultState.AWAITING_DELETE).size)

        now += Vault.GRACE_MS
        vault.repair()

        assertTrue(db.vaultDao().inState(VaultState.AWAITING_DELETE).isEmpty())
        assertEquals(1, store.files.size)
        assertFalse(db.mediaDao().get(2)!!.isHidden)
    }

    @Test
    fun repairNeverDecidesWithoutReadAccess() = runTest {
        photo(1)
        val plan = vault.prepareHide(listOf(1L))
        public.readable = false

        now += Vault.GRACE_MS * 2
        assertEquals(HideOutcome(0, 0, undecided = 1), vault.completeHide(plan.batchId))
        vault.repair()

        assertEquals(1, db.vaultDao().inState(VaultState.AWAITING_DELETE).size)
        assertEquals(1, store.files.size)
    }

    @Test
    fun repairFinishesOrUndoesARestoreCutShort() = runTest {
        photo(1)
        photo(2)
        hideAndConsent(1, 2)
        val (a, b) = db.vaultDao().inState(VaultState.SEALED)
        val pendingUri = public.insertPending("external_primary", false, "IMG_1.jpg", "image/jpeg", "DCIM/Camera/", 1)
        db.vaultDao().setState(a.id, VaultState.RESTORING, pendingUri)
        val doneUri = public.insertPending("external_primary", false, "IMG_2.jpg", "image/jpeg", "DCIM/Camera/", 1)
        public.write(doneUri, store.open(b.fileName))
        public.publish(doneUri, 1, false)
        db.vaultDao().setState(b.id, VaultState.RESTORING, doneUri)

        vault.repair()

        assertFalse(pendingUri in public.entries)
        assertEquals(VaultState.SEALED, db.vaultDao().get(a.id)!!.state)
        assertNull(db.vaultDao().get(b.id))
        assertFalse(store.files.containsKey(b.fileName))
        assertFalse(db.mediaDao().get(public.entries.getValue(doneUri).id)!!.isHidden)
    }

    @Test
    fun syncKeepsVaultRows() = runTest {
        photo(1)
        hideAndConsent(1)
        val vaultId = db.vaultDao().inState(VaultState.SEALED).single().id
        val source = FakeMediaStore().apply { put(row(3)) }

        MediaSyncer(source, db.mediaDao(), db.syncStateDao()).sync()
        db.mediaDao().setHidden(listOf(-vaultId), false)

        assertTrue(db.mediaDao().get(-vaultId)!!.isHidden)
        assertNotNull(db.mediaDao().get(3))
    }

    @Test
    fun deleteForeverRemovesFileRowAndMemberships() = runTest {
        photo(1)
        val album = db.albumDao().createAlbum(AlbumEntity(title = "A", createdAt = 1, sortOrder = 0), listOf(1), now = 2)
        hideAndConsent(1)
        val vaultId = db.vaultDao().inState(VaultState.SEALED).single().id

        assertEquals(1, vault.deleteForever(listOf(-vaultId)))

        assertTrue(store.files.isEmpty())
        assertNull(db.mediaDao().get(-vaultId))
        assertTrue(db.albumDao().existing(album, listOf(-vaultId)).isEmpty())
    }

    @Test
    fun legacyFlaggedItemsAreCountedUntilProtected() = runTest {
        photo(1)
        photo(2)
        db.mediaDao().setHidden(listOf(1L, 2L), true)
        assertEquals(listOf(1L, 2L), vault.legacyHiddenIds())

        hideAndConsent(1)

        assertEquals(listOf(2L), vault.legacyHiddenIds())
    }
}
