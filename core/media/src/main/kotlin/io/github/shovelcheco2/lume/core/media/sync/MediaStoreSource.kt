package io.github.shovelcheco2.lume.core.media.sync

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.database.model.MediaKind
import io.github.shovelcheco2.lume.core.database.model.MediaStoreFields
import io.github.shovelcheco2.lume.core.media.settings.LumeSettings
import java.time.ZoneId
import javax.inject.Inject

interface MediaStoreSource {
    fun volumes(): Set<String>
    fun version(volume: String): String
    fun generation(volume: String): Long

    suspend fun rows(volume: String, sinceGeneration: Long?, onChunk: suspend (List<MediaStoreFields>) -> Unit)

    fun count(volume: String): Int
    fun ids(volume: String): Set<Long>
}

class AndroidMediaStoreSource @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settings: LumeSettings,
) : MediaStoreSource {
    private val resolver: ContentResolver = context.contentResolver

    // Set by the demo build type only; empty means the whole library.
    private val pathPrefixes: List<String> = runCatching {
        context.packageManager.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
            .metaData?.getString(PATH_PREFIXES_KEY).orEmpty()
            .split(',').map { it.trim() }.filter { it.isNotEmpty() }
    }.getOrDefault(emptyList())

    override fun volumes(): Set<String> = MediaStore.getExternalVolumeNames(context)

    override fun version(volume: String): String = MediaStore.getVersion(context, volume)

    override fun generation(volume: String): Long = MediaStore.getGeneration(context, volume)

    override suspend fun rows(
        volume: String,
        sinceGeneration: Long?,
        onChunk: suspend (List<MediaStoreFields>) -> Unit,
    ) {
        val zone = ZoneId.systemDefault()
        for ((collection, kind) in collections(volume)) {
            query(collection, PROJECTION, sinceGeneration)?.use { c ->
                val col = Columns(c)
                val chunk = ArrayList<MediaStoreFields>(CHUNK)
                while (c.moveToNext()) {
                    chunk += col.read(c, volume, collection, kind, zone)
                    if (chunk.size == CHUNK) {
                        onChunk(chunk.toList())
                        chunk.clear()
                    }
                }
                if (chunk.isNotEmpty()) onChunk(chunk.toList())
            }
        }
    }

    override fun count(volume: String): Int =
        collections(volume).sumOf { (uri, _) -> query(uri, ID_ONLY, null)?.use { it.count } ?: 0 }

    override fun ids(volume: String): Set<Long> {
        val out = HashSet<Long>()
        collections(volume).forEach { (uri, _) ->
            query(uri, ID_ONLY, null)?.use { c -> while (c.moveToNext()) out += c.getLong(0) }
        }
        return out
    }

    private fun collections(volume: String) = listOf(
        MediaStore.Images.Media.getContentUri(volume) to MediaKind.IMAGE,
        MediaStore.Video.Media.getContentUri(volume) to MediaKind.VIDEO,
    )

    private fun query(uri: Uri, projection: Array<String>, sinceGeneration: Long?): Cursor? {
        val args = Bundle().apply {
            // Trashed rows are kept so "Recently Deleted" can be built from the same table.
            putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE)
            val clauses = ArrayList<String>()
            val params = ArrayList<String>()
            if (sinceGeneration != null) {
                clauses += "${MediaStore.MediaColumns.GENERATION_MODIFIED} > ?"
                params += sinceGeneration.toString()
            }
            if (pathPrefixes.isNotEmpty()) {
                clauses += pathPrefixes.joinToString(" OR ", "(", ")") { "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?" }
                pathPrefixes.forEach { params += "$it%" }
            }
            if (settings.hideWhatsApp.value) {
                val path = MediaStore.MediaColumns.RELATIVE_PATH
                clauses += WHATSAPP_PATHS.joinToString(" OR ", "($path IS NULL OR NOT (", "))") { "$path LIKE ?" }
                WHATSAPP_PATHS.forEach { params += "$it%" }
            }
            if (clauses.isNotEmpty()) {
                putString(ContentResolver.QUERY_ARG_SQL_SELECTION, clauses.joinToString(" AND "))
                putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, params.toTypedArray())
            }
        }
        return resolver.query(uri, projection, args, null)
    }

    private class Columns(c: Cursor) {
        val id = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
        val name = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
        val mime = c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
        val taken = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_TAKEN)
        val added = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
        val modified = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
        val width = c.getColumnIndexOrThrow(MediaStore.MediaColumns.WIDTH)
        val height = c.getColumnIndexOrThrow(MediaStore.MediaColumns.HEIGHT)
        val orientation = c.getColumnIndexOrThrow(MediaStore.MediaColumns.ORIENTATION)
        val duration = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DURATION)
        val size = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
        val bucketId = c.getColumnIndexOrThrow(MediaStore.MediaColumns.BUCKET_ID)
        val bucketName = c.getColumnIndexOrThrow(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
        val relPath = c.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
        val favorite = c.getColumnIndexOrThrow(MediaStore.MediaColumns.IS_FAVORITE)
        val trashed = c.getColumnIndexOrThrow(MediaStore.MediaColumns.IS_TRASHED)
        val generation = c.getColumnIndexOrThrow(MediaStore.MediaColumns.GENERATION_MODIFIED)

        fun read(c: Cursor, volume: String, collection: Uri, kind: Int, zone: ZoneId): MediaStoreFields {
            val rowId = c.getLong(id)
            val addedSec = c.longOrNull(added)
            val modifiedSec = c.longOrNull(modified)
            val takenMs = DateKeys.resolveDateTaken(c.longOrNull(taken), addedSec, modifiedSec)
            val displayName = c.getString(name).orEmpty()
            val bucket = c.getString(bucketName)
            val path = c.getString(relPath)
            return MediaStoreFields(
                id = rowId,
                volume = volume,
                uri = ContentUris.withAppendedId(collection, rowId).toString(),
                displayName = displayName,
                mimeType = c.getString(mime).orEmpty(),
                mediaType = kind,
                dateTaken = takenMs,
                dateAdded = addedSec ?: 0,
                dateModified = modifiedSec ?: 0,
                localDay = DateKeys.localDay(takenMs, zone),
                width = c.getInt(width),
                height = c.getInt(height),
                orientation = c.getInt(orientation),
                durationMs = c.getLong(duration),
                sizeBytes = c.getLong(size),
                bucketId = c.getLong(bucketId),
                bucketName = bucket,
                relativePath = path,
                isFavorite = c.getInt(favorite) != 0,
                isTrashed = c.getInt(trashed) != 0,
                generation = c.getLong(generation),
                isScreenshot = MediaFlags.isScreenshot(kind, path, bucket, displayName),
                isScreenRecording = MediaFlags.isScreenRecording(kind, path, bucket, displayName),
            )
        }

        private fun Cursor.longOrNull(i: Int): Long? = if (isNull(i)) null else getLong(i)
    }

    private companion object {
        const val CHUNK = 500
        const val PATH_PREFIXES_KEY = "io.github.shovelcheco2.lume.MEDIA_PATH_PREFIXES"
        // The app's own media tree only: copies the user saves elsewhere (Pictures, DCIM, Download) stay.
        val WHATSAPP_PATHS = listOf(
            "Android/media/com.whatsapp/",
            "Android/media/com.whatsapp.w4b/",
            "WhatsApp/Media/",
            "WhatsApp Business/Media/",
        )
        val ID_ONLY = arrayOf(MediaStore.MediaColumns._ID)
        val PROJECTION = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.DATE_TAKEN,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.WIDTH,
            MediaStore.MediaColumns.HEIGHT,
            MediaStore.MediaColumns.ORIENTATION,
            MediaStore.MediaColumns.DURATION,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.BUCKET_ID,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.IS_FAVORITE,
            MediaStore.MediaColumns.IS_TRASHED,
            MediaStore.MediaColumns.GENERATION_MODIFIED,
        )
    }
}
