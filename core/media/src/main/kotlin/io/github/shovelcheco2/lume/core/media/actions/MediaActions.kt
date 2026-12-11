package io.github.shovelcheco2.lume.core.media.actions

import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.database.dao.MediaDao
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.sync.MediaSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

interface MediaActions {
    fun trashRequest(items: Collection<MediaItem>, trashed: Boolean = true): IntentSender
    fun favoriteRequest(items: Collection<MediaItem>, favorite: Boolean): IntentSender

    fun deleteRequest(items: Collection<MediaItem>): IntentSender

    /**
     * App-only flag; Live Photo companions follow their still. Other apps still see flagged items: hiding goes
     * through `VaultRequests`, which moves them into the vault. Kept for unflagging legacy items.
     */
    suspend fun setHidden(ids: Collection<Long>, hidden: Boolean)

    suspend fun duplicate(item: MediaItem): Uri?

    fun onRequestCompleted()
}

class MediaStoreActions @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dao: MediaDao,
    private val sync: MediaSync,
) : MediaActions {
    private val resolver get() = context.contentResolver

    override fun trashRequest(items: Collection<MediaItem>, trashed: Boolean): IntentSender =
        MediaStore.createTrashRequest(resolver, uris(items), trashed).intentSender

    override fun favoriteRequest(items: Collection<MediaItem>, favorite: Boolean): IntentSender =
        MediaStore.createFavoriteRequest(resolver, items.map { it.uri }, favorite).intentSender

    override fun deleteRequest(items: Collection<MediaItem>): IntentSender =
        MediaStore.createDeleteRequest(resolver, uris(items)).intentSender

    override suspend fun setHidden(ids: Collection<Long>, hidden: Boolean) {
        ids.toList().chunked(400).forEach { dao.setHidden(it, hidden) }
    }

    override fun onRequestCompleted() = sync.requestSync()

    override suspend fun duplicate(item: MediaItem): Uri? = withContext(Dispatchers.IO) {
        // A copy in MediaStore would be public again.
        if (item.isInVault) return@withContext null
        val companion = item.livePhotoVideo?.let { uri -> source(uri)?.let { uri to it } }
        val names = listOfNotNull(item.displayName, companion?.second?.displayName)
        val folder = DuplicateNaming.folder(item.relativePath, item.isVideo)
        val newNames = DuplicateNaming.nextNames(names, namesIn(folder))
        val copy = copyInto(
            item.uri,
            DuplicateSpec(newNames[0], item.mimeType, folder, item.dateTaken),
            item.volume,
            item.isVideo,
        ) ?: return@withContext null
        if (companion != null) {
            val (uri, src) = companion
            val spec = DuplicateNaming.spec(newNames[1], src.mimeType, src.relativePath, isVideo = true, dateTaken = src.dateTaken ?: item.dateTaken)
            copyInto(uri, spec, item.volume, isVideo = true)
        }
        sync.requestSync()
        copy
    }

    private class Source(val displayName: String, val mimeType: String, val relativePath: String?, val dateTaken: Long?)

    private fun source(uri: Uri): Source? = runCatching {
        resolver.query(
            uri,
            arrayOf(MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.MIME_TYPE, MediaStore.MediaColumns.RELATIVE_PATH, MediaStore.MediaColumns.DATE_TAKEN),
            null, null, null,
        )?.use { c ->
            if (!c.moveToFirst()) return@use null
            Source(c.getString(0) ?: return@use null, c.getString(1) ?: "video/quicktime", c.getString(2), if (c.isNull(3)) null else c.getLong(3))
        }
    }.getOrNull()

    private fun namesIn(folder: String): List<String> = runCatching {
        resolver.query(
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL),
            arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
            arrayOf(folder),
            null,
        )?.use { c -> buildList { while (c.moveToNext()) c.getString(0)?.let(::add) } }
    }.getOrNull().orEmpty()

    private fun copyInto(from: Uri, spec: DuplicateSpec, volume: String, isVideo: Boolean): Uri? {
        val collection = if (isVideo) MediaStore.Video.Media.getContentUri(volume) else MediaStore.Images.Media.getContentUri(volume)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, spec.displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, spec.mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, spec.relativePath)
            put(MediaStore.MediaColumns.DATE_TAKEN, spec.dateTaken)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val target = runCatching { resolver.insert(collection, values) }.getOrNull() ?: return null
        val copied = runCatching {
            resolver.openInputStream(from)!!.use { input ->
                resolver.openOutputStream(target, "w")!!.use { output -> input.copyTo(output) }
            }
        }.isSuccess
        if (!copied) {
            runCatching { resolver.delete(target, null, null) }
            return null
        }
        // Publishing rescans the file, which can replace DATE_TAKEN with nothing when the bytes carry no date.
        runCatching { resolver.update(target, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null) }
        runCatching { resolver.update(target, ContentValues().apply { put(MediaStore.MediaColumns.DATE_TAKEN, spec.dateTaken) }, null, null) }
        return target
    }

    private fun uris(items: Collection<MediaItem>): List<Uri> =
        items.flatMap { listOfNotNull(it.uri, it.livePhotoVideo) }
}
