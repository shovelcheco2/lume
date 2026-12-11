package io.github.shovelcheco2.lume.core.media.vault

import android.content.IntentSender
import io.github.shovelcheco2.lume.core.database.dao.MediaDao
import io.github.shovelcheco2.lume.core.database.dao.VaultDao
import io.github.shovelcheco2.lume.core.database.model.MediaEntity
import io.github.shovelcheco2.lume.core.database.model.MediaKind
import io.github.shovelcheco2.lume.core.database.model.VaultItemEntity
import io.github.shovelcheco2.lume.core.database.model.VaultState
import io.github.shovelcheco2.lume.core.media.actions.DuplicateNaming
import io.github.shovelcheco2.lume.core.media.sync.DateKeys
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

data class HidePlan(val batchId: Long, val originalUris: List<String>, val failed: Int) {
    val isEmpty: Boolean get() = originalUris.isEmpty()
}

data class HideOutcome(val hidden: Int, val keptVisible: Int, val undecided: Int = 0)

data class RestoreOutcome(val restored: Int, val failed: Int)

/**
 * Hidden items live in app-private storage so other apps (and their cloud backups) stop seeing them.
 *
 * Hiding never risks the only copy: the file is copied in, synced and verified, recorded, and only then is the user
 * asked to delete the public original. Whether that happened is read back from MediaStore rather than trusted from
 * the dialog's result, so a crash or a killed process at any step is settled by [repair]: an original that is gone
 * seals the copy, one still there discards it. Restoring writes a new MediaStore entry first and deletes the vault
 * copy last.
 *
 * Vault media rows use id `-vaultId`, which no MediaStore id can take, and album memberships follow an item through
 * each id change.
 */
