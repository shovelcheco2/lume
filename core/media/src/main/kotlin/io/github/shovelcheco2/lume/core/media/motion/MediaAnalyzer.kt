package io.github.shovelcheco2.lume.core.media.motion

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.database.dao.MediaDao
import io.github.shovelcheco2.lume.core.database.model.MotionResult
import io.github.shovelcheco2.lume.core.database.model.MotionState
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.FileInputStream
import javax.inject.Inject

class MediaAnalyzer @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val mediaDao: MediaDao,
) {
    suspend fun scanMotionPhotos(batch: Int = 200): Int {
        var total = 0
        while (true) {
            val candidates = mediaDao.motionCandidates(MOTION_MIMES, batch)
            if (candidates.isEmpty()) return total
            val results = candidates.map { c ->
                currentCoroutineContext().ensureActive()
                val info = runCatching { parse(Uri.parse(c.uri)) }.getOrNull()
                MotionResult(
                    id = c.id,
                    state = if (info != null) MotionState.MOTION_PHOTO else MotionState.NONE,
                    videoOffset = info?.videoOffsetFromEnd ?: -1,
                    presentationUs = info?.presentationTimestampUs ?: -1,
                    stamp = c.dateModified,
                )
            }
            // One transaction per batch so open paging sources invalidate once, not per item.
            mediaDao.setMotionAll(results)
            total += candidates.size
        }
    }

    suspend fun pairLivePhotos() {
        if (mediaDao.quickTimeCount() == 0) {
            mediaDao.clearPairs()
            return
        }
        val candidates = mediaDao.pairingCandidates()
        val pairs = LivePhotoPairer.pair(candidates)
        val current = candidates.filter { it.pairedVideoId != null }.associate { it.id to it.pairedVideoId!! }
        if (pairs != current) mediaDao.replacePairs(pairs)
    }

    private fun parse(uri: Uri) =
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            FileInputStream(pfd.fileDescriptor).channel.use { MotionPhotoParser.parse(ChannelByteSource(it)) }
        }

    private companion object {
        val MOTION_MIMES = listOf("image/jpeg", "image/heic", "image/heif")
    }
}
