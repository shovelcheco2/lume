package io.github.shovelcheco2.lume.core.media.vault

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.media.permission.MediaPermissions
import java.io.InputStream
import javax.inject.Inject

data class Published(
    val id: Long,
    val uri: String,
    val volume: String,
    val displayName: String,
    val relativePath: String?,
    val bucketId: Long,
    val bucketName: String?,
    val sizeBytes: Long,
    val dateAdded: Long,
)

interface PublicMedia {
    fun open(uri: String): InputStream?

    fun size(uri: String): Long?

    /** Whether [uri] still exists (trashed counts as existing), or null when that cannot be told (no read access). */
    fun exists(uri: String): Boolean?

    fun namesIn(volume: String, relativePath: String): List<String>

    /** Inserts a pending row; null when MediaStore refuses it (e.g. a folder not allowed for the type). */
    fun insertPending(volume: String, isVideo: Boolean, displayName: String, mimeType: String, relativePath: String, dateTaken: Long): String?

    fun write(uri: String, input: InputStream): Long

    /** Clears IS_PENDING, then restores DATE_TAKEN (and the favorite flag) that the publish rescan can overwrite. */
    fun publish(uri: String, dateTaken: Long, favorite: Boolean): Published?

    fun isPending(uri: String): Boolean?

    fun info(uri: String): Published?

    fun delete(uri: String)

    fun deleteRequest(uris: List<String>): IntentSender
}

class MediaStorePublicMedia @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : PublicMedia {
    private val resolver: ContentResolver get() = context.contentResolver

    override fun open(uri: String): InputStream? = resolver.openInputStream(Uri.parse(uri))

    override fun size(uri: String): Long? = runCatching {
        resolver.openFileDescriptor(Uri.parse(uri), "r")?.use { it.statSize.takeIf { s -> s >= 0 } }
    }.getOrNull()

    override fun exists(uri: String): Boolean? {
        if (!MediaPermissions.currentState(context).canRead) return null
        return runCatching {
            resolver.query(Uri.parse(uri), ID, includeAll(), null)?.use { it.count > 0 }
        }.getOrNull()
    }

    override fun namesIn(volume: String, relativePath: String): List<String> = runCatching {
        val args = includeAll().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, "${MediaStore.MediaColumns.RELATIVE_PATH} = ?")
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf(relativePath))
        }
        resolver.query(MediaStore.Files.getContentUri(volume), arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), args, null)
            ?.use { c -> buildList { while (c.moveToNext()) c.getString(0)?.let(::add) } }
    }.getOrNull().orEmpty()

    override fun insertPending(
        volume: String,
        isVideo: Boolean,
        displayName: String,
        mimeType: String,
        relativePath: String,
        dateTaken: Long,
    ): String? {
        val collection = if (isVideo) MediaStore.Video.Media.getContentUri(volume) else MediaStore.Images.Media.getContentUri(volume)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.DATE_TAKEN, dateTaken)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        return runCatching { resolver.insert(collection, values) }.getOrNull()?.toString()
    }

    override fun write(uri: String, input: InputStream): Long {
        val pfd = resolver.openFileDescriptor(Uri.parse(uri), "w") ?: throw java.io.IOException("cannot open $uri")
        return ParcelFileDescriptor.AutoCloseOutputStream(pfd).use { out ->
            val n = input.copyTo(out, 256 * 1024)
            out.flush()
            out.fd.sync()
            n
        }
    }

    override fun publish(uri: String, dateTaken: Long, favorite: Boolean): Published? {
        val u = Uri.parse(uri)
        val published = runCatching {
            resolver.update(u, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        }.isSuccess
        if (!published) return null
        runCatching { resolver.update(u, ContentValues().apply { put(MediaStore.MediaColumns.DATE_TAKEN, dateTaken) }, null, null) }
        if (favorite) runCatching { resolver.update(u, ContentValues().apply { put(MediaStore.MediaColumns.IS_FAVORITE, 1) }, null, null) }
        return info(uri)
    }

    override fun isPending(uri: String): Boolean? = runCatching {
        resolver.query(Uri.parse(uri), arrayOf(MediaStore.MediaColumns.IS_PENDING), includeAll(), null)?.use { c ->
            if (c.moveToFirst()) c.getInt(0) != 0 else null
        }
    }.getOrNull()

    override fun info(uri: String): Published? = runCatching {
        val u = Uri.parse(uri)
        resolver.query(u, INFO, includeAll(), null)?.use { c ->
            if (!c.moveToFirst()) return@use null
            Published(
                id = ContentUris.parseId(u),
                uri = uri,
                volume = u.pathSegments.firstOrNull() ?: MediaStore.VOLUME_EXTERNAL_PRIMARY,
                displayName = c.getString(0).orEmpty(),
                relativePath = c.getString(1),
                bucketId = c.getLong(2),
                bucketName = c.getString(3),
                sizeBytes = c.getLong(4),
                dateAdded = c.getLong(5),
            )
        }
    }.getOrNull()

    override fun delete(uri: String) {
        runCatching { resolver.delete(Uri.parse(uri), null, null) }
    }

    override fun deleteRequest(uris: List<String>): IntentSender =
        MediaStore.createDeleteRequest(resolver, uris.map(Uri::parse)).intentSender

    private fun includeAll() = Bundle().apply {
        putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE)
        putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_INCLUDE)
    }

    private companion object {
        val ID = arrayOf(MediaStore.MediaColumns._ID)
        val INFO = arrayOf(
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.BUCKET_ID,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_ADDED,
        )
    }
}