@Singleton
class Vault @Inject constructor(
    private val dao: VaultDao,
    private val mediaDao: MediaDao,
    private val store: VaultStore,
    private val public: PublicMedia,
) {
    var clock: () -> Long = System::currentTimeMillis
    var zone: () -> ZoneId = ZoneId::systemDefault
    private val mutex = Mutex()

    fun legacyHiddenCount(): Flow<Int> = dao.observeLegacyHiddenCount()

    suspend fun legacyHiddenIds(): List<Long> = dao.legacyHiddenIds()

    fun deleteRequest(plan: HidePlan): IntentSender = public.deleteRequest(plan.originalUris)

    suspend fun prepareHide(ids: Collection<Long>): HidePlan = mutex.withLock {
        val batchId = clock()
        val uris = ArrayList<String>()
        var failed = 0
        for (group in groups(ids)) {
            val copies = ArrayList<VaultItemEntity>(group.size)
            for (row in group) copyIn(row, batchId)?.let(copies::add) ?: break
            if (copies.size != group.size) {
                copies.forEach { discard(it) }
                failed += group.size
                continue
            }
            if (copies.size == 2) {
                dao.setPartner(copies[0].id, copies[1].id)
                dao.setPartner(copies[1].id, copies[0].id)
            }
            copies.forEach { dao.setState(it.id, VaultState.AWAITING_DELETE, null) }
            uris += group.map { it.uri }
        }
        HidePlan(batchId, uris, failed)
    }

    suspend fun completeHide(batchId: Long): HideOutcome = mutex.withLock {
        settle(dao.inBatch(batchId, VaultState.AWAITING_DELETE), rollBackPresent = true)
    }

    suspend fun restore(ids: Collection<Long>): RestoreOutcome = mutex.withLock {
        val (vaultIds, publicIds) = ids.partition { it < 0 }
        if (publicIds.isNotEmpty()) publicIds.chunked(400).forEach { mediaDao.setHidden(it, false) }
        var restored = publicIds.size
        var failed = 0
        for (group in vaultGroups(vaultIds.map { -it })) {
            val done = restoreGroup(group)
            if (done == null) {
                failed += group.size
            } else {
                finishRestore(done)
                restored += group.size
            }
        }
        RestoreOutcome(restored, failed)
    }

    suspend fun deleteForever(ids: Collection<Long>): Int = mutex.withLock {
        val items = vaultGroups(ids.filter { it < 0 }.map { -it }).flatten()
        if (items.isEmpty()) return@withLock 0
        dao.forget(items.map { it.id })
        items.forEach { store.delete(it.fileName) }
        items.size
    }

    suspend fun setFavorite(ids: Collection<Long>, favorite: Boolean) {
        dao.setFavorite(ids.filter { it < 0 }, favorite)
    }

    /**
     * Brings the vault back to a consistent state after the process died mid-operation. A batch whose dialog may
     * still be on screen (younger than [GRACE_MS]) keeps its copies when the originals are still there.
     */
    suspend fun repair(): Unit = mutex.withLock {
        dao.inState(VaultState.COPYING).forEach { discard(it) }
        val now = clock()
        val awaiting = dao.inState(VaultState.AWAITING_DELETE)
        settle(awaiting.filter { now - it.createdAt >= GRACE_MS }, rollBackPresent = true)
        settle(awaiting.filter { now - it.createdAt < GRACE_MS }, rollBackPresent = false)
        dao.inState(VaultState.RESTORING).forEach { repairRestore(it) }
        dao.inState(VaultState.SEALED).forEach { item ->
            if (dao.media(-item.id) == null) dao.putMedia(snapshot(item).copy(id = -item.id))
        }
        val known = dao.fileNames().toHashSet()
        store.names().filterNot { it in known }.forEach(store::delete)
    }

    suspend fun completeAll(): HideOutcome = mutex.withLock {
        settle(dao.inState(VaultState.AWAITING_DELETE), rollBackPresent = true)
    }

    private suspend fun groups(ids: Collection<Long>): List<List<MediaEntity>> {
        val rows = ids.distinct().chunked(CHUNK).flatMap { mediaDao.getAll(it) }
            .filter { it.volume != VaultState.VOLUME && !it.isTrashed }
        val seen = HashSet<Long>()
        val out = ArrayList<List<MediaEntity>>()
        for (row in rows) {
            if (row.id in seen) continue
            val still = row.pairedImageId?.let { mediaDao.get(it) } ?: row
            val video = still.pairedVideoId?.let { mediaDao.get(it) }
            val group = listOfNotNull(still, video).filter { it.volume != VaultState.VOLUME && !it.isTrashed }.distinctBy { it.id }
            if (group.isEmpty() || group.any { it.id in seen }) continue
            group.forEach { seen += it.id }
            out += group
        }
        return out
    }

    private suspend fun copyIn(row: MediaEntity, batchId: Long): VaultItemEntity? {
        val draft = VaultItemEntity(
            state = VaultState.COPYING,
            batchId = batchId,
            fileName = "",
            sha256 = null,
            sizeBytes = 0,
            originalId = row.id,
            originalUri = row.uri,
            volume = row.volume,
            relativePath = row.relativePath,
            displayName = row.displayName,
            mimeType = row.mimeType,
            mediaType = row.mediaType,
            dateTaken = row.dateTaken,
            dateModified = row.dateModified,
            orientation = row.orientation,
            width = row.width,
            height = row.height,
            durationMs = row.durationMs,
            isFavorite = row.isFavorite,
            partnerId = null,
            restoreUri = null,
            createdAt = clock(),
        )
        val id = dao.insert(draft)
        val item = draft.copy(id = id, fileName = VaultFiles.fileName(id, row.mimeType, row.displayName))
        dao.update(item)
        val written = runCatching { public.open(row.uri)?.use { store.write(item.fileName, it) } }.getOrNull()
        val onDisk = written?.let { runCatching { store.digest(item.fileName) }.getOrNull() }
        val sourceSize = written?.let { public.size(row.uri) }
        val verified = written != null && written.size > 0 && onDisk == written &&
            (sourceSize == null || sourceSize == written.size)
        if (!verified) {
            discard(item)
            return null
        }
        val copied = item.copy(sha256 = written!!.sha256, sizeBytes = written.size)
        dao.update(copied)
        return copied
    }

    /**
     * Seals rows whose original is gone. With [rollBackPresent], rows whose original is still there are discarded
     * (the user declined); otherwise they wait. Rows MediaStore cannot answer for always wait.
     */
    private suspend fun settle(rows: List<VaultItemEntity>, rollBackPresent: Boolean): HideOutcome {
        if (rows.isEmpty()) return HideOutcome(0, 0)
        val gone = ArrayList<VaultItemEntity>()
        var kept = 0
        var undecided = 0
        for (item in rows) {
            when (public.exists(item.originalUri)) {
                false -> gone += item
                true -> if (rollBackPresent) {
                    discard(item)
                    kept++
                } else {
                    undecided++
                }
                null -> undecided++
            }
        }
        seal(gone)
        return HideOutcome(gone.size, kept, undecided)
    }

    private suspend fun seal(items: List<VaultItemEntity>) {
        if (items.isEmpty()) return
        val sealing = items.mapTo(HashSet()) { it.id }
        val moves = items.map { item ->
            val partner = item.partnerId?.takeIf { p -> p in sealing || dao.get(p)?.state == VaultState.SEALED }
            val base = dao.media(item.originalId) ?: snapshot(item)
            item.originalId to base.copy(
                id = -item.id,
                volume = VaultState.VOLUME,
                uri = store.uri(item.fileName),
                sizeBytes = item.sizeBytes,
                isHidden = true,
                isTrashed = false,
                generation = 0,
                pairedVideoId = partner?.takeIf { item.mediaType == MediaKind.IMAGE }?.let { -it },
                pairedImageId = partner?.takeIf { item.mediaType == MediaKind.VIDEO }?.let { -it },
            )
        }
        dao.swapMedia(moves) {
            items.forEach { dao.setState(it.id, VaultState.SEALED, null) }
            // The other half stayed public (the user kept it): it is a single item now.
            items.filter { it.partnerId != null && it.partnerId !in sealing && dao.get(it.partnerId!!)?.state != VaultState.SEALED }
                .forEach { dao.setPartner(it.id, null) }
        }
    }

    /** Drops a copy that never became the only one. File first: a row without a file is the state repair expects. */
    private suspend fun discard(item: VaultItemEntity) {
        if (item.fileName.isNotEmpty()) store.delete(item.fileName)
        dao.delete(item.id)
    }

    private suspend fun vaultGroups(vaultIds: Collection<Long>): List<List<VaultItemEntity>> {
        val items = vaultIds.distinct().chunked(CHUNK).flatMap { dao.getAll(it) }.filter { it.state == VaultState.SEALED }
        val seen = HashSet<Long>()
        val out = ArrayList<List<VaultItemEntity>>()
        for (item in items) {
            if (item.id in seen) continue
            val partner = item.partnerId?.let { dao.get(it) }?.takeIf { it.state == VaultState.SEALED }
            val group = listOfNotNull(item, partner).sortedBy { it.mediaType }
            group.forEach { seen += it.id }
            out += group
        }
        return out
    }

    private suspend fun restoreGroup(group: List<VaultItemEntity>): List<Pair<VaultItemEntity, Published>>? {
        val first = group.first()
        val folder = DuplicateNaming.folder(first.relativePath, isVideo = group.any { it.mediaType == MediaKind.VIDEO })
        for (volume in listOf(first.volume, PRIMARY).distinct()) {
            // Named together before anything is inserted, so a Live Photo's halves share one number.
            val names = VaultNaming.restoreNames(group.map { it.displayName }, public.namesIn(volume, folder))
            val done = ArrayList<Pair<VaultItemEntity, Published>>(group.size)
            var refused = false
            for ((i, item) in group.withIndex()) {
                val uri = public.insertPending(volume, item.mediaType == MediaKind.VIDEO, names[i], item.mimeType, folder, item.dateTaken)
                if (uri == null) {
                    refused = true
                    break
                }
                val published = restoreInto(item, uri) ?: break
                done += item to published
            }
            if (done.size == group.size) return done
            done.forEach { (item, published) ->
                public.delete(published.uri)
                dao.setState(item.id, VaultState.SEALED, null)
            }
            // Only a refused insert (volume gone, folder not allowed) is worth another volume; a failed copy is not.
            if (!refused || done.isNotEmpty()) return null
        }
        return null
    }

    private suspend fun restoreInto(item: VaultItemEntity, uri: String): Published? {
        dao.setState(item.id, VaultState.RESTORING, uri)
        val written = runCatching { store.open(item.fileName).use { public.write(uri, it) } }.getOrNull()
        val favorite = dao.media(-item.id)?.isFavorite ?: item.isFavorite
        val published = if (written == item.sizeBytes) public.publish(uri, item.dateTaken, favorite) else null
        if (published == null || published.sizeBytes != item.sizeBytes) {
            public.delete(uri)
            dao.setState(item.id, VaultState.SEALED, null)
            return null
        }
        return published
    }

    private suspend fun finishRestore(done: List<Pair<VaultItemEntity, Published>>) {
        val newIds = done.associate { (item, p) -> item.id to p.id }
        val moves = done.map { (item, p) ->
            val base = dao.media(-item.id) ?: snapshot(item)
            val partner = item.partnerId?.let { newIds[it] }
            -item.id to base.copy(
                id = p.id,
                volume = p.volume,
                uri = p.uri,
                displayName = p.displayName,
                relativePath = p.relativePath,
                bucketId = p.bucketId,
                bucketName = p.bucketName,
                sizeBytes = p.sizeBytes,
                dateAdded = p.dateAdded,
                isHidden = false,
                isTrashed = false,
                generation = 0,
                pairedVideoId = partner?.takeIf { item.mediaType == MediaKind.IMAGE },
                pairedImageId = partner?.takeIf { item.mediaType == MediaKind.VIDEO },
            )
        }
        dao.swapMedia(moves) { done.forEach { dao.delete(it.first.id) } }
        // Last: until here the vault copy is still the fallback.
        done.forEach { store.delete(it.first.fileName) }
    }

    private suspend fun repairRestore(item: VaultItemEntity) {
        val uri = item.restoreUri
        if (uri == null) {
            dao.setState(item.id, VaultState.SEALED, null)
            return
        }
        when (public.isPending(uri)) {
            true -> {
                public.delete(uri)
                dao.setState(item.id, VaultState.SEALED, null)
            }
            false -> {
                val info = public.info(uri)
                if (info != null && info.sizeBytes == item.sizeBytes) {
                    finishRestore(listOf(item to info))
                } else {
                    public.delete(uri)
                    dao.setState(item.id, VaultState.SEALED, null)
                }
            }
            null -> if (public.exists(uri) == false) dao.setState(item.id, VaultState.SEALED, null)
        }
    }

    private fun snapshot(item: VaultItemEntity) = MediaEntity(
        id = item.originalId,
        volume = item.volume,
        uri = item.originalUri,
        displayName = item.displayName,
        mimeType = item.mimeType,
        mediaType = item.mediaType,
        dateTaken = item.dateTaken,
        dateAdded = item.createdAt / 1000,
        dateModified = item.dateModified,
        localDay = DateKeys.localDay(item.dateTaken, zone()),
        width = item.width,
        height = item.height,
        orientation = item.orientation,
        durationMs = item.durationMs,
        sizeBytes = item.sizeBytes,
        bucketId = 0,
        bucketName = null,
        relativePath = item.relativePath,
        isFavorite = item.isFavorite,
        isTrashed = false,
        generation = 0,
        isHidden = true,
    )

    companion object {
        /** How long a delete dialog may plausibly still be open when the process restarts. */
        const val GRACE_MS = 30 * 60 * 1000L
        private const val CHUNK = 900
        private const val PRIMARY = "external_primary"
    }
}
