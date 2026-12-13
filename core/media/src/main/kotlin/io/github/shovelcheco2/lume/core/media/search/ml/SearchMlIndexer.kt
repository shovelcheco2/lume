package io.github.shovelcheco2.lume.core.media.search.ml

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.database.dao.SearchDao
import io.github.shovelcheco2.lume.core.database.model.LiveTextEntity
import io.github.shovelcheco2.lume.core.database.model.SearchMlEntity
import io.github.shovelcheco2.lume.core.media.livetext.LiveTextCodec
import io.github.shovelcheco2.lume.core.media.search.LabelVocabulary
import io.github.shovelcheco2.lume.core.media.search.SearchIndex
import io.github.shovelcheco2.lume.core.media.search.SearchType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import javax.inject.Inject

class SearchMlIndexer @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dao: SearchDao,
    private val recognizers: ImageRecognizers,
    private val index: SearchIndex,
) {
    enum class Outcome { DONE, STOPPED, UNAVAILABLE, FAILED }

    suspend fun run(budgetMs: Long, shouldStop: () -> Boolean): Outcome {
        if (!recognizers.prepare()) return Outcome.UNAVAILABLE
        val deadline = SystemClock.elapsedRealtime() + budgetMs
        var sinceRefresh = 0
        var total = 0
        try {
            while (true) {
                val batch = dao.mlCandidates(VERSION, BATCH)
                if (batch.isEmpty()) return Outcome.DONE
                val rows = ArrayList<SearchMlEntity>(batch.size)
                val live = ArrayList<LiveTextEntity>(batch.size)
                for (c in batch) {
                    if (shouldStop() || SystemClock.elapsedRealtime() > deadline) {
                        dao.upsertMl(rows)
                        dao.upsertLiveText(live)
                        return Outcome.STOPPED
                    }
                    val uri = Uri.parse(c.uri)
                    val seen = try {
                        recognizers.recognize(uri)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // The recognizer itself failed (model unloaded, service gone): keep the image for later.
                        Log.w(TAG, "recognizer failed", e)
                        dao.upsertMl(rows)
                        dao.upsertLiveText(live)
                        return Outcome.FAILED
                    }
                    val portrait = c.mimeType.startsWith("image/") && isPortrait(uri)
                    val terms = buildString {
                        append(LabelVocabulary.terms(seen?.labels.orEmpty()))
                        if (portrait) append(' ').append(SearchType.PORTRAIT_LABEL).append(" portrait")
                    }.trim()
                    rows += SearchMlEntity(c.id, c.dateModified, VERSION, seen?.text.orEmpty(), terms)
                    seen?.liveText?.let { live += LiveTextEntity(c.id, c.dateModified, LiveTextCodec.VERSION, LiveTextCodec.encode(it)) }
                    delay(PAUSE_MS)
                }
                dao.upsertMl(rows)
                dao.upsertLiveText(live)
                total += rows.size
                sinceRefresh += rows.size
                if (sinceRefresh >= REFRESH_EVERY) {
                    index.refresh()
                    sinceRefresh = 0
                }
            }
        } finally {
            if (total > 0) {
                Log.i(TAG, "recognized $total images")
                index.refresh()
            }
        }
    }

    private fun isPortrait(uri: Uri): Boolean = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val head = ByteArray(PortraitSniffer.HEAD_BYTES)
            val n = input.readNBytes(head, 0, head.size)
            PortraitSniffer.isPortrait(head, n)
        } ?: false
    }.getOrDefault(false)

    companion object {
        const val VERSION = LabelVocabulary.VERSION
        private const val TAG = "LumeSearch"
        private const val BATCH = 20
        private const val REFRESH_EVERY = 200
        private const val PAUSE_MS = 40L
    }
}
