package io.github.shovelcheco2.lume.core.media

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.shovelcheco2.lume.core.database.LumeDatabase
import io.github.shovelcheco2.lume.core.database.model.MediaKind
import io.github.shovelcheco2.lume.core.database.model.MediaStoreFields
import io.github.shovelcheco2.lume.core.media.sync.DateKeys
import io.github.shovelcheco2.lume.core.media.sync.MediaStoreSource
import java.time.ZoneOffset

fun inMemoryDb(): LumeDatabase = Room
    .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LumeDatabase::class.java)
    .allowMainThreadQueries()
    .build()

fun row(
    id: Long,
    generation: Long = 1,
    dateTaken: Long = 1_700_000_000_000 + id * 1000,
    name: String = "IMG_$id.jpg",
    mime: String = "image/jpeg",
    kind: Int = MediaKind.IMAGE,
    bucketId: Long = 1,
    favorite: Boolean = false,
    trashed: Boolean = false,
    volume: String = "external_primary",
) = MediaStoreFields(
    id = id,
    volume = volume,
    uri = "content://media/$volume/images/media/$id",
    displayName = name,
    mimeType = mime,
    mediaType = kind,
    dateTaken = dateTaken,
    dateAdded = dateTaken / 1000,
    dateModified = dateTaken / 1000,
    localDay = DateKeys.localDay(dateTaken, ZoneOffset.UTC),
    width = 400,
    height = 300,
    orientation = 0,
    durationMs = 0,
    sizeBytes = 1000,
    bucketId = bucketId,
    bucketName = "Camera",
    relativePath = "DCIM/Camera/",
    isFavorite = favorite,
    isTrashed = trashed,
    generation = generation,
)

class FakeMediaStore : MediaStoreSource {
    val volume = "external_primary"
    var version = "v1"
    var generation = 0L
    val rows = LinkedHashMap<Long, MediaStoreFields>()
    val queriedSince = mutableListOf<Long?>()
    var idQueries = 0

    fun put(r: MediaStoreFields) {
        generation++
        rows[r.id] = r.copy(generation = generation)
    }

    fun delete(id: Long) {
        rows.remove(id)
    }

    override fun volumes() = setOf(volume)
    override fun version(volume: String) = version
    override fun generation(volume: String) = generation

    override suspend fun rows(
        volume: String,
        sinceGeneration: Long?,
        onChunk: suspend (List<MediaStoreFields>) -> Unit,
    ) {
        queriedSince += sinceGeneration
        rows.values.filter { sinceGeneration == null || it.generation > sinceGeneration }
            .chunked(2)
            .forEach { onChunk(it) }
    }

    override fun count(volume: String) = rows.size

    override fun ids(volume: String): Set<Long> {
        idQueries++
        return rows.keys.toSet()
    }
}
