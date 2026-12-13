package io.github.shovelcheco2.lume.core.media.livetext

import io.github.shovelcheco2.lume.core.database.dao.SearchDao
import io.github.shovelcheco2.lume.core.database.model.LiveTextEntity
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.search.ml.ImageRecognizers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LiveTextRepository @Inject constructor(
    private val dao: SearchDao,
    private val recognizers: ImageRecognizers,
) {
    // One large bitmap at a time; a second open waits and then usually finds the first one's result cached.
    private val ocr = Mutex()

    /**
     * Text geometry of [item]'s still image, or null when it has no text, is a video, or the recognizer is
     * unavailable (no Play services or model not downloaded yet; nothing is cached then, so a later call retries).
     * Uses the row written by background indexing when its stamp is the file's current dateModified, otherwise reads
     * the image now (up to [ON_DEMAND_EDGE] px) and stores the result. Cancelling the caller abandons the read.
     * Motion photos use their still frame. Vault items are read but never stored.
     */
    suspend fun liveText(item: MediaItem): LiveText? {
        if (item.isVideo) return null
        cached(item)?.let { return it.takeUnless(LiveText::isEmpty) }
        return ocr.withLock {
            cached(item)?.let { return@withLock it.takeUnless(LiveText::isEmpty) }
            val read = recognizers.readText(item.uri, ON_DEMAND_EDGE) ?: return@withLock null
            if (!item.isInVault) {
                dao.upsertLiveText(LiveTextEntity(item.id, item.dateModified, LiveTextCodec.VERSION, LiveTextCodec.encode(read)))
            }
            read.takeUnless(LiveText::isEmpty)
        }
    }

    private suspend fun cached(item: MediaItem): LiveText? {
        if (item.isInVault) return null
        val row = dao.liveText(item.id) ?: return null
        if (row.stamp != item.dateModified || row.version != LiveTextCodec.VERSION) return null
        return withContext(Dispatchers.Default) { runCatching { LiveTextCodec.decode(row.data) }.getOrNull() }
    }

    companion object {
        const val ON_DEMAND_EDGE = 3000
    }
}
